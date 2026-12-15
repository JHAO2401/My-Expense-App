package com.example.myexpenseapp.data.entity

import java.time.LocalDate
import java.time.LocalTime
import kotlinx.serialization.Serializable

/** Identify a fixed amount or percentage adjustment. */
@Serializable
internal enum class ReceiptAdjustmentUnit { AMOUNT, PERCENT }

/** Store one item printed on a receipt. */
@Serializable
internal data class ReceiptLineItem(
    val name: String,
    val quantity: String = "1",
    val amount: String = "",
    val unitPrice: String? = null,
    val itemCode: String? = null
)

/** Store an extra fee printed on a receipt. */
@Serializable
internal data class ReceiptCharge(val name: String, val amount: String, val unit: ReceiptAdjustmentUnit = ReceiptAdjustmentUnit.AMOUNT)

/** Store receipt details detected from text. */
internal data class RecognizedReceipt(
    val merchant: String? = null,
    val date: LocalDate? = null,
    val time: LocalTime? = null,
    val category: String? = null,
    val total: String? = null,
    val currency: String? = null,
    val tax: String? = null,
    val paymentMethod: String? = null,
    val walletHint: String? = null,
    val receiptNumber: String? = null,
    val subtotal: String? = null,
    val taxUnit: ReceiptAdjustmentUnit = ReceiptAdjustmentUnit.AMOUNT,
    val discount: String? = null,
    val discountUnit: ReceiptAdjustmentUnit = ReceiptAdjustmentUnit.AMOUNT,
    val items: List<ReceiptLineItem> = emptyList(),
    val taxRate: String? = null,
    val charges: List<ReceiptCharge> = emptyList()
)

