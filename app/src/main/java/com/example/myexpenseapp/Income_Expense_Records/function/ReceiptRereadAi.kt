package com.example.myexpenseapp.ui.screens

import android.graphics.Bitmap
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.GenerativeModel
import com.google.mlkit.genai.prompt.ImagePart
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private val receiptVisionLock = Mutex()
private val receiptClearTextPrompt = """
    Read the visible printed text from this receipt. Preserve the spelling, symbols, and digits as printed.
    Keep each visual line on its own line. Include headings, item rows, and totals when readable.
    Skip unclear text instead of filling it in. Output only the transcription without Markdown.
""".trimIndent()

private suspend fun <T> withReceiptVisionModel(
    read: suspend (GenerativeModel) -> T?
): T? = receiptVisionLock.withLock {
    try {
        val model = Generation.getClient()
        try {
            if (withTimeoutOrNull(5_000L) { model.checkStatus() } != FeatureStatus.AVAILABLE) return@withLock null
            read(model)
        } finally {
            model.close()
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }
}

private suspend fun GenerativeModel.transcribeReceipt(
    bitmap: Bitmap,
    prompt: String,
    timeoutMillis: Long
): String? = withTimeoutOrNull(timeoutMillis) {
    withContext(Dispatchers.Default) {
        val scale = minOf(1f, 2400f / maxOf(bitmap.width, bitmap.height))
        val image = if (scale < 1f) Bitmap.createScaledBitmap(
            bitmap, (bitmap.width * scale).toInt().coerceAtLeast(1),
            (bitmap.height * scale).toInt().coerceAtLeast(1), true
        ) else bitmap
        try {
            generateContent(generateContentRequest(ImagePart(image), TextPart(prompt)) {
                temperature = 0.1f
                maxOutputTokens = 1536
            }).candidates.firstOrNull()?.text
        } finally {
            if (image !== bitmap) image.recycle()
        }
    }
}

/** Check the reconstructed receipt text with on-device AI. */
internal suspend fun verifyClearReceiptTextWithAi(bitmap: Bitmap): List<String> =
    withTimeoutOrNull(20_000L) {
        withReceiptVisionModel { model ->
            model.transcribeReceipt(bitmap, receiptClearTextPrompt, 15_000L)?.lineSequence()
                ?.map(String::trim)?.filter(String::isNotEmpty)?.toList()
        }
    }.orEmpty()
