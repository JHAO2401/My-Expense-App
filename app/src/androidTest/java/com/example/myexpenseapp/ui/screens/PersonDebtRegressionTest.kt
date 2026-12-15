package com.example.myexpenseapp.ui.screens

import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.example.myexpenseapp.data.entity.*
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.preferences.AppearanceStyle
import com.example.myexpenseapp.data.repository.*
import com.example.myexpenseapp.ui.components.AppFeedbackProvider
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.*
import org.junit.Assert.*

class PersonDebtRegressionTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val me=AppUser(881201,"lender@test.invalid","","John")
    private val alex=SplitPerson("user:881202","Alex",881202)
    private val myself=SplitPerson("user:"+me.id,me.name,me.id)
    private val wallet=Wallet(881203,me.id,"Daily Cash",100.0,isDefault=true)
    private val key=SplitSessionKey(me.id,"70000000-0000-4000-8000-000000000001")
    private fun quote(person:SplitPerson=alex)=PersonLoanQuote(me.id,key.billId,person,"MYR","Cafe",
        950,950,950,950,buildJsonObject {put("id",key.billId)})
    private fun rowKey(viewer:SplitPerson=alex)=viewer.id+"-"+listOf(myself.id,alex.id).sorted().joinToString("|")
    private fun loan(remaining:Long=950,lender:SplitPerson=myself,borrower:SplitPerson=alex)=
        PersonDebtLoan("loan",lender,borrower,950,remaining,repaidCents=950-remaining,
            ownerId=me.id,billId=key.billId,merchant="Cafe",currency="MYR",
            givenReceiptCents=1000,principalReceiptCents=950,changeReceiptCents=50,createdAt=1795248000000,updatedAt=1795248000000)

    private inner class Fake(var rows:List<PersonDebtLoan> = emptyList(),var cards:List<Wallet> = listOf(wallet)):PersonDebtService {
        val attempts=mutableListOf<PersonDebtRequest>()
        var waiting:PersonDebtRequest?=null
        var loseFirstReply=false
        override suspend fun loans()=rows
        override suspend fun snapshot()=PersonDebtResult(rows,cards)
        override suspend fun quote(key:SplitSessionKey,person:String)=quote(alex)
        override suspend fun remove(loanId:String):PersonDebtResult {
            rows=rows.map { if(it.id==loanId) it.copy(remainingCents=0) else it }
            return PersonDebtResult(rows,cards)
        }
        override fun pending(userId:Long)=waiting?.takeIf {it.userId==userId}
        override suspend fun execute(request:PersonDebtRequest):PersonDebtResult {
            attempts+=request
            if(loseFirstReply && attempts.size==1){waiting=request;throw java.io.IOException("Connection interrupted. Retry.")}
            waiting=null
            request.loanKey?.let { key ->
                val incoming = request.kind == "RECORD_BORROW"
                rows = listOf(loan(request.amountCents, if (incoming) request.person else myself,
                    if (incoming) myself else request.person).copy(
                    principalCents = request.amountCents, repaidCents = 0, ownerId = key.ownerId, billId = key.billId,
                    givenReceiptCents = request.amountCents, principalReceiptCents = request.amountCents,
                    changeReceiptCents = 0, recordOnly = true
                ))
                return PersonDebtResult(rows, cards, request.amountCents)
            }
            var left=request.amountCents
            rows=rows.map {row->
                val scope=request.settlementKey
                if(scope!=null&&(row.ownerId!=scope.ownerId||row.billId!=scope.billId))return@map row
                val take=minOf(left,row.remainingCents);left-=take
                row.copy(remainingCents=row.remainingCents-take,repaidCents=row.repaidCents+take)
            }
            check(request.recordOnly)
            return PersonDebtResult(rows,cards)
        }
    }
    @Before fun prepare(){compose.runOnUiThread {
        prepareEnglishUiTest(compose.activity)
        AppSettings.setCurrency(InstrumentationRegistry.getInstrumentation().context,"MYR")
        compose.activity.enableEdgeToEdge()
        compose.activity.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        compose.activity.window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
    }}
    @After fun restore(){compose.runOnUiThread {restoreUiTestLanguage(compose.activity)}}
    private fun body(large:Boolean=false,scroll:Boolean=true,content:@Composable ()->Unit){
        compose.setContent {MyExpenseAppTheme(appearance=AppearanceStyle.CREAM){AppFeedbackProvider {
            val d=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density,if(large)1.6f else 1f)){
                Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()
                    .then(if(scroll)Modifier.verticalScroll(rememberScrollState()) else Modifier).padding(12.dp)){content()}
            }
        }}}
    }
    @Test fun lendingCoversTheAssignedShareAndCancelClearsTheDraft() {
        val api = Fake()
        val covers = mutableListOf<String>()
        val draft=ReceiptDraft(merchant="Cafe",date="22/11/2026",time="7:30 PM",subtotal="9.50",total="9.50",
            items=listOf(ReceiptLineItem("Lunch","1","9.50")),sourceUrl="https://example.test/receipt")
        var doc=SplitBillDocument(id=key.billId,receipt=draft.snapshot(me.id,null,null),
            people=listOf(myself,alex)).assignUnit(0,alex.id)
        var revision = 1L
        fun session()=SplitSession(me.id,key.billId,revision,doc,"open",true,activePeople=listOf(me.id,alex.userId!!))
        val sessions=object:SplitSessionService {
            override suspend fun sessions()=emptyList<SplitSessionListing>()
            override suspend fun prepare(document:SplitBillDocument,photos:List<String>,originals:List<String?>)=document
            override suspend fun publish(document:SplitBillDocument,revision:Long?):SplitSession {doc=document;return session()}
            override suspend fun read(key:SplitSessionKey)=session()
            override suspend fun join(key:SplitSessionKey)=session()
            override suspend fun assign(key:SplitSessionKey,item:Int,person:String,undo:Boolean,requestId:String)=session()
            override suspend fun coverShare(session: SplitSession, personId: String): SplitSession {
                covers += personId
                doc = doc.copy(coveredBy = mapOf(personId to myself.id), paidPeople = emptyList())
                revision++
                return session.copy(document = doc, revision = revision)
            }
            override suspend fun saveSession(session:SplitSession,walletId:Long?)=session
            override suspend fun closeSession(billId:String){}
        }
        val invitations=object:SplitInvitationService{
            override suspend fun invitations(billId:String)=emptyList<SplitBillInvitation>()
            override suspend fun invite(billId:String,friendId:Long,title:String){}
            override suspend fun removeInvitation(billId:String,friendId:Long){}
            override suspend fun cancelInvitations(billId:String){}
        }
        body(scroll=false) {SplitBillScreen(me,initialSession=session(),initialOptions=SplitBillOptions(wallets=listOf(wallet)),
            sessionService=sessions,invitationService=invitations,personDebtService=api)}
        fun openCover() {
            compose.onNodeWithTag("split-person-" + alex.id).performTouchInput { longClick() }
            compose.onNodeWithTag("borrow-split-person").assertDoesNotExist()
            compose.onNodeWithTag("lend-split-person").performScrollTo().performClick()
        }
        openCover()
        val direction = compose.onNodeWithTag("split-loan-direction").assertTextEquals("John lends to Alex")
        val amount = compose.onNodeWithTag("split-loan-amount").assertTextEquals("RM 9.50")
        val confirm = compose.onNodeWithTag("record-split-loan").assertIsDisplayed()
        assertEquals(direction.fetchSemanticsNode().boundsInRoot.left, amount.fetchSemanticsNode().boundsInRoot.left, 1f)
        assertTrue(confirm.fetchSemanticsNode().boundsInRoot.left > amount.fetchSemanticsNode().boundsInRoot.right)
        compose.onNodeWithTag("cancel-split-loan").assertIsDisplayed().performClick()
        compose.onNodeWithTag("split-loan-draft").assertDoesNotExist()
        compose.onNodeWithTag("summary-total-" + alex.id).assertTextEquals("RM 9.50")
        compose.runOnIdle { assertTrue(covers.isEmpty()) }

        compose.onNodeWithTag("split-person-money-" + alex.id).performClick()
        compose.onNodeWithTag("split-loan-draft").assertIsDisplayed()
        compose.onNodeWithTag("app-dialog-close").performClick()
        compose.runOnIdle { assertTrue(covers.isEmpty()) }

        openCover()
        compose.onNodeWithTag("record-split-loan").performScrollTo().performClick()
        compose.onNodeWithTag("summary-total-" + alex.id).assertTextEquals("RM 0.00")
        compose.onNodeWithTag("split-covered-by-" + alex.id).assertTextEquals("Covered by John · RM 9.50")
        compose.onNodeWithContentDescription("Previous person").performClick()
        compose.onNodeWithTag("summary-total-" + myself.id).assertTextEquals("RM 9.50")
        compose.onNodeWithTag("split-covered-items-" + alex.id).performScrollTo().assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(listOf(alex.id), covers)
            assertTrue(api.attempts.isEmpty())
        }
    }
    @Test fun ordinaryRecordsDoNotAcquireAnOwedLabel(){
        body {
            PersonDebtRecords(me.id,listOf(wallet),service=Fake(),initialLoans=emptyList())
            TransactionRecordCard(Transaction(walletId=wallet.id,userId=me.id,amount=9.5),
                "Food","restaurant",null,{},{})
        }
        compose.onNodeWithText("Food").assertExists()
        compose.onNodeWithText("Owed").assertDoesNotExist()
        compose.onNodeWithTag("owed-record-"+alex.id).assertDoesNotExist()
    }
    @Test fun owedAvatarSupportsPartialCashReceivedThenFullSettlement(){
        val api=Fake(listOf(loan(750).copy(offsetCents=200,repaidCents=0)))
        body {PersonDebtRecords(me.id,listOf(wallet),service=api,initialLoans=api.rows)}
        compose.onNodeWithTag("owed-avatar-"+alex.id,true).assertExists()
        compose.onNodeWithTag("owed-amount-"+alex.id,true).assertTextEquals("RM 7.50")
        compose.onNodeWithTag("owed-settle-"+alex.id).performClick()
        compose.onNodeWithTag("debt-settle-partial").performScrollTo().performClick()
        compose.onNodeWithTag("debt-settle-amount").performScrollTo().performTextReplacement("8")
        compose.onNodeWithTag("confirm-debt-settlement").assertIsNotEnabled()
        compose.onNodeWithTag("debt-settle-amount").performTextReplacement("3")
        compose.onNodeWithTag("confirm-debt-settlement").assertIsEnabled().performClick()
        compose.waitUntil(5000){api.attempts.size==1}
        compose.onNodeWithTag("owed-amount-"+alex.id,true).assertTextEquals("RM 4.50")
        compose.onNodeWithTag("owed-settle-"+alex.id).performClick()
        compose.onNodeWithTag("confirm-debt-settlement").performClick()
        compose.waitUntil(5000){api.attempts.size==2}
        compose.onNodeWithTag("owed-record-"+alex.id).assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(listOf("RECEIVE","RECEIVE"),api.attempts.map {it.kind})
            assertEquals(listOf(300L,450L),api.attempts.map {it.amountCents})
            assertFalse(api.attempts.first().full);assertTrue(api.attempts.last().full)
        }
    }
    @Test fun borrowerSettlesWithoutAnyWallet(){
        val api = Fake(listOf(loan(lender = alex, borrower = myself)), emptyList())
        body { PersonDebtRecords(me.id, emptyList(), service = api, initialLoans = api.rows) }
        compose.onNodeWithText("You owe Alex").assertExists()
        compose.onNodeWithTag("owed-settle-" + alex.id).performClick()
        compose.onNodeWithTag("debt-wallet-picker").assertDoesNotExist()
        compose.onNodeWithTag("confirm-debt-settlement").assertIsEnabled().performClick()
        compose.waitUntil(5000) { api.attempts.size == 1 }
        compose.runOnIdle {
            assertEquals("REPAY", api.attempts.single().kind)
            assertEquals(950L, api.attempts.single().amountCents)
            assertTrue(api.attempts.single().recordOnly)
            assertTrue(api.cards.isEmpty())
        }
    }

    @Test fun aCoveredParticipantConfirmsWithoutAPaymentCard() {
        val receipt = ReceiptDraft(merchant = "Cafe", subtotal = "9.50", total = "9.50",
            items = listOf(ReceiptLineItem("Lunch", "1", "9.50")))
        val doc = SplitBillDocument(id = key.billId, receipt = receipt.snapshot(me.id, null, null),
            people = listOf(myself, alex), coveredBy = mapOf(alex.id to myself.id)).assignUnit(0, alex.id)
        var confirmed: SplitPerson? = null
        body { SplitBillSummaryDialog(doc, alex.userId!!, {}, wallets = emptyList(),
            initialLoans = emptyList(), onPayment = { person, complete -> if (complete) confirmed = person }) }
        compose.onNodeWithTag("summary-total-" + alex.id).assertTextEquals("RM 0.00")
        compose.onNodeWithText("Choose a payment card").assertDoesNotExist()
        compose.onNodeWithText("Confirm share").performScrollTo().assertIsEnabled().performClick()
        compose.runOnIdle { assertEquals(alex, confirmed) }
    }
    @Test fun changedRemoteDebtRequiresReviewBeforeConfirmation(){
        val api=Fake(listOf(loan()))
        var rows by mutableStateOf(api.rows)
        body {PersonDebtRecords(me.id,listOf(wallet),service=api,initialLoans=rows)}
        compose.onNodeWithTag("owed-settle-"+alex.id).performClick()
        compose.onNodeWithTag("confirm-debt-settlement").assertIsEnabled()
        compose.runOnIdle {rows=listOf(loan(450))}
        compose.onNodeWithTag("debt-changed",true).performScrollTo().assertExists()
        compose.onNodeWithTag("confirm-debt-settlement").assertIsNotEnabled()
        compose.onNodeWithTag("social-dialog-cancel").performClick()
        compose.onNodeWithTag("owed-settle-"+alex.id).performClick()
        compose.onNodeWithTag("confirm-debt-settlement").assertIsEnabled()
    }
    @Test fun summaryShowsOneCompactDebtRowWithoutTheItemHistory(){
        val draft=ReceiptDraft(merchant="Ramen House",date="22/11/2026",time="7:30 PM",subtotal="12.00",tax="0.72",total="12.72",
            items=listOf(ReceiptLineItem("Lorem","1","12.00")))
        val doc=SplitBillDocument(id=key.billId,receipt=draft.snapshot(me.id,null,null),
            people=listOf(myself,alex)).assignUnit(0,alex.id)
        val funded=loan(2700).copy(principalCents=2700,repaidCents=0,principalReceiptCents=2700)
        body {SplitBillSummaryDialog(doc,me.id,{},readOnly=true,initialLoans=listOf(funded))}
        compose.onNodeWithContentDescription("Next person").performClick()
        compose.onNodeWithTag("summary-total-"+alex.id).assertTextEquals("RM 12.72")
        compose.onNodeWithTag("split-debt-party-"+rowKey(alex),true).performScrollTo().assertTextEquals("Alex owes John")
        compose.onNodeWithTag("split-debt-amount-"+rowKey(alex),true).assertTextEquals("RM 27.00")
        compose.onNodeWithTag("split-debt-settle-"+rowKey(alex)).assertIsEnabled()
        compose.onNodeWithText("Funded items · includes allocated tax, fees & discounts").assertDoesNotExist()
    }
    @Test fun longPressDeletesAnUnchangedLoanRecordedByYou() {
        val direct = loan().copy(recordOnly = true,
            events = listOf(PersonDebtEvent("loan", "LEND", 950, me.id, 0)))
        val api = Fake(listOf(direct))
        body { PersonDebtRecords(me.id, emptyList(), service = api, initialLoans = api.rows) }
        compose.onNodeWithTag("owed-record-" + alex.id).performTouchInput { longClick() }
        compose.onNodeWithTag("delete-recorded-loan").performClick()
        compose.onNodeWithTag("owed-record-" + alex.id).assertDoesNotExist()
    }
    @Test fun aGroupMemberCanCoverTheOwnerShare(){
        val owner=AppUser(alex.userId!!,"owner@test.invalid","","Alex")
        val group=Group(881210,"Apartment",owner.id)
        val draft=ReceiptDraft(merchant="Ramen House",date="22/11/2026",time="7:30 PM",subtotal="12.00",tax="0.72",total="12.72",
            items=listOf(ReceiptLineItem("Lorem","1","12.00")),sourceUrl="https://example.test/receipt")
        var doc=SplitBillDocument(id=key.billId,receipt=draft.snapshot(owner.id,null,null),
            people=listOf(alex,myself),groupId=group.id).assignUnit(0,alex.id)
        var revision = 1L
        fun state()=SplitSession(owner.id,key.billId,revision,doc,"open",true,activePeople=listOf(me.id,owner.id))
        val sessions=object:SplitSessionService {
            override suspend fun sessions()=emptyList<SplitSessionListing>()
            override suspend fun prepare(document:SplitBillDocument,photos:List<String>,originals:List<String?>)=document
            override suspend fun publish(document:SplitBillDocument,revision:Long?)=state()
            override suspend fun read(key:SplitSessionKey)=state()
            override suspend fun join(key:SplitSessionKey)=state()
            override suspend fun assign(key:SplitSessionKey,item:Int,person:String,undo:Boolean,requestId:String)=state()
            override suspend fun coverShare(session: SplitSession, personId: String): SplitSession {
                doc = doc.copy(coveredBy = mapOf(personId to myself.id))
                revision++
                return state()
            }
            override suspend fun saveSession(session:SplitSession,walletId:Long?)=session
            override suspend fun closeSession(billId:String){}
        }
        val invites=object:SplitInvitationService{
            override suspend fun invitations(billId:String)=emptyList<SplitBillInvitation>()
            override suspend fun invite(billId:String,friendId:Long,title:String){}
            override suspend fun removeInvitation(billId:String,friendId:Long){}
            override suspend fun cancelInvitations(billId:String){}
        }
        val api = Fake()
        body(scroll=false){SplitBillScreen(me,initialSession=state(),
            initialOptions=SplitBillOptions(wallets=listOf(wallet),groups=listOf(group),members=mapOf(group.id to listOf(owner,me))),
            sessionService=sessions,invitationService=invites,personDebtService=api)}
        compose.onNodeWithTag("split-person-"+alex.id).performTouchInput {longClick()}
        compose.onNodeWithTag("split-loan-amount").assertTextEquals("RM 12.72")
        compose.onNodeWithTag("record-split-loan").performScrollTo().performClick()
        compose.onNodeWithTag("split-covered-by-" + alex.id).assertTextEquals("Covered by John · RM 12.72")
        compose.runOnIdle {
            assertEquals(myself.id, doc.coveredBy[alex.id])
            assertTrue(api.attempts.isEmpty())
        }
    }
    @Test fun chineseLargeSummaryKeepsTheAmountAndSettleButtonCompact(){
        compose.runOnUiThread {AppSettings.setLanguage(InstrumentationRegistry.getInstrumentation().context,"zh")}
        val draft=ReceiptDraft(merchant="Ramen House",date="22/11/2026",time="7:30 PM",subtotal="12.00",tax="0.72",total="12.72",
            items=listOf(ReceiptLineItem("Lorem","1","12.00")))
        val doc=SplitBillDocument(id=key.billId,receipt=draft.snapshot(me.id,null,null),
            people=listOf(myself,alex)).assignUnit(0,alex.id)
        val funded=loan(500).copy(principalCents=1272,repaidCents=772,principalReceiptCents=1272)
        body(large=true){SplitBillSummaryDialog(doc,me.id,{},readOnly=true,initialLoans=listOf(funded))}
        compose.onNodeWithContentDescription("下一位").performClick()
        compose.onNodeWithTag("split-debt-party-"+rowKey(),true).performScrollTo().assertTextEquals("Alex 欠 John")
        compose.onNodeWithTag("split-debt-amount-"+rowKey(),true).assertTextEquals("RM 5.00")
        compose.onNodeWithTag("split-debt-settle-"+rowKey()).assertIsDisplayed().assertIsEnabled()
    }
    @Test fun aSplitCanSaveBeforeSettlementAndSettleDoesNotPayAnotherBill(){
        val current=loan(550).copy(principalCents=550,repaidCents=0,principalReceiptCents=550,changeReceiptCents=0)
        val other=loan(900).copy(id="other",billId="70000000-0000-4000-8000-000000000009",principalCents=900,repaidCents=0)
        val api=Fake(rows=listOf(other,current))
        val draft=ReceiptDraft(merchant="Cafe",date="22/11/2026",time="7:30 PM",subtotal="5.50",total="5.50",
            items=listOf(ReceiptLineItem("Lunch","1","5.50")))
        val doc=SplitBillDocument(id=key.billId,receipt=draft.snapshot(me.id,null,null),
            people=listOf(myself,alex)).assignUnit(0,alex.id).copy(paidPeople=listOf(myself.id,alex.id))
        var saved=false
        body {SplitBillSummaryDialog(doc,me.id,{},wallets=listOf(wallet),onSave={saved=true},initialLoans=api.rows,debtService=api)}
        compose.onNodeWithContentDescription("Next person").performClick()
        compose.onNodeWithTag("split-debt-amount-"+rowKey(),true).performScrollTo().assertTextEquals("RM 5.50")
        compose.onNodeWithTag("save-split-bills").assertIsEnabled().performClick()
        compose.runOnIdle {assertTrue(saved);assertTrue(api.attempts.isEmpty())}
        compose.onNodeWithTag("split-debt-settle-"+rowKey()).performScrollTo().performClick()
        compose.onNodeWithTag("confirm-split-debt-settle").assertIsEnabled().performClick()
        compose.waitUntil(5000){api.attempts.size==1}
        compose.onNodeWithTag("split-debt-amount-"+rowKey(),true).assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(key,api.attempts.single().settlementKey)
            assertEquals(550L,api.attempts.single().amountCents)
            assertEquals(0L,api.rows.first {it.id=="loan"}.remainingCents)
            assertEquals(900L,api.rows.first {it.id=="other"}.remainingCents)
        }
    }
    @Test fun anotherParticipantCannotSettleAPairTheyDoNotBelongTo(){
        var calls=0
        body { SplitPersonLoanDetails(alex, listOf(loan()).splitDebtPairs(), 999999, false, onSettle = { calls++ }) }
        compose.onNodeWithTag("split-debt-party-" + rowKey()).assertTextEquals("Alex owes John")
        compose.onNodeWithTag("split-debt-settle-" + rowKey()).assertDoesNotExist()
        compose.runOnIdle {assertEquals(0,calls)}
    }
    @Test fun pendingJournalSurvivesRecreationAndIsScopedToTheUser(){
        // Instrumentation runs under the app UID; use a separate test-only file in that UID.
        val context=object:android.content.ContextWrapper(compose.activity.applicationContext){
            override fun getSharedPreferences(name:String,mode:Int)=
                baseContext.getSharedPreferences("person_debt_pending_instrumentation",mode)
        }
        val store=PersonDebtPendingStore(context)
        val request=PersonDebtRequest("REPAY",me.id,alex,wallet.id,950,950,true,settlementKey=key)
        store.load(me.id)?.let {store.clear(me.id,it.id)}
        try {
            store.save(request)
            assertEquals(request,PersonDebtPendingStore(context).load(me.id))
            assertNull(store.load(me.id+1))
            assertThrows(IllegalStateException::class.java){store.save(request.copy(amountCents=1100))}
            store.clear(me.id,"wrong-request")
            assertEquals(request,store.load(me.id))
            store.clear(me.id,request.id);assertNull(store.load(me.id))
        }finally {store.clear(me.id,request.id)}
    }
}
