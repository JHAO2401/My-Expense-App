package com.example.myexpenseapp.ui.screens

import android.graphics.Bitmap
import android.graphics.Color

/** Straighten and clean an OCR copy while keeping the saved photo intact. */
internal fun cleanReceiptForRecognition(source: Bitmap, checkCancelled: () -> Unit): Bitmap {
    val paper = prepareClearReceiptPaper(source, emptyList(), emptyList(), checkCancelled)
    return try { clearReceiptRecognitionImage(paper, checkCancelled) }
    finally { paper.recycle() }
}

/** Suppress LCD subpixel mesh for OCR without replacing any letters or touching the retained artwork. */
internal fun clearReceiptRecognitionImage(source: Bitmap, checkCancelled: () -> Unit = {}): Bitmap {
    val width = source.width; val height = source.height
    val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    var above = IntArray(width)
    var current = IntArray(width)
    var below = IntArray(width)
    val row = IntArray(width)
    fun read(target: IntArray, y: Int) {
        source.getPixels(target, 0, width, 0, y.coerceIn(0, height - 1), width, 1)
        for (x in target.indices) {
            val color = target[x]
            target[x] = (Color.red(color) * 77 + Color.green(color) * 150 + Color.blue(color) * 29) shr 8
        }
    }
    try {
        read(above, 0); read(current, 0); read(below, 1)
        for (y in 0 until height) {
            if (y % 24 == 0) checkCancelled()
            for (x in 0 until width) {
                val left = (x - 1).coerceAtLeast(0); val right = (x + 1).coerceAtMost(width - 1)
                val gray = (above[left] + above[x] * 2 + above[right] +
                    current[left] * 2 + current[x] * 4 + current[right] * 2 +
                    below[left] + below[x] * 2 + below[right]) / 16
                row[x] = Color.rgb(gray, gray, gray)
            }
            output.setPixels(row, 0, width, 0, y, width, 1)
            val spare = above; above = current; current = below; below = spare
            read(below, y + 2)
        }
        enhanceReceiptBitmap(output, checkCancelled)
        return output
    } catch (failure: Throwable) { output.recycle(); throw failure }
}
