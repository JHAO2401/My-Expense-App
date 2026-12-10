package com.example.myexpenseapp.data.entity

import kotlinx.serialization.Serializable

@Serializable
internal data class SplitBillInvitation(
    val id: Long,
    val userId: Long,
    val name: String,
    val status: String
)
