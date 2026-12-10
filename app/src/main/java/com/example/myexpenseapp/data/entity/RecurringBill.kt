package com.example.myexpenseapp.data.entity

import kotlinx.serialization.Serializable

@Serializable
enum class CycleType { DAILY, WEEKLY, MONTHLY }

@Serializable
data class RecurringBill(
    val id: Long = 0,
    val userId: Long,
    val name: String,
    val amount: Double,
    val categoryId: Long? = null,
    val cycleType: CycleType = CycleType.MONTHLY,
    val dayOfMonth: Int = 1,
    val nextDueDate: Long,
    val isActive: Boolean = true,
    val avatar: String = "🧾",
    val completionLockedUntil: Long = 0
)
