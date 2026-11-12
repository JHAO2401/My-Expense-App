package com.example.myexpenseapp.data.entity

import kotlinx.serialization.Serializable

@Serializable
data class Group(
    val id: Long = 0,
    val name: String,
    val createdBy: Long,
    val createdAt: Long = System.currentTimeMillis(),
    val isBlocked: Boolean = false
)
