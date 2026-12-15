package com.example.myexpenseapp.ui.screens

import com.example.myexpenseapp.ui.components.Button
import com.example.myexpenseapp.ui.components.OutlinedButton
import com.example.myexpenseapp.ui.components.TextButton
import com.example.myexpenseapp.ui.components.IconButton
import com.example.myexpenseapp.ui.components.FilterChip
import com.example.myexpenseapp.ui.components.OutlinedTextField

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myexpenseapp.data.entity.*
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.preferences.tr
import com.example.myexpenseapp.data.repository.SplitBillRepository
import com.example.myexpenseapp.ui.components.AppDialog
import com.example.myexpenseapp.ui.components.MooOnDialogFrame
import com.example.myexpenseapp.ui.components.MooOnDialogArt
import com.example.myexpenseapp.ui.components.rememberAppFeedback
import java.util.UUID
import kotlinx.coroutines.launch
import kotlinx.coroutines.isActive
import androidx.lifecycle.repeatOnLifecycle

internal val guestAnimals = listOf("🐱", "🐶", "🐰", "🐻", "🐼", "🦊", "🐨", "🐯", "🐸", "🐧", "🦁", "🐹",
    "🐭", "🐮", "🐷", "🐵", "🐺", "🐴", "🦄", "🐲", "🐗", "🐻‍❄️", "🦉", "🦆", "🐤", "😺", "😸", "😻", "😽", "🙀")

/** Show the participant's avatar. */
@Composable
internal fun SplitPersonAvatar(person: SplitPerson, modifier: Modifier = Modifier, size: androidx.compose.ui.unit.Dp = 42.dp) {
    if (person.userId != null) SocialAvatar(person.userId, person.name, size = size, modifier = modifier)
    else Surface(modifier.size(size), shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
        SplitAnimalFace(person.animal ?: "🐱", Modifier.fillMaxSize().padding(3.dp), textSize = size.value * .57f)
    }
}

/** Format a split amount in the receipt currency. */
internal fun splitDisplay(cents: Long, currency: String): String =
    AppSettings.formatAmountInCurrency(cents / 100.0, currency)

/** Choose the group for this split bill. */
@Composable
internal fun SplitGroupPickerDialog(groups: List<Group>, members: Map<Long, List<AppUser>>, currentGroupId: Long?,
    onChoose: (Long) -> Unit, onClose: () -> Unit) {
    var selected by remember { mutableStateOf(currentGroupId ?: groups.firstOrNull()?.id) }
    val feedback = rememberAppFeedback()
    SocialActionDialog(tr("Choose a group", "选择群组"),
        tr("Split this receipt with members of one of your groups.", "选择一个群组，与群成员一起分摊这张收据。"),
        Icons.Outlined.Groups, tr("Use this group", "使用这个群组"), onConfirm = {
            val id = selected
            if (id == null) feedback.error(tr("Create a group first.", "请先创建群组。"))
            else { onChoose(id); onClose() }
        }, onDismiss = onClose, confirmTag = "choose-split-group") {
        if (groups.isEmpty()) Text(tr("You have no groups yet.", "你目前还没有群组。"))
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            groups.forEach { group ->
                val chosen = selected == group.id
                Surface(onClick = { selected = group.id }, modifier = Modifier.fillMaxWidth().testTag("split-group-" + group.id),
                    shape = RoundedCornerShape(16.dp),
                    color = if (chosen) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                    border = if (chosen) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null) {
                    Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        SocialAvatar(group.id, group.name, group = true, size = 42.dp)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(group.name, fontWeight = FontWeight.Medium)
                            Text(tr("${members[group.id].orEmpty().size} members", "${members[group.id].orEmpty().size} 位成员"),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(if (chosen) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked, null,
                            tint = if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

/** Choose a person to add to the split. */
@Composable
internal fun AddSplitPersonDialog(friends: List<AppUser>, existing: List<SplitPerson>, onAdd: (SplitPerson) -> Unit,
    onClose: () -> Unit, onInvite: (AppUser) -> Unit = {}, pendingUserIds: Set<Long> = emptySet(), busy: Boolean = false) {
    var guest by remember { mutableStateOf(true) }
    var name by remember { mutableStateOf("") }
    val usedAnimals = existing.mapNotNull { it.animal }.toSet()
    var animal by remember { mutableStateOf(guestAnimals.firstOrNull { it !in usedAnimals }.orEmpty()) }
    var selectedFriend by remember { mutableStateOf<AppUser?>(null) }
    val feedback = rememberAppFeedback()
    SocialActionDialog(tr("Add person", "添加分账人"),
        if (guest) tr("Give your guest a name and an animal avatar.", "填写 Guest 的名字并选择动物头像。")
        else tr("Your friend will join after accepting the invitation in Notifications.", "好友会在通知中收到邀请，接受后才加入分账。"),
        Icons.Outlined.PersonAddAlt, if (guest) tr("Add guest", "添加 Guest") else tr("Send invitation", "发送邀请"), onConfirm = {
            if (guest) {
                if (name.trim().isBlank()) feedback.error(tr("Enter the guest's name.", "请输入 Guest 的名字。"))
                else if (animal.isBlank() || animal in usedAnimals) feedback.error(tr("Choose an available avatar.", "请选择未被使用的头像。"))
                else { onAdd(SplitPerson("guest:" + UUID.randomUUID(), name.trim(), animal = animal)); onClose() }
            } else {
                val friend = selectedFriend
                if (friend == null) feedback.error(tr("Choose a friend.", "请选择一位好友。"))
                else onInvite(friend)
            }
        }, onDismiss = onClose, confirmTag = "add-split-person", busy = busy) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(guest, { guest = true }, enabled = !busy, label = { Text(tr("Guest", "访客")) })
            FilterChip(!guest, { guest = false }, enabled = !busy, label = { Text(tr("Invite friend", "邀请好友")) })
        }
        if (guest) {
            OutlinedTextField(name, { name = it.take(80) }, label = { Text(tr("Name", "名字")) }, singleLine = true, enabled = !busy,
                modifier = Modifier.fillMaxWidth().testTag("guest-name"), shape = RoundedCornerShape(12.dp))
            Text(tr("Choose an animal", "选择动物头像"), Modifier.padding(top = 14.dp), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                guestAnimals.forEach { choice ->
                    val taken = choice in usedAnimals
                    Surface(onClick = { animal = choice }, enabled = !taken && !busy, shape = CircleShape, color = MaterialTheme.colorScheme.surfaceVariant,
                        border = if (animal == choice) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                        modifier = Modifier.size(44.dp).testTag("guest-animal-" + guestAnimals.indexOf(choice))) {
                        Box(contentAlignment = Alignment.Center) {
                            SplitAnimalFace(choice, Modifier.fillMaxSize().padding(5.dp))
                            if (taken) {
                                Surface(Modifier.fillMaxSize(), shape = CircleShape, color = MaterialTheme.colorScheme.surface) {}
                                Icon(Icons.Outlined.Close, tr("Avatar already used", "头像已被使用"), tint = SocialDestructive,
                                    modifier = Modifier.size(26.dp))
                            }
                        }
                    }
                }
            }
        } else {
            val available = friends.filter { account -> existing.none { it.userId == account.id } && account.id !in pendingUserIds }
            if (available.isEmpty()) Text(tr("No more friends available to invite.", "目前没有其他可邀请的好友。"), Modifier.padding(top = 12.dp))
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 250.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(available, key = { it.id }) { friend ->
                    Surface(onClick = { selectedFriend = friend }, enabled = !busy, shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("invite-bill-friend-" + friend.id),
                        color = if (selectedFriend?.id == friend.id) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            SocialAvatar(friend.id, friend.name, size = 36.dp)
                            Text(friend.name, Modifier.weight(1f))
                            if (selectedFriend?.id == friend.id) Icon(Icons.Outlined.CheckCircle, null)
                        }
                    }
                }
            }
        }
    }
}

/** Show which items each person selected. */
@Composable
internal fun SplitAssignmentsDialog(document: SplitBillDocument, itemIndex: Int, activePerson: String,
    onChange: (SplitBillDocument) -> Unit, onClose: () -> Unit, onUndo: (() -> Unit)? = null, allowUndo: Boolean = true) {
    val item = document.receipt.items[itemIndex]
    SocialActionDialog(item.name, tr("Assigned", "已分配") + " · " +
        document.allocated(itemIndex).stripTrailingZeros().toPlainString() + " / " + item.quantity,
        Icons.Outlined.ShoppingBag, tr("Done", "完成"), onConfirm = onClose, onDismiss = onClose, showCancel = false) {
        document.people.forEach { person ->
            val quantity = document.assignedTo(itemIndex, person.id)
            if (quantity.signum() > 0) Row(Modifier.fillMaxWidth().padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                SplitPersonAvatar(person, size = 36.dp)
                Text(person.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("×" + quantity.stripTrailingZeros().toPlainString(), modifier = Modifier.testTag("item-assigned-" + person.id))
                if (person.id == activePerson && allowUndo) SplitUndoButton(onClick = {
                    if(onUndo!=null) onUndo() else onChange(document.undoUnit(itemIndex, activePerson))
                }, modifier = Modifier.testTag("undo-assignment-" + person.id))
            }
        }
    }
}

/** Review each person's final bill amount. */
@Composable
internal fun SplitBillSummaryDialog(document: SplitBillDocument, currentUserId: Long, onClose: () -> Unit,
    busy: Boolean = false, onSave: (() -> Unit)? = null, onPayment: (SplitPerson, Boolean) -> Unit = { _, _ -> },
    wallets: List<Wallet> = emptyList(), selectedWalletId: Long? = null, onWalletSelected: (Wallet) -> Unit = {},
    cardLocked: Boolean = false, paymentEnabled: Boolean = true,
    accountPaymentsSelfOnly: Boolean = false, paymentOnSave: Boolean = false,
    readOnly: Boolean = false, finalConfirmation: Boolean = false,
    initialGroupCards: GroupCardState? = null,
    groupCardService: com.example.myexpenseapp.data.repository.GroupCardService? = null,
    allowGuestConfirmation: Boolean = false,
    serverNow: Long = 0, onCall: ((SplitPerson) -> Unit)? = null, callWindows: Map<String, Long> = emptyMap(),
    activePeople: Set<Long> = emptySet(), onPersonAction: ((SplitPerson) -> Unit)? = null,
    debtService: com.example.myexpenseapp.data.repository.PersonDebtService? = null,
    initialLoans:List<PersonDebtLoan>? = null,
    onDebtChanged:(PersonDebtResult)->Unit = {},
    loanDraft: SplitPerson? = null,
    onCoverShare: (SplitPerson) -> Unit = {},
    onCancelCover: () -> Unit = {}
) {
    val now by rememberSplitClock(serverNow)
    val totals = remember(document) { document.totals() }
    val receiptAmounts=remember(document.receipt) {document.receipt.amountCheck()}
    val unpaid=document.unconfirmedPeople()
    var showUnpaid by remember {mutableStateOf(false)}
    LaunchedEffect(unpaid.isEmpty()) {if(unpaid.isEmpty())showUnpaid=false}
    val own = document.people.firstOrNull { it.userId == currentUserId }
    val draftBorrowerId = loanDraft?.id
    val ownNeedsCard = own?.let { document.needsPaymentCard(it.id, totals) } ?: true
    val ownIndex = totals.indexOfFirst { it.person.userId == currentUserId }.coerceAtLeast(0)
    val draftIndex = totals.indexOfFirst { it.person.id == draftBorrowerId }
    val pager = rememberPagerState(initialPage = if (draftIndex >= 0) draftIndex else ownIndex) { totals.size }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val photoRepo = remember(context) { SplitBillRepository(context) }
    val debtApi=debtService ?: remember(context){com.example.myexpenseapp.data.repository.PersonDebtRepository(context)}
    val lifecycle=androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    var loanRows by remember(document.id,document.receipt.userId,initialLoans){mutableStateOf(initialLoans.orEmpty().filter {
        it.ownerId==document.receipt.userId && it.billId==document.id
    })}
    var loanFailed by remember {mutableStateOf(false)}
    var loanRetry by remember {mutableIntStateOf(0)}
    var settlingPair by androidx.compose.runtime.saveable.rememberSaveable(document.id){mutableStateOf<String?>(null)}

    fun applyDebtResult(result: PersonDebtResult) {
        val updates = result.loans.filter { it.ownerId == document.receipt.userId && it.billId == document.id }
            .associateBy { it.id }
        loanRows = loanRows.filterNot { it.id in updates } + updates.values
        loanRetry++
        onDebtChanged(result)
    }

    LaunchedEffect(document.id,document.receipt.userId,initialLoans,lifecycle,loanRetry){
        if(initialLoans!=null)return@LaunchedEffect
        lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED){
            while(isActive){
                try {loanRows=debtApi.billLoans(SplitSessionKey(document.receipt.userId,document.id));loanFailed=false}
                catch(cancelled:kotlinx.coroutines.CancellationException){throw cancelled}
                catch(_:Exception){loanFailed=true}
                kotlinx.coroutines.delay(5_000)
            }
        }
    }
    val height = with(androidx.compose.ui.platform.LocalDensity.current) {
        androidx.compose.ui.platform.LocalWindowInfo.current.containerSize.height.toDp()
    }
    val maxHeight = minOf(650.dp, height * .86f)
    val groupApi=groupCardService ?: remember(context) {com.example.myexpenseapp.data.repository.GroupCardRepository(context)}
    var groupCards by remember(document.groupId,initialGroupCards) {mutableStateOf(initialGroupCards)}
    var groupLoading by remember(document.groupId) {mutableStateOf(document.groupId!=null && initialGroupCards==null)}
    var groupRetry by remember {mutableIntStateOf(0)}
    var editingGroupCard by remember {mutableStateOf(false)}
    LaunchedEffect(document.groupId,readOnly,groupRetry) {
        val id=document.groupId ?: return@LaunchedEffect
        if(readOnly || !paymentEnabled || initialGroupCards!=null)return@LaunchedEffect
        groupLoading=true
        try {groupCards=groupApi.get(id)}
        catch(cancelled: kotlinx.coroutines.CancellationException) {throw cancelled}
        catch(_: Exception) {groupCards=null}
        finally {groupLoading=false}
    }
    val ownGroupCard=groupCards?.cards?.firstOrNull {it.userId==currentUserId}
    val groupReady = document.groupId == null || !ownNeedsCard || !groupLoading && ownGroupCard != null
    if(editingGroupCard && ownGroupCard==null) {
        val id=checkNotNull(document.groupId)
        val own=document.people.first {it.userId==currentUserId}
        val member=MemberGroupBudget(currentUserId,own.name,true,ownGroupCard,
            groupCards?.expenseCents?.get(currentUserId.toString()) ?: 0L,0)
        AppDialog(onDismissRequest = {editingGroupCard=false}) {
            MooOnDialogFrame(title={Text(tr("Card settings","卡片设置"))},onClose={editingGroupCard=false},
                scrollBody=false,expandBody=true,bodyPadding=0.dp) {
                GroupCardSettingsScreen(AppUser(currentUserId,"","",own.name),Group(id,groupCards?.groupName ?: "Group",document.receipt.userId),
                    member,onBack={editingGroupCard=false},onSave={card,request->
                        groupCards=groupApi.configure(id,currentUserId,card,request)
                    },onSaved={editingGroupCard=false},embedded=true)
            }
        }
        return
    }
    val debtPairs = remember(loanRows) { loanRows.splitDebtPairs().filter { it.remainingCents > 0 } }
    val pairToSettle = debtPairs.firstOrNull { it.key == settlingPair && it.involves(currentUserId) }
    if (pairToSettle != null) {
        DebtSettlementDialog(currentUserId, pairToSettle.other(currentUserId), pairToSettle.lender.userId == currentUserId,
            pairToSettle.remainingCents, debtApi, key = SplitSessionKey(document.receipt.userId, document.id),
            onClose = { settlingPair = null }, onSaved = ::applyDebtResult)
        return
    }
    if(showUnpaid && unpaid.isNotEmpty()) {
        SocialActionDialog(tr("Payments still pending","还有人未确认付款"),
            tr("Everyone must confirm payment before this split can be saved.","全部参与者确认付款后，才能保存分账。"),
            Icons.Outlined.Payments,tr("Back to bills","返回账单"),onConfirm={showUnpaid=false},
            onDismiss={showUnpaid=false},showCancel=false,confirmTag="pending-payments-close") {
            unpaid.forEach {person->
                Row(Modifier.fillMaxWidth().padding(vertical=8.dp).testTag("unpaid-person-"+person.id),
                    verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                    SplitPersonAvatar(person,size=34.dp)
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                        Text(person.name,fontWeight=FontWeight.Medium)
                        Text(splitDisplay(totals.first {it.person.id==person.id}.totalCents,document.receipt.currency),
                            style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if(onCall!=null && person.userId!=null && person.userId!=currentUserId) {
                        TextButton(onClick={onCall(person)},enabled=!busy && person.userId !in activePeople,
                            modifier=Modifier.testTag("call-unpaid-person-"+person.userId)) {
                            Text(if(person.userId in activePeople)tr("In split","已进入") else tr("Call in","提醒参与"))
                        }
                    } else Text(tr("Unpaid","未付款"),style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.error)
                }
            }
        }
        return
    }
    AppDialog(onDismissRequest = { if (!busy) onClose() }) {
        MooOnDialogFrame(title={Text(tr("Split bill","分账账单"),fontWeight=FontWeight.ExtraBold)},
            onClose=onClose,closeEnabled=!busy,art=MooOnDialogArt.RECEIPT_VIEW,
            scrollBody=false,expandBody=true,bodyPadding=0.dp) {
            Column(Modifier.fillMaxSize()) {
                Text(document.receipt.merchant, Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                if(!readOnly && !receiptAmounts.matched)Box(Modifier.padding(horizontal=20.dp)) {ReceiptAmountNotice(receiptAmounts,document.receipt.currency)}
                HorizontalPager(state = pager, modifier = Modifier.fillMaxWidth().weight(1f).testTag("split-bill-pager")) { page ->
                    val total = totals[page]
                    val payer = document.people.firstOrNull { it.id == document.coveredBy[total.person.id] }
                    val payables = document.payableShares(total.person.id, totals)
                    val coveredShares = payables.filter { it.person.id != total.person.id }
                    val payableCents = payables.sumOf { it.totalCents }
                    val paid = total.person.id in document.paidPeople
                    val canConfirm = total.person.userId == currentUserId || (document.groupId == null && document.receipt.userId == currentUserId &&
                        (!accountPaymentsSelfOnly || total.person.userId == null))
                    LazyColumn(Modifier.fillMaxSize().testTag("split-person-bill-" + total.person.id),
                        contentPadding = PaddingValues(20.dp, 10.dp, 20.dp, 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        val callUntil=callWindows[total.person.userId?.toString()]
                        if(onCall!=null && callUntil!=null && callUntil>now && total.person.userId !in activePeople)
                            item {SplitCallWindow(total.person.name,callUntil,now,
                                Modifier.fillMaxWidth().testTag("summary-call-window-"+total.person.userId))}
                        item {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                val personAction = if (onPersonAction != null && total.person.userId != currentUserId && payer == null) {
                                    Modifier.clickable(enabled = !busy, onClickLabel = tr("Lend money", "代付"),
                                        onClick = { onPersonAction(total.person) }).testTag("split-person-money-" + total.person.id)
                                } else Modifier
                                SplitPersonAvatar(total.person, modifier=personAction,size = 48.dp)
                                Column(Modifier.weight(1f)) {
                                    Text(total.person.name + if (total.person.userId == currentUserId) tr(" (You)", "（你）") else "",
                                        fontWeight = FontWeight.SemiBold, modifier = Modifier.testTag("summary-person-" + total.person.id))
                                    if(document.allocationMode!=SplitAllocationMode.DEFAULT)Text(
                                        splitModeLabel(document.allocationMode)+if(document.allocationMode==SplitAllocationMode.PERCENTAGE)
                                            " · "+percentageText(document.percentages[total.person.id] ?: 0)+"%" else "",
                                        style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier=Modifier.testTag("summary-allocation-"+total.person.id))
                                    Text(when {
                                        paid && payer != null -> tr("Share confirmed", "已确认份额")
                                        paid -> tr("Payment confirmed", "已确认付款")
                                        document.coveredBy.isNotEmpty() -> tr("To pay", "实际应付")
                                        else -> tr("Receipt share", "收据份额")
                                    }, style = MaterialTheme.typography.labelSmall,
                                        color = if (paid) SocialOnline else MaterialTheme.colorScheme.onSurfaceVariant)
                                    document.groupCardPayments[total.person.userId?.toString()]?.let {record->
                                        Text(tr("Group card: ","群组卡：")+record.cardName,
                                            style = MaterialTheme.typography.labelSmall,color = MaterialTheme.colorScheme.primary)
                                    }
                                    if(paymentOnSave && total.person.userId==currentUserId && paid && ownNeedsCard) Text(
                                        tr("Recorded when the bill is saved","账单保存时记入所选卡片"),
                                        style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        item {
                            androidx.compose.foundation.text.BasicText(splitDisplay(payableCents, document.receipt.currency),
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface),
                                maxLines = 1, softWrap = false, autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(
                                    minFontSize = 12.sp, maxFontSize = MaterialTheme.typography.headlineMedium.fontSize),
                                modifier = Modifier.testTag("summary-total-" + total.person.id))
                        }
                        if(loanFailed)item {
                            TextButton(onClick={loanRetry++},modifier=Modifier.testTag("split-loans-retry")){
                                Text(tr("Loan details unavailable · Retry","无法加载借款明细 · 重试"))
                            }
                        }
                        if (payer != null) item {
                            Text(tr("Covered by ", "代付人：") + payer.name + " · " + splitDisplay(total.totalCents, document.receipt.currency),
                                style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("split-covered-by-" + total.person.id))
                        }
                        if (loanDraft != null && draftBorrowerId == total.person.id && own != null && payer == null) item {
                            val lender = own
                            val borrower = loanDraft
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth().testTag("split-loan-draft")
                            ) {
                                Row(
                                    Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(lender.name + tr(" lends to ", " 借给 ") + borrower.name,
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.testTag("split-loan-direction"))
                                        Text(splitDisplay(total.totalCents, document.receipt.currency),
                                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.testTag("split-loan-amount"))
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        TextButton(
                                            onClick = onCancelCover,
                                            enabled = !busy,
                                            contentPadding = PaddingValues(horizontal = 8.dp),
                                            modifier = Modifier.heightIn(min = 44.dp).testTag("cancel-split-loan")
                                        ) { Text(tr("Cancel", "取消")) }
                                        Button(
                                            onClick = { onCoverShare(loanDraft) },
                                            enabled = !busy,
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                            modifier = Modifier.heightIn(min = 44.dp).testTag("record-split-loan")
                                        ) { Text(if (busy) tr("Saving…", "保存中…") else tr("Confirm", "确认")) }
                                    }
                                }
                            }
                        }
                        val personDebts = debtPairs.filter { it.borrower.id == total.person.id }
                        if (personDebts.isNotEmpty()) item {
                            SplitPersonLoanDetails(total.person, personDebts, currentUserId, busy || loanDraft != null) {
                                settlingPair = it.key
                            }
                        }
                        coveredShares.forEach { share ->
                            item(key = "covered-" + share.person.id) {
                                Column(
                                    Modifier.fillMaxWidth().testTag("split-covered-items-" + share.person.id),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Text(tr("Paying for ", "代付给 ") + share.person.name, Modifier.weight(1f),
                                            fontWeight = FontWeight.SemiBold)
                                        Text(splitDisplay(share.totalCents, document.receipt.currency))
                                    }
                                    share.itemCents.filterValues { it > 0 }.forEach { (index, cents) ->
                                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            Text(document.receipt.items[index].name, Modifier.weight(1f),
                                                style = MaterialTheme.typography.bodySmall)
                                            Text(splitDisplay(cents, document.receipt.currency),
                                                style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                    if (share.adjustmentCents != 0L) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            Text(tr("Tax, fees & discounts", "税费、附加费与折扣"), Modifier.weight(1f),
                                                style = MaterialTheme.typography.bodySmall)
                                            Text(splitDisplay(share.adjustmentCents, document.receipt.currency),
                                                style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }
                        }
                        total.itemCents.filterValues { it > 0 }.forEach { (index, cents) -> item(key = "item-$index") {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(document.receipt.items[index].name, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                                Text(splitDisplay(cents, document.receipt.currency), style = MaterialTheme.typography.bodySmall)
                            }
                        } }
                        item {
                            HorizontalDivider()
                            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(tr("Tax, fees & discounts", "税费、附加费与折扣"), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                                Text(splitDisplay(total.adjustmentCents, document.receipt.currency), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        if (document.receipt.pages.isNotEmpty()) item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(document.receipt.pages, key = { it }) { path ->
                                    ReceiptImage(fileKey = path, modifier = Modifier.size(64.dp), allowZoom = true,
                                        contentDescription = tr("Split receipt photo", "分账收据照片"), loadFile = { photoRepo.photo(path) })
                                }
                            }
                        }
                        item {
                            val guestAction = allowGuestConfirmation && canConfirm && total.person.userId == null && !paid
                            if (readOnly && !guestAction || finalConfirmation && paid) {
                                Surface(shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, if (paid) SocialOnline.copy(alpha = .6f) else MaterialTheme.colorScheme.outlineVariant),
                                    color = if (paid) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.fillMaxWidth().testTag("saved-payment-status-" + total.person.id)) {
                                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (paid) Icon(Icons.Outlined.CheckCircle, null, Modifier.size(18.dp), tint = SocialOnline)
                                        Text(if (paid) tr("Payment confirmed", "已确认付款") else tr("Unpaid", "未付款"),
                                            style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            } else {
                                OutlinedButton(onClick = { if(receiptAmounts.matched)onPayment(total.person, !paid) },
                                    enabled = !busy && canConfirm && paymentEnabled && receiptAmounts.matched && (total.person.userId!=currentUserId || groupReady),
                                    modifier = Modifier.fillMaxWidth().testTag("confirm-payment-" + total.person.id)) {
                                    Text(when {
                                        !canConfirm -> tr("Only they can confirm payment", "仅本人可以确认付款")
                                        paid && payer != null -> tr("Undo share confirmation", "撤销份额确认")
                                        paid -> tr("Undo payment confirmation", "撤销付款确认")
                                        payer != null && !document.needsPaymentCard(total.person.id, totals) -> tr("Confirm share", "确认份额")
                                        else -> tr("Confirm payment", "确认付款")
                                    })
                                }
                            }
                            if (onCall != null && total.person.userId != null && total.person.userId != currentUserId && !paid) {
                                OutlinedButton(onClick = { onCall(total.person) }, enabled = !busy && total.person.userId !in activePeople,
                                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp).testTag("call-saved-person-" + total.person.userId)) {
                                    Icon(Icons.Outlined.NotificationsActive, null, Modifier.size(17.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(if(total.person.userId in activePeople)tr("In this split","已在分账中") else tr("Call him", "提醒参与"))
                                }
                            }
                        }
                    }
                }
                if (totals.getOrNull(pager.currentPage)?.person?.userId == currentUserId && ownNeedsCard && paymentEnabled && !readOnly &&
                    !(finalConfirmation && totals[pager.currentPage].person.id in document.paidPeople)) {
                    if(document.groupId!=null)SplitGroupCardPanel(currentUserId,groupCards,groupLoading,
                        onAddCard = {if(ownGroupCard==null)editingGroupCard=true},onRetry = {groupRetry++})
                    else SplitPaymentCardPanel(currentUserId, wallets, selectedWalletId, onWalletSelected, busy || cardLocked)
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage - 1) } }, enabled = pager.currentPage > 0 && !busy) {
                        Icon(Icons.Outlined.ChevronLeft, tr("Previous person", "上一位"))
                    }
                    Text("${pager.currentPage + 1} / ${totals.size} · " + tr("Swipe to see everyone", "滑动查看其他人"),
                        Modifier.weight(1f), style = MaterialTheme.typography.labelSmall)
                    IconButton(onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
                        enabled = pager.currentPage < totals.lastIndex && !busy) { Icon(Icons.Outlined.ChevronRight, tr("Next person", "下一位")) }
                }
                if(onSave!=null && unpaid.isNotEmpty())TextButton(onClick={showUnpaid=true},enabled=!busy,
                    modifier=Modifier.fillMaxWidth().padding(horizontal=20.dp).testTag("split-unpaid-reminder")) {
                    Icon(Icons.Outlined.Info,null,Modifier.size(16.dp));Spacer(Modifier.width(6.dp))
                    Text(tr("${unpaid.size} payment(s) still pending","${unpaid.size} 人还未确认付款"),
                        style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.error)
                }
                if (onSave != null) Button(onClick = {if(receiptAmounts.matched) {if(unpaid.isEmpty())onSave() else showUnpaid=true}}, enabled = !busy && groupReady && receiptAmounts.matched,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).heightIn(min = 48.dp).testTag("save-split-bills")) {
                    if (busy) { CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp); Spacer(Modifier.width(10.dp)) }
                    Text(if (busy) tr("Saving…", "保存中…") else tr("Save split", "保存分账"))
                }
            }
        }
    }
}

/** Show a previously saved split bill. */
@Composable
internal fun SavedSplitBillDialog(initialDocument: SplitBillDocument, userId: Long, onClose: () -> Unit,
    groupExpenseId: Long? = null, onChanged: () -> Unit = {}, allowPayment: Boolean = false,
    serverNow: Long = 0) {
    var document by remember(initialDocument) { mutableStateOf(initialDocument) }
    var busy by remember { mutableStateOf(false) }
    var walletLoading by remember { mutableStateOf(true) }
    var wallets by remember { mutableStateOf(emptyList<Wallet>()) }
    var walletId by remember { mutableStateOf<Long?>(null) }
    var recorded by remember { mutableStateOf(false) }
    var callWindows by remember { mutableStateOf(emptyMap<String, Long>()) }
    var callClock by remember { mutableLongStateOf(serverNow) }
    var activePeople by remember {mutableStateOf(emptySet<Long>())}
    val lifecycle=androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    val context = LocalContext.current
    val repo = remember { SplitBillRepository(context) }
    val scope = rememberCoroutineScope()
    val feedback = rememberAppFeedback()
    LaunchedEffect(initialDocument.id, userId, allowPayment) {
        if (!allowPayment || initialDocument.groupId!=null) { walletLoading = false; return@LaunchedEffect }
        walletLoading = true
        try {
            val finance = com.example.myexpenseapp.data.repository.ExpenseRepository.getInstance(context)
            val cards = finance.getWalletsByUser(userId)
            val ownRecord = finance.getTransactionsByUser(userId).firstOrNull {
                it.splitBill?.splitBillDocument()?.id == initialDocument.id
            }
            wallets = cards
            recorded = ownRecord != null
            walletId = ownRecord?.walletId ?: cards.firstOrNull { it.isDefault }?.id ?: cards.firstOrNull()?.id
        } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
        catch (_: Exception) { feedback.error(tr("Could not load payment cards. Reopen the bill to retry.", "无法加载付款卡片，请重新打开账单重试。")) }
        finally { walletLoading = false }
    }
    LaunchedEffect(initialDocument.id,userId,lifecycle) {
        if(document.receipt.userId==userId)lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
            while(kotlinx.coroutines.currentCoroutineContext().isActive) {
                try {
                    val session=repo.read(SplitSessionKey(userId,document.id))
                    callWindows=session.callWindows;callClock=session.serverNow;activePeople=session.activePeople.toSet()
                } catch(cancelled: kotlinx.coroutines.CancellationException) {throw cancelled}
                catch(_: Exception) {}
                kotlinx.coroutines.delay(1_500)
            }
        }
    }
    LaunchedEffect(groupExpenseId, initialDocument.id) {
        if (groupExpenseId != null) {
            busy = true
            try {
                val shares = com.example.myexpenseapp.data.repository.ExpenseRepository.getInstance(context).getExpenseShares(groupExpenseId)
                document = document.copy(paidPeople = shares.filter { it.isSettled }.map { "user:" + it.userId })
            } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (_: Exception) { feedback.error(tr("Could not refresh payment status.", "无法刷新付款状态，请重试。")) }
            finally { busy = false }
        } else {
            busy = true
            try { document = repo.sharedCustomBill(document.id, document.receipt.userId) }
            catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (_: Exception) { feedback.error(tr("Could not refresh this bill.", "无法刷新这张账单，请重试。")) }
            finally { busy = false }
        }
    }
    SplitBillSummaryDialog(document, userId, onClose, busy || walletLoading,
        readOnly = !allowPayment, finalConfirmation = true, accountPaymentsSelfOnly = true,
        allowGuestConfirmation = document.receipt.userId == userId,
        serverNow = callClock, callWindows = callWindows,activePeople=activePeople,
        onDebtChanged={result->wallets=result.wallets;onChanged()},
        onCall = if (document.receipt.userId == userId) ({ person -> scope.launch {
            busy = true
            try {
                repo.remind(document.id, checkNotNull(person.userId), document.receipt.merchant, document.groupId)
                val session = repo.read(SplitSessionKey(userId, document.id))
                callWindows = session.callWindows; callClock = session.serverNow;activePeople=session.activePeople.toSet()
                feedback.success(tr("Call sent · Rejoin open for 1:00", "已提醒 · 重新进入开放 1:00"))
            } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (error: Exception) { feedback.error(error.message ?: tr("Could not send Call.", "无法发送提醒。")) }
            finally { busy = false }
        } }) else null,
        wallets = wallets, selectedWalletId = walletId, onWalletSelected = { walletId = it.id }, cardLocked = recorded,
        onPayment = { person, confirmed ->
        if ((allowPayment || document.receipt.userId == userId && person.userId == null) && confirmed && person.id !in document.paidPeople) scope.launch {
            busy = true
            try {
                val ownCard = if (person.userId == userId && document.groupId==null) walletId else null
                if (person.userId == userId && confirmed && document.groupId==null) checkNotNull(ownCard) {
                    tr("Choose your payment card before confirming.", "请先选择自己的付款卡片。")
                }
                if (groupExpenseId != null) repo.confirmGroupPayment(groupExpenseId, confirmed, ownCard)
                else repo.confirmCustomPayment(document.id, document.receipt.userId, person.id, confirmed, ownCard)
                if (person.userId == userId && confirmed) recorded = true
                document = document.copy(paidPeople = if (confirmed) (document.paidPeople + person.id).distinct() else document.paidPeople - person.id)
                onChanged()
                feedback.success(tr("Payment status saved", "付款状态已保存"))
            } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (error: Exception) { feedback.error(error.message ?: tr("Could not save payment status.", "无法保存付款状态，请重试。")) }
            finally { busy = false }
        }
    })
}
