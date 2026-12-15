package com.example.myexpenseapp.ui.screens

import androidx.camera.view.PreviewView
import androidx.lifecycle.repeatOnLifecycle
import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.preferences.tr
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

/** Confirm acquisition, then follow changes in size/position quickly. Never retain a lost boundary. */
internal class ReceiptOutlineTracker {
    private var shown: List<Offset>? = null
    private var pending: List<Offset>? = null
    private var confirmations = 0

    /** Smooth the latest detected receipt outline. */
    fun update(found: List<Offset>?): List<Offset>? {
        if (found == null || found.size != 4 || found.any { !it.x.isFinite() || !it.y.isFinite() }) {
            shown = null; pending = null; confirmations = 0
            return null
        }
        fun distance(a: List<Offset>, b: List<Offset>) = a.indices.maxOf { (a[it] - b[it]).getDistance() }
        val previous = shown
        if (previous != null) {
            val movement = distance(previous, found)
            if (movement <= .25f) {
                if (movement > .0035f) {
                    val alpha = if (movement > .025f) .9f else .5f
                    shown = found.indices.map { previous[it] * (1 - alpha) + found[it] * alpha }
                }
                return shown
            }
        }
        shown = null
        val candidate = pending
        confirmations = if (candidate != null && distance(candidate, found) < .08f) confirmations + 1 else 1
        pending = found
        if (confirmations >= 2) {
            shown = found; pending = null; confirmations = 0
        }
        return shown
    }
}

/** Choose the clearest detected receipt outline. */
internal fun chooseScanOutline(paper: FloatArray?, text: FloatArray?): FloatArray? {
    if (paper == null) return text
    if (text == null) return paper
    fun inside(x: Float, y: Float): Boolean {
        val signs = (0..3).map { i ->
            val a = i * 2; val b = ((i + 1) % 4) * 2
            (paper[b] - paper[a]) * (y - paper[a + 1]) - (paper[b + 1] - paper[a + 1]) * (x - paper[a])
        }
        return signs.all { it >= 0 } || signs.all { it <= 0 }
    }
    fun area(points: FloatArray) = kotlin.math.abs((0..3).sumOf { i ->
        val a = i * 2; val b = ((i + 1) % 4) * 2
        (points[a] * points[b + 1] - points[b] * points[a + 1]).toDouble()
    }) / 2
    return if ((0..3).count { inside(text[it * 2], text[it * 2 + 1]) } >= 3 && area(paper) < area(text) * 5) paper else text
}

/** Draws and crops only measured paper/text boundaries. Empty frames have no crop region. */
@Composable
internal fun ReceiptDetectionOverlay(
    preview: PreviewView, active: Boolean, modifier: Modifier = Modifier, visible: Boolean = active,
    onOutline: (List<Offset>?) -> Unit = {}, onCaptureCandidate: (List<Offset>?, Boolean) -> Unit = { _, _ -> }
) {
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val updateOutline by rememberUpdatedState(onOutline)
    val updateCaptureCandidate by rememberUpdatedState(onCaptureCandidate)
    var outline by remember(preview) { mutableStateOf<List<Offset>?>(null) }
    LaunchedEffect(preview, active, visible, lifecycleOwner) {
        outline = null
        updateOutline(null)
        if (!active) return@LaunchedEffect
        val latin = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val chinese = TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
        try {
            lifecycleOwner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
                val tracker = ReceiptOutlineTracker()
                var textOutline: FloatArray? = null
                var textReadable = false
                var lastRead = 0L
                try {
                    while (isActive) {
                        val bitmap = try { preview.bitmap } catch (_: RuntimeException) { null }
                        var candidate: List<Offset>? = null
                        try {
                            val job = currentCoroutineContext()
                            val found = if (bitmap == null) null else {
                                val paper = withContext(Dispatchers.Default) { receiptPaperCorners(bitmap) { job.ensureActive() } }
                                val now = SystemClock.elapsedRealtime()
                                val cachedTextOutsidePaper = paper != null && textOutline != null && chooseScanOutline(paper, textOutline) !== paper
                                if (paper == null || cachedTextOutsidePaper || now - lastRead > 650) {
                                    val input = InputImage.fromBitmap(bitmap, 0)
                                    val western = latin.process(input).awaitResult().scanTextPieces()
                                    val cjk = chinese.process(input).awaitResult().scanTextPieces()
                                    val cjkCount = cjk.sumOf { piece -> piece.text.count { it in '\u3400'..'\u9FFF' } }
                                    val pieces = if (cjkCount >= 2 && cjk.sumOf { it.text.length } >= western.sumOf { it.text.length } * .75) cjk else western
                                    textOutline = withContext(Dispatchers.Default) { scanTextRegion(pieces, bitmap.width, bitmap.height) }
                                    textReadable = pieces.count { it.confidence >= .65f && it.text.count(Char::isLetterOrDigit) >= 2 } >= 3
                                    lastRead = SystemClock.elapsedRealtime()
                                }
                                val selected = chooseScanOutline(paper, textOutline?.takeIf { now - lastRead < 1200 })
                                selected?.takeIf { validReceiptCorners(it, bitmap.width, bitmap.height) }?.let { corners ->
                                    (0..3).map { i -> Offset(corners[i * 2] / bitmap.width, corners[i * 2 + 1] / bitmap.height) }
                                }
                            }
                            candidate = found
                            outline = tracker.update(found)
                        } catch (cancelled: CancellationException) { throw cancelled }
                        catch (_: Exception) { outline = tracker.update(null) }
                        finally { bitmap?.recycle() }
                        updateOutline(outline)
                        updateCaptureCandidate(candidate, textReadable && SystemClock.elapsedRealtime() - lastRead < 1200)
                        delay(100)
                    }
                } finally { outline = null; updateOutline(null) }
            }
        } finally { latin.close(); chinese.close() }
    }
    if (visible) ReceiptDetectionOutline(if (active) outline else null, modifier)
}

/** Draw the detected outline over the camera preview. */
@Composable
internal fun ReceiptDetectionOutline(outline: List<Offset>?, modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxSize().semantics {
        contentDescription = if (outline != null) tr("Receipt detected", "已检测到收据") else tr("Searching for receipt", "正在检测收据")
    }) {
        val points = outline?.takeIf { it.size == 4 } ?: return@Canvas
        val path = Path().apply {
            moveTo(points[0].x * size.width, points[0].y * size.height)
            points.drop(1).forEach { lineTo(it.x * size.width, it.y * size.height) }
            close()
        }
        val blue = Color(0xFF389BFF)
        drawPath(path, Color.Black.copy(alpha = .7f), style = Stroke(width = 5.dp.toPx()))
        drawPath(path, blue, style = Stroke(width = 2.5.dp.toPx()))
        points.forEach { drawCircle(blue, radius = 4.dp.toPx(), center = Offset(it.x * size.width, it.y * size.height)) }
    }
}

@androidx.compose.ui.tooling.preview.Preview(widthDp = 300, heightDp = 440)
@Composable
private fun ReceiptDetectionOutlinePreview() {
    com.example.myexpenseapp.ui.theme.MyExpenseAppTheme(darkTheme = true) {
        androidx.compose.material3.Surface(color = Color(0xFF25262D)) {
            ReceiptDetectionOutline(listOf(Offset(.2f, .1f), Offset(.85f, .15f), Offset(.8f, .9f), Offset(.15f, .86f)))
        }
    }
}
