package com.example.myexpenseapp.data.entity

import kotlinx.serialization.Serializable

@Serializable
data class UserNotification(
    val id: Long = 0,
    val userId: Long,
    val type: String,
    val reportCount: Int = 0,
    val title: String = "",
    val message: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val isRead: Boolean = false
)
