package com.example.myexpenseapp.ui.screens

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.myexpenseapp.data.entity.*
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.ui.components.AppFeedbackProvider
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme
import java.io.File
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RecentSplitRegressionTest {
    @org.junit.After fun restoreUiTestSettings() {
        compose.runOnUiThread { restoreUiTestLanguage(compose.activity) }
    }

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    @Before fun setup() {
        AppSettings.init(compose.activity)
        compose.runOnUiThread {
            prepareEnglishUiTest(compose.activity)
            compose.activity.enableEdgeToEdge()
            compose.activity.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
    private fun content(body: @Composable () -> Unit) = compose.setContent {
        MyExpenseAppTheme(darkTheme = true) { AppFeedbackProvider {
            Box(Modifier.width(360.dp).fillMaxHeight().padding(12.dp)) { body() }
        } }
    }
    private fun bill() = SplitBillDocument(
        receipt = ReceiptDraft(merchant = "Shop name", total = "20.00", subtotal = "20.00",
            items = listOf(ReceiptLineItem("Tea","2","20.00")), sourceUrl = "https://example.test/receipt").snapshot(1,null,null),
        people = listOf(SplitPerson("user:1","Host",1), SplitPerson("user:2","Mei",2))
    ).assignUnit(0,"user:1").assignUnit(0,"user:2")

    @Test fun recentPanelCombinesCustomAndGroupWithJoinAndCompletedSwipeRemoval() {
        val pending = SplitSessionListing(1,"custom","Dinner","Host",false,canJoin=true)
        val done = SplitSessionListing(1,"group","Lunch","Host",true,groupId=10,status="saved",
            ownConfirmed=true,allConfirmed=true,canJoin=false)
        var rows by mutableStateOf(listOf(pending,done))
        var opened: SplitSessionKey? = null
        var removed: SplitSessionKey? = null
        content { SplitSessionEntryCards(rows,false,{}, { opened=it }, userId=2,
            onRemove={ key -> removed=key;rows=rows.filterNot {it.key==key} }) }
        compose.onNodeWithTag("recent-split-custom").assertDoesNotExist()
        compose.onNodeWithTag("recent-split-dot",useUnmergedTree=true).assertExists()
        compose.onNodeWithTag("recent-split-toggle").performTouchInput {swipeDown()}
        compose.onNodeWithText("Custom").assertIsDisplayed()
        compose.onNodeWithText("Group").assertIsDisplayed()
        compose.onNodeWithTag("split-complete-group",useUnmergedTree=true).assertIsDisplayed()
        compose.onNodeWithTag("join-split-group").assertDoesNotExist()
        compose.onNodeWithTag("join-split-custom").performClick()
        compose.runOnIdle { assertEquals(pending.key,opened) }
        compose.onRoot().captureToImage().asAndroidBitmap().let { image ->
            File(compose.activity.cacheDir,"recent-split-panel.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG,100,it) }
        }
        compose.onNodeWithTag("recent-split-custom").performTouchInput { swipeLeft() }
        compose.runOnIdle { assertNull(removed) }
        compose.onNodeWithTag("recent-split-group").performTouchInput { swipeLeft() }
        compose.waitUntil(3000) { removed != null }
        compose.runOnIdle { assertEquals(done.key,removed) }
        compose.onNodeWithTag("recent-split-group").assertDoesNotExist()
        compose.onNodeWithTag("recent-split-custom").assertExists()
    }

    @Test fun rejoinCountdownExpiresUntilTheHostCallsAgain() {
        val row=SplitSessionListing(1,"timed","Dinner","Host",true,canJoin=true,rejoinUntil=1800,serverNow=1000,unread=true)
        var opened=false
        var current by mutableStateOf(row)
        content { SplitSessionEntryCards(listOf(current),false,{}, { opened=true },userId=2) }
        compose.onNodeWithTag("recent-split-toggle").performClick()
        compose.onNodeWithTag("rejoin-split-open").performClick()
        compose.waitUntil(3000) {
            runCatching {compose.onNodeWithTag("join-split-timed").assertDoesNotExist()}.isSuccess
        }
        compose.onNodeWithTag("rejoin-countdown-timed",useUnmergedTree=true).assertDoesNotExist()
        compose.onNodeWithTag("expired-split-timed").assertIsDisplayed().assertIsNotEnabled()
        compose.onNodeWithTag("recent-split-dot",useUnmergedTree=true).assertDoesNotExist()
        compose.runOnIdle {assertFalse(opened);current=row.copy(serverNow=2000,rejoinUntil=62000)}
        compose.onNodeWithTag("expired-split-timed").assertDoesNotExist()
        compose.onNodeWithTag("rejoin-countdown-timed",useUnmergedTree=true).assertIsDisplayed()
        compose.onNodeWithTag("join-split-timed").assertIsEnabled().performClick()
        compose.runOnIdle {assertTrue(opened)}
    }

    @Test fun firstJoinCallExpiresWithoutRefreshAndAdmittedParticipantsStayInside() {
        var row by mutableStateOf(SplitSessionListing(1,"first","Dinner","Host",false,groupId=10,canJoin=true,
            rejoinUntil=61000,serverNow=1000,unread=true))
        var joins=0
        content {SplitSessionEntryCards(listOf(row),false,{},{
            joins++
            row=row.copy(joined=true,inside=true,canJoin=false,serverNow=70000,unread=false)
        },userId=2,onView={})}
        compose.onNodeWithTag("recent-split-toggle").performClick()
        compose.onNodeWithTag("rejoin-countdown-first",useUnmergedTree=true).assertExists()
        compose.runOnIdle {row=row.copy(serverNow=2000,rejoinUntil=2500)}
        compose.waitUntil(5000) {
            compose.onAllNodesWithTag("expired-split-first").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("expired-split-first").assertIsNotEnabled()
        compose.onNodeWithTag("join-split-first").assertDoesNotExist()
        compose.onNodeWithTag("recent-split-dot",useUnmergedTree=true).assertDoesNotExist()
        compose.runOnIdle {assertEquals(0,joins);row=row.copy(serverNow=4000,rejoinUntil=64000)}
        compose.onNodeWithTag("expired-split-first").assertDoesNotExist()
        compose.onNodeWithTag("join-split-first").assertIsEnabled().performClick()
        compose.onNodeWithTag("rejoin-split-open").performClick()
        compose.onNodeWithText("In this split").assertIsDisplayed()
        compose.onNodeWithTag("expired-split-first").assertDoesNotExist()
        compose.runOnIdle {assertEquals(1,joins)}
    }

    @Test fun enteringConsumesTheFramedCountdownAndClearsTheRecentDot() {
        var row by mutableStateOf(SplitSessionListing(1,"entry","Dinner","Host",true,canJoin=true,
            rejoinUntil=61000,serverNow=1000,unread=true))
        content {SplitSessionEntryCards(listOf(row),false,{},{
            row=row.copy(inside=true,canJoin=false,rejoinUntil=null,unread=false)
        },userId=2)}
        compose.onNodeWithTag("recent-split-toggle").performTouchInput {swipeDown()}
        compose.onNodeWithTag("rejoin-split-open").performClick()
        val timer=compose.onNodeWithTag("rejoin-countdown-entry",useUnmergedTree=true).getUnclippedBoundsInRoot()
        val rowBounds=compose.onNodeWithTag("recent-split-entry").getUnclippedBoundsInRoot()
        assertTrue(timer.top>=rowBounds.top && timer.bottom<rowBounds.bottom)
        compose.onNodeWithTag("join-split-entry").performClick()
        compose.onNodeWithTag("rejoin-countdown-entry",useUnmergedTree=true).assertDoesNotExist()
        compose.onNodeWithTag("join-split-entry").assertDoesNotExist()
        compose.onNodeWithTag("recent-split-dot",useUnmergedTree=true).assertDoesNotExist()
        compose.onNodeWithText("In this split").assertIsDisplayed()
    }

    @Test fun saveSplitNamesUnpaidPeopleUntilAllConfirm() {
        var document by mutableStateOf(bill().copy(paidPeople=listOf("user:1")))
        var saves=0
        content {SplitBillSummaryDialog(document,1,{},onSave={saves++})}
        compose.onNodeWithTag("save-split-bills").performClick()
        compose.onNodeWithTag("unpaid-person-user:2").assertIsDisplayed()
        compose.onNodeWithTag("unpaid-person-user:1").assertDoesNotExist()
        compose.runOnIdle {assertEquals(0,saves)}
        compose.onNodeWithTag("pending-payments-close").performClick()
        compose.runOnIdle {document=document.copy(paidPeople=listOf("user:1","user:2"))}
        compose.onNodeWithTag("save-split-bills").performClick()
        compose.runOnIdle {assertEquals(1,saves)}
    }

    @Test fun existingGroupCardShowsItsCardFaceAndOnlyMissingCardOffersAdd() {
        var state by mutableStateOf(GroupCardState(10,listOf(MemberGroupCard(1,"Trip group card",budgetCents=50000))))
        content {SplitGroupCardPanel(1,state,false,{},{})}
        compose.onNodeWithTag("split-owned-group-card").assertDoesNotExist()
        compose.onNodeWithTag("split-group-card-toggle").performTouchInput {swipeUp()}
        compose.onNodeWithTag("split-owned-group-card").assertIsDisplayed().assertHasNoClickAction()
        compose.onAllNodesWithText("Add card").assertCountEquals(0)
        compose.runOnIdle {state=state.copy(cards=emptyList())}
        compose.onNodeWithTag("split-owned-group-card").assertDoesNotExist()
        compose.onNodeWithText("Add card").assertIsDisplayed()
    }

    @Test fun viewBillAndFinalConfirmationNeverOfferUndoOrPaymentCards() {
        val doc=bill().copy(paidPeople=listOf("user:1","user:2"))
        var calls=0
        content { SplitBillSummaryDialog(doc,2,{},readOnly=true,finalConfirmation=true,onPayment={_,_->calls++}) }
        compose.onNodeWithTag("saved-payment-status-user:2").assertIsDisplayed()
        compose.onNodeWithTag("confirm-payment-user:2").assertDoesNotExist()
        compose.onNodeWithTag("split-payment-card-panel").assertDoesNotExist()
        compose.onNodeWithContentDescription("Previous person").performClick()
        compose.onNodeWithTag("confirm-payment-user:1").assertDoesNotExist()
        compose.onAllNodesWithText("Undo payment confirmation").assertCountEquals(0)
        compose.runOnIdle { assertEquals(0,calls) }
    }

    @Test fun customHostCanMarkAnUnpaidGuestOnceWhileItsOwnSavedPaymentStaysFinal() {
        var document by mutableStateOf(bill().let { it.copy(people=it.people+SplitPerson("guest:cat","Cat",animal="🐱"),
            paidPeople=listOf("user:1","user:2")) })
        content { SplitBillSummaryDialog(document,1,{},readOnly=true,finalConfirmation=true,allowGuestConfirmation=true,
            onPayment={person,_->document=document.copy(paidPeople=document.paidPeople+person.id)}) }
        compose.onNodeWithTag("confirm-payment-user:1").assertDoesNotExist()
        compose.onNodeWithContentDescription("Next person").performClick()
        compose.onNodeWithContentDescription("Next person").performClick()
        compose.onNodeWithTag("confirm-payment-guest:cat").performScrollTo().assertIsEnabled().performClick()
        compose.onNodeWithTag("saved-payment-status-guest:cat").assertIsDisplayed()
        compose.onNodeWithTag("confirm-payment-guest:cat").assertDoesNotExist()
        compose.onNodeWithTag("split-payment-card-panel").assertDoesNotExist()
    }

    @Test fun admittedParticipantConfirmsWithoutAnInsideTimerWhileFinalPaymentsStayReadOnly() {
        val doc=bill().copy(paidPeople=listOf("user:1"))
        var person: String?=null
        content { SplitBillSummaryDialog(doc,2,{},finalConfirmation=true,serverNow=1000,
            wallets=listOf(Wallet(22,2,"My card",100.0)),selectedWalletId=22,onPayment={p,_->person=p.id}) }
        compose.onNodeWithTag("payment-call-countdown").assertDoesNotExist()
        compose.onNodeWithTag("confirm-payment-user:2").performScrollTo().assertIsEnabled().performClick()
        compose.runOnIdle { assertEquals("user:2",person) }
        compose.onNodeWithContentDescription("Previous person").performClick()
        compose.onNodeWithTag("saved-payment-status-user:1").assertIsDisplayed()
        compose.onNodeWithTag("confirm-payment-user:1").assertDoesNotExist()
    }

    @Test fun groupAndFriendTabsEachShowTheirOwnUnreadDot() {
        content { SocialGroupsContent(AppUser(1,"test@test.invalid","","Host"),emptyList(),emptyMap(),emptyList(),
            groupNotices=true,friendNotices=true) }
        compose.onNodeWithTag("groups-tab-dot",useUnmergedTree=true).assertExists()
        compose.onNodeWithTag("friends-tab-dot",useUnmergedTree=true).assertExists()
    }

    @Test fun homeGroupAndSplitTilesHaveIndependentNotificationDots() {
        content { Row {
            QuickAccessItem("Groups",ExpenseIcon.Groups,androidx.compose.ui.graphics.Color.DarkGray,
                androidx.compose.ui.graphics.Color.Magenta,{},Modifier.weight(1f),true,"home-groups-dot")
            QuickAccessItem("Split Bill",ExpenseIcon.Groups,androidx.compose.ui.graphics.Color.DarkGray,
                androidx.compose.ui.graphics.Color.Cyan,{},Modifier.weight(1f),true,"home-split-dot")
        } }
        compose.onNodeWithTag("home-groups-dot",useUnmergedTree=true).assertExists()
        compose.onNodeWithTag("home-split-dot",useUnmergedTree=true).assertExists()
    }
}
