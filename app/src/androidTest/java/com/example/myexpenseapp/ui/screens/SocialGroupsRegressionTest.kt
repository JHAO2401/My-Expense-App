package com.example.myexpenseapp.ui.screens

import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.*
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.preferences.AppearanceStyle
import androidx.compose.ui.test.*
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.myexpenseapp.data.chat.*
import com.example.myexpenseapp.data.entity.*
import com.example.myexpenseapp.ui.components.AppFeedbackProvider
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SocialGroupsRegressionTest {
    @org.junit.After fun restoreUiTestSettings() {
        compose.runOnUiThread { restoreUiTestLanguage(compose.activity) }
    }

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val owner = AppUser(101, "owner@test.invalid", "", "Owner")
    private val friend = AppUser(202, "mei@test.invalid", "", "Mei")
    private val other = AppUser(303, "kumar@test.invalid", "", "Kumar")
    private val group = Group(10, "Weekend", owner.id)

    @Before fun keepScreenAwake() {
        compose.runOnUiThread {
            prepareEnglishUiTest(compose.activity)
            // Match MainActivity: edge-to-edge plus adjustResize, instead of the test host's default adjustPan.
            compose.activity.enableEdgeToEdge()
            compose.activity.window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
            compose.activity.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    @Test fun searchesGroupsAndFriendsWithoutTheTwoOldQrButtons() {
        var opened: Long? = null
        var requestsOpened = false
        compose.setContent { MyExpenseAppTheme {
            SocialGroupsContent(owner, listOf(group), mapOf(10L to listOf(owner, friend)),
                listOf(friend, other), onOpenGroup = { opened = it.id }, onNotifications = { requestsOpened = true }, unreadNotifications = 1)
        } }
        compose.onNodeWithContentDescription("Show my QR code").assertDoesNotExist()
        compose.onNodeWithContentDescription("Add friend by scanning QR").assertDoesNotExist()
        compose.onNodeWithContentDescription("Notifications").assertDoesNotExist()
        compose.onNodeWithTag("social-request-dot").assertIsDisplayed()
        compose.onNodeWithContentDescription("Friend requests").performClick()
        compose.runOnIdle { assertTrue(requestsOpened) }
        compose.onNodeWithTag("create-group").assertIsDisplayed()
        compose.onNodeWithTag("friends-tab").performClick()
        compose.onNodeWithTag("add-friend").assertIsDisplayed()
        compose.onNodeWithTag("social-search").performTextReplacement("weekEND")
        compose.onNodeWithTag("group-10").assertExists()
        compose.onNodeWithTag("friend-202").assertDoesNotExist()
        compose.onNodeWithTag("group-avatar-10", useUnmergedTree = true).performClick()
        compose.runOnIdle { assertEquals(10L, opened) }
        compose.onNodeWithTag("social-search").performTextReplacement("KUMAR")
        compose.onNodeWithTag("social-list").performScrollToNode(hasTestTag("friend-303"))
        compose.onNodeWithTag("friend-303").assertIsDisplayed()
        compose.onNodeWithTag("group-10").assertDoesNotExist()
    }

    @Test fun ownerCanRenameFromTheVisibleHeaderAndCancelKeepsTheSavedName() {
        var savedGroup by mutableStateOf(group)
        var editing by mutableStateOf(false)
        val savedNames = mutableListOf<String>()
        compose.setContent { MyExpenseAppTheme(appearance = AppearanceStyle.COCOA) { AppFeedbackProvider {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 1.6f)) {
                Box(Modifier.width(320.dp).fillMaxHeight()) {
                    GroupDetailsContent(owner, savedGroup, listOf(owner, friend), listOf(friend),
                        onEdit = { editing = true })
                    if (editing) GroupFormDialog(group = savedGroup, busy = false,
                        onClose = { editing = false }, onSave = { name, invited ->
                            assertTrue(invited.isEmpty())
                            savedNames += name
                            savedGroup = savedGroup.copy(name = name)
                            editing = false
                        })
                }
            }
        } } }
        compose.onNodeWithTag("rename-group").assertIsDisplayed().performClick()
        compose.onNodeWithTag("social-dialog-title").assertTextEquals("Rename group")
        compose.onNodeWithTag("group-name").assertTextContains(group.name).performTextReplacement("Draft name")
        compose.onNodeWithTag("social-dialog-cancel").performClick()
        compose.onNodeWithTag("group-name-heading").assertTextEquals(group.name)
        compose.runOnIdle { assertTrue(savedNames.isEmpty()) }
        for (language in listOf("en", "zh")) {
            compose.runOnUiThread { AppSettings.setLanguage(InstrumentationRegistry.getInstrumentation().context, language) }
            compose.onNodeWithTag("rename-group").performClick()
            compose.onNodeWithTag("social-dialog-title").assertTextEquals(if (language == "en") "Rename group" else "重命名群组")
            compose.onNodeWithTag("group-name").performTextReplacement(" ")
            compose.onNodeWithTag("save-group").performClick()
            compose.onNodeWithText(if (language == "en") "Use 2 to 80 characters for the group name."
                else "群组名称请使用 2 至 80 个字符。").assertIsDisplayed()
            compose.runOnIdle { assertEquals(if (language == "en") 0 else 1, savedNames.size) }
            val renamed = if (language == "en") "Apartment Friends" else "公寓好友"
            compose.onNodeWithTag("group-name").performTextReplacement("  " + renamed + "  ")
            compose.onNodeWithTag("save-group").assertIsDisplayed().performClick()
            compose.onNodeWithTag("group-name").assertDoesNotExist()
            compose.onNodeWithTag("group-name-heading").assertTextEquals(renamed)
            compose.onNodeWithTag("rename-group").assertIsDisplayed()
            compose.runOnIdle { assertEquals(renamed, savedNames.last()) }
        }
    }

    @Test fun renameDialogPreventsAnotherSaveOrDismissWhileBusy() {
        var calls = 0
        var closes = 0
        var busy by mutableStateOf(true)
        compose.setContent { MyExpenseAppTheme { AppFeedbackProvider {
            GroupFormDialog(group = group, busy = busy, onClose = { closes++ }, onSave = { _, _ -> calls++ })
        } } }
        compose.onNodeWithTag("group-name").assertIsNotEnabled()
        compose.onNodeWithTag("save-group").assertIsNotEnabled()
        compose.onNodeWithTag("social-dialog-cancel").assertIsNotEnabled()
        compose.runOnIdle { assertEquals(0, calls); assertEquals(0, closes); busy = false }
        compose.onNodeWithTag("group-name").assertIsEnabled().assertTextContains(group.name)
        compose.onNodeWithTag("social-dialog-cancel").performClick()
        compose.runOnIdle { assertEquals(0, calls); assertEquals(1, closes) }
    }

    @Test fun aMemberCanInviteFriendsButCannotEditOrRemoveMembers() {
        var invited = false
        compose.setContent { MyExpenseAppTheme {
            GroupDetailsContent(friend, group, listOf(owner, friend, other), listOf(other),
                onInvite = { invited = true })
        } }
        compose.onNodeWithTag("edit-group").assertDoesNotExist()
        compose.onNodeWithTag("rename-group").assertDoesNotExist()
        compose.onNodeWithTag("edit-group-photo").assertDoesNotExist()
        compose.onNodeWithTag("delete-group").assertDoesNotExist()
        compose.onNodeWithTag("remove-member-303").assertDoesNotExist()
        compose.onNodeWithTag("invite-friends").performScrollTo().performClick()
        compose.runOnIdle { assertTrue(invited) }
    }

    @Test fun ownerCanEditAndRemoveOthersButCannotRemoveTheOwner() {
        var edited = false
        var removed: Long? = null
        compose.setContent { MyExpenseAppTheme {
            GroupDetailsContent(owner, group, listOf(owner, friend), listOf(friend),
                onEdit = { edited = true }, onRemoveMember = { removed = it.id })
        } }
        compose.onNodeWithTag("rename-group").assertIsDisplayed().performClick()
        compose.runOnIdle { assertTrue(edited); edited = false }
        compose.onNodeWithText("Group details").performTouchInput {longClick()}
        compose.onNodeWithText("Edit group").performClick()
        compose.onNodeWithTag("remove-member-202").performScrollTo().performClick()
        compose.onNodeWithTag("remove-member-101").assertDoesNotExist()
        compose.runOnIdle { assertTrue(edited); assertEquals(202L, removed) }
    }

    @Test fun notificationRequestsOfferAcceptAndDeclineUntilHandled() {
        var notice by mutableStateOf(UserNotification(
            id = 77, userId = friend.id, type = "group_invite",
            title = "Group invitation", message = "Owner invited you to Weekend.",
            actorId = owner.id, groupId = group.id, status = "pending"
        ))
        var accepted: Boolean? = null
        compose.setContent { MyExpenseAppTheme {
            SwipeToDeleteItem(notice.id, onDelete = { fail("A visible notification must not auto-delete") }) { modifier ->
                NotificationCardContent(notice, modifier = modifier, onRespond = {
                    accepted = it
                    notice = notice.copy(status = if (it) "accepted" else "declined")
                })
            }
        } }
        compose.onNodeWithTag("decline-77").assertIsDisplayed()
        compose.onNodeWithTag("accept-77").performClick()
        compose.runOnIdle { assertEquals(true, accepted) }
        compose.onNodeWithTag("accept-77").assertDoesNotExist()
        compose.onNodeWithTag("notification-avatar-77").assertIsDisplayed()
        val card = compose.onNodeWithTag("notification-77").captureToImage().toPixelMap()
        var redPixels = 0
        for (y in 0 until card.height) for (x in 0 until card.width) {
            val p = card[x,y]
            if (p.red > p.green + .12f && p.red > p.blue + .08f) redPixels++
        }
        assertTrue("The swipe-delete red background must stay covered until dragged", redPixels < card.width * card.height * .02f)
        val chip = compose.onNodeWithTag("notification-status-77")
        chip.assertIsDisplayed()
        val pixels = chip.captureToImage().toPixelMap()
        assertTrue((0 until pixels.height).any { y -> (0 until pixels.width).any { x ->
            val p = pixels[x,y]; p.green > p.red + .08f && p.green > .4f
        } })
        assertTrue(chip.getUnclippedBoundsInRoot().top < compose.onNodeWithText(notice.message).getUnclippedBoundsInRoot().top)
    }

    @Test fun expiredInvitationsCannotBeAccepted() {
        compose.setContent { MyExpenseAppTheme {
            NotificationCardContent(UserNotification(78, friend.id, "group_invite",
                actorId = owner.id, groupId = null, status = "pending"))
        } }
        compose.onNodeWithTag("accept-78").assertDoesNotExist()
        compose.onNodeWithText("Dismiss").assertIsDisplayed()
    }

    @Test fun separateCreateAndAddFriendPagesUseNameSearchAndTransientValidation() {
        var create by mutableStateOf(true)
        var searched = ""
        var requested = 0L
        compose.setContent { MyExpenseAppTheme { AppFeedbackProvider {
            if (create) CreateGroupScreen(emptyList(), false, onBack = {}, onCreate = { _, _, _ -> fail("Invalid group must not save") })
            else AddFriendScreen(false, onBack = {}, onScan = {}, onNotifications = {},
                onRequest = { requested = it }, search = { searched = it; listOf(com.example.myexpenseapp.data.repository.SocialPerson(202,"Mei")) })
        } } }
        compose.onNodeWithTag("save-group").performScrollTo().performClick()
        compose.onNodeWithText("Use 2 to 80 characters for the group name.").assertIsDisplayed()
        compose.runOnIdle { create = false }
        compose.onNodeWithTag("friend-name-search").performTextInput("Mei")
        compose.waitUntil(4_000) { searched == "Mei" }
        compose.onNodeWithTag("request-person-202").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(202L, requested) }
        compose.onNodeWithTag("friend-email").assertDoesNotExist()
        compose.onNodeWithTag("group-name").assertDoesNotExist()
    }

    @Test fun unavailableChatKeepsTheDraftAndShowsOneTransientError() {
        compose.setContent { MyExpenseAppTheme { AppFeedbackProvider {
            FriendChatScreen(owner, friend, onBack = {})
        } } }
        compose.onNodeWithTag("chat-input").performTextInput("hello")
        compose.onNodeWithTag("send-message").performClick()
        compose.onNodeWithText("Chat is unavailable. Please reconnect.").assertIsDisplayed()
        compose.onNodeWithTag("chat-input").assertTextContains("hello")
        compose.onAllNodesWithTag("app-feedback").assertCountEquals(1)
    }

    @Test fun chatCanSaveAndDeleteWhileTheRecipientIsOffline() {
        val store = LiveChatStore(owner.id)
        var snapshot by mutableStateOf(store.state.value)
        val messageId = "11111111-1111-4111-8111-111111111111"
        compose.setContent { MyExpenseAppTheme {
            ChatConversationContent(owner, friend, snapshot,
                onSend = { text, clear ->
                    store.applyEvent(friend.id, ChatWireEvent("message",messageId,owner.id,text,1,1))
                    snapshot = store.state.value; clear()
                }, onDelete = { message, everyone, close ->
                    assertTrue(everyone)
                    store.applyEvent(friend.id, ChatWireEvent("delete",message.id,owner.id,revision=2))
                    snapshot = store.state.value; close()
                })
        } }
        compose.onNodeWithContentDescription("Offline").assertExists()
        compose.onNodeWithTag("chat-input").performTextInput("Hello Mei")
        compose.onNodeWithTag("send-message").performClick()
        compose.waitUntil(4_000) {
            runCatching {
                compose.onNodeWithText(friend.name).assertIsDisplayed()
                compose.onNodeWithTag("chat-message-$messageId").assertIsDisplayed()
            }.isSuccess
        }
        assertEquals("", compose.onNodeWithTag("chat-input").fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
        compose.onNodeWithTag("chat-message-$messageId").performTouchInput { longClick() }
        compose.onNodeWithText("This removes the message for everyone in this chat.").assertIsDisplayed()
        compose.onNodeWithTag("confirm-delete-message").assertIsDisplayed().performClick()
        compose.onNodeWithTag("chat-message-$messageId").assertDoesNotExist()
    }

    @Test fun groupHasThreeIndependentTabsAndChatKeepsTheHeaderVisibleWithKeyboard() {
        var addBill = false
        compose.setContent { MyExpenseAppTheme { AppFeedbackProvider {
            GroupDetailsContent(owner, group, listOf(owner, friend), listOf(friend), onCreateBill = { addBill = true })
        } } }
        compose.onNodeWithTag("group-tab-0").assertIsDisplayed()
        compose.onNodeWithTag("group-tab-1").performClick()
        compose.onNodeWithTag("group-add-bill").performClick()
        compose.runOnIdle { assertTrue(addBill) }
        compose.onNodeWithTag("group-tab-2").performClick()
        compose.onNodeWithTag("chat-input").performTextInput("group draft")
        compose.waitUntil(4_000) { runCatching { compose.onNodeWithText("Group details").assertIsDisplayed() }.isSuccess }
        compose.onNodeWithTag("group-tab-0").assertIsDisplayed()
        compose.onNodeWithTag("chat-input").assertIsDisplayed()
    }

    @Test fun invitationCardsSupportSelectionAndKeepActionsOutsideTheScrollingList() {
        var invited = emptySet<Long>()
        val people = listOf(friend) + (1..14).map { AppUser(400L + it, "", "", "Friend $it") }
        compose.setContent { MyExpenseAppTheme { AppFeedbackProvider {
            InviteFriendsDialog(people, false, onClose = {}, onInvite = { invited = it })
        } } }
        compose.onNodeWithTag("send-group-invites").performClick()
        compose.onNodeWithText("Select at least one friend.").assertIsDisplayed()
        compose.onNodeWithTag("invite-friend-202").performClick().assertIsOn()
        compose.onNodeWithTag("send-group-invites").assertIsDisplayed()
        compose.onNodeWithTag("invite-friends-list").performScrollToNode(hasTestTag("invite-friend-414"))
        compose.onNodeWithTag("invite-friend-414").assertIsDisplayed()
        compose.onNodeWithTag("social-dialog-cancel").assertIsDisplayed()
        compose.onNodeWithTag("send-group-invites").performClick()
        compose.runOnIdle { assertEquals(setOf(202L), invited) }
    }

    @Test fun qrFrameIsSquareAndInstructionsAndCancelStayBelowIt() {
        var closed = false
        compose.setContent { MyExpenseAppTheme {
            FriendQrScannerOverlay(true, onBack = { closed = true })
        } }
        val frame = compose.onNodeWithTag("friend-qr-frame").getUnclippedBoundsInRoot()
        val panel = compose.onNodeWithTag("friend-qr-instructions").getUnclippedBoundsInRoot()
        assertEquals(frame.right.value - frame.left.value, frame.bottom.value - frame.top.value, .5f)
        assertTrue("The QR guide must stay above the instruction panel", frame.bottom < panel.top)
        assertEquals((frame.left.value + frame.right.value) / 2f, (panel.left.value + panel.right.value) / 2f, 1f)
        compose.onNodeWithTag("cancel-friend-qr").assertIsDisplayed().performClick()
        compose.runOnIdle { assertTrue(closed) }
    }

    @Test fun longPressShowsLeaveAndRemoveConfirmationsWithoutTriggeringShortTapOrDeletingImmediately() {
        var groupOptions by mutableStateOf(false)
        var friendOptions by mutableStateOf(false)
        var left by mutableStateOf(false)
        var removed by mutableStateOf(false)
        var openedGroups = 0
        var openedChats = 0
        compose.setContent { MyExpenseAppTheme {
            SocialGroupsContent(friend, if (left) emptyList() else listOf(group),
                mapOf(group.id to listOf(owner, friend)), if (removed) emptyList() else listOf(other),
                onOpenGroup = { openedGroups++ }, onChat = { openedChats++ },
                onGroupLongPress = { groupOptions = true }, onFriendLongPress = { friendOptions = true })
            if (groupOptions) LeaveGroupDialog(friend, group, listOf(owner, friend), false,
                onDismiss = { groupOptions = false }, onLeave = { successor, deleteEmpty ->
                    assertNull(successor); assertFalse(deleteEmpty); left = true; groupOptions = false
                })
            if (friendOptions) RemoveFriendDialog(other, false, onDismiss = { friendOptions = false },
                onRemove = { removed = true; friendOptions = false })
        } }
        compose.onNodeWithTag("group-10").performTouchInput { longClick() }
        compose.onNodeWithTag("confirm-leave-group").assertIsDisplayed()
        compose.runOnIdle { assertEquals(0, openedGroups); assertFalse(left) }
        compose.onNodeWithTag("social-dialog-cancel").performClick()
        compose.onNodeWithTag("group-10").performClick()
        compose.runOnIdle { assertEquals(1, openedGroups) }
        compose.onNodeWithTag("group-10").performTouchInput { longClick() }
        compose.onNodeWithTag("confirm-leave-group").performClick()
        compose.onNodeWithTag("group-10").assertDoesNotExist()
        compose.onNodeWithTag("friends-tab").performClick()
        compose.onNodeWithTag("friend-303").performTouchInput { longClick() }
        compose.runOnIdle { assertEquals(0, openedChats); assertFalse(removed) }
        compose.onNodeWithTag("social-dialog-cancel").performClick()
        compose.onNodeWithTag("friend-303").assertIsDisplayed()
        compose.onNodeWithTag("friend-303").performTouchInput { longClick() }
        compose.onNodeWithTag("confirm-remove-friend").performClick()
        compose.onNodeWithTag("friend-303").assertDoesNotExist()
    }

    @Test fun ownerMustChooseASuccessorAndSoloOwnerExplicitlyConfirmsDeletion() {
        var solo by mutableStateOf(false)
        var successor: Long? = null
        var deleteConfirmed = false
        compose.setContent { MyExpenseAppTheme { AppFeedbackProvider {
            LeaveGroupDialog(owner, group, if (solo) listOf(owner) else listOf(owner, friend), false,
                onDismiss = {}, onLeave = { id, deleting -> successor = id; deleteConfirmed = deleting })
        } } }
        compose.onNodeWithTag("confirm-leave-group").performClick()
        compose.onNodeWithText("Select a new owner first.").assertIsDisplayed()
        compose.onNodeWithTag("next-owner-202").performClick().assertIsSelected()
        compose.onNodeWithTag("confirm-leave-group").performClick()
        compose.runOnIdle { assertEquals(202L, successor); assertFalse(deleteConfirmed); solo = true }
        compose.onNodeWithText("Delete & leave?").assertIsDisplayed()
        compose.onNodeWithTag("confirm-leave-group").performClick()
        compose.runOnIdle { assertNull(successor); assertTrue(deleteConfirmed) }
    }

    @Test fun darkPagesKeepTheirTitlesReadable() {
        var page by mutableStateOf(0)
        compose.setContent { MyExpenseAppTheme(darkTheme = true) {
            when (page) {
                0 -> SocialGroupsContent(owner, emptyList(), emptyMap(), emptyList())
                1 -> GroupDetailsContent(owner, group, listOf(owner), emptyList())
                else -> ChatConversationContent(owner, friend, LiveChatSnapshot())
            }
        } }
        fun assertReadable(title: String) {
            val pixels = compose.onNodeWithText(title).captureToImage().toPixelMap()
            var lightPixels = 0
            for (y in 0 until pixels.height) for (x in 0 until pixels.width) {
                val pixel = pixels[x, y]
                if (pixel.red > .7f && pixel.green > .7f && pixel.blue > .7f) lightPixels++
            }
            assertTrue("$title must have visible light text on the dark page", lightPixels > 20)
        }
        assertReadable("Groups")
        assertReadable("Your groups")
        compose.onNodeWithTag("friends-tab").assertIsDisplayed()
        compose.runOnIdle { page = 1 }
        assertReadable("Group details")
        compose.runOnIdle { page = 2 }
        assertReadable(friend.name)
    }

    @Test fun myQrUsesTheCurrentAccountEmail() {
        val bitmap = requireNotNull(createFriendQrBitmap(owner.email, 320))
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        val decoded = MultiFormatReader().decode(BinaryBitmap(HybridBinarizer(
            RGBLuminanceSource(bitmap.width, bitmap.height, pixels)))).text
        assertEquals(owner.email, parseFriendQrEmail(decoded))
        bitmap.recycle()
        compose.setContent { MyExpenseAppTheme { AppFeedbackProvider {
            MyFriendQrDialog(owner, onClose = {})
        } } }
        compose.onNodeWithContentDescription("My friend QR code").assertIsDisplayed()
        compose.onNodeWithText(owner.email).assertIsDisplayed()
    }
}
