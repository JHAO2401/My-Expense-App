package com.example.myexpenseapp.data.entity

import java.math.BigDecimal
import java.math.RoundingMode

/** Convert a finite money amount into cents. */
internal fun moneyCents(value: Double): Long {
    require(value.isFinite()) {"Enter a valid amount."}
    return BigDecimal.valueOf(value).movePointRight(2).setScale(0,RoundingMode.HALF_UP).longValueExact()
}


