package com.example.myexpenseapp.ui.screens

import kotlin.math.abs
import kotlin.math.sqrt

/** Store one point along a receipt text line. */
internal data class ReceiptBaselinePoint(val x: Float, val y: Float)
/** Store the curve and tilt of a receipt text line. */
internal data class ReceiptLineCurve(val y: Float, val bend: Float, val tilt: Float)

/** Fits the printed baseline, never the contents of a word. Coordinates are normalized for stability. */
internal fun fitReceiptLineCurve(points: List<ReceiptBaselinePoint>, width: Int, textHeight: Float): ReceiptLineCurve? {
    if (points.size < 4 || width < 2 || points.maxOf { it.x } - points.minOf { it.x } < width * .45f) return null
    val rows = points.map { point ->
        val x = point.x * 2.0 / width - 1.0
        doubleArrayOf(1.0, x, x * x, point.y.toDouble())
    }
    val matrix = Array(3) { row -> DoubleArray(4) { col ->
        rows.sumOf { it[row] * it[if (col == 3) 3 else col] }
    } }
    for (pivot in 0..2) {
        val best = (pivot..2).maxBy { abs(matrix[it][pivot]) }
        if (abs(matrix[best][pivot]) < 1e-7) return null
        val swap = matrix[pivot]; matrix[pivot] = matrix[best]; matrix[best] = swap
        val scale = matrix[pivot][pivot]
        for (col in pivot..3) matrix[pivot][col] /= scale
        for (row in 0..2) if (row != pivot) {
            val multiple = matrix[row][pivot]
            for (col in pivot..3) matrix[row][col] -= multiple * matrix[pivot][col]
        }
    }
    val y = matrix[0][3]
    val tilt = matrix[1][3]
    val bend = matrix[2][3]
    val error = sqrt(rows.sumOf { row ->
        val difference = row[3] - y - tilt * row[1] - bend * row[2]
        difference * difference
    } / rows.size)
    if (error > maxOf(2.0, textHeight * .18) || abs(bend) + abs(tilt) > width * .10) return null
    return ReceiptLineCurve(y.toFloat(), bend.toFloat(), tilt.toFloat())
}

/** Source grid vertices move onto straight baselines; reject folds in the mesh rather than damage text. */
internal fun receiptDewarpVertices(
    width: Int, height: Int, curves: List<ReceiptLineCurve>, columns: Int = 32, rows: Int = 64
): FloatArray? {
    if (curves.size < 2 || curves.none { abs(it.bend) > maxOf(1.5f, width * .003f) }) return null
    val usable = curves.filter { it.y > 0 && it.y < height }.sortedBy { it.y }
        .fold(mutableListOf<ReceiptLineCurve>()) { result, curve ->
            if (result.isEmpty() || curve.y - result.last().y > 5f) result.add(curve)
            result
        }
    if (usable.size < 2) return null
    val anchors = listOf(ReceiptLineCurve(0f, 0f, 0f)) + usable + ReceiptLineCurve(height.toFloat(), 0f, 0f)
    val vertices = FloatArray((columns + 1) * (rows + 1) * 2)
    val limit = minOf(width * .08f, height * .05f)
    for (row in 0..rows) {
        val y = height * row.toFloat() / rows
        val index = anchors.indexOfLast { it.y <= y }.coerceIn(0, anchors.lastIndex - 1)
        val a = anchors[index]; val b = anchors[index + 1]
        val t = ((y - a.y) / (b.y - a.y)).coerceIn(0f, 1f)
        val bend = a.bend * (1 - t) + b.bend * t
        val tilt = a.tilt * (1 - t) + b.tilt * t
        for (col in 0..columns) {
            val x = col * width.toFloat() / columns
            val u = 2f * col / columns - 1f
            val offset = (bend * u * u + tilt * u).coerceIn(-limit, limit)
            val position = (row * (columns + 1) + col) * 2
            vertices[position] = x
            vertices[position + 1] = (y - offset).coerceIn(0f, height.toFloat())
            if (row > 0 && vertices[position + 1] - vertices[position + 1 - (columns + 1) * 2] < height.toFloat() / rows * .2f) return null
        }
    }
    return vertices
}
