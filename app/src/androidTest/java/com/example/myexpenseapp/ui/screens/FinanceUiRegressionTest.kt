package com.example.myexpenseapp.ui.screens

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.example.myexpenseapp.data.entity.*
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.ui.components.*
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.launch
import com.example.myexpenseapp.data.repository.FinanceConfirmations
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import org.junit.Assert.*
import org.junit.*

class FinanceUiRegressionTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    @Before fun setup() {compose.runOnUiThread {
        AppSettings.init(compose.activity)
        AppSettings.setLanguage(InstrumentationRegistry.getInstrumentation().context,"en")
        compose.activity.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }}
    @After fun restore() {compose.runOnUiThread {AppSettings.init(compose.activity)}}
    private fun content(body:@Composable ()->Unit) {compose.setContent {MyExpenseAppTheme(darkTheme=true) {
        AppFeedbackProvider {Column(Modifier.fillMaxWidth().padding(16.dp)) {body()}}
    }}}
    @Test fun allCategoryTilesAlignAtNormalAndLargeFontSizes() {
        val categories=listOf(Category(1,1,"Bills"),Category(2,1,"Food & Dining"),
            Category(3,1,"Lifestyle"),Category(4,1,"Shopping"),Category(5,1,"Transport"))
        var fontScale by mutableFloatStateOf(1f)
        content {
            val density=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density,fontScale)) {
                TransactionCategoryPicker(categories,categories[2],initiallyExpanded=true) {}
            }
        }
        fun check(columns:Int) {
            val bounds=categories.map {compose.onNodeWithTag("transaction-category-"+it.id).fetchSemanticsNode().boundsInRoot}
            bounds.forEach {assertEquals(bounds[0].height,it.height,1f);assertEquals(bounds[0].width,it.width,1f)}
            assertEquals(bounds[0].left,bounds[columns].left,1f)
            assertEquals(bounds[0].top,bounds[1].top,1f)
        }
        check(3);compose.runOnIdle {fontScale=1.6f};check(2)
    }
    @Test fun budgetContinueSavesOnceAndCancelLeavesTheActionUntouched() {
        var writes=0
        content {
            val scope=rememberCoroutineScope()
            androidx.compose.material3.Button(onClick={scope.launch {
                FinanceConfirmations.run {consent->
                    if(!consent.budget)throw FinanceConfirmationRequired(FinanceLimitKind.BUDGET)
                    writes++
                }
            }}) {androidx.compose.material3.Text("Save expense")}
        }
        compose.onNodeWithText("Save expense").performClick()
        compose.onNodeWithText("Budget reached").assertIsDisplayed()
        compose.onNodeWithTag("finance-cancel").performClick()
        compose.runOnIdle {assertEquals(0,writes)}
        compose.onNodeWithText("Save expense").performClick()
        compose.onNodeWithTag("finance-continue").performClick()
        compose.runOnIdle {assertEquals(1,writes)}
        compose.onNodeWithText("Save expense").performClick()
        compose.onNodeWithTag("finance-cancel").performClick()
        compose.runOnIdle {assertEquals(1,writes)}
    }
    @Test fun savingsTargetCanBeExceededOnlyAfterContinue() {
        var saved=20.0
        content {
            val scope=rememberCoroutineScope()
            androidx.compose.material3.Button(onClick={scope.launch {
                FinanceConfirmations.run {consent->
                    if(!consent.savings)throw FinanceConfirmationRequired(FinanceLimitKind.SAVINGS)
                    saved+=5
                }
            }}) {androidx.compose.material3.Text("Add money")}
        }
        compose.onNodeWithText("Add money").performClick()
        compose.onNodeWithText("Savings target reached").assertIsDisplayed()
        compose.runOnIdle {assertEquals(20.0,saved,.001)}
        compose.onNodeWithTag("finance-continue").performClick()
        compose.runOnIdle {assertEquals(25.0,saved,.001)}
        compose.onNodeWithText("Add money").performClick()
        compose.onNodeWithTag("finance-cancel").performClick()
        compose.runOnIdle {assertEquals(25.0,saved,.001)}
    }
    @Test fun negativeCardIsClearlyLabelledAsDebtAndPositiveCardReturnsToTotalMoney() {
        var wallet by mutableStateOf(Wallet(1,1,"Main",balance=-7.7))
        content {WalletCardCarousel(1,listOf(wallet),1,-7.7,0.0,0.0,{}, {}, {},balanceOnly=true)}
        compose.onNodeWithTag("wallet-balance-label",useUnmergedTree=true).assertTextEquals("Amount owed")
        compose.onNodeWithTag("wallet-balance-amount",useUnmergedTree=true).assertTextEquals(AppSettings.formatAmount(7.7))
        compose.runOnIdle {wallet=wallet.copy(balance=0.0)}
        compose.onNodeWithTag("wallet-balance-label",useUnmergedTree=true).assertTextEquals("Total money")
    }
    @Test fun notificationBadgeStaysWithinUnclippedButtonBounds() {
        content {HomeNotificationButton(99) {}}
        compose.onNodeWithText("99",useUnmergedTree=true).assertIsDisplayed()
        val button=compose.onNodeWithTag("home-notifications").fetchSemanticsNode().boundsInRoot
        val badge=compose.onNodeWithTag("home-notification-badge",useUnmergedTree=true).fetchSemanticsNode().boundsInRoot
        assertTrue(button.contains(badge.topLeft));assertTrue(button.right>=badge.right);assertTrue(button.bottom>=badge.bottom)
    }
    @Test fun walletDropdownShowsCurrentCardAndSwipeChangesSelection() {
        val wallets=listOf(Wallet(1,1,"Main"),Wallet(2,1,"Travel"))
        var selected by mutableStateOf(wallets[1])
        content {TransactionWalletPicker(1,wallets,selected,0.0,{selected=it},{})}
        compose.onNodeWithTag("transaction-wallet-content").assertDoesNotExist()
        compose.onNodeWithTag("transaction-wallet-toggle").performTouchInput {swipeDown()}
        compose.onNode(hasText("Travel") and hasAnyAncestor(hasTestTag("transaction-wallet-content"))).assertExists()
        compose.onNodeWithTag("wallet-deck").performTouchInput {swipeLeft(durationMillis=450)}
        compose.waitUntil(5000) {selected.id==1L}
        compose.onNodeWithTag("transaction-wallet-toggle").performClick()
        compose.onNodeWithTag("transaction-wallet-content").assertDoesNotExist()
    }
    @Test fun emptyWalletOffersAddCardAndCategoryChoicesIncludeTheirArtwork() {
        var adding=false;var selected:Category?=null
        val food=Category(1,1,"Food & Dining",icon="restaurant")
        content {
            TransactionWalletPicker(1,emptyList(),null,0.0,{}, {adding=true})
            TransactionCategoryPicker(listOf(food),selected) {selected=it}
        }
        compose.onNodeWithTag("empty-wallet-card").performClick()
        compose.runOnIdle {assertTrue(adding)}
        compose.onNodeWithTag("transaction-category-toggle").performClick()
        compose.onNodeWithTag("category-glyph-restaurant",useUnmergedTree=true).assertIsDisplayed()
        compose.onNodeWithTag("transaction-category-1").performClick()
        compose.runOnIdle {assertEquals(food,selected)}
    }
    @Test fun retryImmediatelyReplacesTheConnectionErrorWithAFullSkeleton() {
        val state=RemoteContentState()
        runBlocking {state.load(fetch={error("offline")},publish={_:Nothing->})}
        content {RemoteContent(state,onBack={}) {androidx.compose.material3.Text("Ready")}}
        compose.waitUntil(5000) {state.phase==RemoteContentPhase.LOADING}
        compose.onNodeWithContentDescription("Loading the latest content").assertExists()
        compose.onNodeWithText("Check your connection and try again.").assertDoesNotExist()
        compose.onNodeWithContentDescription("Back").assertDoesNotExist()
    }
    @Test fun budgetSectionStartsCollapsedAndCanBePulledOpen() {
        content {ExpandableSection("Expense budgets","expense-budgets") {androidx.compose.material3.Text("Today budget")}}
        compose.onNodeWithText("Today budget").assertDoesNotExist()
        compose.onNodeWithTag("expense-budgets-toggle").performTouchInput {swipeDown()}
        compose.onNodeWithText("Today budget").assertIsDisplayed()
        compose.onNodeWithTag("expense-budgets-toggle").performTouchInput {swipeUp()}
        compose.onNodeWithText("Today budget").assertDoesNotExist()
    }
}
