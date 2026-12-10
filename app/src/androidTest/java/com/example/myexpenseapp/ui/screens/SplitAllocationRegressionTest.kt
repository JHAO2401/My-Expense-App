package com.example.myexpenseapp.ui.screens

import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.myexpenseapp.data.entity.*
import com.example.myexpenseapp.data.repository.*
import com.example.myexpenseapp.ui.components.AppFeedbackProvider
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SplitAllocationRegressionTest {
    @get:Rule val compose=createAndroidComposeRule<ComponentActivity>()
    private val host=AppUser(881101,"host@test.invalid","","Host")
    private val friend=AppUser(881102,"friend@test.invalid","","Mei")
    private val draft=ReceiptDraft(merchant="Cafe",date="22/11/2026",time="7:30 PM",subtotal="10.00",total="10.00",
        items=listOf(ReceiptLineItem("Tea","2","10.00")),sourceUrl="https://example.test/receipt")
    private inner class Server(mode:SplitAllocationMode) {
        var doc=SplitBillDocument(receipt=draft.snapshot(host.id,null,null),
            people=listOf(SplitPerson("user:"+host.id,host.name,host.id),SplitPerson("user:"+friend.id,friend.name,friend.id)))
            .withAllocationMode(mode)
        var revision=1L
        fun snapshot()=SplitSession(host.id,doc.id,revision,doc,joined=true)
        val api=object:SplitSessionService {
            override suspend fun sessions()=emptyList<SplitSessionListing>()
            override suspend fun prepare(document:SplitBillDocument,photos:List<String>,originals:List<String?>)=document
            override suspend fun publish(document:SplitBillDocument,revision:Long?):SplitSession {doc=document;this@Server.revision++;return snapshot()}
            override suspend fun read(key:SplitSessionKey)=snapshot()
            override suspend fun join(key:SplitSessionKey)=snapshot()
            override suspend fun assign(key:SplitSessionKey,item:Int,person:String,undo:Boolean,requestId:String):SplitSession {
                doc=if(undo)doc.undoUnit(item,person) else doc.assignUnit(item,person);revision++;return snapshot()
            }
            override suspend fun setPercentage(key:SplitSessionKey,person:String,basisPoints:Int,requestId:String):SplitSession {
                doc=doc.withPercentage(person,basisPoints);revision++;return snapshot()
            }
            override suspend fun saveSession(session:SplitSession,walletId:Long?)=snapshot()
            override suspend fun closeSession(billId:String){}
        }
    }
    private val invitations=object:SplitInvitationService {
        override suspend fun invitations(billId:String)=emptyList<SplitBillInvitation>()
        override suspend fun invite(billId:String,friendId:Long,title:String){}
        override suspend fun removeInvitation(billId:String,friendId:Long){}
        override suspend fun cancelInvitations(billId:String){}
        override suspend fun remind(billId:String,userId:Long,title:String,groupId:Long?){}
    }
    @Before fun prepare() {
        prepareEnglishUiTest(compose.activity)
        compose.runOnUiThread{compose.activity.enableEdgeToEdge()}
    }
    @After fun restore(){restoreUiTestLanguage(compose.activity)}
    private fun show(server:Server,user:AppUser=host,large:Boolean=false) {
        compose.setContent {
            val density=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density,if(large)1.6f else 1f)){
                MyExpenseAppTheme(darkTheme=true){AppFeedbackProvider {
                    Box(Modifier.width(if(large)320.dp else 360.dp).fillMaxHeight()){
                        SplitBillScreen(user,initialSession=server.snapshot(),sessionService=server.api,invitationService=invitations,
                            initialOptions=SplitBillOptions(wallets=listOf(Wallet(881103,user.id,"Cash",100.0,isDefault=true))))
                    }
                }}
            }
        }
    }
    private fun choose(mode:SplitAllocationMode){
        compose.onNodeWithTag("split-allocation-toggle").performScrollTo().performClick()
        compose.onNodeWithTag("split-allocation-"+mode.name).performClick()
    }

    @Test fun pullingModeBesideItemsOpensEqualWithReadOnlyReceiptItems(){
        val server=Server(SplitAllocationMode.DEFAULT);show(server)
        compose.onNodeWithTag("split-item-0").performScrollTo().assertExists()
        compose.onNodeWithTag("split-allocation-toggle").performScrollTo().performTouchInput {swipeDown()}
        compose.onNodeWithTag("split-allocation-EQUAL").performClick()
        compose.waitUntil(5000){server.doc.allocationMode==SplitAllocationMode.EQUAL}
        compose.onNodeWithTag("split-item-0").assertDoesNotExist()
        compose.onNodeWithTag("split-equal-item-0").performScrollTo().assertIsDisplayed().assertHasNoClickAction()
        compose.onNodeWithTag("split-equal-check-0").assertDoesNotExist()
        compose.runOnIdle{
            assertEquals(listOf(500L,500L),server.doc.totals().map{it.totalCents})
            assertTrue(server.doc.portions.isEmpty())
        }
        compose.onNodeWithTag("confirm-split").assertIsEnabled()
    }

    @Test fun percentageReplacesItemsWithNamesAndBlocksOverflowAndIncompleteConfirmation(){
        val server=Server(SplitAllocationMode.PERCENTAGE);show(server)
        compose.onNodeWithTag("split-item-0").assertDoesNotExist()
        compose.onNodeWithTag("confirm-split").assertIsNotEnabled()
        compose.onNodeWithTag("split-percent-user:"+host.id).performScrollTo().performTextReplacement("60")
        compose.waitUntil(5000){server.doc.percentages["user:"+host.id]==6000}
        compose.onNodeWithTag("split-percent-user:"+friend.id).performScrollTo().performTextReplacement("41")
        compose.onNodeWithTag("split-percent-error-user:"+friend.id).assertExists()
        compose.runOnIdle{assertEquals(0,server.doc.percentages["user:"+friend.id])}
        compose.onNodeWithTag("split-percent-user:"+friend.id).performTextReplacement("40")
        compose.waitUntil(5000){server.doc.percentages["user:"+friend.id]==4000}
        compose.onNodeWithTag("confirm-split").assertIsEnabled()
        compose.runOnIdle{assertEquals(listOf(600L,400L),server.doc.totals().map{it.totalCents})}
        choose(SplitAllocationMode.DEFAULT)
        compose.onNodeWithTag("confirm-allocation-mode").performClick()
        compose.waitUntil(5000){server.doc.allocationMode==SplitAllocationMode.DEFAULT}
        compose.onNodeWithTag("split-item-0").performScrollTo().assertExists()
        compose.runOnIdle{assertTrue(server.doc.percentages.isEmpty())}
    }

    @Test fun participantCanOnlyEnterTheirOwnPercentageAtLargeFont(){
        val server=Server(SplitAllocationMode.PERCENTAGE);show(server,friend,large=true)
        compose.onNodeWithTag("split-allocation-toggle").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("split-percent-user:"+host.id).performScrollTo().assertIsNotEnabled()
        compose.onNodeWithTag("split-percent-user:"+friend.id).performScrollTo().assertIsEnabled().performTextReplacement("33.33")
        compose.waitUntil(5000){server.doc.percentages["user:"+friend.id]==3333}
        compose.onNodeWithTag("confirm-split").assertIsNotEnabled()
    }
}
