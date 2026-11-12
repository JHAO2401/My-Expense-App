package com.example.myexpenseapp.data.entity

enum class UserRole { ADMIN, USER }

data class AppUser(
    val id: Long = 0,
    val email: String,
    val password: String,
    val name: String,
    val role: UserRole = UserRole.USER,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val failedLoginAttempts: Int = 0
)

data class LoginResult(
    val user: AppUser? = null,
    val accountFound: Boolean = false,
    val accountLocked: Boolean = false,
    val remainingAttempts: Int? = null
)
