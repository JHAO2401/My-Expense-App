package com.example.myexpenseapp.ui.screens

import android.graphics.Bitmap
import android.graphics.Rect
import androidx.core.graphics.scale
import com.example.myexpenseapp.data.entity.ReceiptLineItem
import com.example.myexpenseapp.data.entity.ReceiptParser
import com.example.myexpenseapp.data.entity.receiptMoney
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.math.BigDecimal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.tan

private val printedPrice = Regex("""\d{1,8}[.,]\s*\d{1,2}""")
private val printedDigits = Regex("""\d{2,9}""")
private val bareQuantity = Regex("""\d{1,2}""")
private val leadingQuantity = Regex("""^\d{1,3}\s+(?:[xX×]\s+)?(?=\p{L})""")
private val priceAtEnd = Regex("""\s+\d{1,8}[.,]\s*\d{1,2}$""")
private val summaryStart = Regex("""^\s*(?:sub\s*to[a-z0-9]*|total\b|grand\s+total\b|小计|小計|合计|合計)""", RegexOption.IGNORE_CASE)

private data class ColumnLine(
    val text: String,
    val left: Double,
    val right: Double,
    val y: Double,
    val height: Double,
    val angle: Double
) {
    val x get() = (left + right) / 2
}

/** Revisit both columns of one photographed receipt when full-page OCR missed some line totals. */
internal suspend fun rereadReceiptColumns(
    page: ReceiptScanPage,
    subtotal: BigDecimal
): List<ReceiptLineItem>? = withContext(Dispatchers.Default) {
    val source = withContext(Dispatchers.IO) { decodeReceiptBitmap(page.file, 3200, forText = true) }
    val reader = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    try {
        val cleaned = cleanReceiptForRecognition(source) { ensureActive() }
        try {
            val full = Rect(0, 0, cleaned.width, cleaned.height)
            val pageLines = reader.columnLines(cleaned, full, 1f)
            val date = pageLines.firstOrNull { ReceiptParser.parseDate(it.text) != null }
            val summary = pageLines.firstOrNull {
                it.y > (date?.y ?: 0.0) && summaryStart.containsMatchIn(it.text)
            } ?: return@withContext null
            val top = date?.let { (it.y + it.height * .7).toInt() } ?: 0
            val bottom = (summary.y + summary.height * 1.8).toInt().coerceAtMost(cleaned.height)
            if (bottom - top < summary.height * 3) return@withContext null

            val itemArea = Rect(0, top, cleaned.width, bottom)
            val split = (cleaned.width * .68).toInt()
            val priceArea = Rect(split, top, cleaned.width, bottom)
            val detailed = reader.columnLines(cleaned, itemArea, 1f)
            val prices = reader.columnLines(cleaned, priceArea, 1f) +
                reader.columnLines(cleaned, priceArea, .4f) +
                detailed.filter { it.x >= split }
            fun descriptions(reading: List<ColumnLine>) = reading.filter {
                it.left < split && it.y < summary.y - summary.height * .55 &&
                    it.text.count(Char::isLetter) >= 2 && !summaryStart.containsMatchIn(it.text)
            }.map { line ->
                if (line.right >= split) line.copy(text = priceAtEnd.replace(line.text, "")) else line
            }
            val observedNames = descriptions(detailed)
            val first = observedNames.firstOrNull() ?: return@withContext null
            val spacing = observedNames.zipWithNext { a, b -> b.y - a.y }.sorted()
            val rowSpacing = spacing.getOrElse(spacing.size / 2) { first.height * 2 }
            val focusedTop = (first.y - rowSpacing * .76).toInt().coerceIn(0, first.y.toInt())
            val focusedBottom = (summary.y + rowSpacing * .79).toInt().coerceIn(bottom, cleaned.height)
            val focused = Rect(0, focusedTop, cleaned.width, focusedBottom)
            val fullReads = listOf(
                reader.columnLines(cleaned, focused, .4f),
                reader.columnLines(cleaned, focused, .5f),
                reader.columnLines(cleaned, focused, .6f),
                reader.columnLines(cleaned, itemArea, .4f),
                detailed
            )
            val originalReads = if (source.width == cleaned.width && source.height == cleaned.height) {
                listOf(
                    reader.columnLines(source, focused, .4f),
                    reader.columnLines(source, focused, .6f)
                )
            } else emptyList()
            val readings = fullReads + originalReads
            val alternativeNames = readings.flatMap(::descriptions)
            val originalNames = originalReads.flatMap(::descriptions)
            val quantities = readings.flatten().filter { bareQuantity.matches(it.text) }
            for (reading in readings) {
                ensureActive()
                val names = descriptions(reading).map { line ->
                    line.withOtherReadings(originalNames, alternativeNames, quantities)
                }
                reconcileColumns(names, prices, subtotal)?.let { return@withContext it }
            }
            null
        } finally {
            cleaned.recycle()
        }
    } finally {
        source.recycle()
        reader.close()
    }
}

private suspend fun TextRecognizer.columnLines(bitmap: Bitmap, area: Rect, scale: Float): List<ColumnLine> {
    val crop = Bitmap.createBitmap(bitmap, area.left, area.top, area.width(), area.height())
    try {
        val input = if (scale == 1f) crop else crop.scale(
            (crop.width * scale).toInt().coerceAtLeast(1),
            (crop.height * scale).toInt().coerceAtLeast(1)
        )
        try {
            return process(InputImage.fromBitmap(input, 0)).awaitResult().textBlocks.flatMap { it.lines }.mapNotNull { line ->
                val bounds = line.boundingBox ?: return@mapNotNull null
                val corners = line.cornerPoints
                val angle = if (corners != null && corners.size >= 2) {
                    atan2((corners[1].y - corners[0].y).toDouble(), (corners[1].x - corners[0].x).toDouble())
                } else 0.0
                ColumnLine(
                    line.text.trim(),
                    area.left + bounds.left.toDouble() / scale,
                    area.left + bounds.right.toDouble() / scale,
                    area.top + bounds.exactCenterY().toDouble() / scale,
                    bounds.height().toDouble() / scale,
                    angle
                )
            }.sortedBy { it.y }
        } finally {
            if (input !== crop) input.recycle()
        }
    } finally {
        if (crop !== bitmap) crop.recycle()
    }
}

private fun ColumnLine.withOtherReadings(
    originals: List<ColumnLine>,
    alternatives: List<ColumnLine>,
    quantities: List<ColumnLine>
): ColumnLine {
    fun samePosition(other: ColumnLine) = abs(other.y - y) < height * .55 && abs(other.x - x) < height * 2
    fun consistentDescription(readings: List<ColumnLine>): String? {
        val names = readings.filter(::samePosition).map { it.text.replaceFirst(leadingQuantity, "").trim() }
        val winner = names.groupingBy { it.uppercase() }.eachCount().maxByOrNull { it.value }
            ?.takeIf { it.value >= 2 } ?: return null
        return names.first { it.equals(winner.key, true) }
    }
    val description = consistentDescription(originals) ?: consistentDescription(alternatives)
        ?: text.replaceFirst(leadingQuantity, "").trim()

    val attached = alternatives.filter(::samePosition)
        .mapNotNull { leadingQuantity.find(it.text)?.value?.trim()?.takeWhile(Char::isDigit) }
    val separate = quantities.filter { it.right < left && left - it.right < height * 3 &&
        abs(it.y - y - (it.x - x) * tan(angle)) < height * .65
    }.map { it.text }
    val quantity = (attached + separate).groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
    return copy(text = if (quantity == null) description else "$quantity $description")
}

private fun reconcileColumns(
    names: List<ColumnLine>,
    prices: List<ColumnLine>,
    subtotal: BigDecimal
): List<ReceiptLineItem>? {
    if (names.size < 2) return null
    val angles = names.map { it.angle }.filter { abs(it) <= .25 }.sorted()
    val slope = tan(angles.getOrElse(angles.size / 2) { 0.0 })
    fun baseline(line: ColumnLine) = line.y - line.x * slope
    val observations = List(names.size) { mutableListOf<String>() }
    for (price in prices) {
        val text = ReceiptParser.cleanItemName(price.text).replace(" ", "")
        if (!printedPrice.matches(text) && !printedDigits.matches(text)) continue
        val nameIndex = names.indices.filter { index -> names[index].x < price.x }
            .minByOrNull { index -> abs(baseline(names[index]) - baseline(price)) } ?: continue
        if (abs(baseline(names[nameIndex]) - baseline(price)) <= names[nameIndex].height * 1.25) {
            observations[nameIndex] += text
        }
    }
    val selected = observations.map { reads ->
        reads.groupingBy { it }.eachCount().entries
            .maxWithOrNull(compareBy<Map.Entry<String, Int>> { printedPrice.matches(it.key) }.thenBy { it.value })?.key
            ?: return null
    }.toMutableList()
    val unpunctuated = selected.indices.filter { printedDigits.matches(selected[it]) }
    if (unpunctuated.size > 1) return null
    val digits = unpunctuated.singleOrNull()
    if (digits != null) {
        // A single weak decimal can be recovered only from observed digits and one consistent printed precision.
        val precision = selected.filter(printedPrice::matches)
            .map { it.length - maxOf(it.lastIndexOf('.'), it.lastIndexOf(',')) - 1 }.distinct().singleOrNull()
            ?: return null
        val text = selected[digits]
        if (text.length <= precision || selected.size < 3) return null
        selected[digits] = text.dropLast(precision) + "." + text.takeLast(precision)
    }
    val values = selected.map { receiptMoney(it) ?: return null }
    if (values.fold(BigDecimal.ZERO, BigDecimal::add).compareTo(subtotal) != 0) return null
    val text = names.zip(selected).joinToString("\n", prefix = "Order Items:\n") { (name, amount) ->
        name.text + " " + amount
    }
    return ReceiptParser.parse(listOf(text)).items.takeIf { it.size == names.size }
}
