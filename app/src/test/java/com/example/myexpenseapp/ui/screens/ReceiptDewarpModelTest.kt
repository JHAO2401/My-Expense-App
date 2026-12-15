package com.example.myexpenseapp.ui.screens

import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import kotlin.math.abs

@RunWith(JUnit4::class)
class ReceiptDewarpModelTest {
    @Test fun measuresTheActualCurveAndSkewOfAPrintedLine() {
        val points = (0..6).map { index ->
            val x = 50f + index * 80f
            val u = x * 2 / 600 - 1
            ReceiptBaselinePoint(x, 400f + 32f * u * u + 9f * u)
        }
        val curve = checkNotNull(fitReceiptLineCurve(points, 600, 20f))
        check(abs(curve.y - 400f) < .01f)
        check(abs(curve.bend - 32f) < .01f)
        check(abs(curve.tilt - 9f) < .01f)
    }

    @Test fun rejectsShortOrNoisyTextRatherThanDistortingThePhoto() {
        check(fitReceiptLineCurve(listOf(ReceiptBaselinePoint(0f, 100f), ReceiptBaselinePoint(20f, 102f)), 600, 20f) == null)
        val points = (0..6).map { ReceiptBaselinePoint(it * 90f, if (it % 2 == 0) 100f else 150f) }
        check(fitReceiptLineCurve(points, 600, 20f) == null)
        check(receiptDewarpVertices(600, 900, listOf(ReceiptLineCurve(300f, 0f, 0f), ReceiptLineCurve(600f, 0f, 0f))) == null)
    }

    @Test fun keepsTheMeshOrderedAndThePageEdgesInPlace() {
        val vertices = checkNotNull(receiptDewarpVertices(600, 900, listOf(
            ReceiptLineCurve(200f, 30f, 5f), ReceiptLineCurve(400f, 30f, 5f), ReceiptLineCurve(600f, 30f, 5f)
        )))
        for (col in 0..32) {
            check(vertices[col * 2 + 1] == 0f)
            check(vertices[(64 * 33 + col) * 2 + 1] == 900f)
            for (row in 1..64) check(vertices[(row * 33 + col) * 2 + 1] > vertices[((row - 1) * 33 + col) * 2 + 1])
        }
    }
}
