package com.example.myexpenseapp.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlin.math.ceil
import kotlin.math.floor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** Store the cleaned receipt image and text positions. */
internal data class ClearReceiptResult(val bitmap: Bitmap, val placements: List<ClearTextPlacement>, val redrawn: Int)

/** OCR supplies glyphs and coordinates; artwork, codes and rulings remain observed image pixels. */
internal suspend fun createClearReceipt(
    source: Bitmap,
    verifyText: (suspend (Bitmap) -> List<String>)? = null
): ClearReceiptResult = withContext(Dispatchers.Default) {
    val latin = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    val chinese = TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
    val scanner = BarcodeScanning.getClient()
    var paper: Bitmap? = null
    var enhanced: Bitmap? = null
    var recognition: Bitmap? = null
    suspend fun codes(bitmap: Bitmap): List<ClearReceiptRect> = try {
        scanner.process(InputImage.fromBitmap(bitmap, 0)).awaitResult().mapNotNull { it.boundingBox }.map {
            ClearReceiptRect(it.left.toDouble(), it.top.toDouble(), it.right.toDouble(), it.bottom.toDouble())
                .expanded(maxOf(4.0, minOf(it.width(), it.height()) * .05))
        }
    } catch (cancelled: CancellationException) { throw cancelled }
    catch (_: Exception) { emptyList() }
    try {
        val original = latin.process(InputImage.fromBitmap(source, 0)).awaitResult().scanTextPieces()
        paper = prepareClearReceiptPaper(source, original, codes(source)) { ensureActive() }
        enhanced = improveClearReceiptInk(paper) { ensureActive() }
        val observed = latin.process(InputImage.fromBitmap(paper, 0)).awaitResult().scanTextPieces()
        val paperCodes = codes(paper)
        recognition = clearReceiptRecognitionImage(paper) { ensureActive() }
        paper.recycle(); paper = null
        val image = InputImage.fromBitmap(recognition, 0)
        val western = latin.process(image).awaitResult().scanTextPieces()
        val cjk = chinese.process(image).awaitResult().scanTextPieces()
        val useChinese = cjk.sumOf { part -> part.text.count { it in '\u3400'..'\u9FFF' } } >= 2 &&
            cjk.sumOf { it.text.count(Char::isLetterOrDigit) } >= western.sumOf { it.text.count(Char::isLetterOrDigit) } * .8
        val pieces = if (useChinese) cjk else western
        val enhancedText = try {
            latin.process(InputImage.fromBitmap(enhanced, 0)).awaitResult().scanTextPieces()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            emptyList()
        }
        val agreement = observed + enhancedText + if (useChinese) western else cjk
        val protected = paperCodes + codes(recognition)
        val transcript = verifyText?.invoke(recognition).orEmpty()
        val withLocalAgreement = observed.filter { piece -> enhancedText.any(piece::agreesWith) }
        val confirmed = withLocalAgreement + confirmClearReceiptText(pieces + agreement, transcript)
        val resolved = preferConfirmedReceiptText(pieces, confirmed)
        ensureActive()
        renderClearReceipt(enhanced, resolved, agreement + confirmed, protected, recognition) { ensureActive() }
    } finally { recognition?.recycle(); enhanced?.recycle(); paper?.recycle(); latin.close(); chinese.close(); scanner.close() }
}

private fun gray(pixel: Int) = (Color.red(pixel) * 77 + Color.green(pixel) * 150 + Color.blue(pixel) * 29) shr 8

/** Find existing horizontal/vertical rulings. No grid is added to unruled paper. */
internal fun receiptRulings(source: Bitmap): List<ClearReceiptRect> {
    val scale = minOf(1.0, 1800.0 / maxOf(source.width, source.height))
    val small = if (scale < 1) Bitmap.createScaledBitmap(source, (source.width * scale).toInt().coerceAtLeast(1),
        (source.height * scale).toInt().coerceAtLeast(1), false) else source
    try {
        val width = small.width; val height = small.height
        val pixels = IntArray(width * height)
        small.getPixels(pixels, 0, width, 0, 0, width, height)
        val runs = mutableListOf<ClearReceiptRect>()
        fun dark(x: Int, y: Int) = gray(pixels[y * width + x]) < 125
        val horizontal = maxOf(40, (width * .14).toInt())
        val vertical = maxOf(60, (height * .07).toInt())
        for (y in 0 until height) {
            var start = -1
            for (x in 0..width) {
                if (x < width && dark(x, y)) { if (start < 0) start = x }
                else if (start >= 0) {
                    if (x - start >= horizontal) runs.add(ClearReceiptRect(start / scale, y / scale, x / scale, (y + 1) / scale).expanded(1.0))
                    start = -1
                }
            }
        }
        for (x in 0 until width) {
            var start = -1
            for (y in 0..height) {
                if (y < height && dark(x, y)) { if (start < 0) start = y }
                else if (start >= 0) {
                    if (y - start >= vertical) runs.add(ClearReceiptRect(x / scale, start / scale, (x + 1) / scale, y / scale).expanded(1.0))
                    start = -1
                }
            }
        }
        // Shadows and photographed screens also produce long dark runs. A printed ruling
        // must be a narrow stripe with lighter paper on both sides, along most of its length.
        val offset = maxOf(3, (minOf(width, height) * .004).toInt())
        return runs.filter { run ->
            val left = (run.left * scale).toInt().coerceIn(0, width - 1)
            val right = (run.right * scale).toInt().coerceIn(left + 1, width)
            val top = (run.top * scale).toInt().coerceIn(0, height - 1)
            val bottom = (run.bottom * scale).toInt().coerceIn(top + 1, height)
            val across = right - left > bottom - top
            val center = if (across) (top + bottom - 1) / 2 else (left + right - 1) / 2
            val limit = if (across) height else width
            if (center - offset < 0 || center + offset >= limit) return@filter false
            val start = if (across) left else top
            val end = if (across) right else bottom
            var contrasted = 0; var count = 0
            for (position in start until end step maxOf(1, (end - start) / 100)) {
                fun value(cross: Int) = gray(pixels[if (across) cross * width + position else position * width + cross])
                if (minOf(value(center - offset), value(center + offset)) - value(center) >= 40) contrasted++
                count++
            }
            contrasted >= count * .6
        }
    } finally { if (small !== source) small.recycle() }
}

private fun ClearReceiptRect.pixels(width: Int, height: Int) = Rect(
    floor(left).toInt().coerceIn(0, width), floor(top).toInt().coerceIn(0, height),
    ceil(right).toInt().coerceIn(0, width), ceil(bottom).toInt().coerceIn(0, height)
)

private data class ClearPaper(val color: Int, val coloredInk: Boolean)

/** Sample the surrounding paper rather than flooding a box with pure white. */
private fun clearPaper(source: Bitmap, rect: Rect, allowTexture: Boolean = false): ClearPaper? {
    if (rect.width() < 2 || rect.height() < 2 || rect.width().toLong() * rect.height() > 1_000_000) return null
    val pixels = IntArray(rect.width() * rect.height())
    source.getPixels(pixels, 0, rect.width(), rect.left, rect.top, rect.width(), rect.height())
    val edges = mutableListOf<Int>()
    val step = maxOf(1, rect.width() / 100)
    for (x in 0 until rect.width() step step) {
        edges.add(pixels[x]); edges.add(pixels[(rect.height() - 1) * rect.width() + x])
    }
    for (y in 0 until rect.height() step maxOf(1, rect.height() / 30)) {
        edges.add(pixels[y * rect.width()]); edges.add(pixels[(y + 1) * rect.width() - 1])
    }
    val samples = if (allowTexture) buildList {
        for (index in pixels.indices step maxOf(1, pixels.size / 2000)) add(pixels[index])
    } else edges
    val ordered = samples.sortedBy(::gray)
    val paper = ordered[(ordered.size * .8).toInt().coerceAtMost(ordered.lastIndex)]
    val level = gray(paper)
    if (level < 170 || (!allowTexture && edges.count { gray(it) > level - 28 } < edges.size * .55)) return null
    var ink = 0; var red = 0L; var green = 0L; var blue = 0L
    for (index in pixels.indices step maxOf(1, pixels.size / 6000)) {
        val pixel = pixels[index]
        if (gray(pixel) < level - maxOf(40.0, level * .35)) {
            ink++; red += Color.red(pixel); green += Color.green(pixel); blue += Color.blue(pixel)
        }
    }
    // Compare average ink chroma to its paper. Cream paper and LCD fringes are not coloured logos.
    val chroma = if (ink == 0) listOf(0.0) else listOf(
        red * 255.0 / ink / Color.red(paper).coerceAtLeast(1),
        green * 255.0 / ink / Color.green(paper).coerceAtLeast(1),
        blue * 255.0 / ink / Color.blue(paper).coerceAtLeast(1))
    return ClearPaper(paper, chroma.max() - chroma.min() > 45)
}

private fun clearInkPatch(source: Bitmap, rect: Rect, paper: Int, normalize: Boolean): Bitmap {
    if (!normalize) return Bitmap.createBitmap(source, rect.left, rect.top, rect.width(), rect.height())
    val pixels = IntArray(rect.width() * rect.height())
    source.getPixels(pixels, 0, rect.width(), rect.left, rect.top, rect.width(), rect.height())
    for (index in pixels.indices) {
        val density = (gray(pixels[index]) / 235f).coerceIn(0f, 1f)
        pixels[index] = Color.rgb((Color.red(paper) * density).toInt(), (Color.green(paper) * density).toInt(),
            (Color.blue(paper) * density).toInt())
    }
    return Bitmap.createBitmap(pixels, rect.width(), rect.height(), Bitmap.Config.ARGB_8888)
}

private fun clearPaint(piece: ScanTextPiece): Paint? {
    val bounds = Rect()
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        color = Color.rgb(18, 20, 24); typeface = Typeface.SANS_SERIF; textSize = piece.height.toFloat()
    }
    paint.getTextBounds(piece.text, 0, piece.text.length, bounds)
    if (bounds.width() <= 0 || bounds.height() <= 0) return null
    paint.textSize *= (piece.height * .96 / bounds.height()).toFloat()
    paint.getTextBounds(piece.text, 0, piece.text.length, bounds)
    val widthScale = piece.width / bounds.width()
    if (widthScale !in .65..1.5) return null
    paint.textScaleX = widthScale.toFloat()
    return paint
}

/** In-place geometry is preserved; uncertain glyphs are retained as source patches, never guessed. */
internal fun renderClearReceipt(
    source: Bitmap, pieces: List<ScanTextPiece>, agreement: List<ScanTextPiece> = emptyList(),
    codes: List<ClearReceiptRect> = emptyList(), inkSource: Bitmap = source, checkCancelled: () -> Unit = {}
): ClearReceiptResult {
    val usable = pieces.filter { it.text.isNotBlank() && it.width > 0 && it.height > 0 && it.x.isFinite() && it.y.isFinite() }
    val rulings = receiptRulings(inkSource)
    val median = usable.map { it.height }.sorted().let { it.getOrElse(it.size / 2) { 24.0 } }
    val firstY = usable.minOfOrNull { it.y } ?: 0.0
    val documentHeading = Regex("""^(?:invoice|receipt|tax\s+invoice|sales\s+receipt|nutrition\s+facts)\b""", RegexOption.IGNORE_CASE)
    val logoPieces = usable.filter { part ->
        (part.height > median * 1.65 || (part.y < firstY + median * 1.5 && !documentHeading.containsMatchIn(part.text))) &&
            part.y < source.height * .25
    }
    val protected = codes + rulings + logoPieces.map { it.clearBounds().expanded(3.0) }
    val proposed = clearReceiptPlacements(usable, protected)
    fun rect(piece: ScanTextPiece) = piece.clearBounds().expanded(maxOf(1.0, piece.height * .08))
        .pixels(source.width, source.height)
    val papers = proposed.map { clearPaper(source, rect(it.source), allowTexture = inkSource !== source) }
    val invalidGroups = proposed.indices.filter { index ->
        val placement = proposed[index]
        placement.source != placement.target &&
            (papers[index] == null || papers[index]?.coloredInk == true ||
                clearPaper(source, rect(placement.target), allowTexture = inkSource !== source) == null)
    }.map { proposed[it].group }.toSet()
    val placements = proposed.map { if (it.group in invalidGroups) it.copy(target = it.source) else it }
    data class Draw(val placement: ClearTextPlacement, val rect: Rect, val paper: Int, val paint: Paint?, val patch: Bitmap?)
    val draws = mutableListOf<Draw>()
    try {
        for ((index, placement) in placements.withIndex()) {
            checkCancelled()
            val part = placement.source
            val paper = papers[index] ?: continue
            val box = rect(part)
            if (paper.coloredInk || (codes + rulings).any { it.intersects(part.clearBounds().expanded(2.0)) } ||
                logoPieces.any { clearTextOverlaps(part, it, 2.0) } ||
                usable.any { it !== part && clearTextOverlaps(part, it, 1.0) }) continue
            val agreed = agreement.any(part::agreesWith)
            val trustworthy = '\uFFFD' !in part.text && (part.confidence >= (if (part.text.any(Char::isDigit)) .94f else .88f) || agreed)
            val paint = if (trustworthy) clearPaint(placement.target) else null
            val moving = placement.target != part
            if (paint == null && !moving && inkSource === source) continue
            val patch = if (paint == null) clearInkPatch(inkSource, box, paper.color, inkSource !== source) else null
            draws.add(Draw(placement, box, paper.color, paint, patch))
        }
        val output = checkNotNull(source.copy(Bitmap.Config.ARGB_8888, true))
        try {
            val canvas = Canvas(output)
            val erase = Paint()
            for (draw in draws) {
                erase.color = draw.paper
                val part = draw.placement.source
                val padding = maxOf(1.0, part.height * .08).toFloat()
                canvas.save()
                canvas.translate(part.x.toFloat(), part.y.toFloat())
                canvas.rotate(Math.toDegrees(part.angle).toFloat())
                canvas.drawRect(-part.width.toFloat() / 2 - padding, -part.height.toFloat() / 2 - padding,
                    part.width.toFloat() / 2 + padding, part.height.toFloat() / 2 + padding, erase)
                canvas.restore()
            }
            for (draw in draws) {
                checkCancelled()
                val target = draw.placement.target
                if (draw.paint != null) {
                    val glyphs = Rect()
                    draw.paint.getTextBounds(target.text, 0, target.text.length, glyphs)
                    canvas.save()
                    canvas.translate(target.x.toFloat(), target.y.toFloat())
                    canvas.rotate(Math.toDegrees(target.angle).toFloat())
                    canvas.drawText(target.text, -glyphs.exactCenterX(), -glyphs.exactCenterY(), draw.paint)
                    canvas.restore()
                } else if (draw.patch != null) {
                    val dx = (target.x - draw.placement.source.x).toFloat()
                    val dy = (target.y - draw.placement.source.y).toFloat()
                    val padding = maxOf(1.0, target.height * .08).toFloat()
                    canvas.save()
                    canvas.translate(target.x.toFloat(), target.y.toFloat())
                    canvas.rotate(Math.toDegrees(target.angle).toFloat())
                    canvas.clipRect(-target.width.toFloat() / 2 - padding, -target.height.toFloat() / 2 - padding,
                        target.width.toFloat() / 2 + padding, target.height.toFloat() / 2 + padding)
                    canvas.rotate(-Math.toDegrees(target.angle).toFloat())
                    canvas.translate(-target.x.toFloat(), -target.y.toFloat())
                    canvas.drawBitmap(draw.patch, draw.rect.left + dx, draw.rect.top + dy, Paint(Paint.FILTER_BITMAP_FLAG))
                    canvas.restore()
                }
            }
            android.util.Log.i("ReceiptClear",
                "pieces=" + usable.size + " rules=" + rulings.size + " redraw=" + draws.count { it.paint != null } +
                    " retained=" + draws.count { it.patch != null } + " coloured=" + papers.count { it?.coloredInk == true } +
                    " paper=" + papers.count { it != null })
            return ClearReceiptResult(output, placements, draws.count { it.paint != null })
        } catch (failure: Throwable) { output.recycle(); throw failure }
    } finally { draws.forEach { it.patch?.recycle() } }
}
