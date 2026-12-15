package com.example.myexpenseapp.ui.screens

import com.example.myexpenseapp.data.entity.Transaction
import com.example.myexpenseapp.data.entity.TransactionType

/** Keep every event, even in the same hour, so income and expense segments never cancel each other out. */
internal fun financeTrendPoints(transactions: List<Transaction>): List<FinanceTrendPoint> =
    transactions.sortedWith(compareBy<Transaction> { it.date }.thenBy { it.id }).map { transaction ->
        FinanceTrendPoint(transaction.date,
            if (transaction.type == TransactionType.INCOME) transaction.amount else 0.0,
            if (transaction.type == TransactionType.EXPENSE) transaction.amount else 0.0)
    }

/** Calculate cumulative income minus spending. */
internal fun financeTrendBalances(points: List<FinanceTrendPoint>): List<Double> =
    points.runningFold(0.0) { balance, point -> balance + point.income - point.spending }
