package com.example.myexpenseapp.ui.screens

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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.entity.AppUser
import com.example.myexpenseapp.data.entity.UserNotification
import com.example.myexpenseapp.data.entity.UserRole
import com.example.myexpenseapp.data.repository.ExpenseRepository
import com.example.myexpenseapp.data.preferences.tr
import com.example.myexpenseapp.ui.theme.ExpenseBlue
import com.example.myexpenseapp.ui.theme.ExpenseGreen
import com.example.myexpenseapp.ui.theme.ExpenseGreenSoft
import com.example.myexpenseapp.ui.theme.ExpenseInk
import com.example.myexpenseapp.ui.theme.ExpenseLavender
import com.example.myexpenseapp.ui.theme.ExpensePurple
import com.example.myexpenseapp.ui.theme.ExpensePurpleSoft
import com.example.myexpenseapp.ui.theme.ExpenseRed
import com.example.myexpenseapp.ui.theme.ExpenseRedSoft
import com.example.myexpenseapp.ui.theme.ExpenseTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun AdminUsersScreen(
    currentAdmin: AppUser,
    onBack: () -> Unit = {},
    onBottomNavItem: (Int) -> Unit = {},
    onAddTransaction: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    ExpenseTheme {
        val context = LocalContext.current
        val repo = remember(context) { ExpenseRepository.getInstance(context) }
        val scope = rememberCoroutineScope()

        var searchQuery by remember { mutableStateOf("") }
        var usersList by remember { mutableStateOf<List<AppUser>>(emptyList()) }
        var errorMessage by remember { mutableStateOf<String?>(null) }
        var successMessage by remember { mutableStateOf<String?>(null) }
        var deleteTarget by remember { mutableStateOf<AppUser?>(null) }

        val loadUsers = {
            scope.launch {
                val list = withContext(Dispatchers.IO) { repo.getAllUsers() }
                usersList = list
            }
        }

        LaunchedEffect(Unit) {
            loadUsers()
        }

        val filteredUsers = usersList.filter {
            it.name.contains(searchQuery, ignoreCase = true) || it.email.contains(searchQuery, ignoreCase = true)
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
                contentPadding = PaddingValues(start = 20.dp, top = 16.dp, end = 20.dp, bottom = 110.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        BackButton(onClick = onBack)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tr("User Management", "用户管理"),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = tr("View and manage registered accounts.", "查看和管理已注册账号。"),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text(tr("Search by name or email...", "按姓名或邮箱搜索...")) },
                        leadingIcon = { ExpenseIcon(icon = ExpenseIcon.Search, modifier = Modifier.size(20.dp)) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp)
                    )
                }

                if (errorMessage != null) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = ExpenseRedSoft
                        ) {
                            Text(
                                text = errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                if (successMessage != null) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = ExpenseGreenSoft
                        ) {
                            Text(
                                text = successMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = ExpenseGreen,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                if (filteredUsers.isEmpty()) {
                    item {
                        EmptyState(
                            icon = ExpenseIcon.Users,
                            title = tr("No users found", "没有找到用户"),
                            body = if (searchQuery.isNotBlank()) tr("No users match '$searchQuery'.", "没有匹配“$searchQuery”的用户。") else tr("No registered users in system.", "系统中暂无注册用户。")
                        )
                    }
                } else {
                    items(filteredUsers, key = { it.id }) { targetUser ->
                        ExpenseCard(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconBadge(
                                        icon = if (targetUser.role == UserRole.ADMIN) ExpenseIcon.Manage else ExpenseIcon.Profile,
                                        background = if (targetUser.role == UserRole.ADMIN) ExpensePurple.copy(alpha = 0.15f) else ExpensePurpleSoft,
                                        tint = ExpensePurple,
                                        size = 44.dp
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(
                                                text = targetUser.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            RoleChip(role = targetUser.role)
                                        }
                                        Text(
                                            text = targetUser.email,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    StatusChip(isActive = targetUser.isActive)
                                }

                                Spacer(modifier = Modifier.height(14.dp))

                                // Lock / unlock and user-only deletion controls
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            errorMessage = null
                                            successMessage = null
                                            if (targetUser.id == currentAdmin.id) {
                                                errorMessage = tr("You cannot lock your own admin account.", "不能锁定自己的管理员账号。")
                                                return@Button
                                            }
                                            scope.launch {
                                                val locking = targetUser.isActive
                                                withContext(Dispatchers.IO) {
                                                    repo.updateUserStatus(targetUser.id, !locking)
                                                    repo.insertNotification(
                                                        UserNotification(
                                                            userId = targetUser.id,
                                                            type = if (locking) "ACCOUNT_LOCKED" else "ACCOUNT_UNLOCKED",
                                                            title = if (locking) tr("Account locked", "账号已锁定") else tr("Account unlocked", "账号已解锁"),
                                                            message = if (locking) {
                                                                tr("An administrator locked your account. Contact support if you need help.", "管理员已锁定你的账号。如需协助，请联系支持团队。")
                                                            } else {
                                                                tr("An administrator unlocked your account. You can sign in again.", "管理员已解锁你的账号，你现在可以重新登录。")
                                                            }
                                                        )
                                                    )
                                                }
                                                successMessage = if (locking) {
                                                    tr("Locked ${targetUser.name}'s account and notified them.", "已锁定 ${targetUser.name} 的账号并通知对方。")
                                                } else {
                                                    tr("Unlocked ${targetUser.name}'s account and notified them.", "已解锁 ${targetUser.name} 的账号并通知对方。")
                                                }
                                                loadUsers()
                                            }
                                        },
                                        modifier = Modifier.weight(1.2f).height(48.dp),
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (targetUser.isActive) ExpenseRed.copy(alpha = 0.10f) else ExpenseGreen.copy(alpha = 0.10f),
                                            contentColor = if (targetUser.isActive) ExpenseRed else ExpenseGreen
                                        )
                                    ) {
                                        Text(
                                            text = if (targetUser.isActive) tr("Lock account", "锁定账号") else tr("Unlock account", "解锁账号"),
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                    if (targetUser.role == UserRole.USER) {
                                        Button(
                                            onClick = { deleteTarget = targetUser },
                                            modifier = Modifier.weight(1f).height(48.dp),
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = ExpenseRed.copy(alpha = 0.18f),
                                                contentColor = ExpenseRed
                                            )
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Delete,
                                                contentDescription = tr("Delete user", "删除用户"),
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text(tr("Delete", "删除"), fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (deleteTarget != null) {
                val target = deleteTarget!!
                AlertDialog(
                    onDismissRequest = { deleteTarget = null },
                    title = { Text(tr("Delete user account?", "删除用户账号？")) },
                    text = { Text(tr("This permanently deletes ${target.name}'s account and its data. This action cannot be undone.", "这会永久删除 ${target.name} 的账号及其数据，且无法撤销。")) },
                    confirmButton = {
                        Button(
                            onClick = {
                                if (target.role == UserRole.ADMIN) {
                                    deleteTarget = null
                                    errorMessage = tr("Admin accounts cannot be deleted.", "管理员账号不能删除。")
                                    return@Button
                                }
                                scope.launch {
                                    withContext(Dispatchers.IO) { repo.deleteUser(target.id) }
                                    deleteTarget = null
                                    successMessage = tr("Deleted ${target.name}'s account.", "已删除 ${target.name} 的账号。")
                                    loadUsers()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ExpenseRed)
                        ) { Text(tr("Delete", "删除")) }
                    },
                    dismissButton = {
                        TextButton(onClick = { deleteTarget = null }) { Text(tr("Cancel", "取消")) }
                    }
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
            ) {
                ExpenseBottomBar(
                    items = navItems,
                    selectedIndex = 1,
                    onItemClick = onBottomNavItem,
                    onCenterClick = onAddTransaction,
                    centerLabel = tr("Add", "添加")
                )
            }
        }
    }
}

@Composable
private fun RoleChip(role: UserRole) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (role == UserRole.ADMIN) ExpensePurple else ExpenseBlue.copy(alpha = 0.12f)
    ) {
        Text(
            text = if (role == UserRole.ADMIN) tr("ADMIN", "管理员") else tr("USER", "用户"),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = if (role == UserRole.ADMIN) Color.White else ExpenseBlue
        )
    }
}

@Composable
private fun StatusChip(isActive: Boolean) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (isActive) ExpenseGreenSoft else ExpenseRedSoft
    ) {
        Text(
            text = if (isActive) tr("Active", "启用") else tr("Locked", "已锁定"),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = if (isActive) ExpenseGreen else ExpenseRed
        )
    }
}
