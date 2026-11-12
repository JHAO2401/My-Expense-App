package com.example.myexpenseapp.ui.screens

import com.example.myexpenseapp.data.preferences.tr
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.entity.AppUser
import com.example.myexpenseapp.data.entity.UserNotification
import com.example.myexpenseapp.data.repository.ExpenseRepository
import com.example.myexpenseapp.ui.theme.ExpenseBlue
import com.example.myexpenseapp.ui.theme.ExpenseBlueSoft
import com.example.myexpenseapp.ui.theme.ExpenseGreen
import com.example.myexpenseapp.ui.theme.ExpenseGreenSoft
import com.example.myexpenseapp.ui.theme.ExpenseLavender
import com.example.myexpenseapp.ui.theme.ExpenseOrange
import com.example.myexpenseapp.ui.theme.ExpenseOrangeSoft
import com.example.myexpenseapp.ui.theme.ExpensePurple
import com.example.myexpenseapp.ui.theme.ExpenseRed
import com.example.myexpenseapp.ui.theme.ExpenseRedSoft
import com.example.myexpenseapp.ui.theme.ExpenseTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun AdminScreen(
    user: AppUser,
    onBottomNavItem: (Int) -> Unit = {},
    onAddTransaction: () -> Unit = {},
    onManageUsers: () -> Unit = {},
    onManageGroups: () -> Unit = {},
    onReviewTransactions: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    ExpenseTheme {
        val context = androidx.compose.ui.platform.LocalContext.current
        val repo = remember(context) { ExpenseRepository.getInstance(context) }
        val notificationScope = rememberCoroutineScope()
        var userCount by remember { mutableStateOf(0) }
        var transactionCount by remember { mutableStateOf(0) }
        var groupCount by remember { mutableStateOf(0) }
        var notificationDialogOpen by remember { mutableStateOf(false) }
        var notifications by remember(user.id) { mutableStateOf<List<UserNotification>>(emptyList()) }

        LaunchedEffect(user.id) {
            notifications = runCatching {
                withContext(Dispatchers.IO) { repo.getUserNotifications(user.id) }
            }.getOrDefault(emptyList())
        }

        LaunchedEffect(notificationDialogOpen, user.id) {
            if (notificationDialogOpen) {
                val latest = runCatching {
                    withContext(Dispatchers.IO) { repo.getUserNotifications(user.id) }
                }.getOrNull() ?: return@LaunchedEffect
                notifications = latest
                runCatching {
                    withContext(Dispatchers.IO) { repo.markUserNotificationsRead(user.id) }
                }
                notifications = latest.map { it.copy(isRead = true) }
            }
        }

        LaunchedEffect(Unit) {
            val counts = runCatching {
                withContext(Dispatchers.IO) {
                    AdminSnapshot(
                        users = repo.getUserCount(),
                        transactions = repo.getTransactionCount(),
                        groups = repo.getGroupCount()
                    )
                }
            }.getOrNull() ?: return@LaunchedEffect
            userCount = counts.users
            transactionCount = counts.transactions
            groupCount = counts.groups
        }

        val navItems = listOf(
            ExpenseNavItem("Dashboard", ExpenseIcon.Dashboard),
            ExpenseNavItem("Users", ExpenseIcon.Users),
            ExpenseNavItem("Reports", ExpenseIcon.Reports),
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
                contentPadding = PaddingValues(start = 20.dp, top = 18.dp, end = 20.dp, bottom = 132.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                item {
                    ScreenHeader(
                        title = tr("Admin dashboard", "管理员控制台"),
                        subtitle = tr("A clear view of the workspace you manage.", "管理工作区的概览与统计。"),
                        icon = ExpenseIcon.Manage,
                        actionIcon = ExpenseIcon.Notification,
                        hasNotification = notifications.any { !it.isRead },
                        onAction = { notificationDialogOpen = true }
                    )
                }

                item {
                    ExpenseCard(
                        modifier = Modifier.fillMaxWidth(),
                        color = ExpensePurple
                    ) {
                        Column(modifier = Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "${tr("Good to see you", "欢迎回来")}, ${user.name.ifBlank { "admin" }}",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            Text(
                                text = tr("Keep the community safe, useful and moving.", "保障工作区安全高效运行。"),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.82f)
                            )
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AdminStat(
                            modifier = Modifier.weight(1f),
                            title = tr("Users", "用户总数"),
                            value = userCount.toString(),
                            icon = ExpenseIcon.Users,
                            tint = ExpensePurple,
                            background = ExpensePurple.copy(alpha = 0.10f)
                        )
                        AdminStat(
                            modifier = Modifier.weight(1f),
                            title = tr("Transactions", "交易记录"),
                            value = transactionCount.toString(),
                            icon = ExpenseIcon.Receipt,
                            tint = ExpenseBlue,
                            background = ExpenseBlueSoft
                        )
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AdminStat(
                            modifier = Modifier.weight(1f),
                            title = tr("Groups", "群组总数"),
                            value = groupCount.toString(),
                            icon = ExpenseIcon.Groups,
                            tint = ExpenseGreen,
                            background = ExpenseGreenSoft
                        )
                        AdminStat(
                            modifier = Modifier.weight(1f),
                            title = tr("System", "系统状态"),
                            value = tr("Live", "正常运行"),
                            icon = ExpenseIcon.Check,
                            tint = ExpenseOrange,
                            background = ExpenseOrangeSoft
                        )
                    }
                }

                item {
                    SectionHeader(title = tr("Manage workspace", "工作区管理"))
                }

                item {
                    AdminActionRow(
                        title = tr("Manage users", "用户管理"),
                        body = tr("Review accounts and access status.", "审核用户账号与权限状态。"),
                        icon = ExpenseIcon.Users,
                        tint = ExpensePurple,
                        onClick = onManageUsers
                    )
                }
                item {
                    AdminActionRow(
                        title = tr("Manage groups", "群组管理"),
                        body = tr("Keep shared spaces organised.", "管理所有共享群组。"),
                        icon = ExpenseIcon.Groups,
                        tint = ExpenseGreen,
                        onClick = onManageGroups
                    )
                }
                item {
                    AdminActionRow(
                        title = tr("Review transactions", "审查交易"),
                        body = tr("Browse all users' income and expense records.", "查看所有用户的收入与支出记录。"),
                        icon = ExpenseIcon.Receipt,
                        tint = ExpenseBlue,
                        onClick = onReviewTransactions
                    )
                }
                item {
                    SectionHeader(title = tr("Activity", "最近动态"))
                }
                item {
                    EmptyState(
                        icon = ExpenseIcon.TrendingUp,
                        title = tr("Audit feed is ready", "审计日志就绪"),
                        body = tr("Activity will appear here as management events are added to the data model.", "相关管理操作与事件将显示在此处。")
                    )
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
            ) {
                ExpenseBottomBar(
                    items = navItems,
                    selectedIndex = 0,
                    onItemClick = onBottomNavItem,
                    onCenterClick = onAddTransaction,
                    centerLabel = "Add"
                )
            }

            if (notificationDialogOpen) {
                AlertDialog(
                    onDismissRequest = { notificationDialogOpen = false },
                    title = { Text(tr("Notifications", "通知"), fontWeight = FontWeight.Bold) },
                    text = {
                        if (notifications.isEmpty()) {
                            Text(tr("You’re all caught up. New updates will appear here.", "目前没有新通知，有更新时会显示在这里。"))
                        } else {
                            LazyColumn(
                                modifier = Modifier.heightIn(max = 380.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(notifications, key = { it.id }) { notification ->
                                    val title = notification.title.ifBlank {
                                        if (notification.type == "ADMIN_ACCOUNT_BLOCKED") tr("Account blocked", "账号已锁定")
                                        else tr("Account update", "账号通知")
                                    }
                                    val message = notification.message.ifBlank {
                                        tr("There is an update that needs your attention.", "有一项需要你留意的更新。")
                                    }
                                    SwipeToDeleteItem(
                                        itemKey = notification.id,
                                        onDelete = {
                                            notifications = notifications.filterNot { it.id == notification.id }
                                            notificationScope.launch {
                                                withContext(Dispatchers.IO) {
                                                    repo.deleteUserNotification(notification.id, user.id)
                                                }
                                            }
                                        }
                                    ) { cardModifier ->
                                        Surface(
                                            modifier = cardModifier,
                                            shape = RoundedCornerShape(14.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(12.dp),
                                                verticalAlignment = Alignment.Top
                                            ) {
                                                NotificationIconBadge(notification.type)
                                                Spacer(Modifier.width(12.dp))
                                                Column(
                                                    modifier = Modifier.weight(1f),
                                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                                ) {
                                                    Text(
                                                        title,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 2
                                                    )
                                                    Text(
                                                        message,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    Text(
                                                        java.text.SimpleDateFormat("dd MMM yyyy, HH:mm", java.util.Locale.getDefault())
                                                            .format(java.util.Date(notification.createdAt)),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { notificationDialogOpen = false }) {
                            Text(tr("Done", "完成"))
                        }
                    }
                )
            }
        }
    }
}

private data class AdminSnapshot(
    val users: Int,
    val transactions: Int,
    val groups: Int
)

@Composable
private fun AdminStat(
    title: String,
    value: String,
    icon: ExpenseIcon,
    tint: Color,
    background: Color,
    modifier: Modifier = Modifier
) {
    ExpenseCard(modifier = modifier) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            IconBadge(icon = icon, background = background, tint = tint, size = 34.dp)
            Text(text = title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(text = value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun AdminActionRow(
    title: String,
    body: String,
    icon: ExpenseIcon,
    tint: Color,
    onClick: () -> Unit
) {
    ExpenseCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconBadge(icon = icon, background = tint.copy(alpha = 0.11f), tint = tint, size = 44.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                Text(text = body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            ExpenseIcon(icon = ExpenseIcon.ChevronRight, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
