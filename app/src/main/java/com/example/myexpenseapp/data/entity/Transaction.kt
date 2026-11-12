package com.example.myexpenseapp.data.entity

import kotlinx.serialization.Serializable

@Serializable
enum class TransactionType { INCOME, EXPENSE }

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
    val receiptImageUri: String? = null
)

data class TransactionReportResult(
    val userId: Long,
    val reportCount: Int,
    val accountBlocked: Boolean,
    val alreadyReported: Boolean
)
