package com.example.myexpenseapp.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

@RunWith(JUnit4::class)
class ReceiptCodeDeliveryGateTest {
    @Test
    fun doesNotReopenTheSameCodeUntilItLeavesTheCamera() {
        val gate = ReceiptCodeDeliveryGate()
        assertEquals("RCP-001", gate.accept("RCP-001", 0))
        assertNull(gate.accept("RCP-001", 5000))
        assertNull(gate.accept(null, 5100))
        assertNull(gate.accept("RCP-001", 5500))
        assertNull(gate.accept(null, 6000))
        assertNull(gate.accept(null, 6800))
        assertEquals("RCP-001", gate.accept("RCP-001", 6900))
    }

    @Test
    fun acceptsADifferentQrOrBarcodeWithoutWaitingForAnEmptyScene() {
        val gate = ReceiptCodeDeliveryGate()
        val link = "https://example.com/receipt/123"
        assertEquals(link, gate.accept(link, 0))
        assertEquals("001234567890", gate.accept("001234567890", 10))
        assertNull(gate.accept("001234567890", 20))
    }
}
