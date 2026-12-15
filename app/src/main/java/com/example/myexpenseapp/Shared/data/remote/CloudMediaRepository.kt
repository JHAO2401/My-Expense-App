package com.example.myexpenseapp.data.remote

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.webkit.MimeTypeMap
import com.example.myexpenseapp.data.preferences.AppSettings
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.storage.storage
import io.github.jan.supabase.storage.upload
import io.github.jan.supabase.storage.downloadAuthenticatedTo
import io.ktor.http.ContentType
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Stores original media bytes privately in Storage; local files are a reusable cache. */
object CloudMediaRepository {
    const val BUCKET = "app-media"
    private const val MAX_BYTES = 50L * 1024 * 1024
    /** Identify the type of cloud media. */
    enum class Kind(val folder: String, val table: String) {
        PROFILE("profile", "app_user"),
        GROUP("group", "group_table"),
        WALLET("wallet", "wallet")
    }

    @Serializable
    private data class MediaRow(
        val id: Long,
        val userId: Long? = null,
        val createdBy: Long? = null,
        val avatarPath: String? = null,
        val avatarMimeType: String? = null,
        val avatarPreset: String? = null,
        val cardMediaPath: String? = null,
        val cardMediaMimeType: String? = null
    ) {
        /** Find the locally cached media file. */
        fun path(kind: Kind) = if (kind == Kind.WALLET) cardMediaPath else avatarPath
        /** Read the cached media file type. */
        fun mime(kind: Kind) = if (kind == Kind.WALLET) cardMediaMimeType else avatarMimeType
        /** Read the saved built-in media design. */
        fun preset(kind: Kind) = if (kind == Kind.WALLET) null else avatarPreset
    }

    private val client get() = SupabaseClientProvider.client
    private val locks = ConcurrentHashMap<String, Mutex>()
    private val syncLock = Mutex()
    private val mutationGeneration = AtomicLong()
    private fun lock(kind: Kind, id: Long) = locks.getOrPut("${kind.folder}/$id") { Mutex() }

    /** Upload selected media and update the local cache. */
    suspend fun save(context: Context, kind: Kind, id: Long, uri: Uri, mime: String?): String =
        withContext(Dispatchers.IO) {
            lock(kind, id).withLock {
                mutationGeneration.incrementAndGet()
                val staged = stage(context, uri)
                try { uploadAndPublish(context, kind, id, staged, detectMime(staged, mime)) }
                finally { staged.delete() }
            }
        }

    /** Save and upload the selected bitmap. */
    suspend fun saveBitmap(context: Context, kind: Kind, id: Long, bitmap: Bitmap): String =
        withContext(Dispatchers.IO) {
            val staged = File.createTempFile("media-", ".jpg", context.cacheDir)
            try {
                staged.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it)) }
                save(context, kind, id, Uri.fromFile(staged), "image/jpeg")
            } finally { staged.delete() }
        }

    /** Save the selected built-in media design. */
    suspend fun setPreset(context: Context, kind: Kind, id: Long, preset: String?) =
        withContext(Dispatchers.IO) {
            require(kind != Kind.WALLET || preset == null)
            lock(kind, id).withLock {
                mutationGeneration.incrementAndGet()
                val previous = read(kind, id).path(kind)
                publish(kind, id, null, null, preset)
                AppSettings.cacheCloudMedia(context, kind, id, null, null, preset, preset?.let { "preset:$it" } ?: "none")
                removeOld(previous)
            }
        }

    /** Refreshes visible profiles, own cards and shared group photos, including legacy local uploads. */
    suspend fun sync(context: Context, userId: Long) = withContext(Dispatchers.IO) {
        syncLock.lock()
        try {
            val generation = mutationGeneration.get()
            val rows = coroutineScope {
                val profiles = async {
                    client.from("app_user").select(columns = Columns.list("id,avatarPath,avatarMimeType,avatarPreset"))
                        .decodeList<MediaRow>().map { Kind.PROFILE to it }
                }
                val wallets = async {
                    client.from("wallet").select(columns = Columns.list("id,userId,cardMediaPath,cardMediaMimeType")) {
                        filter { eq("userId", userId) }
                    }.decodeList<MediaRow>().map { Kind.WALLET to it }
                }
                val groups = async {
                    client.from("group_table").select(columns = Columns.list("id,createdBy,avatarPath,avatarMimeType,avatarPreset"))
                        .decodeList<MediaRow>().map { Kind.GROUP to it }
                }
                profiles.await() + wallets.await() + groups.await()
            }
            val permits = Semaphore(4)
            val failures = coroutineScope {
                rows.map { (kind, row) ->
                    async {
                        permits.withPermit {
                            try {
                                lock(kind, row.id).withLock {
                                    // A user edit supersedes any older metadata fetched by this refresh.
                                    if (generation == mutationGeneration.get()) {
                                        syncRow(context, kind, row, userId)
                                    }
                                }
                                null
                            } catch (cancelled: CancellationException) { throw cancelled }
                            catch (exception: Exception) { exception }
                        }
                    }
                }.awaitAll().filterNotNull()
            }
            if (failures.isNotEmpty()) throw failures.first()
        } finally { syncLock.unlock() }
    }

    private suspend fun syncRow(context: Context, kind: Kind, row: MediaRow, currentUserId: Long) {
        val path = row.path(kind)
        val preset = row.preset(kind)
        val version = AppSettings.cloudMediaVersion(context, kind, row.id)
        val local = AppSettings.cachedMediaPath(context, kind, row.id)?.let(::File)?.takeIf { it.exists() }
        val owned = when (kind) {
            Kind.PROFILE -> row.id == currentUserId
            Kind.WALLET -> row.userId == currentUserId
            Kind.GROUP -> row.createdBy == currentUserId
        }
        // Only the owning account may migrate a legacy local file. Once synced, a
        // remote removal must clear the cache instead of uploading an old copy again.
        if (path == null && preset == null && version == null && owned) {
            if (local != null) {
                uploadAndPublish(context, kind, row.id, local, detectMime(local, AppSettings.cachedMediaMime(context, kind, row.id)))
                return
            }
            val legacyPreset = AppSettings.cachedMediaPreset(context, kind, row.id)
            if (legacyPreset != null && kind != Kind.WALLET) {
                publish(kind, row.id, null, null, legacyPreset)
                AppSettings.cacheCloudMedia(context, kind, row.id, null, null, legacyPreset, "preset:$legacyPreset")
                return
            }
        }
        if (path == null) {
            AppSettings.cacheCloudMedia(context, kind, row.id, null, null, preset, preset?.let { "preset:$it" } ?: "none")
        } else {
            require(path.startsWith("${kind.folder}/${row.id}/")) { "Invalid media location." }
            val destination = cachedFile(context, path)
            if (!destination.exists()) {
                val partial = File.createTempFile("download-", ".tmp", destination.parentFile)
                try {
                    client.storage.from(BUCKET).downloadAuthenticatedTo(path, partial)
                    validateMedia(partial, row.mime(kind) ?: detectMime(partial, null))
                    if (!partial.renameTo(destination)) partial.copyTo(destination, overwrite = true)
                } finally { partial.delete() }
            }
            AppSettings.cacheCloudMedia(context, kind, row.id, destination.absolutePath, row.mime(kind), null, path)
        }
    }

    private fun mediaColumns(kind: Kind)=if(kind==Kind.GROUP)Columns.list("id,createdBy,avatarPath,avatarMimeType,avatarPreset") else Columns.ALL

    private suspend fun read(kind: Kind, id: Long): MediaRow =
        client.from(kind.table).select(columns=mediaColumns(kind)) {
            filter { eq("id", id) }
        }.decodeSingle<MediaRow>()

    private suspend fun publish(kind: Kind, id: Long, path: String?, mime: String?, preset: String?) {
        val fields = buildJsonObject {
            if (kind == Kind.WALLET) {
                put("cardMediaPath", path)
                put("cardMediaMimeType", mime)
            } else {
                put("avatarPath", path)
                put("avatarMimeType", mime)
                put("avatarPreset", preset)
            }
        }
        client.from(kind.table).update(fields) {
            filter { eq("id", id) }
            select(columns=mediaColumns(kind))
        }.decodeSingle<MediaRow>()
    }

    private suspend fun uploadAndPublish(context: Context, kind: Kind, id: Long, file: File, mime: String): String {
        require(mime.startsWith("image/") || (kind == Kind.WALLET && mime.startsWith("video/"))) {
            "Choose an image or GIF, or a video for a wallet card."
        }
        validateMedia(file, mime)
        val previous = read(kind, id).path(kind)
        val extension = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime) ?: if (mime.startsWith("video/")) "mp4" else "img"
        val path = "${kind.folder}/$id/${UUID.randomUUID()}.$extension"
        client.storage.from(BUCKET).upload(path, file) {
            upsert = false
            contentType = ContentType.parse(mime)
        }
        // Publish the pointer only after the original bytes are stored successfully.
        // On an ambiguous network failure, keep the upload: the server may have committed the pointer.
        publish(kind, id, path, mime, null)
        val destination = cachedFile(context, path)
        file.copyTo(destination, overwrite = true)
        AppSettings.cacheCloudMedia(context, kind, id, destination.absolutePath, mime, null, path)
        removeOld(previous)
        return destination.absolutePath
    }

    private suspend fun removeOld(path: String?) {
        if (path == null) return
        try { client.storage.from(BUCKET).delete(path) }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { /* The committed metadata remains valid; old-object cleanup can retry later. */ }
    }

    private fun cachedFile(context: Context, path: String): File {
        require(Regex("^(profile|group|wallet|receipt)/[1-9][0-9]*/[a-zA-Z0-9-]+\\.[a-zA-Z0-9]+$").matches(path)) {
            "Invalid media cache path."
        }
        return File(File(context.filesDir, "cloud_media"), path).also { it.parentFile?.mkdirs() }
    }

    private fun stage(context: Context, uri: Uri): File {
        val destination = File.createTempFile("media-", ".tmp", context.cacheDir)
        try {
            val source = if (uri.scheme == "file") File(requireNotNull(uri.path)).inputStream()
                else requireNotNull(context.contentResolver.openInputStream(uri)) { "Cannot open the selected media." }
            source.use { input ->
                destination.outputStream().use { output ->
                    val buffer = ByteArray(8192)
                    var total = 0L
                    while (true) {
                        val size = input.read(buffer)
                        if (size < 0) break
                        total += size
                        require(total <= MAX_BYTES) { "Choose a media file smaller than 50 MB." }
                        output.write(buffer, 0, size)
                    }
                }
            }
            return destination
        } catch (exception: Exception) { destination.delete(); throw exception }
    }

    private fun validateMedia(file: File, mime: String) {
        require(file.length() in 1..MAX_BYTES) { "Choose a media file smaller than 50 MB." }
        if (mime.startsWith("image/")) {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            require(bounds.outWidth > 0 && bounds.outHeight > 0) { "This image is unsupported or damaged." }
        } else if (mime.startsWith("video/")) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(file.absolutePath)
                val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                require(width > 0) { "This video is unsupported or damaged." }
            } finally { retriever.release() }
        }
    }

    private fun detectMime(file: File, declared: String?): String {
        val header = file.inputStream().use { input -> ByteArray(12).also { input.read(it) } }
        return when {
            header[0] == 'G'.code.toByte() && header[1] == 'I'.code.toByte() && header[2] == 'F'.code.toByte() -> "image/gif"
            declared?.startsWith("image/") == true || declared?.startsWith("video/") == true -> declared.substringBefore(';').lowercase()
            else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension.lowercase()) ?: "image/jpeg"
        }
    }

    /** Upload receipt photos and store their cloud paths. */
    suspend fun saveReceipt(context: Context, userId: Long, bitmap: Bitmap, original: Uri? = null): String =
        withContext(Dispatchers.IO) {
            val file = if (original != null) stage(context, original)
                else File.createTempFile("receipt-", ".jpg", context.cacheDir).also {
                    it.outputStream().use { output -> check(bitmap.compress(Bitmap.CompressFormat.JPEG, 90, output)) }
                }
            try {
                require(file.length() in 1..MAX_BYTES)
                val mime = detectMime(file, original?.let { context.contentResolver.getType(it) } ?: "image/jpeg")
                require(mime.startsWith("image/"))
                validateMedia(file, mime)
                val extension = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime) ?: "jpg"
                val path = "receipt/$userId/${UUID.randomUUID()}.$extension"
                client.storage.from(BUCKET).upload(path, file) { contentType = ContentType.parse(mime) }
                path
            } finally { file.delete() }
        }
}
