package com.example.myexpenseapp.data.repository

import kotlinx.serialization.Serializable

/** Include zero and false values in updates. */
@Serializable
internal data class SavingsGoalSettingsUpdate(
    val name: String,
    val targetAmount: Double,
    val targetDate: Long,
    val icon: String,
    val color: String,
    /** Turn auto-save on or off. */
    val autoSaveIncome: Boolean,
    /** Amount saved from each income. */
    val autoSaveAmount: Double
)

/** Update the amount already saved. */
@Serializable
internal data class SavingsGoalProgressUpdate(val currentAmount: Double)
