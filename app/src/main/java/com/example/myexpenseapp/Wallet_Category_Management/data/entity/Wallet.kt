package com.example.myexpenseapp.data.entity

import kotlinx.serialization.Serializable

/** Store the wallet balance and card settings. */
@Serializable
data class Wallet(
    val id: Long = 0,
    val userId: Long,
    val name: String,
    val balance: Double = 0.0,
    val currency: String = "MYR",
    val color: String = "#7968F2",
    val isDefault: Boolean = false,
    val includeSavingsInBalance: Boolean = false
)

