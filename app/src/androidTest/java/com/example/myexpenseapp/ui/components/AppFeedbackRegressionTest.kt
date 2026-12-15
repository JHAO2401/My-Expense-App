package com.example.myexpenseapp.ui.components

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import android.view.View
import android.view.inspector.WindowInspector
import androidx.test.filters.SdkSuppress
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.myexpenseapp.data.entity.Wallet
import com.example.myexpenseapp.ui.screens.WalletCardsContent
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppFeedbackRegressionTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun repeatedErrorRestartsThreeSecondsWithoutStackingOrMovingTheForm() {
        lateinit var feedback: AppFeedbackState
        compose.mainClock.autoAdvance = false
        compose.setContent {
            MyExpenseAppTheme {
                AppFeedbackProvider {
                    feedback = rememberAppFeedback()
                    Text("Form", Modifier.testTag("stationary-form"))
                }
            }
        }
        val before = compose.onNodeWithTag("stationary-form").fetchSemanticsNode().boundsInRoot
        compose.runOnIdle { feedback.error("Enter a card name.") }
        compose.mainClock.advanceTimeByFrame()
        compose.onAllNodesWithTag("app-feedback").assertCountEquals(1)
        compose.mainClock.advanceTimeBy(2_400)
        compose.runOnIdle { feedback.error("Enter a card name.") }
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithText("Enter a card name.").assertIsDisplayed()
        compose.onAllNodesWithTag("app-feedback").assertCountEquals(1)
        assertEquals(before, compose.onNodeWithTag("stationary-form").fetchSemanticsNode().boundsInRoot)
        compose.mainClock.advanceTimeBy(2_100)
        compose.onNodeWithTag("app-feedback").assertDoesNotExist()
    }

    @Test fun latestSuccessReplacesTheErrorAndSurvivesNavigation() {
        lateinit var feedback: AppFeedbackState
        var editing by mutableStateOf(true)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            MyExpenseAppTheme {
                AppFeedbackProvider {
                    feedback = rememberAppFeedback()
                    Text(if (editing) "Editor" else "Home")
                }
            }
        }
        compose.runOnIdle { feedback.error("Invalid amount") }
        compose.mainClock.advanceTimeByFrame()
        compose.runOnIdle {
            feedback.success("Saved")
            editing = false
        }
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithText("Home").assertExists()
        compose.onNodeWithText("Invalid amount").assertDoesNotExist()
        compose.onNodeWithText("Saved").assertIsDisplayed()
        compose.onAllNodesWithTag("app-feedback").assertCountEquals(1)
        compose.mainClock.advanceTimeBy(3_100)
        compose.onNodeWithTag("app-feedback").assertDoesNotExist()
    }

    @Test fun nestedDialogsShareOneNoticeAndKeepItWhenTheyClose() {
        lateinit var feedback: AppFeedbackState
        var outer by mutableStateOf(true)
        var inner by mutableStateOf(true)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            MyExpenseAppTheme {
                AppFeedbackProvider {
                    feedback = rememberAppFeedback()
                    Text("Page")
                    if (outer) AppDialog(onDismissRequest = { outer = false }) {
                        Column {
                            Text("Editor")
                            if (inner) AppAlertDialog(
                                onDismissRequest = { inner = false },
                                title = { Text("Adjustment") },
                                text = { Text("Amount") },
                                confirmButton = {
                                    TextButton(onClick = { feedback.error("Enter a valid amount.") }) { Text("Add") }
                                }
                            )
                        }
                    }
                }
            }
        }
        compose.onNodeWithText("Add").performClick()
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithText("Enter a valid amount.").assertIsDisplayed()
        compose.onAllNodesWithTag("app-feedback").assertCountEquals(1)
        compose.runOnIdle { inner = false }
        // Disposal unregisters the old native window; the next frame attaches the replacement popup.
        compose.mainClock.advanceTimeBy(64)
        compose.onAllNodesWithTag("app-feedback").assertCountEquals(1)
        compose.runOnIdle { outer = false }
        compose.mainClock.advanceTimeBy(64)
        compose.onNodeWithText("Page").assertExists()
        compose.onAllNodesWithTag("app-feedback").assertCountEquals(1)
        compose.mainClock.advanceTimeBy(3_100)
        compose.onNodeWithTag("app-feedback").assertDoesNotExist()
    }

    @Test
    @SdkSuppress(minSdkVersion = 29)
    fun aNoticeStaysInsideTheActualFloatingDialogAtLargeFontScale() {
        lateinit var host: View
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 1.5f)) {
                MyExpenseAppTheme { AppFeedbackProvider {
                    val feedback = rememberAppFeedback()
                    AppAlertDialog(onDismissRequest = {}, modifier = Modifier.width(250.dp),
                        title = { Text("Notifications") }, text = { Text("Review the request") },
                        confirmButton = {
                            val nativeRoot = LocalView.current.rootView
                            SideEffect { host = nativeRoot }
                            TextButton(onClick = { feedback.success("Friend added successfully") }) { Text("Accept") }
                        })
                } }
            }
        }
        compose.onNodeWithText("Accept").performClick()
        compose.onNodeWithText("Friend added successfully").assertIsDisplayed()
        compose.runOnIdle {
            val popup = WindowInspector.getGlobalWindowViews().single { it.javaClass.simpleName == "PopupLayout" && it.visibility == View.VISIBLE }
            val popupPosition = IntArray(2).also(popup::getLocationOnScreen)
            val hostPosition = IntArray(2).also(host::getLocationOnScreen)
            org.junit.Assert.assertTrue("Notice must stay inside the dialog's left edge", popupPosition[0] >= hostPosition[0])
            org.junit.Assert.assertTrue("Notice must stay inside the dialog's right edge",
                popupPosition[0] + popup.width <= hostPosition[0] + host.width)
            org.junit.Assert.assertTrue("Notice must stay inside the dialog's bottom edge",
                popupPosition[1] + popup.height <= hostPosition[1] + host.height)
        }
    }

    @Test fun cardValidationAndSaveUseTheGlobalNoticeAfterReturningHome() {
        var adding by mutableStateOf(true)
        var saved: Wallet? = null
        compose.setContent {
            MyExpenseAppTheme {
                AppFeedbackProvider {
                    if (adding) WalletCardsContent(
                        userId = 0, wallets = emptyList(), selectedWalletId = null,
                        savingsTotal = 0.0, adding = true, onWalletSelected = {},
                        onAddCard = {}, onBack = {},
                        onSave = { saved = it; adding = false }, onDelete = {}
                    ) else Text("Home")
                }
            }
        }
        compose.onNodeWithTag("save-card").performScrollTo().performClick()
        compose.onNodeWithText("Enter a card name.").assertIsDisplayed()
        compose.onAllNodesWithTag("app-feedback").assertCountEquals(1)
        compose.onNodeWithTag("save-card").performClick()
        compose.onAllNodesWithTag("app-feedback").assertCountEquals(1)
        compose.onNodeWithTag("card-name").performScrollTo().performTextReplacement("Holiday")
        compose.onNodeWithTag("save-card").performScrollTo().performClick()
        compose.waitUntil(5_000) { saved != null }
        compose.onNodeWithText("Home").assertExists()
        compose.onNodeWithText("Card added").assertIsDisplayed()
    }
}
