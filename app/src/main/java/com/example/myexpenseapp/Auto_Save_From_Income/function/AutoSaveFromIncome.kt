package com.example.myexpenseapp.ui.screens

import com.example.myexpenseapp.data.preferences.tr

/** Check the amount to save from each income. */
internal fun configuredAutoSaveAmount(enabled: Boolean, input: String): Double? {
    if (!enabled) return null
    val amount = input.toDoubleOrNull()
    require(amount != null && amount > 0) {
        tr("Enter an amount to save from each income.", "请输入每次收入要存入的金额。")
    }
    return amount
}
