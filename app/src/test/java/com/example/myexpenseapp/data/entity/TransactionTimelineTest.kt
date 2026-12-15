package com.example.myexpenseapp.data.entity

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class TransactionTimelineTest {
    private val now = Instant.parse("2026-11-17T12:00:00Z").toEpochMilli()

    private fun record(id: Long, date: Long, amount: Double = 10.0, type: TransactionType = TransactionType.EXPENSE) =
        Transaction(id = id, userId = 1, walletId = 1, date = date, amount = amount, type = type)

    @Test fun recordsExpireAfterSevenCompleteDays() {
        val cutoff = now - TransactionTimeline.WINDOW_MILLIS
        val history = listOf(record(1, cutoff - 1), record(2, cutoff), record(3, cutoff + 1), record(4, now))
        assertEquals(listOf(4L, 3L), TransactionTimeline.recent(history, now).map { it.id })
        assertEquals(4, history.size)
    }

    @Test fun futureRecordsAreExcludedUntilTheirTimeArrives() {
        val future = record(1, now + 1)
        assertTrue(TransactionTimeline.recent(listOf(future), now).isEmpty())
        assertEquals(listOf(future), TransactionTimeline.recent(listOf(future), now + 1))
    }

    @Test fun advancingTheClockRemovesExpiredActivityWithoutDeletingHistory() {
        val history = listOf(record(1, now), record(2, now + 1000))
        assertEquals(listOf(1L), TransactionTimeline.recent(history, now).map { it.id })
        assertEquals(listOf(2L), TransactionTimeline.recent(history, now + TransactionTimeline.WINDOW_MILLIS).map { it.id })
        assertEquals(listOf(1L, 2L), history.map { it.id })
    }

    @Test fun groupsFollowTheDeviceTimeZoneAtMidnight() {
        val late = record(1, Instant.parse("2026-11-17T15:59:00Z").toEpochMilli())
        val afterMidnight = record(2, Instant.parse("2026-11-17T16:01:00Z").toEpochMilli())
        val days = TransactionTimeline.groupByDay(listOf(late, afterMidnight), ZoneId.of("Asia/Singapore"))
        assertEquals(listOf(LocalDate.of(2026, 11, 18), LocalDate.of(2026, 11, 17)), days.map { it.date })
        assertEquals(listOf(2L), days.first().records.map { it.id })
    }

    @Test fun dailyTotalsIncludeEveryVisibleRecordAndBothTransactionTypes() {
        val history = (1L..10L).map { record(it, now, 10.0) } +
            record(11, now, 150.0, TransactionType.INCOME)
        val recent = TransactionTimeline.recent(history, now)
        val days = TransactionTimeline.groupByDay(recent, ZoneId.of("Asia/Singapore"))
        assertEquals(11, days.single().records.size)
        assertEquals(50.0, days.single().netAmount, 0.000001)
    }

    @Test fun tiedTimesUseDescendingIdsForStableOrder() {
        val history = listOf(record(2, now), record(3, now), record(1, now))
        val days = TransactionTimeline.groupByDay(history, ZoneId.of("UTC"))
        assertEquals(listOf(3L, 2L, 1L), days.single().records.map { it.id })
        assertEquals(-30.0, days.single().netAmount, 0.000001)
    }

    @Test fun emptyHistoryCreatesNoDateHeaders() {
        assertTrue(TransactionTimeline.groupByDay(emptyList()).isEmpty())
    }
}
