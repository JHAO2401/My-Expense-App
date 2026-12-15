package com.example.myexpenseapp.ui.screens

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Store recognised text and its image position. */
internal data class ScanTextPiece(
    val text: String, val x: Double, val y: Double, val width: Double, val height: Double,
    val angle: Double = 0.0, val confidence: Float = 1f, val blockId: Int? = null
)
/** Store one text cell in a readable receipt. */
internal data class ReadableScanCell(val text: String, val left: Float)
/** Store one row of recognised receipt text. */
internal data class ReadableScanRow(val cells: List<ReadableScanCell>, val needsReview: Boolean, val heading: Boolean = false, val paragraph: Boolean = false)
/** Store the rows of a readable receipt. */
internal data class ReadableScanDocument(val rows: List<ReadableScanRow>) {
    val text: String get() = rows.joinToString("\n") { row -> row.cells.joinToString(" ") { it.text } }
    val reviewCount: Int get() = rows.count { it.needsReview }
}

private fun scanTextAngle(pieces: List<ScanTextPiece>): Double {
    val angles = pieces.filter { it.width > it.height * 2 && abs(it.angle) < Math.PI / 4 }.map { it.angle }.sorted()
    return angles.getOrElse(angles.size / 2) { 0.0 }
}

/** Receipt-independent text clustering also locates printed labels on curved packaging. */
internal fun scanTextRegion(pieces: List<ScanTextPiece>, width: Int, height: Int): FloatArray? {
    val usable = pieces.filter { it.text.count(Char::isLetterOrDigit) >= 2 && it.width > 0 && it.height > 0 }
    if (usable.size < 3) return null
    val visited = BooleanArray(usable.size)
    val clusters = mutableListOf<List<ScanTextPiece>>()
    for (start in usable.indices) {
        if (visited[start]) continue
        val queue = mutableListOf(start); visited[start] = true
        var index = 0
        while (index < queue.size) {
            val a = usable[queue[index++]]
            for (next in usable.indices) if (!visited[next]) {
                val b = usable[next]
                val gapX = abs(a.x - b.x) - (a.width + b.width) / 2
                if (abs(a.y - b.y) < maxOf((a.height + b.height) * 2.2, height * .045) && gapX < width * .10) {
                    visited[next] = true; queue.add(next)
                }
            }
        }
        clusters.add(queue.map { usable[it] })
    }
    val selected = clusters.filter { it.size >= 3 }.maxByOrNull { cluster ->
        val center = cluster.map { it.x }.average()
        val centrality = 1 - abs(center / width - .5) * .5
        cluster.sumOf { it.text.length * (.5 + it.confidence.coerceIn(0f, 1f) * .5) } * centrality
    } ?: return null
    val angle = scanTextAngle(selected)
    val cosine = cos(angle); val sine = sin(angle)
    val positions = selected.map { piece ->
        Triple(piece.x * cosine + piece.y * sine, piece.y * cosine - piece.x * sine, piece)
    }
    var left = positions.minOf { it.first - it.third.width / 2 }
    var right = positions.maxOf { it.first + it.third.width / 2 }
    var top = positions.minOf { it.second - it.third.height / 2 }
    var bottom = positions.maxOf { it.second + it.third.height / 2 }
    if (right - left < width * .10 || bottom - top < height * .10 || (right - left) * (bottom - top) < width.toDouble() * height * .015) return null
    val textHeight = selected.map { it.height }.sorted()[selected.size / 2]
    val paddingX = maxOf((right - left) * .04, textHeight * 1.2)
    val paddingY = maxOf((bottom - top) * .025, textHeight * .8)
    left -= paddingX; right += paddingX; top -= paddingY; bottom += paddingY
    val corners = listOf(left to top, right to top, right to bottom, left to bottom)
    return FloatArray(8) { index ->
        val (x, y) = corners[index / 2]
        if (index % 2 == 0) (x * cosine - y * sine).toFloat().coerceIn(0f, width.toFloat())
        else (x * sine + y * cosine).toFloat().coerceIn(0f, height.toFloat())
    }
}

/** Uses OCR paragraphs for prose columns, and measured rows for tables. No missing text is inferred. */
internal fun readableScanDocument(pieces: List<ScanTextPiece>): ReadableScanDocument {
    val usable = pieces.filter { it.text.isNotBlank() && it.width > 0 && it.height > 0 && it.x.isFinite() && it.y.isFinite() }
    if (usable.isEmpty()) return ReadableScanDocument(emptyList())
    val angle = scanTextAngle(usable)
    data class Positioned(val index: Int, val piece: ScanTextPiece) {
        val x = piece.x * cos(angle) + piece.y * sin(angle)
        val y = piece.y * cos(angle) - piece.x * sin(angle)
        val left = x - piece.width / 2
        val right = x + piece.width / 2
    }
    val positioned = usable.mapIndexed { index, piece -> Positioned(index, piece) }
    val medianHeight = usable.map { it.height }.sorted()[usable.size / 2]
    val documentRight = positioned.maxOf { it.right }
    val documentWidth = (documentRight - positioned.minOf { it.left }).coerceAtLeast(1.0)
    data class Block(val id: Int, val lines: List<Positioned>) {
        val left = lines.minOf { it.left }
        val right = lines.maxOf { it.right }
        val top = lines.minOf { it.y - it.piece.height / 2 }
        val bottom = lines.maxOf { it.y + it.piece.height / 2 }
    }
    val blocks = positioned.filter { it.piece.blockId != null }.groupBy { it.piece.blockId!! }
        .map { (id, lines) -> Block(id, lines) }
    fun numericLine(text: String) = text.any(Char::isDigit) &&
        text.count(Char::isLetter) <= 4 && text.count(Char::isDigit) >= text.count(Char::isLetter)
    val prose = blocks.filter { block ->
        val text = block.lines.joinToString(" ") { it.piece.text }
        val words = text.trim().split(Regex("\\s+")).size
        val descriptive = (block.lines.size >= 3 && words >= 5) ||
            (words >= 5 && block.lines.any { it.piece.text.trim().split(Regex("\\s+")).size >= 3 }) ||
            text.count { it in '\u3400'..'\u9FFF' } >= 12
        block.lines.size >= 2 && descriptive && block.right - block.left < documentWidth * .70 &&
            text.count(Char::isLetter) >= 8 && block.lines.count { numericLine(it.piece.text) } * 2 < block.lines.size
    }
    val columns = prose.filter { a ->
        prose.any { b ->
            a.id != b.id &&
                (a.right <= b.left + medianHeight * .35 || b.right <= a.left + medianHeight * .35) &&
                minOf(a.bottom, b.bottom) - maxOf(a.top, b.top) > minOf(a.bottom - a.top, b.bottom - b.top) * .30
        }
    }
    val assigned = columns.flatMap { it.lines }.map { it.index }.toMutableSet()
    val columnLines = columns.associate { it.id to it.lines.toMutableList() }
    // A short caption directly above a prose column belongs to that paragraph.
    for (part in positioned.filter { it.index !in assigned }) {
        if (blocks.firstOrNull { it.id == part.piece.blockId }?.lines?.size?.let { it > 1 } == true) continue
        val target = columns.filter {
            it.top - part.y in 0.0..medianHeight * 2.5 &&
                abs(part.left - it.left) < medianHeight * 1.5 &&
                part.right <= it.right + medianHeight * 2
        }.minByOrNull { it.top - part.y }
        if (target != null) { columnLines.getValue(target.id).add(part); assigned.add(part.index) }
    }
    data class Entry(val y: Double, val x: Double, val row: ReadableScanRow)
    val entries = mutableListOf<Entry>()
    val bands = mutableListOf<MutableList<Block>>()
    for (block in columns.sortedBy { it.top }) {
        val band = bands.lastOrNull()
        if (band != null && block.top < band.maxOf { it.bottom }) band.add(block) else bands.add(mutableListOf(block))
    }
    for (band in bands) {
        val top = band.minOf { block -> columnLines.getValue(block.id).minOf { it.y } }
        for (block in band.sortedBy { it.left }) {
            val lines = columnLines.getValue(block.id).sortedBy { it.y }
            val text = lines.fold("") { result, part ->
                result + (if (result.isEmpty() || result.endsWith("-")) "" else " ") + part.piece.text.trim()
            }
            entries.add(Entry(top, block.left, ReadableScanRow(
                listOf(ReadableScanCell(text, 0f)),
                lines.any { it.piece.confidence < .78f || '\uFFFD' in it.piece.text }, paragraph = true
            )))
        }
    }
    val rows = mutableListOf<MutableList<Positioned>>()
    for (part in positioned.filter { it.index !in assigned }.sortedBy { it.y }) {
        val row = rows.asReversed().take(4).filter {
            abs(it.map { item -> item.y }.average() - part.y) < minOf(it.minOf { item -> item.piece.height }, part.piece.height) * .70
        }.minByOrNull { abs(it.map { item -> item.y }.average() - part.y) }
        if (row == null) rows.add(mutableListOf(part)) else row.add(part)
    }
    for ((index, row) in rows.sortedBy { it.map { item -> item.y }.average() }.withIndex()) {
        val ordered = row.sortedBy { it.x }
        val texts = ordered.map { it.piece.text.trim() }.toMutableList()
        val literalSplit = texts.size == 1 && !(index == 0 && texts[0].none(Char::isDigit))
        if (literalSplit) {
            val amount = Regex("""^(.+?[\p{L}):])\s+((?:(?:[A-Z]{2,3}|[$€£¥])\s*)?[-+]?\d[\d.,]*(?:\s*[%\p{L}µμ°]+)?)$""").matchEntire(texts[0])
            if (amount != null) { texts[0] = amount.groupValues[1]; texts.add(amount.groupValues[2]) }
        }
        val firstLeft = ordered.first().left
        val span = (documentRight - firstLeft).coerceAtLeast(1.0)
        val cells = texts.mapIndexed { cellIndex, text ->
            val left = when {
                cellIndex == 0 -> 0f
                ordered.size == 1 -> .72f
                else -> ((ordered[cellIndex].left - firstLeft) / span).toFloat().coerceIn(0f, .95f)
            }
            ReadableScanCell(text, left)
        }
        entries.add(Entry(ordered.map { it.y }.average(), firstLeft, ReadableScanRow(
            cells, ordered.any { it.piece.confidence < .78f || '\uFFFD' in it.piece.text },
            ordered.size == 1 && (ordered[0].piece.height > medianHeight * 1.35 || (index == 0 && ordered[0].piece.text.none(Char::isDigit)))
        )))
    }
    val ordered = entries.sortedWith(compareBy<Entry> { it.y }.thenBy { it.x })
    val joined = mutableListOf<Entry>()
    val openQuantity = Regex("""\b(?:qty|quantity)\s*:\s*$""", RegexOption.IGNORE_CASE)
    val closingQuantity = Regex("""^\d+(?:\.\d+)?[)\]]$""")
    for (entry in ordered) {
        val previous = joined.lastOrNull()
        if (previous != null && entry.y - previous.y <= medianHeight * 2.5 &&
            abs(entry.x - previous.x) < medianHeight * 2 &&
            openQuantity.containsMatchIn(previous.row.cells.first().text) &&
            closingQuantity.matches(entry.row.cells.first().text)) {
            val name = previous.row.cells.first().copy(text = previous.row.cells.first().text + " " + entry.row.cells.first().text)
            joined[joined.lastIndex] = previous.copy(row = previous.row.copy(
                cells = listOf(name) + previous.row.cells.drop(1) + entry.row.cells.drop(1),
                needsReview = previous.row.needsReview || entry.row.needsReview
            ))
        } else joined.add(entry)
    }
    return ReadableScanDocument(joined.map { it.row })
}
