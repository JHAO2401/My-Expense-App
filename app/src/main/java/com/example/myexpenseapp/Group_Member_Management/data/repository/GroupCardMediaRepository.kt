package com.example.myexpenseapp.data.repository

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import com.example.myexpenseapp.data.remote.SupabaseClientProvider
import io.github.jan.supabase.storage.storage
import io.github.jan.supabase.storage.upload
import io.github.jan.supabase.storage.downloadAuthenticatedTo
import io.ktor.http.ContentType
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Store a group card image prepared for upload. */
internal data class GroupCardMediaDraft(val path: String,val mime: String)
internal object GroupCardMediaRepository {
    private const val MAX_BYTES=50L*1024*1024
    private val location=Regex("^group-card/[1-9][0-9]*/(group|[1-9][0-9]*)/[a-f0-9-]+[.](png|jpg|gif|webp|bmp|heic)$")
    /** Prepare a group card image for upload. */
    suspend fun stage(context: Context,uri: Uri): GroupCardMediaDraft=withContext(Dispatchers.IO) {
        val file=File.createTempFile("group-card-", ".tmp",context.cacheDir)
        try {
            val input=if(uri.scheme=="file")File(requireNotNull(uri.path)).inputStream() else
                requireNotNull(context.contentResolver.openInputStream(uri)) {"Cannot open the selected image."}
            input.use {source->file.outputStream().use {target->
                val buffer=ByteArray(8192);var length=0L
                while(true) {val n=source.read(buffer);if(n<0)break;length+=n
                    require(length<=MAX_BYTES) {"Choose an image smaller than 50 MB."};target.write(buffer,0,n)}
            }}
            val bounds=BitmapFactory.Options().apply {inJustDecodeBounds=true}
            BitmapFactory.decodeFile(file.absolutePath,bounds)
            require(bounds.outWidth>0 && bounds.outHeight>0) {"Choose a supported image or GIF."}
            val mime=bounds.outMimeType?.lowercase() ?: context.contentResolver.getType(uri).orEmpty()
            require(mime in setOf("image/png","image/jpeg","image/gif","image/webp","image/bmp","image/heic","image/heif")) {"Choose a supported image or GIF."}
            GroupCardMediaDraft(file.absolutePath,mime)
        } catch(error: Exception) {file.delete();throw error}
    }
    /** Upload the prepared group card image. */
    suspend fun upload(context: Context,groupId: Long,memberId: Long?,path: String,mime: String,requestId: String): String=withContext(Dispatchers.IO) {
        val source=File(path)
        require(source.isFile && source.length() in 1..MAX_BYTES) {"Choose a supported image smaller than 50 MB."}
        val extension=when(mime) {"image/gif"->"gif";"image/png"->"png";"image/webp"->"webp";"image/bmp"->"bmp";"image/heic","image/heif"->"heic";else->"jpg"}
        val remote="group-card/$groupId/${memberId ?: "group"}/$requestId.$extension"
        SupabaseClientProvider.client.storage.from("app-media").upload(remote,source) {contentType=ContentType.parse(mime);upsert=true}
        source.copyTo(cache(context,remote),overwrite=true)
        remote
    }
    /** Read or download the group card image. */
    suspend fun file(context: Context,path: String): File=withContext(Dispatchers.IO) {
        if(File(path).isAbsolute)return@withContext File(path).also {require(it.isFile)}
        val destination=cache(context,path)
        if(!destination.isFile) {
            val temporary=File.createTempFile("download-", ".tmp",destination.parentFile)
            try {
                SupabaseClientProvider.client.storage.from("app-media").downloadAuthenticatedTo(path,temporary)
                require(temporary.length() in 1..MAX_BYTES)
                temporary.copyTo(destination,overwrite=true)
            } finally {temporary.delete()}
        }
        destination
    }
    private fun cache(context: Context,path: String): File {
        require(location.matches(path)) {"Invalid group card image."}
        return File(File(context.filesDir,"group-card-media"),path.removePrefix("group-card/"))
            .also {it.parentFile?.mkdirs()}
    }
}
