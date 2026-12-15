package com.example.myexpenseapp.ui.screens

import kotlin.math.abs
import kotlin.math.hypot

/** Store one point on the receipt's paper boundary. */
internal data class ReceiptBoundaryPoint(val x: Float, val y: Float)

/** Fits four supported paper edges. Rounded objects and irregular bright regions are rejected. */
internal fun receiptBoundaryQuad(
    boundary: List<ReceiptBoundaryPoint>, frameWidth: Int, frameHeight: Int, componentArea: Int
): FloatArray? {
    if (boundary.size < 4) return null
    fun cross(a: ReceiptBoundaryPoint, b: ReceiptBoundaryPoint, c: ReceiptBoundaryPoint): Float =
        (b.x - a.x) * (c.y - a.y) - (b.y - a.y) * (c.x - a.x)
    val sorted = boundary.distinct().sortedWith(compareBy<ReceiptBoundaryPoint> { it.x }.thenBy { it.y })
    fun chain(points: List<ReceiptBoundaryPoint>): List<ReceiptBoundaryPoint> {
        val result = mutableListOf<ReceiptBoundaryPoint>()
        for (point in points) {
            while (result.size >= 2 && cross(result[result.lastIndex - 1], result.last(), point) <= 0f) result.removeAt(result.lastIndex)
            result.add(point)
        }
        return result.dropLast(1)
    }
    val hull = chain(sorted) + chain(sorted.asReversed())
    if (hull.size < 4) return null
    fun area(points: List<ReceiptBoundaryPoint>): Double = abs(points.indices.sumOf { i ->
        val a = points[i]; val b = points[(i + 1) % points.size]
        (a.x * b.y - b.x * a.y).toDouble()
    }) / 2
    val hullArea = area(hull)
    if (hullArea < frameWidth.toDouble() * frameHeight * .025 || componentArea / hullArea < .68) return null
    val quad = hull.toMutableList()
    while (quad.size > 4) {
        val least = quad.indices.minBy { index ->
            abs(cross(quad[(index + quad.size - 1) % quad.size], quad[index], quad[(index + 1) % quad.size]))
        }
        quad.removeAt(least)
    }
    val quadArea = area(quad)
    if (quadArea < hullArea * .89 || quadArea > frameWidth.toDouble() * frameHeight * .97) return null
    val sides = quad.indices.map { i ->
        val a = quad[i]; val b = quad[(i + 1) % 4]
        hypot((a.x - b.x).toDouble(), (a.y - b.y).toDouble())
    }
    val shortest = sides.min()
    if (shortest < minOf(frameWidth, frameHeight) * .065) return null
    if (sides[0] / sides[2] !in .35..2.85 || sides[1] / sides[3] !in .35..2.85) return null
    val aspect = (sides[0] + sides[2]) / (sides[1] + sides[3])
    if (aspect !in .08..12.5) return null
    for (i in quad.indices) {
        val a = quad[(i + 3) % 4]; val b = quad[i]; val c = quad[(i + 1) % 4]
        val cosine = ((a.x - b.x) * (c.x - b.x) + (a.y - b.y) * (c.y - b.y)) /
            (sides[(i + 3) % 4] * sides[i])
        if (abs(cosine) > .92) return null
    }
    fun segmentDistance(point: ReceiptBoundaryPoint, a: ReceiptBoundaryPoint, b: ReceiptBoundaryPoint): Double {
        val dx = b.x - a.x; val dy = b.y - a.y
        val t = (((point.x - a.x) * dx + (point.y - a.y) * dy) / (dx * dx + dy * dy)).coerceIn(0f, 1f)
        return hypot((point.x - a.x - t * dx).toDouble(), (point.y - a.y - t * dy).toDouble())
    }
    // A circle can be forced into four points, but its curved boundary cannot support four straight sides.
    if (hull.any { point -> quad.indices.minOf { segmentDistance(point, quad[it], quad[(it + 1) % 4]) } > maxOf(2.0, shortest * .075) }) return null
    val first = quad.indices.minBy { quad[it].x + quad[it].y }
    val cx = quad.map { it.x }.average(); val cy = quad.map { it.y }.average()
    return FloatArray(8) { index ->
        val point = quad[(first + index / 2) % 4]
        val center = if (index % 2 == 0) cx else cy
        val value = if (index % 2 == 0) point.x else point.y
        val maximum = if (index % 2 == 0) frameWidth - 1 else frameHeight - 1
        (center + (value - center) * 1.005).coerceIn(0.0, maximum.toDouble()).toFloat()
    }
}
