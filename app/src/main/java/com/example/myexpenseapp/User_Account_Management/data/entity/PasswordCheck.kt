package com.example.myexpenseapp.ui.screens

import androidx.compose.ui.graphics.Color

/** List the displayed password strength levels. */
enum class PasswordStrengthLevel(val label: String, val score: Int, val color: Color) {
    EMPTY("", 0, Color.Transparent),
    LOW("Weak password", 1, Color(0xFFE53935)),
    MEDIUM("Medium password", 2, Color(0xFFFB8C00)),
    STRONG("Strong password", 3, Color(0xFF2E7D32))
}

/** Store the password requirements that have been met. */
data class PasswordCheck(
    val hasMinLength: Boolean,
    val hasUppercase: Boolean,
    val hasDigit: Boolean,
    val hasSpecial: Boolean
) {
    val level: PasswordStrengthLevel
        get() {
            val passedCount = listOf(hasMinLength, hasUppercase, hasDigit, hasSpecial).count { it }
            return when {
                passedCount == 0 -> PasswordStrengthLevel.EMPTY
                passedCount in 1..2 || !hasMinLength -> PasswordStrengthLevel.LOW
                passedCount == 3 -> PasswordStrengthLevel.MEDIUM
                else -> PasswordStrengthLevel.STRONG
            }
        }
}
