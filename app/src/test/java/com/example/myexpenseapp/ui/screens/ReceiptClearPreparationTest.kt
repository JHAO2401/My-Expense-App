package com.example.myexpenseapp.ui.screens

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReceiptClearPreparationTest {
    private val paper = floatArrayOf(100f, 50f, 700f, 70f, 680f, 1400f, 120f, 1420f)

    @Test fun acceptsContentInsideTheWholeSlantedSheet() {
        assertTrue(clearCropContains(paper, ClearReceiptRect(160.0, 150.0, 600.0, 1300.0)))
    }

    @Test fun rejectsAPartialCropThatWouldCutOffTheFooterOrCode() {
        assertFalse(clearCropContains(paper, ClearReceiptRect(170.0, 1350.0, 630.0, 1550.0)))
        assertFalse(clearCropContains(paper, ClearReceiptRect(10.0, 300.0, 200.0, 600.0)))
    }
}
