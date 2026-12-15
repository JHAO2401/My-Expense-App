package com.example.myexpenseapp.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReceiptClearLayoutTest {
    private val name = ScanTextPiece("crystal Lamps (Qty:", 180.0, 100.0, 280.0, 24.0)
    private val quantity = ScanTextPiece("1)", 50.0, 134.0, 20.0, 24.0)
    private val amount = ScanTextPiece("RM 199.00", 540.0, 134.0, 100.0, 24.0)

    @Test fun keepsTiltedNeighbouringRowsSeparateDespiteOverlappingAxisBounds() {
        val angle = .0872664626
        val first = ScanTextPiece("A LONG RECEIPT LINE", 250.0, 100.0, 400.0, 20.0, angle)
        val next = first.copy(y = 100.0 + kotlin.math.cos(angle) * 28, x = 250.0 - kotlin.math.sin(angle) * 28)
        assertTrue(first.clearBounds().intersects(next.clearBounds()))
        assertTrue(!clearTextOverlaps(first, next, 1.0))
        assertTrue(clearTextOverlaps(first, first.copy(y = 110.0)))
    }

    @Test fun reunitesOnlyTheWrappedQuantityAndKeepsThePriceColumn() {
        val result = clearReceiptPlacements(listOf(name, quantity, amount))
        assertEquals(listOf(name, quantity, amount), result.map { it.source })
        assertEquals(100.0, result[1].target.y, .01)
        assertEquals(100.0, result[2].target.y, .01)
        assertEquals(amount.x, result[2].target.x, .01)
        assertTrue(result[1].target.clearBounds().left > name.clearBounds().right)
        assertTrue(result[1].target.clearBounds().right < amount.clearBounds().left)
        assertEquals(1, result.map { it.group }.distinct().size)
    }

    @Test fun contrastReadsConfirmWordsAtTheSamePosition() {
        val gray = name.copy(text = "STRIPLOIN 300G")
        val contrasted = gray.copy(text = "Striploin 300G", x = gray.x + 2, y = gray.y + 2)
        val nextRow = contrasted.copy(y = gray.y + gray.height)
        assertTrue(gray.agreesWith(contrasted))
        assertTrue(!gray.agreesWith(nextRow))
        assertTrue(!gray.agreesWith(contrasted.copy(text = "STRIPLOIN 350G")))
    }

    @Test fun aiConfirmsObservedWordsWithoutInventingGlyphsOrChangingMoney() {
        val scanned = name.copy(text = "Subtoa", confidence = .40f)
        val alternate = scanned.copy(text = "Subtotal", confidence = .79f)
        val wrongPrice = amount.copy(text = "99.00")
        val differentPrice = amount.copy(text = "RM 198.00")
        val confirmed = confirmClearReceiptText(
            listOf(scanned, alternate, amount, wrongPrice, differentPrice),
            listOf("Subtotal RM 199.00", "TOTAL RM 198.00", "Unlocated text")
        )
        assertEquals(listOf(alternate, amount, differentPrice), confirmed)
        val pieces = preferConfirmedReceiptText(listOf(scanned, wrongPrice), confirmed)
        assertEquals(listOf(scanned.copy(text = "Subtotal"), wrongPrice), pieces)
    }

    @Test fun neverMovesTextAcrossAnExistingTableRuling() {
        val result = clearReceiptPlacements(listOf(name, quantity, amount),
            listOf(ClearReceiptRect(35.0, 120.0, 600.0, 122.0)))
        assertTrue(result.all { it.source == it.target })
    }

    @Test fun leavesAnOccupiedCellAndAnotherColumnAlone() {
        val other = ScanTextPiece("SKU", 335.0, 100.0, 40.0, 24.0)
        assertTrue(clearReceiptPlacements(listOf(name, quantity, amount, other)).all { it.source == it.target })
        val otherColumn = quantity.copy(x = 400.0)
        assertTrue(clearReceiptPlacements(listOf(name, otherColumn, amount)).all { it.source == it.target })
        val overlappingSource = ScanTextPiece("SKU", 55.0, 140.0, 50.0, 24.0)
        assertTrue(clearReceiptPlacements(listOf(name, quantity, amount, overlappingSource)).all { it.source == it.target })
    }

    @Test fun doesNotMoveOrdinaryRowsOrInventACellForMissingText() {
        val pieces = listOf(name.copy(text = "Lamp"), amount.copy(y = 100.0),
            ScanTextPiece("Delivery Fee", 140.0, 180.0, 200.0, 24.0))
        assertTrue(clearReceiptPlacements(pieces).all { it.source == it.target })
        assertTrue(clearReceiptPlacements(emptyList()).isEmpty())
    }
}
