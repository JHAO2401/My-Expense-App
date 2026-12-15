package com.example.myexpenseapp.ui.screens

import android.content.Intent
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PersonRemove
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.myexpenseapp.ui.components.mooOnBackground
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.myexpenseapp.data.chat.LiveChatSnapshot
import com.example.myexpenseapp.data.chat.SocialRefreshBus
import com.example.myexpenseapp.data.entity.*
import com.example.myexpenseapp.data.preferences.GroupActivityReadState
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.preferences.tr
import com.example.myexpenseapp.data.repository.ExpenseRepository
import com.example.myexpenseapp.data.repository.SocialRepository
import com.example.myexpenseapp.ui.components.*
import com.example.myexpenseapp.ui.theme.ExpenseTheme
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.example.myexpenseapp.data.repository.GroupCardRepository

private data class SocialGroupsSnapshot(
    val groups: List<Group> = emptyList(),
    val members: Map<Long, List<AppUser>> = emptyMap(),
    val expenses: Map<Long, List<GroupExpense>> = emptyMap(),
    val shares: Map<Long, List<ExpenseShare>> = emptyMap(),
    val friends: List<AppUser> = emptyList(),
    val outgoing: List<UserNotification> = emptyList(),
    val notifications: List<UserNotification> = emptyList()
)

/** Manage friends, groups, and shared group information. */
@Composable
fun GroupsScreen(
    user: AppUser, onBack: () -> Unit = {}, onBottomNavItem: (Int) -> Unit = {},
    onScan: () -> Unit = {}, onScanQr: () -> Unit = {}, onReceiptCodeScan: (() -> Unit)? = null,
    openQrScannerRequest: Boolean = false, onQrScannerRequestHandled: () -> Unit = {},
    modifier: Modifier = Modifier,
    initialGroupId: Long? = null, onInitialGroupHandled: () -> Unit = {},
    onSplitSaved: (Long?) -> Unit = {}
) {
    ExpenseTheme {
        val context = LocalContext.current
        val repo = remember(context) { ExpenseRepository.getInstance(context) }
        val social = remember { SocialRepository() }
        val splitRepo = remember(context) { com.example.myexpenseapp.data.repository.SplitBillRepository(context) }
        val cardRepo = remember(context) { GroupCardRepository(context) }
        val cardLock = remember { Mutex() }
        var cardStates by remember(user.id) { mutableStateOf(emptyMap<Long,GroupCardState>()) }
        var cardFailures by remember(user.id) { mutableStateOf(emptySet<Long>()) }
        var cardRetry by remember { mutableIntStateOf(0) }
        val scope = rememberCoroutineScope()
        val feedback = rememberAppFeedback()
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        val chat = LocalLiveChat.current
        val chatState by chat?.state?.collectAsState() ?: remember { mutableStateOf(LiveChatSnapshot()) }
        var snapshot by remember(user.id) { mutableStateOf(SocialGroupsSnapshot()) }
        val groupReads = remember(context, user.id) { GroupActivityReadState(context, user.id) }
        var billsReadRevision by remember(user.id) { mutableIntStateOf(0) }
        val unreadBillCounts=remember(snapshot.expenses,billsReadRevision,groupReads) {
            snapshot.expenses.mapValues {(id,expenses)->groupReads.unreadBillCount(id,expenses)}.filterValues {it>0}
        }
        val unreadBillGroups=unreadBillCounts.keys
        var selectedId by rememberSaveable(user.id) { mutableStateOf(initialGroupId) }
        var sharedBillsInitialGroup by rememberSaveable(user.id) { mutableStateOf(initialGroupId) }
        LaunchedEffect(initialGroupId) {
            if (initialGroupId != null) {
                selectedId = initialGroupId
                sharedBillsInitialGroup = initialGroupId
                onInitialGroupHandled()
            }
        }
        var chattingWith by remember(user.id) { mutableStateOf<AppUser?>(null) }
        var showAddFriend by remember { mutableStateOf(false) }
        var sharedBillGroup by remember { mutableStateOf<Long?>(null) }
        var friendSearchRevision by remember { mutableLongStateOf(0L) }
        var showCreate by remember { mutableStateOf(false) }
        var showEdit by remember { mutableStateOf(false) }
        var showInvite by remember { mutableStateOf(false) }
        var showPhoto by remember { mutableStateOf(false) }
        var showScanner by remember { mutableStateOf(false) }
        var showNotifications by remember { mutableStateOf(false) }
        var busy by remember { mutableStateOf(false) }
        var deletingGroup by remember { mutableStateOf<Group?>(null) }
        var removingMember by remember { mutableStateOf<AppUser?>(null) }
        var leavingGroup by remember { mutableStateOf<Group?>(null) }
        var removingFriend by remember { mutableStateOf<AppUser?>(null) }
        val removalGroupId = deletingGroup?.id ?: leavingGroup?.id
        var removalCheck by remember(user.id, removalGroupId) { mutableStateOf(GroupRemovalCheck.CHECKING) }
        var removalRetry by remember { mutableIntStateOf(0) }
        LaunchedEffect(user.id, removalGroupId, removalRetry, lifecycle) {
            val groupId = removalGroupId ?: return@LaunchedEffect
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                removalCheck = GroupRemovalCheck.CHECKING
                while (isActive) {
                    try {
                        removalCheck = if (withContext(Dispatchers.IO) { social.groupRemovalBlocked(groupId) })
                            GroupRemovalCheck.BLOCKED else GroupRemovalCheck.READY
                    } catch (cancelled: CancellationException) { throw cancelled }
                    catch (_: Exception) { removalCheck = GroupRemovalCheck.FAILED }
                    delay(5_000)
                }
            }
        }
        val removingMemberId = removingMember?.id
        var memberRemovalCheck by remember(user.id, selectedId, removingMemberId) {
            mutableStateOf(GroupRemovalCheck.CHECKING)
        }
        var memberRemovalRetry by remember { mutableIntStateOf(0) }
        LaunchedEffect(user.id, selectedId, removingMemberId, memberRemovalRetry, lifecycle) {
            val groupId = selectedId ?: return@LaunchedEffect
            val memberId = removingMemberId ?: return@LaunchedEffect
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                memberRemovalCheck = GroupRemovalCheck.CHECKING
                while (isActive) {
                    try {
                        memberRemovalCheck = if (withContext(Dispatchers.IO) { repo.memberRemovalBlocked(groupId, memberId) })
                            GroupRemovalCheck.BLOCKED else GroupRemovalCheck.READY
                    } catch (cancelled: CancellationException) { throw cancelled }
                    catch (_: Exception) { memberRemovalCheck = GroupRemovalCheck.FAILED }
                    delay(5_000)
                }
            }
        }
        val selected = snapshot.groups.firstOrNull { it.id == selectedId }
        // Keep group details out of the main navigation even while their data is loading.
        if (selectedId != null) HideFloatingNavigation()
        val loadState = rememberRemoteContentState(user.id)

        suspend fun refreshGroups() {
            loadState.load(fetch = {
                withContext(Dispatchers.IO) {
                    coroutineScope {
                        val friends = async { repo.getFriendsByUser(user.id) }
                        val notices = async { repo.getUserNotifications(user.id) }
                        val outgoing = async {
                            try { social.outgoing(user.id) }
                            catch (cancelled: CancellationException) { throw cancelled }
                            catch (_: Exception) { emptyList() } // Optional metadata; mutations never fake a server success.
                        }
                        val groups = repo.getGroupsByUser(user.id)
                        val members = groups.map { group -> async { group.id to repo.getGroupMembers(group.id) } }.awaitAll().toMap()
                        val expenses = groups.map { group -> async { group.id to repo.getGroupExpenses(group.id) } }.awaitAll().toMap()
                        val shares = expenses.values.flatten().map { expense ->
                            async { expense.id to repo.getExpenseShares(expense.id) }
                        }.awaitAll().toMap()
                        SocialGroupsSnapshot(groups, members, expenses, shares, friends.await(), outgoing.await(), notices.await())
                    }
                }
            }, publish = { snapshot = it })
        }
        RemoteLoadEffect(loadState) { refreshGroups() }
        LaunchedEffect(user.id,selectedId,lifecycle,cardRetry) {
            val groupId = selectedId ?: return@LaunchedEffect
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while(isActive) {
                    try { cardLock.withLock {
                        val fresh = cardRepo.get(groupId)
                        cardStates = cardStates + (groupId to fresh)
                        cardFailures = cardFailures - groupId
                    } } catch(cancelled: CancellationException) {throw cancelled}
                    catch(error: Exception) {
                        val revoked = error is io.github.jan.supabase.postgrest.exception.PostgrestRestException && error.code=="42501"
                        if(revoked)cardStates=cardStates-groupId
                        if(groupId !in cardStates)cardFailures=cardFailures+groupId
                    }
                    delay(5_000)
                }
            }
        }
        LaunchedEffect(user.id, lifecycle) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { SocialRefreshBus.changes.collect { if (it > 0) refreshGroups() } }
                launch {
                    while (isActive) {
                        delay(20_000)
                        try {
                            val before = snapshot
                            val groupIds = before.groups.map { it.id }.toSet()
                            val (notifications, expenses, shares) = withContext(Dispatchers.IO) {
                                coroutineScope {
                                    val notices = async { repo.getUserNotifications(user.id) }
                                    val bills = groupIds.map { id -> async { id to repo.getGroupExpenses(id) } }.awaitAll().toMap()
                                    val parts = bills.values.flatten().map { bill ->
                                        async { bill.id to repo.getExpenseShares(bill.id) }
                                    }.awaitAll().toMap()
                                    Triple(notices.await(), bills, parts)
                                }
                            }
                            // A completed foreground refresh or mutation takes priority over this background poll.
                            if (snapshot === before) snapshot = before.copy(
                                notifications = notifications, expenses = expenses, shares = shares)
                        } catch (cancelled: CancellationException) { throw cancelled }
                        catch (_: Exception) { }
                    }
                }
            }
        }
        fun work(success: String, action: suspend () -> Unit) {
            if (busy) return
            scope.launch {
                busy = true
                try { action(); feedback.success(success); SocialRefreshBus.refresh() }
                catch (cancelled: CancellationException) { throw cancelled }
                catch (error: Exception) {
                    if (error is GroupSplitInProgress) removalCheck = GroupRemovalCheck.BLOCKED
                    if (error is GroupMemberHasBalance) memberRemovalCheck = GroupRemovalCheck.BLOCKED
                    feedback.error(error.message ?: tr("Could not complete this action. Please retry.", "操作未完成，请重试。"))
                } finally { busy = false }
            }
        }
        fun requestFriendById(id: Long) {
            work(tr("Friend request sent", "好友申请已发送")) {
                withContext(Dispatchers.IO) { social.requestFriend(id) }
                friendSearchRevision++
            }
        }
        fun requestFriend(email: String) {
            work(tr("Friend request sent", "好友申请已发送")) {
                val target = withContext(Dispatchers.IO) { repo.getUserByEmail(email) }
                    ?: error(tr("No account was found for this email.", "找不到这个邮箱对应的账号。"))
                check(target.id != user.id) { tr("You cannot add yourself.", "不能添加自己为好友。") }
                check(snapshot.friends.none { it.id == target.id }) { tr("You are already friends.", "你们已经是好友。") }
                withContext(Dispatchers.IO) { social.requestFriend(target.id) }
                showAddFriend = false
            }
        }
        LaunchedEffect(openQrScannerRequest) {
            if (openQrScannerRequest) { showScanner = true; onQrScannerRequestHandled() }
        }
        val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            val group = selected
            if (uri != null && group?.createdBy == user.id) {
                runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                work(tr("Group photo updated", "群组头像已更新")) {
                    AppSettings.saveGroupAvatarMedia(context, group.id, uri, context.contentResolver.getType(uri))
                    showPhoto = false
                }
            }
        }
        if (showScanner) {
            BackHandler { showScanner = false }
            FriendQrScannerScreen(onBack = { showScanner = false }, onQrRead = { raw ->
                showScanner = false
                val email = parseFriendQrEmail(raw)
                if (email == null) feedback.error(tr("This is not a MyExpense friend QR.", "这不是 MyExpense 好友二维码。"))
                else requestFriend(email)
            })
        } else if (sharedBillGroup != null) {
            SplitBillScreen(user, initialGroupId = sharedBillGroup,
                onBack = { sharedBillGroup = null },
                onSaved = { targetGroup ->
                    sharedBillsInitialGroup = targetGroup
                    sharedBillGroup = null
                    if (targetGroup == null) onSplitSaved(null)
                    else { selectedId = targetGroup; SocialRefreshBus.refresh() }
                })
        } else if (showAddFriend) {
            AddFriendScreen(busy, onBack = { showAddFriend = false }, onScan = { showScanner = true },
                onNotifications = { showNotifications = true }, onRequest = ::requestFriendById,
                search = { social.searchPeople(it) }, refreshKey = friendSearchRevision)
        } else if (showCreate) {
            CreateGroupScreen(snapshot.friends, busy, onBack = { showCreate = false }, onCreate = { name, friends, avatar ->
                work(tr("Group created; selected friends have been invited", "群组已创建，已向所选好友发出邀请")) {
                    val id = withContext(Dispatchers.IO) { social.createGroup(name, friends) }
                    showCreate = false
                    selectedId = id
                    try { AppSettings.setGroupAvatarPreset(context, id, avatar) }
                    catch (cancelled: CancellationException) { throw cancelled }
                    catch (_: Exception) { feedback.error(tr("Group created. You can retry its photo from Edit.", "群组已创建，可以在编辑中重新设置头像。")) }
                }
            })
        } else if (chattingWith != null) {
            FriendChatScreen(user, chattingWith!!, onBack = { chattingWith = null })
        } else {
            Box(modifier.fillMaxSize().mooOnBackground()) {
                RemoteContent(loadState, waitForMedia = true, onBack = onBack) {
                    if (selected != null) {
                        GroupDetailsContent(
                            user, selected, snapshot.members[selected.id].orEmpty(), snapshot.friends,
                            snapshot.expenses[selected.id].orEmpty(), snapshot.shares,
                            initialTab = if (sharedBillsInitialGroup == selected.id) 1 else 0,
                            hiddenSharedBillIds = groupReads.hiddenSharedBillIds(selected.id),
                            onRemoveSharedBill = { bill ->
                                if (selected.createdBy == user.id && groupReads.hideSharedBill(selected, bill)) {
                                    billsReadRevision++
                                    feedback.success(tr("Removed from your list", "已从你的列表移除"))
                                }
                            },
                            groupCards = cardStates[selected.id] ?: GroupCardState(selected.id),
                            groupCardsLoading = selected.id !in cardStates && selected.id !in cardFailures,
                            groupCardsFailed = selected.id in cardFailures,
                            onRetryGroupCards = {cardFailures=cardFailures-selected.id;cardRetry++},
                            onSaveGroupCard = {card,requestId ->
                                check(card.userId==user.id)
                                cardLock.withLock {
                                    val fresh = cardRepo.configure(selected.id,user.id,card,requestId)
                                    cardStates = cardStates + (selected.id to fresh)
                                    cardFailures = cardFailures - selected.id
                                }
                            },
                            onSaveGroupOverview = {card,requestId->
                                check(selected.createdBy==user.id)
                                cardLock.withLock {
                                    val fresh=cardRepo.configure(selected.id,null,card,requestId)
                                    cardStates=cardStates+(selected.id to fresh);cardFailures=cardFailures-selected.id
                                }
                            },
                            onGroupCardPrivacy = {memberId,hideMoney,hideInformation,revision,requestId->
                                check(memberId==user.id) {"Only change privacy for your own member card."}
                                cardLock.withLock {
                                    val fresh=cardRepo.privacy(selected.id,memberId,hideMoney,hideInformation,revision,requestId)
                                    cardStates=cardStates+(selected.id to fresh);cardFailures=cardFailures-selected.id
                                }
                            },
                            onHideGroupCardRecord = {memberId,kind,recordId ->
                                check(canDeleteGroupCardRecords(user.id,memberId,selected.createdBy))
                                cardLock.withLock {
                                    val fresh = cardRepo.hide(selected.id,memberId,kind,recordId)
                                    cardStates = cardStates + (selected.id to fresh)
                                    cardFailures = cardFailures - selected.id
                                }
                            },
                            unreadBills = selected.id in unreadBillGroups,unreadBillCount=unreadBillCounts[selected.id] ?: 0,
                            onBillsViewed = {
                                if (groupReads.markBillsRead(selected.id, snapshot.expenses[selected.id].orEmpty())) billsReadRevision++
                            },
                            onBillUpdated = { scope.launch { refreshGroups() } },
                            onBack = { selectedId = null }, onEdit = { if (selected.createdBy == user.id) showEdit = true },
                            onPhoto = { if (selected.createdBy == user.id) showPhoto = true }, onInvite = { showInvite = true },
                            onAddFriend = { requestFriendById(it.id) },
                            onCreateBill = { sharedBillGroup = selected.id },
                            onRemoveMember = { if (selected.createdBy == user.id && it.id != selected.createdBy) removingMember = it },
                            onDelete = { if (selected.createdBy == user.id) deletingGroup = selected },
                            onSettle = { expense, share -> work(tr("Payment status saved", "付款状态已保存")) {
                                check(share.userId == user.id)
                                withContext(Dispatchers.IO) {
                                    if (expense.splitBill != null) splitRepo.confirmGroupPayment(expense.id, !share.isSettled)
                                    else repo.setExpenseShareSettled(expense.id, user.id, !share.isSettled)
                                }
                            } }
                        )
                    } else {
                        SocialGroupsContent(
                            user, snapshot.groups, snapshot.members, snapshot.friends,
                            onlineFriends = chatState.online, unreadChats = chatState.unread, unreadBillGroups = unreadBillGroups,
                            onBack = onBack, onAddFriend = { showAddFriend = true }, onCreateGroup = { showCreate = true },
                            onOpenGroup = { selectedId = it.id }, onChat = { chattingWith = it },
                            onGroupLongPress = { leavingGroup = it }, onFriendLongPress = { removingFriend = it },
                            onNotifications = { showNotifications = true },
                            groupNotices = SocialAttention.from(snapshot.notifications).groups,
                            friendNotices = SocialAttention.from(snapshot.notifications).friends,
                            unreadNotifications=NotificationChannel.SOCIAL.attentionCount(snapshot.notifications),
                            unreadBillCounts=unreadBillCounts,groupNoticeCount=SocialAttention.from(snapshot.notifications).groupCount,
                            friendNoticeCount=SocialAttention.from(snapshot.notifications).friendCount
                        )
                    }
                }
                if (selected == null) Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(horizontal = 8.dp, vertical = 8.dp)) {
                    ExpenseBottomBar(
                        items = listOf(ExpenseNavItem("Home", ExpenseIcon.Home), ExpenseNavItem("Groups", ExpenseIcon.Groups),
                            ExpenseNavItem("Bills", ExpenseIcon.Bills), ExpenseNavItem("Profile", ExpenseIcon.Profile)),
                        selectedIndex = 1, onItemClick = onBottomNavItem, onCenterClick = onScan,
                        onQrScanClick = onScanQr, onReceiptCodeScanClick = onReceiptCodeScan, centerLabel = "Scan"
                    )
                }
            }
        }
        if (showEdit && selected?.createdBy == user.id) GroupFormDialog(group = selected, busy = busy,
            onClose = { showEdit = false }, onSave = { name, _ ->
                work(tr("Group renamed", "群组已重命名")) {
                    check(withContext(Dispatchers.IO) { repo.updateGroupName(selected.id, user.id, name) }) {
                        tr("Could not rename this group. Refresh it and check that you are still the owner.",
                            "无法重命名此群组，请刷新并确认你仍是群主。")
                    }
                    snapshot = snapshot.copy(groups = snapshot.groups.map {
                        if (it.id == selected.id) it.copy(name = name.trim()) else it
                    })
                    showEdit = false
                }
            })
        if (showInvite && selected != null) {
            val unavailable = snapshot.members[selected.id].orEmpty().map { it.id }.toSet() +
                snapshot.outgoing.filter { it.type == "group_invite" && it.groupId == selected.id }.map { it.userId }
            InviteFriendsDialog(snapshot.friends.filter { it.id !in unavailable }, busy,
                onClose = { showInvite = false }, onInvite = { ids ->
                    work(tr("Group invitations sent", "群组邀请已发送")) {
                        val count = withContext(Dispatchers.IO) { social.inviteFriends(selected.id, ids) }
                        check(count > 0) { tr("These friends are already members or have pending invitations.", "这些好友已经是成员，或已有待处理的邀请。") }
                        showInvite = false
                    }
                })
        }
        if (showPhoto && selected?.createdBy == user.id) GroupAvatarDialog(selected, busy,
            onClose = { showPhoto = false }, onGallery = { photoPicker.launch(arrayOf("image/*")) },
            onPreset = { preset -> work(tr("Group photo updated", "群组头像已更新")) {
                AppSettings.setGroupAvatarPreset(context, selected.id, preset); showPhoto = false
            } },
            onRemove = { work(tr("Group photo removed", "群组头像已移除")) {
                AppSettings.clearGroupAvatar(context, selected.id); showPhoto = false
            } })
        removingMember?.let { member ->
            RemoveGroupMemberDialog(member, busy, memberRemovalCheck,
                onRetry = { memberRemovalRetry++ }, onDismiss = { removingMember = null }, onRemove = {
                    val group = selected
                    if (group != null) work(tr("Member removed", "成员已移除")) {
                        check(group.createdBy == user.id && member.id != group.createdBy)
                        check(memberRemovalCheck == GroupRemovalCheck.READY) { groupMemberBalanceMessage() }
                        check(withContext(Dispatchers.IO) { repo.removeGroupMember(group.id, member.id) }) {
                            tr("Could not remove this member. Refresh and try again.", "未能移除此成员，请刷新后重试。")
                        }
                        snapshot = snapshot.copy(members = snapshot.members + (group.id to
                            snapshot.members[group.id].orEmpty().filterNot { it.id == member.id }))
                        removingMember = null
                    }
                })
        }
        deletingGroup?.let { group ->
            DeleteGroupDialog(group, busy, removalCheck,
                onRetry = { removalRetry++ }, onDismiss = { deletingGroup = null }, onDelete = {
                    work(tr("Group deleted", "群组已删除")) {
                        check(group.createdBy == user.id)
                        check(removalCheck == GroupRemovalCheck.READY) { groupSplitRemovalMessage() }
                        check(withContext(Dispatchers.IO) { repo.deleteGroup(group.id) }) {
                            tr("Could not delete this group. Refresh and try again.", "未能删除此群组，请刷新后重试。")
                        }
                        selectedId = null; deletingGroup = null
                    }
                })
        }
        leavingGroup?.let { group ->
            LeaveGroupDialog(user, group, snapshot.members[group.id].orEmpty(), busy,
                splitCheck = removalCheck, onRetry = { removalRetry++ },
                onDismiss = { leavingGroup = null }, onLeave = { successor, deleteEmpty ->
                    work(if (deleteEmpty) tr("Group deleted; you have left", "群组已删除，已退出") else tr("You left the group", "已退出群组")) {
                        check(removalCheck == GroupRemovalCheck.READY) { groupSplitRemovalMessage() }
                        withContext(Dispatchers.IO) { social.leaveGroup(group.id, successor, deleteEmpty) }
                        snapshot = snapshot.copy(groups = snapshot.groups.filterNot { it.id == group.id },
                            members = snapshot.members - group.id, expenses = snapshot.expenses - group.id)
                        if (selectedId == group.id) selectedId = null
                        leavingGroup = null
                        chat?.forgetConversation(-group.id)
                    }
                })
        }
        removingFriend?.let { friend ->
            RemoveFriendDialog(friend, busy, onDismiss = { removingFriend = null }, onRemove = {
                work(tr("Friend removed", "好友已删除")) {
                    withContext(Dispatchers.IO) { repo.removeFriend(user.id, friend.id) }
                    snapshot = snapshot.copy(friends = snapshot.friends.filterNot { it.id == friend.id })
                    if (chattingWith?.id == friend.id) chattingWith = null
                    removingFriend = null
                    chat?.forgetConversation(friend.id)
                }
            })
        }
        if (showNotifications) AccountNotificationsDialog(user.id, onClose = { showNotifications = false },
            onChanged = { snapshot = snapshot.copy(notifications = it) }, channel = NotificationChannel.SOCIAL)
    }
}
