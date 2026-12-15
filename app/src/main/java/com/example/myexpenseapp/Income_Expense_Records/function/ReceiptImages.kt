package com.example.myexpenseapp.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.ImageFormat
import java.nio.ByteBuffer
import android.graphics.Rect
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import androidx.camera.core.ImageProxy
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.example.myexpenseapp.data.entity.ReceiptOcrLayout
import com.example.myexpenseapp.data.entity.ReceiptParser
import com.example.myexpenseapp.data.entity.ReceiptTextFragment
import com.example.myexpenseapp.data.entity.receiptOcrLayout
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import kotlin.coroutines.resumeWithException
import kotlin.math.atan2
import kotlin.math.hypot

/** Store a prepared receipt photo and its original. */
internal data class ReceiptScanPage(val file: File, val originalFile: File? = null) {
    /** Remove temporary photos created during scanning. */
    fun deleteTemporaryFiles() {
        file.delete()
        originalFile?.takeIf { it != file }?.delete()
    }
    /** Provide the original photo when it is available. */
    fun originalLoader(): (suspend () -> File)? {
        val original = originalFile ?: return null
        return { original }
    }
}

/** Collect the original photos for these receipt pages. */
internal fun List<ReceiptScanPage>.originalPhotos(): List<File?> =
    if (any { it.originalFile != null }) map { it.originalFile } else emptyList()
/** Store text and codes read from one receipt page. */
internal data class ReceiptPageResult(val text: String, val codes: List<String>, val merchantHints: List<String> = emptyList())

/** Create a temporary file for a receipt photo. */
internal fun newReceiptPhoto(context: Context): File =
    File.createTempFile("receipt-scan-", ".jpg", context.cacheDir)

/** Save the camera photo and prepare it for scanning. */
internal suspend fun saveCapturedReceipt(
    context: Context, image: ImageProxy, framing: ReceiptCaptureFraming = ReceiptCaptureFraming(1f, null)
): ReceiptScanPage = withContext(Dispatchers.IO) {
    if (image.format == ImageFormat.JPEG && image.planes.isNotEmpty() && framing.crop(image) == null) {
        return@withContext saveCapturedReceiptJpeg(context, image.planes[0].buffer, image.width, image.height, image.imageInfo.rotationDegrees, framing.corners(image))
    }
    val bitmap = image.toBitmap()
    try {
        saveReceiptCaptureBitmap(context, bitmap, image.imageInfo.rotationDegrees, framing.crop(image), framing.corners(image))
    } finally {
        bitmap.recycle()
    }
}

/** Preserve the native high-resolution JPEG without a lossy bitmap round trip or two full-size copies. */
internal suspend fun saveCapturedReceiptJpeg(
    context: Context, encoded: ByteBuffer, width: Int, height: Int, rotation: Int, corners: FloatArray?
): ReceiptScanPage = withContext(Dispatchers.IO) {
    val file = newReceiptPhoto(context)
    try {
        val buffer = encoded.duplicate()
        file.outputStream().use { output ->
            val channel = output.channel
            while (buffer.hasRemaining()) {
                ensureActive()
                channel.write(buffer)
            }
        }
        val exif = ExifInterface(file.absolutePath)
        if (exif.rotationDegrees != rotation) {
            exif.setAttribute(ExifInterface.TAG_ORIENTATION, when (rotation) {
                90 -> ExifInterface.ORIENTATION_ROTATE_90
                180 -> ExifInterface.ORIENTATION_ROTATE_180
                270 -> ExifInterface.ORIENTATION_ROTATE_270
                else -> ExifInterface.ORIENTATION_NORMAL
            }.toString())
            exif.saveAttributes()
        }
        prepareReceiptPhoto(context, file, uprightReceiptCorners(corners, width, height, rotation))
    } catch (failure: Exception) { file.delete(); throw failure }
}

/** Keeps the full native photo as the original while OCR sees exactly the zoomed crop. */
internal suspend fun saveReceiptCaptureBitmap(context: Context, bitmap: Bitmap, rotation: Int, crop: Rect?, corners: FloatArray? = null): ReceiptScanPage =
    withContext(Dispatchers.IO) {
        val originalFile = newReceiptPhoto(context)
        var cropFile: File? = null
        var upright: Bitmap? = null
        var cropped: Bitmap? = null
        var uprightCrop: Bitmap? = null
        fun rotate(source: Bitmap): Bitmap = if (rotation == 0) source else Bitmap.createBitmap(
            source, 0, 0, source.width, source.height, Matrix().apply { postRotate(rotation.toFloat()) }, true
        )
        fun write(source: Bitmap, file: File) {
            file.outputStream().use { check(source.compress(Bitmap.CompressFormat.JPEG, 95, it)) }
        }
        try {
            upright = rotate(bitmap)
            write(upright, originalFile)
            val normalized = uprightReceiptCorners(corners, bitmap.width, bitmap.height, rotation, crop)
            if (crop == null) return@withContext prepareReceiptPhoto(context, originalFile, normalized)
            cropped = Bitmap.createBitmap(bitmap, crop.left, crop.top, crop.width(), crop.height())
            uprightCrop = rotate(cropped)
            val zoomFile = newReceiptPhoto(context)
            cropFile = zoomFile
            write(uprightCrop, zoomFile)
            val page = prepareReceiptPhoto(context, zoomFile, normalized)
            if (page.file != zoomFile) zoomFile.delete()
            ReceiptScanPage(page.file, originalFile)
        } catch (failure: Exception) {
            originalFile.delete()
            cropFile?.delete()
            throw failure
        } finally {
            listOfNotNull(upright, cropped, uprightCrop).distinct().filter { it !== bitmap }.forEach { it.recycle() }
        }
    }

/** Read QR codes and barcodes from receipt pages. */
internal suspend fun readReceiptCodes(pages: List<ReceiptScanPage>): List<String> =
    withContext(Dispatchers.Default) {
        val scanner = BarcodeScanning.getClient()
        try {
            pages.flatMap { page ->
                val bitmap = withContext(Dispatchers.IO) { decodeReceiptBitmap(page.file, maxEdge = 3200) }
                try {
                    scanner.process(InputImage.fromBitmap(bitmap, 0)).awaitResult()
                        .mapNotNull { receiptCode(it.url?.url ?: it.rawValue) }
                } finally {
                    bitmap.recycle()
                }
            }.distinct()
        } finally {
            scanner.close()
        }
    }

/** Copy and prepare a selected receipt photo. */
internal suspend fun importReceiptPhoto(context: Context, uri: Uri, prepare: Boolean = true): ReceiptScanPage =
    withContext(Dispatchers.IO) {
        val file = newReceiptPhoto(context)
        try {
            requireNotNull(context.contentResolver.openInputStream(uri)).use { input ->
                file.outputStream().use { output ->
                    val buffer = ByteArray(16 * 1024)
                    var total = 0L
                    while (true) {
                        ensureActive()
                        val size = input.read(buffer)
                        if (size < 0) break
                        total += size
                        require(total <= 50L * 1024 * 1024)
                        output.write(buffer, 0, size)
                    }
                }
            }
            receiptBitmapBounds(file)
            if (prepare) prepareReceiptPhoto(context, file) else ReceiptScanPage(file)
        } catch (failure: Exception) {
            file.delete()
            throw failure
        }
    }

private fun receiptBitmapBounds(file: File): BitmapFactory.Options =
    BitmapFactory.Options().apply {
        inJustDecodeBounds = true
        BitmapFactory.decodeFile(file.absolutePath, this)
        require(outWidth > 0 && outHeight > 0) { "Invalid receipt photo." }
    }

/** Load a receipt image at a suitable size. */
internal fun decodeReceiptBitmap(file: File, maxEdge: Int, forText: Boolean = false): Bitmap {
    val options = receiptBitmapBounds(file)
    val longest = maxOf(options.outWidth, options.outHeight)
    var sample = 1
    while (if (forText) {
        options.outWidth.toLong() * options.outHeight / sample / sample > minOf(12_600_000L, Runtime.getRuntime().maxMemory() / 16).coerceAtLeast(3_000_000L)
    } else longest / sample > maxEdge) sample *= 2
    options.inJustDecodeBounds = false
    options.inSampleSize = sample
    val bitmap = requireNotNull(BitmapFactory.decodeFile(file.absolutePath, options))
    val orientation = runCatching { ExifInterface(file.absolutePath) }.getOrNull()
    val rotation = orientation?.rotationDegrees ?: 0
    val flipped = orientation?.isFlipped == true
    if (!flipped && rotation == 0) return bitmap
    val transform = Matrix().apply {
        if (flipped) setScale(-1f, 1f)
        postRotate(rotation.toFloat())
    }
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, transform, true)
        .also { if (it !== bitmap) bitmap.recycle() }
}

/** Identify which receipt OCR reading is being used. */
internal enum class ReceiptOcrPass { STANDARD, CLEANED, MAGNIFIED, DETAIL }

/** Processes photos sequentially and retains text detail in narrow, long receipt images. */
internal suspend fun recognizeReceiptPages(
    pages: List<ReceiptScanPage>,
    pass: ReceiptOcrPass = ReceiptOcrPass.STANDARD
): List<ReceiptPageResult> =
    withContext(Dispatchers.Default) {
        val latin = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val chinese = TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
        val scanner = if (pass == ReceiptOcrPass.STANDARD) BarcodeScanning.getClient() else null
        try {
            pages.map { page ->
                ensureActive()
                val decoded = withContext(Dispatchers.IO) { decodeReceiptBitmap(page.file, maxEdge = 3200, forText = true) }
                var bitmap = decoded
                try {
                    bitmap = when (pass) {
                        ReceiptOcrPass.STANDARD, ReceiptOcrPass.DETAIL -> decoded
                        ReceiptOcrPass.CLEANED -> cleanReceiptForRecognition(decoded) { ensureActive() }
                        ReceiptOcrPass.MAGNIFIED -> magnifyReceiptText(decoded)
                    }
                    if (bitmap !== decoded) decoded.recycle()
                    if (pass == ReceiptOcrPass.DETAIL) {
                        val layout = readReceiptStrips(bitmap, latin, chinese)
                        return@map ReceiptPageResult(layout.text, emptyList(), layout.merchantHints)
                    }
                    val image = InputImage.fromBitmap(bitmap, 0)
                    val latinResult = readRecognition { latin.process(image).awaitResult() }
                    val chineseResult = readRecognition { chinese.process(image).awaitResult() }
                    val latinLayout = latinResult?.receiptLayout()
                    val chineseLayout = chineseResult?.receiptLayout()
                    val latinText = latinLayout?.text.orEmpty()
                    val chineseText = chineseLayout?.text.orEmpty()
                    val firstLayout = when {
                        prefersChineseReceiptText(latinText, chineseText) -> chineseLayout
                        latinText.isNotBlank() -> latinLayout
                        else -> chineseLayout
                    }
                    val fromChinese = firstLayout != null && firstLayout === chineseLayout
                    val selected = if (pass == ReceiptOcrPass.STANDARD && !firstLayout?.missingQuantities.isNullOrEmpty()) {
                        val reader = if (fromChinese) chinese else latin
                        val recognized = if (fromChinese) chineseResult else latinResult
                        val recovered = readMissingReceiptQuantities(bitmap, reader, firstLayout.missingQuantities)
                        if (recovered.isEmpty()) firstLayout else recognized?.receiptLayout(recovered) ?: firstLayout
                    } else firstLayout
                    val codes = try {
                        scanner?.process(image)?.awaitResult()?.mapNotNull { it.url?.url ?: it.rawValue }.orEmpty()
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        emptyList()
                    }
                    var text = selected?.text.orEmpty()
                    val parsed = ReceiptParser.parse(listOf(text))
                    if (pass == ReceiptOcrPass.STANDARD && parsed.time == null && (parsed.date != null || Regex("""\b(?:date|time|tarikh|masa)\b""", RegexOption.IGNORE_CASE).containsMatchIn(text))) {
                        val header = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, minOf((bitmap.height * 0.60).toInt(), bitmap.width * 2).coerceAtLeast(1))
                        val factor = minOf(3f, 2400f / header.width, kotlin.math.sqrt(3_000_000f / (header.width.toFloat() * header.height)))
                        val enlarged = if (factor > 1.1f) Bitmap.createScaledBitmap(header, (header.width * factor).toInt(), (header.height * factor).toInt(), true) else header
                        try {
                            val reader = if (fromChinese) chinese else latin
                            val retry = readRecognition { reader.process(InputImage.fromBitmap(enlarged, 0)).awaitResult() }?.receiptLayout()?.text.orEmpty()
                            val recovered = ReceiptParser.parse(listOf(retry))
                            recovered.time?.let { text += "\nTime: " + it }
                            if (parsed.date == null) recovered.date?.let { text += "\nDate: " + it }
                        } finally {
                            if (enlarged !== header) enlarged.recycle()
                            if (header !== bitmap) header.recycle()
                        }
                    }
                    if (pass == ReceiptOcrPass.STANDARD && fromChinese &&
                        parsed.total == null && parsed.subtotal != null
                    ) {
                        val summaryHeight = (bitmap.height * .45f).toInt().coerceAtLeast(1)
                        val footer = Bitmap.createBitmap(bitmap, 0, bitmap.height - summaryHeight, bitmap.width, summaryHeight)
                        try {
                            val enlarged = magnifyReceiptText(footer)
                            try {
                                val retry = readRecognition {
                                    chinese.process(InputImage.fromBitmap(enlarged, 0)).awaitResult()
                                }?.receiptLayout()?.text.orEmpty()
                                val recovered = ReceiptParser.parse(listOf(retry))
                                recovered.total?.let { text += "\nTotal " + it }
                            } finally {
                                if (enlarged !== footer) enlarged.recycle()
                            }
                        } finally {
                            if (footer !== bitmap) footer.recycle()
                        }
                    }
                    ReceiptPageResult(text, codes, selected?.merchantHints.orEmpty())
                } finally {
                    bitmap.recycle()
                }
            }
        } finally {
            scanner?.close()
            chinese.close()
            latin.close()
        }
    }

private fun magnifyReceiptText(bitmap: Bitmap): Bitmap {
    val pixelLimit = minOf(12_600_000L, Runtime.getRuntime().maxMemory() / 32)
    val scale = minOf(2f, kotlin.math.sqrt(pixelLimit / (bitmap.width.toFloat() * bitmap.height)))
    if (scale <= 1.1f) return bitmap
    return Bitmap.createScaledBitmap(bitmap, (bitmap.width * scale).toInt(), (bitmap.height * scale).toInt(), true)
}

private fun prefersChineseReceiptText(latin: String, chinese: String): Boolean =
    chinese.count { it in '\u3400'..'\u9FFF' } >= maxOf(2, (latin.count(Char::isLetter) * .08).toInt()) &&
        chinese.count(Char::isLetterOrDigit) >= latin.count(Char::isLetterOrDigit) * .8

private data class BoundedReceiptLine(val line: ReceiptTextFragment, val words: List<ReceiptTextFragment>)

private fun Text.boundedReceiptLines(): List<BoundedReceiptLine>? {
    return textBlocks.flatMap { it.lines }.map { line ->
        val fragment = receiptFragment(line.text, line.boundingBox, line.cornerPoints) ?: return null
        val parts = line.elements.mapNotNull { element ->
            receiptFragment(element.text, element.boundingBox, element.cornerPoints)
        }
        if (parts.size != line.elements.size || parts.isEmpty()) return@map BoundedReceiptLine(fragment, listOf(fragment))
        val sign = line.text.trimEnd().lastOrNull()
        val last = parts.last()
        val words = if ((sign == '-' || sign == '−') && last.text.lastOrNull()?.isDigit() == true) {
            parts.dropLast(1) + last.copy(text = last.text + sign)
        } else parts
        BoundedReceiptLine(fragment, words)
    }
}

private fun Text.receiptLayout(recovered: List<ReceiptTextFragment> = emptyList()): ReceiptOcrLayout {
    val lines = boundedReceiptLines() ?: return ReceiptOcrLayout(text, emptyList())
    return receiptOcrLayout(lines.map { it.line }, lines.flatMap { it.words } + recovered)
}

/** Reads overlapping areas of the original pixels and keeps each row in its full-page position. */
private suspend fun readReceiptStrips(
    bitmap: Bitmap,
    latin: TextRecognizer,
    chinese: TextRecognizer
): ReceiptOcrLayout {
    val stripHeight = bitmap.width.coerceIn(720, 1500).coerceAtLeast(bitmap.height / 6)
    val overlap = (stripHeight / 7).coerceAtLeast(64)
    val lines = mutableListOf<ReceiptTextFragment>()
    val words = mutableListOf<ReceiptTextFragment>()
    for (start in 0 until bitmap.height step stripHeight) {
        currentCoroutineContext().ensureActive()
        val end = minOf(start + stripHeight, bitmap.height)
        val top = maxOf(0, start - overlap)
        val bottom = minOf(bitmap.height, end + overlap)
        val crop = Bitmap.createBitmap(bitmap, 0, top, bitmap.width, bottom - top)
        try {
            val detail = magnifyReceiptText(crop)
            try {
                val image = InputImage.fromBitmap(detail, 0)
                val latinResult = readRecognition { latin.process(image).awaitResult() }
                val chineseResult = readRecognition { chinese.process(image).awaitResult() }
                val reading = if (prefersChineseReceiptText(latinResult?.text.orEmpty(), chineseResult?.text.orEmpty())) {
                    chineseResult
                } else latinResult?.takeIf { it.text.isNotBlank() } ?: chineseResult
                val scale = crop.height.toDouble() / detail.height
                val widthScale = crop.width.toDouble() / detail.width
                fun restore(fragment: ReceiptTextFragment) = fragment.copy(
                    y = fragment.y * scale + top, height = fragment.height * scale,
                    x = fragment.x * widthScale, width = fragment.width * widthScale
                )
                for (bounded in reading?.boundedReceiptLines().orEmpty()) {
                    val line = restore(bounded.line)
                    if (line.y >= start && line.y < end) {
                        lines += line
                        words += bounded.words.map(::restore)
                    }
                }
            } finally {
                if (detail !== crop) detail.recycle()
            }
        } finally {
            if (crop !== bitmap) crop.recycle()
        }
    }
    val layout = receiptOcrLayout(lines, words)
    if (layout.missingQuantities.isEmpty()) return layout
    val recovered = readMissingReceiptQuantities(bitmap, latin, layout.missingQuantities)
    return if (recovered.isEmpty()) layout else receiptOcrLayout(lines, words + recovered)
}

private val isolatedQuantity = Regex("""[1-9]\d{0,2}(?:[.,]\d{1,3})?""")

private suspend fun readMissingReceiptQuantities(
    bitmap: Bitmap,
    reader: TextRecognizer,
    spots: List<ReceiptTextFragment>
): List<ReceiptTextFragment> = buildList {
    for (spot in spots.take(12)) {
        currentCoroutineContext().ensureActive()
        val halfWidth = maxOf(spot.height * 1.25, spot.width)
        val halfHeight = spot.height
        val left = (spot.x - halfWidth).toInt().coerceIn(0, bitmap.width - 1)
        val right = (spot.x + halfWidth).toInt().coerceIn(left + 1, bitmap.width)
        val top = (spot.y - halfHeight).toInt().coerceIn(0, bitmap.height - 1)
        val bottom = (spot.y + halfHeight).toInt().coerceIn(top + 1, bitmap.height)
        val crop = Bitmap.createBitmap(bitmap, left, top, right - left, bottom - top)
        try {
            val enlarged = Bitmap.createScaledBitmap(crop, crop.width * 4, crop.height * 4, true)
            try {
                val value = readRecognition { reader.process(InputImage.fromBitmap(enlarged, 0)).awaitResult() }
                    ?.text?.trim()
                if (value != null && isolatedQuantity.matches(value)) add(spot.copy(text = value))
            } finally {
                if (enlarged !== crop) enlarged.recycle()
            }
        } finally {
            if (crop !== bitmap) crop.recycle()
        }
    }
}

private fun receiptFragment(text: String, bounds: Rect?, corners: Array<android.graphics.Point>?): ReceiptTextFragment? {
    bounds ?: return null
    if (corners == null || corners.size != 4) {
        return ReceiptTextFragment(
            text, bounds.exactCenterX().toDouble(), bounds.exactCenterY().toDouble(),
            bounds.width().toDouble(), bounds.height().toDouble().coerceAtLeast(1.0), 0.0
        )
    }
    fun distance(a: Int, b: Int) = hypot(
        (corners[a].x - corners[b].x).toDouble(), (corners[a].y - corners[b].y).toDouble()
    )
    return ReceiptTextFragment(
        text, corners.map { it.x }.average(), corners.map { it.y }.average(),
        distance(0, 1), ((distance(0, 3) + distance(1, 2)) / 2).coerceAtLeast(1.0),
        atan2((corners[1].y - corners[0].y).toDouble(), (corners[1].x - corners[0].x).toDouble())
    )
}

private suspend fun readRecognition(read: suspend () -> Text): Text? = try {
    read()
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (_: Exception) {
    null
}

/** Wait for an Android task to finish. */
internal suspend fun <T> Task<T>.awaitResult(): T {
    val value = suspendCoroutine { continuation ->
        addOnCompleteListener { task ->
            when {
                task.isCanceled -> continuation.resumeWithException(CancellationException("Recognition cancelled."))
                task.isSuccessful -> continuation.resume(task.result)
                else -> continuation.resumeWithException(task.exception ?: IllegalStateException("Recognition failed."))
            }
        }
    }
    currentCoroutineContext().ensureActive()
    return value
}

/** Clean and validate a scanned receipt code. */
internal fun receiptCode(value: String?): String? =
    value?.trim()?.takeIf { it.isNotEmpty() && it.length <= 2048 && it.none(Char::isISOControl) }
