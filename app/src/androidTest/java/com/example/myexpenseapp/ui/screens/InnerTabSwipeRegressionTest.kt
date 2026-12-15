package com.example.myexpenseapp.ui.screens

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.entity.AppUser
import com.example.myexpenseapp.data.entity.Group
import com.example.myexpenseapp.ui.components.AppFeedbackProvider
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme
import org.junit.*
import org.junit.Assert.*

class InnerTabSwipeRegressionTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    @Before fun setup() {compose.runOnUiThread {
        prepareEnglishUiTest(compose.activity)
        compose.activity.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }}
    @After fun restore() {compose.runOnUiThread {restoreUiTestLanguage(compose.activity)}}
    private fun content(body: @Composable ()->Unit)=compose.setContent {
        MyExpenseAppTheme(darkTheme=false) {AppFeedbackProvider {body()}}
    }
    @Test fun financeTabsSwipeInOrderAndStopAtBothEnds() {
        var selected by mutableIntStateOf(0)
        var changes=0
        content {Column(Modifier.fillMaxSize()) {
            FinanceManagementTabs(selected) {selected=it}
            FinanceTabContent(selected,{selected=it;changes++},Modifier.weight(1f).fillMaxWidth()) {
                LazyColumn(Modifier.fillMaxSize()) {items(30) {Text("Record "+it,Modifier.height(64.dp))}}
            }
        }}
        val body=compose.onNodeWithTag("finance-tab-content")
        (1..3).forEach {target->
            body.performTouchInput {swipeLeft(startX=width*.85f,endX=width*.15f,durationMillis=400)}
            compose.waitUntil(5000){selected==target};compose.waitForIdle()
            compose.onNodeWithTag("finance-tab-"+target).assertIsSelected()
        }
        body.performTouchInput {swipeLeft(startX=width*.85f,endX=width*.15f,durationMillis=400)}
        compose.runOnIdle {assertEquals(3,selected);assertEquals(3,changes)}
        (2 downTo 0).forEach {target->
            body.performTouchInput {swipeRight(startX=width*.15f,endX=width*.85f,durationMillis=400)}
            compose.waitUntil(5000){selected==target};compose.waitForIdle()
        }
        body.performTouchInput {swipeRight(startX=width*.15f,endX=width*.85f,durationMillis=400)}
        compose.runOnIdle {assertEquals(0,selected);assertEquals(6,changes)}
    }
    @Test fun groupsAndFriendsSwipeLocallyWithoutChangingTheMainPageAtTheirEdges() {
        val owner=AppUser(-889101,"","","Alex")
        val friend=AppUser(-889102,"","","Mei")
        val group=Group(-889103,"Weekend",owner.id)
        var page by mutableIntStateOf(1)
        var outerChanges=0
        content {MainNavigationFrame(true,page,{page=it;outerChanges++},{},{},{},pageSwipesEnabled=true) {
            SocialGroupsContent(owner,listOf(group),mapOf(group.id to listOf(owner,friend)),listOf(friend))
        }}
        val list=compose.onNodeWithTag("social-list")
        fun swipe(forward: Boolean) {
            list.performTouchInput {
                swipe(Offset(width*(if(forward).85f else .15f),height*.7f),
                    Offset(width*(if(forward).15f else .85f),height*.7f),durationMillis=400)
            }
            compose.waitForIdle()
        }
        val tabs=compose.onNodeWithTag("social-tabs")
        val search=compose.onNodeWithTag("social-search")
        val card=compose.onNodeWithTag("group-${group.id}")
        val tabsBefore=tabs.fetchSemanticsNode().boundsInRoot
        val searchBefore=search.fetchSemanticsNode().boundsInRoot
        val cardBefore=card.fetchSemanticsNode().boundsInRoot
        list.performTouchInput {
            down(Offset(width*.8f,height*.7f))
            moveTo(Offset(width*.68f,height*.7f),delayMillis=160)
        }
        compose.waitForIdle()
        assertEquals(tabsBefore,tabs.fetchSemanticsNode().boundsInRoot)
        assertEquals(searchBefore,search.fetchSemanticsNode().boundsInRoot)
        assertTrue("Only the list card should follow the drag",
            card.fetchSemanticsNode().boundsInRoot.left<cardBefore.left-8f)
        list.performTouchInput {up()}
        compose.waitForIdle()
        compose.onNodeWithTag("create-group").assertExists()
        tabs.performTouchInput {
            swipe(Offset(width*.85f,height*.5f),Offset(width*.15f,height*.5f),durationMillis=400)
        }
        compose.waitForIdle()
        compose.onNodeWithTag("add-friend").assertExists()
        compose.onNodeWithText("Mei").assertExists()
        swipe(true)
        compose.onNodeWithTag("add-friend").assertExists()
        compose.runOnIdle {assertEquals(1,page);assertEquals(0,outerChanges)}
        swipe(false)
        compose.onNodeWithTag("create-group").assertExists()
        swipe(false)
        compose.onNodeWithTag("create-group").assertExists()
        compose.runOnIdle {assertEquals(1,page);assertEquals(0,outerChanges)}
        list.performTouchInput {
            swipe(Offset(width*.15f,height*.05f),Offset(width*.85f,height*.05f),durationMillis=400)
        }
        compose.waitUntil(5000){page==0}
        compose.runOnIdle {assertEquals(1,outerChanges)}
    }
    @Test fun recordSwipeRemovalKeepsPriorityOverFinanceTabSwipes() {
        var selected by mutableIntStateOf(0)
        var removals=0
        content {FinanceTabContent(selected,{selected=it},Modifier.fillMaxSize()) {
            RecordActions("Receipt",emptyList(),tag="finance-record",onSwipeDelete={removals++}) {modifier->
                Text("Shop receipt",modifier.fillMaxWidth().height(96.dp))
            }
        }}
        compose.onNodeWithTag("finance-record").performTouchInput {swipeLeft(durationMillis=400)}
        compose.waitUntil(5000){removals==1}
        compose.runOnIdle {assertEquals(0,selected)}
    }
}
