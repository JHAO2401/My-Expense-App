package com.example.myexpenseapp.ui.screens

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.entity.*
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.preferences.AppearanceStyle
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme
import kotlinx.coroutines.CompletableDeferred
import org.junit.*
import org.junit.Assert.*

class ReminderCompletionRegressionTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    @Before fun prepare() { compose.runOnUiThread {
        prepareEnglishUiTest(compose.activity)
        AppSettings.setCurrency(androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().context, "MYR")
        compose.activity.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    } }
    @After fun restore() { compose.runOnUiThread { restoreUiTestLanguage(compose.activity) } }

    private val bill = RecurringBill(id = -201, userId = -201, name = "Monthly rent", amount = 100.0,
        cycleType = CycleType.MONTHLY, dayOfMonth = 6, nextDueDate = 1796518800000L)
    private val goal = SavingsGoal(id = -202, userId = -201, name = "Goal",
        targetAmount = 500.0, currentAmount = 510.0, targetDate = 0)

    @Test fun markDoneWaitsForSaveAndAdvancesTheDisplayedDateOnlyOnce() {
        val saved = CompletableDeferred<Unit>()
        var calls = 0
        var open by mutableStateOf(true)
        var current by mutableStateOf(bill)
        compose.setContent { MyExpenseAppTheme {
            Text(current.nextDueDate.toString(), Modifier.testTag("saved-reminder-date"))
            if (open) BillReminderDetailsDialog(current, onMarkDone = {
                calls++; saved.await()
                current = current.copy(nextDueDate = BillSchedule.afterCompletion(current,
                    current.nextDueDate - 60_000))
            }) { open = false }
        } }
        compose.onNodeWithText("Mark as done").assertIsDisplayed().performClick()
        compose.onNodeWithTag("bill-mark-done").assertIsNotEnabled().performClick()
        compose.runOnIdle { assertEquals(1, calls); assertTrue(open); saved.complete(Unit) }
        compose.waitUntil { !open }
        compose.onNodeWithTag("saved-reminder-date").assertTextEquals(
            BillSchedule.afterCompletion(bill, bill.nextDueDate - 60_000).toString())
        compose.runOnIdle { assertEquals(1, calls) }
    }

    @Test fun completedBillShowsCountdownForAllCyclesUntilItExpires() {
        val future = System.currentTimeMillis() + 120_000
        var displayed by mutableStateOf(bill.copy(completionLockedUntil = future))
        var calls = 0
        compose.setContent { MyExpenseAppTheme {
            BillReminderDetailsDialog(displayed, onMarkDone = { calls++ }) {}
        } }
        CycleType.entries.forEach { cycle ->
            compose.runOnIdle { displayed = displayed.copy(cycleType = cycle) }
            compose.onNodeWithTag("bill-mark-done").assertIsNotEnabled()
                .assertTextContains("Next in ", substring = true).performClick()
        }
        compose.runOnIdle {
            assertEquals(0, calls)
            displayed = displayed.copy(completionLockedUntil = System.currentTimeMillis() - 1000)
        }
        compose.onNodeWithTag("bill-mark-done").assertIsEnabled().performClick()
        compose.runOnIdle { assertEquals(1, calls) }
    }

    @Test fun failedCompletionKeepsTheReminderAndOffersRetry() {
        var calls = 0
        var closed = false
        compose.setContent { MyExpenseAppTheme {
            BillReminderDetailsDialog(bill, onMarkDone = {
                calls++
                if (calls == 1) error("offline")
            }) { closed = true }
        } }
        compose.onNodeWithTag("bill-mark-done").performClick()
        compose.onNodeWithTag("bill-completion-error").assertIsDisplayed()
        compose.runOnIdle { assertFalse(closed) }
        compose.onNodeWithText("Mark as done").performClick()
        compose.runOnIdle { assertEquals(2, calls); assertTrue(closed) }
    }

    @Test fun pausedReminderClosesWithoutCompletingItsOccurrence() {
        var calls = 0
        var closed = false
        compose.setContent { MyExpenseAppTheme {
            BillReminderDetailsDialog(bill.copy(isActive = false), onMarkDone = { calls++ }) { closed = true }
        } }
        compose.onNodeWithText("Mark as done").assertDoesNotExist()
        compose.onNodeWithText("Close").performClick()
        compose.runOnIdle { assertEquals(0, calls); assertTrue(closed) }
    }

    @Test fun overTargetSavingsResetWaitsForSaveAndDisplaysTheConfirmedGoal() {
        val saved = CompletableDeferred<Unit>()
        var calls = 0
        var open by mutableStateOf(true)
        var progress by mutableDoubleStateOf(510.0)
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 1.6f)) {
                MyExpenseAppTheme(appearance = AppearanceStyle.COCOA) {
                    Box(Modifier.width(320.dp)) {
                        Text(progress.toString(), Modifier.testTag("saved-goal-progress"))
                        if (open) ResetSavingsProgressDialog(goal, onReset = {
                            calls++; saved.await(); progress = 0.0
                        }) { open = false }
                    }
                }
            }
        }
        compose.onNodeWithText("Goal").assertIsDisplayed()
        compose.onNodeWithTag("savings-reset-confirm").performClick()
        compose.onNodeWithTag("savings-reset-confirm").assertIsNotEnabled().performClick()
        compose.onNodeWithText("Cancel").assertIsNotEnabled()
        compose.runOnIdle { assertEquals(1, calls); assertEquals(510.0, progress, 0.0); saved.complete(Unit) }
        compose.waitUntil { !open }
        compose.onNodeWithTag("saved-goal-progress").assertTextEquals("0.0")
    }

    @Test fun resetFailureRetainsTheConfirmationAndCanRetry() {
        var calls = 0
        var closed = false
        compose.setContent { MyExpenseAppTheme {
            ResetSavingsProgressDialog(goal, onReset = {
                calls++
                if (calls == 1) error("offline")
            }) { closed = true }
        } }
        compose.onNodeWithTag("savings-reset-confirm").performClick()
        compose.onNodeWithTag("savings-reset-error").assertIsDisplayed()
        compose.runOnIdle { assertFalse(closed) }
        compose.onNodeWithTag("savings-reset-confirm").assertIsEnabled().performClick()
        compose.runOnIdle { assertEquals(2, calls); assertTrue(closed) }
    }
}
