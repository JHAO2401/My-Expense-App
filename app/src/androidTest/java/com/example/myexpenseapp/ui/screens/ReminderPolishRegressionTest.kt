package com.example.myexpenseapp.ui.screens

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.entity.UserNotification
import com.example.myexpenseapp.data.entity.CycleType
import com.example.myexpenseapp.data.preferences.AppearanceStyle
import com.example.myexpenseapp.ui.components.AppFeedbackProvider
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.*
import org.junit.Assert.*

class ReminderPolishRegressionTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    @Before fun prepare() {compose.runOnUiThread {
        prepareEnglishUiTest(compose.activity)
        compose.activity.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }}
    @After fun restore() {compose.runOnUiThread {restoreUiTestLanguage(compose.activity)}}
    private fun layout(tag: String): TextLayoutResult {
        val values=mutableListOf<TextLayoutResult>()
        compose.onNodeWithTag(tag,true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) {it(values)}
        return values.single()
    }

    @Test fun longRecordActionsKeepTheirFullCaptionsOnOneLineAtLargeText() {
        var resets=0
        compose.setContent {
            val density=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density,1.6f)) {
                MyExpenseAppTheme(appearance=AppearanceStyle.MACARON) {
                    Box(Modifier.width(320.dp).padding(16.dp)) {
                        RecordActionButtons(listOf(RecordAction("Edit",ExpenseIcon.Settings) {},
                            RecordAction("Reset savings progress",ExpenseIcon.Savings) {resets++},
                            RecordAction("Delete",ExpenseIcon.Delete,true) {})) {it.onSelect()}
                    }
                }
            }
        }
        listOf("Edit","Reset savings progress","Delete").forEach {label->
            val text=mutableListOf<TextLayoutResult>()
            compose.onNodeWithText(label,true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) {it(text)}
            assertEquals(1,text.single().lineCount)
            assertFalse(label+" must not be clipped",text.single().hasVisualOverflow)
        }
        val edit=compose.onNodeWithText("Edit").fetchSemanticsNode().boundsInRoot
        val reset=compose.onNodeWithText("Reset savings progress").fetchSemanticsNode().boundsInRoot
        val delete=compose.onNodeWithText("Delete").fetchSemanticsNode().boundsInRoot
        assertEquals(edit.left,reset.left,1f);assertEquals(reset.left,delete.left,1f)
        assertEquals(edit.width,reset.width,1f);assertEquals(reset.width,delete.width,1f)
        assertTrue(edit.bottom<reset.top);assertTrue(reset.bottom<delete.top)
        compose.onNodeWithText("Reset savings progress").performClick()
        compose.runOnIdle {assertEquals(1,resets)}
    }

    @Test fun shortRecordActionsRemainBesideEachOther() {
        compose.setContent {MyExpenseAppTheme {
            Box(Modifier.width(320.dp).padding(16.dp)) {
                RecordActionButtons(listOf(RecordAction("Edit",ExpenseIcon.Settings) {},
                    RecordAction("Delete",ExpenseIcon.Delete,true) {})) {}
            }
        }}
        val edit=compose.onNodeWithText("Edit").fetchSemanticsNode().boundsInRoot
        val delete=compose.onNodeWithText("Delete").fetchSemanticsNode().boundsInRoot
        assertEquals(edit.top,delete.top,1f);assertEquals(edit.height,delete.height,1f)
        assertEquals(edit.width,delete.width,1f);assertTrue(edit.right<delete.left)
    }

    @Test fun pastReminderShowsAnErrorAndDateCorrectionClearsItInEveryPalette() {
        val now=System.currentTimeMillis()
        var due by mutableLongStateOf(now-60_000)
        var style by mutableStateOf(AppearanceStyle.CREAM)
        compose.setContent {
            val density=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density,1.6f)) {
                MyExpenseAppTheme(appearance=style) {
                    Box(Modifier.width(320.dp).padding(16.dp)) {
                        BillReminderTimeFields(due,onDate={due=now+86_400_000},onTime={due=now-60_000})
                    }
                }
            }
        }
        AppearanceStyle.entries.forEach {next->
            compose.runOnIdle {style=next;due=now-60_000}
            compose.onNodeWithTag("bill-reminder-time-error").assertIsDisplayed()
                .assertTextEquals("Choose a future date and time for this reminder.")
            val date=compose.onNodeWithTag("bill-reminder-date").fetchSemanticsNode().boundsInRoot
            val time=compose.onNodeWithTag("bill-reminder-time").fetchSemanticsNode().boundsInRoot
            assertEquals(date.top,time.top,1f);assertEquals(date.height,time.height,1f)
            assertEquals(date.width,time.width,1f)
            listOf("bill-reminder-date-value","bill-reminder-time-value").forEach {tag->
                assertEquals(1,layout(tag).lineCount)
                assertFalse(next.name+" timestamp must fit",layout(tag).hasVisualOverflow)
            }
            compose.onNodeWithTag("bill-reminder-date").performClick()
            compose.onNodeWithTag("bill-reminder-time-error").assertDoesNotExist()
            compose.onNodeWithTag("bill-reminder-time").performClick()
            compose.onNodeWithTag("bill-reminder-time-error").assertIsDisplayed()
        }
    }

    @Test fun financeNotificationsUseTypeIconsAndAlignedTextAndTimeColumns() {
        val notices=listOf(
            UserNotification(-991,1,"BILL_REMINDER",title="gg",createdAt=1795568460000L,
                financeDetail=buildJsonObject {put("billName","gg")}),
            UserNotification(-992,1,"BILL_REMINDER",title="gg",createdAt=1795482180000L,
                financeDetail=buildJsonObject {put("billName","gg")}),
            UserNotification(-993,1,"BUDGET_REACHED",createdAt=1795429620000L,
                financeDetail=buildJsonObject {put("periodType","MONTHLY")})
        )
        compose.setContent {MyExpenseAppTheme(appearance=AppearanceStyle.MACARON) {AppFeedbackProvider {
            Column(Modifier.width(320.dp).padding(12.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                notices.forEach {NotificationCardContent(it,reminderCycle=CycleType.WEEKLY)}
            }
        }}}
        compose.onNodeWithText("Y").assertDoesNotExist()
        val titleLeft=notices.map {compose.onNodeWithTag("notification-title-"+it.id,true).fetchSemanticsNode().boundsInRoot.left}
        val timeRight=notices.map {compose.onNodeWithTag("notification-time-"+it.id,true).fetchSemanticsNode().boundsInRoot.right}
        titleLeft.forEach {assertEquals(titleLeft.first(),it,1f)}
        timeRight.forEach {assertEquals(timeRight.first(),it,1f)}
        notices.forEach {
            val card=compose.onNodeWithTag("notification-"+it.id).fetchSemanticsNode().boundsInRoot
            val title=compose.onNodeWithTag("notification-title-"+it.id,true).fetchSemanticsNode().boundsInRoot
            val time=compose.onNodeWithTag("notification-time-"+it.id,true).fetchSemanticsNode().boundsInRoot
            val message=compose.onNodeWithTag("notification-message-"+it.id,true).fetchSemanticsNode().boundsInRoot
            assertEquals("Timestamp shares the title's top edge",title.top,time.top,1f)
            assertTrue("Timestamp is on the right",time.left>=title.right)
            assertTrue("Card has no padded-out footer",card.bottom-message.bottom<compose.activity.resources.displayMetrics.density*20)
            compose.onNodeWithTag("notification-avatar-"+it.id).assertIsDisplayed()
            assertFalse("Timestamp fits without clipping",layout("notification-time-"+it.id).hasVisualOverflow)
        }
        compose.onNodeWithTag("notification-subject--991").assertTextEquals("gg")
        assertTrue(compose.onNodeWithTag("notification-subject--991",true).fetchSemanticsNode().boundsInRoot.top>
            compose.onNodeWithTag("notification-title--991",true).fetchSemanticsNode().boundsInRoot.bottom)
    }
}
