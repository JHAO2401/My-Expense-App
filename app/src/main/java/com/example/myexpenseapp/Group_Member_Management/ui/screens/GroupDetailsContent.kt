package com.example.myexpenseapp.ui.screens

import com.example.myexpenseapp.ui.components.TextButton
import com.example.myexpenseapp.ui.components.IconButton

import androidx.activity.compose.BackHandler
import kotlinx.coroutines.isActive
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.myexpenseapp.ui.components.mooOnBackground
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.chat.LiveChatSnapshot
import com.example.myexpenseapp.data.entity.*
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.preferences.tr
import com.example.myexpenseapp.ui.components.LocalLiveChat

/** Show group members and their shared expenses. */
@Composable
internal fun GroupDetailsContent(
    user: AppUser, group: Group, members: List<AppUser>, friends: List<AppUser>,
    expenses: List<GroupExpense> = emptyList(), shares: Map<Long, List<ExpenseShare>> = emptyMap(),
    onBack: () -> Unit = {}, onEdit: () -> Unit = {}, onPhoto: () -> Unit = {},
    onInvite: () -> Unit = {}, onAddFriend: (AppUser) -> Unit = {},
    onRemoveMember: (AppUser) -> Unit = {}, onDelete: () -> Unit = {},
    onSettle: (GroupExpense, ExpenseShare) -> Unit = { _, _ -> },
    onCreateBill: () -> Unit = {},
    initialTab: Int = 0, onBillUpdated: () -> Unit = {},
    unreadBills: Boolean = false,onBillsViewed: () -> Unit = {},unreadBillCount: Int = if(unreadBills)1 else 0,
    groupCards: GroupCardState = GroupCardState(), groupCardsLoading: Boolean = false, groupCardsFailed: Boolean = false,
    onRetryGroupCards: () -> Unit = {}, onSaveGroupCard: suspend (MemberGroupCard,String) -> Unit = {_,_->error("Group card settings are unavailable.")},
    onHideGroupCardRecord: suspend (Long?,String,String) -> Unit = {_,_,_->error("Group card records are unavailable.")},
    onSaveGroupOverview: suspend (MemberGroupCard,String)->Unit = {_,_->error("Settings unavailable.")},
    onGroupCardPrivacy: suspend (Long?,Boolean,Boolean,Long,String)->Unit = {_,_,_,_,_->error("Privacy settings unavailable.")},
    hiddenSharedBillIds: Set<Long> = emptySet(),
    onRemoveSharedBill: ((GroupExpense) -> Unit)? = null,
    debtService:com.example.myexpenseapp.data.repository.PersonDebtService?=null,
    initialDebtStatuses:Map<SplitSessionKey,SplitDebtBillStatus>?=null
) {
    HideFloatingNavigation()
    val owner = group.createdBy == user.id
    var tab by rememberSaveable(group.id) { mutableIntStateOf(initialTab.coerceIn(0, 2)) }
    var viewingBill by remember { mutableStateOf<GroupExpense?>(null) }
    var fullBill by remember(viewingBill?.id) { mutableStateOf(false) }
    val visibleBills = expenses.filterNot { it.id in hiddenSharedBillIds }
    val context=androidx.compose.ui.platform.LocalContext.current
    val debtApi=debtService ?: remember(context){com.example.myexpenseapp.data.repository.PersonDebtRepository(context)}
    val debtLifecycle=androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    val debtKeys=remember(visibleBills){visibleBills.mapNotNull {expense->
        expense.splitBill?.splitBillDocument()?.let {SplitSessionKey(it.receipt.userId,it.id)}
    }.distinct()}
    var debtStatuses by remember(user.id,group.id,initialDebtStatuses){mutableStateOf(initialDebtStatuses.orEmpty())}
    var debtFailed by remember {mutableStateOf(false)}
    var debtRefresh by remember {mutableIntStateOf(0)}
    LaunchedEffect(user.id,group.id,debtKeys,tab,debtRefresh,initialDebtStatuses){
        if(tab!=1||debtKeys.isEmpty()||initialDebtStatuses!=null)return@LaunchedEffect
        debtLifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED){
            while(kotlinx.coroutines.currentCoroutineContext().isActive){
                try {debtStatuses=debtApi.billStatuses(debtKeys).associateBy {it.key};debtFailed=false}
                catch(cancelled:kotlinx.coroutines.CancellationException){throw cancelled}
                catch(_:Exception){debtFailed=true}
                kotlinx.coroutines.delay(5_000)
            }
        }
    }
    val chat = LocalLiveChat.current
    val chatState by chat?.state?.collectAsState() ?: remember { mutableStateOf(LiveChatSnapshot()) }
    val onlineMembers = chatState.groupOnline[group.id].orEmpty()
    val latestBillsViewed by rememberUpdatedState(onBillsViewed)
    LaunchedEffect(group.id, tab, expenses) { if (tab == 1) latestBillsViewed() }
    var showingCards by rememberSaveable(group.id) { mutableStateOf(false) }
    var cardMemberId by rememberSaveable(group.id) { mutableStateOf<Long?>(null) }
    var cardExpenses by rememberSaveable(group.id) {mutableStateOf(false)}
    var cardSettings by rememberSaveable(group.id) {mutableStateOf(false)}
    val budgetReport = remember(members,expenses,shares,groupCards) {groupBudgetReport(members,expenses,shares,groupCards)}
    if(showingCards && !groupCardsLoading && !groupCardsFailed) {
        GroupCardsDetailsScreen(user,group,members,expenses,shares,groupCards,cardMemberId,
            onBack = {showingCards=false;cardSettings=false},onSave = onSaveGroupCard,initialExpenses = cardExpenses,onHide = onHideGroupCardRecord,
            initialSettings=cardSettings,onSaveOverview=onSaveGroupOverview,onPrivacy=onGroupCardPrivacy)
        return
    }
    BackHandler(onBack = onBack)
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
        Column(Modifier.fillMaxSize().mooOnBackground().statusBarsPadding().testTag("group-details")) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                BackButton(onClick = onBack)
                RecordActions(tr("Group details", "群组详情"), if (owner) listOf(
                    RecordAction(tr("Edit group", "编辑群组"), ExpenseIcon.Settings, onSelect = onEdit),
                    RecordAction(tr("Delete group", "删除群组"), ExpenseIcon.Delete, destructive = true, onSelect = onDelete)
                ) else emptyList(), modifier = Modifier.weight(1f), tag = "group-details-options") { interaction ->
                    Text(tr("Group details", "群组详情"), interaction.padding(start = 12.dp),
                        style = MaterialTheme.typography.titleLarge)
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box {
                    SocialAvatar(group.id, group.name, group = true, size = 52.dp,
                        modifier = if (owner) Modifier.clickable(onClick = onPhoto).testTag("edit-group-photo") else Modifier)
                    if (owner) Surface(Modifier.align(Alignment.BottomEnd), shape = RoundedCornerShape(7.dp),
                        color = MaterialTheme.colorScheme.primaryContainer) {
                        Icon(Icons.Outlined.PhotoCamera, null, Modifier.padding(3.dp).size(13.dp))
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(group.name, modifier = Modifier.testTag("group-name-heading"),
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val ownerName = if (owner) tr("You", "你") else members.firstOrNull { it.id == group.createdBy }?.name ?: tr("Owner", "群主")
                    Text(tr("${members.size} ${if (members.size == 1) "member" else "members"} · Owner: $ownerName", "${members.size} 位成员 · 群主：$ownerName"),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (owner) IconButton(onClick = onEdit, modifier = Modifier.testTag("rename-group")) {
                    Icon(Icons.Outlined.Edit, tr("Rename group", "重命名群组"), Modifier.size(22.dp))
                }
            }
            Surface(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface) {
                Row(Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    val labels = listOf(tr("Members", "成员"), tr("Shared bills", "分摊账单"), tr("Chat", "聊天"))
                    val icons = listOf(Icons.Outlined.PeopleOutline, Icons.Outlined.ReceiptLong, Icons.Outlined.ChatBubbleOutline)
                    labels.forEachIndexed { index, label ->
                        Surface(onClick = { tab = index }, modifier = Modifier.weight(1f).testTag("group-tab-$index"),
                            shape = RoundedCornerShape(10.dp),
                            color = if (tab == index) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                            contentColor = if (tab == index) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant) {
                            Column(Modifier.padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Box {
                                    Icon(icons[index], null, Modifier.size(18.dp))
                                    if ((index == 1 && unreadBills) || (index == 2 && (chatState.unread[-group.id] ?: 0) > 0)) {
                                        SocialUnreadDot(tr("Unread $label", "$label 有未读内容"),
                                            Modifier.align(Alignment.TopEnd).offset(x = 5.dp, y = (-3).dp)
                                                .testTag("group-tab-unread-$index"),count=if(index==1)unreadBillCount else chatState.unread[-group.id] ?: 0)
                                    }
                                }
                                androidx.compose.foundation.text.BasicText(label,style=MaterialTheme.typography.labelSmall.copy(color=LocalContentColor.current),
                                    maxLines=1,softWrap=false,autoSize=androidx.compose.foundation.text.TextAutoSize.StepBased(
                                        minFontSize=androidx.compose.ui.unit.TextUnit(8f,androidx.compose.ui.unit.TextUnitType.Sp),
                                        maxFontSize=androidx.compose.ui.unit.TextUnit(11f,androidx.compose.ui.unit.TextUnitType.Sp)))
                            }
                        }
                    }
                }
            }
            if (tab == 2) Box(Modifier.weight(1f)) { GroupChatPanel(user, group, members) }
            else LazyColumn(Modifier.weight(1f).fillMaxWidth().navigationBarsPadding(),
                contentPadding = PaddingValues(20.dp, 10.dp, 20.dp, 28.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                if (tab == 0) {
                    item {
                        val chart = budgetReport.memberCards.map {it.name to it.expenseCents}
                        if(groupCardsLoading || groupCardsFailed) {
                            GroupCardPending(groupCardsFailed,onRetryGroupCards)
                        } else GroupBudgetCard(group.id,groupCards.overview?.name ?: group.name,budgetReport.budgetCents,budgetReport.expenseCents,chart,
                            onOpen = {if(!groupCardsLoading && !groupCardsFailed){cardMemberId=null;cardExpenses=false;showingCards=true}},
                            color=groupCards.overview?.color ?: "#7968F2",mediaPath=groupCards.overview?.mediaPath,
                            mediaMime=groupCards.overview?.mediaMimeType,ownerCard=true,
                            moneyHidden=groupCards.moneyHiddenFor(user.id,null,group.createdBy),
                            informationHidden=groupCards.informationHiddenFor(user.id,null,group.createdBy),
                            onLongPress=if(owner)({if(!groupCardsLoading && !groupCardsFailed){cardMemberId=null;cardSettings=true;showingCards=true}}) else null,
                            onOpenExpenses = {if(!groupCardsLoading && !groupCardsFailed){cardMemberId=null;cardExpenses=true;showingCards=true}})
                    }
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            androidx.compose.foundation.text.BasicText(tr("Members","成员"),
                                Modifier.weight(1f).testTag("group-members-heading"),
                                style=MaterialTheme.typography.titleSmall.copy(color=LocalContentColor.current,fontWeight=FontWeight.SemiBold),
                                maxLines=1,softWrap=false,autoSize=androidx.compose.foundation.text.TextAutoSize.StepBased(
                                    minFontSize=androidx.compose.ui.unit.TextUnit(10f,androidx.compose.ui.unit.TextUnitType.Sp),
                                    maxFontSize=androidx.compose.ui.unit.TextUnit(16f,androidx.compose.ui.unit.TextUnitType.Sp)))
                            TextButton(onClick = onInvite, modifier = Modifier.testTag("invite-friends")) {
                                Icon(Icons.Outlined.PersonAddAlt, null, Modifier.size(17.dp))
                                androidx.compose.foundation.text.BasicText(tr("Invite friends","邀请好友"),Modifier.padding(start=5.dp).widthIn(max=130.dp),
                                    style=MaterialTheme.typography.labelLarge.copy(color=LocalContentColor.current),maxLines=1,softWrap=false,
                                    autoSize=androidx.compose.foundation.text.TextAutoSize.StepBased(
                                        minFontSize=androidx.compose.ui.unit.TextUnit(8f,androidx.compose.ui.unit.TextUnitType.Sp),
                                        maxFontSize=androidx.compose.ui.unit.TextUnit(14f,androidx.compose.ui.unit.TextUnitType.Sp)))
                            }
                        }
                    }
                    item {
                        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface) {
                            val hasFriendActions=members.any {person->person.id!=user.id && friends.none {it.id==person.id}}
                            Column(Modifier.padding(horizontal = 14.dp)) {
                                members.forEachIndexed { index, member ->
                                    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Box {
                                            SocialAvatar(member.id, member.name, size = 40.dp)
                                            SocialPresenceDot(member.id in onlineMembers, Modifier.align(Alignment.BottomEnd))
                                        }
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(member.name, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(if (member.id == group.createdBy) tr("Owner", "群主") else tr("Member", "成员"),
                                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Box(Modifier.size(44.dp).combinedClickable(enabled=!groupCardsLoading && !groupCardsFailed,
                                            onClick={cardMemberId=member.id;cardExpenses=false;cardSettings=false;showingCards=true},
                                            onLongClick=if(member.id==user.id)({cardMemberId=member.id;cardSettings=true;showingCards=true}) else null,
                                            onLongClickLabel=tr("Card settings","卡片设置"))
                                            .testTag("member-group-card-"+member.id),contentAlignment=Alignment.Center) {
                                            Icon(Icons.Outlined.CreditCard,tr("Group card for ","群组卡片：")+member.name,
                                                Modifier.size(21.dp).testTag("member-card-icon-"+member.id))
                                        }
                                        if(hasFriendActions) {
                                            if(member.id!=user.id && friends.none {it.id==member.id}) {
                                                IconButton(onClick={onAddFriend(member)},modifier=Modifier.testTag("friend-request-${member.id}")) {
                                                    Icon(Icons.Outlined.PersonAddAlt,tr("Add friend","添加好友"),Modifier.size(20.dp))
                                                }
                                            } else Spacer(Modifier.size(48.dp))
                                        }
                                        if(member.id==group.createdBy)Box(
                                            Modifier.size(48.dp).testTag("member-owner-action"),contentAlignment=Alignment.Center) {
                                            GroupOwnerCrown(Modifier.size(18.dp))
                                        }
                                        else if(owner) {
                                            IconButton(onClick = { onRemoveMember(member) }, modifier = Modifier.testTag("remove-member-${member.id}")) {
                                                Icon(Icons.Outlined.PersonRemove, tr("Remove member", "移除成员"), Modifier.size(20.dp))
                                            }
                                        } else Spacer(Modifier.size(48.dp))
                                    }
                                    if (index < members.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .45f))
                                }
                            }
                        }
                    }

                } else {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(tr("Shared bills", "群组账单"), Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                            CreateActionButton(tr("Add bill", "添加账单"),
                                onCreateBill, tag = "group-add-bill", icon = ExpenseIcon.Bills)
                        }
                    }
                    item {
                        Text(if (owner && onRemoveSharedBill != null) tr("Tap for details · Swipe to remove", "轻点查看 · 滑动移除")
                            else tr("Tap a bill for details", "轻点账单查看详情"),
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (visibleBills.isEmpty()) item { SocialEmptyState(tr("No shared bills yet", "暂无群组账单"),
                        tr("Share a bill with this group's members.", "与群成员一起分摊账单。")) }
                    if(debtFailed)item {
                        TextButton(onClick={debtRefresh++},modifier=Modifier.testTag("retry-bill-settlements")){
                            Text(tr("Could not check settlements. Retry","无法核对结算状态，重试"))
                        }
                    }
                    visibleBills.forEach { expense -> item(key = "expense-${expense.id}") {
                        val key=expense.splitBill?.splitBillDocument()?.let {SplitSessionKey(it.receipt.userId,it.id)}
                        SharedBillRow(expense, shares[expense.id].orEmpty(), onOpen = { viewingBill = expense },
                            onRemove = if (owner && onRemoveSharedBill != null) ({
                                if (group.createdBy == user.id) onRemoveSharedBill(expense)
                            }) else null,debtStatus=debtStatuses[key],
                            settlementChecking=key!=null&&(debtFailed||key !in debtStatuses))
                    } }
                }
            }
        }
    }
    viewingBill?.let { expense ->
        val document = expense.splitBill?.splitBillDocument()
        if (fullBill && document != null) {
            SavedSplitBillDialog(document.copy(paidPeople = shares[expense.id].orEmpty().filter { it.isSettled }.map { "user:" + it.userId }),
                user.id, onClose = { fullBill = false }, groupExpenseId = expense.id,
                onChanged = {debtRefresh++;onBillUpdated()})
        } else SharedBillDetailsDialog(expense, shares[expense.id].orEmpty(), members, user.id,
            onClose = { viewingBill = null },
            onSettle = { share -> if (share.userId == user.id && expense.splitBill == null) onSettle(expense, share) },
            onViewFullBill = if (document != null) ({ fullBill = true }) else null,
            debtStatus=document?.let {debtStatuses[SplitSessionKey(it.receipt.userId,it.id)]})
    }
}
