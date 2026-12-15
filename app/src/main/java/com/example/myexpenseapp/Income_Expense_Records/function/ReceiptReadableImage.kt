package com.example.myexpenseapp.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.myexpenseapp.data.preferences.tr
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** Store readable receipt content and its rendered pages. */
internal data class ReadableScanResult(val document: ReadableScanDocument, val pages: List<File>)

/** Reads observed text without changing the scan or generating a substitute receipt image. */
internal suspend fun recognizeReadableScan(files: List<File>): ReadableScanDocument = withContext(Dispatchers.Default) {
    val latin = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    val chinese = TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
    var best = emptyList<ScanTextPiece>()
    fun score(pieces: List<ScanTextPiece>) = pieces.sumOf { it.text.count(Char::isLetterOrDigit) * (.25 + .75 * it.confidence.coerceIn(0f, 1f)) }
    try {
        for (file in files.distinct()) {
            ensureActive()
            var bitmap: Bitmap? = null
            try {
                val source = withContext(Dispatchers.IO) { decodeReceiptBitmap(file, 3600, forText = true) }
                bitmap = source
                val input = InputImage.fromBitmap(source, 0)
                val western = latin.process(input).awaitResult().scanTextPieces()
                val cjk = chinese.process(input).awaitResult().scanTextPieces()
                val candidates = if (cjk.sumOf { piece -> piece.text.count { it in '\u3400'..'\u9FFF' } } >= 2) listOf(western, cjk) else listOf(western)
                for (candidate in candidates) if (score(candidate) > score(best)) best = candidate
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Try the other preserved version if this file cannot be read.
            } finally { bitmap?.recycle() }
        }
    } finally { latin.close(); chinese.close() }
    val document = readableScanDocument(best)
    if (document.rows.isEmpty()) throw IllegalStateException("No readable text was detected.")
    document
}

/** Export helper; the photo viewer uses the observed text directly. */
internal suspend fun buildReadableScan(context: Context, files: List<File>): ReadableScanResult {
    val document = recognizeReadableScan(files)
    return ReadableScanResult(document, renderReadableScan(context, document))
}

private data class ReadableCellLayout(val left: Float, val layout: StaticLayout)
private data class ReadableRowLayout(val cells: List<ReadableCellLayout>, val lines: Int, val review: Boolean)
private data class ReadableSlice(val row: ReadableRowLayout, val offset: Int, val lines: Int, val y: Int)

/** Bounded pages keep long receipts detailed without allocating a single enormous bitmap. */
internal suspend fun renderReadableScan(context: Context, document: ReadableScanDocument): List<File> = withContext(Dispatchers.Default) {
    require(document.rows.isNotEmpty())
    val width = 1000
    val pageHeight = 2000
    val margin = 48
    val contentWidth = width - margin * 2
    val lineHeight = 64
    val rows = document.rows.map { row ->
        val layouts = row.cells.mapIndexed { index, cell ->
            val left = (cell.left * contentWidth).toInt().coerceIn(0, contentWidth - 60)
            val next = row.cells.getOrNull(index + 1)?.left?.times(contentWidth)?.toInt() ?: contentWidth
            val available = (next - left - if (index == row.cells.lastIndex) 0 else 16).coerceAtLeast(60)
            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(20, 23, 31)
                textSize = 48f
                typeface = if (row.heading) Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) else Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            val layout = StaticLayout.Builder.obtain(cell.text, 0, cell.text.length, paint, available)
                .setAlignment(if (index > 0 && cell.text.any(Char::isDigit)) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL).setIncludePad(false)
                .setLineSpacing(lineHeight - paint.fontSpacing, 1f).build()
            ReadableCellLayout((margin + left).toFloat(), layout)
        }
        ReadableRowLayout(layouts, layouts.maxOfOrNull { it.layout.lineCount }?.coerceAtLeast(1) ?: 1, row.needsReview)
    }
    val pages = mutableListOf<MutableList<ReadableSlice>>(mutableListOf())
    var y = 240
    for (row in rows) {
        var offset = 0
        while (offset < row.lines) {
            var room = (pageHeight - 100 - y - 24) / lineHeight
            if (room < 1) { pages.add(mutableListOf()); y = 240; room = (pageHeight - 100 - y - 24) / lineHeight }
            val count = minOf(room, row.lines - offset)
            pages.last().add(ReadableSlice(row, offset, count, y))
            y += count * lineHeight + 24
            offset += count
        }
    }
    val outputs = mutableListOf<File>()
    var complete = false
    try {
        for ((pageIndex, slices) in pages.withIndex()) {
            currentCoroutineContext().ensureActive()
            val bitmap = Bitmap.createBitmap(width, pageHeight, Bitmap.Config.ARGB_8888)
            try {
                val canvas = Canvas(bitmap)
                canvas.drawColor(Color.WHITE)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG)
                paint.color = Color.rgb(76, 58, 170); paint.textSize = 52f; paint.typeface = Typeface.DEFAULT_BOLD
                canvas.drawText(tr("Detected text", "清晰文字图"), margin.toFloat(), 90f, paint)
                paint.typeface = Typeface.DEFAULT; paint.textSize = 25f; paint.color = Color.rgb(70, 74, 88)
                canvas.drawText(tr("Detected text only · compare with the original photo", "仅重排识别到的文字 · 请与原图核对"), margin.toFloat(), 138f, paint)
                paint.color = Color.rgb(155, 89, 0)
                canvas.drawText(
                    if (document.reviewCount > 0) tr("Highlighted rows need checking", "浅黄色行需要核对")
                    else tr("Recognition can make mistakes. Verify names and numbers.", "识别可能有误，请核对名称和数值。"),
                    margin.toFloat(), 181f, paint
                )
                for (slice in slices) {
                    val bottom = slice.y + slice.lines * lineHeight
                    if (slice.row.review) {
                        paint.color = Color.rgb(255, 246, 214)
                        canvas.drawRect(28f, slice.y - 8f, width - 28f, bottom + 8f, paint)
                    }
                    canvas.save()
                    canvas.clipRect(margin, slice.y - 2, width - margin, bottom + 2)
                    for (cell in slice.row.cells) {
                        canvas.save()
                        canvas.translate(cell.left, (slice.y - slice.offset * lineHeight).toFloat())
                        cell.layout.draw(canvas)
                        canvas.restore()
                    }
                    canvas.restore()
                    paint.color = Color.rgb(225, 227, 235); paint.strokeWidth = 1f
                    canvas.drawLine(margin.toFloat(), bottom + 13f, (width - margin).toFloat(), bottom + 13f, paint)
                }
                paint.color = Color.rgb(90, 94, 108); paint.textSize = 24f; paint.typeface = Typeface.DEFAULT
                canvas.drawText(tr("Page", "第") + " " + (pageIndex + 1) + " / " + pages.size + tr(" · Text reconstruction", " · 文字重排图"), margin.toFloat(), pageHeight - 38f, paint)
                val output = withContext(Dispatchers.IO) { File.createTempFile("receipt-readable-", ".png", context.cacheDir) }
                outputs.add(output)
                withContext(Dispatchers.IO) { output.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) } }
            } finally { bitmap.recycle() }
        }
        complete = true
        outputs
    } finally { if (!complete) outputs.forEach { it.delete() } }
}
