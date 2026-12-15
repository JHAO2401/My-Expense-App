package com.example.myexpenseapp.ui.screens

import android.graphics.Point
import com.google.mlkit.vision.text.Text
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** OCR sometimes joins an entire multi-column label into one line. Recover the observed word gaps first. */
internal fun Text.scanTextPieces(): List<ScanTextPiece> {
    data class Column(var left: Double, var right: Double, var y: Double, var height: Double, val id: Int)
    val columns = mutableListOf<Column>()
    val pieces = textBlocks.flatMap { it.lines }.flatMap(::readableLineFragments)
        .sortedWith(compareBy<ScanTextPiece> { it.y }.thenBy { it.x })
    return pieces.map { piece ->
        val left = piece.x - piece.width / 2
        val right = piece.x + piece.width / 2
        val column = columns.filter {
            val gap = piece.y - it.y
            minOf(piece.height, it.height) >= maxOf(piece.height, it.height) * .60 &&
                gap > minOf(piece.height, it.height) * .4 && gap < maxOf(piece.height, it.height) * 4.5 &&
                minOf(abs(left - it.left), abs(right - it.right)) < maxOf(piece.height, it.height) * 1.5 &&
                minOf(right, it.right) - maxOf(left, it.left) > minOf(piece.width, it.right - it.left) * .35
        }.minByOrNull { minOf(abs(left - it.left), abs(right - it.right)) }
        val id = if (column == null) {
            val created = Column(left, right, piece.y, piece.height, columns.size)
            columns.add(created)
            created.id
        } else {
            column.left = minOf(column.left, left); column.right = maxOf(column.right, right)
            column.y = piece.y; column.height = piece.height
            column.id
        }
        piece.copy(blockId = id)
    }
}

private fun readableLineFragments(line: Text.Line): List<ScanTextPiece> {
    val bounds = line.boundingBox ?: return emptyList()
    if (line.text.isBlank() || bounds.width() <= 0 || bounds.height() <= 0) return emptyList()
    val points = line.cornerPoints
    val base = if (points?.size == 4) {
        fun distance(a: Int, b: Int) = hypot((points[a].x - points[b].x).toDouble(), (points[a].y - points[b].y).toDouble())
        ScanTextPiece(line.text, points.map { it.x }.average(), points.map { it.y }.average(),
            (distance(0, 1) + distance(3, 2)) / 2, (distance(0, 3) + distance(1, 2)) / 2,
            atan2((points[1].y - points[0].y).toDouble(), (points[1].x - points[0].x).toDouble()), line.confidence)
    } else ScanTextPiece(line.text, bounds.exactCenterX().toDouble(), bounds.exactCenterY().toDouble(),
        bounds.width().toDouble(), bounds.height().toDouble(), confidence = line.confidence)
    val cosine = cos(base.angle); val sine = sin(base.angle)
    data class Word(val text: String, val left: Double, val right: Double, val top: Double, val bottom: Double)
    val words = line.elements.mapNotNull { element ->
        val box = element.boundingBox ?: return@mapNotNull null
        val corners = element.cornerPoints?.takeIf { it.size == 4 }?.toList() ?: listOf(
            Point(box.left, box.top), Point(box.right, box.top), Point(box.right, box.bottom), Point(box.left, box.bottom))
        val x = corners.map { it.x * cosine + it.y * sine }
        val y = corners.map { it.y * cosine - it.x * sine }
        Word(element.text, x.min(), x.max(), y.min(), y.max())
    }.sortedBy { it.left }
    if (words.size < 2) return listOf(base)
    val heights = words.map { it.bottom - it.top }.sorted()
    val characterWidths = words.map { (it.right - it.left) / it.text.length.coerceAtLeast(1) }.sorted()
    val gapLimit = maxOf(heights[heights.size / 2] * 1.4, characterWidths[characterWidths.size / 2] * 4.5)
    val groups = mutableListOf<MutableList<Word>>()
    for (word in words) {
        val group = groups.lastOrNull()
        if (group == null || word.left - group.maxOf { it.right } > gapLimit) groups.add(mutableListOf(word))
        else group.add(word)
    }
    if (groups.size == 1) return listOf(base)
    fun han(character: Char) = character in '\u3400'..'\u9FFF'
    return groups.map { group ->
        val left = group.minOf { it.left }; val right = group.maxOf { it.right }
        val top = group.minOf { it.top }; val bottom = group.maxOf { it.bottom }
        val u = (left + right) / 2; val v = (top + bottom) / 2
        val text = group.fold("") { result, word ->
            result + if (result.isEmpty()) word.text else
                (if (han(result.last()) && word.text.firstOrNull()?.let(::han) == true) "" else " ") + word.text
        }
        ScanTextPiece(text, u * cosine - v * sine, v * cosine + u * sine,
            right - left, bottom - top, base.angle, base.confidence)
    }
}
