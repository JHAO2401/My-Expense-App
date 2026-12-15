package com.example.myexpenseapp.data.entity

/** Store the user's account and profile details. */
data class AppUser(
    val id: Long = 0,
    val email: String,
    val password: String,
    val name: String,
    val createdAt: Long = System.currentTimeMillis()
)
