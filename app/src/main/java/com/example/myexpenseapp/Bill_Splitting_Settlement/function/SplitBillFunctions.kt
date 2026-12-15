package com.example.myexpenseapp.data.entity

import java.math.BigDecimal
import java.math.RoundingMode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement

internal val splitBillJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }
/** Read split bill details from JSON. */
internal fun JsonObject.splitBillDocument(): SplitBillDocument? =
    try { splitBillJson.decodeFromJsonElement<SplitBillDocument>(this) } catch (_: IllegalArgumentException) { null }

/** Read a decimal within the supported range. */
internal fun splitDecimal(value: String): BigDecimal? =
    value.trim().toBigDecimalOrNull()?.takeIf { it.scale() <= 12 && it.abs() <= BigDecimal("100000000000000") }

/** Convert a receipt amount into cents. */
internal fun splitMoneyCents(value: String): Long =
    (splitDecimal(value) ?: BigDecimal.ZERO).multiply(BigDecimal(100)).setScale(0, RoundingMode.HALF_UP).longValueExact()

/** Largest-remainder apportionment: every cent is assigned, with stable person order for ties. */
internal fun splitCents(total: Long, weights: List<BigDecimal>): List<Long> {
    require(total >= 0 && weights.all { it.signum() >= 0 })
    val sum = weights.sumOf { it }
    if (sum.signum() == 0) return weights.map { 0L }
    val exact = weights.map { BigDecimal(total).multiply(it).divide(sum, 24, RoundingMode.HALF_UP) }
    val result = exact.map { it.setScale(0, RoundingMode.FLOOR).longValueExact() }.toMutableList()
    val order = exact.indices.sortedWith(compareByDescending<Int> { exact[it] - BigDecimal(result[it]) }.thenBy { it })
    val remaining = total - result.sum()
    require(remaining <= weights.size)
    repeat(remaining.toInt()) { result[order[it]]++ }
    return result
}
