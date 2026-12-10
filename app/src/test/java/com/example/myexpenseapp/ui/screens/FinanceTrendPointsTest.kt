package com.example.myexpenseapp.ui.screens

import com.example.myexpenseapp.data.entity.Transaction
import com.example.myexpenseapp.data.entity.TransactionType
import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar

class FinanceTrendPointsTest {
    private fun time(day: Int, hour: Int = 10, minute: Int = 0): Long =
        Calendar.getInstance().apply { clear(); set(2026, 10, day, hour, minute) }.timeInMillis
    private fun row(id: Long, amount: Double, type: TransactionType, date: Long) =
        Transaction(id, 1, userId = 1, amount = amount, type = type, date = date)
    private val rows = listOf(
        row(1, 120.0, TransactionType.INCOME, time(20, 10, 5)),
        row(2, 30.0, TransactionType.EXPENSE, time(20, 10, 40)),
        row(3, 20.0, TransactionType.EXPENSE, time(20, 15)),
        row(4, 80.0, TransactionType.INCOME, time(21)),
        row(5, 200.0, TransactionType.EXPENSE, time(22))
    )
    @Test fun eventsInTheSameHourRemainSeparateAndChronological() {
        val result = financeTrendPoints(rows.reversed())
        assertEquals(5, result.size)
        assertEquals(rows.map { it.date }, result.map { it.time })
        assertEquals(120.0, result[0].income, 0.001)
        assertEquals(0.0, result[0].spending, 0.001)
        assertEquals(30.0, result[1].spending, 0.001)
        assertEquals(0.0, result[1].income, 0.001)
    }
    @Test fun onePathRisesForIncomeAndFallsForSpendingEvenWhileNetRemainsPositive() {
        val points = financeTrendPoints(rows)
        assertEquals(listOf(0.0, 120.0, 90.0, 70.0, 150.0, -50.0), financeTrendBalances(points))
        assertEquals(200.0, points.sumOf { it.income }, 0.001)
        assertEquals(250.0, points.sumOf { it.spending }, 0.001)
    }
    @Test fun equalTimestampsUseTransactionOrderWithoutDroppingEitherType() {
        val whenSaved = time(20)
        val result = financeTrendPoints(listOf(
            row(2, 20.0, TransactionType.EXPENSE, whenSaved),
            row(1, 50.0, TransactionType.INCOME, whenSaved)
        ))
        assertEquals(listOf(0.0, 50.0, 30.0), financeTrendBalances(result))
    }
    @Test fun emptyPeriodStaysEmpty() {
        assertTrue(financeTrendPoints(emptyList()).isEmpty())
        assertEquals(listOf(0.0), financeTrendBalances(emptyList()))
    }
}
