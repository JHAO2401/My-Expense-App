package com.example.myexpenseapp.ui.screens

import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.test.espresso.Espresso
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.example.myexpenseapp.data.entity.*
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.preferences.AppearanceStyle
import com.example.myexpenseapp.data.repository.WalletTransferPendingStore
import com.example.myexpenseapp.ui.components.AppFeedbackProvider
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme
import org.junit.*
import org.junit.Assert.*

class WalletTransferRegressionTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val owner=-77401L
    private val cash=Wallet(-77402,owner,"Daily Cash",balance=100.0)
    private val travel=Wallet(-77403,owner,"Travel",balance=20.0,color="#168AAD")
    private val extra=Wallet(-77404,owner,"Reserve",balance=5.0)
    private val cards=listOf(cash,travel,extra,Wallet(-77405,-1,"Foreign",balance=999.0))
    @Before fun setup() {compose.runOnUiThread {
        prepareEnglishUiTest(compose.activity)
        AppSettings.setCurrency(InstrumentationRegistry.getInstrumentation().context,"MYR")
        compose.activity.enableEdgeToEdge()
        compose.activity.window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        compose.activity.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }}
    @After fun restore() {compose.runOnUiThread {restoreUiTestLanguage(compose.activity)}}
    private fun body(style: AppearanceStyle=AppearanceStyle.CREAM,large: Boolean=false,content: @Composable ()->Unit) {
        compose.setContent {MyExpenseAppTheme(appearance=style) {AppFeedbackProvider {
            val density=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density,if(large)1.6f else 1f)) {
                Column(Modifier.width(320.dp).fillMaxHeight().statusBarsPadding().imePadding()
                    .verticalScroll(rememberScrollState()).padding(12.dp)) {content()}
            }
        }}}
    }
    private fun expand()=compose.onNodeWithTag("wallet-transfer-toggle").performTouchInput {swipeDown()}
    @Test fun downwardSwipeRevealsTwoCardsAndArrowAndSelectionsStayDifferent() {
        body(large=true) {WalletTransferSection(owner,cards,cash.id,onAddCard={},onTransfer={})}
        compose.onNodeWithTag("wallet-transfer-content").assertDoesNotExist()
        expand()
        compose.onNodeWithTag("transfer-from").assertIsDisplayed()
        val from=compose.onNodeWithTag("transfer-from").fetchSemanticsNode().boundsInRoot
        val arrow=compose.onNodeWithTag("transfer-swap").fetchSemanticsNode().boundsInRoot
        val to=compose.onNodeWithTag("transfer-to").fetchSemanticsNode().boundsInRoot
        assertTrue(from.right<=arrow.left);assertTrue(arrow.right<=to.left)
        compose.onNodeWithTag("transfer-from").performClick()
        compose.onNodeWithTag("transfer-choice-"+travel.id).assertDoesNotExist()
        compose.onNodeWithTag("transfer-choice--77405").assertDoesNotExist()
        compose.onNodeWithTag("transfer-choice-"+extra.id).performClick()
        compose.onNodeWithTag("transfer-from").assert(hasText("Reserve"))
        compose.onNodeWithTag("transfer-swap").performClick()
        compose.onNodeWithTag("transfer-from").assert(hasText("Travel"))
        compose.onNodeWithTag("transfer-to").assert(hasText("Reserve"))
    }
    @Test fun invalidAmountShowsLocalizedErrorsAndCancelDoesNotTransfer() {
        var calls=0
        body(large=true) {WalletTransferSection(owner,cards,cash.id,onAddCard={},onTransfer={calls++})}
        expand()
        for(language in listOf("en","zh")) {
            compose.runOnUiThread {AppSettings.setLanguage(InstrumentationRegistry.getInstrumentation().context,language)}
            compose.onNodeWithTag("transfer-amount").performScrollTo().performTextReplacement("100.01")
            compose.onNodeWithTag("transfer-review").performScrollTo().performClick()
            compose.onNodeWithTag("transfer-error",useUnmergedTree=true).performScrollTo().assertTextEquals(
                if(language=="en")"Not enough money in the source wallet." else "转出钱包余额不足。")
            compose.onNodeWithTag("transfer-amount").performTextReplacement("1.001")
            compose.onNodeWithTag("transfer-error",useUnmergedTree=true).assertExists()
            compose.runOnIdle {assertEquals(0,calls)}
        }
        compose.runOnUiThread {AppSettings.setLanguage(InstrumentationRegistry.getInstrumentation().context,"en")}
        compose.onNodeWithTag("transfer-amount").performTextReplacement("10")
        compose.onNodeWithTag("transfer-review").performScrollTo().performClick()
        compose.onNodeWithTag("transfer-confirm-amount").assertTextEquals("RM 10.00")
        compose.onNodeWithText("Cancel").performClick()
        compose.runOnIdle {assertEquals(0,calls)}
        compose.onNodeWithTag("transfer-amount").assertTextContains("10")
    }
    @Test fun uncertainNetworkResultRetriesTheSameRequestAndSuccessClearsTheAmount() {
        val attempts=mutableListOf<WalletTransferRequest>()
        body {WalletTransferSection(owner,cards,cash.id,onAddCard={},onTransfer={
            attempts+=it
            if(attempts.size==1)throw java.io.IOException("lost reply")
        })}
        expand()
        compose.onNodeWithTag("transfer-amount").performTextReplacement("12.50")
        compose.onNodeWithTag("transfer-review").performScrollTo().performClick()
        compose.onNodeWithTag("transfer-confirm").performClick()
        compose.waitUntil(5000){attempts.size==1}
        compose.onNodeWithTag("transfer-from").assertIsNotEnabled()
        compose.onNodeWithTag("transfer-amount").assertDoesNotExist()
        compose.onNodeWithTag("transfer-review").performScrollTo().performClick()
        compose.waitUntil(5000){attempts.size==2}
        compose.runOnIdle {assertEquals(attempts[0],attempts[1]);assertEquals(1250L,attempts[0].amountCents)}
        assertEquals("",compose.onNodeWithTag("transfer-amount").fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
    }
    @Test fun aSingleWalletOffersAddCard() {
        var adding=false
        body {WalletTransferSection(owner,listOf(cash),cash.id,onAddCard={adding=true},onTransfer={})}
        expand()
        compose.onNodeWithTag("transfer-review").assertDoesNotExist()
        compose.onNodeWithTag("transfer-add-card").performClick()
        compose.runOnIdle {assertTrue(adding)}
    }
    @Test fun requestJournalSurvivesRecreationAndCannotBeReplacedWhilePending() {
        val context=compose.activity.applicationContext
        val store=WalletTransferPendingStore(context)
        val request=WalletTransferRequest(cash.id,travel.id,1000,"50000000-0000-4000-8000-000000000001")
        store.load(owner)?.let {store.clear(owner,it.requestId)}
        try {
            store.save(owner,request)
            assertEquals(request,WalletTransferPendingStore(context).load(owner))
            assertThrows(IllegalStateException::class.java) {store.save(owner,request.copy(requestId="different"))}
            store.clear(owner,"another-request")
            assertEquals(request,store.load(owner))
            store.clear(owner,request.requestId)
            assertNull(store.load(owner))
        } finally {store.clear(owner,request.requestId)}
    }
    @Test fun restoredPendingRequestKeepsItsOriginalCardsAndAmountAfterCurrencyChanges() {
        val original=WalletTransferRequest(travel.id,cash.id,750,"50000000-0000-4000-8000-000000000002")
        var submitted: WalletTransferRequest?=null
        body {WalletTransferSection(owner,cards,extra.id,initialPending=original,onAddCard={},onTransfer={submitted=it})}
        expand()
        compose.onNodeWithTag("transfer-from").assert(hasText("Travel")).assertIsNotEnabled()
        compose.onNodeWithTag("transfer-to").assert(hasText("Daily Cash")).assertIsNotEnabled()
        compose.onNodeWithTag("transfer-amount").assertDoesNotExist()
        compose.runOnUiThread {AppSettings.setCurrency(InstrumentationRegistry.getInstrumentation().context,"USD")}
        compose.onNodeWithTag("transfer-review").performScrollTo().performClick()
        compose.waitUntil(5000) {submitted!=null}
        compose.runOnIdle {assertEquals(original,submitted)}
        compose.onNodeWithTag("transfer-pending").assertDoesNotExist()
    }
    @Test fun amountStaysAboveTheKeyboardAndCollapsingRestoresMainNavigation() {
        var imeBottom=0
        compose.setContent {MyExpenseAppTheme {AppFeedbackProvider {
            val density=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density,1.6f)) {
                val keyboard=WindowInsets.ime.getBottom(LocalDensity.current)
                SideEffect {imeBottom=keyboard}
                Box(Modifier.width(320.dp).fillMaxHeight().testTag("transfer-root")) {
                    MainNavigationFrame(true,0,{},{},{},{},pageSwipesEnabled=true) {
                        Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()
                            .verticalScroll(rememberScrollState()).padding(12.dp)) {
                            WalletTransferSection(owner,cards,cash.id,onAddCard={},onTransfer={})
                        }
                    }
                }
            }
        }}}
        compose.onNodeWithTag("bottom-navigation").assertIsDisplayed()
        expand()
        compose.onNodeWithTag("transfer-amount").performScrollTo().performClick().performTextInput("10")
        compose.waitUntil(7000) {imeBottom>0}
        compose.onNodeWithTag("bottom-navigation").assertDoesNotExist()
        val root=compose.onNodeWithTag("transfer-root").fetchSemanticsNode().boundsInRoot
        val input=compose.onNodeWithTag("transfer-amount").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue("Amount must remain above the keyboard",input.bottom<=root.bottom-imeBottom+2f)
        compose.onNodeWithTag("transfer-review").performScrollTo().assertIsDisplayed()
        Espresso.pressBack()
        compose.waitUntil(7000) {imeBottom==0}
        compose.onNodeWithTag("wallet-transfer-toggle").performScrollTo().performClick()
        compose.onNodeWithTag("wallet-transfer-content").assertDoesNotExist()
        compose.onNodeWithTag("bottom-navigation").assertIsDisplayed()
    }
    @Test fun transferPanelUsesAllEightThemesWithoutLosingTheDraft() {
        var style by mutableStateOf(AppearanceStyle.CREAM)
        compose.setContent {MyExpenseAppTheme(appearance=style) {AppFeedbackProvider {
            Column(Modifier.width(320.dp).fillMaxHeight().verticalScroll(rememberScrollState())) {
                WalletTransferSection(owner,cards,cash.id,onAddCard={},onTransfer={})
            }
        }}}
        expand()
        compose.onNodeWithTag("transfer-amount").performTextReplacement("5")
        AppearanceStyle.entries.forEach {next->
            compose.runOnIdle {style=next}
            compose.onNodeWithTag("transfer-from").assertExists()
            compose.onNodeWithTag("transfer-to").assertExists()
            compose.onNodeWithTag("transfer-amount").assertTextContains("5")
            compose.onNodeWithTag("transfer-review").performScrollTo().assertIsDisplayed()
        }
    }
}
