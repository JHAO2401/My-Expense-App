package com.example.myexpenseapp.data.entity

import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class BillScheduleTest {
    private val zone = ZoneId.of("Asia/Singapore")
    private fun at(value: String, inZone: ZoneId = zone) =
        LocalDateTime.parse(value).atZone(inZone).toInstant().toEpochMilli()
    private fun bill(date: String, cycle: CycleType = CycleType.DAILY, day: Int = 11) =
        RecurringBill(id = 1, userId = 1, name = "Bill", amount = 50.0,
            nextDueDate = at(date), cycleType = cycle, dayOfMonth = day)

    @Test fun futureReminderKeepsItsSavedDateAndTime() {
        val bill = bill("2026-11-18T09:00")
        assertEquals(bill.nextDueDate, BillSchedule.nextDueDate(bill, at("2026-11-17T10:00"), zone))
    }

    @Test fun dailyBillStuckOnEleventhCatchesUpToTodayBeforeReminderTime() {
        assertEquals(at("2026-11-17T09:00"), BillSchedule.nextDueDate(
            bill("2026-11-11T09:00"), at("2026-11-17T08:59"), zone))
    }

    @Test fun dailyReminderAdvancesPastTheExactDueTime() {
        assertEquals(at("2026-11-18T09:00"), BillSchedule.nextDueDate(
            bill("2026-11-11T09:00"), at("2026-11-17T09:00"), zone))
    }

    @Test fun weeklyReminderPreservesWeekdayAfterSeveralMissedWeeks() {
        assertEquals(at("2026-11-25T09:00"), BillSchedule.nextDueDate(
            bill("2026-11-04T09:00", CycleType.WEEKLY), at("2026-11-18T10:00"), zone))
    }

    @Test fun monthlyThirtyFirstClampsToFebruaryAndRecoversInMarch() {
        val january = bill("2027-01-31T09:00", CycleType.MONTHLY, 31)
        val february = BillSchedule.nextDueDate(january, at("2027-01-31T09:00"), zone)
        assertEquals(at("2027-02-28T09:00"), february)
        assertEquals(at("2027-03-31T09:00"), BillSchedule.nextDueDate(
            january.copy(nextDueDate = february), at("2027-02-28T09:00"), zone))
    }

    @Test fun monthlyScheduleHandlesLeapYearsAndLongGaps() {
        val bill = bill("2020-01-31T09:00", CycleType.MONTHLY, 31)
        assertEquals(at("2028-02-29T09:00"),
            BillSchedule.nextDueDate(bill, at("2028-02-01T12:00"), zone))
    }

    @Test fun pausedBillCanCalculateUpcomingDateWithoutChangingItsStatus() {
        val bill = bill("2026-11-11T09:00").copy(isActive = false)
        assertEquals(at("2026-11-18T09:00"), BillSchedule.nextDueDate(bill, at("2026-11-17T10:00"), zone))
        assertEquals(false, bill.isActive)
        assertEquals(at("2026-11-11T09:00"), bill.nextDueDate)
    }

    @Test fun dailyReminderKeepsLocalHourAcrossDaylightSavingChange() {
        val newYork = ZoneId.of("America/New_York")
        val bill = bill("2026-03-07T09:00").copy(nextDueDate = at("2026-03-07T09:00", newYork))
        assertEquals(at("2026-03-08T09:00", newYork), BillSchedule.nextDueDate(
            bill, at("2026-03-07T10:00", newYork), newYork))
    }

    @Test fun userInputCannotSilentlyRollPastRemindersIntoAnotherCycle() {
        val now=at("2026-11-25T21:30")
        CycleType.entries.forEach {cycle->
            val input=bill("2026-11-25T09:00",cycle)
            val error=assertThrows(IllegalArgumentException::class.java) {BillSchedule.requireFutureReminder(input.nextDueDate,now)}
            assertEquals(BillSchedule.PAST_REMINDER_MESSAGE,error.message)
            assertEquals(at("2026-11-25T09:00"),input.nextDueDate)
        }
        assertThrows(IllegalArgumentException::class.java) {BillSchedule.requireFutureReminder(at("2026-11-24T23:59"),now)}
    }

    @Test fun earlierClockTimeTomorrowIsValidButAnExpiredOpenFormIsRejected() {
        val now=at("2026-11-25T21:30")
        BillSchedule.requireFutureReminder(at("2026-11-26T09:00"),now)
        val due=at("2026-11-25T21:31")
        BillSchedule.requireFutureReminder(due,now)
        assertThrows(IllegalArgumentException::class.java) {BillSchedule.requireFutureReminder(due,due)}
        assertThrows(IllegalArgumentException::class.java) {BillSchedule.requireFutureReminder(due,due+1)}
        BillSchedule.requireFutureReminder(due,due-1)
    }

    @Test fun completingEarlyConsumesTheShownOccurrenceForEveryCycle() {
        val current = at("2026-12-06T09:00")
        val expected = mapOf(CycleType.DAILY to "2026-12-07T09:00",
            CycleType.WEEKLY to "2026-12-13T09:00", CycleType.MONTHLY to "2027-01-06T09:00")
        expected.forEach { (cycle, date) ->
            val reminder = bill("2026-12-06T09:00", cycle, 6)
            assertEquals(at(date), BillSchedule.afterCompletion(reminder, at("2026-12-05T18:00"), zone))
            assertEquals(current, reminder.nextDueDate)
        }
    }

    @Test fun completionSkipsMissedOccurrencesAndPreservesTheMonthlyAnchor() {
        val january = bill("2027-01-31T09:00", CycleType.MONTHLY, 31)
        val february = BillSchedule.afterCompletion(january, at("2027-01-15T10:00"), zone)
        assertEquals(at("2027-02-28T09:00"), february)
        assertEquals(at("2027-03-31T09:00"), BillSchedule.afterCompletion(
            january.copy(nextDueDate = february), at("2027-02-01T10:00"), zone))
        assertEquals(at("2027-05-31T09:00"), BillSchedule.afterCompletion(
            january, at("2027-05-10T10:00"), zone))
    }

    @Test fun completingTheSameSnapshotTwiceDoesNotSkipAnotherOccurrence() {
        val reminder = bill("2026-12-06T09:00", CycleType.WEEKLY)
        val first = BillSchedule.afterCompletion(reminder, at("2026-12-05T10:00"), zone)
        assertEquals(first, BillSchedule.afterCompletion(reminder, at("2026-12-05T10:01"), zone))
        val newYork = ZoneId.of("America/New_York")
        val dst = reminder.copy(cycleType = CycleType.DAILY,
            nextDueDate = at("2026-03-07T09:00", newYork))
        assertEquals(at("2026-03-08T09:00", newYork), BillSchedule.afterCompletion(
            dst, at("2026-03-06T10:00", newYork), newYork))
    }

    @Test fun pastReminderErrorsFollowTheSelectedLanguage() {
        assertEquals("提醒时间已过去，请选择未来的日期和时间。",localizedSystemMessage(BillSchedule.PAST_REMINDER_MESSAGE,"zh"))
    }
}
