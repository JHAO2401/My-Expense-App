package com.example.myexpenseapp.ui.screens

/** Check password length and required characters. */
fun evaluatePassword(password: String): PasswordCheck {
    if (password.isEmpty()) {
        return PasswordCheck(hasMinLength = false, hasUppercase = false, hasDigit = false, hasSpecial = false)
    }
    val hasMinLength = password.length >= 8
    val hasUppercase = password.any { it.isUpperCase() }
    val hasDigit = password.any { it.isDigit() }
    val hasSpecial = password.any { !it.isLetterOrDigit() }
    return PasswordCheck(hasMinLength, hasUppercase, hasDigit, hasSpecial)
}
