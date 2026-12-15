package com.example.myexpenseapp.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.CancellationException

/** Uses measured word baselines to flatten mild page curl without redrawing/inventing letters. */
internal suspend fun flattenReceiptText(source: Bitmap): Bitmap {
    val reader = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    try {
        val text = reader.process(InputImage.fromBitmap(source, 0)).awaitResult()
        val curves = receiptCurvesFromText(text, source.width)
        return dewarpReceiptBitmap(source, curves) ?: source
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        return source
    } finally {
        reader.close()
    }
}

private data class ReceiptWordBaseline(val point: ReceiptBaselinePoint, val height: Float, val left: Float, val right: Float)

/** Estimate curved text lines in the receipt image. */
internal fun receiptCurvesFromText(text: Text, width: Int): List<ReceiptLineCurve> {
    val lines = text.textBlocks.flatMap { it.lines }
    val wordsByLine = lines.map { line ->
        line.elements.mapNotNull { element ->
            val corners = element.cornerPoints?.takeIf { it.size == 4 } ?: return@mapNotNull null
            val bounds = element.boundingBox ?: return@mapNotNull null
            if (element.text.length < 2 || bounds.height() <= 0) return@mapNotNull null
            ReceiptWordBaseline(
                ReceiptBaselinePoint((corners[2].x + corners[3].x) / 2f, (corners[2].y + corners[3].y) / 2f),
                bounds.height().toFloat(), bounds.left.toFloat(), bounds.right.toFloat()
            )
        }
    }
    fun fit(words: List<ReceiptWordBaseline>): ReceiptLineCurve? {
        if (words.size < 4) return null
        val median = words.map { it.height }.sorted()[words.size / 2]
        return fitReceiptLineCurve(words.filter { it.height in median * .65f..median * 1.4f }.map { it.point }, width, median)
    }
    // Curled words are often separate OCR lines/columns. Rejoin spatially, excluding overlapping
    // words from neighbouring rows; a noisy grouping then fails the residual/coverage checks.
    val groups = mutableListOf<MutableList<ReceiptWordBaseline>>()
    for (word in wordsByLine.flatten().sortedBy { it.point.y }) {
        val group = groups.filter { row ->
            val medianHeight = row.map { it.height }.sorted()[row.size / 2]
            val center = row.map { it.point.y }.average()
            word.height in medianHeight * .65f..medianHeight * 1.4f &&
                kotlin.math.abs(word.point.y - center) < medianHeight * 1.5f &&
                row.none { other ->
                    minOf(word.right, other.right) - maxOf(word.left, other.left) > minOf(word.right - word.left, other.right - other.left) * .2f
                }
        }.minByOrNull { row -> kotlin.math.abs(word.point.y - row.map { it.point.y }.average()) }
        if (group == null) groups.add(mutableListOf(word)) else group.add(word)
    }
    return (groups.mapNotNull(::fit) + wordsByLine.mapNotNull(::fit)).sortedBy { it.y }
}

/** Flatten the receipt using the detected text curves. */
internal fun dewarpReceiptBitmap(source: Bitmap, curves: List<ReceiptLineCurve>): Bitmap? {
    val columns = 32
    val rows = 64
    val vertices = receiptDewarpVertices(source.width, source.height, curves, columns, rows) ?: return null
    val result = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
    try {
        Canvas(result).apply {
            drawColor(Color.WHITE)
            drawBitmapMesh(source, columns, rows, vertices, 0, null, 0, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        }
        return result
    } catch (failure: Throwable) {
        result.recycle()
        throw failure
    }
}
