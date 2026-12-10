package com.example.myexpenseapp.ui.screens

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.entity.Wallet
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.ui.components.AppFeedbackProvider
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme
import org.junit.*
import org.junit.Assert.*

class MainPageSwipeRegressionTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    @Before fun setup() {compose.runOnUiThread {
        prepareEnglishUiTest(compose.activity)
        compose.activity.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }}
    @After fun restore() {compose.runOnUiThread {restoreUiTestLanguage(compose.activity)}}
    private fun content(body: @Composable ()->Unit)=compose.setContent {
        MyExpenseAppTheme(darkTheme=false) {AppFeedbackProvider {body()}}
    }
    @Test fun swipingAcrossAllFourPagesStopsAtBothEnds() {
        var selected by mutableIntStateOf(0)
        var calls=0
        content {MainNavigationFrame(true,selected,{selected=it;calls++},{},{},{},pageSwipesEnabled=true) {
            Box(Modifier.fillMaxSize().background(Color.White).testTag("page-body")) {Text("Page "+selected)}
        }}
        val body=compose.onNodeWithTag("page-body")
        fun awaitPage(target: Int) {
            try {compose.waitUntil(5000){selected==target}}
            catch(error: Exception) {throw AssertionError("Expected page $target, got $selected after $calls changes",error)}
            compose.waitForIdle()
        }
        (1..3).forEach {target->
            body.performTouchInput {swipeLeft(startX=width*.85f,endX=width*.15f,durationMillis=400)}
            awaitPage(target)
            compose.onNodeWithTag("bottom-tab-"+target).assertIsSelected()
        }
        body.performTouchInput {swipeLeft(startX=width*.85f,endX=width*.15f,durationMillis=400)}
        compose.runOnIdle {assertEquals(3,selected);assertEquals(3,calls)}
        (2 downTo 0).forEach {target->
            body.performTouchInput {swipeRight(startX=width*.15f,endX=width*.85f,durationMillis=400)}
            awaitPage(target)
        }
        body.performTouchInput {swipeRight(startX=width*.15f,endX=width*.85f,durationMillis=400)}
        compose.runOnIdle {assertEquals(0,selected);assertEquals(6,calls)}
    }
    @Test fun mainPageStaysFullWidthWhileDraggingAndSwitchesWithoutAnEmptyGap() {
        var selected by mutableIntStateOf(0)
        content {MainNavigationFrame(true,selected,{selected=it},{},{},{},pageSwipesEnabled=true) {
            Box(Modifier.fillMaxSize().background(if(selected==0)Color(0xFF201810) else Color(0xFF18372D))
                .testTag("page-body")) {Text(if(selected==0)"Home fixture" else "Groups fixture")}
        }}
        val body=compose.onNodeWithTag("page-body")
        val original=body.fetchSemanticsNode().boundsInRoot
        body.performTouchInput {
            down(androidx.compose.ui.geometry.Offset(width*.85f,height*.4f))
            moveTo(androidx.compose.ui.geometry.Offset(width*.35f,height*.4f),delayMillis=300)
        }
        val held=body.fetchSemanticsNode().boundsInRoot
        assertEquals("The current page must fill the viewport throughout a drag",original.width,held.width,1f)
        assertEquals(original.left,held.left,1f)
        compose.runOnIdle {assertEquals(0,selected)}
        body.performTouchInput {up()}
        compose.onNodeWithText("Groups fixture").assertIsDisplayed()
        val destination=body.fetchSemanticsNode().boundsInRoot
        assertEquals(original.width,destination.width,1f)
        assertEquals(original.left,destination.left,1f)
        compose.runOnIdle {assertEquals(1,selected)}
    }
    @Test fun walletSwipesSelectCardsWithoutChangingThePage() {
        var selected by mutableIntStateOf(0)
        var wallet by mutableStateOf<Long?>(11L)
        val cards=listOf(Wallet(11,-8801,"Everyday"),Wallet(12,-8801,"Travel"))
        content {MainNavigationFrame(true,selected,{selected=it},{},{},{},pageSwipesEnabled=true) {
            Column(Modifier.fillMaxSize().testTag("page-body")) {
                WalletCardCarousel(-8801,cards,wallet,0.0,0.0,0.0,{wallet=it.id},{},{})
                Spacer(Modifier.weight(1f))
            }
        }}
        compose.onNodeWithTag("wallet-deck").performTouchInput {swipeLeft(durationMillis=400)}
        compose.waitUntil(5000){wallet==12L}
        compose.runOnIdle {assertEquals(0,selected)}
        compose.onNodeWithTag("page-body").performTouchInput {
            swipe(start=androidx.compose.ui.geometry.Offset(width*.8f,height*.6f),
                end=androidx.compose.ui.geometry.Offset(width*.2f,height*.6f),durationMillis=400)
        }
        compose.waitUntil(5000){selected==1}
    }
    @Test fun flippingGroupCardsDoesNotChangeThePage() {
        var selected by mutableIntStateOf(1)
        content {MainNavigationFrame(true,selected,{selected=it},{},{},{},pageSwipesEnabled=true) {
            Column(Modifier.fillMaxSize()) {GroupBudgetCard(1,"Weekend",10000,2000,emptyList(),onOpen={})}
        }}
        compose.onNodeWithTag("group-budget-card").performTouchInput {swipeLeft(durationMillis=400)}
        compose.onNodeWithTag("group-budget-card").assert(
            SemanticsMatcher.expectValue(SemanticsProperties.StateDescription,"Group expense chart"))
        compose.runOnIdle {assertEquals(1,selected)}
    }
    @Test fun verticalScrollingAndEditorGesturesDoNotChangePages() {
        var selected by mutableIntStateOf(0)
        var editing by mutableStateOf(false)
        content {MainNavigationFrame(true,selected,{selected=it},{},{},{},pageSwipesEnabled=true) {
            if(editing) {
                HideFloatingNavigation()
                Box(Modifier.fillMaxSize().testTag("editor-body"))
            } else LazyColumn(Modifier.fillMaxSize().testTag("page-list")) {
                items(40) {Text("Row "+it,Modifier.fillMaxWidth().height(64.dp))}
            }
        }}
        val list=compose.onNodeWithTag("page-list")
        list.performTouchInput {swipeUp()}
        assertTrue(list.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value()>0f)
        compose.runOnIdle {assertEquals(0,selected);editing=true}
        compose.onNodeWithTag("bottom-navigation").assertDoesNotExist()
        compose.onNodeWithTag("editor-body").performTouchInput {swipeLeft(durationMillis=400)}
        compose.runOnIdle {assertEquals(0,selected)}
    }
    @Test fun moneySummarySwitchesAndMasksTheSameAmounts() {
        var balance by mutableStateOf(false)
        var hidden by mutableStateOf(false)
        var money by mutableDoubleStateOf(487.90)
        content {ProfileMoneySummary(money,61.20,balance,hidden,{balance=it},{hidden=!hidden})}
        compose.onNodeWithTag("profile-summary-amount",true).assertTextEquals("−"+AppSettings.formatAmount(61.20))
        compose.onNodeWithTag("profile-summary-balance").performClick()
        compose.onNodeWithTag("profile-summary-amount",true).assertTextEquals(AppSettings.formatAmount(487.90))
        compose.onNodeWithTag("profile-summary-balance").performClick()
        compose.runOnIdle {assertTrue(balance);money=-7.70}
        compose.onNodeWithTag("profile-summary-label",true).assertTextEquals("Amount owed")
        compose.onNodeWithTag("profile-summary-visibility").performClick()
        compose.onNodeWithTag("profile-summary-amount",true).assertTextContains("****",substring=true)
        compose.runOnIdle {assertEquals(-7.70,money,0.0)}
    }
}
