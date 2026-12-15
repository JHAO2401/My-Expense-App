package com.example.myexpenseapp.ui.screens

import com.example.myexpenseapp.ui.components.IconButton
import com.example.myexpenseapp.ui.components.FilterChip

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.myexpenseapp.ui.components.mooOnBackground
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myexpenseapp.data.entity.*
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.preferences.tr
import com.example.myexpenseapp.ui.components.rememberAppFeedback
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Show group and member card details. */
@Composable
internal fun GroupCardsDetailsScreen(user: AppUser,group: Group,members: List<AppUser>,expenses: List<GroupExpense>,
    shares: Map<Long,List<ExpenseShare>>,state: GroupCardState,initialMemberId: Long? = null,
    onBack: () -> Unit,onSave: suspend (MemberGroupCard,String) -> Unit,initialExpenses: Boolean = false,
    onHide: suspend (Long?,String,String)->Unit = {_,_,_->error("Record removal is unavailable.")},
    initialSettings: Boolean = false,onSaveOverview: suspend (MemberGroupCard,String)->Unit = {_,_->error("Settings unavailable.")},
    onPrivacy: suspend (Long?,Boolean,Boolean,Long,String)->Unit = {_,_,_,_,_->error("Privacy settings unavailable.")}) {
    val report=remember(members,expenses,shares,state) {groupBudgetReport(members,expenses,shares,state)}
    var memberId by rememberSaveable(group.id,initialMemberId) {mutableStateOf(initialMemberId)}
    val viewMember=memberId
    val member=report.members.firstOrNull {it.userId==viewMember}
    val own=report.members.firstOrNull {it.userId==user.id}
    val canEdit=viewMember==user.id || viewMember==null && group.createdBy==user.id
    val canDelete=canDeleteGroupCardRecords(user.id,viewMember,group.createdBy)
    val moneyHidden=state.moneyHiddenFor(user.id,viewMember,group.createdBy)
    val infoHidden=state.informationHiddenFor(user.id,viewMember,group.createdBy)
    val card=if(viewMember==null)state.overview else member?.card
    val canManagePrivacy=viewMember==user.id && card!=null
    var privacy by rememberSaveable(group.id,viewMember) {mutableStateOf(false)}
    var editing by rememberSaveable(group.id,initialMemberId) {mutableStateOf(initialSettings || initialMemberId==user.id && own?.card==null)}
    var tab by rememberSaveable(group.id,viewMember) {mutableIntStateOf(if(initialExpenses)1 else 0)}
    val listState=rememberLazyListState()
    val scope=rememberCoroutineScope()
    var viewingExpense by remember {mutableStateOf<GroupExpense?>(null)}
    fun back() {if(memberId!=null && initialMemberId==null)memberId=null else onBack()}
    if(editing && canEdit) {
        GroupCardSettingsScreen(user,group,own,onBack={
            if(own?.card==null && initialMemberId==user.id)onBack() else editing=false
        },onSave=if(viewMember==null)onSaveOverview else onSave,onSaved={editing=false},
            overview=viewMember==null,overviewCard=state.overview,overviewBudgetCents=report.budgetCents,
            overviewExpenseCents=report.expenseCents,overviewMoneyHidden=moneyHidden,overviewInformationHidden=infoHidden)
        return
    }
    BackHandler {back()}
    val hidden=state.hiddenViews[groupCardViewKey(viewMember)] ?: GroupCardHiddenView()
    val visibleExpenses=expenses.sortedByDescending {it.date}.filter {bill->
        (viewMember==null || shares[bill.id].orEmpty().any {it.userId==viewMember && it.amountOwed>0}) &&
            bill.id.toString() !in hidden.expenses
    }
    val events=state.events.filter {(viewMember==null || it.userId==viewMember && it.scope!="group") && it.id !in hidden.activity}.sortedByDescending {it.timestamp}
    Surface(Modifier.fillMaxSize().mooOnBackground(),color=androidx.compose.ui.graphics.Color.Transparent) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=8.dp),verticalAlignment=Alignment.CenterVertically) {
                IconButton(onClick=::back,modifier=Modifier.testTag("group-card-back")) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack,tr("Back","返回"))
                }
                Text(if(member==null)tr("Group overview","群组总览") else member.name,
                    Modifier.weight(1f).padding(start=8.dp),style=MaterialTheme.typography.titleLarge,
                    maxLines=1,overflow=TextOverflow.Ellipsis,fontWeight=FontWeight.Medium)
                if(canManagePrivacy)IconButton(onClick={privacy=true},modifier=Modifier.testTag("group-card-settings")) {
                    Icon(Icons.Outlined.Settings,tr("Privacy settings","隐私设置"))
                }
            }
            LazyColumn(Modifier.fillMaxSize().navigationBarsPadding().testTag("group-card-details"),state=listState,
                contentPadding=PaddingValues(20.dp,8.dp,20.dp,30.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                item {
                    GroupBudgetCard(group.id,card?.name ?: member?.name ?: group.name,
                        member?.budgetCents ?: report.budgetCents,member?.expenseCents ?: report.expenseCents,
                        if(member!=null)groupWeekChart(member.weeklyExpenses) else report.memberCards.map {it.name to it.expenseCents},
                        onOpen={tab=0;if(!infoHidden)scope.launch {listState.animateScrollToItem(2)}},memberId=viewMember,
                        color=card?.color ?: "#7968F2",moneyHidden=moneyHidden,informationHidden=infoHidden,
                        mediaPath=card?.mediaPath,mediaMime=card?.mediaMimeType,ownerCard=viewMember==null || viewMember==group.createdBy,
                        onLongPress=if(canEdit)({editing=true}) else null,
                        onOpenExpenses={tab=1;if(!infoHidden)scope.launch {listState.animateScrollToItem(2)}})
                }
                item {
                    Text(if(viewMember==null)tr("Combined balance of the members' group cards.","成员各自群组卡的余额合计。")
                        else tr("Member card for this group.","成员在这个群组的个人群组卡。"),
                        style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if(viewMember==user.id && member?.card==null)item {
                    CreateActionButton(tr("Add group card","添加群组卡片"),
                        {editing=true},tag="add-own-group-card",fillWidth=true)
                }
                if(infoHidden)item {
                    Surface(Modifier.fillMaxWidth().testTag("group-card-private"),shape=RoundedCornerShape(16.dp),color=MaterialTheme.colorScheme.surface) {
                        Row(Modifier.padding(20.dp),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                            Icon(Icons.Outlined.Lock,null)
                            Text(tr("This card's information is private.","这张卡的资料仅本人可见。"))
                        }
                    }
                }
                if(!infoHidden)item {
                    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        listOf(tr("Overview","概览"),tr("Expenses","消费"),tr("Activity","记录")).forEachIndexed {index,label->
                            FilterChip(tab==index,{tab=index},label={Text(label,maxLines=1)},
                                colors=FilterChipDefaults.filterChipColors(selectedContainerColor=MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor=MaterialTheme.colorScheme.primary),
                                modifier=Modifier.testTag("group-card-detail-tab-$index"))
                        }
                    }
                }
                if(!infoHidden)when(tab) {
                    0 -> if(member!=null)item {GroupBudgetMemberRow(member,onClick={},showArrow=false,moneyHidden=moneyHidden,owner=member.userId==group.createdBy)} else {
                        item {Text(tr("Member cards","成员群组卡"),fontWeight=FontWeight.SemiBold)}
                        items(report.members,key={it.userId}) {person->GroupBudgetMemberRow(person,onClick={memberId=person.userId;tab=0},
                            moneyHidden=state.moneyHiddenFor(user.id,person.userId,group.createdBy),
                            informationHidden=state.informationHiddenFor(user.id,person.userId,group.createdBy),owner=person.userId==group.createdBy)}
                    }
                    1 -> {
                        item {Text(if(canDelete)tr("Expenses · Swipe to delete","消费记录 · 滑动删除") else tr("Expenses","消费记录"),fontWeight=FontWeight.SemiBold)}
                        if(visibleExpenses.isEmpty())item {Text(tr("No expenses in this list.","当前列表没有消费记录。"))}
                        items(visibleExpenses,key={"expense:"+it.id}) {bill->
                            val amount=if(viewMember==null)groupAmountCents(bill.amount) else
                                groupAmountCents(shares[bill.id].orEmpty().filter {it.userId==viewMember}.sumOf {it.amountOwed})
                            GroupCardRecordActions("expense:"+groupCardViewKey(viewMember)+":"+bill.id,
                                enabled=canDelete,onHide={check(canDelete);onHide(viewMember,"expense",bill.id.toString())},
                                onOpen={if(!moneyHidden)viewingExpense=bill}) {modifier->
                                Surface(shape=RoundedCornerShape(16.dp),
                                    color=MaterialTheme.colorScheme.surface,border=BorderStroke(1.dp,MaterialTheme.colorScheme.outlineVariant),
                                    modifier=modifier.fillMaxWidth().testTag("group-card-expense-"+bill.id)) {
                                    Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                                        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                                            Text(bill.description,Modifier.weight(1f),fontWeight=FontWeight.Medium,maxLines=2,overflow=TextOverflow.Ellipsis)
                                            Text(if(moneyHidden)"****" else groupCardAmount(amount),fontWeight=FontWeight.SemiBold)
                                        }
                                        Text(AppSettings.formatDateTime(bill.date,"dd MMM yyyy"),
                                            style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                    2 -> {
                        item {Text(if(canDelete)tr("Activity · Swipe to delete","活动记录 · 滑动删除") else tr("Activity","活动记录"),fontWeight=FontWeight.SemiBold)}
                        if(events.isEmpty())item {Text(tr("No activity in this list.","当前列表没有活动记录。"))}
                        items(events,key={"activity:"+it.id}) {event->
                            GroupCardRecordActions("activity:"+groupCardViewKey(viewMember)+":"+event.id,
                                enabled=canDelete,onHide={check(canDelete);onHide(viewMember,"activity",event.id)}) {modifier->
                                Surface(modifier.testTag("group-card-activity-"+event.id),shape=RoundedCornerShape(16.dp),
                                    color=MaterialTheme.colorScheme.surface,border=BorderStroke(1.dp,MaterialTheme.colorScheme.outlineVariant)) {
                                    Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                                        Text(event.memberName,fontWeight=FontWeight.SemiBold)
                                        Text(when(event.kind) {
                                            "created"->tr("Created a group card","创建了群组卡片")
                                            "budget_updated"->tr("Updated their budget","更新了群组预算")
                                            else->tr("Updated their card design","更新了卡片设计")
                                        },style=MaterialTheme.typography.bodySmall)
                                        if(event.kind !in listOf("design_updated","group_design_updated"))Text(if(moneyHidden || event.moneyHidden)"**** → ****" else groupCardAmount(event.beforeBudgetCents)+" → "+groupCardAmount(event.afterBudgetCents),
                                            color=MaterialTheme.colorScheme.primary,style=MaterialTheme.typography.bodySmall)
                                        Text(AppSettings.formatDateTime(event.timestamp,"dd MMM · h:mm a"),
                                            style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if(privacy && canManagePrivacy)GroupCardPrivacyDialog(card,onDismiss={privacy=false}) {hideMoney,hideInfo,revision,request->
        onPrivacy(user.id,hideMoney,hideInfo,revision,request);privacy=false
    }
    viewingExpense?.let {bill->
        val document=bill.splitBill?.splitBillDocument()
        if(document!=null)SavedSplitBillDialog(document,user.id,{viewingExpense=null},groupExpenseId=bill.id)
        else SocialActionDialog(bill.description,tr("Group expense details","群组消费明细"),Icons.Outlined.ReceiptLong,
            tr("Done","完成"),onConfirm={viewingExpense=null},onDismiss={viewingExpense=null},showCancel=false) {
            Text(groupCardAmount(groupAmountCents(bill.amount)),style=MaterialTheme.typography.headlineSmall)
            shares[bill.id].orEmpty().forEach {share->
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                    Text(report.members.firstOrNull {it.userId==share.userId}?.name ?: tr("Member","成员"),Modifier.weight(1f))
                    Text(groupCardAmount(groupAmountCents(share.amountOwed)))
                }
            }
        }
    }
}

@Composable
private fun GroupCardRecordActions(recordKey: String, enabled: Boolean = true, onHide: suspend () -> Unit,
    onOpen: (() -> Unit)? = null, content: @Composable (Modifier) -> Unit) {
    var busy by remember(recordKey) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val feedback = rememberAppFeedback()
    val actions = if (enabled) listOf(
        RecordAction(tr("Delete", "删除"), ExpenseIcon.Delete, true,
            tr("Remove this record from your current list?", "从你当前的列表中移除这条记录？")) {
            if (!busy) scope.launch {
                busy = true
                try { onHide(); feedback.success(tr("Removed from this list", "已从当前列表移除")) }
                catch (cancelled: CancellationException) { throw cancelled }
                catch (error: Exception) { feedback.error(error.message ?: tr("Could not remove this record. Retry.", "无法移除此记录，请重试。")) }
                finally { busy = false }
            }
        }
    ) else emptyList()
    RecordActions(tr("Record options", "记录操作"), actions, enabled = !busy, onOpen = onOpen,
        onSwipeDelete = if (enabled) actions.firstOrNull()?.onSelect else null, content = content)
}

/** Show one member's group spending summary. */
@Composable
internal fun GroupBudgetMemberRow(member: MemberGroupBudget,onClick: () -> Unit,showArrow: Boolean = true,
    moneyHidden: Boolean = false,informationHidden: Boolean = false,owner: Boolean = false) {
    Surface(onClick = onClick,shape = RoundedCornerShape(16.dp),color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp,MaterialTheme.colorScheme.outlineVariant),modifier = Modifier.fillMaxWidth()
            .testTag("group-budget-member-"+member.userId)) {
        Column(Modifier.padding(16.dp),verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically,horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SocialAvatar(member.userId,member.name,size = 36.dp)
                Text(member.name+(if(!member.currentMember)tr(" · Former member"," · 已退出") else ""),Modifier.weight(1f),
                    fontWeight = FontWeight.Medium,maxLines = 1,overflow = TextOverflow.Ellipsis)
                if(showArrow)Icon(Icons.Outlined.ChevronRight,null)
            }
            if(informationHidden)Text(tr("Private information","私密资料"),style=MaterialTheme.typography.bodySmall)
            else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BudgetFigure(tr("Budget","预算"),if(moneyHidden)"****" else if(member.card==null)tr("Not set","未设置") else groupCardAmount(member.budgetCents),Modifier.weight(1f))
                BudgetFigure(tr("Expenses","消费"),if(moneyHidden)"****" else groupCardAmount(member.expenseCents),Modifier.weight(1f))
                BudgetFigure(tr("Remaining","剩余"),if(moneyHidden)"****" else groupCardAmount(member.remainingCents),Modifier.weight(1f))
            }
        }
    }
}
@Composable
private fun BudgetFigure(label: String,value: String,modifier: Modifier) {
    Column(modifier,verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label,style = MaterialTheme.typography.labelSmall,color = MaterialTheme.colorScheme.onSurfaceVariant)
        androidx.compose.foundation.text.BasicText(value,maxLines = 1,softWrap = false,
            style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurface),
            autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 9.sp,maxFontSize = 13.sp))
    }
}

