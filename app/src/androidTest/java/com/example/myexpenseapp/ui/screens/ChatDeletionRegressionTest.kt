package com.example.myexpenseapp.ui.screens

import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.myexpenseapp.data.chat.*
import com.example.myexpenseapp.data.entity.AppUser
import com.example.myexpenseapp.data.entity.Group
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.repository.ExpenseRepository
import com.example.myexpenseapp.ui.components.AppAlertDialog
import com.example.myexpenseapp.ui.components.AppFeedbackProvider
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ChatDeletionRegressionTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val owner = AppUser(101,"owner@test.invalid","","Owner")
    private val friend = AppUser(202,"friend@test.invalid","","Mei")
    private val group = Group(10,"Weekend",owner.id)
    private val own = ChatMessage("11111111-1111-4111-8111-111111111111",owner.id,"My message",2)
    private val incoming = ChatMessage("22222222-2222-4222-8222-222222222222",friend.id,"Mei's message",1)

    @Before fun prepareWindow() {
        AppSettings.init(compose.activity)
        compose.runOnUiThread {
            compose.activity.enableEdgeToEdge()
            compose.activity.window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
            compose.activity.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
    private fun content(large: Boolean = false, body: @Composable () -> Unit) {
        compose.setContent {
            val current = LocalDensity.current
            val width = LocalConfiguration.current.screenWidthDp
            val density = if(large) Density(current.density * (width / 320f).coerceAtLeast(1f),1.5f) else current
            CompositionLocalProvider(LocalDensity provides density) {
                MyExpenseAppTheme(darkTheme=true) { AppFeedbackProvider { Box(Modifier.fillMaxSize()) { body() } } }
            }
        }
    }
    private fun senderOnlyConversation(embedded: Boolean) {
        val thread = if(embedded) -group.id else friend.id
        val peer = if(embedded) AppUser(thread,"","",group.name) else friend
        var snapshot by mutableStateOf(LiveChatSnapshot(messages=mapOf(thread to listOf(incoming,own))))
        var deletes = 0
        content {
            ChatConversationContent(owner,peer,snapshot,embedded=embedded,members=listOf(owner,friend),
                onDelete={message,everyone,close->
                    assertEquals(owner.id,message.senderId)
                    assertTrue(everyone)
                    deletes++
                    snapshot = snapshot.copy(messages=mapOf(thread to snapshot.messages[thread].orEmpty().filterNot { it.id==message.id }))
                    close()
                })
        }
        val foreign = compose.onNodeWithTag("chat-message-"+incoming.id)
        foreign.assert(SemanticsMatcher("No delete action on another sender's message") { !it.config.contains(SemanticsActions.OnLongClick) })
        foreign.performTouchInput { longClick() }
        compose.onNodeWithTag("confirm-delete-message").assertDoesNotExist()
        foreign.assertIsDisplayed()
        compose.runOnIdle { assertEquals(0,deletes) }
        compose.onNodeWithTag("chat-message-"+own.id).performTouchInput { longClick() }
        compose.onNodeWithTag("confirm-delete-message").assertIsDisplayed().performClick()
        compose.onNodeWithTag("chat-message-"+own.id).assertDoesNotExist()
        foreign.assertIsDisplayed()
        compose.runOnIdle { assertEquals(1,deletes) }
    }
    @Test fun friendChatOnlyOffersDeletionForMessagesISent() = senderOnlyConversation(false)
    @Test fun groupOwnershipDoesNotOfferDeletionForAnotherMembersMessage() = senderOnlyConversation(true)

    private fun inlineHeader(iconTag: String, titleTag: String) {
        val icon = compose.onNodeWithTag(iconTag).assertIsDisplayed().getUnclippedBoundsInRoot()
        val title = compose.onNodeWithTag(titleTag).assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue("Icon must appear beside the title",icon.right <= title.left)
        assertEquals("Icon and title must share the same vertical center",
            (icon.top.value+icon.bottom.value)/2,(title.top.value+title.bottom.value)/2,1.5f)
    }

    @Test fun deleteInviteMembershipAndSplitDialogsKeepTheirIconBesideTheirTitle() {
        var page by mutableIntStateOf(0)
        content {
            when(page) {
                0 -> DeleteChatMessageDialog(own,false,onDismiss={},onDelete={})
                1 -> InviteFriendsDialog(listOf(friend),false,onClose={},onInvite={})
                2 -> LeaveGroupDialog(owner,group,listOf(owner,friend),false,onDismiss={},onLeave={_,_->})
                3 -> RemoveFriendDialog(friend,false,onDismiss={},onRemove={})
                4 -> SplitGroupPickerDialog(listOf(group),mapOf(group.id to listOf(owner,friend)),null,onChoose={},onClose={})
            }
        }
        repeat(5) { index ->
            compose.runOnIdle { page=index }
            compose.waitForIdle()
            inlineHeader("social-dialog-icon","social-dialog-title")
            compose.onNodeWithTag("social-dialog-cancel").assertIsDisplayed()
        }
    }
    @Test fun smallScreenAndLargeFontKeepTheDeleteHeaderAndActionsInsideTheDialog() {
        content(large=true) { DeleteChatMessageDialog(own,false,onDismiss={},onDelete={}) }
        inlineHeader("social-dialog-icon","social-dialog-title")
        compose.onNodeWithTag("confirm-delete-message").assertIsDisplayed()
        compose.onNodeWithTag("social-dialog-cancel").assertIsDisplayed()
        val header=compose.onNodeWithTag("social-dialog-header").getUnclippedBoundsInRoot()
        val title=compose.onNodeWithTag("social-dialog-title").getUnclippedBoundsInRoot()
        assertTrue(title.right<=header.right && title.left>=header.left)
    }
    @Test fun budgetAndBalanceAlertStyleAlsoKeepsIconAndTitleOnOneRow() {
        content(large=true) {
            AppAlertDialog(onDismissRequest={},title={Text("Insufficient balance")},icon={
                Surface(Modifier.size(48.dp),shape=CircleShape,color=MaterialTheme.colorScheme.errorContainer) {
                    Box(contentAlignment=Alignment.Center) { Icon(Icons.Outlined.WarningAmber,null) }
                }
            },text={Text("Choose another wallet before saving this expense.")},
                confirmButton={TextButton(onClick={}) {Text("Done")}})
        }
        inlineHeader("app-dialog-icon","app-dialog-title")
        compose.onNodeWithText("Done").assertIsDisplayed()
    }
    @Test fun coordinatorRejectsForeignMessagesBeforeCallingTheServer() {
        val coordinator=LiveChatCoordinator(owner.id,ExpenseRepository.getInstance(compose.activity))
        assertThrows(IllegalArgumentException::class.java) { runBlocking { coordinator.delete(friend.id,incoming,true) } }
        assertThrows(IllegalArgumentException::class.java) { runBlocking { coordinator.delete(friend.id,own,false) } }
        assertTrue(coordinator.state.value.messages.isEmpty())
    }
}
