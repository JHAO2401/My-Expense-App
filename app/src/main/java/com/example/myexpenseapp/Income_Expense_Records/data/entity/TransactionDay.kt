package com.example.myexpenseapp.data.entity

import java.time.LocalDate


/** Store a day's transactions and net amount. */
data class TransactionDay(
    val date: LocalDate,
    val records: List<Transaction>,
    val netAmount: Double
)
