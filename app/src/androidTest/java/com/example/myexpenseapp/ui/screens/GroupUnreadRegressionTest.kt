package com.example.myexpenseapp.ui.screens

import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.myexpenseapp.data.chat.ChatPage
import com.example.myexpenseapp.data.chat.ChatWireEvent
import com.example.myexpenseapp.data.chat.LiveChatStore
import com.example.myexpenseapp.data.entity.AppUser
import com.example.myexpenseapp.data.entity.Group
import com.example.myexpenseapp.data.entity.GroupExpense
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.preferences.GroupActivityReadState
import com.example.myexpenseapp.ui.components.AppFeedbackProvider
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GroupUnreadRegressionTest {
    @org.junit.After fun restoreUiTestSettings() {
        compose.runOnUiThread { restoreUiTestLanguage(compose.activity) }
    }

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val owner = AppUser(101, "owner@test.invalid", "", "Owner")
    private val friend = AppUser(202, "friend@test.invalid", "", "Mei")
    private val group = Group(10, "Weekend", owner.id)
    private val quiet = Group(20, "Quiet group", owner.id)
    private val bill = GroupExpense(901, group.id, friend.id, 12.0, "Dinner", date = 1)

    @Before fun prepare() {
        AppSettings.init(compose.activity)
        compose.runOnUiThread {
            prepareEnglishUiTest(compose.activity)
            compose.activity.enableEdgeToEdge()
            compose.activity.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    @Test fun groupRowsShowOneDotForChatOrBillsAndKeepFriendRequestsSeparate() {
        var chats by mutableStateOf(mapOf(-group.id to 2, quiet.id to 3))
        var bills by mutableStateOf(emptySet<Long>())
        compose.setContent { MyExpenseAppTheme(darkTheme = true) { AppFeedbackProvider {
            SocialGroupsContent(owner, listOf(group, quiet), mapOf(group.id to listOf(owner, friend)),
                listOf(friend), unreadChats = chats, unreadBillGroups = bills, unreadNotifications = 1)
        } } }
        compose.onNodeWithTag("group-unread-10", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithTag("group-unread-20", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag("social-request-dot").assertIsDisplayed()
        compose.runOnIdle { bills = setOf(group.id) }
        compose.onAllNodesWithTag("group-unread-10", useUnmergedTree = true).assertCountEquals(1)
        compose.runOnIdle { chats = emptyMap() }
        compose.onNodeWithTag("group-unread-10", useUnmergedTree = true).assertIsDisplayed()
        compose.runOnIdle { bills = emptySet() }
        compose.onNodeWithTag("group-unread-10", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithTag("social-request-dot").assertIsDisplayed()
    }

    @Test fun onlyOpeningSharedBillsClearsTheBillDotAndUnreadChatKeepsTheGroupDot() {
        var selected by mutableStateOf(false)
        var unreadBills by mutableStateOf(true)
        var chats by mutableStateOf(mapOf(-group.id to 1))
        var bills by mutableStateOf(listOf(bill))
        var views = 0
        compose.setContent { MyExpenseAppTheme(darkTheme = true) { AppFeedbackProvider {
            Box(Modifier.fillMaxSize()) {
                if (!selected) SocialGroupsContent(owner, listOf(group), mapOf(group.id to listOf(owner, friend)),
                    listOf(friend), unreadChats = chats,
                    unreadBillGroups = if (unreadBills) setOf(group.id) else emptySet(),
                    onOpenGroup = { selected = true })
                else GroupDetailsContent(owner, group, listOf(owner, friend), listOf(friend), expenses = bills,
                    unreadBills = unreadBills, onBack = { selected = false }, onBillsViewed = {
                        views++
                        unreadBills = false
                    })
            }
        } } }
        compose.onNodeWithTag("group-10").performClick()
        compose.onNodeWithTag("group-tab-unread-1", useUnmergedTree = true).assertIsDisplayed()
        compose.runOnIdle { assertEquals(0, views) }
        compose.onNodeWithTag("group-tab-1").performClick()
        compose.onNodeWithTag("group-tab-unread-1", useUnmergedTree = true).assertDoesNotExist()
        compose.runOnIdle { assertEquals(1, views); selected = false }
        compose.onNodeWithTag("group-unread-10", useUnmergedTree = true).assertIsDisplayed()
        compose.runOnIdle { chats = emptyMap() }
        compose.onNodeWithTag("group-unread-10", useUnmergedTree = true).assertDoesNotExist()
        compose.runOnIdle {
            bills = bills + bill.copy(id = 902, description = "Taxi")
            unreadBills = true
        }
        compose.onNodeWithTag("group-unread-10", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithTag("group-10").performClick()
        compose.onNodeWithTag("group-tab-unread-1", useUnmergedTree = true).assertIsDisplayed()
        compose.runOnIdle { assertEquals(1, views) }
        compose.onNodeWithTag("group-tab-1").performClick()
        compose.onNodeWithTag("group-tab-unread-1", useUnmergedTree = true).assertDoesNotExist()
        compose.runOnIdle { assertEquals(2, views) }
    }

    @Test fun readMarkersSurviveReopeningAndStaySeparateForAccountsGroupsAndNewBackdatedBills() {
        val context = compose.activity
        val firstId = 992211001L
        val secondId = 992211002L
        context.deleteSharedPreferences("group_activity_$firstId")
        context.deleteSharedPreferences("group_activity_$secondId")
        try {
            val first = GroupActivityReadState(context, firstId)
            assertFalse(first.hasUnreadBills(group.id, listOf(bill.copy(paidBy = firstId))))
            assertTrue(first.hasUnreadBills(group.id, listOf(bill)))
            first.markBillsRead(group.id, listOf(bill))
            val restored = GroupActivityReadState(context, firstId)
            assertFalse(restored.hasUnreadBills(group.id, listOf(bill)))
            assertTrue(restored.hasUnreadBills(group.id, listOf(bill, bill.copy(id = 902, date = 0))))
            assertTrue(restored.hasUnreadBills(quiet.id, listOf(bill.copy(groupId = quiet.id))))
            val otherAccount = GroupActivityReadState(context, secondId)
            assertTrue(otherAccount.hasUnreadBills(group.id, listOf(bill)))

            val oldMessage = ChatWireEvent("message", "11111111-1111-4111-8111-111111111111", friend.id, "Hello", 1, 1)
            val store = LiveChatStore(firstId, first)
            store.applyPage(-group.id, ChatPage(listOf(oldMessage), 1, false))
            assertEquals(1, store.state.value.unread[-group.id])
            store.reading(-group.id)
            restored.markRead(group.id, 0)
            assertEquals(1L, restored.readRevision(group.id))
            assertEquals(0L, otherAccount.readRevision(group.id))
            val reopened = LiveChatStore(firstId, restored)
            reopened.applyPage(-group.id, ChatPage(listOf(oldMessage), 1, false))
            assertNull(reopened.state.value.unread[-group.id])
            reopened.applyPage(-group.id, ChatPage(listOf(oldMessage.copy(
                id = "22222222-2222-4222-8222-222222222222", revision = 2)), 2, false))
            assertEquals(1, reopened.state.value.unread[-group.id])
        } finally {
            context.deleteSharedPreferences("group_activity_$firstId")
            context.deleteSharedPreferences("group_activity_$secondId")
        }
    }
}
