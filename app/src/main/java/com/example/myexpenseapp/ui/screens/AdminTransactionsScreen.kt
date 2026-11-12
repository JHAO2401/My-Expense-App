package com.example.myexpenseapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myexpenseapp.data.entity.AppUser
import com.example.myexpenseapp.data.entity.Category
import com.example.myexpenseapp.data.entity.Transaction
import com.example.myexpenseapp.data.entity.TransactionType
import com.example.myexpenseapp.data.entity.UserRole
import com.example.myexpenseapp.data.entity.Wallet
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.preferences.tr
import com.example.myexpenseapp.data.repository.ExpenseRepository
import com.example.myexpenseapp.ui.theme.ExpenseGreen
import com.example.myexpenseapp.ui.theme.ExpenseRed
import com.example.myexpenseapp.ui.theme.ExpenseTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AdminTransactionsScreen(
    currentAdmin: AppUser,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    ExpenseTheme {
        val context = androidx.compose.ui.platform.LocalContext.current
        val repository = remember(context) { ExpenseRepository.getInstance(context) }
        val scope = rememberCoroutineScope()
        var transactions by remember { mutableStateOf<List<Transaction>>(emptyList()) }
        var users by remember { mutableStateOf<Map<Long, AppUser>>(emptyMap()) }
        var wallets by remember { mutableStateOf<Map<Long, Wallet>>(emptyMap()) }
        var categories by remember { mutableStateOf<Map<Long, Category>>(emptyMap()) }
        var filter by remember { mutableStateOf<TransactionType?>(null) }
        var pendingDelete by remember { mutableStateOf<Transaction?>(null) }
        var pendingReport by remember { mutableStateOf<Transaction?>(null) }
        var statusMessage by remember { mutableStateOf<String?>(null) }

        fun reloadData() {
            scope.launch {
                val data = withContext(Dispatchers.IO) {
                    val allUsers = repository.getAllUsers()
                    val hiddenTransactionIds = repository.getAdminHiddenTransactionIds(currentAdmin.id)
                    val allTransactions = repository.getAllTransactions().filterNot { it.id in hiddenTransactionIds }
                    val allWallets = allUsers.flatMap { repository.getWalletsByUser(it.id) }.associateBy { it.id }
                    val allCategories = allUsers.flatMap { user ->
                        repository.getCategories(user.id, "EXPENSE") + repository.getCategories(user.id, "INCOME")
                    }.distinctBy { it.id }.associateBy { it.id }
                    AdminTransactionData(allTransactions, allUsers.associateBy { it.id }, allWallets, allCategories)
                }
                transactions = data.transactions
                users = data.users
                wallets = data.wallets
                categories = data.categories
            }
        }

        LaunchedEffect(currentAdmin.id) { reloadData() }

        val visibleTransactions = transactions.filter { filter == null || it.type == filter }

        Column(
            modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                androidx.compose.foundation.layout.Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) { BackButton(onClick = onBack) }
                Column(Modifier.padding(start = 12.dp)) {
                    Text(
                        tr("Review transactions", "交易记录审核"),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        tr("${transactions.size} transactions", "${transactions.size} 笔交易"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            statusMessage?.let { message ->
                Text(
                    message,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = filter == null,
                    onClick = { filter = null },
                    label = { Text(tr("All", "全部")) }
                )
                FilterChip(
                    selected = filter == TransactionType.EXPENSE,
                    onClick = { filter = TransactionType.EXPENSE },
                    label = { Text(tr("Expense", "支出")) }
                )
                FilterChip(
                    selected = filter == TransactionType.INCOME,
                    onClick = { filter = TransactionType.INCOME },
                    label = { Text(tr("Income", "收入")) }
                )
            }
            if (visibleTransactions.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        tr("No transactions found", "没有交易记录"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(visibleTransactions, key = { it.id }) { transaction ->
                        val category = transaction.categoryId?.let(categories::get)
                        val wallet = wallets[transaction.walletId]
                        val owner = users[transaction.userId]
                        val isExpense = transaction.type == TransactionType.EXPENSE
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            transaction.note?.takeIf { it.isNotBlank() }
                                                ?: category?.name
                                                ?: transaction.type.name,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            owner?.email ?: tr("Unknown user", "未知用户"),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        "${if (isExpense) "−" else "+"}${AppSettings.formatAmount(transaction.amount)}",
                                        fontWeight = FontWeight.Bold,
                                        color = if (isExpense) ExpenseRed else ExpenseGreen,
                                        fontSize = 14.sp
                                    )
                                }
                                Spacer(Modifier.height(1.dp))
                                Text(
                                    text = "${category?.name ?: tr("Uncategorized", "未分类")} · ${wallet?.name ?: tr("Wallet unavailable", "钱包不可用")}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())
                                        .format(Date(transaction.date)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    if (owner?.role == UserRole.USER) {
                                        TextButton(onClick = { pendingReport = transaction }) {
                                            Text(tr("Report", "举报"), color = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                    TextButton(onClick = { pendingDelete = transaction }) {
                                        Text(tr("Delete", "删除"), color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        pendingDelete?.let { transaction ->
            AlertDialog(
                onDismissRequest = { pendingDelete = null },
                title = { Text(tr("Remove from review?", "从审核列表移除？")) },
                text = { Text(tr("This hides the transaction from the admin review list. The user's record remains saved.", "这只会将交易从管理员审核列表隐藏，用户的记录仍会保留。")) },
                confirmButton = {
                    TextButton(onClick = {
                        pendingDelete = null
                        scope.launch {
                            val hidden = withContext(Dispatchers.IO) {
                                repository.hideTransactionFromAdmin(transaction.id, currentAdmin.id)
                            }
                            statusMessage = if (hidden) {
                                tr("Transaction removed from your review list. The user's record is unchanged.", "交易已从审核列表移除，用户记录未更改。")
                            } else {
                                tr("Could not remove this transaction from the review list.", "无法从审核列表移除这笔交易。")
                            }
                            reloadData()
                        }
                    }) { Text(tr("Delete", "删除"), color = MaterialTheme.colorScheme.error) }
                },
                dismissButton = {
                    TextButton(onClick = { pendingDelete = null }) { Text(tr("Cancel", "取消")) }
                }
            )
        }

        pendingReport?.let { transaction ->
            val owner = users[transaction.userId]
            AlertDialog(
                onDismissRequest = { pendingReport = null },
                title = { Text(tr("Report illegal transaction?", "举报非法交易？")) },
                text = {
                    Text(
                        tr(
                            "Report this transaction as illegal? Three different reported transactions will block the user's account.",
                            "确认举报这笔非法交易吗？同一用户有 3 笔不同交易被举报后，账号会被锁定。"
                        )
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        pendingReport = null
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                repository.reportIllegalTransaction(transaction.id, currentAdmin.id)
                            }
                            statusMessage = when {
                                result == null -> tr("Could not report this transaction.", "无法举报这笔交易。")
                                result.alreadyReported -> tr(
                                    "This transaction was already reported (${result.reportCount}/3).",
                                    "这笔交易之前已举报（${result.reportCount}/3）。"
                                )
                                result.accountBlocked -> tr(
                                    "${owner?.name ?: "User"}'s account was blocked after 3 reports.",
                                    "该用户已有 3 笔非法交易举报，账号已锁定。"
                                )
                                else -> tr(
                                    "Report saved (${result.reportCount}/3).",
                                    "举报已记录（${result.reportCount}/3）。"
                                )
                            }
                            reloadData()
                        }
                    }) { Text(tr("Report", "举报"), color = MaterialTheme.colorScheme.error) }
                },
                dismissButton = {
                    TextButton(onClick = { pendingReport = null }) { Text(tr("Cancel", "取消")) }
                }
            )
        }
    }
}

private data class AdminTransactionData(
    val transactions: List<Transaction>,
    val users: Map<Long, AppUser>,
    val wallets: Map<Long, Wallet>,
    val categories: Map<Long, Category>
)
