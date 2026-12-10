package com.example.myexpenseapp.ui.screens

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import java.io.File
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.entity.*
import com.example.myexpenseapp.ui.components.AppFeedbackProvider
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme
import org.junit.*
import org.junit.Assert.*

class LongPressRecordsRegressionTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    @Before fun setup() { compose.runOnUiThread {
        prepareEnglishUiTest(compose.activity)
        compose.activity.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    } }
    @After fun restore() { compose.runOnUiThread { restoreUiTestLanguage(compose.activity) } }
    private fun content(body: @Composable () -> Unit) = compose.setContent {
        MyExpenseAppTheme(darkTheme = true) { AppFeedbackProvider {
            Surface { Column(Modifier.fillMaxSize().padding(16.dp)) { body() } }
        } }
    }
    @Test fun tapOpensRecordAndHoldShowsEditDeleteWithoutMutating() {
        var edits = 0; var deletions = 0
        val tx = Transaction(42, 1, userId = 1, amount = 12.10, note = "Lunch")
        content { TransactionRecordCard(tx, "Food & Dining", "restaurant", null, {}, {},
            onEdit = { edits++ }, onDelete = { deletions++ }) }
        compose.onNodeWithText("Edit").assertDoesNotExist()
        compose.onNodeWithText("Delete").assertDoesNotExist()
        compose.onNodeWithTag("transaction-record-42").performClick()
        compose.onNodeWithText("Done").performClick()
        compose.onNodeWithTag("transaction-record-42").performTouchInput { longClick() }
        compose.onNodeWithText("Edit").assertIsDisplayed()
        compose.onNodeWithText("Delete").performClick()
        compose.runOnIdle { assertEquals(0, deletions); assertEquals(0, edits) }
        compose.onNodeWithTag("transaction-record-42-confirmation-close").performClick()
        compose.onNodeWithTag("transaction-record-42").performTouchInput { longClick() }
        compose.onNodeWithText("Edit").performClick()
        compose.runOnIdle { assertEquals(1, edits); assertEquals(0, deletions) }
        compose.onNodeWithTag("transaction-record-42").performTouchInput { longClick() }
        compose.onNodeWithText("Delete").performClick()
        compose.onNodeWithTag("transaction-record-42-confirm").performClick()
        compose.runOnIdle { assertEquals(1, deletions) }
    }
    @Test fun receiptRowOpensByTapAndHasNoViewButton() {
        var viewed = 0
        content {
            RecordActions("Receipt", listOf(RecordAction("Delete", ExpenseIcon.Delete, true, "Delete receipt?") {}),
                onOpen = { viewed++ }, tag = "receipt-row") { modifier -> Surface(modifier.fillMaxWidth()) { Text("Shop") } }
        }
        compose.onNodeWithText("View receipt").assertDoesNotExist()
        compose.onNodeWithTag("receipt-row").performClick()
        compose.runOnIdle { assertEquals(1, viewed) }
        compose.onNodeWithTag("receipt-row").performTouchInput { longClick() }
        compose.runOnIdle { assertEquals(1, viewed) }
        compose.onNodeWithText("Delete").assertIsDisplayed()
    }
    @Test fun walletHoldAsksBeforeAddingAndCancelKeepsTheCurrentCard() {
        var additions = 0
        val wallet = Wallet(8, 1, "Daily", balance = 100.0)
        content { WalletCardCarousel(1, listOf(wallet), 8, 100.0, 0.0, 0.0, {}, {}, {},
            balanceOnly = true, onAddCard = { additions++ }) }
        compose.onNodeWithTag("add-card").assertDoesNotExist()
        compose.onNodeWithTag("wallet-card-surface").performTouchInput {
            click(androidx.compose.ui.geometry.Offset(width * .5f, height * .25f))
        }
        compose.onNodeWithText("Add a card?").assertDoesNotExist()
        compose.onNodeWithTag("wallet-card-surface").performTouchInput {
            longClick(androidx.compose.ui.geometry.Offset(width * .5f, height * .25f))
        }
        compose.onNodeWithText("Add a card?").assertIsDisplayed()
        compose.runOnIdle { assertEquals(0, additions) }
        compose.onNodeWithText("Cancel").assertDoesNotExist()
        compose.onNode(isDialog()).captureToImage().asAndroidBitmap().let { bitmap ->
            File(compose.activity.cacheDir, "add-card-confirmation-new.png").outputStream().use {
                bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
            }
        }
        compose.onNodeWithTag("wallet-add-confirmation-close").performClick()
        compose.onNodeWithText("Daily").assertExists()
        compose.onNodeWithTag("wallet-card-surface").performTouchInput {
            longClick(androidx.compose.ui.geometry.Offset(width * .5f, height * .25f))
        }
        compose.onNodeWithTag("wallet-add-confirm").performClick()
        compose.runOnIdle { assertEquals(1, additions) }
    }
    @Test fun billCreationOpensDirectlyOnATap() {
        var additions=0
        content {CreateActionButton("Add bill",{additions++},tag="add-bill")}
        compose.onNodeWithTag("add-bill").performClick()
        compose.runOnIdle {assertEquals(1,additions)}
        compose.onNodeWithText("Hold to add").assertDoesNotExist()
        compose.onNodeWithTag("add-bill-confirm").assertDoesNotExist()
    }
    @Test fun disabledCreateActionDoesNotInvokeTheCallback() {
        var additions=0
        content {CreateActionButton("Add bill",{additions++},tag="add-bill",enabled=false)}
        compose.onNodeWithTag("add-bill").assertIsNotEnabled().performTouchInput {click()}
        compose.runOnIdle {assertEquals(0,additions)}
    }
    @Test fun revokingAnActionWhileConfirmationIsOpenPreventsDeletion() {
        var permitted by mutableStateOf(true); var deletions = 0
        content { RecordActions("Record", if (permitted) listOf(
            RecordAction("Delete", ExpenseIcon.Delete, true, "Remove record?") { deletions++ }
        ) else emptyList(), tag = "private-record") { modifier -> Surface(modifier) { Text("Record") } } }
        compose.onNodeWithTag("private-record").performTouchInput { longClick() }
        compose.onNodeWithText("Delete").performClick()
        compose.runOnIdle { permitted = false }
        compose.onNodeWithTag("private-record-confirm").assertDoesNotExist()
        compose.runOnIdle { assertEquals(0, deletions) }
    }
    @Test fun emptyWalletOpensAddCardOnATap() {
        var additions=0
        content {EmptyWalletCard({additions++})}
        compose.onNodeWithTag("empty-wallet-card").performClick()
        compose.runOnIdle {assertEquals(1,additions)}
        compose.onNodeWithTag("empty-wallet-card-confirm").assertDoesNotExist()
    }
}
