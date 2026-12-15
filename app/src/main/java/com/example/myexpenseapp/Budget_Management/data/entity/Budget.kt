package com.example.myexpenseapp.data.entity

import kotlinx.serialization.Serializable


/** List the supported budget periods. */
@Serializable
enum class BudgetPeriodType {
    DAILY,
    MONTHLY
}

/** Store the user's budget amount and period. */
@Serializable
data class Budget(
    val id: Long = 0,
    val userId: Long,
    val categoryId: Long? = null,
    val amount: Double,
    val periodMonth: Int,
    val startDate: Long,
    val endDate: Long,
    val alertThreshold: Double = 0.8,
    val periodType: BudgetPeriodType = BudgetPeriodType.MONTHLY,
    val timeZoneId: String = java.util.TimeZone.getDefault().id
)

