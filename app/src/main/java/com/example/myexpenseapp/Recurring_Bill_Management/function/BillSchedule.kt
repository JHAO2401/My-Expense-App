package com.example.myexpenseapp.data.entity

import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** Advances missed reminders without changing their local time or monthly anchor day. */
object BillSchedule {
    const val PAST_REMINDER_MESSAGE="Choose a future date and time for this reminder."

    /** User-created and edited reminders must be future-dated; catch-up keeps its separate path. */
    fun requireFutureReminder(dueDate: Long,now: Long=System.currentTimeMillis()) {
        require(dueDate>now) {PAST_REMINDER_MESSAGE}
    }

    /** Completing early still consumes the displayed occurrence; overdue dates catch up. */
    fun afterCompletion(
        bill: RecurringBill,
        now: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault()
    ): Long = nextDueDate(bill, maxOf(now, bill.nextDueDate), zone)

    /** Find the next date for this recurring bill. */
    fun nextDueDate(
        bill: RecurringBill,
        afterTime: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault()
    ): Long {
        if (bill.nextDueDate > afterTime) return bill.nextDueDate
        val anchor = Instant.ofEpochMilli(bill.nextDueDate).atZone(zone)
        val after = Instant.ofEpochMilli(afterTime).atZone(zone)
        val next = when (bill.cycleType) {
            CycleType.DAILY, CycleType.WEEKLY -> {
                val interval = if (bill.cycleType == CycleType.DAILY) 1L else 7L
                val days = ChronoUnit.DAYS.between(anchor.toLocalDate(), after.toLocalDate()).coerceAtLeast(0)
                var candidate = anchor.plusDays(days / interval * interval)
                if (candidate.toInstant().toEpochMilli() <= afterTime) candidate = candidate.plusDays(interval)
                candidate
            }
            CycleType.MONTHLY -> {
                val firstMonth = YearMonth.from(anchor)
                val months = ChronoUnit.MONTHS.between(firstMonth, YearMonth.from(after)).coerceAtLeast(0)
                var month = firstMonth.plusMonths(months)
                fun inMonth(value: YearMonth) = value
                    .atDay(bill.dayOfMonth.coerceIn(1, value.lengthOfMonth()))
                    .atTime(anchor.toLocalTime()).atZone(zone)
                var candidate = inMonth(month)
                if (candidate.toInstant().toEpochMilli() <= afterTime) {
                    month = month.plusMonths(1)
                    candidate = inMonth(month)
                }
                candidate
            }
        }
        return next.toInstant().toEpochMilli()
    }
}
