package com.example.myexpenseapp.data.entity

import kotlinx.serialization.Serializable

import java.util.Calendar

@Serializable
enum class BudgetPeriodType {
    DAILY,
    MONTHLY
}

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

fun budgetPeriodBounds(periodType: BudgetPeriodType, timestamp: Long = System.currentTimeMillis(),
    timeZoneId: String = java.util.TimeZone.getDefault().id): Pair<Long, Long> {
    val calendar = Calendar.getInstance(java.util.TimeZone.getTimeZone(timeZoneId)).apply {
        timeInMillis = timestamp
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        if (periodType == BudgetPeriodType.MONTHLY) set(Calendar.DAY_OF_MONTH, 1)
    }
    val start = calendar.timeInMillis
    when (periodType) {
        BudgetPeriodType.DAILY -> calendar.add(Calendar.DAY_OF_MONTH, 1)
        BudgetPeriodType.MONTHLY -> calendar.add(Calendar.MONTH, 1)
    }
    return start to calendar.timeInMillis - 1
}
