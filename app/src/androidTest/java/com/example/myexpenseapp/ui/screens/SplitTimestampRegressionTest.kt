package com.example.myexpenseapp.ui.screens

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.example.myexpenseapp.data.entity.*
import com.example.myexpenseapp.data.repository.*
import com.example.myexpenseapp.ui.components.AppFeedbackProvider
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme
import org.junit.*
import org.junit.Assert.*
import java.io.File

class SplitTimestampRegressionTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val owner = AppUser(-8844101, "", "", "Owner")
    private val friend = AppUser(-8844102, "", "", "Mei")
    private val group = Group(8844103, "Weekend", owner.id)
    private val wallet = Wallet(8844104, owner.id, "Cash", balance = 100.0, isDefault = true)
    private val options = SplitBillOptions(groups = listOf(group), members = mapOf(group.id to listOf(owner, friend)),
        wallets = listOf(wallet))
    private val draft = ReceiptDraft(merchant = "Cafe", date = "23/11/2026", time = "1:05 PM", currency = "MYR",
        subtotal = "20.00", total = "20.00", items = listOf(ReceiptLineItem("Tea", "2", "20.00")))
    private val api = object : SplitInvitationService {
        override suspend fun invitations(billId: String) = emptyList<SplitBillInvitation>()
        override suspend fun invite(billId: String, friendId: Long, title: String) { error("Must not invite") }
        override suspend fun removeInvitation(billId: String, friendId: Long) { error("Must not remove") }
        override suspend fun cancelInvitations(billId: String) {}
    }
    private val files = mutableListOf<File>()
    private var writes = 0
    @Before fun setup() { compose.runOnUiThread {
        prepareEnglishUiTest(compose.activity)
        compose.activity.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    } }
    @After fun restore() { files.forEach(File::delete); compose.runOnUiThread { restoreUiTestLanguage(compose.activity) } }
    private fun content(body: @Composable () -> Unit) = compose.setContent {
        MyExpenseAppTheme(darkTheme = true) { AppFeedbackProvider { body() } }
    }
    private fun showEditor(value: ReceiptDraft, message: String) {
        content { SplitBillScreen(owner, initialGroupId = group.id, initialOptions = options,
            initialReceipt = SplitReceiptSource(value), invitationService = api,
            persist = { _, _, _ -> writes++; SplitSaveResult() }) }
        compose.onNodeWithTag("split-receipt-timestamp", useUnmergedTree = true).assertTextEquals(message)
        compose.onNodeWithTag("confirm-split").performClick()
        compose.onNodeWithTag("receipt-date-time-error").assertTextEquals(message)
        compose.onNodeWithTag("social-dialog-confirm").assertIsEnabled().performClick()
        compose.onNodeWithTag("receipt-date-time-error").assertTextEquals(message)
        compose.runOnIdle { assertEquals(0, writes) }
    }
    @Test fun missingDateCannotAdvanceOrSaveTheReceipt() {
        showEditor(draft.copy(date = ""), "Select a date before splitting.")
    }
    @Test fun missingTimeCannotAdvanceOrSaveTheReceipt() {
        showEditor(draft.copy(time = ""), "Select a time before splitting.")
    }
    @Test fun choosingMidnightClearsTheErrorAndUpdatesTheReviewedReceipt() {
        showEditor(draft.copy(time = ""), "Select a time before splitting.")
        compose.onNodeWithTag("receipt-time-field").performScrollTo().performClick()
        compose.onAllNodes(hasSetTextAction() and hasAnyAncestor(hasTestTag("dialog-time-input")))[0].performTextReplacement("12")
        compose.onAllNodes(hasSetTextAction() and hasAnyAncestor(hasTestTag("dialog-time-input")))[1].performTextReplacement("00")
        compose.onNodeWithText("AM").performClick()
        compose.onNodeWithTag("dialog-time-confirm").performClick()
        compose.onNodeWithTag("receipt-date-time-error").assertDoesNotExist()
        compose.onNodeWithText("12:00 AM").assertIsDisplayed()
        compose.onNodeWithTag("social-dialog-confirm").assertIsEnabled().performClick()
        compose.onNodeWithTag("split-receipt-timestamp", useUnmergedTree = true).assertTextContains("12:00 AM", substring = true)
        compose.runOnIdle { assertEquals(0, writes) }
    }
    @Test fun scannerStopsBeforeOpeningASplitWhenBothFieldsAreMissing() {
        var continued = 0
        val photo = File.createTempFile("timestamp-ui-", ".png", compose.activity.cacheDir).also { files += it }
        Bitmap.createBitmap(20, 30, Bitmap.Config.ARGB_8888).let { bitmap ->
            bitmap.eraseColor(android.graphics.Color.WHITE)
            photo.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()
        }
        content { ReceiptScannerScreen(initialDraft = draft.copy(date = "", time = ""),
            initialPages = listOf(ReceiptScanPage(photo)), splitCaptureOnly = true,
            onScanCaptured = { _, _ -> continued++ }) }
        compose.onNodeWithText("Use receipt").performScrollTo().assertIsEnabled().performClick()
        compose.onNodeWithTag("receipt-date-time-error").performScrollTo()
            .assertTextEquals("Select a date and time before splitting.")
        compose.runOnIdle { assertEquals(0, continued) }
    }
}
