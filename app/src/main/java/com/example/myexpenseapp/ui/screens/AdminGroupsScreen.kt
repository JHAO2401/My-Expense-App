package com.example.myexpenseapp.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.myexpenseapp.data.entity.Group
import com.example.myexpenseapp.data.entity.UserNotification
import com.example.myexpenseapp.data.preferences.tr
import com.example.myexpenseapp.data.repository.ExpenseRepository
import com.example.myexpenseapp.ui.theme.ExpenseBlue
import com.example.myexpenseapp.ui.theme.ExpenseBlueSoft
import com.example.myexpenseapp.ui.theme.ExpenseGreen
import com.example.myexpenseapp.ui.theme.ExpenseGreenSoft
import com.example.myexpenseapp.ui.theme.ExpenseInk
import com.example.myexpenseapp.ui.theme.ExpenseLavender
import com.example.myexpenseapp.ui.theme.ExpenseRed
import com.example.myexpenseapp.ui.theme.ExpenseRedSoft
import com.example.myexpenseapp.ui.theme.ExpenseTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AdminGroupsScreen(
    onBack: () -> Unit = {},
    onBottomNavItem: (Int) -> Unit = {},
    onAddTransaction: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    ExpenseTheme {
        val context = LocalContext.current
        val repo = remember(context) { ExpenseRepository.getInstance(context) }
        val scope = rememberCoroutineScope()

        var groupsList by remember { mutableStateOf<List<Group>>(emptyList()) }
        var successMessage by remember { mutableStateOf<String?>(null) }

        val loadGroups = {
            scope.launch {
                val list = withContext(Dispatchers.IO) { repo.getAllGroups() }
                groupsList = list
            }
        }

        LaunchedEffect(Unit) {
            loadGroups()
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
                                text = "Group Management",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "View and manage all workspace groups.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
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

                if (groupsList.isEmpty()) {
                    item {
                        EmptyState(
                            icon = ExpenseIcon.Groups,
                            title = "No groups created",
                            body = "Workspace users have not created any groups yet."
                        )
                    }
                } else {
                    items(groupsList, key = { it.id }) { group ->
                        ExpenseCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconBadge(
                                        icon = ExpenseIcon.Groups,
                                        background = ExpenseBlueSoft,
                                        tint = ExpenseBlue,
                                        size = 48.dp
                                    )
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = group.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "Created: ${formatDate(group.createdAt)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = if (group.isBlocked) ExpenseRed.copy(alpha = 0.12f) else ExpenseGreen.copy(alpha = 0.12f)
                                    ) {
                                        Text(
                                            text = if (group.isBlocked) "Blocked" else "Active",
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (group.isBlocked) ExpenseRed else ExpenseGreen
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            scope.launch {
                                                val blocked = !group.isBlocked
                                                val updated = withContext(Dispatchers.IO) {
                                                    val changed = repo.updateGroupBlocked(group.id, blocked)
                                                    if (changed) {
                                                        val members = repo.getGroupMembers(group.id)
                                                        members.forEach { member ->
                                                            repo.insertNotification(
                                                                UserNotification(
                                                                    userId = member.id,
                                                                    type = if (blocked) "GROUP_BLOCKED" else "GROUP_UNBLOCKED",
                                                                    title = if (blocked) tr("Group blocked", "群组已封锁") else tr("Group unblocked", "群组已解封"),
                                                                    message = if (blocked) {
                                                                        tr("The group '${group.name}' was blocked by an administrator.", "管理员已封锁群组“${group.name}”。")
                                                                    } else {
                                                                        tr("The group '${group.name}' was unblocked by an administrator.", "管理员已解除群组“${group.name}”的封锁。")
                                                                    }
                                                                )
                                                            )
                                                        }
                                                    }
                                                    changed
                                                }
                                                successMessage = if (updated) {
                                                    if (blocked) tr("Blocked group '${group.name}' and notified its members.", "已封锁群组“${group.name}”并通知成员。")
                                                    else tr("Unblocked group '${group.name}' and notified its members.", "已解封群组“${group.name}”并通知成员。")
                                                } else {
                                                    tr("Could not update group status.", "无法更新群组状态。")
                                                }
                                                loadGroups()
                                            }
                                        },
                                        modifier = Modifier.weight(1f).height(48.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (group.isBlocked) ExpenseGreen.copy(alpha = 0.10f) else ExpenseRed.copy(alpha = 0.10f),
                                            contentColor = if (group.isBlocked) ExpenseGreen else ExpenseRed
                                        )
                                    ) {
                                        Text(
                                            if (group.isBlocked) "Unblock group" else "Block group",
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            scope.launch {
                                                withContext(Dispatchers.IO) { repo.deleteGroup(group.id) }
                                                successMessage = "Deleted group '${group.name}'."
                                                loadGroups()
                                            }
                                        },
                                        modifier = Modifier.weight(1f).height(48.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = ExpenseRed.copy(alpha = 0.18f),
                                            contentColor = ExpenseRed
                                        )
                                    ) {
                                        Text("Delete", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                                    }
                                }
                            }
                        }
                    }
                }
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
                    centerLabel = "Add"
                )
            }
        }
    }
}

private fun formatDate(timestamp: Long): String {
    return SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date(timestamp))
}
