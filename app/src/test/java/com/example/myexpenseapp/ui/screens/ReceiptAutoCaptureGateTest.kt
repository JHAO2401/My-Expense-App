package com.example.myexpenseapp.ui.screens

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

@RunWith(JUnit4::class)
class ReceiptAutoCaptureGateTest {
    private val page = floatArrayOf(.2f, .1f, .8f, .1f, .8f, .9f, .2f, .9f)

    @Test
    fun waitsForReadableTextAndAStationaryPage() {
        val gate = ReceiptAutoCaptureGate()
        assertFalse(gate.update(page, false, 0))
        assertFalse(gate.update(page, false, 2000))
        assertFalse(gate.update(page, true, 2100))
        assertFalse(gate.update(page, true, 3200))
        val moved = page.mapIndexed { index, value -> value + if (index % 2 == 0) .04f else 0f }.toFloatArray()
        assertFalse(gate.update(moved, true, 3300))
        assertFalse(gate.update(moved, true, 4400))
        assertTrue(gate.update(moved, true, 4500))
    }

    @Test
    fun capturesOnceAndRearmsOnlyAfterThePageIsRemoved() {
        val gate = ReceiptAutoCaptureGate()
        assertFalse(gate.update(page, true, 0))
        assertTrue(gate.update(page, true, 1200))
        assertFalse(gate.update(page, true, 5000))
        assertFalse(gate.update(null, false, 5100))
        assertFalse(gate.update(page, true, 5500))
        assertFalse(gate.update(null, false, 6000))
        assertFalse(gate.update(null, false, 6800))
        assertFalse(gate.update(page, true, 6900))
        assertTrue(gate.update(page, true, 8100))
    }

    @Test
    fun refusesClippedTinyAndInvalidBoundaries() {
        val gate = ReceiptAutoCaptureGate()
        for (boundary in listOf(
            floatArrayOf(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f),
            floatArrayOf(.4f, .4f, .5f, .4f, .5f, .5f, .4f, .5f),
            floatArrayOf(Float.NaN, .1f, .8f, .1f, .8f, .9f, .2f, .9f)
        )) {
            assertFalse(gate.update(boundary, true, 0))
            assertFalse(gate.update(boundary, true, 2000))
        }
    }
}
