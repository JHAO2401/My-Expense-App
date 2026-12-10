package com.example.myexpenseapp.ui.screens

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import java.io.File
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.myexpenseapp.data.entity.*
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.repository.*
import com.example.myexpenseapp.ui.components.AppFeedbackProvider
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SplitSessionRegressionTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val owner=AppUser(771101,"host@test.invalid","","Host")
    private val friend=AppUser(771102,"friend@test.invalid","","Mei")
    private val draft=ReceiptDraft(merchant="Current cafe",date="22/11/2026",time="7:30 PM",subtotal="20.00",total="20.00",
        items=listOf(ReceiptLineItem("Tea","2","20.00")),sourceUrl="https://example.test/receipt")
    private fun options(user: AppUser)=SplitBillOptions(friends=listOf(if(user.id==owner.id)friend else owner),
        wallets=listOf(Wallet(771103,user.id,"My card",100.0,isDefault=true)))
    private inner class Server {
        var doc=SplitBillDocument(receipt=draft.snapshot(owner.id,null,null),
            people=listOf(SplitPerson("user:"+owner.id,owner.name,owner.id),SplitPerson("user:"+friend.id,friend.name,friend.id)))
        var started=false
        var revision=1L
        var status="open"
        var inviteStatus: String?=null
        var allowed=true
        var cancellations=0
        var closes=0
        val joined=mutableSetOf(owner.id)
        val events=mutableListOf<String>()
        val payments=mutableMapOf<Long,SplitCardApproval>()
        val windows=mutableMapOf<Long,Long>()
        val inside=mutableSetOf<Long>()
        val key get()=SplitSessionKey(owner.id,doc.id)
        fun snapshot(user: AppUser)=SplitSession(owner.id,doc.id,revision,doc,status,user.id in joined,ownPayment=payments[user.id],
            rejoinUntil=windows[user.id],serverNow=System.currentTimeMillis(),callWindows=windows.filterKeys{it !in inside}.mapKeys{it.key.toString()},
            activePeople=inside.toList())
        val invitations=object: SplitInvitationService {
            override suspend fun invitations(billId:String)=inviteStatus?.let { listOf(SplitBillInvitation(1,friend.id,friend.name,it)) }.orEmpty()
            override suspend fun invite(billId:String,friendId:Long,title:String) {
                assertTrue("The shared receipt must exist before an invitation is sent",started)
                events+="invite";inviteStatus="pending"
            }
            override suspend fun removeInvitation(billId:String,friendId:Long){inviteStatus="cancelled";allowed=false}
            override suspend fun cancelInvitations(billId:String){cancellations++;inviteStatus="cancelled"}
            override suspend fun remind(billId:String,userId:Long,title:String,groupId:Long?){assertTrue(started);check(userId !in inside);events+="call";windows[userId]=System.currentTimeMillis()+60_000}
        }
        fun api(user:AppUser)=object: SplitSessionService {
            override suspend fun sessions()=if(started && status=="open" && (user.id==owner.id || allowed && inviteStatus in listOf("pending","accepted")))
                listOf(SplitSessionListing(owner.id,doc.id,doc.receipt.merchant,owner.name,user.id in joined,
                    rejoinUntil=windows[user.id],serverNow=System.currentTimeMillis(),
                    canJoin=user.id !in inside && (user.id==owner.id || user.id !in joined || (windows[user.id]?:0)>System.currentTimeMillis()),inside=user.id in inside)) else emptyList()
            override suspend fun prepare(document:SplitBillDocument,photos:List<String>,originals:List<String?>):SplitBillDocument {events+="prepare";return document}
            override suspend fun publish(document:SplitBillDocument,revision:Long?):SplitSession {
                check(user.id==owner.id)
                if(started)check(revision==this@Server.revision)
                events+="publish";doc=document;started=true;this@Server.revision++;return snapshot(user)
            }
            override suspend fun read(key:SplitSessionKey):SplitSession {
                if(user.id!=owner.id && !allowed)error("This split is unavailable to your account.")
                return snapshot(user)
            }
            override suspend fun join(key:SplitSessionKey):SplitSession {
                check(started && status=="open")
                if(user.id!=owner.id) {
                    check(allowed && inviteStatus in listOf("pending","accepted"))
                    check(user.id !in joined || (windows[user.id]?:0)>System.currentTimeMillis())
                    inviteStatus="accepted"
                    if(doc.people.none {it.userId==friend.id})doc=doc.copy(people=doc.people+SplitPerson("user:"+friend.id,friend.name,friend.id))
                }
                joined+=user.id;inside+=user.id;windows.remove(user.id);revision++;return snapshot(user)
            }
            override suspend fun assign(key:SplitSessionKey,item:Int,person:String,undo:Boolean,requestId:String):SplitSession {
                check(user.id==owner.id || person=="user:"+user.id)
                events+="assign"
                doc=if(undo)doc.undoUnit(item,person) else doc.assignUnit(item,person)
                revision++;return snapshot(user)
            }
            override suspend fun confirmCard(session:SplitSession,walletId:Long?,confirmed:Boolean):SplitSession {
                check(user.id in joined && status=="open")
                check(!confirmed || if(doc.groupId!=null)walletId==null else walletId==options(user).wallets.single().id)
                if(confirmed)payments[user.id]=SplitCardApproval(walletId,doc.totals().single {it.person.userId==user.id}.baseCents,
                    groupId=doc.groupId,cardName=if(doc.groupId!=null)user.name+" group card" else null)
                else payments.remove(user.id)
                doc=doc.copy(paidPeople=(doc.paidPeople-("user:"+user.id))+
                    if(confirmed)listOf("user:"+user.id) else emptyList())
                events+="card:"+user.id+":"+confirmed
                revision++;return snapshot(user)
            }
            override suspend fun presence(key:SplitSessionKey,clientId:String,active:Boolean) {
                if(active){inside+=user.id;windows.remove(user.id)}else inside-=user.id
            }
            override suspend fun leave(key:SplitSessionKey){inside-=user.id}
            override suspend fun saveSession(session:SplitSession,walletId:Long?):SplitSession {check(user.id==owner.id);check(doc.unconfirmedPeople().isEmpty());status="saved";revision++;return snapshot(user)}
            override suspend fun closeSession(billId:String){check(user.id==owner.id);closes++;status="closed"}
        }
    }
    @Before fun prepareWindow() {
        AppSettings.init(compose.activity)
        compose.runOnUiThread {
            compose.activity.enableEdgeToEdge()
            compose.activity.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
    private fun content(body:@Composable ()->Unit) {compose.setContent {
        MyExpenseAppTheme(darkTheme=true){AppFeedbackProvider{Box(Modifier.width(360.dp).fillMaxHeight()){body()}}}
    }}

    @Test fun invitedAccountJoinsTheCurrentReceiptLeavesAndRejoinsWithItsAssignments() {
        val server=Server()
        var account by mutableStateOf(owner)
        content {
            key(account.id) {
                val api=remember(account.id){server.api(account)}
                SplitBillScreen(account,initialOptions=options(account),
                    initialReceipt=if(account.id==owner.id && !server.started)SplitReceiptSource(draft) else null,
                    invitationService=server.invitations,sessionService=api)
            }
        }
        compose.onNodeWithTag("add-split-person-open").performScrollTo().performClick()
        compose.onNode(hasText("Invite friend") and hasAnyAncestor(isDialog())).performClick()
        compose.onNodeWithTag("invite-bill-friend-"+friend.id).performClick()
        compose.onNodeWithTag("add-split-person").performClick()
        compose.waitUntil(5000){server.events.contains("invite")}
        compose.runOnIdle {
            assertTrue(server.events.indexOf("publish")<server.events.indexOf("invite"))
            account=friend
        }
        compose.onNodeWithTag("recent-split-toggle").performScrollTo().performClick()
        compose.onNodeWithTag("join-split-open").performScrollTo().performClick()
        compose.waitUntil(5000){compose.onAllNodesWithTag("join-split-"+server.doc.id).fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("join-split-"+server.doc.id).performClick()
        compose.onNodeWithTag("split-receipt-name",useUnmergedTree=true).assertTextEquals("Current cafe")
        compose.onNodeWithTag("split-item-0").performScrollTo().performClick()
        compose.waitUntil(5000){server.doc.assignedTo(0,"user:"+friend.id).signum()>0}
        compose.onNodeWithTag("split-back").performClick()
        compose.onNodeWithTag("recent-split-toggle").assertExists()
        compose.runOnIdle { kotlinx.coroutines.runBlocking { server.invitations.remind(server.doc.id,friend.id,"Current cafe",null) } }
        compose.onNodeWithTag("recent-split-toggle").performScrollTo().performClick()
        compose.onNodeWithTag("rejoin-split-open").performScrollTo().performClick()
        compose.waitUntil(5000){compose.onAllNodesWithTag("join-split-"+server.doc.id).fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("join-split-"+server.doc.id).performClick()
        compose.onNodeWithTag("split-item-0").performScrollTo()
        compose.onNodeWithTag("split-item-active-quantity-0",useUnmergedTree=true).assertTextEquals("+1")
        compose.runOnIdle {assertEquals(0,server.cancellations);account=owner}
        compose.onNodeWithTag("recent-split-toggle").performScrollTo().performClick()
        compose.onNodeWithTag("rejoin-split-open").performScrollTo().performClick()
        compose.waitUntil(5000){compose.onAllNodesWithTag("join-split-"+server.doc.id).fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("join-split-"+server.doc.id).performClick()
        compose.waitUntil(5000){compose.onAllNodesWithTag("split-person-user:"+friend.id).fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("split-item-0").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Fully assigned").assertExists()
        compose.runOnIdle {assertEquals(1,server.doc.assignedTo(0,"user:"+friend.id).toInt())}
    }

    @Test fun joiningParticipantCannotEditReceiptManagePeopleOrAssignAsAnotherAccount() {
        val server=Server().apply{started=true;inviteStatus="accepted"}
        content {SplitBillScreen(friend,initialJoin=server.key,initialOptions=options(friend),
            invitationService=server.invitations,sessionService=remember{server.api(friend)})}
        compose.onNodeWithTag("split-receipt-name",useUnmergedTree=true).assertTextEquals("Current cafe")
        compose.onNodeWithTag("add-split-person-open").assertDoesNotExist()
        compose.onNodeWithTag("edit-split-receipt").assertDoesNotExist()
        compose.onNodeWithTag("end-live-split").assertDoesNotExist()
        compose.onNodeWithTag("split-person-user:"+owner.id).performClick()
        compose.onNodeWithTag("split-item-0").performScrollTo().performClick()
        compose.runOnIdle{assertFalse(server.events.contains("assign"))}
        compose.onNodeWithTag("split-person-user:"+friend.id).performScrollTo().performClick()
        compose.onNodeWithTag("split-item-0").performScrollTo().performClick()
        compose.waitUntil(5000){server.events.contains("assign")}
        compose.runOnIdle{assertEquals(1,server.doc.assignedTo(0,"user:"+friend.id).toInt())}
    }

    @Test fun revokedParticipationHidesTheLiveEditorAndPreventsRejoin() {
        val server=Server().apply{started=true;inviteStatus="accepted"}
        content {SplitBillScreen(friend,initialJoin=server.key,initialOptions=options(friend),
            invitationService=server.invitations,sessionService=remember{server.api(friend)})}
        compose.onNodeWithTag("split-editor").assertIsDisplayed()
        compose.runOnIdle {server.allowed=false}
        compose.waitUntil(5000){compose.onAllNodesWithTag("split-editor").fetchSemanticsNodes().isEmpty()}
        compose.onNodeWithText("This shared split is no longer available.").assertIsDisplayed()
    }

    @Test fun normalBackKeepsTheSharedDraftAndOnlyExplicitEndClosesIt() {
        val server=Server().apply{started=true;inviteStatus="accepted"}
        var exited by mutableStateOf(false)
        content {
            if(exited)Text("Exited")
            else SplitBillScreen(owner,initialSession=server.snapshot(owner),initialOptions=options(owner),
                invitationService=server.invitations,sessionService=remember{server.api(owner)},onBack={exited=true})
        }
        compose.onNodeWithTag("end-live-split").performClick()
        compose.onNodeWithTag("social-dialog-cancel").performClick()
        compose.runOnIdle{assertEquals(0,server.closes)}
        compose.onNodeWithTag("split-back").performClick()
        compose.onNodeWithText("Exited").assertIsDisplayed()
        compose.runOnIdle{assertEquals("open",server.status);assertEquals(0,server.cancellations)}
    }

    @Test fun hostCountdownStaysAboveAvatarsAndCallIsDisabledWhileTheMemberIsInside() {
        val server=Server().apply {
            started=true;inviteStatus="accepted"
            doc=doc.assignUnit(0,"user:"+owner.id).assignUnit(0,"user:"+friend.id)
            windows[friend.id]=System.currentTimeMillis()+60_000
        }
        content {SplitBillScreen(owner,initialSession=server.snapshot(owner),initialOptions=options(owner),
            invitationService=server.invitations,sessionService=remember {server.api(owner)})}
        compose.onNodeWithTag("call-countdown-"+friend.id).performScrollTo().assertIsDisplayed()
        val timer=compose.onNodeWithTag("call-countdown-"+friend.id).getUnclippedBoundsInRoot()
        val avatar=compose.onNodeWithTag("split-person-user:"+friend.id).getUnclippedBoundsInRoot()
        assertTrue(timer.bottom<=avatar.top)
        compose.runOnIdle {server.inside+=friend.id;server.windows.remove(friend.id)}
        compose.waitUntil(5000){runCatching {compose.onNodeWithTag("split-person-user:"+friend.id).assert(hasText("In split"))}.isSuccess}
        compose.onNodeWithTag("call-countdown-"+friend.id).assertDoesNotExist()
        compose.onNodeWithTag("split-person-user:"+friend.id).performTouchInput {longClick()}
        compose.onNodeWithTag("call-split-person").assertIsNotEnabled()
        compose.onNodeWithTag("social-dialog-cancel").performClick()
        compose.runOnIdle {server.inside-=friend.id}
        compose.waitUntil(5000){runCatching {compose.onNodeWithTag("split-person-user:"+friend.id).assert(hasText("In split").not())}.isSuccess}
        compose.onNodeWithTag("split-person-user:"+friend.id).performTouchInput {longClick()}
        compose.onNodeWithTag("call-split-person").assertIsEnabled().performClick()
        compose.waitUntil(5000){server.events.contains("call")}
    }

    @Test fun invitedAppAccountCanChooseItsCardConfirmAndUndoBeforeHostSave() {
        val server=Server().apply {
            started=true;inviteStatus="accepted"
            doc=doc.assignUnit(0,"user:"+owner.id).assignUnit(0,"user:"+friend.id)
        }
        content {SplitBillScreen(friend,initialJoin=server.key,initialOptions=options(friend),
            invitationService=server.invitations,sessionService=remember{server.api(friend)})}
        compose.onNodeWithTag("split-item-0").performScrollTo()
        compose.onRoot().captureToImage().asAndroidBitmap().let { bitmap ->
            File(compose.activity.cacheDir,"split-member-undo.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }
        }
        compose.onNodeWithText("Confirm split").performClick()
        compose.onNodeWithTag("review-split-bills").performClick()
        compose.onNodeWithTag("summary-person-user:"+friend.id).assertIsDisplayed()
        compose.onNodeWithTag("split-payment-card-panel").assertIsDisplayed()
        compose.onNodeWithTag("split-payment-card-toggle").performClick()
        compose.onNodeWithTag("split-payment-cards").assertIsDisplayed()
        compose.onNode(isDialog()).captureToImage().asAndroidBitmap().let { bitmap ->
            File(compose.activity.cacheDir,"split-member-card.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }
        }
        compose.onNodeWithTag("split-payment-card-toggle").performClick()
        compose.onNodeWithTag("confirm-payment-user:"+friend.id).performScrollTo().assertIsEnabled().performClick()
        compose.waitUntil(5000){server.payments[friend.id]!=null}
        compose.onNodeWithText("Recorded when the bill is saved").assertIsDisplayed()
        compose.onNodeWithTag("save-split-bills").assertDoesNotExist()
        compose.runOnIdle {
            assertEquals("open",server.status)
            assertEquals(1000L,server.payments[friend.id]?.baseCents)
            assertEquals(options(friend).wallets.single().id,server.payments[friend.id]?.walletId)
        }
        compose.onNodeWithContentDescription("Previous person").performClick()
        compose.onNodeWithTag("split-payment-card-panel").assertDoesNotExist()
        compose.onNodeWithTag("confirm-payment-user:"+owner.id).performScrollTo().assertIsNotEnabled()
        compose.onNodeWithContentDescription("Next person").performClick()
        compose.onNodeWithTag("confirm-payment-user:"+friend.id).performScrollTo().performClick()
        compose.waitUntil(5000){server.payments[friend.id]==null}
        compose.onNodeWithTag("confirm-payment-user:"+friend.id).assertIsEnabled()
    }

    @Test fun groupParticipantConfirmsItsGroupCardWithNoPersonalWallet() {
        val group=Group(10,"Trip",owner.id)
        val server=Server().apply {
            started=true;inviteStatus="accepted";joined+=friend.id
            doc=doc.assignUnit(0,"user:"+owner.id).assignUnit(0,"user:"+friend.id).copy(groupId=group.id)
        }
        val settings=options(friend).copy(wallets=emptyList(),groups=listOf(group),
            members=mapOf(group.id to listOf(owner,friend)),
            groupCards=mapOf(group.id to GroupCardState(group.id,listOf(MemberGroupCard(friend.id,"Mei group card",budgetCents=10000)))))
        content {SplitBillScreen(friend,initialSession=server.snapshot(friend),initialOptions=settings,
            invitationService=server.invitations,sessionService=remember {server.api(friend)})}
        compose.onNodeWithText("Confirm split").performClick()
        compose.onNodeWithTag("review-split-bills").performClick()
        compose.onNodeWithTag("split-payment-card-panel").assertDoesNotExist()
        compose.onNodeWithTag("split-group-card-panel").assertIsDisplayed()
        compose.onNodeWithText("Mei group card").assertIsDisplayed()
        compose.onNodeWithTag("confirm-payment-user:"+friend.id).performScrollTo().assertIsEnabled().performClick()
        compose.waitUntil(5000){server.payments[friend.id]!=null}
        compose.runOnIdle {
            assertNull(server.payments[friend.id]?.walletId)
            assertEquals(group.id,server.payments[friend.id]?.groupId)
            assertEquals(1000L,server.payments[friend.id]?.baseCents)
        }
    }

    @Test fun liveCustomHostCannotConfirmAnotherAppAccountAndGuestHasNoCards() {
        val server=Server().apply {
            started=true;inviteStatus="accepted"
            doc=doc.assignUnit(0,"user:"+owner.id).assignUnit(0,"user:"+friend.id)
                .copy(people=doc.people+SplitPerson("guest:test","Cat",animal="🐱"))
        }
        content {SplitBillSummaryDialog(server.doc,owner.id,onClose={},accountPaymentsSelfOnly=true,
            wallets=options(owner).wallets,selectedWalletId=options(owner).wallets.single().id)}
        compose.onNodeWithTag("split-payment-card-panel").assertIsDisplayed()
        compose.onNodeWithContentDescription("Next person").performClick()
        compose.onNodeWithTag("confirm-payment-user:"+friend.id).performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("split-payment-card-panel").assertDoesNotExist()
        compose.onNodeWithContentDescription("Next person").performClick()
        compose.onNodeWithTag("confirm-payment-guest:test").performScrollTo().assertIsEnabled()
        compose.onNodeWithTag("split-payment-card-panel").assertDoesNotExist()
    }

    @Test fun callNotificationOffersAButtonToOpenTheMatchingSharedSplit() {
        var opened:SplitSessionKey?=null
        val notice=UserNotification(7,friend.id,"bill_reminder",title="Join the split bill",actorId=owner.id,
            billId="10000000-0000-4000-8000-000000000007",status="info")
        content{NotificationCardContent(notice,onJoinSplit={opened=SplitSessionKey(owner.id,checkNotNull(notice.billId))})}
        compose.onNodeWithTag("join-notification-split-7").performClick()
        compose.runOnIdle{assertEquals(SplitSessionKey(owner.id,checkNotNull(notice.billId)),opened)}
    }
}
