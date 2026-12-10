package com.example.myexpenseapp.ui.screens

import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.myexpenseapp.data.entity.*
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.ui.components.AppFeedbackProvider
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PaymentCardDrawerRegressionTest {
    @org.junit.After fun restoreUiTestSettings() {
        compose.runOnUiThread { restoreUiTestLanguage(compose.activity) }
    }

    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val wallet=Wallet(id=71,userId=1,name="Main Wallet",balance=492.10,color="#302E37")
    private val second=wallet.copy(id=72,name="Travel",balance=100.0)
    @Before fun setup() {
        AppSettings.init(compose.activity)
        compose.runOnUiThread {
            prepareEnglishUiTest(compose.activity)
            compose.activity.enableEdgeToEdge()
            compose.activity.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
    private fun content(large: Boolean=false,body: @Composable ()->Unit) {
        compose.setContent {MyExpenseAppTheme(darkTheme=true){AppFeedbackProvider {
            val density=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density,if(large)1.6f else density.fontScale)) {
                Surface {Box(Modifier.width(if(large)320.dp else 360.dp).fillMaxHeight().statusBarsPadding()){body()}}
            }
        }}}
    }
    @Test fun groupCardAppearsOnlyAfterPullingUpAndCannotOpenSettings() {
        var addCalls=0
        val state=GroupCardState(10,listOf(MemberGroupCard(1,"JHAO · GOLD",budgetCents=50000)))
        content {SplitGroupCardPanel(1,state,false,{addCalls++},{})}
        compose.onNodeWithTag("split-owned-group-card").assertDoesNotExist()
        val collapsed=compose.onNodeWithTag("split-group-card-panel").fetchSemanticsNode().boundsInRoot.height
        compose.onNodeWithTag("split-group-card-toggle").performTouchInput {swipeUp()}
        compose.onNodeWithTag("split-owned-group-card").assertIsDisplayed().assertHasNoClickAction()
        compose.onNodeWithTag("split-group-card-add").assertDoesNotExist()
        compose.onNodeWithTag("split-group-card-settings").assertDoesNotExist()
        compose.onNodeWithTag("split-owned-group-card").performTouchInput {click()}
        compose.onNodeWithTag("group-card-settings-list").assertDoesNotExist()
        compose.onNodeWithTag("split-group-card-toggle").performTouchInput {swipeDown()}
        compose.onNodeWithTag("split-owned-group-card").assertDoesNotExist()
        assertEquals(collapsed,compose.onNodeWithTag("split-group-card-panel").fetchSemanticsNode().boundsInRoot.height)
        compose.runOnIdle {assertEquals(0,addCalls)}
    }
    @Test fun missingGroupCardCanBeAddedAfterOpeningTheDrawer() {
        var calls=0
        content {SplitGroupCardPanel(1,GroupCardState(10),false,{calls++},{})}
        compose.onNodeWithTag("split-group-card-add").assertDoesNotExist()
        compose.onNodeWithTag("split-group-card-toggle").performClick()
        compose.onNodeWithTag("split-group-card-add").performClick()
        compose.runOnIdle {assertEquals(1,calls)}
    }
    @Test fun personalCardsStayHiddenUntilPulledUpAndSwipeStillChoosesThePaymentCard() {
        var selected by mutableLongStateOf(wallet.id)
        content {SplitPaymentCardPanel(1,listOf(wallet,second),selected,{selected=it.id})}
        compose.onNodeWithTag("wallet-deck").assertDoesNotExist()
        compose.onNodeWithTag("split-owned-payment-card").assertDoesNotExist()
        compose.onNodeWithTag("split-payment-card-toggle").performTouchInput {swipeUp()}
        compose.onNodeWithTag("wallet-deck").assertIsDisplayed().performTouchInput {swipeLeft()}
        compose.waitUntil(5000){selected==second.id}
        compose.onNodeWithTag("split-payment-card-toggle").performTouchInput {swipeDown()}
        compose.onNodeWithTag("wallet-deck").assertDoesNotExist()
        compose.onNodeWithTag("split-payment-card-toggle").assert(hasText(second.name))
    }
    @Test fun receiptReviewUsesTheSameCollapsedDrawerAndPreservesTheChosenWallet() {
        var selected by mutableLongStateOf(wallet.id)
        var saved:Long?=null
        val draft=ReceiptDraft(merchant="SHOP",total="10.00",subtotal="10.00",items=listOf(ReceiptLineItem("Tea","1","10.00")))
        content {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                ReceiptReviewForm(draft,{},emptyList(),null,{},listOf(wallet,second),selected,{selected=it.id},1,0.0,
                    locked=false,saving=false,onSave={saved=selected},onSplit={})
            }
        }
        compose.onNodeWithTag("receipt-payment-card-toggle").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("wallet-deck").assertDoesNotExist()
        compose.onNodeWithTag("receipt-payment-card-toggle").performTouchInput {swipeUp()}
        compose.onNodeWithTag("wallet-deck").performScrollTo().performTouchInput {swipeLeft()}
        compose.waitUntil(5000){selected==second.id}
        compose.onNodeWithTag("receipt-payment-card-toggle").performScrollTo().performTouchInput {swipeDown()}
        compose.onNodeWithTag("wallet-deck").assertDoesNotExist()
        compose.onNodeWithText("Save expense").performScrollTo().performClick()
        compose.runOnIdle {assertEquals(second.id,saved)}
    }
    @Test fun splitBadgeSitsToTheRightOfTheTransactionTime() {
        content {TransactionTimeWithSplitBadge("21:20",true,Modifier.padding(16.dp))}
        val time=compose.onNodeWithTag("transaction-time").fetchSemanticsNode().boundsInRoot
        val badge=compose.onNodeWithTag("transaction-split-badge").fetchSemanticsNode().boundsInRoot
        assertTrue(time.right<=badge.left)
        assertTrue(time.center.y>=badge.top && time.center.y<=badge.bottom)
    }
    @Test fun expandedGroupDrawerAtLargeTextKeepsPaymentAndSaveReachable() {
        val doc=SplitBillDocument(
            receipt=ReceiptDraft(merchant="SHOP",total="10.00",subtotal="10.00",items=listOf(ReceiptLineItem("Tea","1","10.00"))).snapshot(1,null,null),
            groupId=10,people=listOf(SplitPerson("user:1","JHAO",1))).assignUnit(0,"user:1")
        content(large=true) {SplitBillSummaryDialog(doc,1,{},onSave={},initialGroupCards=
            GroupCardState(10,listOf(MemberGroupCard(1,"JHAO · GOLD",budgetCents=50000))))}
        compose.onNodeWithTag("split-group-card-toggle").performTouchInput {swipeUp()}
        compose.onNodeWithTag("split-owned-group-card").assertIsDisplayed()
        compose.onNodeWithTag("split-person-bill-user:1")
            .performScrollToNode(hasTestTag("confirm-payment-user:1"))
        compose.onNodeWithTag("confirm-payment-user:1").assertIsDisplayed()
        compose.onNodeWithTag("save-split-bills").assertIsDisplayed()
    }
}
