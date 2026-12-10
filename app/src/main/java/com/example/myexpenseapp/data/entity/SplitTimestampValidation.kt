package com.example.myexpenseapp.data.entity

internal fun splitTimestampError(dateKnown: Boolean, timeKnown: Boolean): String? = when {
    !dateKnown && !timeKnown -> "Select a date and time before splitting."
    !dateKnown -> "Select a date before splitting."
    !timeKnown -> "Select a time before splitting."
    else -> null
}

internal fun SavedReceipt.splitTimestampError(): String? = splitTimestampError(dateKnown, timeKnown)

internal fun SavedReceipt.requireSplitTimestamp() {
    val error = splitTimestampError()
    require(error == null) { error.orEmpty() }
}
