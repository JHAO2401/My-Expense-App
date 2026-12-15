package com.example.myexpenseapp.data.entity

import java.math.BigDecimal

/** List problems found in receipt amounts. */
internal enum class ReceiptAmountIssue(val message: String) {
    ITEMS("Complete the receipt item names, quantities and amounts."),
    SUBTOTAL("Enter a valid item subtotal."),
    ITEM_MISMATCH("Items and subtotal don’t match."),
    ADJUSTMENTS("Check the tax, fees and discount values."),
    TOTAL("Enter a valid positive receipt total."),
    TOTAL_MISMATCH("Total paid doesn’t match.")
}
/** Store the result of checking receipt amounts. */
internal data class ReceiptAmountCheck(val itemsTotal: BigDecimal?,val subtotal: BigDecimal?,
    val total: BigDecimal?,val expectedTotal: BigDecimal?,val issue: ReceiptAmountIssue?) {
    val matched get()=issue==null
    val difference: BigDecimal? get()=when(issue) {
        ReceiptAmountIssue.ITEM_MISMATCH->itemsTotal?.let {sum->subtotal?.let {sum.subtract(it).abs()}}
        ReceiptAmountIssue.TOTAL_MISMATCH->expectedTotal?.let {sum->total?.let {sum.subtract(it).abs()}}
        else->null
    }
}
