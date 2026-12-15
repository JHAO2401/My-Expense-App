package com.example.myexpenseapp.data.entity

/** Check that the receipt date and time are known. */
internal fun splitTimestampError(dateKnown: Boolean, timeKnown: Boolean): String? = when {
    !dateKnown && !timeKnown -> "Select a date and time before splitting."
    !dateKnown -> "Select a date before splitting."
    !timeKnown -> "Select a time before splitting."
    else -> null
}

/** Check that the receipt date and time are known. */
internal fun SavedReceipt.splitTimestampError(): String? = splitTimestampError(dateKnown, timeKnown)

/** Require a date and time before splitting. */
internal fun SavedReceipt.requireSplitTimestamp() {
    val error = splitTimestampError()
    require(error == null) { error.orEmpty() }
}
