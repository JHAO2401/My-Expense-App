package com.example.myexpenseapp.data.entity

import kotlinx.serialization.Serializable

@Serializable
data class GroupMember(
    val groupId: Long,
    val userId: Long,
    val joinedAt: Long = System.currentTimeMillis()
)
