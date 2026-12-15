package com.example.myexpenseapp.ui.screens

import com.example.myexpenseapp.ui.components.Button
import com.example.myexpenseapp.ui.components.OutlinedButton
import com.example.myexpenseapp.ui.components.TextButton
import com.example.myexpenseapp.ui.components.IconButton
import com.example.myexpenseapp.ui.components.FilterChip

import com.example.myexpenseapp.ui.components.mooOnBackground

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.combinedClickable
import androidx.lifecycle.repeatOnLifecycle
import com.example.myexpenseapp.data.repository.SplitInvitationService
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.LocalActivity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.entity.*
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.preferences.tr
import com.example.myexpenseapp.data.repository.ExpenseRepository
import com.example.myexpenseapp.data.repository.SplitBillRepository
import com.example.myexpenseapp.data.repository.SplitSaveResult
import com.example.myexpenseapp.ui.components.*
import java.io.File
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.example.myexpenseapp.data.repository.SplitSessionService

private data class PendingSplitPercentage(val person: String,val basisPoints: Int,val requestId: String)

/** Store options for opening the split screen. */
internal data class SplitBillOptions(
    val friends: List<AppUser> = emptyList(),
    val groups: List<Group> = emptyList(),
    val members: Map<Long, List<AppUser>> = emptyMap(),
    val wallets: List<Wallet> = emptyList(),
    val groupCards: Map<Long,GroupCardState> = emptyMap()
)

private val splitDocumentSaver = Saver<SplitBillDocument?, String>(
    save = { it?.let(splitBillJson::encodeToString) }, restore = { splitBillJson.decodeFromString<SplitBillDocument>(it) }
)
private val liveSplitSessionSaver = Saver<SplitSession?, String>(
    save = { it?.let(splitBillJson::encodeToString) }, restore = { splitBillJson.decodeFromString<SplitSession>(it) }
)
private val splitPeopleSaver = Saver<List<SplitPerson>, String>(
    save = { splitBillJson.encodeToString(it) }, restore = { splitBillJson.decodeFromString<List<SplitPerson>>(it) }
)

private fun sourceDocument(source: SplitReceiptSource, user: AppUser, people: List<SplitPerson>, groupId: Long?,
    id: String, createdAt: Long): SplitBillDocument {
    val snapshot = source.draft.snapshot(user.id, null, null, reviewed = true)
    val rate = if (AppSettings.hasExchangeRate(source.draft.currency)) AppSettings.convertToBaseCurrency(1.0, source.draft.currency) else 0.0
    return SplitBillDocument(id, snapshot.copy(id = id, savedAt = createdAt),
        people, groupId = groupId,
        exchangeRate = BigDecimal.valueOf(rate).setScale(12, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString())
}

/** Create, share, and confirm a split bill. */
@Composable
internal fun SplitBillScreen(
    user: AppUser,
    onBack: () -> Unit = {},
    onCreateBillSuccess: () -> Unit = {},
    modifier: Modifier = Modifier,
    initialGroupId: Long? = null,
    initialReceipt: SplitReceiptSource? = null,
    backToReceipt: Boolean = false,
    onReceiptChanged: (ReceiptDraft) -> Unit = {},
    onSaved: (Long?) -> Unit = { onCreateBillSuccess() },
    initialOptions: SplitBillOptions? = null,
    persist: (suspend (SplitBillDocument, Wallet, SplitReceiptSource) -> SplitSaveResult)? = null,
    invitationService: SplitInvitationService? = null,
    loadOptions: (suspend () -> SplitBillOptions)? = null,
    initialSession: SplitSession? = null,
    initialJoin: SplitSessionKey? = null,
    sessionService: SplitSessionService? = null,
    personDebtService: com.example.myexpenseapp.data.repository.PersonDebtService? = null
) {
    HideFloatingNavigation()
    val context = LocalContext.current
    val activity = LocalActivity.current
    val repo = remember(context) { ExpenseRepository.getInstance(context) }
    val splitRepo = remember(context) { SplitBillRepository(context) }
    val invitationApi = invitationService ?: splitRepo
    val sessionApi = sessionService ?: splitRepo.takeIf { invitationService == null }
    if (initialJoin != null && sessionApi != null) {
        SplitSessionJoinRoute(user,initialJoin,sessionApi,onBack,onSaved,initialOptions,invitationService,personDebtService)
        return
    }
    val host = initialSession?.ownerId ?: user.id
    val isHost = host == user.id
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()
    val feedback = rememberAppFeedback()
    val billId = rememberSaveable { initialSession?.billId ?: UUID.randomUUID().toString() }
    val createdAt = rememberSaveable { initialSession?.document?.receipt?.savedAt ?: System.currentTimeMillis() }
    var people by rememberSaveable(stateSaver = splitPeopleSaver) { mutableStateOf(initialSession?.document?.people ?: listOf(SplitPerson("user:" + user.id, user.name, user.id))) }
    var selectedGroup by rememberSaveable { mutableStateOf(initialSession?.document?.groupId ?: initialGroupId) }
    var source by rememberSaveable(stateSaver = splitReceiptSourceSaver) {
        mutableStateOf(initialReceipt ?: initialSession?.document?.receipt?.let { SplitReceiptSource(it.splitDraft()) })
    }
    var document by rememberSaveable(stateSaver = splitDocumentSaver) {
        mutableStateOf(initialSession?.document ?: initialReceipt?.let { sourceDocument(it, user, people, initialGroupId, billId, createdAt) })
    }
    var options by remember { mutableStateOf(initialOptions ?: SplitBillOptions()) }
    var walletId by rememberSaveable { mutableStateOf<Long?>(null) }
    var activePerson by rememberSaveable { mutableStateOf("user:" + user.id) }
    var itemIndex by rememberSaveable { mutableStateOf<Int?>(null) }
    var capturing by rememberSaveable { mutableStateOf(false) }
    var editReceipt by remember { mutableStateOf(false) }
    var addPerson by remember { mutableStateOf(false) }
    var groupMenu by remember { mutableStateOf(false) }
    var personActions by remember { mutableStateOf<SplitPerson?>(null) }
    var loanDraft by remember(user.id, billId) { mutableStateOf<SplitPerson?>(null) }
    var lastWalletRefresh by remember {mutableLongStateOf(0L)}
    var confirmSplit by remember { mutableStateOf(false) }
    var summary by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var modeChange by remember { mutableStateOf<Pair<Boolean, Long?>?>(null) }
    var invitations by remember { mutableStateOf(emptyList<SplitBillInvitation>()) }
    var inviteBusy by remember { mutableStateOf(false) }
    var inviteLoadFailed by remember { mutableStateOf(false) }
    var inviteRevision by remember { mutableLongStateOf(0L) }
    var removingPerson by remember { mutableStateOf<SplitPerson?>(null) }
    var liveSession by rememberSaveable(stateSaver=liveSplitSessionSaver) { mutableStateOf(initialSession) }
    val sessionLock = remember { Mutex() }
    var sessionPending by remember { mutableIntStateOf(0) }
    var publishing by remember { mutableStateOf(false) }
    var sessionDenied by remember { mutableStateOf(false) }
    var sessionRows by remember { mutableStateOf(emptyList<SplitSessionListing>()) }
    var sessionListFailed by remember { mutableStateOf(false) }
    var sessionListRetry by remember { mutableIntStateOf(0) }
    var enteringSession by remember { mutableStateOf<SplitSessionKey?>(null) }
    var viewingSession by remember { mutableStateOf<SplitSessionKey?>(null) }
    val callNow by rememberSplitClock(liveSession?.serverNow ?: 0)
    val presenceClient=rememberSaveable(billId) {UUID.randomUUID().toString()}
    var endSession by remember { mutableStateOf(false) }
    var allocationChange by remember {mutableStateOf<SplitAllocationMode?>(null)}
    var pendingPercentages by remember {mutableStateOf(emptyList<PendingSplitPercentage>())}
    val loadState = rememberRemoteContentState(user.id)

    fun projectedPercentages(value: SplitBillDocument): SplitBillDocument =
        pendingPercentages.fold(value){current,edit->
            if(current.allocationMode==SplitAllocationMode.PERCENTAGE && current.people.any {it.id==edit.person}
                && (current.percentages[edit.person] ?: 0)!=edit.basisPoints)
                runCatching {current.withPercentage(edit.person,edit.basisPoints)}.getOrDefault(current) else current
        }
    fun applySession(value: SplitSession) {
        if (value.revision < (liveSession?.revision ?: -1L)) {
            liveSession?.document?.let {document=projectedPercentages(it)}
            return
        }
        liveSession=value
        value.ownPayment?.let { walletId=it.walletId }
        document=projectedPercentages(value.document)
        people=value.document.people
        selectedGroup=value.document.groupId
        source=source?.copy(draft=value.document.receipt.splitDraft()) ?: SplitReceiptSource(value.document.receipt.splitDraft())
        if (people.none { it.id==activePerson }) activePerson="user:"+user.id
    }
    suspend fun publishSession(): SplitSession? {
        val api=sessionApi ?: return null
        return sessionLock.withLock {
            liveSession?.let { return@withLock it }
            val current=document ?: error(tr("Scan or import a receipt before inviting people.","请先扫描或导入收据，再邀请参与者。"))
            current.receipt.requireSplitTimestamp()
            require(current.receipt.amountCheck().matched) {current.receipt.amountCheck().issue?.message.orEmpty()}
            publishing=true
            try {
                val prepared=api.prepare(current,source?.photos.orEmpty(),source?.originals.orEmpty())
                api.publish(prepared,null).also(::applySession)
            } finally { publishing=false }
        }
    }
    suspend fun refreshLive() {
        val current=liveSession ?: return
        sessionApi?.read(current.key)?.let(::applySession)
        val now=android.os.SystemClock.elapsedRealtime()
        if(now-lastWalletRefresh>=5_000){
            lastWalletRefresh=now
            try {sessionApi?.paymentWallets(user.id)?.let {options=options.copy(wallets=it)}}
            catch(cancelled:CancellationException){throw cancelled}
            catch(_:Exception){}
        }
    }
    fun assignItem(index: Int, undo: Boolean) {
        if (publishing || saving || inviteBusy || document?.allocationMode!=SplitAllocationMode.DEFAULT) return
        val person=activePerson
        val current=liveSession
        if(current==null || sessionApi==null) {
            document=document?.let { if(undo) it.undoUnit(index,person) else it.assignUnit(index,person) }
            people=document?.people ?: people
            return
        }
        if(!isHost && person!="user:"+user.id) {
            feedback.error(tr("Choose your own avatar to change your items.","请选择自己的头像，再分配或撤回自己的商品。"));return
        }
        val request=UUID.randomUUID().toString()
        sessionPending++
        scope.launch {
            try { sessionLock.withLock { applySession(sessionApi.assign(current.key,index,person,undo,request)) } }
            catch(cancelled: CancellationException) { throw cancelled }
            catch(error: Exception) {
                feedback.error(error.message ?: tr("Could not update this split.","无法更新这次分账。"))
                runCatching { refreshLive() }
            } finally { sessionPending-- }
        }
    }
    LaunchedEffect(sessionApi, lifecycle, sessionListRetry, document==null, enteringSession) {
        if(sessionApi!=null && document==null && enteringSession==null) lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
            while(isActive) {
                try { sessionRows=sessionApi.sessions();sessionListFailed=false }
                catch(cancelled: CancellationException) { throw cancelled }
                catch(_: Exception) { sessionListFailed=true }
                delay(3_000)
            }
        }
    }
    LaunchedEffect(liveSession?.key,liveSession?.status,sessionDenied,lifecycle) {
        if(liveSession?.status=="open" && !sessionDenied && sessionApi!=null) lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
            while(isActive) {
                try { refreshLive() }
                catch(cancelled: CancellationException) { throw cancelled }
                catch(error: Exception) {
                    if(error.message.orEmpty().contains("unavailable to your account",true)) sessionDenied=true
                }
                delay(1_500)
            }
        }
    }
    LaunchedEffect(liveSession?.key,liveSession?.status,sessionDenied,lifecycle) {
        val key=liveSession?.key
        if(key!=null && liveSession?.status in listOf("open","saved") && !sessionDenied && sessionApi!=null)lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
            try {
                while(isActive) {
                    try {sessionApi.presence(key,presenceClient,true)}
                    catch(cancelled: CancellationException) {throw cancelled}
                    catch(_: Exception) {}
                    delay(5_000)
                }
            } finally {
                withContext(NonCancellable) {runCatching {withTimeout(5_000) {sessionApi.presence(key,presenceClient,false)}}}
            }
        }
    }
    fun startPersonLoan(person: SplitPerson) {
        val current = document ?: return
        if (person.userId == user.id || inviteBusy || saving || publishing || sessionPending > 0) return
        current.validationError()?.let { feedback.error(it); return }
        if (person.id in current.coveredBy) {
            feedback.error(tr("This share already has a payer.", "这部分账单已有代付人。"))
            return
        }
        if (current.totals().none { it.person.id == person.id && it.baseCents > 0 }) {
            feedback.error(tr("This person has no amount to cover.", "这个人的份额为零。"))
            return
        }
        scope.launch {
            inviteBusy=true
            try {
                val shared=publishSession() ?: error(tr("Open a shared split before lending.","请先开启共享分账，再记录借款。"))
                val target=shared.document.people.firstOrNull {it.id==person.id}
                    ?: error(tr("Wait for this person to join the bill.","请等待对方加入分账。"))
                personActions = null
                loanDraft = target
                summary = true
            }catch(cancelled:CancellationException){throw cancelled}
            catch(error:Exception){feedback.error(error.message ?: tr("Could not prepare this loan.","无法准备这笔借款。"))}
            finally {inviteBusy=false}
        }
    }
    fun callPerson(person: SplitPerson) {
        if(person.userId in liveSession?.activePeople.orEmpty()) {
            feedback.error(tr("They are already in this split.","对方已经在这次分账中。"));return
        }
        scope.launch {
            inviteBusy=true
            try {
                if(sessionApi!=null)publishSession()
                invitationApi.remind(billId,checkNotNull(person.userId),document?.receipt?.merchant ?: tr("Split bill","分账"),selectedGroup)
                refreshLive();personActions=null
                feedback.success(tr("Call sent · Rejoin open for 1:00","已提醒 · 重新进入开放 1:00"))
            } catch(cancelled: CancellationException) {throw cancelled}
            catch(error: Exception) {feedback.error(error.message ?: tr("Could not send the reminder.","无法发送提醒。"))}
            finally {inviteBusy=false}
        }
    }
    LaunchedEffect(selectedGroup,loadState.phase) {
        if(isHost && selectedGroup!=null && document!=null && liveSession==null && sessionApi!=null && loadState.phase==RemoteContentPhase.READY) {
            try { publishSession() }
            catch(cancelled: CancellationException) { throw cancelled }
            catch(error: Exception) { feedback.error(error.message ?: tr("Could not share this group split.","无法共享这张群组分账。")) }
        }
    }
    val sourceOnDispose by rememberUpdatedState(source)
    DisposableEffect(Unit) {
        onDispose { if (activity?.isChangingConfigurations != true) sourceOnDispose?.deleteCopies() }
    }
    RemoteLoadEffect(loadState) {
        loadState.load(fetch = {
            initialOptions ?: loadOptions?.invoke() ?: withContext(Dispatchers.IO) {
                coroutineScope {
                    val friends = async { repo.getFriendsByUser(user.id) }
                    val wallets = async { repo.getWalletsByUser(user.id) }
                    val groups = repo.getGroupsByUser(user.id)
                    val members = groups.map { group -> async { group.id to repo.getGroupMembers(group.id) } }.awaitAll().toMap()
                    SplitBillOptions(friends.await(), groups, members, wallets.await())
                }
            }
        }, publish = { value ->
            options = value
            if (walletId == null) walletId = value.wallets.firstOrNull { it.isDefault }?.id ?: value.wallets.firstOrNull()?.id
            val groupId = selectedGroup
            if (liveSession == null && groupId != null && document?.portions.orEmpty().isEmpty()) {
                val accounts = value.members[groupId].orEmpty().sortedBy { if (it.id == user.id) 0 else 1 }
                if (accounts.isNotEmpty()) {
                    people = accounts.map { SplitPerson("user:" + it.id, it.name, it.id) }
                    document = document?.copy(people = people)
                }
            }
        })
    }

    fun update(next: SplitBillDocument) {
        val current=liveSession
        if(pendingPercentages.isNotEmpty()) {feedback.error(tr("Wait for the current change to finish.","请等待当前修改完成。"));return}
        if(current==null || sessionApi==null) { document=next;people=next.people;return }
        if(!isHost) { feedback.error(tr("Only the host can change the receipt or people.","仅发起人可以更改收据或参与者。"));return }
        sessionPending++
        scope.launch {
            try { sessionLock.withLock { applySession(sessionApi.publish(next,current.revision)) } }
            catch(cancelled: CancellationException) { throw cancelled }
            catch(error: Exception) { feedback.error(error.message ?: tr("The split changed. Try again.","分账已更新，请重试。"));runCatching { refreshLive() } }
            finally { sessionPending-- }
        }
    }
    fun changeAllocation(mode: SplitAllocationMode) {
        val current=document ?: return
        if(!isHost || sessionPending>0 || publishing || saving || inviteBusy)return
        if(current.allocationMode!=mode)update(current.withAllocationMode(mode))
        allocationChange=null;itemIndex=null
    }
    fun requestAllocation(mode: SplitAllocationMode) {
        val current=document ?: return
        if(mode==current.allocationMode || !isHost)return
        if(current.portions.isNotEmpty() || current.paidPeople.isNotEmpty() || current.percentages.values.any {it!=0})
            allocationChange=mode
        else changeAllocation(mode)
    }
    fun setPercentage(person: String,basisPoints: Int) {
        val current=document ?: return
        if(publishing || saving || inviteBusy || (!isHost && person!="user:"+user.id))return
        if((current.percentages[person] ?: 0)==basisPoints)return
        val next=try {current.withPercentage(person,basisPoints)}
            catch(_: IllegalArgumentException){feedback.error(tr("The total cannot exceed 100%.","合计不能超过 100%。"));return}
        val session=liveSession
        if(session==null || sessionApi==null){document=next;return}
        val edit=PendingSplitPercentage(person,basisPoints,UUID.randomUUID().toString())
        pendingPercentages=pendingPercentages+edit;document=next;sessionPending++
        scope.launch{
            try{sessionLock.withLock{
                val latest=checkNotNull(liveSession)
                val result=sessionApi.setPercentage(latest.key,person,basisPoints,edit.requestId)
                pendingPercentages=pendingPercentages.filterNot {it.requestId==edit.requestId}
                applySession(result)
            }}
            catch(cancelled: CancellationException){throw cancelled}
            catch(error: Exception){
                pendingPercentages=pendingPercentages.filterNot {it.requestId==edit.requestId}
                feedback.error(if(error.message.orEmpty().contains("split_percent_overflow"))
                    tr("The total cannot exceed 100%.","合计不能超过 100%。")
                    else tr("Could not update the percentage. Review the latest values and try again.","未能更新百分比，请核对最新数值后重试。"))
                runCatching {refreshLive()}
            }finally{
                pendingPercentages=pendingPercentages.filterNot {it.requestId==edit.requestId}
                liveSession?.document?.let {document=projectedPercentages(it)}
                sessionPending--
            }
        }
    }
    fun switchMode(groupId: Long?) {
        selectedGroup = groupId
        people = if (groupId == null) listOf(SplitPerson("user:" + user.id, user.name, user.id))
            else options.members[groupId].orEmpty().sortedBy { if (it.id == user.id) 0 else 1 }
                .map { SplitPerson("user:" + it.id, it.name, it.id) }
        activePerson = "user:" + user.id
        document = document?.let {it.copy(groupId = groupId, people = people).withAllocationMode(it.allocationMode)}
    }
    fun synchronizeInvitations(rows: List<SplitBillInvitation>) {
        invitations = rows
        inviteLoadFailed = false
        if (selectedGroup != null || liveSession != null) return
        val accepted = rows.filter { it.status == "accepted" }.map { SplitPerson("user:" + it.userId, it.name, it.userId) }
        val acceptedIds = accepted.map { it.userId }.toSet()
        val removed = people.filter { it.userId != null && it.userId != user.id && it.userId !in acceptedIds }
        var next = document
        removed.forEach { person -> next = next?.removePerson(person.id) }
        val kept = next?.people ?: people.filterNot { person -> removed.any { it.id == person.id } }
        people = kept + accepted.filter { addition -> kept.none { it.id == addition.id } }
        document = next?.copy(people = people)
        if (people.none { it.id == activePerson }) activePerson = "user:" + user.id
    }
    suspend fun refreshInvitations() {
        val revision = inviteRevision
        val rows = invitationApi.invitations(billId)
        if (revision == inviteRevision && !inviteBusy) synchronizeInvitations(rows)
    }
    LaunchedEffect(billId, selectedGroup, lifecycle, invitationApi) {
        if (isHost && selectedGroup == null) lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
            while (isActive) {
                if (!inviteBusy) try { refreshInvitations() }
                catch (cancelled: CancellationException) { throw cancelled }
                catch (_: Exception) { inviteLoadFailed = true }
                delay(3_000)
            }
        }
    }
    fun requestMode(groupId: Long?) {
        if (groupId == selectedGroup) return
        if(liveSession!=null) { feedback.error(tr("End this shared split before changing its type.","请先结束这次共享分账，再更改类型。"));return }
        if (document?.portions.orEmpty().isNotEmpty() || invitations.any { it.status in listOf("pending", "accepted") })
            modeChange = true to groupId else switchMode(groupId)
    }
    fun changeMode(groupId: Long?) {
        scope.launch {
            inviteBusy = true; inviteRevision++
            try {
                if (invitations.any { it.status in listOf("pending", "accepted") }) invitationApi.cancelInvitations(billId)
                invitations = emptyList()
                switchMode(groupId)
                modeChange = null
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (error: Exception) { feedback.error(error.message ?: tr("Could not cancel the invitations.", "无法取消邀请，请重试。")) }
            finally { inviteBusy = false }
        }
    }
    fun leaveSplit() {
        if (saving || inviteBusy || sessionPending>0 || publishing) return
        if (liveSession!=null) {
            scope.launch {
                sessionPending++
                try {
                    val key=checkNotNull(liveSession).key
                    sessionApi?.presence(key,presenceClient,false)
                    sessionApi?.leave(key);onBack()
                }
                catch(cancelled: CancellationException) {throw cancelled}
                catch(error: Exception) {feedback.error(error.message ?: tr("Could not leave this split. Retry.","无法退出这次分账，请重试。"))}
                finally {sessionPending--}
            }
            return
        }
        if (invitations.none { it.status in listOf("pending", "accepted") }) { onBack(); return }
        scope.launch {
            inviteBusy = true; inviteRevision++
            try { invitationApi.cancelInvitations(billId); onBack() }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (error: Exception) { feedback.error(error.message ?: tr("Could not cancel the invitations.", "无法取消邀请，请重试。")) }
            finally { inviteBusy = false }
        }
    }
    BackHandler(enabled = !capturing) { leaveSplit() }
    fun receiveReceipt(value: SplitReceiptSource) {
        source?.takeIf { it !== value }?.deleteCopies()
        source = value
        document = sourceDocument(value, user, people, selectedGroup, billId, createdAt)
        onReceiptChanged(value.draft)
        capturing = false
    }
    fun coverShare(person: SplitPerson) {
        val shared = liveSession ?: return
        val api = sessionApi ?: return
        if (loanDraft?.id != person.id || sessionPending > 0) return
        sessionPending++
        scope.launch {
            try {
                sessionLock.withLock { applySession(api.coverShare(shared, person.id)) }
                loanDraft = null
                feedback.success(tr("Share covered", "已确认代付"))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                feedback.error(error.message ?: tr("Could not cover this share. Retry.", "暂时无法确认代付，请重试。"))
                runCatching { refreshLive() }
            } finally {
                sessionPending--
            }
        }
    }

    fun confirmLiveCard(confirmed: Boolean) {
        val shared=liveSession ?: return
        val api=sessionApi ?: return
        val needsCard = shared.document.needsPaymentCard("user:" + user.id)
        val card = options.wallets.firstOrNull { needsCard && it.id == walletId && it.userId == user.id }
        if (confirmed && shared.document.groupId == null && needsCard && card == null) {
            feedback.error(tr("Choose your payment card first.","请先选择自己的付款卡片。"));return
        }
        sessionPending++
        scope.launch {
            try {
                sessionLock.withLock {applySession(api.confirmCard(shared,if(shared.document.groupId==null)card?.id else null,confirmed))}
                feedback.success(when {
                    !confirmed -> tr("Confirmation removed.", "已撤销确认。")
                    !needsCard -> tr("Share confirmed.", "份额已确认。")
                    else -> tr("Payment confirmed. Recorded when the bill is saved.", "付款已确认，账单保存时记入所选卡片。")
                })
            } catch(cancelled: CancellationException) {throw cancelled}
            catch(error: Exception) {
                feedback.error(error.message ?: tr("Could not confirm your payment.","无法确认付款，请重试。"))
                runCatching {refreshLive()}
            } finally {sessionPending--}
        }
    }
    fun saveBills() {
        val current = document ?: return
        val receiptSource = source ?: return
        val needsCard = current.needsPaymentCard("user:" + user.id)
        val wallet = options.wallets.firstOrNull { needsCard && it.id == walletId }
        current.receipt.splitTimestampError()?.let { feedback.error(it); return }
        val validation = current.validationError()
        val unpaid=current.unconfirmedPeople()
        if(unpaid.isNotEmpty()) {
            feedback.error(tr("Waiting for payment: ","等待确认付款：")+unpaid.joinToString {it.name});return
        }
        if (invitations.any { it.status == "pending" }) { feedback.error(tr("Wait for the invitation replies, or cancel the pending invitations.", "请等待好友回复，或先取消待处理邀请。")); return }
        if (validation != null) { feedback.error(validation); return }
        if (current.groupId == null && needsCard && wallet == null) { feedback.error(tr("Choose a wallet before saving.", "请选择付款钱包后保存。")); return }
        scope.launch {
            saving = true
            try {
                if (liveSession!=null && sessionApi!=null) {
                    check(isHost)
                    sessionLock.withLock { applySession(sessionApi.saveSession(checkNotNull(liveSession),if(current.groupId==null)wallet?.id else null)) }
                } else if (persist != null) persist(current, checkNotNull(wallet), receiptSource)
                else splitRepo.save(current, wallet, receiptSource.photos.map(::File), receiptSource.originals.map { it?.let(::File) })
                receiptSource.archive?.takeIf { it.transactionId == null }?.let { archive ->
                    try { LocalReceipts.delete(context, archive) }
                    catch (cancelled: CancellationException) { throw cancelled }
                    catch (_: Exception) { /* A history cleanup failure must not make a committed bill save fail. */ }
                }
                feedback.success(if (current.groupId == null) tr("Split bill saved", "分账账单已保存") else tr("Saved to shared bills", "已保存到群组账单"))
                onSaved(current.groupId)
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (error: Exception) { feedback.error(error.message ?: tr("Could not confirm the save. Retry to finish this bill.", "未能确认保存结果，请重试完成这张账单。")) }
            finally { saving = false }
        }
    }

    viewingSession?.let { key ->
        if (sessionApi != null) {
            SplitSessionViewRoute(user, key, sessionApi) { viewingSession = null; sessionListRetry++ }
            return
        }
    }
    enteringSession?.let { key ->
        if(sessionApi!=null) {
            SplitSessionJoinRoute(user,key,sessionApi,{enteringSession=null;sessionListRetry++},onSaved,initialOptions,invitationService,personDebtService)
            return
        }
    }
    if (sessionDenied || liveSession?.status=="closed") {
        Surface(Modifier.fillMaxSize().mooOnBackground(),color=androidx.compose.ui.graphics.Color.Transparent) {
            Column(Modifier.statusBarsPadding().padding(20.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
                BackButton(onClick=onBack)
                Text(tr("This shared split is no longer available.","这次共享分账已结束，或你的参与权限已被取消。"))
            }
        }
        return
    }
    if(liveSession?.status=="saved" && !saving) {
        Surface(Modifier.fillMaxSize().mooOnBackground(),color=androidx.compose.ui.graphics.Color.Transparent) {}
        SavedSplitBillDialog(checkNotNull(liveSession).document,user.id,onClose=::leaveSplit,groupExpenseId=liveSession?.groupExpenseId,
            allowPayment = true, serverNow = liveSession?.serverNow ?: 0)
        return
    }
    if (capturing) {
        ReceiptScannerScreen(user = user, splitCaptureOnly = true, onClose = { capturing = false },
            onReceiptForSplit = ::receiveReceipt)
        return
    }

    Surface(modifier.fillMaxSize().mooOnBackground(), color = androidx.compose.ui.graphics.Color.Transparent) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = ::leaveSplit, enabled = !saving && !inviteBusy && !publishing && sessionPending==0, modifier = Modifier.testTag("split-back")) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, if (backToReceipt) tr("Back to receipt", "返回收据") else tr("Back", "返回"))
                }
                Text(if (backToReceipt) tr("Back to receipt", "返回收据") else tr("Split bill", "分账"),
                    Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                if(isHost && liveSession!=null) TextButton(onClick={endSession=true},enabled=sessionPending==0 && !saving,
                    modifier=Modifier.testTag("end-live-split")) { Text(tr("End split","结束分账")) }
            }
            Box(Modifier.weight(1f)) {
                RemoteContent(loadState, SkeletonLayout.FORM, compact = true) {
                    LazyColumn(Modifier.fillMaxSize().testTag("split-editor"), contentPadding = PaddingValues(20.dp, 8.dp, 20.dp, 24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        if(document==null && sessionApi!=null) item {
                            SplitSessionEntryCards(sessionRows,sessionListFailed,{sessionListRetry++},{enteringSession=it},
                                userId = user.id, onView = { viewingSession = it }, onRemove = { key -> scope.launch {
                                    try {
                                        sessionApi.hideSession(key)
                                        sessionRows = sessionRows.filterNot { it.key == key }
                                        feedback.success(tr("Removed from Recent split", "已从最近分账移除"))
                                    } catch (cancelled: CancellationException) { throw cancelled }
                                    catch (error: Exception) { feedback.error(error.message ?: tr("Could not remove this entry.", "无法移除这条记录。")); sessionListRetry++ }
                                } })
                        }
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                FilterChip(selectedGroup == null, { requestMode(null) }, enabled = isHost && !inviteBusy && liveSession==null,
                                    label = { Text(tr("Custom", "自定义")) }, leadingIcon = { Icon(Icons.Outlined.Tune, null, Modifier.size(18.dp)) },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("split-mode-custom"))
                                FilterChip(selectedGroup != null, { groupMenu = true }, enabled = isHost && !inviteBusy && liveSession==null,
                                    label = { Text(tr("Group", "群组")) }, leadingIcon = { Icon(Icons.Outlined.Groups, null, Modifier.size(18.dp)) },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("split-mode-group"))
                            }
                            options.groups.find { it.id == selectedGroup }?.let { group ->
                                Surface(onClick = { groupMenu = true }, enabled=isHost && liveSession==null, shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
                                    Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.CenterVertically) {
                                        SocialAvatar(group.id, group.name, group = true, size = 40.dp)
                                        Column(Modifier.weight(1f)) {
                                            Text(group.name, fontWeight = FontWeight.Medium)
                                            Text(tr("${people.size} members", "${people.size} 位成员"), style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Icon(Icons.Outlined.ChevronRight, tr("Change group", "更换群组"))
                                    }
                                }
                            }
                        }
                        item {
                            val current = document
                            if (current == null) {
                                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                                    Column(Modifier.fillMaxWidth().padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Icon(Icons.Outlined.DocumentScanner, null, Modifier.size(36.dp), tint = MaterialTheme.colorScheme.primary)
                                        Text(tr("Start with a receipt", "从收据开始"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                        Text(tr("Scan or import photos, review the items, then choose who pays for each one.", "拍照或导入照片，核对商品后再分配给每个人。"),
                                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Button(onClick = { capturing = true }, modifier = Modifier.fillMaxWidth().testTag("scan-split-receipt")) {
                                            Icon(Icons.Outlined.AddAPhoto, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text(tr("Scan / import receipt", "扫描／导入收据"))
                                        }
                                    }
                                }
                            } else {
                                RecordActions(current.receipt.merchant, if (isHost) listOf(
                                    RecordAction(tr("Edit receipt", "编辑收据"), ExpenseIcon.Settings) { editReceipt = true }
                                ) else emptyList(), tag = if (isHost) "edit-split-receipt" else "split-receipt-summary") { interaction ->
                                Surface(modifier = interaction, shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        (source?.photos?.firstOrNull { File(it).isFile } ?: current.receipt.pages.firstOrNull())?.let { path ->
                                            ReceiptImage(fileKey = path, modifier = Modifier.size(72.dp).testTag("split-receipt-preview"), allowZoom = true,
                                                contentDescription = tr("Split receipt photo", "分账收据照片"),
                                                loadFile = { if(path.startsWith("receipt/")) splitRepo.photo(path) else File(path) })
                                        }
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(current.receipt.merchant, fontWeight = FontWeight.SemiBold,
                                                maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.testTag("split-receipt-name"))
                                            Text(splitDisplay(splitMoneyCents(current.receipt.total), current.receipt.currency),
                                                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium,
                                                modifier = Modifier.testTag("split-receipt-total"))
                                            val timestampError = current.receipt.splitTimestampError()
                                            Text(if (timestampError != null) localizedSystemMessage(timestampError, AppSettings.currentLanguage)
                                                else java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT, java.text.DateFormat.SHORT,
                                                    if (AppSettings.currentLanguage == "zh") java.util.Locale.SIMPLIFIED_CHINESE else java.util.Locale.ENGLISH)
                                                    .format(java.util.Date(current.receipt.purchaseDate)),
                                                modifier = Modifier.testTag("split-receipt-timestamp"),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (timestampError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                                            if (timestampError != null && isHost) TextButton(
                                                onClick = { editReceipt = true }, modifier = Modifier.testTag("split-edit-date-time"),
                                                contentPadding = PaddingValues(0.dp)) {
                                                Text(tr("Add date & time", "补充日期和时间"), style = MaterialTheme.typography.labelMedium)
                                            }
                                        }
                                        if (source?.photos.orEmpty().size > 1) Text("+${source!!.photos.size - 1}",
                                            style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                }
                            }
                        }
                        item {
                            val windows=liveSession?.callWindows.orEmpty().filter { (id,until)->
                                until>callNow && id.toLongOrNull() !in liveSession?.activePeople.orEmpty()
                            }
                            if(windows.isNotEmpty())Column(Modifier.fillMaxWidth().padding(bottom=12.dp),
                                verticalArrangement=Arrangement.spacedBy(8.dp)) {
                                windows.forEach { (id,until)->
                                    SplitCallWindow(people.firstOrNull {it.userId?.toString()==id}?.name
                                        ?: invitations.firstOrNull {it.userId.toString()==id}?.name,until,callNow,
                                        Modifier.fillMaxWidth().testTag("call-countdown-"+id))
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(tr("People", "分账人"), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                if (isHost && selectedGroup == null) TextButton(onClick = { addPerson = true }, enabled=sessionPending==0 && !saving && !inviteBusy, modifier = Modifier.testTag("add-split-person-open")) {
                                    Icon(Icons.Outlined.PersonAddAlt, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Add person", "添加"))
                                }
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(vertical = 6.dp)) {
                                items(people, key = { it.id }) { person ->
                                    Surface(shape = RoundedCornerShape(14.dp),
                                        color = if (activePerson == person.id) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, if (activePerson == person.id) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.width(82.dp).testTag("split-person-" + person.id).combinedClickable(
                                            onClick = { activePerson = person.id },
                                            onLongClick = if (person.userId == user.id) null else ({
                                                if(!isHost)startPersonLoan(person)
                                                else if (person.userId == null) removingPerson = person else personActions = person
                                            }))) {
                                        Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            SplitPersonAvatar(person)
                                            Text(if (person.userId == user.id) tr("You", "你") else person.name, maxLines = 1,
                                                overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall)
                                            if(person.userId in liveSession?.activePeople.orEmpty())Text(tr("In split","已进入"),
                                                color=SocialOnline,style=MaterialTheme.typography.labelSmall,
                                                modifier=Modifier.testTag("in-split-"+person.userId))
                                        }
                                    }
                                }
                            }
                            if (selectedGroup == null) {
                                val pending = invitations.filter { it.status == "pending" }
                                if (pending.isNotEmpty()) {
                                    Text(tr("Waiting for replies", "等待回复"), Modifier.padding(top = 10.dp), style = MaterialTheme.typography.labelLarge)
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        items(pending, key = { it.userId }) { invitation ->
                                            val invited = SplitPerson("user:" + invitation.userId, invitation.name, invitation.userId)
                                            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant,
                                                modifier = Modifier.testTag("pending-split-invite-" + invitation.userId)
                                                    .combinedClickable(onClick = { personActions = invited }, onLongClick = { personActions = invited })) {
                                                Row(Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                                    SplitPersonAvatar(invited, size = 30.dp)
                                                    Column {
                                                        Text(invitation.name, style = MaterialTheme.typography.labelMedium)
                                                        Text(tr("Invited", "已邀请"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                if(isHost) Text(tr("Long-press a friend to call them in or remove them.", "长按好友头像可以提醒参与或移出分账。"),
                                    Modifier.padding(vertical = 6.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (inviteLoadFailed) TextButton(onClick = { scope.launch {
                                    try { refreshInvitations() } catch (cancelled: CancellationException) { throw cancelled }
                                    catch (_: Exception) { feedback.error(tr("Could not refresh invitations.", "无法刷新邀请，请重试。")) }
                                } }) { Text(tr("Retry invitations", "重试加载邀请")) }
                            }
                            Text(when(document?.allocationMode){
                                SplitAllocationMode.EQUAL->tr("The full bill is shared equally among all participants.","整张账单会自动平均分摊给所有参与者。")
                                SplitAllocationMode.PERCENTAGE->tr("Enter each person's percentage below. The total must reach 100% before confirming.","在下方填写每人的百分比，合计达到 100% 后才能确认。")
                                else->if(isHost) tr("Choose an avatar, then tap an item once per unit. Tap a completed item to see its assignments.", "选头像后，每点一次商品就加一份；点已打勾的商品查看分配。")
                                    else tr("Choose your avatar and tap items to add your own units. Tap a completed item to view everyone.", "选择自己的头像，点商品分配自己的份数；点已完成的商品查看所有人。")
                            },
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        val current = document
                        if (current != null) {
                            item {
                                val completed = current.receipt.items.indices.count(current::itemComplete)
                                Row(verticalAlignment = Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                                    Text(if(current.allocationMode==SplitAllocationMode.PERCENTAGE)tr("People","分账人") else tr("Items", "商品"),
                                        Modifier.weight(1f),style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold,
                                        maxLines=1,overflow=TextOverflow.Ellipsis)
                                    SplitAllocationPicker(current.allocationMode,isHost && !publishing && !saving && !inviteBusy && sessionPending==0,
                                        ::requestAllocation)
                                }
                                if(current.allocationMode==SplitAllocationMode.PERCENTAGE){
                                    Text(tr("Total: ","合计：")+percentageText(current.percentageTotal().toInt())+"% / 100%",
                                        Modifier.padding(top=8.dp).testTag("split-percentage-total"),style=MaterialTheme.typography.labelLarge)
                                    LinearProgressIndicator(progress={current.percentageTotal().toFloat().div(10000f).coerceIn(0f,1f)},
                                        modifier=Modifier.fillMaxWidth().padding(top=8.dp))
                                }else{
                                    Text("$completed / ${current.receipt.items.size}",style=MaterialTheme.typography.labelLarge,
                                        modifier=Modifier.padding(top=6.dp).testTag("split-progress"))
                                    LinearProgressIndicator(progress = { if (current.receipt.items.isEmpty()) 0f else completed.toFloat() / current.receipt.items.size },
                                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                                }
                            }
                            if(current.allocationMode==SplitAllocationMode.PERCENTAGE){
                                items(current.people,key={it.id}){person->
                                    SplitPercentageRow(current,person,user.id,
                                        enabled=(!publishing && !saving && !inviteBusy && (isHost || person.userId==user.id)),
                                        onChange=::setPercentage)
                                }
                            }else if(current.allocationMode==SplitAllocationMode.EQUAL){
                                items(current.receipt.items.indices.toList(),key={it}){index->SplitEqualReceiptItem(current,index)}
                            }else items(current.receipt.items.indices.toList(), key = { it }) { index ->
                                SplitReceiptItemRow(current, index, activePerson, onClick = {
                                    if (current.itemComplete(index)) itemIndex = index
                                    else try { assignItem(index,false) }
                                    catch (error: IllegalArgumentException) { feedback.error(error.message ?: tr("Could not assign this item.", "无法分配商品。")) }
                                }, onUndo = {
                                    try { assignItem(index,true) }
                                    catch (error: IllegalArgumentException) { feedback.error(error.message ?: tr("Nothing to undo for this avatar.", "此头像没有可撤回的分配。")) }
                                }, enabled=!publishing && !saving && !inviteBusy)
                            }
                        }
                    }
                }
            }
            if (document != null) Button(onClick = {
                val validation = document?.validationError()
                if (invitations.any { it.status == "pending" }) feedback.error(tr("Wait for the invitation replies, or cancel the pending invitations.", "请等待好友回复，或先取消待处理邀请。"))
                else if (validation != null) {
                    feedback.error(validation)
                    if (document?.receipt?.splitTimestampError() != null && isHost) editReceipt = true
                } else confirmSplit = true
            }, enabled = !saving && !inviteBusy && !publishing && sessionPending==0 && loadState.phase == RemoteContentPhase.READY && document?.allocationError(true)==null,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp).heightIn(min = 50.dp).testTag("confirm-split")) {
                Text(tr("Confirm split", "确认分账"), fontWeight = FontWeight.SemiBold)
            }
        }
    }

    allocationChange?.let{mode->
        SocialActionDialog(tr("Change split mode?","更改分摊方式？"),
            tr("This resets item assignments, percentages and payment confirmations.","这会重置商品分配、百分比和付款确认。"),
            Icons.Outlined.Tune,tr("Change","更改"),onConfirm={changeAllocation(mode)},
            onDismiss={allocationChange=null},confirmTag="confirm-allocation-mode")
    }
    if (addPerson) AddSplitPersonDialog(options.friends, people, onAdd = { person ->
        if (people.any { it.userId == null && it.animal == person.animal }) feedback.error(tr("That avatar is already used.", "这个头像已被使用。"))
        else {
            val next=people + person
            if(document!=null) update(checkNotNull(document).copy(people=next,paidPeople=emptyList())) else people=next
        }
    }, onClose = { addPerson = false }, busy = inviteBusy,
        pendingUserIds = invitations.filter { it.status == "pending" }.map { it.userId }.toSet(), onInvite = { friend ->
            scope.launch {
                inviteBusy = true; inviteRevision++
                try {
                    document?.receipt?.requireSplitTimestamp()
                    if(sessionApi!=null) publishSession()
                    invitationApi.invite(billId, friend.id, document?.receipt?.merchant ?: tr("Split bill", "分账"))
                    val rows = invitationApi.invitations(billId)
                    synchronizeInvitations(rows)
                    addPerson = false
                    feedback.success(tr("Invitation sent", "邀请已发送"))
                } catch (cancelled: CancellationException) { throw cancelled }
                catch (error: Exception) { feedback.error(error.message ?: tr("Could not send the invitation.", "无法发送邀请，请重试。")) }
                finally { inviteBusy = false }
            }
        })
    if (groupMenu) SplitGroupPickerDialog(options.groups, options.members, selectedGroup, onChoose = ::requestMode, onClose = { groupMenu = false })
    personActions?.let { person ->
        val inside=person.userId in liveSession?.activePeople.orEmpty()
        SocialActionDialog(person.name,if(inside)tr("They are already in this split.","对方已经在这次分账中。")
            else tr("Send a notification asking them to join the split.","发送通知，提醒对方参与分账。"),
            Icons.Outlined.NotificationsActive,if(inside)tr("In split","已进入分账") else tr("Call in","提醒参与"),
            busy=inviteBusy,confirmTag="call-split-person",confirmEnabled=!inside,
            onDismiss={personActions=null},onConfirm={callPerson(person)}) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SplitPersonAvatar(person); Text(person.name)
                }
                OutlinedButton(onClick={startPersonLoan(person)},
                    enabled=!inviteBusy && document?.people?.any {it.id==person.id}==true,
                    modifier=Modifier.fillMaxWidth().padding(top=12.dp).testTag("lend-split-person")){
                    Icon(Icons.Outlined.Payments,null,Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp));Text(tr("Lend to ", "借给 ") + person.name)
                }
                if (selectedGroup == null) OutlinedButton(onClick = { personActions = null; removingPerson = person },
                    enabled = !inviteBusy, modifier = Modifier.fillMaxWidth().padding(top = 14.dp).testTag("open-remove-split-person")) {
                    Icon(Icons.Outlined.PersonRemove, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(tr("Remove from bill", "移出分账"), color = SocialDestructive)
                }
            }
    }
    removingPerson?.let { person ->
        val pending = invitations.any { it.userId == person.userId && it.status == "pending" }
        SocialActionDialog(if (pending) tr("Cancel invitation?", "取消邀请？") else tr("Remove from bill?", "从这次分账中移除？"),
            if (pending) tr("They will no longer be able to join this bill.", "对方将无法再通过这条邀请加入分账。")
            else tr("Their item assignments will return to unassigned. Your friendship stays unchanged.", "涉及此人的商品会退回待分配，不会删除好友关系。"),
            Icons.Outlined.PersonRemove, if (pending) tr("Cancel invitation", "取消邀请") else tr("Remove", "移除"),
            destructive = true, busy = inviteBusy, confirmTag = "remove-split-person", onDismiss = { removingPerson = null },
            onConfirm = { scope.launch {
                inviteBusy = true; inviteRevision++
                try {
                    person.userId?.let { invitationApi.removeInvitation(billId, it) }
                    val shared=liveSession
                    if(shared!=null && sessionApi!=null) {
                        sessionLock.withLock {
                            if(person.userId!=null) applySession(sessionApi.read(shared.key))
                            else applySession(sessionApi.publish(shared.document.removePerson(person.id),shared.revision))
                        }
                    } else {
                        document = document?.removePerson(person.id)
                        people = document?.people ?: people.filterNot { it.id == person.id }
                    }
                    invitations = invitations.map { if (it.userId == person.userId) it.copy(status = "cancelled") else it }
                    if (activePerson == person.id) activePerson = "user:" + user.id
                    removingPerson = null
                    feedback.success(if (pending) tr("Invitation cancelled", "邀请已取消") else tr("Person removed from this bill", "已从这次分账中移除"))
                } catch (cancelled: CancellationException) { throw cancelled }
                catch (error: Exception) { feedback.error(error.message ?: tr("Could not remove this person.", "无法移除，请重试。")) }
                finally { inviteBusy = false }
            } }) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SplitPersonAvatar(person); Text(person.name)
                }
            }
    }
    modeChange?.let { (_, nextId) ->
        SocialActionDialog(tr("Change bill type?", "更改分账类型？"), tr("This clears item assignments and cancels the Custom invitations.",
            "更改后会清空商品分配，并取消 Custom 邀请。"), Icons.Outlined.Groups, tr("Change", "更改"), busy = inviteBusy,
            onConfirm = { changeMode(nextId) }, onDismiss = { modeChange = null })
    }
    if(endSession) SocialActionDialog(tr("End this split?","结束这次分账？"),
        tr("Everyone will lose access to this unfinished split. Leaving normally keeps it available in Rejoin.","结束后，所有人都无法再进入；普通返回会保留分账，可从 Rejoin 重新进入。"),
        Icons.Outlined.Close,tr("End split","结束分账"),destructive=true,busy=inviteBusy,
        onDismiss={endSession=false},confirmTag="confirm-end-live-split",onConfirm={
            scope.launch {
                inviteBusy=true
                try { sessionApi?.closeSession(billId);endSession=false;onBack() }
                catch(cancelled: CancellationException){throw cancelled}
                catch(error: Exception){feedback.error(error.message ?: tr("Could not end this split.","无法结束分账。"))}
                finally {inviteBusy=false}
            }
        })
    val current = document
    if (current != null) {
        itemIndex?.takeIf { it in current.receipt.items.indices }?.let { index ->
            SplitAssignmentsDialog(current, index, activePerson, onChange = ::update, onClose = { itemIndex = null },
                onUndo={assignItem(index,true)},allowUndo=isHost || activePerson=="user:"+user.id)
        }
        if (confirmSplit) SocialActionDialog(tr("Confirm split bill?", "确认这次分账？"),
            tr("All item quantities are assigned. Review each person's final amount next.", "商品数量已全部分配，下一步核对每人的最终应付金额。"),
            Icons.Outlined.ReceiptLong, tr("Review bills", "核对账单"),
            onConfirm = { confirmSplit = false; summary = true }, onDismiss = { confirmSplit = false }, confirmTag = "review-split-bills")
        if (summary) {
            val ownKey="user:"+user.id
            val reviewed=if(liveSession==null) current else current.copy(paidPeople=
                (current.paidPeople-ownKey) + if(liveSession?.ownPayment?.confirmed==true) listOf(ownKey) else emptyList())
            SplitBillSummaryDialog(reviewed, user.id,
                onClose = { loanDraft = null; summary = false }, busy = saving || sessionPending > 0 || inviteBusy,
                onSave = if (isHost && loanDraft == null) ::saveBills else null, paymentEnabled = true,
                accountPaymentsSelfOnly=liveSession!=null, paymentOnSave=liveSession!=null,
                cardLocked=liveSession?.ownPayment?.confirmed==true,
                onCall=if(isHost) ::callPerson else null,callWindows=liveSession?.callWindows.orEmpty(),
                activePeople=liveSession?.activePeople.orEmpty().toSet(),serverNow=liveSession?.serverNow ?: 0,
                onPersonAction = ::startPersonLoan,
                debtService = personDebtService,
                loanDraft = loanDraft,
                onCoverShare = ::coverShare,
                onCancelCover = { if (sessionPending == 0) loanDraft = null },
                onDebtChanged={result->options=options.copy(wallets=result.wallets);lastWalletRefresh=0},
                wallets = if(current.groupId==null)options.wallets else emptyList(), selectedWalletId = walletId, onWalletSelected = { walletId = it.id },
            initialGroupCards = current.groupId?.let { id->if(initialOptions!=null)options.groupCards[id] ?: GroupCardState(id) else null },
                onPayment = { person, confirmed ->
                    if(liveSession!=null && person.userId==user.id) confirmLiveCard(confirmed)
                    else update(current.copy(paidPeople = if (confirmed) (current.paidPeople + person.id).distinct() else current.paidPeople - person.id))
                })
        }
    }
    if (editReceipt) source?.let { receiptSource ->
        var edited by remember { mutableStateOf(receiptSource.draft) }
        var timestampAttempted by remember { mutableStateOf(edited.splitTimestampError() != null) }
        SocialActionDialog(tr("Edit receipt", "编辑收据"), tr("Saving receipt changes clears the item assignments.", "保存收据修改后需要重新分配商品。"),
            Icons.Outlined.ReceiptLong, tr("Save receipt", "保存收据"),confirmEnabled=edited.amountCheck().matched,onConfirm = {
                timestampAttempted = true
                edited.splitTimestampError()?.let { feedback.error(it); return@SocialActionDialog }
                if(!edited.amountCheck().matched) return@SocialActionDialog
                val revised = receiptSource.copy(draft = edited)
                source = revised
                val changed=sourceDocument(revised,user,people,selectedGroup,billId,createdAt)
                val prepared=changed.copy(receipt=changed.receipt.copy(pages=document?.receipt?.pages.orEmpty(),originalPages=document?.receipt?.originalPages.orEmpty()))
                if(liveSession==null) {document=prepared;onReceiptChanged(edited);editReceipt=false}
                else {
                    val shared=checkNotNull(liveSession)
                    scope.launch {
                        try {sessionLock.withLock {applySession(checkNotNull(sessionApi).publish(prepared,shared.revision))}
                            onReceiptChanged(edited);editReceipt=false
                        } catch(cancelled: CancellationException){throw cancelled}
                        catch(error: Exception){feedback.error(error.message ?: tr("Could not update the receipt.","无法更新收据。"))}
                    }
                }
            }, onDismiss = { editReceipt = false }) {
            ReceiptReviewForm(edited, { edited = it }, emptyList(), null, {}, emptyList(), null, {}, user.id, 0.0,
                false, false, {}, {}, splitOnly = true, showActions = false, showTimestampErrors = timestampAttempted)
        }
    }
}

@Composable
private fun SplitReceiptItemRow(document: SplitBillDocument, index: Int, activePerson: String,
    onClick: () -> Unit, onUndo: () -> Unit, enabled: Boolean = true) {
    val item = document.receipt.items[index]
    val complete = document.itemComplete(index)
    val ownQuantity = document.assignedTo(index, activePerson)
    Surface(onClick = onClick, enabled=enabled, shape = RoundedCornerShape(16.dp),
        color = if (complete) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (complete) SocialOnline.copy(alpha = .4f) else MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().testTag("split-item-" + index)) {
        Row(Modifier.padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(if (complete) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                if (complete) tr("Fully assigned", "已分配完") else tr("Needs assignment", "待分配"),
                Modifier.size(22.dp), tint = if (complete) SocialOnline else MaterialTheme.colorScheme.onSurfaceVariant)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(item.name, fontWeight = FontWeight.Medium)
                Text(document.allocated(index).stripTrailingZeros().toPlainString() + " / " + item.quantity,
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(splitDisplay(splitMoneyCents(item.amount), document.receipt.currency), style = MaterialTheme.typography.labelLarge)
                if (ownQuantity.signum() > 0) Text("+" + ownQuantity.stripTrailingZeros().toPlainString(),
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("split-item-active-quantity-$index"))
            }
            if (ownQuantity.signum() > 0) SplitUndoButton(onClick = onUndo, enabled=enabled,
                modifier = Modifier.testTag("undo-split-item-$index"))
        }
    }
}
