package com.example.myexpenseapp.ui.screens

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.entity.*
import com.example.myexpenseapp.data.preferences.GroupActivityReadState
import com.example.myexpenseapp.ui.components.AppFeedbackProvider
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme
import org.junit.*
import org.junit.Assert.*
import java.io.File

class SharedBillsRegressionTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val owner = AppUser(-99441201, "", "", "Owner")
    private val member = AppUser(-99441202, "", "", "Mei")
    private val group = Group(772013, "Weekend", owner.id)
    private val bill = GroupExpense(772014, group.id, owner.id, 12.5, "Dinner", date = 1795046400000)
    private val shares = listOf(ExpenseShare(bill.id, owner.id, 6.8, true), ExpenseShare(bill.id, member.id, 5.7, true))
    @Before fun setup() { compose.runOnUiThread {
        prepareEnglishUiTest(compose.activity)
        compose.activity.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        compose.activity.deleteSharedPreferences("group_activity_" + owner.id)
        compose.activity.deleteSharedPreferences("group_activity_" + member.id)
    } }
    @After fun restore() { compose.runOnUiThread {
        restoreUiTestLanguage(compose.activity)
        compose.activity.deleteSharedPreferences("group_activity_" + owner.id)
        compose.activity.deleteSharedPreferences("group_activity_" + member.id)
    } }
    private fun content(body: @Composable () -> Unit) = compose.setContent {
        MyExpenseAppTheme(darkTheme = true) { AppFeedbackProvider { body() } }
    }
    @Test fun ownerSwipeRemovesOnlyTheirSharedListAndKeepsTheCardExpenseAndOtherAccounts() {
        val prefs = GroupActivityReadState(compose.activity, owner.id)
        var revision by mutableIntStateOf(0)
        val cards = GroupCardState(group.id, cards = listOf(MemberGroupCard(owner.id, "Daily", budgetCents = 10000)))
        content {
            val hidden = remember(revision) { prefs.hiddenSharedBillIds(group.id) }
            GroupDetailsContent(owner, group, listOf(owner, member), emptyList(), listOf(bill), mapOf(bill.id to shares),
                initialTab = 1, groupCards = cards, hiddenSharedBillIds = hidden,
                onRemoveSharedBill = { assertTrue(prefs.hideSharedBill(group, it)); revision++ })
        }
        compose.onNodeWithTag("view-group-bill-" + bill.id).performTouchInput { swipeLeft() }
        compose.onNodeWithTag("view-group-bill-" + bill.id).assertDoesNotExist()
        assertEquals(setOf(bill.id), GroupActivityReadState(compose.activity, owner.id).hiddenSharedBillIds(group.id))
        assertTrue(GroupActivityReadState(compose.activity, member.id).hiddenSharedBillIds(group.id).isEmpty())
        compose.onNodeWithTag("group-tab-0").performClick()
        compose.onNodeWithTag("group-budget-card").performScrollTo().performClick()
        compose.onNodeWithTag("group-card-detail-tab-1").performScrollTo().performClick()
        compose.onNodeWithTag("group-card-expense-" + bill.id).performScrollTo().assertIsDisplayed()
        assertEquals(12.5, bill.amount, .001)
        assertTrue(shares.all { it.isSettled })
    }
    @Test fun memberCannotSwipeOrHoldDeleteEvenWhenARemovalCallbackIsProvided() {
        var removed = 0
        content { GroupDetailsContent(member, group, listOf(owner, member), emptyList(),
            listOf(bill), mapOf(bill.id to shares), initialTab = 1, onRemoveSharedBill = { removed++ }) }
        val row = compose.onNodeWithTag("view-group-bill-" + bill.id)
        row.performTouchInput { swipeLeft() }
        compose.runOnIdle { assertEquals(0, removed) }
        compose.onNodeWithTag("shared-bill-details-" + bill.id).assertDoesNotExist()
        row.performTouchInput { longClick() }
        compose.onNodeWithText("Delete").assertDoesNotExist()
        row.assertIsDisplayed()
        row.performClick()
        compose.onNodeWithText("Members & payments").assertIsDisplayed()
        compose.runOnIdle { assertEquals(0, removed) }
    }
    @Test fun largeGroupStaysCompactUntilTappedAndPaymentsScrollWithOnlySelfEditable() {
        val people = listOf(owner, member) + (1..38).map { AppUser(-99500000L - it, "", "", "Guest " + it) }
        val payments = people.map { ExpenseShare(bill.id, it.id, 2.0, it.id != member.id) }
        var settled: Long? = null
        content { GroupDetailsContent(member, group, people, emptyList(), listOf(bill.copy(amount = 80.0)),
            mapOf(bill.id to payments), initialTab = 1, onSettle = { _, share -> settled = share.userId }) }
        val row = compose.onNodeWithTag("view-group-bill-" + bill.id)
        val rowBounds = row.getUnclippedBoundsInRoot()
        assertTrue("Compact row height: "+(rowBounds.bottom-rowBounds.top),rowBounds.bottom - rowBounds.top < 116.dp)
        compose.onNodeWithText("Guest 38").assertDoesNotExist()
        row.performClick()
        compose.onNodeWithTag("shared-bill-status-" + owner.id).assert(hasClickAction().not())
        compose.onNodeWithTag("shared-bill-status-" + member.id).performClick()
        compose.runOnIdle { assertEquals(member.id, settled) }
        val list = compose.onNodeWithTag("shared-bill-payments")
        val listBounds = list.getUnclippedBoundsInRoot()
        val density=compose.activity.resources.displayMetrics.density
        // Layout constraints round dp to physical pixels; allow one pixel of conversion error.
        assertTrue("Payments viewport height: "+(listBounds.bottom-listBounds.top),
            (listBounds.bottom-listBounds.top).value*density<=kotlin.math.round(300f*density)+1f)
        list.performScrollToNode(hasTestTag("shared-bill-person-" + people.last().id))
        compose.onNodeWithText("Guest 38").assertIsDisplayed()
        compose.onNodeWithTag("shared-bill-status-" + people.last().id, useUnmergedTree = true).assertIsDisplayed()
        compose.onNode(isDialog()).captureToImage().asAndroidBitmap().let { bitmap ->
            File(compose.activity.cacheDir, "shared-bill-details-new.png").outputStream().use {
                bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
            }
        }
    }
    @Test fun aPaidReceiptKeepsItsFrameUntilEveryDebtIsSettled(){
        val doc=SplitBillDocument(receipt=ReceiptDraft(merchant="Dinner",date="22/11/2026",time="7:30 PM",
            subtotal="12.50",total="12.50",items=listOf(ReceiptLineItem("Meal","1","12.50"))).snapshot(owner.id,null,null),
            people=listOf(SplitPerson("user:"+owner.id,owner.name,owner.id),SplitPerson("user:"+member.id,member.name,member.id)))
        val receiptBill=bill.copy(splitBill=doc.toJson())
        var status by mutableStateOf(SplitDebtBillStatus(owner.id,doc.id,true,550))
        content {Column {SharedBillRow(receiptBill,shares,{},debtStatus=status)}}
        compose.onNodeWithTag("unsettled-bill-"+bill.id,useUnmergedTree=true).assertExists()
        compose.onNodeWithText("Not settled").assertExists()
        compose.onNodeWithText("Paid").assertDoesNotExist()
        compose.runOnIdle {status=status.copy(outstandingCents=200)}
        compose.onNodeWithTag("unsettled-bill-"+bill.id,useUnmergedTree=true).assertExists()
        compose.runOnIdle {status=status.copy(outstandingCents=0)}
        compose.onNodeWithTag("unsettled-bill-"+bill.id,useUnmergedTree=true).assertDoesNotExist()
        compose.onNodeWithTag("bill-settled",useUnmergedTree=true).assertExists()
    }
    @Test fun visibilityPreferencesRejectNonOwnersAndWrongGroupsAndDoNotLeakBadges() {
        val ownerPrefs = GroupActivityReadState(compose.activity, owner.id)
        val memberPrefs = GroupActivityReadState(compose.activity, member.id)
        assertThrows(IllegalArgumentException::class.java) { memberPrefs.hideSharedBill(group, bill) }
        assertThrows(IllegalArgumentException::class.java) { ownerPrefs.hideSharedBill(group, bill.copy(groupId = group.id + 1)) }
        val fromMember = bill.copy(paidBy = member.id)
        assertEquals(1, ownerPrefs.unreadBillCount(group.id, listOf(fromMember)))
        assertTrue(ownerPrefs.hideSharedBill(group, fromMember))
        assertFalse(ownerPrefs.hideSharedBill(group, fromMember))
        assertEquals(0, ownerPrefs.unreadBillCount(group.id, listOf(fromMember)))
        assertEquals(1, memberPrefs.unreadBillCount(group.id, listOf(bill)))
        assertTrue(ownerPrefs.hiddenSharedBillIds(group.id + 1).isEmpty())
    }
}
