package com.example.myexpenseapp.data.entity

import org.junit.Assert.*
import org.junit.Test
import java.math.BigDecimal

class ReceiptAmountsTest {
    private val items=listOf(ReceiptLineItem("Lorem","1","1.30"),ReceiptLineItem("Ipsum","1","2.20"),
        ReceiptLineItem("Dolor","1","3.30"),ReceiptLineItem("Consectetur","1","4.60"))
    @Test fun suppliedMismatchCannotUseTheReceiptUntilTheItemSubtotalMatches() {
        val bad=receiptAmountCheck(items,"16.50","16.50")
        assertEquals(ReceiptAmountIssue.ITEM_MISMATCH,bad.issue);assertEquals(BigDecimal("5.10"),bad.difference)
        assertTrue(receiptAmountCheck(items,"11.40","11.40").matched)
    }
    @Test fun aSingleCentMismatchIsNeverTreatedAsMatching() {
        assertFalse(receiptAmountCheck(items,"11.41","11.41").matched)
        assertFalse(receiptAmountCheck(items,"11.40","11.41").matched)
    }
    @Test fun totalsMustIncludeAllFeesTaxAndDiscount() {
        val rows=listOf(ReceiptLineItem("Meal","1","100.00"))
        val fees=listOf(ReceiptCharge("Service","10",ReceiptAdjustmentUnit.PERCENT))
        val check=receiptAmountCheck(rows,"100","111.60","6",ReceiptAdjustmentUnit.PERCENT,"5",ReceiptAdjustmentUnit.AMOUNT,fees)
        assertTrue(check.matched);assertEquals(BigDecimal("111.60"),check.expectedTotal)
        assertEquals(ReceiptAmountIssue.TOTAL_MISMATCH,receiptAmountCheck(rows,"100","111.61","6",ReceiptAdjustmentUnit.PERCENT,"5",ReceiptAdjustmentUnit.AMOUNT,fees).issue)
    }
    @Test fun fractionalPercentageMathRoundsOnceToTheDisplayedCent() {
        val rows=listOf(ReceiptLineItem("Meal","1","34.91"))
        assertTrue(receiptAmountCheck(rows,"34.91","37.00","6",ReceiptAdjustmentUnit.PERCENT).matched)
    }
    @Test fun explicitCashRoundingCanReconcileTheReceipt() {
        val rows=listOf(ReceiptLineItem("Meal","1","11.42"))
        assertTrue(receiptAmountCheck(rows,"11.42","11.40",charges=listOf(ReceiptCharge("Rounding","-0.02"))).matched)
        assertFalse(receiptAmountCheck(rows,"11.42","11.40").matched)
    }
    @Test fun absentPrintedSubtotalStillChecksTheFullItemSum() {
        assertTrue(receiptAmountCheck(items,null,"11.40").matched)
        assertFalse(receiptAmountCheck(items,null,"16.50").matched)
    }
    @Test fun incompleteItemsAndInvalidAdjustmentsCannotBypassMatching() {
        assertFalse(receiptAmountCheck(emptyList(),"10","10").matched)
        assertFalse(receiptAmountCheck(items.map {it.copy(quantity="0")},"11.40","11.40").matched)
        assertFalse(receiptAmountCheck(items,"11.40","11.40","oops").matched)
        assertFalse(receiptAmountCheck(items,"11.40","11.40","101",ReceiptAdjustmentUnit.PERCENT).matched)
        assertFalse(receiptAmountCheck(items,"11.40","11.40",charges=listOf(ReceiptCharge("","0"))).matched)
        assertFalse(receiptAmountCheck(items,"11.40","0").matched)
    }
}
