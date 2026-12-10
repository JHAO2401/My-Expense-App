package com.example.myexpenseapp.ui.screens

import com.example.myexpenseapp.data.entity.*
import org.junit.Assert.*
import org.junit.Test

class SplitTimestampValidationTest {
    private val valid = ReceiptDraft(merchant = "Cafe", date = "23/11/2026", time = "12:00 AM",
        total = "20.00", subtotal = "20.00", currency = "MYR", items = listOf(ReceiptLineItem("Tea", "2", "20.00")))
    private fun bill(draft: ReceiptDraft) = SplitBillDocument(receipt = draft.snapshot(1, null, null),
        people = listOf(SplitPerson("user:1", "Alice", 1), SplitPerson("user:2", "Bob", 2)))
        .assignUnit(0, "user:1").assignUnit(0, "user:2")

    @Test fun missingBothNeverUsesTheSnapshotFallbackAsAReviewedTimestamp() {
        val draft = valid.copy(date = "", time = "")
        assertEquals("Select a date and time before splitting.", draft.splitTimestampError())
        val document = bill(draft)
        assertTrue(document.receipt.purchaseDate > 0)
        assertEquals("Select a date and time before splitting.", document.validationError())
        assertThrows(IllegalArgumentException::class.java) { document.receipt.requireSplitTimestamp() }
    }
    @Test fun missingDateOrTimeReportsTheSpecificField() {
        assertEquals("Select a date before splitting.", bill(valid.copy(date = "")).validationError())
        assertEquals("Select a time before splitting.", bill(valid.copy(time = "")).validationError())
        assertEquals("Select a date before splitting.", valid.copy(date = "not a date").splitTimestampError())
        assertEquals("Select a time before splitting.", valid.copy(time = "25:99").splitTimestampError())
    }
    @Test fun midnightIsAnExplicitValidTimeAndCanBeConfirmed() {
        assertNull(valid.splitTimestampError())
        val document = bill(valid)
        assertTrue(document.receipt.dateKnown)
        assertTrue(document.receipt.timeKnown)
        assertNull(document.validationError())
        document.receipt.requireSplitTimestamp()
        assertEquals(listOf(1000L, 1000L), document.totals().map { it.totalCents })
    }
    @Test fun clearingPreviouslyKnownTimeRequiresChoosingItAgain() {
        assertNull(bill(valid).validationError())
        assertEquals("Select a time before splitting.", bill(valid.copy(time = "")).validationError())
        assertNull(bill(valid.copy(time = "1:05 PM")).validationError())
    }
    @Test fun timestampErrorsFollowTheSelectedLanguage() {
        assertEquals("分账前请选择日期和时间。", localizedSystemMessage("Select a date and time before splitting.", "zh"))
        assertEquals("分账前请选择日期。", localizedSystemMessage("Select a date before splitting.", "zh"))
        assertEquals("分账前请选择时间。", localizedSystemMessage("Select a time before splitting.", "zh"))
        assertEquals("Select a time before splitting.", localizedSystemMessage("Select a time before splitting.", "en"))
    }
}
