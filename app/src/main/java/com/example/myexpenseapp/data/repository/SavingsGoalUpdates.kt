package com.example.myexpenseapp.data.repository

import kotlinx.serialization.Serializable

/** No defaults: zero amounts and turning auto-save off must be included in PATCH requests. */
@Serializable
internal data class SavingsGoalSettingsUpdate(
    val name: String,
    val targetAmount: Double,
    val targetDate: Long,
    val icon: String,
    val color: String,
    val autoSaveIncome: Boolean,
    val autoSaveAmount: Double
)

@Serializable
internal data class SavingsGoalProgressUpdate(val currentAmount: Double)
