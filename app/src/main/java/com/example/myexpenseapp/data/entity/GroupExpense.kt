package com.example.myexpenseapp.data.entity

import kotlinx.serialization.Serializable

@Serializable
enum class SplitType { EQUAL, EXACT, PERCENT }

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
