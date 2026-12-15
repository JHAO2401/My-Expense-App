package com.example.myexpenseapp.ui.screens

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.entity.*
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.ui.components.AppFeedbackProvider
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme
import org.junit.*
import org.junit.Assert.*
import java.io.File

class NavigationChartRegressionTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    @Before fun setup() { compose.runOnUiThread {
        prepareEnglishUiTest(compose.activity)
        compose.activity.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    } }
    @After fun restore() { compose.runOnUiThread { restoreUiTestLanguage(compose.activity) } }
    private fun content(dark: Boolean = false, body: @Composable () -> Unit) = compose.setContent {
        MyExpenseAppTheme(darkTheme = dark) { AppFeedbackProvider { body() } }
    }
    @Test fun draggingAcrossFourTabsKeepsNavigationAndCenterRemainsClickOnly() {
        var selected by mutableIntStateOf(0)
        var scans = 0
        content { MainNavigationFrame(true, selected, { selected = it }, { scans++ }, {}, {}) {
            Text("Page " + selected)
            // Existing screens still call this; the shared frame suppresses that duplicate.
            ExpenseBottomBar(emptyList(), selected, {}, {})
        } }
        compose.onAllNodesWithTag("bottom-navigation").assertCountEquals(1)
        val nav = compose.onNodeWithTag("bottom-navigation")
        nav.performTouchInput { swipe(Offset(width * .1f, height * .7f), Offset(width * .9f, height * .7f), 500) }
        compose.runOnIdle { assertEquals(3, selected) }
        compose.onNodeWithText("Page 3").assertExists()
        nav.performTouchInput { swipe(Offset(width * .9f, height * .7f), Offset(width * .3f, height * .7f), 500) }
        compose.runOnIdle { assertEquals(1, selected) }
        compose.onNodeWithTag("bottom-tab-2").performClick().assertIsSelected()
        compose.runOnIdle { assertEquals(2, selected) }
        val center = compose.onNodeWithTag("bottom-center-action")
        assertTrue(center.getUnclippedBoundsInRoot().top < nav.getUnclippedBoundsInRoot().top)
        center.performTouchInput { swipe(Offset(width * .5f, height * .5f), Offset(width * .9f, height * .5f), 450) }
        compose.runOnIdle { assertEquals(2, selected); assertEquals(0, scans) }
        compose.onNodeWithContentDescription("Close quick actions").assertDoesNotExist()
        center.performClick()
        compose.onNodeWithContentDescription("Close quick actions").assertExists()
        compose.runOnIdle { assertEquals(0, scans) }
    }
    @Test fun noteIsBelowTheRecordAndRemainsALabeledFieldInDetails() {
        val tx = Transaction(42, 1, userId = 1, amount = 400.0, note = "Dinner with Mei")
        content { Surface { Column(Modifier.padding(20.dp)) {
            TransactionRecordCard(tx, "Bills", "receipt", null, {}, {}, {}, {})
        } } }
        val title = compose.onNodeWithText("Bills", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val note = compose.onNodeWithText("Dinner with Mei", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertTrue(note.top > title.bottom)
        compose.onNodeWithTag("transaction-record-42").performClick()
        compose.onNodeWithText("Record details").assertIsDisplayed()
        val noteLabel = compose.onNode(hasText("Note") and hasAnyAncestor(isDialog())).getUnclippedBoundsInRoot()
        val detailNote = compose.onNode(hasText("Dinner with Mei") and hasAnyAncestor(isDialog())).getUnclippedBoundsInRoot()
        val timeLabel = compose.onNode(hasText("Time") and hasAnyAncestor(isDialog())).getUnclippedBoundsInRoot()
        assertTrue(detailNote.top > noteLabel.bottom)
        assertTrue(noteLabel.top > timeLabel.bottom)
        compose.onNodeWithText("Done").performClick()
        compose.onNodeWithTag("transaction-record-42").performTouchInput { longClick() }
        compose.onNodeWithTag("transaction-record-42-options").assert(hasAnyAncestor(isDialog()))
        compose.onNode(hasText("Bills") and hasAnyAncestor(isDialog())).assertExists()
        compose.onNode(hasText("Dinner with Mei") and hasAnyAncestor(isDialog())).assertDoesNotExist()
        val edit = compose.onNodeWithText("Edit").getUnclippedBoundsInRoot()
        val delete = compose.onNodeWithText("Delete").getUnclippedBoundsInRoot()
        val close = compose.onNodeWithTag("transaction-record-42-options-close").getUnclippedBoundsInRoot()
        assertTrue(edit.left < delete.left)
        assertEquals(edit.top.value, delete.top.value, .5f)
        assertTrue("Close must be above and to the right: close=$close edit=$edit delete=$delete",
            close.top < edit.top && close.left + close.right > delete.left + delete.right)
        compose.onNode(isDialog()).captureToImage().asAndroidBitmap().let { bitmap ->
            File(compose.activity.cacheDir, "record-options-new.png").outputStream().use {
                bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
            }
        }
        compose.onNodeWithText("Cancel").assertDoesNotExist()
        compose.onNodeWithTag("transaction-record-42-options-close").performClick()
        compose.onNodeWithTag("transaction-record-42-options").assertDoesNotExist()
    }
    @Test fun longMultilineNoteHasOnePreviewLineAndFullScrollableDetails() {
        val note = "Dinner with Mei\n" + "A long note with more details. ".repeat(30)
        content { Surface { Column(Modifier.padding(20.dp)) {
            TransactionRecordCard(Transaction(43, 1, userId = 1, amount = 12.0, note = note),
                "Bills", "receipt", null, {}, {}, {}, {})
        } } }
        val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        compose.onNodeWithTag("transaction-note-preview-43", useUnmergedTree = true)
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertEquals(1, layouts.single().lineCount)
        assertTrue(layouts.single().isLineEllipsized(0))
        compose.onNodeWithTag("transaction-record-43").performClick()
        compose.onNode(hasText(note) and hasAnyAncestor(isDialog())).performScrollTo().assertIsDisplayed()
    }
    @Test fun chartCombinesIncomeAndSpendingOnOneContinuousPath() {
        var selected by mutableIntStateOf(-1)
        val points = listOf(
            FinanceTrendPoint(1795046400000, 100.0, 0.0),
            FinanceTrendPoint(1795046460000, 0.0, 30.0),
            FinanceTrendPoint(1795132800000, 50.0, 0.0),
            FinanceTrendPoint(1795132860000, 0.0, 80.0)
        )
        content { Surface { Column(Modifier.padding(20.dp)) {
            IncomeSpendingChart(points, 2, selected, { selected = it })
        } } }
        compose.onNodeWithTag("income-spending-plot").performTouchInput { click(Offset(width * .35f, height * .3f)) }
        compose.runOnIdle { assertEquals(0, selected) }
        compose.onNodeWithText("+" + AppSettings.formatAmount(100.0)).assertExists()
        compose.onNodeWithText("−" + AppSettings.formatAmount(0.0)).assertExists()
        val bitmap = compose.onNodeWithTag("income-spending-plot").captureToImage().asAndroidBitmap()
        fun colored(green: Boolean): Int = (0 until bitmap.height / 2).sumOf { y ->
            (bitmap.width / 5 until bitmap.width).count { x ->
                val c = bitmap.getPixel(x, y)
                val r = android.graphics.Color.red(c); val g = android.graphics.Color.green(c); val b = android.graphics.Color.blue(c)
                if (green) g > r + 15 && g > b + 8 else r > g + 20 && r > b + 10
            }
        }
        assertTrue("Income segments must be green", colored(true) > 30)
        assertTrue("Expense segments must also appear above zero when cash flow remains positive", colored(false) > 30)
    }
    @Test fun pendingNotificationsCannotSwipeDeleteAndHandledOnesCan() {
        var deletions = 0
        val pending = UserNotification(id = 801, userId = 1, type = "friend_request", title = "Request",
            message = "Mei wants to add you", status = "pending")
        content { Column(Modifier.padding(20.dp)) {
            NotificationCardContent(pending, actions = listOf(RecordAction("Delete", ExpenseIcon.Delete, true) { deletions++ }))
            NotificationCardContent(pending.copy(id = 802, status = "accepted"),
                actions = listOf(RecordAction("Delete", ExpenseIcon.Delete, true) { deletions++ }))
        } }
        compose.onNodeWithTag("notification-801").performTouchInput { swipeLeft() }
        compose.runOnIdle { assertEquals(0, deletions) }
        compose.onNodeWithTag("notification-802").performTouchInput { swipeLeft() }
        compose.runOnIdle { assertEquals(1, deletions) }
    }
    @Test fun darkNavigationChartAndNoteRenderTogether() {
        content(dark = true) { MainNavigationFrame(true, 0, {}, {}, {}, {}) {
            Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)) {
                IncomeSpendingChart(listOf(FinanceTrendPoint(1795046400000, 100.0, 60.0),
                    FinanceTrendPoint(1795132800000, 70.0, 80.0)), 2, -1, {})
                TransactionRecordCard(Transaction(42, 1, userId = 1, amount = 12.10, note = "Lunch with Mei"),
                    "Food & Dining", "restaurant", null, {}, {}, {}, {})
            }
        } }
        compose.onNodeWithTag("bottom-tab-0").assertIsSelected()
        compose.onNodeWithTag("income-spending-chart").assertIsDisplayed()
        compose.onRoot().captureToImage().asAndroidBitmap().let { bitmap ->
            File(compose.activity.cacheDir, "navigation-chart-dark.png").outputStream().use {
                bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
            }
        }
    }
}
