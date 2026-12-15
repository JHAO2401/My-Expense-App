package com.example.myexpenseapp.ui.screens


import com.example.myexpenseapp.data.preferences.tr
import androidx.compose.foundation.Image
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import com.example.myexpenseapp.ui.components.MooOnMascot
import com.example.myexpenseapp.ui.components.mooOnBackground
import com.example.myexpenseapp.ui.components.mooOnLift
import com.example.myexpenseapp.ui.theme.LocalMooOnPalette
import com.example.myexpenseapp.data.preferences.AppearanceStyle
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import com.example.myexpenseapp.ui.components.AppAlertDialog as AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import androidx.compose.runtime.Composable
import com.example.myexpenseapp.ui.components.RemoteContent
import com.example.myexpenseapp.ui.components.RemoteLoadEffect
import com.example.myexpenseapp.ui.components.SkeletonLayout
import com.example.myexpenseapp.ui.components.rememberRemoteContentState
import com.example.myexpenseapp.data.entity.TransactionTimeline
import com.example.myexpenseapp.ui.components.TransactionDateHeader
import com.example.myexpenseapp.ui.components.rememberTransactionClock
import com.example.myexpenseapp.ui.components.transactionTime
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myexpenseapp.data.entity.SocialAttention
import com.example.myexpenseapp.data.entity.splitBillDocument
import com.example.myexpenseapp.data.preferences.GroupActivityReadState
import com.example.myexpenseapp.ui.components.LocalLiveChat
import com.example.myexpenseapp.data.chat.LiveChatSnapshot
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.platform.testTag
import com.example.myexpenseapp.data.entity.AppUser
import com.example.myexpenseapp.data.entity.Transaction
import com.example.myexpenseapp.data.entity.UserNotification
import com.example.myexpenseapp.ui.components.WalletCardMedia
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.repository.ExpenseRepository
import com.example.myexpenseapp.ui.theme.ExpenseBlue
import com.example.myexpenseapp.ui.theme.ExpenseBlueSoft
import com.example.myexpenseapp.ui.theme.ExpenseCyan
import com.example.myexpenseapp.ui.theme.ExpenseCyanSoft
import com.example.myexpenseapp.ui.theme.ExpenseGreen
import com.example.myexpenseapp.ui.theme.ExpenseGreenSoft
import com.example.myexpenseapp.ui.theme.ExpenseOrange
import com.example.myexpenseapp.ui.theme.ExpenseOrangeSoft
import com.example.myexpenseapp.ui.theme.ExpensePurple
import com.example.myexpenseapp.ui.theme.ExpensePurpleSoft
import com.example.myexpenseapp.ui.theme.ExpenseRed
import com.example.myexpenseapp.ui.theme.ExpenseTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Show wallet balances and recent financial activity. */
@Composable
fun HomeScreen(
    user: AppUser,
    onSplitBill: () -> Unit = {},
    onBottomNavItem: (Int) -> Unit = {},
    onScan: () -> Unit = {},
    onScanQr: () -> Unit = {},
    onReceiptCodeScan: (() -> Unit)? = null,
    onReports: () -> Unit = {},
    onAddExpense: () -> Unit = {},
    onAddCard: () -> Unit = {},
    onCardSettings: (Long) -> Unit = {},
    onMyExpenses: () -> Unit = {},
    onEditRecord: ((Long) -> Unit)? = null,
    onGroups: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    ExpenseTheme {
        val context = LocalContext.current
        val repo = remember(context) { ExpenseRepository.getInstance(context) }
        var totalSpent by remember(user.id) { mutableStateOf(0.0) }
        var totalMoney by remember(user.id) { mutableStateOf(0.0) }
        var savingsTotal by remember(user.id) { mutableStateOf(0.0) }
        var walletChoices by remember(user.id) { mutableStateOf<List<com.example.myexpenseapp.data.entity.Wallet>>(emptyList()) }
        var selectedWalletId by remember(user.id) { mutableStateOf(AppSettings.getSelectedWalletId(context, user.id)) }
        val pendingTransfer=remember(user.id) {repo.pendingWalletTransfer(user.id)}
        var recentTransactions by remember(user.id) { mutableStateOf<List<Transaction>>(emptyList()) }
        var recentTransactionCategories by remember(user.id) { mutableStateOf<Map<Long, String>>(emptyMap()) }
        var userNotifications by remember(user.id) { mutableStateOf<List<UserNotification>>(emptyList()) }
        var showNotifications by remember { mutableStateOf(false) }
        val recordScope = rememberCoroutineScope()
        val recordFeedback = com.example.myexpenseapp.ui.components.rememberAppFeedback()
        var viewedRecordBill by remember { mutableStateOf<Transaction?>(null) }
        var viewedRecordReceipt by remember { mutableStateOf<com.example.myexpenseapp.data.entity.SavedReceipt?>(null) }
        var receiptsByTransaction by remember { mutableStateOf(emptyMap<Long, com.example.myexpenseapp.data.entity.SavedReceipt>()) }
        LaunchedEffect(user.id, recentTransactions) {
            receiptsByTransaction = com.example.myexpenseapp.data.entity.LocalReceipts.list(context, user.id)
                .mapNotNull { receipt -> receipt.transactionId?.let { it to receipt } }.toMap()
        }
        val chat = LocalLiveChat.current
        val chatState by chat?.state?.collectAsState() ?: remember { mutableStateOf(LiveChatSnapshot()) }
        val groupReads = remember(context, user.id) { GroupActivityReadState(context, user.id) }
        var unreadGroupBills by remember(user.id) { mutableIntStateOf(0) }
        val attention = SocialAttention.from(userNotifications,chatState.unread,unreadGroupBillCount=unreadGroupBills)
        suspend fun loadUnreadGroupBills(): Int = coroutineScope {
            repo.getGroupsByUser(user.id).map { group -> async {
                groupReads.unreadBillCount(group.id,repo.getGroupExpenses(group.id))
            } }.sumOf {it.await()}
        }

        LaunchedEffect(user.id) {
            com.example.myexpenseapp.data.reminder.AchievementNotificationHelper.refresh(context,repo,user.id)
        }
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        LaunchedEffect(user.id, lifecycle, showNotifications) {
            if (showNotifications) return@LaunchedEffect
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                var polls = 0
                while (isActive) {
                    delay(5_000)
                    try {
                        userNotifications = withContext(Dispatchers.IO) { repo.getUserNotifications(user.id) }
                        if (++polls % 4 == 0) unreadGroupBills = withContext(Dispatchers.IO) { loadUnreadGroupBills() }
                    } catch (cancelled: CancellationException) { throw cancelled }
                    catch (_: Exception) { }
                }
            }
        }

        val avatarTick = AppSettings.avatarChangeTick
        val avatarBitmap = remember(user.id, avatarTick) {
            val path = AppSettings.getUserAvatarPath(context, user.id)
            AppSettings.loadBitmap(path)
        }
        val avatarPreset = remember(user.id, avatarTick) {
            AppSettings.getUserAvatarPreset(context, user.id)
        }
        val profileAvatarPath = remember(user.id, avatarTick) { AppSettings.getUserAvatarPath(context, user.id) }
        val profileAvatarMime = remember(user.id, avatarTick) { AppSettings.getUserAvatarMimeType(context, user.id) }

        val activityClock = rememberTransactionClock(recentTransactions)
        val visibleRecentTransactions = remember(recentTransactions, activityClock.longValue) {
            TransactionTimeline.recent(recentTransactions, activityClock.longValue)
        }
        val activityZone = java.time.ZoneId.systemDefault()
        val recentDays = remember(visibleRecentTransactions, activityZone) {
            TransactionTimeline.groupByDay(visibleRecentTransactions, activityZone)
        }

        val loadState = rememberRemoteContentState(user.id)
        suspend fun loadHome() {
            loadState.load(
                fetch = {
                    withContext(Dispatchers.IO) {
                        coroutineScope {
                            val walletRequest = async { repo.getWalletsByUser(user.id) }
                            val savingsRequest = async { repo.getSavingsGoalsByUser(user.id).sumOf { it.currentAmount } }
                            val spendingRequest = async { repo.getTotalExpense(user.id, 0L, System.currentTimeMillis()) }
                            val activityRequest = async { repo.getRecentTransactionsByUser(user.id) }
                            val categoryRequest = async { repo.getCategoriesForUser(user.id).associate { it.id to it.name } }
                            val notificationRequest = async { repo.getUserNotifications(user.id) }
                            val unreadBillsRequest = async { loadUnreadGroupBills() }
                            HomeSnapshot(
                                walletRequest.await(), savingsRequest.await(), spendingRequest.await(),
                                activityRequest.await(), categoryRequest.await(), notificationRequest.await(), unreadBillsRequest.await()
                            )
                        }
                    }
                },
                publish = { data ->
                    walletChoices = data.wallets
                    savingsTotal = data.savings
                    totalSpent = data.spending
                    recentTransactions = data.activity
                    recentTransactionCategories = data.categories
                    userNotifications = data.notifications
                    unreadGroupBills = data.unreadGroupBills
                    val selected = data.wallets.firstOrNull { it.id == selectedWalletId }
                        ?: data.wallets.firstOrNull { it.isDefault } ?: data.wallets.firstOrNull()
                    selectedWalletId = selected?.id
                    selected?.let { AppSettings.setSelectedWallet(context, user.id, it.id, it.name, it.color) }
                    val savings = if (data.wallets.any { it.includeSavingsInBalance }) data.savings else 0.0
                    totalMoney = (data.wallets.sumOf { it.balance } + savings).coerceAtLeast(0.0)
                    activityClock.longValue = System.currentTimeMillis()
                }
            )
        }
        RemoteLoadEffect(loadState) { loadHome() }

        val navItems = listOf(
            ExpenseNavItem("Home", ExpenseIcon.Home),
            ExpenseNavItem("Groups", ExpenseIcon.Groups),
            ExpenseNavItem("Bills", ExpenseIcon.Bills),
            ExpenseNavItem("Profile", ExpenseIcon.Profile)
        )

        Box(
            modifier = modifier
                .fillMaxSize()
                .mooOnBackground()
        ) {
            RemoteContent(loadState, SkeletonLayout.HOME, waitForMedia = true) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 960.dp)
                    .fillMaxSize()
                    .align(Alignment.TopCenter)
                    .statusBarsPadding().imePadding(),
                contentPadding = PaddingValues(start = 20.dp, top = 16.dp, end = 20.dp, bottom = 110.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Modern Fintech Header: User Avatar + Greeting + Date + Notification
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        com.example.myexpenseapp.ui.components.MooOnAvatarFrame(
                            onClick={onBottomNavItem(3)},compact=true
                        ) {
                            when {
                                profileAvatarMime=="image/gif" && profileAvatarPath!=null ->
                                    WalletCardMedia(profileAvatarPath,profileAvatarMime,Modifier.fillMaxSize().clip(CircleShape))
                                avatarBitmap!=null -> Image(avatarBitmap.asImageBitmap(),tr("Avatar","头像"),
                                    Modifier.fillMaxSize().clip(CircleShape),contentScale=ContentScale.Crop)
                                avatarPreset!=null ->
                                    com.example.myexpenseapp.ui.components.MooOnAvatarPreset(avatarPreset,size=26.dp)
                                else -> MooOnMascot(Modifier.fillMaxSize().padding(2.dp))
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            BasicText(
                                text = "${tr("Hello", "你好")}, ${user.name.split(" ").firstOrNull() ?: ""} 👋",
                                maxLines=1,softWrap=false,
                                autoSize=TextAutoSize.StepBased(minFontSize=13.sp,maxFontSize=19.sp),
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight=FontWeight.ExtraBold,
                                    color=MaterialTheme.colorScheme.onBackground)
                            )
                            Text(
                                text = getFormattedDate(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        // Currency indicator pill & Notification
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onBottomNavItem(3) },
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = androidx.compose.foundation.BorderStroke(1.2.dp,MaterialTheme.colorScheme.outline)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(AppSettings.currentCurrency.flag, fontSize = 14.sp)
                                    Text(
                                        text = AppSettings.currentCurrency.code,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }

                            HomeNotificationButton(com.example.myexpenseapp.data.entity.NotificationChannel.GENERAL.attentionCount(userNotifications)) {
                                showNotifications=true
                            }
                        }
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (walletChoices.isNotEmpty()) {
                            WalletTransferSection(user.id,walletChoices,selectedWalletId,pendingTransfer,onAddCard) {request->
                                val result=withContext(Dispatchers.IO) {repo.transferBetweenWallets(user.id,request)}
                                walletChoices=result.wallets
                                val extra=if(result.wallets.any {it.includeSavingsInBalance})savingsTotal else 0.0
                                totalMoney=(result.wallets.sumOf {it.balance}+extra).coerceAtLeast(0.0)
                                userNotifications=(listOf(result.notice)+userNotifications).distinctBy {it.id}.filterNot {it.isDismissed}
                            }
                            WalletCardCarousel(
                                userId = user.id,
                                wallets = walletChoices,
                                selectedWalletId = selectedWalletId,
                                totalMoney = totalMoney,
                                savingsTotal = savingsTotal,
                                totalSpent = totalSpent,
                                onWalletSelected = { wallet ->
                                    selectedWalletId = wallet.id
                                    AppSettings.setSelectedWallet(context, user.id, wallet.id, wallet.name, wallet.color)
                                },
                                onAddExpense = onAddExpense,
                                onCardSettings = { onCardSettings(it.id) },
                                onAddCard = onAddCard
                            )
                            Text(tr("Hold a card to add another", "长按卡片可添加新卡"),
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else EmptyWalletCard(onAddCard)
                    }
                }

                // Quick Access Section (Fintech Tiles)
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        SectionHeader(title = tr("Quick access", "快捷功能"))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            QuickAccessItem(
                                label = tr("Records", "收支记录"),
                                icon = ExpenseIcon.Receipt,
                                background = MaterialTheme.colorScheme.primaryContainer,
                                tint = MaterialTheme.colorScheme.primary,
                                onClick = onMyExpenses,
                                modifier = Modifier.weight(1f)
                            )
                            QuickAccessItem(
                                label = tr("Groups", "群组"),
                                icon = ExpenseIcon.Groups,
                                background = MaterialTheme.colorScheme.primaryContainer,
                                tint = MaterialTheme.colorScheme.primary,
                                onClick = onGroups,
                                showUnread=attention.groups || attention.friends,unreadCount=attention.groupCount+attention.friendCount,unreadTag="home-groups-dot",
                                modifier = Modifier.weight(1f)
                            )
                            QuickAccessItem(
                                label = tr("Reports", "报表"),
                                icon = ExpenseIcon.Reports,
                                background = MaterialTheme.colorScheme.primaryContainer,
                                tint = MaterialTheme.colorScheme.primary,
                                onClick = onReports,
                                modifier = Modifier.weight(1f)
                            )
                            QuickAccessItem(
                                label = tr("Split Bill", "AA分账"),
                                icon = ExpenseIcon.Swap,
                                background = MaterialTheme.colorScheme.primaryContainer,
                                tint = MaterialTheme.colorScheme.primary,
                                onClick = onSplitBill,
                                showUnread=attention.splits,unreadCount=attention.splitCount,unreadTag="home-split-dot",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Activity is grouped by date and expires from Home after seven days.
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        SectionHeader(
                            title = tr("Recent Activity", "近期动态"),
                            action = tr("View all", "查看全部"),
                            onAction = onMyExpenses
                        )
                        Text(
                            tr("Last 7 days", "最近7天"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (visibleRecentTransactions.isEmpty()) {
                    item {
                        EmptyState(
                            icon = ExpenseIcon.Receipt,
                            title = tr("No activity in the last 7 days", "最近7天暂无记录"),
                            body = tr("Open Records to view your full history, or add a new transaction.", "完整历史可在 Records 查看，也可以添加一笔新记录。")
                        )
                    }
                } else {
                    recentDays.forEach { day ->
                        items(day.records, key = { it.id }) { tx ->
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (tx.id == day.records.first().id) TransactionDateHeader(day)
                                val title = recentTransactionCategories[tx.categoryId]?.let { name ->
                                    translatedCategoryName(name)
                                } ?: if (tx.type == com.example.myexpenseapp.data.entity.TransactionType.INCOME) tr("Income", "收入") else tr("Expense", "支出")
                                TransactionRecordCard(tx, title,
                                    if (tx.type == com.example.myexpenseapp.data.entity.TransactionType.EXPENSE) "receipt" else "attach_money",
                                    receiptsByTransaction[tx.id],
                                    onViewBill = { viewedRecordBill = tx }, onViewReceipt = { viewedRecordReceipt = it },
                                    onEdit = { onEditRecord?.invoke(tx.id) ?: onMyExpenses() },
                                    onDelete = {
                                        recordFeedback.launch(recordScope, tr("Transaction deleted", "交易已删除")) {
                                            withContext(Dispatchers.IO) { repo.deleteTransaction(tx.id) }
                                            loadState.invalidate()
                                        }
                                    })
                            }
                        }
                    }
                }
            }

            }

            // Bottom Navigation Bar
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
            ) {
                ExpenseBottomBar(
                    items = navItems,
                    selectedIndex = 0,
                    onItemClick = onBottomNavItem,
                    onCenterClick = onScan,
                    onQrScanClick = onScanQr,
                    onReceiptCodeScanClick = onReceiptCodeScan,
                    centerLabel = "Scan"
                )
            }

            viewedRecordReceipt?.let { receipt ->
                SavedReceiptDialog(receipt, onClose = { viewedRecordReceipt = null })
            }
            viewedRecordBill?.let { tx ->
                tx.splitBill?.splitBillDocument()?.let { document ->
                    SavedSplitBillDialog(document, user.id, onClose = { viewedRecordBill = null },
                        groupExpenseId = tx.groupExpenseId, onChanged = { loadState.invalidate() })
                }
            }
            if (showNotifications) AccountNotificationsDialog(user.id,
                onClose = { showNotifications = false }, onChanged = { userNotifications = it })
        }
    }
}

private data class HomeSnapshot(
    val wallets: List<com.example.myexpenseapp.data.entity.Wallet>,
    val savings: Double,
    val spending: Double,
    val activity: List<Transaction>,
    val categories: Map<Long, String>,
    val notifications: List<UserNotification>,
    val unreadGroupBills: Int
)

private fun getFormattedDate(): String {
    return AppSettings.formatDateTime(System.currentTimeMillis(),"EEEE, dd MMM")
}

/** Show a shortcut to a main app feature. */
@Composable
internal fun QuickAccessItem(
    label: String,icon: ExpenseIcon,background: Color,tint: Color,onClick: ()->Unit,
    modifier: Modifier=Modifier,showUnread: Boolean=false,unreadTag: String="quick-access-dot",
    unreadCount: Int=if(showUnread)1 else 0
) {
    val p=LocalMooOnPalette.current
    val badge=if(p.style==AppearanceStyle.MACARON)when(icon) {
        ExpenseIcon.Groups->Color(0xFFFFE6AF)
        ExpenseIcon.Reports->Color(0xFFCEF0DF)
        ExpenseIcon.Swap->Color(0xFFD5E7FB)
        else->Color(0xFFEDD7F6)
    } else p.highlight
    val height=with(androidx.compose.ui.platform.LocalDensity.current){MaterialTheme.typography.labelSmall.lineHeight.toDp()}+64.dp
    Surface(modifier.height(height).mooOnLift(18f).clip(RoundedCornerShape(18.dp)).clickable(onClick=onClick),
        shape=RoundedCornerShape(18.dp),color=p.surface,border=androidx.compose.foundation.BorderStroke(1.3.dp,p.line)) {
        Column(Modifier.padding(horizontal=4.dp,vertical=8.dp),horizontalAlignment=Alignment.CenterHorizontally,
            verticalArrangement=Arrangement.spacedBy(6.dp)) {
            Box {
                IconBadge(icon,badge,if(p.style.dark && p.style!=AppearanceStyle.COCOA)p.accent else p.ink,size=38.dp)
                if(showUnread)SocialUnreadDot(tr("Unread activity","有未读内容"),
                    Modifier.align(Alignment.TopEnd).testTag(unreadTag),count=unreadCount)
            }
            BasicText(label,Modifier.fillMaxWidth(),maxLines=2,
                autoSize=TextAutoSize.StepBased(minFontSize=10.sp,maxFontSize=12.sp),
                style=MaterialTheme.typography.labelSmall.copy(color=p.ink,fontWeight=FontWeight.Bold,
                    textAlign=androidx.compose.ui.text.style.TextAlign.Center))
        }
    }
}
