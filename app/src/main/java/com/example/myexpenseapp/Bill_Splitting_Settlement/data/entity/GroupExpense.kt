package com.example.myexpenseapp.data.entity

import kotlinx.serialization.Serializable

/** Identify the way a group bill is divided. */
@Serializable
enum class SplitType { EQUAL, EXACT, PERCENT }

/** Store a shared expense recorded in a group. */
@Serializable
data class GroupExpense(
    val id: Long = 0,
    val groupId: Long,
    val paidBy: Long,
    val amount: Double,
    val description: String,
    val date: Long = System.currentTimeMillis(),
    val splitType: SplitType = SplitType.EQUAL,
    val splitBill: kotlinx.serialization.json.JsonObject? = null
)
