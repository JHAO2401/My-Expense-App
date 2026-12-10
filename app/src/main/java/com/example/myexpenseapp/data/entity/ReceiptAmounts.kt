package com.example.myexpenseapp.data.entity

import java.math.BigDecimal
import java.math.RoundingMode

internal enum class ReceiptAmountIssue(val message: String) {
    ITEMS("Complete the receipt item names, quantities and amounts."),
    SUBTOTAL("Enter a valid item subtotal."),
    ITEM_MISMATCH("Items and subtotal don’t match."),
    ADJUSTMENTS("Check the tax, fees and discount values."),
    TOTAL("Enter a valid positive receipt total."),
    TOTAL_MISMATCH("Total paid doesn’t match.")
}
internal data class ReceiptAmountCheck(val itemsTotal: BigDecimal?,val subtotal: BigDecimal?,
    val total: BigDecimal?,val expectedTotal: BigDecimal?,val issue: ReceiptAmountIssue?) {
    val matched get()=issue==null
    val difference: BigDecimal? get()=when(issue) {
        ReceiptAmountIssue.ITEM_MISMATCH->itemsTotal?.let {sum->subtotal?.let {sum.subtract(it).abs()}}
        ReceiptAmountIssue.TOTAL_MISMATCH->expectedTotal?.let {sum->total?.let {sum.subtract(it).abs()}}
        else->null
    }
}
internal fun receiptAmountCheck(items: List<ReceiptLineItem>,subtotal: String?,total: String,
    tax: String?=null,taxUnit: ReceiptAdjustmentUnit=ReceiptAdjustmentUnit.AMOUNT,
    discount: String?=null,discountUnit: ReceiptAdjustmentUnit=ReceiptAdjustmentUnit.AMOUNT,
    charges: List<ReceiptCharge> = emptyList()): ReceiptAmountCheck {
    fun cents(amount: BigDecimal)=amount.setScale(2,RoundingMode.HALF_UP)
    val rows=items.map {receiptMoney(it.amount)}
    val sum=if(rows.all {it!=null && it.signum()>=0})rows.fold(BigDecimal.ZERO) {n,v->n+cents(checkNotNull(v))} else null
    val base=if(subtotal.isNullOrBlank())sum else receiptMoney(subtotal)?.let(::cents)
    val paid=receiptMoney(total)?.let(::cents)
    fun problem(issue: ReceiptAmountIssue,expected: BigDecimal?=null)=ReceiptAmountCheck(sum,base,paid,expected,issue)
    if(items.isEmpty() || sum==null || items.any {ReceiptParser.cleanItemName(it.name).isBlank() || receiptMoney(it.quantity)?.signum()!=1})
        return problem(ReceiptAmountIssue.ITEMS)
    if(base==null || base.signum()<0)return problem(ReceiptAmountIssue.SUBTOTAL)
    if(sum.compareTo(base)!=0)return problem(ReceiptAmountIssue.ITEM_MISMATCH)
    fun value(text: String?)=if(text.isNullOrBlank())BigDecimal.ZERO else receiptMoney(text)
    fun valid(text: String?,unit: ReceiptAdjustmentUnit,signed: Boolean=false): Boolean {
        val amount=value(text) ?: return false
        return if(unit==ReceiptAdjustmentUnit.PERCENT)amount>=BigDecimal.ZERO && amount<=BigDecimal(100)
            else signed || amount.signum()>=0
    }
    if(!valid(tax,taxUnit) || !valid(discount,discountUnit) ||
        charges.any {it.name.isBlank() || receiptMoney(it.amount)==null || !valid(it.amount,it.unit,true)})
        return problem(ReceiptAmountIssue.ADJUSTMENTS)
    fun adjustment(text: String?,unit: ReceiptAdjustmentUnit,on: BigDecimal): BigDecimal {
        val amount=checkNotNull(value(text))
        return if(unit==ReceiptAdjustmentUnit.PERCENT)on.multiply(amount).movePointLeft(2) else amount
    }
    val fees=charges.fold(BigDecimal.ZERO) {n,fee->n+adjustment(fee.amount,fee.unit,base)}
    val expected=cents(base+fees+adjustment(tax,taxUnit,base+fees)-adjustment(discount,discountUnit,base))
    if(paid==null || paid.signum()<=0 || paid>BigDecimal("1000000000000"))return problem(ReceiptAmountIssue.TOTAL,expected)
    if(paid.compareTo(expected)!=0)return problem(ReceiptAmountIssue.TOTAL_MISMATCH,expected)
    return ReceiptAmountCheck(sum,base,paid,expected,null)
}

internal fun SavedReceipt.amountCheck()=receiptAmountCheck(items,subtotal,total,tax,taxUnit,discount,discountUnit,charges)
