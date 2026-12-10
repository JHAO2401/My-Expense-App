package com.example.myexpenseapp.ui.screens

import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.myexpenseapp.data.entity.*
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.repository.SplitInvitationService
import com.example.myexpenseapp.ui.components.AppFeedbackProvider
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReceiptMatchingRegressionTest {
    @org.junit.After fun restoreUiTestSettings() {
        compose.runOnUiThread { restoreUiTestLanguage(compose.activity) }
    }

    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val wallet=Wallet(71,1,"Main Wallet",balance=492.10)
    private val other=wallet.copy(id=72,name="Travel",balance=100.0)
    private val rows=listOf(ReceiptLineItem("Lorem","1","1.30"),ReceiptLineItem("Ipsum","1","2.20"),
        ReceiptLineItem("Dolor","1","3.30"),ReceiptLineItem("Consectetur","1","4.60"))
    private fun draft()=ReceiptDraft(merchant="SHOP",subtotal="16.50",total="16.50",items=rows,currency="MYR",
        sourceUrl="https://example.test/receipt")
    @Before fun setup() {
        AppSettings.init(compose.activity)
        compose.runOnUiThread {
            prepareEnglishUiTest(compose.activity)
            compose.activity.enableEdgeToEdge()
            compose.activity.window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
            compose.activity.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
    private fun content(large:Boolean=false,body:@Composable ()->Unit) {
        compose.setContent {MyExpenseAppTheme(darkTheme=true){AppFeedbackProvider {
            val density=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density,if(large)1.6f else density.fontScale)) {
                Surface {Box(Modifier.width(if(large)320.dp else 360.dp).fillMaxHeight().statusBarsPadding().navigationBarsPadding().imePadding()){body()}}
            }
        }}}
    }
    @Test fun mismatchBlocksBothReceiptActionsAndEditingTheSubtotalEnablesThem() {
        var value by mutableStateOf(draft())
        var saves=0;var splits=0
        content {ReceiptReviewLayout(1,listOf(wallet),wallet.id,{},false,false,Modifier.fillMaxSize()) {
            ReceiptReviewForm(value,{value=it},emptyList(),null,{},listOf(wallet),wallet.id,{},1,0.0,false,false,
                {saves++},{splits++},showPaymentCard=false)
        }}
        compose.onNodeWithText("Save expense").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("Split bill").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("Difference",substring=true).performScrollTo().assert(hasText("5.10",substring=true))
        compose.onNodeWithContentDescription("Items subtotal").performScrollTo().performTextReplacement("11.40")
        compose.onNodeWithText("Save expense").performScrollTo().assertIsEnabled().performClick()
        compose.onNodeWithText("Split bill").performScrollTo().assertIsEnabled().performClick()
        compose.runOnIdle {assertEquals(1,saves);assertEquals(1,splits);assertEquals("11.40",value.total)}
        compose.onNodeWithTag("receipt-amount-mismatch").assertDoesNotExist()
    }
    @Test fun splitCaptureCannotUseAMismatchedReceiptUntilItIsCorrected() {
        var captures=0;var amount=0.0
        content {ReceiptScannerScreen(initialDraft=draft(),splitCaptureOnly=true,
            onScanCaptured={_,total->captures++;amount=total})}
        compose.onNodeWithText("Use receipt").performScrollTo().assertIsNotEnabled()
        compose.runOnIdle {assertEquals(0,captures)}
        compose.onNodeWithContentDescription("Items subtotal").performScrollTo().performTextReplacement("11.40")
        compose.onNodeWithText("Use receipt").performScrollTo().assertIsEnabled().performClick()
        compose.runOnIdle {assertEquals(1,captures);assertEquals(11.4,amount,0.0001)}
    }
    @Test fun bottomPickerStaysAvailableWhileScrollingAndEditingAtLargeText() {
        var value by mutableStateOf(draft().copy(subtotal="11.40",total="11.40"))
        var selected by mutableLongStateOf(wallet.id)
        content(large=true) {ReceiptReviewLayout(1,listOf(wallet,other),selected,{selected=it.id},false,false,Modifier.fillMaxSize()) {
            ReceiptReviewForm(value,{value=it},emptyList(),null,{},listOf(wallet,other),selected,{selected=it.id},1,0.0,false,false,{},{},showPaymentCard=false)
        }}
        val initial=compose.onNodeWithTag("receipt-payment-card-toggle").fetchSemanticsNode().boundsInRoot
        compose.onNodeWithText("Save expense").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("receipt-payment-card-toggle").assertIsDisplayed()
        assertEquals(initial,compose.onNodeWithTag("receipt-payment-card-toggle").fetchSemanticsNode().boundsInRoot)
        compose.onNode(hasSetTextAction() and hasText("SHOP")).performScrollTo().performClick().performTextReplacement("EDITED SHOP")
        compose.onNodeWithTag("receipt-payment-card-toggle").assertIsDisplayed().performTouchInput {swipeUp()}
        compose.onNodeWithTag("wallet-deck").assertIsDisplayed().performTouchInput {swipeLeft()}
        compose.waitUntil(5000){selected==other.id}
        compose.onNodeWithTag("receipt-payment-card-toggle").performTouchInput {swipeDown()}
        compose.onNodeWithTag("receipt-payment-card-toggle").assertIsDisplayed()
        compose.runOnIdle {assertEquals("EDITED SHOP",value.merchant);assertEquals("11.40",value.total)}
    }
    @Test fun totalMismatchCannotConfirmOrSaveACustomSplit() {checkSummary(null)}
    @Test fun totalMismatchCannotConfirmOrSaveAGroupSplit() {checkSummary(10)}
    private fun checkSummary(groupId:Long?) {
        var value by mutableStateOf(SplitBillDocument(receipt=draft().copy(subtotal="11.40",total="11.41").snapshot(1,null,null),
            people=listOf(SplitPerson("user:1","Host",1),SplitPerson("user:2","Friend",2)),groupId=groupId,
            paidPeople=listOf("user:1","user:2")))
        var saves=0
        content {SplitBillSummaryDialog(value,1,{},onSave={saves++},wallets=listOf(wallet),selectedWalletId=wallet.id,
            initialGroupCards=GroupCardState(10,listOf(MemberGroupCard(1,"Group card",budgetCents=10000))))}
        compose.onNodeWithTag("confirm-payment-user:1").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("save-split-bills").assertIsNotEnabled()
        compose.runOnIdle {value=value.copy(receipt=value.receipt.copy(total="11.40"))}
        compose.onNodeWithTag("confirm-payment-user:1").performScrollTo().assertIsEnabled()
        compose.onNodeWithTag("save-split-bills").assertIsEnabled().performClick()
        compose.runOnIdle {assertEquals(1,saves)}
    }
    @Test fun editReceiptCannotSaveAMismatchIntoTheSplit() {
        val user=AppUser(1,"owner@test.invalid","","Host")
        var changes=0
        val invitations=object:SplitInvitationService {
            override suspend fun invitations(billId:String)=emptyList<SplitBillInvitation>()
            override suspend fun invite(billId:String,friendId:Long,title:String) {}
            override suspend fun removeInvitation(billId:String,friendId:Long) {}
            override suspend fun cancelInvitations(billId:String) {}
            override suspend fun remind(billId:String,userId:Long,title:String,groupId:Long?) {}
        }
        content {SplitBillScreen(user,initialReceipt=SplitReceiptSource(draft()),
            initialOptions=SplitBillOptions(wallets=listOf(wallet)),invitationService=invitations,onReceiptChanged={changes++})}
        compose.onNodeWithTag("edit-split-receipt").performTouchInput {longClick()}
        compose.onNodeWithText("Edit receipt").performClick()
        compose.onNodeWithTag("social-dialog-confirm").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Items subtotal").performScrollTo().performTextReplacement("11.40")
        compose.onNodeWithTag("social-dialog-confirm").assertIsEnabled().performClick()
        compose.runOnIdle {assertEquals(1,changes)}
    }
}
