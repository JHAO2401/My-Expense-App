package com.example.myexpenseapp.data.entity

import kotlinx.serialization.Serializable

/** Store an account notification and its related details. */
@Serializable
data class UserNotification(
    val id: Long = 0,
    val userId: Long,
    val type: String,
    val reportCount: Int = 0,
    val title: String = "",
    val message: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val isRead: Boolean = false,
    val actorId: Long? = null,
    val groupId: Long? = null,
    val status: String? = null,
    val billId: String? = null,
    val isDismissed: Boolean = false,
    val eventKey: String? = null,
    val financeDetail: kotlinx.serialization.json.JsonObject? = null
)
