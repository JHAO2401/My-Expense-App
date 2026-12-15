package com.example.myexpenseapp.data.entity

import kotlinx.serialization.Serializable

/** List how often a recurring bill repeats. */
@Serializable
enum class CycleType { DAILY, WEEKLY, MONTHLY }

/** Store a recurring bill and its next reminder. */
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
