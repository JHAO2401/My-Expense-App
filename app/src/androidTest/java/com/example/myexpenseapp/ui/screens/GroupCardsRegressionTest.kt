package com.example.myexpenseapp.ui.screens

import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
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
import org.junit.After
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GroupCardsRegressionTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val owner=AppUser(660101,"owner@test.invalid","","Alice")
    private val friend=AppUser(660102,"friend@test.invalid","","Bob")
    private val group=Group(660103,"Holiday",owner.id)
    private val bill=GroupExpense(660104,group.id,owner.id,30.0,"Dinner",date=0)
    private val shares=mapOf(bill.id to listOf(ExpenseShare(bill.id,owner.id,10.0),ExpenseShare(bill.id,friend.id,20.0)))
    private val cards=GroupCardState(group.id,listOf(MemberGroupCard(owner.id,"Alice travel",budgetCents=10000),
        MemberGroupCard(friend.id,"Bob travel",budgetCents=20000)),
        events=listOf(GroupCardEvent("event-1",friend.id,friend.name,"Bob travel","created",0,20000,1000)))
    @Before fun setup() {
        AppSettings.init(compose.activity)
        compose.runOnUiThread {
            // Use test-package preferences so the user's saved language stays untouched.
            AppSettings.setLanguage(InstrumentationRegistry.getInstrumentation().context,"en")
        }
        compose.runOnUiThread {
            compose.activity.enableEdgeToEdge()
            compose.activity.window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
            compose.activity.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
    @After fun restoreLanguage() {
        compose.runOnUiThread {AppSettings.init(compose.activity)}
    }
    private fun content(large: Boolean=false,body: @Composable ()->Unit) {
        compose.setContent {MyExpenseAppTheme(darkTheme=true){AppFeedbackProvider {
            val density=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density,if(large)1.6f else density.fontScale)) {
                Box(Modifier.width(if(large)320.dp else 360.dp).fillMaxHeight()){body()}
            }
        }}}
    }
    @Test fun oneGroupCardFlipsToChartAndOpensAllExpenseDetails() {
        content {GroupDetailsContent(owner,group,listOf(owner,friend),listOf(friend),
            listOf(bill),shares,groupCards=cards)}
        compose.onAllNodesWithTag("group-budget-card").assertCountEquals(1)
        compose.onNodeWithTag("group-card-balance",useUnmergedTree=true).assertTextEquals(groupCardAmount(27000))
        compose.onNodeWithTag("group-budget-card").performTouchInput {click()}
        compose.onNodeWithTag("group-card-details").assertIsDisplayed()
        compose.onNodeWithTag("group-card-settings").assertDoesNotExist()
        compose.onNodeWithTag("group-card-back").performClick()
        compose.onNodeWithTag("group-budget-card").performTouchInput {swipeLeft()}
        compose.onNodeWithTag("group-budget-card").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription,"Group expense chart"))
        compose.onNodeWithTag("group-card-chart",useUnmergedTree=true).assertExists()
        compose.onNodeWithTag("group-budget-card").performClick()
        compose.onNodeWithTag("group-card-details").assertIsDisplayed()
        compose.onNodeWithTag("group-card-detail-tab-3").assertDoesNotExist()
        compose.onNodeWithText("Expense charts").assertDoesNotExist()
        compose.onNodeWithTag("group-card-expense-"+bill.id).performScrollTo().performClick()
        compose.onNodeWithText("Group expense details").assertIsDisplayed()
        compose.onNodeWithText(friend.name).assertExists()
        compose.onNodeWithTag("social-dialog-confirm").performClick()
    }
    @Test fun memberIconCreatesTheOwnCardAndUpdatesTheSharedBudget() {
        var state by mutableStateOf(cards.copy(cards=cards.cards.filter {it.userId!=owner.id}))
        var saved: MemberGroupCard?=null
        content {GroupDetailsContent(owner,group,listOf(owner,friend),listOf(friend),listOf(bill),shares,
            groupCards=state,onSaveGroupCard={card,_->
                saved=card
                state=state.copy(cards=state.cards+card.copy(revision=1))
            })}
        compose.onNodeWithTag("member-group-card-"+owner.id).performScrollTo().performClick()
        compose.onNodeWithText("Add group card").assertExists()
        compose.onNodeWithTag("group-card-name").performScrollTo().performTextReplacement("Alice holiday")
        compose.onNodeWithTag("group-card-budget").performScrollTo().performTextReplacement("100.00")
        compose.onNodeWithTag("save-group-card").assertIsDisplayed().performClick()
        compose.waitUntil(5000){saved!=null}
        compose.runOnIdle {assertEquals(owner.id,saved?.userId);assertEquals("Alice holiday",saved?.name)}
        compose.onNodeWithTag("group-card-details").assertExists()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithTag("group-budget-card").performScrollTo()
        val expected=20000L+groupBudgetCents("100.00",AppSettings.convertToBaseCurrency(1.0))-3000L
        compose.onNodeWithTag("group-card-balance",useUnmergedTree=true).assertTextEquals(groupCardAmount(expected))
    }
    @Test fun evenTheGroupOwnerCannotEditAnotherMembersCard() {
        content {GroupDetailsContent(owner,group,listOf(owner,friend),listOf(friend),listOf(bill),shares,groupCards=cards)}
        compose.onNodeWithTag("member-group-card-"+friend.id).performScrollTo().performClick()
        compose.onNodeWithTag("group-card-settings").assertDoesNotExist()
        compose.onNodeWithTag("group-card-budget").assertDoesNotExist()
        compose.onNodeWithTag("group-card-balance",useUnmergedTree=true).assertTextEquals(groupCardAmount(18000))
        compose.onNodeWithTag("group-card-detail-tab-1").performScrollTo().performClick()
        compose.onNodeWithTag("group-card-expense-"+bill.id).performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("group-card-expense-"+bill.id).assert(hasText(groupCardAmount(2000)))
    }
    @Test fun groupCardActivityIdentifiesTheMemberAndTheirBudgetChange() {
        content {GroupCardsDetailsScreen(owner,group,listOf(owner,friend),listOf(bill),shares,cards,onBack={},onSave={_,_->})}
        compose.onNodeWithTag("group-card-detail-tab-2").performScrollTo().performClick()
        compose.onNodeWithText("Created a group card").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(friend.name).assertExists()
        compose.onNodeWithText(groupCardAmount(0)+" → "+groupCardAmount(20000)).assertExists()
    }
    @Test fun ownSettingsCanChangeBudgetAndDesignWithoutChangingOtherMemberData() {
        var edited: MemberGroupCard?=null
        val report=groupBudgetReport(listOf(owner,friend),listOf(bill),shares,cards)
        content {GroupCardSettingsScreen(owner,group,report.members.first {it.userId==owner.id},onBack={},
            onSave={card,_->edited=card},onSaved={})}
        compose.onNodeWithTag("group-card-budget").performScrollTo().performTextReplacement("150.00")
        compose.onNodeWithTag("group-card-design-Silver").performScrollTo().performClick()
        compose.onNodeWithTag("save-group-card").assertIsDisplayed().performClick()
        compose.waitUntil(5000){edited!=null}
        compose.runOnIdle {
            assertEquals("#68778D",edited?.color)
            assertEquals(groupBudgetCents("150.00",AppSettings.convertToBaseCurrency(1.0)),edited?.budgetCents)
            assertEquals(20000L,cards.cards.single {it.userId==friend.id}.budgetCents)
        }
    }
    @Test fun holdingGroupExpensesPreservesTheMemberListAndAllBalances() {
        var state by mutableStateOf(cards)
        var calls=0
        content {GroupDetailsContent(owner,group,listOf(owner,friend),listOf(friend),listOf(bill),shares,
            groupCards=state,onHideGroupCardRecord={memberId,kind,recordId->
                assertNull(memberId);assertEquals("expense",kind);calls++
                state=state.copy(hiddenViews=state.hiddenViews+("group" to GroupCardHiddenView(expenses=listOf(recordId))))
            })}
        compose.onNodeWithTag("group-budget-card").performTouchInput {click()}
        compose.onNodeWithTag("group-card-detail-tab-1").performScrollTo().performClick()
        compose.onNodeWithTag("group-card-expense-"+bill.id).performScrollTo().performTouchInput {longClick()}
        compose.onNodeWithText("Delete").performClick()
        compose.onNodeWithTag("record-confirm").performClick()
        compose.waitUntil(5000){calls==1}
        compose.onNodeWithTag("group-card-expense-"+bill.id).assertDoesNotExist()
        compose.onNodeWithTag("group-card-back").performClick()
        compose.onNodeWithTag("group-card-balance",useUnmergedTree=true).assertTextEquals(groupCardAmount(27000))
        compose.onNodeWithTag("member-group-card-"+friend.id).performScrollTo().performClick()
        compose.onNodeWithTag("group-card-detail-tab-1").performScrollTo().performClick()
        compose.onNodeWithTag("group-card-expense-"+bill.id).performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("group-card-back").performClick()
        compose.onNodeWithTag("group-budget-card").performScrollTo().performTouchInput {click()}
        compose.onNodeWithTag("group-card-detail-tab-1").performScrollTo().performClick()
        compose.onNodeWithTag("group-card-expense-"+bill.id).assertDoesNotExist()
    }
    @Test fun evenOwnerCannotHoldDeleteAnotherMembersActivity() {
        var state by mutableStateOf(cards)
        var calls=0
        content {GroupDetailsContent(owner,group,listOf(owner,friend),listOf(friend),listOf(bill),shares,
            groupCards=state,onHideGroupCardRecord={memberId,kind,recordId->
                assertEquals(friend.id,memberId);assertEquals("activity",kind);calls++
                state=state.copy(hiddenViews=mapOf(groupCardViewKey(memberId) to GroupCardHiddenView(activity=listOf(recordId))))
            })}
        compose.onNodeWithTag("member-group-card-"+friend.id).performScrollTo().performClick()
        compose.onNodeWithTag("group-card-detail-tab-2").performScrollTo().performClick()
        compose.onNodeWithTag("group-card-activity-event-1").performScrollTo().performTouchInput {longClick()}
        compose.onNodeWithText("Delete").assertDoesNotExist()
        compose.waitForIdle()
        compose.runOnIdle {assertEquals(0,calls)}
        compose.onNodeWithTag("group-card-activity-event-1").assertIsDisplayed()
        compose.onNodeWithTag("group-card-back").performClick()
        compose.onNodeWithTag("group-budget-card").performScrollTo().performTouchInput {click()}
        compose.onNodeWithTag("group-card-detail-tab-2").performScrollTo().performClick()
        compose.onNodeWithTag("group-card-activity-event-1").performScrollTo().assertIsDisplayed()
        compose.runOnIdle {assertEquals(cards.cards,state.cards);assertEquals(cards.events,state.events)}
    }
    @Test fun failedDeleteKeepsTheExpenseAndAllowsRetry() {
        var attempts=0
        content {GroupCardsDetailsScreen(owner,group,listOf(owner,friend),listOf(bill),shares,cards,
            onBack={},onSave={_,_->},initialExpenses=true,onHide={_,_,_->attempts++;error("Offline. Retry.")})}
        val row=compose.onNodeWithTag("group-card-expense-"+bill.id).performScrollTo()
        val original=row.getUnclippedBoundsInRoot().left
        row.performTouchInput {swipeLeft()}
        compose.waitUntil(5000){attempts==1}
        compose.waitForIdle()
        assertEquals(original,row.getUnclippedBoundsInRoot().left)
        row.performTouchInput {swipeLeft()}
        compose.waitUntil(5000){attempts==2}
        row.assertIsDisplayed()
    }

    @Test fun longPressOpensCardDesignButGearOpensPrivacy() {
        content {GroupDetailsContent(owner,group,listOf(owner,friend),listOf(friend),listOf(bill),shares,groupCards=cards)}
        compose.onNodeWithTag("member-group-card-"+owner.id).performScrollTo().performClick()
        compose.onNodeWithTag("group-card-settings").performClick()
        compose.onNodeWithTag("group-card-hide-money").assertIsDisplayed()
        compose.onNodeWithTag("group-card-hide-information").assertIsDisplayed()
        compose.onNodeWithTag("group-card-budget").assertDoesNotExist()
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithTag("member-budget-card").performTouchInput {longClick()}
        compose.onNodeWithTag("group-card-name").assertExists()
        compose.onNodeWithTag("group-card-gallery").performScrollTo().assertIsDisplayed()
    }
    @Test fun privateMemberCardMasksBalanceAndRemovesAllInformationTabsEvenForOwner() {
        val privateCards=cards.copy(cards=cards.cards.map {
            if(it.userId==friend.id)it.copy(hideMoney=true,hideInformation=true) else it
        })
        content {GroupCardsDetailsScreen(owner,group,listOf(owner,friend),listOf(bill),shares,privateCards,
            initialMemberId=friend.id,onBack={},onSave={_,_->})}
        compose.onNodeWithTag("group-card-balance",useUnmergedTree=true).assertTextEquals("****")
        compose.onNodeWithTag("group-card-private").assertExists()
        (0..2).forEach {compose.onNodeWithTag("group-card-detail-tab-"+it).assertDoesNotExist()}
        compose.onNodeWithTag("group-card-expense-"+bill.id).assertDoesNotExist()
        compose.onNodeWithTag("member-budget-card").performTouchInput {swipeLeft()}
        compose.onNodeWithTag("group-card-chart",useUnmergedTree=true).assertDoesNotExist()
    }
    @Test fun overviewStaysSharedWithoutAPrivacyGearWhenAMemberIsPrivate() {
        var viewer by mutableStateOf(owner)
        val privateCards=cards.copy(cards=cards.cards.map {
            if(it.userId==friend.id)it.copy(budgetCents=0,hideMoney=true,hideInformation=true,moneyHidden=true,informationHidden=true) else it
        },overview=MemberGroupCard(owner.id,"Legacy overview",hideMoney=true,hideInformation=true),
            overviewMoneyHidden=true,overviewInformationHidden=true,overviewBudgetCents=30000,overviewExpenseCents=3000)
        content {GroupCardsDetailsScreen(viewer,group,listOf(owner,friend),listOf(bill),shares,privateCards,
            onBack={},onSave={_,_->})}
        for(person in listOf(owner,friend)) {
            compose.runOnIdle {viewer=person}
            compose.onNodeWithTag("group-card-settings").assertDoesNotExist()
            compose.onNodeWithTag("group-card-private").assertDoesNotExist()
            compose.onNodeWithTag("group-card-balance",useUnmergedTree=true).assertTextEquals(groupCardAmount(27000))
            (0..2).forEach {compose.onNodeWithTag("group-card-detail-tab-"+it).assertExists()}
            compose.onNodeWithTag("group-budget-member-"+owner.id).performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("group-budget-member-"+friend.id).performScrollTo().assertIsDisplayed()
        }
    }

    @Test fun ownPrivacyDialogShowsTheCatAndKeepsActionsVisibleAtLargeTextInBothLanguages() {
        var calls=0
        content(large=true) {GroupCardsDetailsScreen(friend,group,listOf(owner,friend),listOf(bill),shares,cards,
            initialMemberId=friend.id,onBack={},onSave={_,_->error("Appearance must not be saved.")},
            onPrivacy={member,money,information,_,_->
                assertEquals(friend.id,member);assertTrue(money);assertTrue(information);calls++
            })}
        for(language in listOf("en","zh")) {
            compose.runOnUiThread {AppSettings.setLanguage(InstrumentationRegistry.getInstrumentation().context,language)}
            compose.onNodeWithTag("group-card-settings").performClick()
            compose.onNodeWithTag("group-card-privacy-dialog").assertExists()
            compose.onNodeWithTag("moo-on-dialog-mascot").assertIsDisplayed()
            compose.onNodeWithTag("group-card-hide-money").performScrollTo().performClick()
            compose.onNodeWithTag("group-card-hide-information").performScrollTo().performClick()
            compose.onNodeWithTag("save-group-card-privacy").assertIsDisplayed().performClick()
            val expected=if(language=="en")1 else 2
            compose.waitUntil(5000){calls==expected}
            compose.onNodeWithTag("group-card-privacy-dialog").assertDoesNotExist()
            compose.onNodeWithTag("group-card-balance",useUnmergedTree=true).assertTextEquals(groupCardAmount(18000))
        }
    }

    @Test fun ownPrivateCardStillShowsFullBalanceAndSavesPrivacyWithoutEditingAppearance() {
        var saved=false
        val state=cards.copy(cards=cards.cards.map {if(it.userId==friend.id)it.copy(hideMoney=true,hideInformation=true) else it})
        content {GroupCardsDetailsScreen(friend,group,listOf(owner,friend),listOf(bill),shares,state,
            initialMemberId=friend.id,onBack={},onSave={_,_->error("Appearance must not be saved.")},
            onPrivacy={member,money,information,_,_->assertEquals(friend.id,member);assertFalse(money);assertTrue(information);saved=true})}
        compose.onNodeWithTag("group-card-balance",useUnmergedTree=true).assertTextEquals(groupCardAmount(18000))
        compose.onNodeWithTag("group-card-detail-tab-0").assertExists()
        compose.onNodeWithTag("group-card-settings").performClick()
        compose.onNodeWithTag("group-card-hide-money").performClick()
        compose.onNodeWithTag("save-group-card-privacy").performClick()
        compose.waitUntil(5000){saved}
    }
    @Test fun memberCannotSwipeOverviewButCanSwipeOwnActivity() {
        var calls=0
        content {GroupCardsDetailsScreen(friend,group,listOf(owner,friend),listOf(bill),shares,cards,
            onBack={},onSave={_,_->},initialExpenses=true,onHide={member,kind,_->assertEquals(friend.id,member);assertEquals("activity",kind);calls++})}
        compose.onNodeWithTag("group-card-expense-"+bill.id).performScrollTo().performTouchInput {longClick()}
        compose.onNodeWithText("Delete").assertDoesNotExist()
        compose.runOnIdle {assertEquals(0,calls)}
        compose.onNodeWithTag("group-card-detail-tab-0").performScrollTo().performClick()
        compose.onNodeWithTag("group-budget-member-"+friend.id).performScrollTo().performClick()
        compose.onNodeWithTag("group-card-detail-tab-2").performScrollTo().performClick()
        compose.onNodeWithTag("group-card-activity-event-1").performScrollTo().performTouchInput {longClick()}
        compose.onNodeWithText("Delete").performClick()
        compose.onNodeWithTag("record-confirm").performClick()
        compose.waitUntil(5000){calls==1}
    }
    @Test fun overviewLongPressHidesFloatingNavigationAndKeepsSaveVisible() {
        var state by mutableStateOf(cards)
        var saved: MemberGroupCard?=null
        var inGroup by mutableStateOf(true)
        content {MainNavigationFrame(true,1,{},{},{},{}) {
            if(inGroup)GroupDetailsContent(owner,group,listOf(owner,friend),listOf(friend),listOf(bill),shares,
                onBack={inGroup=false},groupCards=state,onSaveGroupOverview={card,_->
                    saved=card;state=state.copy(overview=card.copy(revision=1))
                })
            else androidx.compose.material3.Text("Groups root")
        }}
        compose.onNodeWithTag("bottom-navigation").assertDoesNotExist()
        compose.onNodeWithTag("group-budget-card").performTouchInput {longClick()}
        compose.onNodeWithTag("bottom-navigation").assertDoesNotExist()
        compose.onNodeWithTag("group-card-name").performScrollTo().performTextReplacement("Holiday overview")
        compose.onNodeWithTag("group-card-budget").assertDoesNotExist()
        compose.onNodeWithTag("save-group-card").assertIsDisplayed().performClick()
        compose.waitUntil(5000){saved!=null}
        compose.runOnIdle {assertEquals("Holiday overview",saved?.name)}
        compose.onNodeWithTag("group-card-details").assertIsDisplayed()
        compose.onNodeWithTag("bottom-navigation").assertDoesNotExist()
        compose.onNodeWithTag("group-card-back").performClick()
        compose.onNodeWithTag("group-details").assertIsDisplayed()
        compose.onNodeWithTag("bottom-navigation").assertDoesNotExist()
        compose.runOnUiThread {compose.activity.onBackPressedDispatcher.onBackPressed()}
        compose.onNodeWithTag("bottom-navigation").assertIsDisplayed()
    }

    @Test fun memberEditorRestoresNavigationOnlyAfterReturningToTheGroupsRoot() {
        var saved: MemberGroupCard?=null
        var state by mutableStateOf(cards)
        var inGroup by mutableStateOf(true)
        content(large=true) {MainNavigationFrame(true,1,{},{},{},{}) {
            if(inGroup)GroupDetailsContent(owner,group,listOf(owner,friend),listOf(friend),listOf(bill),shares,
                onBack={inGroup=false},groupCards=state,onSaveGroupCard={card,_->
                    saved=card;state=state.copy(cards=state.cards.map {if(it.userId==card.userId)card else it})
                })
            else androidx.compose.material3.Text("Groups root")
        }}
        compose.onNodeWithTag("member-group-card-"+owner.id).performScrollTo().performTouchInput {longClick()}
        compose.onNodeWithTag("bottom-navigation").assertDoesNotExist()
        compose.onNodeWithTag("group-card-name").performScrollTo().performTextReplacement("My holiday")
        compose.onNodeWithTag("save-group-card").assertIsDisplayed().performClick()
        compose.waitUntil(5000){saved!=null}
        compose.runOnIdle {assertEquals("My holiday",saved?.name);assertEquals(owner.id,saved?.userId)}
        compose.onNodeWithTag("bottom-navigation").assertDoesNotExist()
        compose.onNodeWithTag("member-budget-card").performTouchInput {longClick()}
        compose.onNodeWithTag("bottom-navigation").assertDoesNotExist()
        compose.onNodeWithTag("group-card-settings-back").performClick()
        compose.onNodeWithTag("group-card-details").assertIsDisplayed()
        compose.onNodeWithTag("bottom-navigation").assertDoesNotExist()
        compose.onNodeWithTag("group-card-back").performClick()
        compose.onNodeWithTag("group-details").assertIsDisplayed()
        compose.runOnUiThread {compose.activity.onBackPressedDispatcher.onBackPressed()}
        compose.onNodeWithTag("bottom-navigation").assertIsDisplayed()
    }

    @Test fun pendingOverviewShowsNoInventedCardThenRevealsTheSavedDesign() {
        var loading by mutableStateOf(true)
        var state by mutableStateOf(GroupCardState(group.id))
        content {GroupDetailsContent(owner,group,listOf(owner,friend),listOf(friend),listOf(bill),shares,
            groupCards=state,groupCardsLoading=loading)}
        val pending=compose.onNodeWithTag("group-card-loading").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        compose.onNodeWithTag("group-budget-card").assertDoesNotExist()
        compose.onNodeWithText("Loading…").assertDoesNotExist()
        compose.onNodeWithTag("member-group-card-"+owner.id).assertIsNotEnabled()
        compose.runOnIdle {
            state=cards.copy(overview=MemberGroupCard(owner.id,"Saved overview",color="#3D4248"))
            loading=false
        }
        compose.onNodeWithTag("group-card-loading").assertDoesNotExist()
        val card=compose.onNodeWithTag("group-budget-card").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertEquals(pending.top,card.top,1f)
        assertEquals(pending.height,card.height,1f)
        compose.onNodeWithTag("group-card-name-badge",true).onChild().assertTextEquals("Saved overview")
        compose.onNodeWithTag("group-card-balance",true).assertTextEquals(groupCardAmount(27000))
        compose.onNodeWithTag("member-group-card-"+owner.id).assertIsEnabled()
    }

    @Test fun failedOverviewOffersRetryWithoutShowingADefaultCard() {
        var failed by mutableStateOf(true)
        var loading by mutableStateOf(false)
        var state by mutableStateOf(GroupCardState(group.id))
        var retries=0
        content {GroupDetailsContent(owner,group,listOf(owner,friend),listOf(friend),groupCards=state,
            groupCardsLoading=loading,groupCardsFailed=failed,onRetryGroupCards={
                retries++;failed=false;loading=true
            })}
        compose.onNodeWithTag("group-budget-card").assertDoesNotExist()
        compose.onNodeWithTag("group-card-unavailable").assertIsDisplayed()
        compose.onNodeWithTag("retry-group-cards").performClick()
        compose.runOnIdle {assertEquals(1,retries)}
        compose.onNodeWithTag("group-card-loading").assertIsDisplayed()
        compose.onNodeWithTag("retry-group-cards").assertDoesNotExist()
        compose.runOnIdle {state=cards;loading=false}
        compose.onNodeWithTag("group-card-loading").assertDoesNotExist()
        compose.onNodeWithTag("group-budget-card").assertIsDisplayed()
    }

    @Test fun weeklyDonutKeepsMondayThroughSundayVisibleAtLargeText() {
        content(large=true) {GroupBudgetCard(group.id,"Alice · Holiday",10000,680,
            groupWeekChart(listOf(100L,120L,80L,0L,130L,250L,0L)),onOpen={},memberId=owner.id,initiallyFlipped=true)}
        compose.onNodeWithTag("member-week-donut",useUnmergedTree=true).assertIsDisplayed()
        compose.onNodeWithTag("group-chart-total",useUnmergedTree=true).assertTextEquals(groupCardAmount(680))
        listOf("Mon","Tue","Wed","Thu","Fri","Sat","Sun").forEach {
            compose.onNodeWithText(it,useUnmergedTree=true).assertIsDisplayed()
        }
        val labelLayout=mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        compose.onNodeWithText("This week",useUnmergedTree=true)
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) {it(labelLayout)}
        assertFalse("The weekly total label must fit the donut.",labelLayout.single().hasVisualOverflow)
        val card=compose.onNodeWithTag("member-budget-card").fetchSemanticsNode().boundsInRoot
        listOf("Mon","Tue","Wed","Thu","Fri","Sat","Sun").forEach {
            val bounds=compose.onNodeWithText(it,useUnmergedTree=true).fetchSemanticsNode().boundsInRoot
            assertTrue("$it: $bounds must fit inside $card",bounds.left>=card.left && bounds.right<=card.right && bounds.top>=card.top && bounds.bottom<=card.bottom)
        }
    }
    @Test fun smallScreenLargeFontKeepsTheCardAndMemberActionsReachable() {
        content(large=true) {GroupDetailsContent(owner,group,listOf(owner,friend),listOf(friend),listOf(bill),shares,groupCards=cards)}
        compose.onNodeWithTag("group-budget-card").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("group-card-balance",useUnmergedTree=true).assertIsDisplayed()
        compose.onNodeWithTag("member-group-card-"+owner.id).performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("member-group-card-"+friend.id).performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("invite-friends").performScrollTo().assertIsDisplayed()
        val heading=mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        compose.onNodeWithTag("group-members-heading").performScrollTo()
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) {it(heading)}
        assertEquals(1,heading.single().lineCount)
        assertFalse("The members heading must fit without truncation.",heading.single().hasVisualOverflow)
        val shared=mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        compose.onNodeWithText("Shared bills").performSemanticsAction(
            androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) {it(shared)}
        assertFalse("Shared bills must remain readable at large text.",shared.single().hasVisualOverflow)
    }
}
