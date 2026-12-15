package com.example.myexpenseapp.ui.screens

import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.espresso.Espresso
import com.example.myexpenseapp.data.chat.LiveChatSnapshot
import com.example.myexpenseapp.data.entity.AppUser
import com.example.myexpenseapp.data.entity.Group
import com.example.myexpenseapp.ui.components.AppFeedbackProvider
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme
import org.junit.*
import org.junit.Assert.*

class SecondaryNavigationRegressionTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val owner=AppUser(887701,"owner@test.invalid","","Alice")
    private val friend=AppUser(887702,"friend@test.invalid","","Mei")
    private val group=Group(887703,"Weekend",owner.id)

    @Before fun setup() {compose.runOnUiThread {
        prepareEnglishUiTest(compose.activity)
        compose.activity.enableEdgeToEdge()
        compose.activity.window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        compose.activity.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }}
    @After fun restore() {compose.runOnUiThread {restoreUiTestLanguage(compose.activity)}}

    private fun content(large: Boolean=false,body: @Composable ()->Unit) {
        compose.setContent {MyExpenseAppTheme {AppFeedbackProvider {
            val density=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density,if(large)1.6f else 1f)) {
                Box(Modifier.width(320.dp).fillMaxHeight().testTag("navigation-fixture")) {body()}
            }
        }}}
    }
    private fun back()=compose.runOnUiThread {compose.activity.onBackPressedDispatcher.onBackPressed()}

    @Test fun friendChatOwnsTheBottomAreaAndReturningRestoresTheSelectedMainTab() {
        var chatting by mutableStateOf(false)
        var selected by mutableIntStateOf(1)
        var sent=""
        content {MainNavigationFrame(true,selected,{selected=it},{},{},{},pageSwipesEnabled=true) {
            if(chatting)ChatConversationContent(owner,friend,LiveChatSnapshot(),onBack={chatting=false},
                onSend={text,clear->sent=text;clear()})
            else Button(onClick={chatting=true},modifier=Modifier.testTag("open-chat")) {Text("Open chat")}
        }}
        compose.onNodeWithTag("bottom-tab-1").assertIsSelected()
        compose.onNodeWithTag("open-chat").performClick()
        compose.onNodeWithTag("bottom-navigation").assertDoesNotExist()
        compose.onNodeWithTag("chat-input").assertIsDisplayed().performTextInput("Hello Mei")
        compose.onNodeWithTag("send-message").assertIsDisplayed().performClick()
        compose.runOnIdle {assertEquals("Hello Mei",sent)}
        compose.onNodeWithTag("chat-messages").performTouchInput {swipeLeft(durationMillis=350)}
        compose.runOnIdle {assertEquals(1,selected)}
        back()
        compose.onNodeWithTag("bottom-navigation").assertIsDisplayed()
        compose.onNodeWithTag("bottom-tab-1").assertIsSelected()
    }

    @Test fun chatComposerStaysAboveTheKeyboardAtLargeTextWithoutShowingTheMainBar() {
        var chatting by mutableStateOf(true)
        var imeBottom=0
        content(large=true) {
            val keyboard=WindowInsets.ime.getBottom(LocalDensity.current)
            SideEffect {imeBottom=keyboard}
            MainNavigationFrame(true,1,{},{},{},{},pageSwipesEnabled=true) {
                if(chatting)ChatConversationContent(owner,friend,LiveChatSnapshot(),onBack={chatting=false})
                else Text("Groups root")
            }
        }
        compose.onNodeWithTag("chat-input").performClick().performTextInput("Large-text draft")
        compose.waitUntil(7000) {imeBottom>0}
        compose.onNodeWithTag("bottom-navigation").assertDoesNotExist()
        val root=compose.onNodeWithTag("navigation-fixture").fetchSemanticsNode().boundsInRoot
        for(tag in listOf("chat-input","send-message")) {
            val control=compose.onNodeWithTag(tag).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            assertTrue(tag+" must remain above the keyboard",control.bottom<=root.bottom-imeBottom+2f)
        }
        Espresso.pressBack()
        compose.waitUntil(7000) {imeBottom==0}
        compose.onNodeWithTag("chat-input").assertTextContains("Large-text draft")
        compose.onNodeWithTag("bottom-navigation").assertDoesNotExist()
        back()
        compose.onNodeWithTag("bottom-navigation").assertIsDisplayed()
    }

    @Test fun friendAndGroupCreationPagesHideNavigationAndKeepBackNavigationWorking() {
        var page by mutableIntStateOf(0)
        content {MainNavigationFrame(true,1,{},{},{},{},pageSwipesEnabled=true) {
            when(page) {
                1->AddFriendScreen(false,{page=0},{},{},{},search={emptyList()})
                2->CreateGroupScreen(listOf(friend),false,{page=0},{_,_,_->})
                else->Column {
                    Button(onClick={page=1},modifier=Modifier.testTag("open-friend-form")) {Text("Find friend")}
                    Button(onClick={page=2},modifier=Modifier.testTag("open-group-form")) {Text("Create group")}
                }
            }
        }}
        for(tag in listOf("open-friend-form","open-group-form")) {
            compose.onNodeWithTag("bottom-navigation").assertIsDisplayed()
            compose.onNodeWithTag(tag).performClick()
            compose.onNodeWithTag("bottom-navigation").assertDoesNotExist()
            back()
            compose.runOnIdle {assertEquals(0,page)}
            compose.onNodeWithTag("bottom-tab-1").assertIsSelected()
        }
    }

    @Test fun everyGroupDetailTabIncludingEmbeddedChatStaysOutsideTheMainNavigation() {
        var inGroup by mutableStateOf(false)
        content {MainNavigationFrame(true,1,{},{},{},{},pageSwipesEnabled=true) {
            if(inGroup)GroupDetailsContent(owner,group,listOf(owner,friend),listOf(friend),onBack={inGroup=false})
            else Button(onClick={inGroup=true},modifier=Modifier.testTag("open-group")) {Text("Open group")}
        }}
        compose.onNodeWithTag("open-group").performClick()
        for(tab in 0..2) {
            compose.onNodeWithTag("group-tab-"+tab).performClick()
            compose.onNodeWithTag("bottom-navigation").assertDoesNotExist()
        }
        compose.onNodeWithTag("chat-input").assertIsDisplayed()
        compose.onNodeWithTag("send-message").assertIsDisplayed()
        back()
        compose.onNodeWithTag("bottom-navigation").assertIsDisplayed()
        compose.onNodeWithTag("bottom-tab-1").assertIsSelected()
    }
}
