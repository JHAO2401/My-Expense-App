package com.example.myexpenseapp.data.entity

import kotlinx.serialization.Serializable

/** Store a user's membership in a group. */
@Serializable
data class GroupMember(
    val groupId: Long,
    val userId: Long,
    val joinedAt: Long = System.currentTimeMillis()
)
