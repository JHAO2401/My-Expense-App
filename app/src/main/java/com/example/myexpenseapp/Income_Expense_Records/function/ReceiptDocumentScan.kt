package com.example.myexpenseapp.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import java.io.File
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** Prepares a local copy without replacing the captured/imported source. */
internal suspend fun prepareReceiptPhoto(context: Context, source: File, normalizedCorners: FloatArray? = null): ReceiptScanPage =
    withContext(Dispatchers.Default) {
        var output: File? = null
        var original: Bitmap? = null
        var prepared: Bitmap? = null
        try {
            val job = currentCoroutineContext()
            original = decodeReceiptBitmap(source, 3600, forText = true)
            val corners = normalizedCorners?.let { values ->
                FloatArray(values.size) { index -> values[index] * if (index % 2 == 0) original.width else original.height }
            }
            prepared = tidyReceiptBitmap(original, corners) { job.ensureActive() }
            original.recycle()
            original = null
            enhanceReceiptBitmap(prepared) { job.ensureActive() }
            val flat = flattenReceiptText(prepared)
            if (flat !== prepared) {
                prepared.recycle()
                prepared = flat
            }
            output = newReceiptPhoto(context)
            withContext(Dispatchers.IO) {
                output.outputStream().use { check(prepared.compress(Bitmap.CompressFormat.JPEG, 95, it)) }
            }
            ReceiptScanPage(output, source)
        } catch (cancelled: CancellationException) {
            output?.delete()
            throw cancelled
        } catch (_: Exception) {
            output?.delete()
            ReceiptScanPage(source)
        } finally {
            prepared?.recycle()
            original?.recycle()
        }
    }

/** Conservative paper detection: uncertain boundaries keep the complete frame. */
internal fun tidyReceiptBitmap(source: Bitmap, suppliedCorners: FloatArray? = null, checkCancelled: () -> Unit = {}): Bitmap {
    val corners = suppliedCorners?.takeIf { validReceiptCorners(it, source.width, source.height) } ?: receiptPaperCorners(source, checkCancelled)
    fun side(a: Int, b: Int): Double = if (corners == null) 0.0 else hypot(
        (corners[a * 2] - corners[b * 2]).toDouble(), (corners[a * 2 + 1] - corners[b * 2 + 1]).toDouble()
    )
    val requestedWidth = if (corners == null) source.width.toDouble() else (side(0, 1) + side(3, 2)) / 2
    val requestedHeight = if (corners == null) source.height.toDouble() else (side(0, 3) + side(1, 2)) / 2
    val pixelBudget = min(8_000_000.0, Runtime.getRuntime().maxMemory() / 24.0).coerceAtLeast(3_000_000.0)
    val factor = min(1.0, sqrt(pixelBudget / (requestedWidth * requestedHeight)))
    val width = (requestedWidth * factor).roundToInt().coerceAtLeast(1)
    val height = (requestedHeight * factor).roundToInt().coerceAtLeast(1)
    val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    try {
        val canvas = Canvas(result)
        canvas.drawColor(Color.WHITE)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        val transform = Matrix()
        if (corners != null && transform.setPolyToPoly(
                corners, 0, floatArrayOf(0f, 0f, width.toFloat(), 0f, width.toFloat(), height.toFloat(), 0f, height.toFloat()), 0, 4
            )) {
            canvas.drawBitmap(source, transform, paint)
        } else {
            canvas.drawBitmap(source, null, Rect(0, 0, width, height), paint)
        }
        // Preserve the photographed RGB values: brightening washes out faint thermal ink.
        return result
    } catch (failure: Throwable) {
        result.recycle()
        throw failure
    }
}

/** Find the four edges of the receipt paper. */
internal fun receiptPaperCorners(source: Bitmap, checkCancelled: () -> Unit = {}): FloatArray? {
    val factor = min(1.0, 512.0 / max(source.width, source.height))
    val width = (source.width * factor).roundToInt().coerceAtLeast(1)
    val height = (source.height * factor).roundToInt().coerceAtLeast(1)
    val sample = Bitmap.createScaledBitmap(source, width, height, true)
    val pixels = IntArray(width * height)
    sample.getPixels(pixels, 0, width, 0, 0, width, height)
    if (sample !== source) sample.recycle()
    val histogram = IntArray(256)
    val gray = IntArray(pixels.size)
    val neutral = BooleanArray(pixels.size)
    for (index in pixels.indices) {
        val color = pixels[index]
        gray[index] = (Color.red(color) * 77 + Color.green(color) * 150 + Color.blue(color) * 29) shr 8
        histogram[gray[index]]++
        val brightest = maxOf(Color.red(color), Color.green(color), Color.blue(color))
        val darkest = minOf(Color.red(color), Color.green(color), Color.blue(color))
        neutral[index] = brightest - darkest <= max(35, (brightest * .32).toInt())
    }
    val meanSum = histogram.indices.sumOf { it.toLong() * histogram[it] }
    var count = 0L; var sum = 0L; var best = 0.0; var split = 128
    for (level in 0..254) {
        count += histogram[level]
        sum += level.toLong() * histogram[level]
        val other = pixels.size - count
        if (count == 0L || other == 0L) continue
        val difference = sum.toDouble() / count - (meanSum - sum).toDouble() / other
        val variance = count.toDouble() * other * difference * difference
        if (variance > best) { best = variance; split = level }
    }
    fun percentile(fraction: Double): Int {
        var total = 0
        for (level in histogram.indices) {
            total += histogram[level]
            if (total >= pixels.size * fraction) return level
        }
        return 255
    }
    // Test both light and slightly darker sheets, including cream paper on a white surface.
    val thresholds = listOf(
        (split + 8).coerceIn(80, 235),
        ((percentile(.10) + percentile(.90)) / 2).coerceIn(80, 250),
        ((percentile(.02) + percentile(.98)) / 2).coerceIn(80, 250),
        percentile(.75).coerceIn(140, 245),
        percentile(.90).coerceIn(160, 250)
    ).distinct()
    var bestQuad: FloatArray? = null
    var bestArea = 0.0
    val queue = IntArray(pixels.size)
    val neighbours = IntArray(4)
    for (threshold in thresholds) for (light in listOf(true, false)) {
        checkCancelled()
        val mask = closeReceiptPaperMask(BooleanArray(pixels.size) { index ->
            neutral[index] && if (light) gray[index] >= threshold else gray[index] in 60..threshold
        }, width, height, checkCancelled)
        val visited = BooleanArray(pixels.size)
        for (start in pixels.indices) {
            if (start % (width * 32) == 0) checkCancelled()
            if (visited[start] || !mask[start]) continue
            var read = 0; var write = 1; var touches = 0; var graySum = 0L
            val minY = IntArray(width) { height }
            val maxY = IntArray(width) { -1 }
            queue[0] = start; visited[start] = true
            while (read < write) {
                val point = queue[read++]
                val x = point % width; val y = point / width
                minY[x] = min(minY[x], y); maxY[x] = max(maxY[x], y)
                graySum += gray[point]
                if (x == 0) touches = touches or 1
                if (y == 0) touches = touches or 2
                if (x == width - 1) touches = touches or 4
                if (y == height - 1) touches = touches or 8
                if (read % 4096 == 0) checkCancelled()
                neighbours[0] = if (x > 0) point - 1 else -1
                neighbours[1] = if (x < width - 1) point + 1 else -1
                neighbours[2] = if (y > 0) point - width else -1
                neighbours[3] = if (y < height - 1) point + width else -1
                for (next in neighbours) if (next >= 0 && !visited[next] && mask[next]) {
                    visited[next] = true; queue[write++] = next
                }
            }
            if (write < pixels.size * .025 || write > pixels.size * .97 || Integer.bitCount(touches) >= 2 || graySum / write < 100) continue
            val boundary = buildList {
                for (x in 0 until width) if (maxY[x] >= 0) {
                    add(ReceiptBoundaryPoint(x.toFloat(), minY[x].toFloat()))
                    add(ReceiptBoundaryPoint(x.toFloat(), maxY[x].toFloat()))
                }
            }
            val quad = receiptBoundaryQuad(boundary, width, height, write) ?: continue
            val area = abs((0..3).sumOf { i ->
                val a = i * 2; val b = ((i + 1) % 4) * 2
                (quad[a] * quad[b + 1] - quad[b] * quad[a + 1]).toDouble()
            }) / 2
            if (area > bestArea) { bestQuad = quad; bestArea = area }
        }
    }
    return bestQuad?.let { quad ->
        FloatArray(8) { index -> quad[index] * if (index % 2 == 0) source.width.toFloat() / width else source.height.toFloat() / height }
    }
}

/** Bridges thin fold shadows and printed rules so one crumpled sheet remains one boundary. */
private fun closeReceiptPaperMask(mask: BooleanArray, width: Int, height: Int, checkCancelled: () -> Unit): BooleanArray {
    val radius = 3
    fun filter(source: BooleanArray, dilate: Boolean): BooleanArray {
        val stride = width + 1
        val integral = IntArray(stride * (height + 1))
        for (y in 0 until height) {
            if (y % 32 == 0) checkCancelled()
            var row = 0
            for (x in 0 until width) {
                if (source[y * width + x]) row++
                integral[(y + 1) * stride + x + 1] = integral[y * stride + x + 1] + row
            }
        }
        return BooleanArray(source.size) { index ->
            val x = index % width; val y = index / width
            val left = max(0, x - radius); val right = min(width, x + radius + 1)
            val top = max(0, y - radius); val bottom = min(height, y + radius + 1)
            val count = integral[bottom * stride + right] - integral[top * stride + right] - integral[bottom * stride + left] + integral[top * stride + left]
            if (dilate) count > 0 else count == (right - left) * (bottom - top)
        }
    }
    return filter(filter(mask, true), false)
}

/** Check that the detected receipt area is usable. */
internal fun validReceiptCorners(points: FloatArray, width: Int, height: Int): Boolean {
    if (points.size != 8 || points.indices.any { !points[it].isFinite() || points[it] !in 0f..(if (it % 2 == 0) width else height).toFloat() }) return false
    val cross = (0..3).map { i ->
        val a = i * 2; val b = ((i + 1) % 4) * 2; val c = ((i + 2) % 4) * 2
        (points[b] - points[a]) * (points[c + 1] - points[b + 1]) - (points[b + 1] - points[a + 1]) * (points[c] - points[b])
    }
    if (!cross.all { it > 0 } && !cross.all { it < 0 }) return false
    val area = abs((0..3).sumOf { i ->
        val a = i * 2; val b = ((i + 1) % 4) * 2
        (points[a] * points[b + 1] - points[b] * points[a + 1]).toDouble()
    }) / 2
    return area > width.toDouble() * height * .04
}

