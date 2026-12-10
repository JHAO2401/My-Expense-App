package com.example.myexpenseapp.ui.screens

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.pow
import kotlin.math.roundToInt

/** Correct local paper illumination while keeping ink contrast and coloured logos. Pixels only, no text synthesis. */
internal fun enhanceReceiptBitmap(bitmap: Bitmap, checkCancelled: () -> Unit = {}) {
    if (bitmap.width < 16 || bitmap.height < 16) return
    val tile = 128
    val columns = (bitmap.width + tile - 1) / tile
    val rows = (bitmap.height + tile - 1) / tile
    val histograms = Array(columns * rows) { IntArray(256) }
    val global = IntArray(256)
    val row = IntArray(bitmap.width)
    fun gray(color: Int) = (Color.red(color) * 77 + Color.green(color) * 150 + Color.blue(color) * 29) shr 8
    for (y in 0 until bitmap.height step 3) {
        if (y % 24 == 0) checkCancelled()
        bitmap.getPixels(row, 0, bitmap.width, 0, y, bitmap.width, 1)
        for (x in row.indices step 3) {
            val color = row[x]
            if (maxOf(Color.red(color), Color.green(color), Color.blue(color)) -
                minOf(Color.red(color), Color.green(color), Color.blue(color)) > 60) continue
            val value = gray(color)
            histograms[(y / tile) * columns + x / tile][value]++
            global[value]++
        }
    }
    fun paper(histogram: IntArray): Int? {
        val count = histogram.sum()
        if (count < 8) return null
        var total = 0
        for (value in 0..255) {
            total += histogram[value]
            if (total >= count * .88) return value
        }
        return null
    }
    val fallback = paper(global) ?: return
    if (fallback < 70) return
    val background = histograms.map { paper(it) ?: fallback }
    val tone = IntArray(256 * 256) { index ->
        val illumination = index / 256
        val luminance = index % 256
        if (illumination < 70) luminance else
            (235 * (luminance.toDouble() / illumination).coerceAtMost(1.15).pow(1.35)).roundToInt().coerceIn(0, 245)
    }
    for (y in 0 until bitmap.height) {
        if (y % 24 == 0) checkCancelled()
        bitmap.getPixels(row, 0, bitmap.width, 0, y, bitmap.width, 1)
        val gy = (y.toFloat() / tile - .5f).coerceIn(0f, (rows - 1).toFloat())
        val top = gy.toInt(); val bottom = minOf(top + 1, rows - 1); val fy = gy - top
        for (x in row.indices) {
            val color = row[x]
            val red = Color.red(color); val green = Color.green(color); val blue = Color.blue(color)
            if (maxOf(red, green, blue) - minOf(red, green, blue) > 60) continue
            val gx = (x.toFloat() / tile - .5f).coerceIn(0f, (columns - 1).toFloat())
            val left = gx.toInt(); val right = minOf(left + 1, columns - 1); val fx = gx - left
            val upper = background[top * columns + left] * (1 - fx) + background[top * columns + right] * fx
            val lower = background[bottom * columns + left] * (1 - fx) + background[bottom * columns + right] * fx
            val illumination = (upper * (1 - fy) + lower * fy).roundToInt().coerceIn(0, 255)
            val luminance = gray(color)
            val delta = tone[illumination * 256 + luminance] - luminance
            row[x] = Color.argb(Color.alpha(color), (red + delta).coerceIn(0, 255), (green + delta).coerceIn(0, 255), (blue + delta).coerceIn(0, 255))
        }
        bitmap.setPixels(row, 0, bitmap.width, 0, y, bitmap.width, 1)
    }
}
