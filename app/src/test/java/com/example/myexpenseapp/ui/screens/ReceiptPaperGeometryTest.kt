package com.example.myexpenseapp.ui.screens

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

@RunWith(JUnit4::class)
class ReceiptPaperGeometryTest {
    @Test fun locatesTheFourSidesOfDifferentSizedSheets() {
        val small = checkNotNull(receiptBoundaryQuad(listOf(
            ReceiptBoundaryPoint(180f, 150f), ReceiptBoundaryPoint(300f, 160f),
            ReceiptBoundaryPoint(310f, 450f), ReceiptBoundaryPoint(170f, 440f)
        ), 600, 900, 37500))
        val large = checkNotNull(receiptBoundaryQuad(listOf(
            ReceiptBoundaryPoint(100f, 50f), ReceiptBoundaryPoint(500f, 70f),
            ReceiptBoundaryPoint(520f, 800f), ReceiptBoundaryPoint(80f, 820f)
        ), 600, 900, 310000))
        check(small[0] > large[0] && small[2] < large[2])
        check(small[1] > large[1] && small[5] < large[5])
    }

    @Test fun rejectsACupOrPlateInsteadOfFittingADiamondAroundIt() {
        val circle = (0 until 100).map { index ->
            val angle = index * 2 * PI / 100
            ReceiptBoundaryPoint((300 + 150 * cos(angle)).toFloat(), (400 + 150 * sin(angle)).toFloat())
        }
        check(receiptBoundaryQuad(circle, 600, 900, 70000) == null)
    }

    @Test fun keepsMinorWrinklesButRejectsAnIrregularBackground() {
        val sheet = listOf(
            ReceiptBoundaryPoint(100f, 50f), ReceiptBoundaryPoint(300f, 45f), ReceiptBoundaryPoint(500f, 60f),
            ReceiptBoundaryPoint(510f, 450f), ReceiptBoundaryPoint(500f, 820f),
            ReceiptBoundaryPoint(300f, 825f), ReceiptBoundaryPoint(100f, 820f), ReceiptBoundaryPoint(92f, 450f)
        )
        check(receiptBoundaryQuad(sheet, 600, 900, 300000) != null)
        check(receiptBoundaryQuad(listOf(
            ReceiptBoundaryPoint(50f, 50f), ReceiptBoundaryPoint(550f, 50f), ReceiptBoundaryPoint(550f, 250f),
            ReceiptBoundaryPoint(250f, 250f), ReceiptBoundaryPoint(250f, 800f), ReceiptBoundaryPoint(50f, 800f)
        ), 600, 900, 180000) == null)
    }
}
