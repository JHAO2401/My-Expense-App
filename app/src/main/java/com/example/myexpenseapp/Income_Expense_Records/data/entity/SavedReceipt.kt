package com.example.myexpenseapp.data.entity

import kotlinx.serialization.Serializable

/** Store the details and photos of a saved receipt. */
@Serializable
internal data class SavedReceipt(
    val id: String,
    val userId: Long,
    val merchant: String,
    val purchaseDate: Long,
    val timeKnown: Boolean,
    val savedAt: Long,
    val total: String,
    val currency: String,
    val tax: String?,
    val paymentMethod: String? = null,
    val category: String?,
    val wallet: String?,
    val codes: List<String>,
    val pages: List<String>,
    val transactionId: Long? = null,
    val dateKnown: Boolean = true,
    val items: List<ReceiptLineItem> = emptyList(),
    val subtotal: String? = null,
    val taxUnit: ReceiptAdjustmentUnit = ReceiptAdjustmentUnit.AMOUNT,
    val discount: String? = null,
    val discountUnit: ReceiptAdjustmentUnit = ReceiptAdjustmentUnit.AMOUNT,
    val categoryIcon: String? = null,
    val walletId: Long? = null,
    val sourceUrl: String? = null,
    val fingerprint: String? = null,
    val reviewed: Boolean = false,
    val rawText: String = "",
    val taxRate: String? = null,
    val charges: List<ReceiptCharge> = emptyList(),
    val originalPages: List<String> = emptyList()
)

