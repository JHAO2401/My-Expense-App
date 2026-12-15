package com.example.myexpenseapp.data.entity

import java.math.BigDecimal
import java.math.RoundingMode

internal const val MINIMUM_BASE_AMOUNT_MESSAGE="The converted amount must be at least MYR 0.01."

/** Ledger writes use MYR cents; exchange-rate calculations retain their original precision. */
internal fun storedMoneyAmount(value: Double): Double {
    require(value.isFinite()) {"Enter a valid amount."}
    return BigDecimal.valueOf(value).setScale(2,RoundingMode.HALF_UP).toDouble()
}

/** Validate and round a positive amount for storage. */
internal fun positiveStoredMoneyAmount(value: Double): Double {
    require(value.isFinite() && value>0) {"Enter a valid positive amount."}
    val stored=storedMoneyAmount(value)
    require(stored>0) {MINIMUM_BASE_AMOUNT_MESSAGE}
    return stored
}

/** Return the transaction with a valid stored amount. */
internal fun Transaction.withStoredAmount(): Transaction=copy(amount=positiveStoredMoneyAmount(amount))
