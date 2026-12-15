package com.example.myexpenseapp.ui.screens

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.myexpenseapp.data.entity.*
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.repository.SplitSaveResult
import com.example.myexpenseapp.ui.components.AppFeedbackProvider
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReceiptSplitRegressionTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val owner = AppUser(991121,"layout@test.invalid","","Owner")
    private val friend = AppUser(991122,"friend@test.invalid","","Mei")
    private val group = Group(991123,"Weekend",owner.id)
    private val wallet = Wallet(991124,owner.id,"Cash",balance=100.0,isDefault=true)
    private val options = SplitBillOptions(listOf(friend),listOf(group),mapOf(group.id to listOf(owner,friend)),listOf(wallet))
    private val invitations = object : com.example.myexpenseapp.data.repository.SplitInvitationService {
        var rows = emptyList<SplitBillInvitation>()
        var sendCount = 0
        val removed = mutableListOf<Long>()
        val reminders = mutableListOf<Pair<Long,Long?>>()
        override suspend fun remind(billId: String, userId: Long, title: String, groupId: Long?) { reminders += userId to groupId }
        override suspend fun invitations(billId: String) = rows
        override suspend fun invite(billId: String, friendId: Long, title: String) {
            sendCount++
            rows = rows.filterNot { it.userId == friendId } + SplitBillInvitation(1,friendId,friend.name,"pending")
        }
        override suspend fun removeInvitation(billId: String, friendId: Long) {
            removed += friendId
            rows = rows.map { if(it.userId==friendId) it.copy(status="cancelled") else it }
        }
        override suspend fun cancelInvitations(billId: String) { rows = rows.map { it.copy(status="cancelled") } }
    }
    private val files = mutableListOf<File>()
    private val draft = ReceiptDraft(merchant="Demo cafe",date="21/11/2026",time="7:30 PM",subtotal="20.00",total="21.00",
        tax="1.00",items=listOf(ReceiptLineItem("Tea","2","20.00")))

    @Before fun prepareWindow() {
        AppSettings.init(compose.activity)
        compose.runOnUiThread {
            compose.activity.enableEdgeToEdge()
            compose.activity.window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
            compose.activity.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
    @After fun cleanup() { files.forEach(File::delete) }
    private fun photo(): File = File.createTempFile("receipt-scan-split-test-", ".jpg",compose.activity.cacheDir).also { file ->
        files += file
        val bitmap = Bitmap.createBitmap(20,30,Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(android.graphics.Color.WHITE)
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG,90,it) }
        bitmap.recycle()
    }
    private fun source(): SplitReceiptSource {
        val source = runBlocking { copySplitReceipt(compose.activity,draft,listOf(ReceiptScanPage(photo())),null) }
        source.photos.mapTo(files,::File)
        return source
    }
    private fun content(large: Boolean = false, block: @Composable () -> Unit) {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density,if(large) 1.5f else density.fontScale)) {
                MyExpenseAppTheme(darkTheme=true) { AppFeedbackProvider {
                    Box(Modifier.width(if(large) 320.dp else 360.dp).fillMaxHeight()) { block() }
                } }
            }
        }
    }
    private fun completed(groupId: Long? = null): SplitBillDocument =
        SplitBillDocument(receipt=draft.snapshot(owner.id,null,null),groupId=groupId,
            people=listOf(SplitPerson("user:"+owner.id,owner.name,owner.id),SplitPerson("user:"+friend.id,friend.name,friend.id)))
            .let { it.addPortion(0,"2",it.people.map(SplitPerson::id)) }

    @Test fun homeEntryOffersScanningAndImportingWithoutCreatingAPlaceholderGroup() {
        content { SplitBillScreen(owner,initialOptions=options,invitationService=invitations) }
        compose.onNodeWithTag("scan-split-receipt").assertIsDisplayed()
        compose.onNodeWithTag("split-mode-custom").assertIsSelected()
        compose.onNodeWithTag("add-split-person-open").assertIsDisplayed()
    }
    @Test fun groupPickerUsesAvatarCardsAndAnExplicitChoiceInsteadOfATinyDropdown() {
        content { SplitBillScreen(owner,initialOptions=options,invitationService=invitations) }
        compose.onNodeWithTag("split-mode-group").performClick()
        compose.onNodeWithText("Choose a group").assertIsDisplayed()
        compose.onNodeWithTag("split-group-"+group.id).assertIsDisplayed().performClick()
        compose.onNodeWithTag("choose-split-group").performClick()
        compose.onNodeWithTag("split-mode-group").assertIsSelected()
        compose.onNodeWithText("Weekend").assertIsDisplayed()
        compose.onNodeWithText("Choose a group").assertDoesNotExist()
    }
    @Test fun guestCanBeLongPressedAndRemovedWithoutCallingAnyFriendApi() {
        val receiptSource=source()
        content { SplitBillScreen(owner,initialReceipt=receiptSource,initialOptions=options,invitationService=invitations) }
        compose.onNodeWithTag("add-split-person-open").performScrollTo().performClick()
        compose.onNodeWithTag("guest-name").performTextReplacement("Teddy")
        compose.onNodeWithTag("add-split-person").performClick()
        compose.onNode(hasText("Teddy") and hasClickAction()).performTouchInput { longClick() }
        compose.onNodeWithTag("remove-split-person").assertIsDisplayed()
        compose.onNodeWithTag("social-dialog-cancel").performClick()
        compose.onNode(hasText("Teddy") and hasClickAction()).assertExists()
        compose.onNode(hasText("Teddy") and hasClickAction()).performTouchInput { longClick() }
        compose.onNodeWithTag("remove-split-person").performClick()
        compose.onNodeWithText("Teddy").assertDoesNotExist()
        compose.runOnIdle { assertTrue(invitations.removed.isEmpty()) }
    }
    @Test fun friendWaitsForAcceptanceThenCanBeLongPressedToReturnItemsToUnassigned() {
        val receiptSource=source()
        content { SplitBillScreen(owner,initialReceipt=receiptSource,initialOptions=options,invitationService=invitations) }
        compose.onNodeWithTag("add-split-person-open").performScrollTo().performClick()
        compose.onNode(hasText("Invite friend") and hasAnyAncestor(isDialog())).performClick()
        compose.onNodeWithTag("invite-bill-friend-"+friend.id).performClick()
        compose.onNodeWithText("Send invitation").assertIsDisplayed()
        compose.onNodeWithTag("add-split-person").performClick()
        compose.onNodeWithTag("pending-split-invite-"+friend.id).assertExists()
        compose.onNodeWithTag("split-person-user:"+friend.id).assertDoesNotExist()
        compose.runOnIdle { assertEquals(1,invitations.sendCount);invitations.rows=invitations.rows.map { it.copy(status="accepted") } }
        compose.waitUntil(8000) { compose.onAllNodesWithTag("split-person-user:"+friend.id).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("pending-split-invite-"+friend.id).assertDoesNotExist()
        compose.onNodeWithTag("split-person-user:"+friend.id).performClick()
        compose.onNodeWithTag("split-editor").performScrollToNode(hasTestTag("split-item-0"))
        compose.onNodeWithTag("split-item-0").performClick()
        compose.onNodeWithTag("split-item-0").performClick()
        compose.onNodeWithContentDescription("Fully assigned").assertExists()
        compose.onNodeWithTag("split-editor").performScrollToNode(hasTestTag("split-person-user:"+friend.id))
        compose.onNodeWithTag("split-person-user:"+friend.id).performTouchInput { longClick() }
        compose.onNodeWithTag("open-remove-split-person").performClick()
        compose.onNodeWithTag("remove-split-person").performClick()
        compose.onNodeWithTag("split-person-user:"+friend.id).assertDoesNotExist()
        compose.onNodeWithTag("split-editor").performScrollToNode(hasTestTag("split-item-0"))
        compose.onNodeWithContentDescription("Needs assignment").assertExists()
        compose.runOnIdle { assertEquals(listOf(friend.id),invitations.removed) }
        compose.onNodeWithTag("add-split-person-open").performScrollTo().performClick()
        compose.onNode(hasText("Invite friend") and hasAnyAncestor(isDialog())).performClick()
        compose.onNodeWithTag("invite-bill-friend-"+friend.id).assertIsDisplayed()
    }
    @Test fun pendingInvitationCanBeCancelledByLongPressingItsCard() {
        invitations.rows=listOf(SplitBillInvitation(1,friend.id,friend.name,"pending"))
        content { SplitBillScreen(owner,initialOptions=options,invitationService=invitations) }
        compose.waitUntil(5000) { compose.onAllNodesWithTag("pending-split-invite-"+friend.id).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("pending-split-invite-"+friend.id).performScrollTo().performTouchInput { longClick() }
        compose.onNodeWithTag("call-split-person").performClick()
        compose.runOnIdle { assertEquals(listOf(friend.id to null),invitations.reminders) }
        compose.onNodeWithTag("pending-split-invite-"+friend.id).performTouchInput { longClick() }
        compose.onNodeWithTag("open-remove-split-person").performClick()
        compose.onNodeWithText("Cancel invitation?").assertIsDisplayed()
        compose.onNodeWithTag("remove-split-person").performClick()
        compose.onNodeWithTag("pending-split-invite-"+friend.id).assertDoesNotExist()
        compose.runOnIdle { assertEquals(listOf(friend.id),invitations.removed) }
    }
    @Test fun billInvitationOffersAcceptAndDeclineAndReadyNotificationOpensItsBill() {
        var accepted:Boolean?=null
        var opened=false
        var ready by mutableStateOf(false)
        content {
            if(!ready) NotificationCardContent(UserNotification(8801,friend.id,"bill_invite",actorId=owner.id,
                billId="10000000-0000-4000-8000-000000000001",status="pending",title="Split bill invitation",message="Owner invited you."),
                onRespond={accepted=it;ready=true})
            else NotificationCardContent(UserNotification(8802,friend.id,"bill_ready",actorId=owner.id,status="info",title="Your split bill is ready"),
                onViewBill={opened=true})
        }
        compose.onNodeWithTag("decline-8801").assertIsDisplayed()
        compose.onNodeWithTag("accept-8801").performClick()
        compose.runOnIdle { assertEquals(true,accepted) }
        compose.onNodeWithTag("notification-8802").performClick()
        compose.runOnIdle { assertTrue(opened) }
    }

    @Test fun backToReceiptKeepsItsPhotoAndAllReviewedFields() {
        val scanPhoto=photo()
        val receiptSource=runBlocking { copySplitReceipt(compose.activity,draft,listOf(ReceiptScanPage(scanPhoto)),null) }
        receiptSource.photos.mapTo(files,::File)
        var receiptVisible by mutableStateOf(false)
        content {
            if(receiptVisible) Text(draft.merchant+" · "+draft.date+" · "+draft.time+" · "+draft.items.first().name)
            else SplitBillScreen(owner,initialReceipt=receiptSource,backToReceipt=true,initialOptions=options,invitationService=invitations,onBack={receiptVisible=true})
        }
        compose.onNodeWithText("Back to receipt").assertIsDisplayed()
        compose.onNodeWithTag("split-back").performClick()
        compose.onNodeWithText("Demo cafe · 21/11/2026 · 7:30 PM · Tea").assertIsDisplayed()
        compose.runOnIdle { assertTrue(scanPhoto.isFile); assertFalse(File(receiptSource.photos.single()).exists()) }
    }
    @Test fun scannerToSplitAndBackRetainsTheActualReviewAndPhoto() {
        val scanPhoto=photo()
        content { ReceiptScannerScreen(user=owner,initialPages=listOf(ReceiptScanPage(scanPhoto)),initialDraft=draft) }
        compose.onNodeWithText("Split bill").performScrollTo().performClick()
        compose.onNodeWithText("Back to receipt").assertIsDisplayed()
        compose.onNodeWithTag("split-back").performClick()
        compose.onNodeWithText("Review receipt").assertIsDisplayed()
        compose.onNodeWithText("Demo cafe").assertExists()
        compose.onNodeWithText("Tea").assertExists()
        compose.runOnIdle { assertTrue(scanPhoto.isFile) }
        compose.onNodeWithText("Split bill").performScrollTo().performClick()
        compose.onNodeWithText("Back to receipt").assertIsDisplayed()
    }
    @Test fun splitCaptureUsesTheReviewedReceiptWithoutAddingItToHistory() {
        val scanPhoto=photo()
        var received:SplitReceiptSource?=null
        val before=runBlocking { LocalReceipts.list(compose.activity,owner.id).map { it.id } }
        content { ReceiptScannerScreen(user=owner,initialPages=listOf(ReceiptScanPage(scanPhoto)),initialDraft=draft,
            splitCaptureOnly=true,onReceiptForSplit={received=it}) }
        compose.onNodeWithText("Save expense").assertDoesNotExist()
        compose.onNodeWithText("Use receipt").performScrollTo().performClick()
        compose.waitUntil(5000) { received != null }
        compose.runOnIdle {
            assertEquals(draft,received?.draft)
            assertTrue(File(checkNotNull(received).photos.single()).isFile)
            checkNotNull(received).photos.mapTo(files,::File)
        }
        assertEquals(before,runBlocking { LocalReceipts.list(compose.activity,owner.id).map { it.id } })
    }
    @Test fun customGuestAllocationsRequireAllQuantitiesThenSaveOneNormalBill() {
        val receiptSource=source()
        var saved: SplitBillDocument?=null
        var savedWallet: Long? = null
        val extraCard = wallet.copy(id=991126,name="Travel",isDefault=false)
        var destination by mutableStateOf(false)
        content {
            if(destination) Text("Normal record saved")
            else SplitBillScreen(owner,initialReceipt=receiptSource,initialOptions=options.copy(wallets=listOf(wallet,extraCard)),invitationService=invitations,
                persist={ document, card, _ -> saved=document;savedWallet=card.id;SplitSaveResult(transactionId=42) },
                onSaved={ assertNull(it);destination=true })
        }
        compose.onNodeWithTag("add-split-person-open").performScrollTo().performClick()
        compose.onNodeWithTag("guest-name").performTextReplacement("Kai")
        compose.onNodeWithTag("guest-animal-1").performScrollTo().performClick()
        compose.onNodeWithTag("add-split-person").performClick()
        compose.onNodeWithTag("split-editor").performScrollToNode(hasTestTag("split-item-0"))
        compose.onNodeWithTag("split-item-0").performClick()
        compose.onNodeWithTag("save-item-assignment").assertDoesNotExist()
        compose.onNodeWithTag("split-wallet").assertDoesNotExist()
        compose.onNodeWithTag("confirm-split").performClick()
        compose.onNodeWithText("Assign all item quantities before confirming.").assertIsDisplayed()
        compose.onNodeWithTag("split-editor").performScrollToNode(hasText("Kai") and hasClickAction())
        compose.onNode(hasText("Kai") and hasClickAction()).performClick()
        compose.onNodeWithTag("split-editor").performScrollToNode(hasTestTag("split-item-0"))
        compose.onNodeWithTag("split-item-0").performClick()
        compose.onNodeWithContentDescription("Fully assigned").assertExists()
        compose.onNodeWithTag("confirm-split").performClick()
        compose.onNodeWithTag("review-split-bills").performClick()
        compose.onNodeWithTag("summary-person-user:"+owner.id).assertIsDisplayed()
        compose.onNodeWithTag("split-payment-card-toggle").performClick()
        compose.onNodeWithTag("wallet-deck").performTouchInput { swipeLeft() }
        compose.onNode(isDialog()).captureToImage().asAndroidBitmap().let { bitmap ->
            File(compose.activity.cacheDir,"split-summary-cards.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }
        }
        compose.onNodeWithTag("split-payment-card-toggle").performClick()
        compose.onNodeWithContentDescription("Next person").performClick()
        compose.onNodeWithTag("split-payment-card-panel").assertDoesNotExist()
        compose.onNode(hasText("Kai") and hasAnyAncestor(isDialog())).assertIsDisplayed()
        val guestBill = SemanticsMatcher("Guest bill") { node ->
            val key = androidx.compose.ui.semantics.SemanticsProperties.TestTag
            node.config.contains(key) && node.config[key].startsWith("split-person-bill-guest:")
        }
        compose.onNode(guestBill).performScrollToNode(hasText("Confirm payment"))
        compose.onNode(hasText("Confirm payment") and hasAnyAncestor(guestBill)).performClick()
        compose.onNodeWithText("Payment confirmed").assertIsDisplayed()
        compose.onNodeWithTag("save-split-bills").performClick()
        compose.onNodeWithTag("unpaid-person-user:"+owner.id).assertIsDisplayed()
        compose.runOnIdle {assertNull(saved)}
        compose.onNodeWithTag("pending-payments-close").performClick()
        compose.onNodeWithContentDescription("Previous person").performClick()
        compose.onNodeWithTag("confirm-payment-user:"+owner.id).performScrollTo().performClick()
        compose.onNodeWithTag("save-split-bills").performClick()
        compose.waitUntil(5000) { saved != null }
        compose.onNodeWithText("Normal record saved").assertIsDisplayed()
        compose.runOnIdle {
            val bill=checkNotNull(saved)
            assertNull(bill.groupId)
            assertEquals("🐶",bill.people.last().animal)
            assertEquals(extraCard.id,savedWallet)
            assertEquals(2100L,bill.totals().sumOf { it.totalCents })
            assertEquals(bill.people.map {it.id}.toSet(),bill.paidPeople.toSet())
        }
    }

    @Test fun repeatedItemTapsAndUndoOnlyAffectTheSelectedAvatar() {
        val receiptSource=source().let { it.copy(draft=it.draft.copy(items=listOf(ReceiptLineItem("Tea","3","20.00")))) }
        content { SplitBillScreen(owner,initialGroupId=group.id,initialReceipt=receiptSource,initialOptions=options,invitationService=invitations) }
        compose.onNodeWithTag("split-editor").performScrollToNode(hasTestTag("split-item-0"))
        compose.onNodeWithTag("split-item-0").performClick().performClick()
        compose.onNodeWithTag("split-item-active-quantity-0",useUnmergedTree=true).assertTextEquals("+2")
        compose.onNodeWithTag("save-item-assignment").assertDoesNotExist()
        compose.onNodeWithTag("split-person-user:"+friend.id).performScrollTo().performClick()
        compose.onNodeWithTag("split-item-0").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Fully assigned").assertExists()
        compose.onNodeWithTag("split-person-user:"+owner.id).performScrollTo().performClick()
        compose.onNodeWithTag("split-item-0").performScrollTo().performClick()
        compose.onNodeWithTag("item-assigned-user:"+owner.id).assertTextEquals("×2")
        compose.onNodeWithTag("item-assigned-user:"+friend.id).assertTextEquals("×1")
        compose.onNodeWithTag("undo-assignment-user:"+friend.id).assertDoesNotExist()
        compose.onNodeWithTag("undo-assignment-user:"+owner.id).performClick()
        compose.onNodeWithTag("item-assigned-user:"+owner.id).assertTextEquals("×1")
        compose.onNodeWithTag("item-assigned-user:"+friend.id).assertTextEquals("×1")
    }

    @Test fun groupLongPressCanCallInButCannotRemoveMembers() {
        content { SplitBillScreen(owner,initialGroupId=group.id,initialOptions=options,invitationService=invitations) }
        compose.onNodeWithTag("split-person-user:"+friend.id).performTouchInput { longClick() }
        compose.onNodeWithTag("open-remove-split-person").assertDoesNotExist()
        compose.onNodeWithTag("call-split-person").performClick()
        compose.runOnIdle { assertEquals(listOf(friend.id to group.id),invitations.reminders) }
    }

    @Test fun usedGuestHeadsAreCrossedOutAndCannotBePickedAgain() {
        val cat=SplitPerson("guest:cat","Cat",animal="🐱")
        content { AddSplitPersonDialog(listOf(friend),listOf(cat),onAdd={},onClose={}) }
        compose.onNodeWithTag("guest-animal-0").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Avatar already used",useUnmergedTree=true).assertExists()
        compose.onNodeWithTag("guest-animal-1").assertIsEnabled()
        compose.onNode(isDialog()).captureToImage().asAndroidBitmap().let { bitmap ->
            File(compose.activity.cacheDir,"split-guest-heads.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }
        }
        assertTrue(guestAnimals.size>=25)
    }

    @Test fun loadingSplitKeepsOnlyTheReceiptBackArrow() {
        val ready = kotlinx.coroutines.CompletableDeferred<SplitBillOptions>()
        content { SplitBillScreen(owner,backToReceipt=true,invitationService=invitations,loadOptions={ready.await()}) }
        compose.onAllNodesWithContentDescription("Back to receipt").assertCountEquals(1)
        compose.onNodeWithContentDescription("Back").assertDoesNotExist()
        compose.runOnIdle { ready.complete(options) }
        compose.onNodeWithTag("scan-split-receipt").assertIsDisplayed()
    }

    @Test fun receiptPhotoNameAndPriceShareOneRowAndThereIsOnlyOneBackArrow() {
        val receiptSource=source()
        content { SplitBillScreen(owner,initialReceipt=receiptSource,backToReceipt=true,initialOptions=options,invitationService=invitations) }
        compose.onAllNodesWithContentDescription("Back to receipt").assertCountEquals(1)
        val photo=compose.onNodeWithTag("split-receipt-preview",useUnmergedTree=true).getUnclippedBoundsInRoot()
        val name=compose.onNodeWithTag("split-receipt-name",useUnmergedTree=true).getUnclippedBoundsInRoot()
        val total=compose.onNodeWithTag("split-receipt-total",useUnmergedTree=true).getUnclippedBoundsInRoot()
        assertTrue(photo.right<=name.left && photo.right<=total.left)
        assertTrue(name.top<photo.bottom && total.bottom>photo.top)
    }

    @Test fun groupSummaryStartsWithMyBillAndNeverEnablesOtherPaymentConfirmation() {
        val bill=completed(group.id)
        var payment:Long?=null
        content { SplitBillSummaryDialog(bill,friend.id,onClose={},onPayment={person,_->payment=person.userId},
            initialGroupCards=GroupCardState(group.id,listOf(MemberGroupCard(friend.id,"Mei group card",budgetCents=50000)))) }
        compose.onNodeWithTag("split-payment-card-panel").assertDoesNotExist()
        compose.onNodeWithTag("split-group-card-panel").assertIsDisplayed()
        compose.onNodeWithText("Mei group card").assertIsDisplayed()
        compose.onNodeWithTag("summary-person-user:"+friend.id).assertIsDisplayed()
        compose.onNodeWithTag("confirm-payment-user:"+friend.id).performScrollTo().performClick()
        compose.runOnIdle { assertEquals(friend.id,payment) }
        compose.onNodeWithContentDescription("Previous person").performClick()
        compose.onNodeWithTag("summary-person-user:"+owner.id).assertIsDisplayed()
        compose.onNodeWithTag("confirm-payment-user:"+owner.id).performScrollTo().assertIsNotEnabled()
        compose.onNode(hasText("Tea") and hasAnyAncestor(hasTestTag("split-person-bill-user:"+owner.id))).assertIsDisplayed()
    }
    @Test fun savedSplitListUsesViewBillInsteadOfPaymentToggles() {
        val bill=completed(group.id)
        val expense=GroupExpense(991125,group.id,owner.id,21.0,"Demo cafe",splitBill=bill.toJson())
        var settled:Long?=null
        content { GroupDetailsContent(owner,group,listOf(owner,friend),listOf(friend),
            expenses=listOf(expense),shares=mapOf(expense.id to listOf(ExpenseShare(expense.id,owner.id,10.5),ExpenseShare(expense.id,friend.id,10.5))),
            initialTab=1,onSettle={_,share->settled=share.userId}) }
        compose.onAllNodesWithText("Mark paid").assertCountEquals(0)
        compose.runOnIdle { assertNull(settled) }
        compose.onNodeWithTag("view-group-bill-"+expense.id).performScrollTo().assertIsDisplayed()
    }
    @Test fun smallScreenLargeFontSummaryKeepsSaveAndEveryPersonsBillReachable() {
        val bill=completed()
        content(large=true) { SplitBillSummaryDialog(bill,owner.id,onClose={},onSave={}) }
        compose.onNodeWithTag("save-split-bills").assertIsDisplayed()
        compose.onNodeWithTag("confirm-payment-user:"+owner.id).performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Next person").performClick()
        compose.onNodeWithTag("summary-person-user:"+friend.id).assertIsDisplayed()
        compose.onNodeWithTag("confirm-payment-user:"+friend.id).performScrollTo().assertIsEnabled()
        compose.onNodeWithTag("save-split-bills").assertIsDisplayed()
    }
}
