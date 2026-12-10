package com.example.myexpenseapp.data.entity

import android.content.Context
import android.util.AtomicFile
import java.io.File
import java.util.UUID
import java.security.MessageDigest
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
internal data class SavedReceipt(
    val id: String,
    val userId: Long,
    val merchant: String,
    val purchaseDate: Long,
    val timeKnown: Boolean,
    val savedAt: Long,
    val total: String,
    val currency: String,
    val tax: String?,
    val paymentMethod: String? = null,
    val category: String?,
    val wallet: String?,
    val codes: List<String>,
    val pages: List<String>,
    val transactionId: Long? = null,
    val dateKnown: Boolean = true,
    val items: List<ReceiptLineItem> = emptyList(),
    val subtotal: String? = null,
    val taxUnit: ReceiptAdjustmentUnit = ReceiptAdjustmentUnit.AMOUNT,
    val discount: String? = null,
    val discountUnit: ReceiptAdjustmentUnit = ReceiptAdjustmentUnit.AMOUNT,
    val categoryIcon: String? = null,
    val walletId: Long? = null,
    val sourceUrl: String? = null,
    val fingerprint: String? = null,
    val reviewed: Boolean = false,
    val rawText: String = "",
    val taxRate: String? = null,
    val charges: List<ReceiptCharge> = emptyList(),
    val originalPages: List<String> = emptyList()
)

internal object LocalReceipts {
    private val json = Json { ignoreUnknownKeys = true }
    private val receiptId = Regex("[a-f0-9-]{36}")
    private val photoName = Regex("(?:original-)?page-[0-9]+")
    private val saveLock = Mutex()

    fun newId(): String = UUID.randomUUID().toString()

    suspend fun save(context: Context, receipt: SavedReceipt, photos: List<File>, originalPhotos: List<File?> = emptyList()): SavedReceipt =
        withContext(Dispatchers.IO) {
            require(photos.isNotEmpty() || receiptWebLink(receipt.sourceUrl.orEmpty()) != null)
            require(originalPhotos.isEmpty() || originalPhotos.size == photos.size)
            saveLock.withLock {
            val digest = MessageDigest.getInstance("SHA-256")
            if (receipt.sourceUrl != null) {
                digest.update(receipt.sourceUrl.toByteArray(Charsets.UTF_8))
                digest.update(0.toByte())
                digest.update(receipt.rawText.trim().replace(Regex("\\s+"), " ").toByteArray(Charsets.UTF_8))
            } else {
                photos.forEach { file ->
                    file.inputStream().use { input ->
                        val buffer = ByteArray(16384)
                        while (true) {
                            ensureActive()
                            val count = input.read(buffer)
                            if (count < 0) break
                            digest.update(buffer, 0, count)
                        }
                    }
                    digest.update(0.toByte())
                }
            }
            val fingerprint = digest.digest().joinToString("") { "%02x".format(it) }
            val existing = list(context, receipt.userId).firstOrNull { it.fingerprint == fingerprint }
            if (existing != null) return@withLock existing
            val userFolder = userFolder(context, receipt.userId).apply { mkdirs() }
            val target = receiptFolder(context, receipt)
            val staging = File(userFolder, ".${receipt.id}-pending")
            check(staging.mkdir()) { "Could not stage receipt." }
            try {
                val pages = photos.mapIndexed { index, source ->
                    ensureActive()
                    val name = "page-${index + 1}"
                    source.copyTo(File(staging, name))
                    name
                }
                val originals = originalPhotos.mapIndexed { index, source ->
                    ensureActive()
                    if (source == null) "" else {
                        val name = "original-page-" + (index + 1)
                        source.copyTo(File(staging, name))
                        name
                    }
                }
                val saved = receipt.copy(pages = pages, originalPages = originals, fingerprint = fingerprint)
                writeMetadata(staging, saved)
                ensureActive()
                check(staging.renameTo(target)) { "Could not save receipt." }
                saved
            } finally {
                staging.deleteRecursively()
            }
            }
        }

    /** Deletes this local receipt and its photos without changing its expense transaction. */
    suspend fun delete(context: Context, receipt: SavedReceipt) = withContext(Dispatchers.IO) {
        saveLock.withLock {
            val folder = receiptFolder(context, receipt)
            check(!folder.exists() || folder.deleteRecursively()) { "Could not delete receipt." }
        }
    }

    suspend fun update(context: Context, receipt: SavedReceipt): SavedReceipt =
        withContext(Dispatchers.IO) {
            val folder = receiptFolder(context, receipt)
            require(folder.isDirectory && receipt.pages.all { File(folder, it).isFile })
            writeMetadata(folder, receipt)
            receipt
        }

    suspend fun linkTransaction(context: Context, receipt: SavedReceipt, transactionId: Long) =
        withContext(Dispatchers.IO) {
            writeMetadata(receiptFolder(context, receipt), receipt.copy(transactionId = transactionId))
        }

    suspend fun list(context: Context, userId: Long): List<SavedReceipt> =
        withContext(Dispatchers.IO) {
            userFolder(context, userId).listFiles().orEmpty()
                .filter { it.isDirectory && receiptId.matches(it.name) }
                .mapNotNull { folder ->
                    try {
                        val value = AtomicFile(File(folder, "receipt.json")).openRead().bufferedReader().use { it.readText() }
                        json.decodeFromString<SavedReceipt>(value).takeIf { it.userId == userId && it.id == folder.name }
                    } catch (_: IllegalArgumentException) {
                        null
                    } catch (_: java.io.IOException) {
                        null
                    }
                }.sortedByDescending { it.savedAt }
        }

    fun photo(context: Context, receipt: SavedReceipt, page: String): File {
        require(photoName.matches(page))
        return File(receiptFolder(context, receipt), page)
    }

    private fun userFolder(context: Context, userId: Long): File =
        File(File(context.noBackupFilesDir, "receipts"), userId.toString())

    private fun receiptFolder(context: Context, receipt: SavedReceipt): File {
        require(receiptId.matches(receipt.id))
        return File(userFolder(context, receipt.userId), receipt.id)
    }

    private fun writeMetadata(folder: File, receipt: SavedReceipt) {
        val file = AtomicFile(File(folder, "receipt.json"))
        val stream = file.startWrite()
        try {
            stream.write(json.encodeToString(receipt).toByteArray(Charsets.UTF_8))
            file.finishWrite(stream)
        } catch (failure: Exception) {
            file.failWrite(stream)
            throw failure
        }
    }
}
