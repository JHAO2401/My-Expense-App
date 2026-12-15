package com.example.myexpenseapp.ui.screens

import android.graphics.Bitmap
import android.graphics.Color as PixelColor
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material.icons.outlined.ZoomOut
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import com.example.myexpenseapp.ui.components.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.example.myexpenseapp.ui.components.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.preferences.tr
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch

/** Small, bounded ink sharpening. Never moves, transcribes, crops or whitens document content. */
internal fun sharpenReceiptDetails(bitmap: Bitmap, checkCancelled: () -> Unit = {}) {
    require(bitmap.isMutable)
    val width = bitmap.width
    if (width < 3 || bitmap.height < 3) return
    var above = IntArray(width)
    var current = IntArray(width)
    var below = IntArray(width)
    val output = IntArray(width)
    bitmap.getPixels(above, 0, width, 0, 0, width, 1)
    bitmap.getPixels(current, 0, width, 0, 1, width, 1)
    bitmap.getPixels(below, 0, width, 0, 2, width, 1)
    fun gray(color: Int) = (PixelColor.red(color) * 77 + PixelColor.green(color) * 150 + PixelColor.blue(color) * 29) shr 8
    for (y in 1 until bitmap.height - 1) {
        if (y % 24 == 0) checkCancelled()
        current.copyInto(output)
        for (x in 1 until width - 1) {
            val color = current[x]
            val red = PixelColor.red(color); val green = PixelColor.green(color); val blue = PixelColor.blue(color)
            val ink = gray(color)
            // Preserve coloured artwork and the black/white cores of printed codes exactly.
            if (maxOf(red, green, blue) - minOf(red, green, blue) > 8 || ink !in 25..234) continue
            val surrounding = (gray(above[x]) + gray(below[x]) + gray(current[x - 1]) + gray(current[x + 1])) * .25
            val delta = ((ink - surrounding) * .45).roundToInt().coerceIn(-16, 16)
            output[x] = PixelColor.argb(PixelColor.alpha(color), (red + delta).coerceIn(0, 255),
                (green + delta).coerceIn(0, 255), (blue + delta).coerceIn(0, 255))
        }
        bitmap.setPixels(output, 0, width, 0, y, width, 1)
        val spare = above
        above = current; current = below; below = spare
        if (y + 2 < bitmap.height) bitmap.getPixels(below, 0, width, 0, y + 2, width, 1)
    }
}

/** Display a cleaned receipt photo. */
@Composable
internal fun ReceiptClearPage(file: File, modifier: Modifier = Modifier) {
    var failed by remember(file) { mutableStateOf(false) }
    var attempt by remember(file) { mutableStateOf(0) }
    val result by produceState<ClearReceiptResult?>(null, file, attempt) {
        failed = false
        try {
            value = withContext(Dispatchers.Default) {
                val source = withContext(Dispatchers.IO) { decodeReceiptBitmap(file, 3600, forText = true) }
                try { createClearReceipt(source, verifyText = ::verifyClearReceiptTextWithAi) }
                finally { source.recycle() }
            }
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { failed = true }
    }
    val processed = result
    if (processed != null) {
        val notice = when {
            processed.redrawn == 0 -> tr("Text is too unclear to rebuild reliably. The enhanced original lettering is retained.",
                "这张图的文字无法可靠重建，当前保留增强后的原字形。")
            processed.redrawn * 3 < processed.placements.size -> tr("Some lettering is still unclear. Compare with Photo before using the amounts.",
                "部分字迹仍不清楚，使用金额前请与 Photo 核对。")
            else -> null
        }
        ReceiptClearImage(processed.bitmap, modifier, notice)
    }
    else Box(modifier, contentAlignment = Alignment.Center) {
        if (failed) TextButton(onClick = { attempt++ }) { Text(tr("Retry clear text", "重试清晰文字")) }
        else CircularProgressIndicator()
    }
}

/** Fit the paper to the available width. Long receipts scroll instead of shrinking their letters. */
@Composable
internal fun ReceiptClearImage(image: Bitmap, modifier: Modifier = Modifier, notice: String? = null) {
    var scale by remember(image) { mutableFloatStateOf(1f) }
    val vertical = rememberScrollState()
    val horizontal = rememberScrollState()
    val scope = rememberCoroutineScope()
    var zoomJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    fun zoom(nextScale: Float, anchor: Offset) {
        val next = nextScale.coerceIn(1f, 6f)
        if (next == scale) return
        val ratio = next / scale
        val x = ((horizontal.value + anchor.x) * ratio - anchor.x).roundToInt().coerceAtLeast(0)
        val y = ((vertical.value + anchor.y) * ratio - anchor.y).roundToInt().coerceAtLeast(0)
        scale = next
        zoomJob?.cancel()
        zoomJob = scope.launch {
            androidx.compose.runtime.withFrameNanos { }
            horizontal.scrollTo(x)
            vertical.scrollTo(y)
        }
    }
    Column(modifier) {
        notice?.let { Text(it, Modifier.fillMaxWidth().padding(vertical = 8.dp), style = MaterialTheme.typography.bodySmall) }
        BoxWithConstraints(
            Modifier.fillMaxWidth().weight(1f).clipToBounds().testTag("clear-receipt-viewport")
                .pointerInput(image) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        do {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            if (event.changes.count { it.pressed } >= 2) {
                                zoom(scale * event.calculateZoom(), event.calculateCentroid())
                                event.changes.forEach { it.consume() }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                }.pointerInput(image) {
                    detectTapGestures(onDoubleTap = { anchor -> zoom(if (scale > 1f) 1f else 2.5f, anchor) })
                }
        ) {
            val displayedWidth = maxWidth * scale
            Box(Modifier.fillMaxSize().verticalScroll(vertical).horizontalScroll(horizontal)) {
                Image(
                    image.asImageBitmap(), contentDescription = tr("Clear receipt", "清晰收据"),
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier.width(displayedWidth).height(displayedWidth * (image.height.toFloat() / image.width))
                )
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { zoom(scale - 1, Offset.Zero) }) {
                Icon(Icons.Outlined.ZoomOut, contentDescription = tr("Zoom out clear receipt", "缩小清晰收据"))
            }
            Text(String.format(Locale.ROOT, "%.1f×", scale))
            IconButton(onClick = { zoom(scale + 1, Offset.Zero) }) {
                Icon(Icons.Outlined.ZoomIn, contentDescription = tr("Zoom in clear receipt", "放大清晰收据"))
            }
        }
        Text(tr("Scroll to read · Pinch or double-tap to zoom", "上下滑动阅读 · 双指或双击缩放"),
            Modifier.align(Alignment.CenterHorizontally).padding(bottom = 8.dp), style = MaterialTheme.typography.bodySmall)
    }
}
