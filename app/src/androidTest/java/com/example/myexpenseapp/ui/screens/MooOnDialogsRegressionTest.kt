package com.example.myexpenseapp.ui.screens

import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.myexpenseapp.data.entity.*
import com.example.myexpenseapp.data.preferences.AppearanceStyle
import com.example.myexpenseapp.ui.components.*
import com.example.myexpenseapp.ui.components.Button
import com.example.myexpenseapp.ui.components.TextButton
import com.example.myexpenseapp.ui.components.OutlinedButton
import com.example.myexpenseapp.ui.components.OutlinedTextField
import com.example.myexpenseapp.ui.theme.LocalMooOnPalette
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme
import org.junit.*
import org.junit.Assert.*

class MooOnDialogsRegressionTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()

    @Before fun prepare() {compose.runOnUiThread {
        prepareEnglishUiTest(compose.activity)
        compose.activity.enableEdgeToEdge()
        compose.activity.window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        compose.activity.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }}
    @After fun restore() {compose.runOnUiThread {restoreUiTestLanguage(compose.activity)}}

    @Test fun allSevenPalettesRecolourTheDialogAndKeepCompactEqualActions() {
        var style by mutableStateOf(AppearanceStyle.CREAM)
        var saved=0
        var cancelled=0
        var expectedInk=androidx.compose.ui.graphics.Color.Unspecified
        var expectedSurface=androidx.compose.ui.graphics.Color.Unspecified
        compose.setContent {MyExpenseAppTheme(appearance=style) {
            val p=LocalMooOnPalette.current
            SideEffect {expectedInk=p.ink;expectedSurface=p.surface}
            AppAlertDialog(onDismissRequest={},title={Text("Savings goal")},
                art=MooOnDialogArt.SAVINGS,
                text={Text("New laptop",Modifier.testTag("dialog-copy"))},
                confirmButton={Button(onClick={saved++},modifier=Modifier.testTag("dialog-save")) {Text("Save")}},
                dismissButton={OutlinedButton(onClick={cancelled++},modifier=Modifier.testTag("dialog-cancel")) {Text("Cancel")}})
        }}
        val colours=mutableSetOf<Int>()
        AppearanceStyle.entries.forEach {next->
            compose.runOnIdle {style=next}
            val save=compose.onNodeWithTag("dialog-save").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            val cancel=compose.onNodeWithTag("dialog-cancel").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            val row=compose.onNodeWithTag("app-dialog-actions",true).fetchSemanticsNode().boundsInRoot
            assertEquals("Equal button widths in "+next.name,cancel.width,save.width,1.1f)
            assertEquals("No empty leading half",row.left,cancel.left,1.1f)
            assertEquals(row.right,save.right,1.1f)
            assertEquals(cancel.top,save.top,1.1f)
            val layout=mutableListOf<TextLayoutResult>()
            compose.onNodeWithTag("dialog-copy").performSemanticsAction(SemanticsActions.GetTextLayoutResult) {it(layout)}
            assertEquals(expectedInk,layout.single().layoutInput.style.color)
            val pixels=compose.onNodeWithTag("moo-on-dialog-panel",true).captureToImage().toPixelMap()
            colours.add(pixels[8,pixels.height/2].hashCode())
            val buttonPixels=compose.onNodeWithTag("dialog-cancel").captureToImage().toPixelMap()
            val fill=buttonPixels[8,buttonPixels.height/2]
            assertEquals("Cancel must cover the footer wave",expectedSurface.red,fill.red,.015f)
            assertEquals(expectedSurface.green,fill.green,.015f)
            assertEquals(expectedSurface.blue,fill.blue,.015f)
        }
        assertEquals("Each palette has its own dialog surface",AppearanceStyle.entries.size,colours.size)
        compose.onNodeWithTag("dialog-save").performClick()
        compose.onNodeWithTag("dialog-cancel").performClick()
        compose.runOnIdle {assertEquals(1,saved);assertEquals(1,cancelled)}
    }

    @Test fun aSingleLegacyActionFillsTheFooterInsteadOfLeavingAnEmptyHalf() {
        compose.setContent {MyExpenseAppTheme(appearance=AppearanceStyle.ICE) {
            AppAlertDialog(onDismissRequest={},title={Text("Notifications")},text={Text("All caught up")},
                confirmButton={TextButton(onClick={},modifier=Modifier.testTag("done")) {Text("Done")}})
        }}
        val button=compose.onNodeWithTag("done").fetchSemanticsNode().boundsInRoot
        val row=compose.onNodeWithTag("app-dialog-actions",true).fetchSemanticsNode().boundsInRoot
        assertEquals(row.left,button.left,1f);assertEquals(row.right,button.right,1f)
    }

    @Test fun longFormScrollsWithLargeTextAndKeyboardWhileFooterStaysVisible() {
        var note by mutableStateOf("")
        var saved=""
        compose.setContent {
            val density=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density,1.6f)) {
                MyExpenseAppTheme(appearance=AppearanceStyle.COCOA) {
                    AppAlertDialog(onDismissRequest={},modifier=Modifier.width(320.dp),title={Text("Bill reminder")},
                        art=MooOnDialogArt.BILL,text={
                            Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
                                repeat(14) {Text("Reminder detail "+it)}
                                OutlinedTextField(note,{note=it},label={Text("Bill name")},modifier=Modifier.fillMaxWidth().testTag("last-field"))
                            }
                        },confirmButton={Button(onClick={saved=note},modifier=Modifier.testTag("save-long-form")) {Text("Save")}},
                        dismissButton={OutlinedButton(onClick={}) {Text("Cancel")}})
                }
            }
        }
        compose.onNodeWithTag("last-field").performScrollTo().performClick().performTextInput("Rent")
        compose.onNodeWithTag("save-long-form").assertIsDisplayed()
        val footer=compose.onNodeWithTag("app-dialog-actions",true).fetchSemanticsNode().boundsInRoot
        compose.onNodeWithText("Reminder detail 0").performScrollTo()
        assertEquals(footer,compose.onNodeWithTag("app-dialog-actions",true).fetchSemanticsNode().boundsInRoot)
        compose.onNodeWithTag("save-long-form").performClick()
        compose.runOnIdle {assertEquals("Rent",saved)}
    }

    @Test fun savingDialogHasNoBlankActionSlotAndCannotBeClosed() {
        compose.setContent {MyExpenseAppTheme {
            AppAlertDialog(onDismissRequest={},title={Text("Saving photo")},text={CircularProgressIndicator()},
                properties=DialogProperties(usePlatformDefaultWidth=false,dismissOnBackPress=false,dismissOnClickOutside=false))
        }}
        compose.onNodeWithTag("app-dialog-close").assertIsNotEnabled()
        compose.onNodeWithTag("app-dialog-actions").assertDoesNotExist()
    }

    @Test fun dateConfirmationUsesTheSelectedCalendarDayWithoutTimezoneDrift() {
        var selected: List<Int>?=null
        compose.setContent {MyExpenseAppTheme(appearance=AppearanceStyle.ICE) {
            MooOnDatePickerDialog(2026,10,26,{}, {y,m,d->selected=listOf(y,m,d)})
        }}
        compose.onNodeWithTag("dialog-date-confirm").performClick()
        compose.runOnIdle {assertEquals(listOf(2026,10,26),selected)}
    }

    @Test fun cancellingDateDoesNotApplyTheInitialValue() {
        var closed=false
        var selected=false
        compose.setContent {MyExpenseAppTheme {
            MooOnDatePickerDialog(2026,10,26,{closed=true},{_,_,_->selected=true})
        }}
        compose.onNodeWithText("Cancel").performClick()
        compose.runOnIdle {assertTrue(closed);assertFalse(selected)}
    }

    @Test fun timeConfirmationPreservesTheTwentyFourHourValue() {
        var selected: Pair<Int,Int>?=null
        compose.setContent {MyExpenseAppTheme(appearance=AppearanceStyle.GOLD) {
            MooOnTimePickerDialog(21,7,{}, {h,m->selected=h to m})
        }}
        compose.onNodeWithTag("dialog-time-confirm").performClick()
        compose.runOnIdle {assertEquals(21 to 7,selected)}
    }

    @Test fun groupFormKeepsValidationAndPinnedSaveAtLargeText() {
        var name=""
        compose.setContent {
            val density=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density,1.6f)) {
                MyExpenseAppTheme(appearance=AppearanceStyle.ICE) {AppFeedbackProvider {
                    GroupFormDialog(busy=false,onClose={},onSave={value,_->name=value})
                }}
            }
        }
        compose.onNodeWithTag("save-group").performClick()
        compose.onNodeWithText("Use 2 to 80 characters for the group name.").assertIsDisplayed()
        compose.onNodeWithTag("group-name").performScrollTo().performTextReplacement("Weekend")
        compose.onNodeWithTag("save-group").assertIsDisplayed().performClick()
        compose.runOnIdle {assertEquals("Weekend",name)}
    }

    @Test fun frequencySelectionChangesColourAndSaveCaptionFitsLargeText() {
        var style by mutableStateOf(AppearanceStyle.CREAM)
        var cycle by mutableStateOf(CycleType.MONTHLY)
        compose.setContent {
            val density=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density,1.6f)) {
                MyExpenseAppTheme(appearance=style) {
                    Column(Modifier.width(320.dp).padding(16.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
                        BillReminderFrequencySelector(cycle) {cycle=it}
                        MooOnDialogActions(primary={
                            Button(onClick={},contentPadding=PaddingValues(horizontal=10.dp,vertical=10.dp)) {MooOnActionLabel("Save reminder")}
                        },secondary={OutlinedButton(onClick={}) {MooOnActionLabel("Cancel")}})
                    }
                }
            }
        }
        AppearanceStyle.entries.forEach {next->
            compose.runOnIdle {style=next;cycle=CycleType.MONTHLY}
            compose.onNodeWithTag("bill-cycle-MONTHLY").assertIsSelected()
            fun fill(tag: String): androidx.compose.ui.graphics.Color {
                val p=compose.onNodeWithTag(tag).captureToImage().toPixelMap()
                return p[8,p.height/2]
            }
            assertNotEquals("Selected frequency must have a different fill in "+next,fill("bill-cycle-MONTHLY"),fill("bill-cycle-WEEKLY"))
            compose.onNodeWithTag("bill-cycle-WEEKLY").performClick().assertIsSelected()
            compose.onNodeWithTag("bill-cycle-MONTHLY").assertIsNotSelected()
            val layouts=mutableListOf<TextLayoutResult>()
            compose.onNodeWithText("Save reminder").performSemanticsAction(SemanticsActions.GetTextLayoutResult) {it(layouts)}
            assertEquals(1,layouts.single().lineCount)
            assertFalse("Save reminder must fit in "+next,layouts.single().hasVisualOverflow)
        }
    }

    @Test fun billAndNotificationUseReminderTypeAsTitleAndKeepTheCustomNameBelow() {
        var open by mutableStateOf(true)
        val notice=UserNotification(-9903,-9901,"BILL_REMINDER",title="gg",
            financeDetail=kotlinx.serialization.json.buildJsonObject {
                put("billName",kotlinx.serialization.json.JsonPrimitive("gg"))
            })
        compose.setContent {MyExpenseAppTheme(appearance=AppearanceStyle.ICE) {
            NotificationCardContent(notice,reminderCycle=CycleType.WEEKLY)
            if(open)BillReminderDetailsDialog(RecurringBill(userId=-9901,name="gg",amount=10.0,
                cycleType=CycleType.WEEKLY,nextDueDate=1795654800000L), onMarkDone={}) {open=false}
        }}
        val heading=compose.onNode(hasText("Weekly reminder") and hasAnyAncestor(isDialog())).fetchSemanticsNode().boundsInRoot
        val name=compose.onNodeWithTag("bill-reminder-name").assertTextEquals("gg").fetchSemanticsNode().boundsInRoot
        assertTrue("The custom name belongs below the reminder heading",name.top>heading.bottom)
        compose.onNodeWithText("Repeat").assertDoesNotExist()
        compose.onNodeWithText("Mark as done").performClick()
        compose.onNodeWithText("Weekly reminder").assertIsDisplayed()
        compose.onNodeWithTag("notification-subject--9903").assertTextEquals("gg")
        compose.onNodeWithText("Your bill reminder is due.").assertIsDisplayed()
    }
}
