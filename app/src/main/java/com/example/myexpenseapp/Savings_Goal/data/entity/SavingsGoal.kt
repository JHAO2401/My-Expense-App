package com.example.myexpenseapp.data.entity

import kotlinx.serialization.Serializable

/** Store the savings target and current progress. */
@Serializable
data class SavingsGoal(
    val id: Long = 0,
    val userId: Long,
    val name: String,
    val targetAmount: Double,
    val currentAmount: Double = 0.0,
    val targetDate: Long,
    val icon: String = "savings",
    val color: String = "#6200EE",
    val autoSaveIncome: Boolean = false,
    val autoSaveAmount: Double = 0.0
)
