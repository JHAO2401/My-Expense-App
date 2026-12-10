package com.example.myexpenseapp.data.entity

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** The home activity window expires records after seven complete 24-hour periods. */
object TransactionTimeline {
    const val WINDOW_MILLIS = 7L * 24 * 60 * 60 * 1000

    fun isRecent(transaction: Transaction, nowMillis: Long): Boolean =
        transaction.date > nowMillis - WINDOW_MILLIS && transaction.date <= nowMillis

    fun recent(transactions: List<Transaction>, nowMillis: Long): List<Transaction> =
        transactions.filter { isRecent(it, nowMillis) }
            .sortedWith(compareByDescending<Transaction> { it.date }.thenByDescending { it.id })

    fun groupByDay(
        transactions: List<Transaction>,
        zone: ZoneId = ZoneId.systemDefault()
    ): List<TransactionDay> = transactions
        .sortedWith(compareByDescending<Transaction> { it.date }.thenByDescending { it.id })
        .groupBy { Instant.ofEpochMilli(it.date).atZone(zone).toLocalDate() }
        .map { (date, records) ->
            TransactionDay(
                date = date,
                records = records,
                netAmount = records.sumOf { if (it.type == TransactionType.INCOME) it.amount else -it.amount }
            )
        }
}

data class TransactionDay(
    val date: LocalDate,
    val records: List<Transaction>,
    val netAmount: Double
)
