package com.example.myexpenseapp.data.entity

import kotlinx.serialization.Serializable

@Serializable
data class ExpenseShare(
    val groupExpenseId: Long,
    val userId: Long,
    val amountOwed: Double,
    val isSettled: Boolean = false
)
