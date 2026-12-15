package com.example.myexpenseapp.data.entity

import kotlinx.serialization.Serializable

/** Identify an income or expense record. */
@Serializable
enum class TransactionType { INCOME, EXPENSE }

/** Store one income or expense record. */
@Serializable
data class Transaction(
    val id: Long = 0,
    val walletId: Long,
    val categoryId: Long? = null,
    val userId: Long,
    val amount: Double,
    val type: TransactionType = TransactionType.EXPENSE,
    val note: String? = null,
    val date: Long = System.currentTimeMillis(),
    val receiptImageUri: String? = null,
    val groupExpenseId: Long? = null,
    val recurringBillId: Long? = null,
    val splitBill: kotlinx.serialization.json.JsonObject? = null
)

