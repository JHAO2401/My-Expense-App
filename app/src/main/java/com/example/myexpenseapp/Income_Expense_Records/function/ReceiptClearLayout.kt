package com.example.myexpenseapp.ui.screens

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Store the bounds of a receipt text area. */
internal data class ClearReceiptRect(val left: Double, val top: Double, val right: Double, val bottom: Double) {
    /** Check whether the two receipt areas overlap. */
    fun intersects(other: ClearReceiptRect) = left < other.right && right > other.left && top < other.bottom && bottom > other.top
    /** Add padding around this receipt area. */
    fun expanded(amount: Double) = ClearReceiptRect(left - amount, top - amount, right + amount, bottom + amount)
}

/** Find the bounds of this recognised text. */
internal fun ScanTextPiece.clearBounds(): ClearReceiptRect {
    val halfWidth = (abs(cos(angle)) * width + abs(sin(angle)) * height) / 2
    val halfHeight = (abs(sin(angle)) * width + abs(cos(angle)) * height) / 2
    return ClearReceiptRect(x - halfWidth, y - halfHeight, x + halfWidth, y + halfHeight)
}

/** Exact oriented rectangles: tilted neighbouring rows can overlap as axis-aligned bounds. */
internal fun clearTextOverlaps(a: ScanTextPiece, b: ScanTextPiece, padding: Double = 0.0): Boolean {
    val ax = cos(a.angle); val ay = sin(a.angle)
    val bx = cos(b.angle); val by = sin(b.angle)
    val axes = listOf(ax to ay, -ay to ax, bx to by, -by to bx)
    return axes.all { (x, y) ->
        val distance = abs((b.x - a.x) * x + (b.y - a.y) * y)
        val radiusA = (a.width / 2 + padding) * abs(ax * x + ay * y) +
            (a.height / 2 + padding) * abs(-ay * x + ax * y)
        val radiusB = b.width / 2 * abs(bx * x + by * y) + b.height / 2 * abs(-by * x + bx * y)
        distance < radiusA + radiusB
    }
}

/** Store text positions for the cleaned receipt. */
internal data class ClearTextPlacement(val source: ScanTextPiece, val target: ScanTextPiece, val group: Int)

private val clearTextSpacing = Regex("""\s+""")

/** Check whether two readings contain the same text. */
internal fun ScanTextPiece.agreesWith(other: ScanTextPiece): Boolean =
    text.filterNot(Char::isWhitespace).equals(other.text.filterNot(Char::isWhitespace), ignoreCase = true) &&
        abs(other.x - x) < height && abs(other.y - y) < minOf(height, other.height) * .65

/** The transcription can confirm text only where OCR located the original glyphs. */
internal fun confirmClearReceiptText(pieces: List<ScanTextPiece>, transcript: List<String>): List<ScanTextPiece> {
    if (transcript.isEmpty()) return emptyList()
    val lines = transcript.map { it.trim().replace(clearTextSpacing, " ") }
    return pieces.distinct().filter { piece ->
        val text = piece.text.trim().replace(clearTextSpacing, " ")
        if (text.isEmpty() || '\uFFFD' in text) return@filter false
        val match = Regex("""(?<![\p{L}\p{N}.,+−-])${Regex.escape(text)}(?![\p{L}\p{N}.,%+−-])""", RegexOption.IGNORE_CASE)
        lines.any(match::containsMatchIn)
    }
}

/** Choose the text supported by a second reading. */
internal fun preferConfirmedReceiptText(
    pieces: List<ScanTextPiece>,
    confirmed: List<ScanTextPiece>
): List<ScanTextPiece> {
    if (confirmed.isEmpty()) return pieces
    val resolved = pieces.map { piece ->
        if (piece in confirmed || piece.text.any(Char::isDigit)) return@map piece
        val alternatives = confirmed.filter { other ->
            abs(other.x - piece.x) < piece.height * .45 &&
                abs(other.y - piece.y) < piece.height * .35 &&
                other.width in piece.width * .8..piece.width * 1.2
        }.distinctBy { it.text }
        val alternative = alternatives.singleOrNull() ?: return@map piece
        if (alternative.text.any(Char::isDigit)) piece else piece.copy(text = alternative.text)
    }.toMutableList()
    for (part in confirmed) {
        if (resolved.none { clearTextOverlaps(part, it, 1.0) }) resolved += part
    }
    return resolved
}

/** Keep measured columns and cells. Only reunite an explicitly wrapped quantity in the same cell. */
internal fun clearReceiptPlacements(
    pieces: List<ScanTextPiece>, protected: List<ClearReceiptRect> = emptyList()
): List<ClearTextPlacement> {
    val result = pieces.mapIndexed { index, piece -> ClearTextPlacement(piece, piece, index) }.toMutableList()
    val used = mutableSetOf<Int>()
    val openQuantity = Regex("""\b(?:qty|quantity)\s*:\s*$""", RegexOption.IGNORE_CASE)
    val closingQuantity = Regex("""^\d+(?:\.\d+)?[)\]]$""")
    val price = Regex("""^(?:(?:[A-Z]{2,3}|[$€£¥])\s*)?\d[\d.,]*$""")
    for (index in pieces.indices.sortedBy { pieces[it].y }) {
        val name = pieces[index]
        if (index in used || !openQuantity.containsMatchIn(name.text)) continue
        val bounds = name.clearBounds()
        val continuation = pieces.indices.filter { next ->
            val part = pieces[next]
            next !in used && next != index && closingQuantity.matches(part.text.trim()) &&
                part.y - name.y in name.height * .65..name.height * 2.6 &&
                abs(part.clearBounds().left - bounds.left) < name.height * 1.5
        }.minByOrNull { pieces[it].y } ?: continue
        val quantity = pieces[continuation]
        val amounts = pieces.indices.filter { next ->
            val part = pieces[next]
            next != index && next != continuation && next !in used &&
                abs(part.y - quantity.y) < minOf(part.height, quantity.height) * .65 &&
                part.clearBounds().left > bounds.right && price.matches(part.text.trim())
        }
        val quantityLeft = bounds.right + name.height * .22
        val limit = amounts.minOfOrNull { pieces[it].clearBounds().left } ?: Double.MAX_VALUE
        if (quantityLeft + quantity.width + name.height * .6 > limit) continue
        val group = listOf(index, continuation) + amounts
        val targets = group.associateWith { member ->
            when (member) {
                index -> name
                continuation -> quantity.copy(x = quantityLeft + quantity.width / 2, y = name.y)
                else -> pieces[member].copy(y = name.y)
            }
        }
        // Do not cross an existing ruling, cover another column, or move a code/graphic.
        val bridge = ClearReceiptRect(bounds.left, bounds.bottom, bounds.right, quantity.clearBounds().top)
        if (protected.any { it.intersects(bridge) }) continue
        val unsafe = group.any { member ->
            val from = pieces[member].clearBounds().expanded(2.0)
            val to = targets.getValue(member).clearBounds().expanded(2.0)
            protected.any { it.intersects(from) || it.intersects(to) } ||
                pieces.indices.any { other -> other !in group &&
                    (pieces[other].clearBounds().intersects(from) || pieces[other].clearBounds().intersects(to)) }
        }
        if (unsafe) continue
        for (member in group) result[member] = ClearTextPlacement(pieces[member], targets.getValue(member), index)
        used.addAll(group)
    }
    return result
}
