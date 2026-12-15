package com.example.myexpenseapp.ui.screens

import android.graphics.Bitmap
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Reject a partial-sheet crop when it would drop text or a printed code. */
internal fun clearCropContains(corners: FloatArray, rect: ClearReceiptRect): Boolean {
    if (corners.size != 8) return false
    val points = listOf(rect.left to rect.top, rect.right to rect.top, rect.right to rect.bottom, rect.left to rect.bottom)
    val tolerance = abs((corners[2] - corners[0]) * (corners[7] - corners[1])) * .015
    return points.all { (x, y) ->
        val sides = (0..3).map { edge ->
            val next = (edge + 1) % 4
            val ax = corners[edge * 2]; val ay = corners[edge * 2 + 1]
            val bx = corners[next * 2]; val by = corners[next * 2 + 1]
            (bx - ax) * (y - ay) - (by - ay) * (x - ax)
        }
        sides.all { it >= -tolerance } || sides.all { it <= tolerance }
    }
}

/** Owns its result. A measured paper outline can remove the table/background, never the source file. */
internal fun prepareClearReceiptPaper(
    source: Bitmap, text: List<ScanTextPiece>, codes: List<ClearReceiptRect>, checkCancelled: () -> Unit = {}
): Bitmap {
    val detected = receiptPaperCorners(source, checkCancelled)
    val corners = detected?.takeIf { candidate ->
        validReceiptCorners(candidate, source.width, source.height) &&
            codes.all { code -> clearCropContains(candidate, code) } &&
            text.all { part -> clearCropContains(candidate, part.clearBounds()) }
    }
    val paper = if (corners != null) tidyReceiptBitmap(source, corners, checkCancelled)
        else checkNotNull(source.copy(Bitmap.Config.ARGB_8888, true))
    try {
        // Small imported pictures need enough pixels for crisp new glyphs; very long scans stay bounded.
        val factor = minOf(2.5, maxOf(1.0, 1200.0 / paper.width), 8192.0 / maxOf(paper.width, paper.height),
            sqrt(8_000_000.0 / (paper.width.toDouble() * paper.height)))
        if (abs(factor - 1) < .01) return paper
        val scaled = Bitmap.createScaledBitmap(paper, (paper.width * factor).roundToInt().coerceAtLeast(1),
            (paper.height * factor).roundToInt().coerceAtLeast(1), true)
        if (scaled !== paper) paper.recycle()
        return scaled
    } catch (failure: Throwable) { paper.recycle(); throw failure }
}

/** Improve dark text on the receipt image. */
internal fun improveClearReceiptInk(source: Bitmap, checkCancelled: () -> Unit = {}): Bitmap {
    val output = checkNotNull(source.copy(Bitmap.Config.ARGB_8888, true))
    try {
        enhanceReceiptBitmap(output, checkCancelled)
        return output
    } catch (failure: Throwable) { output.recycle(); throw failure }
}
