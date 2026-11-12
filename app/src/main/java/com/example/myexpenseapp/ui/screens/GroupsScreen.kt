package com.example.myexpenseapp.ui.screens

import com.example.myexpenseapp.data.preferences.tr
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.entity.AppUser
import com.example.myexpenseapp.data.entity.Group
import com.example.myexpenseapp.data.entity.GroupExpense
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.ui.components.WalletCardMedia
import com.example.myexpenseapp.data.entity.ExpenseShare
import com.example.myexpenseapp.data.repository.ExpenseRepository
import com.example.myexpenseapp.ui.theme.ExpenseBlue
import com.example.myexpenseapp.ui.theme.ExpenseBlueSoft
import com.example.myexpenseapp.ui.theme.ExpenseLavender
import com.example.myexpenseapp.ui.theme.ExpensePurple
import com.example.myexpenseapp.ui.theme.ExpenseRed
import com.example.myexpenseapp.ui.theme.ExpenseRedSoft
import com.example.myexpenseapp.ui.theme.ExpenseTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.graphics.Bitmap
import android.net.Uri
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter

@Composable
fun GroupsScreen(
    user: AppUser,
    onBack: () -> Unit = {},
    onBottomNavItem: (Int) -> Unit = {},
    onScan: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    ExpenseTheme {
        val context = LocalContext.current
        val repo = remember(context) { ExpenseRepository.getInstance(context) }
        val scope = rememberCoroutineScope()

        var groupsList by remember { mutableStateOf<List<Group>>(emptyList()) }
        var membersByGroup by remember { mutableStateOf<Map<Long, List<AppUser>>>(emptyMap()) }
        var expensesByGroup by remember { mutableStateOf<Map<Long, List<GroupExpense>>>(emptyMap()) }
        var sharesByExpense by remember { mutableStateOf<Map<Long, List<ExpenseShare>>>(emptyMap()) }
        var expandedGroupId by remember { mutableStateOf<Long?>(null) }
        var showMemberDialog by remember { mutableStateOf(false) }
        var showMyQrDialog by remember { mutableStateOf(false) }
        var showQrScanner by remember { mutableStateOf(false) }
        var qrAddMessage by remember { mutableStateOf<String?>(null) }
        var friendMessage by remember { mutableStateOf<String?>(null) }
        var activeGroupId by remember { mutableStateOf<Long?>(null) }
        var availableUsers by remember { mutableStateOf<List<AppUser>>(emptyList()) }
        var friendsList by remember { mutableStateOf<List<AppUser>>(emptyList()) }
        var selectedUserIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
        var showCreateDialog by remember { mutableStateOf(false) }
        var newGroupName by remember { mutableStateOf("") }
        var dialogError by remember { mutableStateOf<String?>(null) }
        var renamingGroup by remember { mutableStateOf<Group?>(null) }
        var groupNameInput by remember { mutableStateOf("") }
        var groupNameError by remember { mutableStateOf<String?>(null) }
        var editMemberIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
        var showEditMemberPicker by remember { mutableStateOf(false) }
        var deletingGroup by remember { mutableStateOf<Group?>(null) }
        var avatarGroupId by remember { mutableStateOf<Long?>(null) }
        var showGroupAvatarPicker by remember { mutableStateOf(false) }

        val groupAvatarLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            val targetGroupId = avatarGroupId
            if (uri != null && targetGroupId != null) {
                runCatching { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                val mimeType = context.contentResolver.getType(uri)
                scope.launch {
                    withContext(Dispatchers.IO) { AppSettings.saveGroupAvatarMedia(context, targetGroupId, uri, mimeType) }
                }
            }
        }

        val loadGroups = {
            scope.launch {
                val dbGroups = withContext(Dispatchers.IO) { repo.getGroupsByUser(user.id) }
                groupsList = dbGroups
                val (loadedMembers, loadedExpenses) = withContext(Dispatchers.IO) {
                    coroutineScope {
                        val memberRequests = dbGroups.map { group ->
                            async { group.id to repo.getGroupMembers(group.id) }
                        }
                        val expenseRequests = dbGroups.map { group ->
                            async { group.id to repo.getGroupExpenses(group.id) }
                        }
                        memberRequests.awaitAll().toMap() to expenseRequests.awaitAll().toMap()
                    }
                }
                membersByGroup = loadedMembers
                expensesByGroup = loadedExpenses
                sharesByExpense = withContext(Dispatchers.IO) {
                    coroutineScope {
                        loadedExpenses.values.flatten().map { expense ->
                            async { expense.id to repo.getExpenseShares(expense.id) }
                        }.awaitAll().toMap()
                    }
                }
            }
        }

        LaunchedEffect(user.id) {
            loadGroups()
            availableUsers = withContext(Dispatchers.IO) {
                repo.getAllUsers().filter { it.isActive && it.id != user.id }
            }
            friendsList = withContext(Dispatchers.IO) { repo.getFriendsByUser(user.id) }
        }

        val navItems = listOf(
            ExpenseNavItem("Home", ExpenseIcon.Home),
            ExpenseNavItem("Groups", ExpenseIcon.Groups),
            ExpenseNavItem("Bills", ExpenseIcon.Bills),
            ExpenseNavItem("Profile", ExpenseIcon.Profile)
        )

        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
                contentPadding = PaddingValues(start = 20.dp, top = 16.dp, end = 20.dp, bottom = 110.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // Top Header with "+ Create Group" button
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            BackButton(onClick = onBack)
                            Text(
                                text = tr("Groups", "群组"),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Button(
                            onClick = {
                                newGroupName = ""
                                selectedUserIds = emptySet()
                                dialogError = null
                                showCreateDialog = true
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ExpensePurple)
                        ) {
                            ExpenseIcon(ExpenseIcon.Add, modifier = Modifier.size(18.dp), tint = Color.White)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(tr("Create Group", "创建群组"), fontWeight = FontWeight.Bold)
                        }
                    }
                }

                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                activeGroupId = null
                                friendMessage = null
                                showQrScanner = true
                            },
                            modifier = Modifier.weight(1f).semantics { contentDescription = tr("Add friend by scanning QR", "扫描二维码添加好友") },
                            colors = ButtonDefaults.buttonColors(containerColor = ExpenseBlue)
                        ) { ExpenseIcon(ExpenseIcon.Scan, modifier = Modifier.size(24.dp), tint = Color.White) }
                        Button(
                            onClick = {
                                activeGroupId = null
                                showMyQrDialog = true
                            },
                            modifier = Modifier.weight(1f).semantics { contentDescription = tr("Show my QR code", "显示我的二维码") },
                            colors = ButtonDefaults.buttonColors(containerColor = ExpenseBlue)
                        ) { ExpenseIcon(ExpenseIcon.QrCode, modifier = Modifier.size(24.dp), tint = Color.White) }
                    }
                    if (friendMessage != null) {
                        Text(friendMessage.orEmpty(), modifier = Modifier.padding(top = 6.dp), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
                    }
                }

                // Groups List from DB
                if (groupsList.isEmpty()) {
                    item {
                        EmptyState(
                            icon = ExpenseIcon.Groups,
                            title = tr("No groups yet", "暂无群组"),
                            body = tr("Create a group for housemates, trips, or dining out with friends.", "为室友、旅行或聚餐创建群组，方便分摊费用。")
                        )
                    }
                } else {
                    items(groupsList, key = { it.id }) { group ->
                        val expanded = expandedGroupId == group.id
                        val ownerName = if (group.createdBy == user.id) user.name else availableUsers.firstOrNull { it.id == group.createdBy }?.name ?: tr("Unknown", "未知")
                        val avatarTick = AppSettings.avatarChangeTick
                        val groupAvatarPath = remember(group.id, avatarTick) { AppSettings.getGroupAvatarPath(context, group.id) }
                        val groupAvatarMime = remember(group.id, avatarTick) { AppSettings.getGroupAvatarMimeType(context, group.id) }
                        val groupAvatarBitmap = remember(group.id, avatarTick) { AppSettings.loadBitmap(groupAvatarPath) }
                        val groupAvatarPreset = remember(group.id, avatarTick) { AppSettings.getGroupAvatarPreset(context, group.id) }
                        ExpenseCard(modifier = Modifier.fillMaxWidth()) {
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier.size(54.dp).then(
                                            if (group.createdBy == user.id) Modifier.clickable {
                                                avatarGroupId = group.id
                                                showGroupAvatarPicker = true
                                            } else Modifier
                                        )
                                    ) {
                                        AvatarCircle(
                                            bitmap = groupAvatarBitmap,
                                            preset = groupAvatarPreset,
                                            fallback = group.name.take(1).uppercase(),
                                            mediaPath = groupAvatarPath,
                                            mediaMime = groupAvatarMime,
                                            size = 50.dp
                                        )
                                        if (group.createdBy == user.id) {
                                            Surface(
                                                modifier = Modifier.align(Alignment.BottomEnd).size(20.dp),
                                                shape = CircleShape,
                                                color = ExpensePurple
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    ExpenseIcon(ExpenseIcon.Camera, modifier = Modifier.size(12.dp), tint = Color.White)
                                                }
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column(
                                        modifier = Modifier.weight(1f).clickable { expandedGroupId = if (expanded) null else group.id }
                                    ) {
                                        Text(group.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                        Text(tr("Owner: $ownerName", "群主：$ownerName"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text("${membersByGroup[group.id]?.size ?: 0} ${tr("members", "位成员")}", style = MaterialTheme.typography.bodySmall)
                                    if (group.createdBy == user.id) {
                                        TextButton(onClick = {
                                            renamingGroup = group
                                            groupNameInput = group.name
                                            groupNameError = null
                                            editMemberIds = membersByGroup[group.id].orEmpty().map { it.id }.toSet()
                                            showEditMemberPicker = false
                                        }) { Text(tr("Edit", "编辑")) }
                                    } else {
                                        ExpenseIcon(
                                            icon = ExpenseIcon.ChevronRight,
                                            modifier = Modifier.size(20.dp).clickable { expandedGroupId = if (expanded) null else group.id },
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (expanded) {
                                    Column(
                                        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(tr("Members", "成员"), fontWeight = FontWeight.Bold)
                                        membersByGroup[group.id].orEmpty().forEach { member ->
                                            val memberAvatarPath = remember(member.id, avatarTick) { AppSettings.getUserAvatarPath(context, member.id) }
                                            val memberAvatarMime = remember(member.id, avatarTick) { AppSettings.getUserAvatarMimeType(context, member.id) }
                                            val memberAvatarBitmap = remember(member.id, avatarTick) { AppSettings.loadBitmap(memberAvatarPath) }
                                            val memberAvatarPreset = remember(member.id, avatarTick) { AppSettings.getUserAvatarPreset(context, member.id) }
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                AvatarCircle(
                                                    bitmap = memberAvatarBitmap,
                                                    preset = memberAvatarPreset,
                                                    fallback = member.name.take(1).uppercase(),
                                                    mediaPath = memberAvatarPath,
                                                    mediaMime = memberAvatarMime,
                                                    size = 34.dp
                                                )
                                                Spacer(modifier = Modifier.width(10.dp))
                                                Text(member.name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                                if (member.id != group.createdBy) {
                                                    TextButton(onClick = {
                                                        scope.launch {
                                                            withContext(Dispatchers.IO) { repo.removeGroupMember(group.id, member.id) }
                                                            loadGroups()
                                                        }
                                                    }) { Text(tr("Remove", "移除"), color = MaterialTheme.colorScheme.error) }
                                                }
                                            }
                                        }
                                        Text(tr("Split bills & settlement", "分账与结算"), fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
                                        val groupExpenses = expensesByGroup[group.id].orEmpty()
                                        if (groupExpenses.isEmpty()) Text(tr("No shared bills yet.", "暂无分账记录。"), style = MaterialTheme.typography.bodySmall)
                                        groupExpenses.forEach { expense ->
                                            Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Text(expense.description, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                                        Text(AppSettings.formatAmount(expense.amount), fontWeight = FontWeight.Bold)
                                                    }
                                                    sharesByExpense[expense.id].orEmpty().forEach { share ->
                                                        val memberName = if (share.userId == user.id) tr("You", "你") else availableUsers.firstOrNull { it.id == share.userId }?.name ?: "Member"
                                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                                            Text(memberName, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                                                            Text(AppSettings.formatAmount(share.amountOwed), style = MaterialTheme.typography.bodySmall)
                                                            TextButton(onClick = {
                                                                scope.launch {
                                                                    withContext(Dispatchers.IO) { repo.setExpenseShareSettled(expense.id, share.userId, !share.isSettled) }
                                                                    loadGroups()
                                                                }
                                                            }) { Text(if (share.isSettled) tr("Settled", "已结清") else tr("Mark paid", "标记已付")) }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (showMemberDialog && activeGroupId != null) {
                AlertDialog(
                    onDismissRequest = { showMemberDialog = false },
                    title = { Text(tr("Manage group members", "管理群组成员")) },
                    text = {
                        Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState())) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = {
                                    showMemberDialog = false
                                    showQrScanner = true
                                }, modifier = Modifier.weight(1f)) { Text(tr("Scan QR", "扫码添加")) }
                                Button(onClick = {
                                    showMemberDialog = false
                                    showMyQrDialog = true
                                }, modifier = Modifier.weight(1f)) { Text(tr("My QR", "我的二维码")) }
                            }
                            Text(
                                tr("Scan a friend's QR code or show yours. Scanned accounts must exist on this device.", "扫描朋友二维码或出示你的二维码。对方账号需已存在于此设备。"),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (qrAddMessage != null) {
                                Text(qrAddMessage.orEmpty(), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
                            }
                            if (friendsList.isEmpty()) {
                                Text(tr("Add friends with QR first, then invite them to this group.", "请先扫码添加好友，再邀请他们加入群组。"), style = MaterialTheme.typography.bodySmall)
                            }
                            friendsList.forEach { account ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().clickable {
                                        selectedUserIds = if (account.id in selectedUserIds) selectedUserIds - account.id else selectedUserIds + account.id
                                    },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(checked = account.id in selectedUserIds, onCheckedChange = { checked ->
                                        selectedUserIds = if (checked) selectedUserIds + account.id else selectedUserIds - account.id
                                    })
                                    Text(account.name)
                                }
                            }
                        }
                    },
                    confirmButton = {
                        Button(onClick = {
                            val groupId = activeGroupId ?: return@Button
                            val currentIds = membersByGroup[groupId].orEmpty().map { it.id }.toSet()
                            val toAdd = selectedUserIds - currentIds
                            val toRemove = currentIds - selectedUserIds - (groupsList.firstOrNull { it.id == groupId }?.createdBy ?: user.id)
                            scope.launch {
                                withContext(Dispatchers.IO) {
                                    repo.addGroupMembers(groupId, toAdd.toList())
                                    toRemove.forEach { repo.removeGroupMember(groupId, it) }
                                }
                                showMemberDialog = false
                                loadGroups()
                            }
                        }) { Text(tr("Save members", "保存成员")) }
                    },
                    dismissButton = { TextButton(onClick = { showMemberDialog = false }) { Text(tr("Cancel", "取消")) } }
                )
            }

            if (showMyQrDialog) {
                val qrBitmap = remember(user.email) { createFriendQrBitmap(user.email) }
                AlertDialog(
                    onDismissRequest = {
                        showMyQrDialog = false
                        if (activeGroupId != null) showMemberDialog = true
                    },
                    title = { Text(tr("My friend QR code", "我的好友二维码")) },
                    text = {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (qrBitmap != null) {
                                Image(
                                    bitmap = qrBitmap.asImageBitmap(),
                                    contentDescription = tr("Friend invitation QR code", "好友邀请二维码"),
                                    modifier = Modifier.size(240.dp)
                                )
                            }
                            Text(user.email, style = MaterialTheme.typography.bodyMedium)
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            showMyQrDialog = false
                            if (activeGroupId != null) showMemberDialog = true
                        }) { Text(tr("Done", "完成")) }
                    }
                )
            }

            if (showQrScanner) {
                FriendQrScannerScreen(
                    onBack = {
                        showQrScanner = false
                        if (activeGroupId != null) showMemberDialog = true
                    },
                    onQrRead = { rawValue ->
                        showQrScanner = false
                        val scannedEmail = parseFriendQrEmail(rawValue)
                        val groupId = activeGroupId
                        scope.launch {
                            val scannedUser = scannedEmail?.let { email ->
                                withContext(Dispatchers.IO) { repo.getUserByEmail(email) }
                            }
                            val message = when {
                                scannedEmail == null -> tr("This is not a valid MyExpense friend QR code.", "这不是有效的 MyExpense 好友二维码。")
                                scannedUser == null -> tr("This account is not registered on this device yet.", "此设备上尚未注册该账号。")
                                scannedUser.id == user.id -> tr("This is your own QR code.", "这是你自己的二维码。")
                                scannedUser.role != com.example.myexpenseapp.data.entity.UserRole.USER -> tr("Admin accounts cannot be added as friends.", "管理员账号不能添加为好友。")
                                !withContext(Dispatchers.IO) { repo.addFriend(user.id, scannedUser.id) } -> tr("Could not add this friend.", "无法添加该好友。")
                                else -> {
                                    if (groupId != null) selectedUserIds = selectedUserIds + scannedUser.id
                                    tr("${scannedUser.name} added as a friend${if (groupId != null) " and selected for this group" else ""}.", "已添加 ${scannedUser.name} 为好友${if (groupId != null) "，并选中加入群组" else ""}。")
                                }
                            }
                            friendsList = withContext(Dispatchers.IO) { repo.getFriendsByUser(user.id) }
                            if (groupId != null) {
                                qrAddMessage = message
                                showMemberDialog = true
                            } else {
                                friendMessage = message
                            }
                        }
                    }
                )
            }

            if (renamingGroup != null) {
                val group = renamingGroup!!
                val currentMembers = membersByGroup[group.id].orEmpty()
                val addableFriends = friendsList.filter { friend -> friend.id !in editMemberIds && friend.id != group.createdBy }
                AlertDialog(
                    onDismissRequest = { renamingGroup = null },
                    title = { Text(tr("Edit group", "编辑群组"), fontWeight = FontWeight.Bold) },
                    text = {
                        Column(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedTextField(
                                value = groupNameInput,
                                onValueChange = { groupNameInput = it; groupNameError = null },
                                label = { Text(tr("Group name", "群组名称")) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp)
                            )
                            Text(tr("Members", "群组成员"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            currentMembers.filter { it.id in editMemberIds || it.id == group.createdBy }.forEach { member ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    val memberAvatarTick = AppSettings.avatarChangeTick
                                    val memberAvatarPath = remember(member.id, memberAvatarTick) { AppSettings.getUserAvatarPath(context, member.id) }
                                    val memberAvatarMime = remember(member.id, memberAvatarTick) { AppSettings.getUserAvatarMimeType(context, member.id) }
                                    val memberBitmap = remember(member.id, memberAvatarTick) { AppSettings.loadBitmap(memberAvatarPath) }
                                    val memberPreset = remember(member.id, memberAvatarTick) { AppSettings.getUserAvatarPreset(context, member.id) }
                                    AvatarCircle(
                                        bitmap = memberBitmap,
                                        preset = memberPreset,
                                        fallback = member.name.take(1).uppercase(),
                                        size = 34.dp,
                                        mediaPath = memberAvatarPath,
                                        mediaMime = memberAvatarMime
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        if (member.id == group.createdBy) "${member.name} · ${tr("Owner", "群主")}" else member.name,
                                        modifier = Modifier.weight(1f),
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    if (member.id != group.createdBy && member.id in editMemberIds) {
                                        TextButton(onClick = { editMemberIds = editMemberIds - member.id }) {
                                            Text(tr("Remove", "移除"), color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                            Surface(
                                modifier = Modifier.fillMaxWidth().clickable { showEditMemberPicker = !showEditMemberPicker },
                                shape = RoundedCornerShape(12.dp),
                                color = ExpenseBlue.copy(alpha = 0.08f)
                            ) {
                                Text(
                                    if (showEditMemberPicker) tr("Hide friends", "收起好友") else tr("+ Add members", "+ 添加成员"),
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    color = ExpenseBlue,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            if (showEditMemberPicker) {
                                if (addableFriends.isEmpty()) {
                                    Text(tr("All your friends are already in this group.", "所有好友都已在群组中。"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                } else {
                                    addableFriends.forEach { friend ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth().clickable { editMemberIds = editMemberIds + friend.id },
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Checkbox(checked = friend.id in editMemberIds, onCheckedChange = { checked ->
                                                editMemberIds = if (checked) editMemberIds + friend.id else editMemberIds - friend.id
                                            })
                                            Text(friend.name, modifier = Modifier.weight(1f))
                                            TextButton(onClick = { editMemberIds = editMemberIds + friend.id }) {
                                                Text(tr("Add", "添加"))
                                            }
                                        }
                                    }
                                }
                            }
                            if (groupNameError != null) {
                                Text(groupNameError.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    },
                    confirmButton = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = {
                                    deletingGroup = group
                                    renamingGroup = null
                                },
                                contentPadding = PaddingValues(horizontal = 4.dp)
                            ) { Text(tr("Delete group", "删除群组"), color = ExpenseRed.copy(alpha = 0.85f)) }
                            Spacer(Modifier.weight(1f))
                            TextButton(onClick = { renamingGroup = null }) { Text(tr("Cancel", "取消")) }
                            Button(onClick = {
                                val name = groupNameInput.trim()
                                if (name.length < 2) {
                                    groupNameError = tr("Enter at least 2 characters.", "群组名称至少需要 2 个字符。")
                                    return@Button
                                }
                                val currentIds = currentMembers.map { it.id }.toSet()
                                val toAdd = editMemberIds - currentIds
                                val toRemove = currentIds - editMemberIds - group.createdBy
                                scope.launch {
                                    val updated = withContext(Dispatchers.IO) {
                                        val nameSaved = repo.updateGroupName(group.id, user.id, name)
                                        if (nameSaved) {
                                            repo.addGroupMembers(group.id, toAdd.toList())
                                            toRemove.forEach { repo.removeGroupMember(group.id, it) }
                                        }
                                        nameSaved
                                    }
                                    if (updated) {
                                        renamingGroup = null
                                        loadGroups()
                                    } else {
                                        groupNameError = tr("Could not save group changes.", "无法保存群组修改。")
                                    }
                                }
                            }) { Text(tr("Save", "保存")) }
                        }
                    },
                    dismissButton = { }
                )
            }

            if (deletingGroup != null) {
                val group = deletingGroup!!
                AlertDialog(
                    onDismissRequest = { deletingGroup = null },
                    title = { Text(tr("Delete group?", "删除群组？")) },
                    text = { Text(tr("This will delete the group and its shared bills for everyone in it.", "这会为所有成员删除该群组及其分摊账单。")) },
                    confirmButton = {
                        Button(
                            onClick = {
                                scope.launch {
                                    withContext(Dispatchers.IO) { repo.deleteGroup(group.id) }
                                    AppSettings.clearGroupAvatar(context, group.id)
                                    deletingGroup = null
                                    expandedGroupId = null
                                    loadGroups()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                        ) { Text(tr("Delete", "删除")) }
                    },
                    dismissButton = { TextButton(onClick = { deletingGroup = null }) { Text(tr("Cancel", "取消")) } }
                )
            }

            if (showGroupAvatarPicker && avatarGroupId != null) {
                val groupId = avatarGroupId!!
                val avatarTick = AppSettings.avatarChangeTick
                val group = groupsList.firstOrNull { it.id == groupId }
                val groupAvatarPath = remember(groupId, avatarTick) { AppSettings.getGroupAvatarPath(context, groupId) }
                val groupAvatarMime = remember(groupId, avatarTick) { AppSettings.getGroupAvatarMimeType(context, groupId) }
                val bitmap = remember(groupId, avatarTick) { AppSettings.loadBitmap(groupAvatarPath) }
                val preset = remember(groupId, avatarTick) {
                    AppSettings.getGroupAvatarPreset(context, groupId)
                }
                val hasAvatar = bitmap != null || groupAvatarPath != null || preset != null

                AlertDialog(
                    onDismissRequest = { showGroupAvatarPicker = false },
                    title = { Text(tr("Group photo", "群组头像"), fontWeight = FontWeight.Bold) },
                    text = {
                        Column(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 430.dp).verticalScroll(rememberScrollState()),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            AvatarCircle(
                                bitmap = bitmap,
                                preset = preset,
                                fallback = group?.name?.take(1)?.uppercase() ?: "?",
                                mediaPath = groupAvatarPath,
                                mediaMime = groupAvatarMime,
                                size = 88.dp
                            )
                            Text(group?.name.orEmpty(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Surface(
                                modifier = Modifier.fillMaxWidth().clickable { groupAvatarLauncher.launch(arrayOf("image/*")) },
                                shape = RoundedCornerShape(16.dp),
                                color = ExpenseBlue.copy(alpha = 0.08f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ExpenseIcon(ExpenseIcon.Camera, modifier = Modifier.size(18.dp), tint = ExpenseBlue)
                                    Spacer(Modifier.width(8.dp))
                                    Text(tr("Choose from photos", "从相册选择"), color = ExpenseBlue, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            Text(
                                tr("Or choose an icon", "或选择一个图案"),
                                modifier = Modifier.fillMaxWidth(),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            AppSettings.PRESET_AVATARS.chunked(4).forEach { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
                                ) {
                                    rowItems.forEach { emoji ->
                                        Surface(
                                            modifier = Modifier.size(52.dp).clickable {
                                                AppSettings.setGroupAvatarPreset(context, groupId, emoji)
                                            },
                                            shape = CircleShape,
                                            color = if (preset == emoji && bitmap == null) ExpenseBlue.copy(alpha = 0.12f)
                                                else MaterialTheme.colorScheme.surfaceVariant,
                                            border = if (preset == emoji && bitmap == null)
                                                androidx.compose.foundation.BorderStroke(2.dp, ExpenseBlue) else null
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(emoji, style = MaterialTheme.typography.titleLarge)
                                            }
                                        }
                                    }
                                }
                            }
                            if (hasAvatar) {
                                TextButton(onClick = { AppSettings.clearGroupAvatar(context, groupId) }) {
                                    Text(tr("Remove photo", "移除头像"), color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    },
                    confirmButton = {
                        Button(onClick = { showGroupAvatarPicker = false }) { Text(tr("Done", "完成")) }
                    }
                )
            }

            // Create Group Dialog with Validation
            if (showCreateDialog) {
                AlertDialog(
                    onDismissRequest = { showCreateDialog = false },
                    title = {
                        Text(tr("Create New Group", "创建新群组"), fontWeight = FontWeight.Bold)
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(tr("Enter a name for your group:", "请输入您的群组名称："))
                            OutlinedTextField(
                                value = newGroupName,
                                onValueChange = {
                                    newGroupName = it
                                    dialogError = null
                                },
                                label = { Text(tr("Group Name", "群组名称")) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            )
                            Text(
                                text = tr("Invite members", "邀请成员"),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                tr("Only friends you have added can be invited.", "只能邀请已添加的好友。"),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (friendsList.isEmpty()) {
                                Text(tr("No friends yet. Close this dialog and scan a friend's QR code first.", "还没有好友。请关闭此窗口，先扫描好友二维码。"), style = MaterialTheme.typography.bodySmall)
                            }
                            Column(
                                modifier = Modifier.heightIn(max = 180.dp).verticalScroll(rememberScrollState())
                            ) {
                                friendsList.forEach { account ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                selectedUserIds = if (account.id in selectedUserIds) {
                                                    selectedUserIds - account.id
                                                } else {
                                                    selectedUserIds + account.id
                                                }
                                            },
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = account.id in selectedUserIds,
                                            onCheckedChange = { checked ->
                                                selectedUserIds = if (checked) selectedUserIds + account.id else selectedUserIds - account.id
                                            }
                                        )
                                        Text(account.name, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                            if (dialogError != null) {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(8.dp),
                                    color = ExpenseRedSoft
                                ) {
                                    Text(
                                        text = dialogError.orEmpty(),
                                        color = MaterialTheme.colorScheme.error,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                            }
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                val trimmed = newGroupName.trim()
                                if (trimmed.length < 2) {
                                    dialogError = tr("Validation error: Group name must be at least 2 characters long!", "校验错误：群组名称必须至少包含2个字符！")
                                    return@Button
                                }
                                scope.launch {
                                    try {
                                        withContext(Dispatchers.IO) {
                                            repo.insertGroup(trimmed, user.id, selectedUserIds.toList())
                                        }
                                        showCreateDialog = false
                                        loadGroups()
                                    } catch (exception: Exception) {
                                        dialogError = exception.message
                                            ?: tr("Could not create the group. Please try again.", "无法创建群组，请重试。")
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ExpensePurple)
                        ) {
                            Text(tr("Create", "创建"))
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showCreateDialog = false }) {
                            Text(tr("Cancel", "取消"))
                        }
                    }
                )
            }

            // Bottom Nav Bar
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
            ) {
                ExpenseBottomBar(
                    items = navItems,
                    selectedIndex = 1,
                    onItemClick = onBottomNavItem,
                    onCenterClick = onScan,
                    centerLabel = "Scan"
                )
            }
        }
    }
}

@Composable
private fun AvatarCircle(
    bitmap: Bitmap?,
    preset: String?,
    fallback: String,
    size: Dp,
    modifier: Modifier = Modifier,
    mediaPath: String? = null,
    mediaMime: String? = null
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        when {
            mediaMime == "image/gif" && mediaPath != null -> WalletCardMedia(mediaPath, mediaMime, Modifier.fillMaxSize())
            bitmap != null -> Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            !preset.isNullOrBlank() -> Text(preset, style = MaterialTheme.typography.titleMedium)
            else -> Text(fallback, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = ExpenseBlue)
        }
    }
}
