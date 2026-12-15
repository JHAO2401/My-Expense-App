package com.example.myexpenseapp.data.entity

import kotlinx.serialization.Serializable

/** Store one member's share of a group expense. */
@Serializable
data class ExpenseShare(
    val groupExpenseId: Long,
    val userId: Long,
    val amountOwed: Double,
    val isSettled: Boolean = false
)
