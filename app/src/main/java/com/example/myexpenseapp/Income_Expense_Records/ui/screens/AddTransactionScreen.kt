package com.example.myexpenseapp.ui.screens

import com.example.myexpenseapp.ui.components.mooOnBackground

import com.example.myexpenseapp.ui.components.rememberAppFeedback
import com.example.myexpenseapp.ui.components.rememberFeedbackMessage
import com.example.myexpenseapp.ui.components.FeedbackTone

import com.example.myexpenseapp.data.preferences.tr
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.WarningAmber
import com.example.myexpenseapp.ui.components.AppAlertDialog as AlertDialog
import androidx.compose.material3.Icon
import com.example.myexpenseapp.ui.components.Button
import androidx.compose.material3.ButtonDefaults
import com.example.myexpenseapp.ui.components.ExpandableSection
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LinearProgressIndicator
import com.example.myexpenseapp.ui.components.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.example.myexpenseapp.ui.components.TextButton
import androidx.compose.runtime.Composable
import com.example.myexpenseapp.ui.components.RemoteContent
import com.example.myexpenseapp.ui.components.RemoteLoadEffect
import com.example.myexpenseapp.ui.components.SkeletonLayout
import com.example.myexpenseapp.ui.components.rememberRemoteContentState
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.entity.Budget
import com.example.myexpenseapp.data.entity.BudgetPeriodType
import com.example.myexpenseapp.data.entity.budgetPeriodBounds
import com.example.myexpenseapp.data.entity.Category
import com.example.myexpenseapp.data.entity.CategoryType
import com.example.myexpenseapp.data.entity.Transaction
import com.example.myexpenseapp.data.entity.SavingsGoal
import com.example.myexpenseapp.data.entity.TransactionType
import com.example.myexpenseapp.data.entity.Wallet
import com.example.myexpenseapp.ui.components.CompactAmountVisualTransformation
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.repository.ExpenseRepository
import com.example.myexpenseapp.ui.theme.ExpenseBlue
import com.example.myexpenseapp.ui.theme.ExpenseGreen
import com.example.myexpenseapp.ui.theme.ExpensePurple
import com.example.myexpenseapp.ui.theme.ExpenseRed
import com.example.myexpenseapp.ui.theme.ExpenseTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Locale

/** Show the income and expense entry form. */
@Composable
fun AddTransactionScreen(
    userId: Long,
    onTransactionSaved: () -> Unit = {},
    onBack: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    ExpenseTheme {
        val context = androidx.compose.ui.platform.LocalContext.current
        val repo = remember(context) { ExpenseRepository.getInstance(context) }
        val scope = rememberCoroutineScope()
    val appFeedback = rememberAppFeedback()

        var isExpense by remember { mutableStateOf(true) }
        var amount by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }
        var wallets by remember { mutableStateOf<List<Wallet>>(emptyList()) }
        var categories by remember { mutableStateOf<List<Category>>(emptyList()) }
        var selectedWallet by remember { mutableStateOf<Wallet?>(null) }
        var selectedCategory by remember { mutableStateOf<Category?>(null) }
        var showCardEditor by remember { mutableStateOf(false) }
        var error by rememberFeedbackMessage(FeedbackTone.ERROR)
        var isSaving by remember { mutableStateOf(false) }
        var showBalanceWarning by remember { mutableStateOf(false) }
        var showBudgetEditor by remember { mutableStateOf(false) }
        var budgets by remember { mutableStateOf<List<Budget>>(emptyList()) }
        var transactions by remember { mutableStateOf<List<Transaction>>(emptyList()) }
        var savingsGoals by remember { mutableStateOf<List<SavingsGoal>>(emptyList()) }
        var editingBudget by remember { mutableStateOf<Budget?>(null) }
        var budgetPeriodType by remember { mutableStateOf(BudgetPeriodType.DAILY) }
        var budgetAmountInput by remember { mutableStateOf("") }
        var budgetError by rememberFeedbackMessage(FeedbackTone.ERROR)

        val loadState = rememberRemoteContentState(userId)
        val categoryLoadState = rememberRemoteContentState(userId, isExpense)
        RemoteLoadEffect(loadState,enabled=!showCardEditor) {
            loadState.load(
                fetch = {
                    withContext(Dispatchers.IO) {
                        coroutineScope {
                            val walletRequest = async {
                                repo.getWalletsByUser(userId)
                            }
                            val budgetRequest = async { repo.getBudgetsByUser(userId) }
                            val transactionRequest = async { repo.getTransactionsByUser(userId) }
                            val goalRequest = async { repo.getSavingsGoalsByUser(userId) }
                            AddTransactionSnapshot(walletRequest.await(), budgetRequest.await(), transactionRequest.await(), goalRequest.await())
                        }
                    }
                },
                publish = { data ->
                    wallets = data.wallets
                    selectedWallet = data.wallets.firstOrNull { it.id == (selectedWallet?.id ?: AppSettings.getSelectedWalletId(context,userId)) }
                        ?: data.wallets.firstOrNull { it.isDefault } ?: data.wallets.firstOrNull()
                    budgets = data.budgets
                    transactions = data.transactions
                    savingsGoals = data.goals
                }
            )
        }
        RemoteLoadEffect(categoryLoadState) {
            categoryLoadState.load(
                fetch = {
                    val type = if (isExpense) CategoryType.EXPENSE else CategoryType.INCOME
                    withContext(Dispatchers.IO) { repo.getCategories(userId, type.name) }
                },
                publish = { loaded ->
                    categories = loaded
                    selectedCategory = loaded.firstOrNull { it.id == selectedCategory?.id } ?: loaded.firstOrNull()
                }
            )
        }

        if(showCardEditor) {
            WalletCardsScreen(userId=userId,initialAction=WalletCardAction.ADD,onBack={showCardEditor=false;loadState.retry()})
            return@ExpenseTheme
        }

        val amountValue = amount.toDoubleOrNull()
        val budgetStatuses = budgets.map { budget ->
            val (start, end) = budgetPeriodBounds(budget.periodType,timeZoneId=budget.timeZoneId)
            val spent = transactions.filter { tx ->
                tx.type == TransactionType.EXPENSE && tx.date in maxOf(start,budget.startDate)..end &&
                    (budget.categoryId == null || tx.categoryId == budget.categoryId)
            }.sumOf { it.amount }
            AddBudgetStatus(budget, spent, budget.amount - spent)
        }.sortedBy { if (it.budget.periodType == BudgetPeriodType.DAILY) 0 else 1 }
        val canSave = amountValue != null && amountValue > 0.0 && selectedWallet != null && selectedCategory != null && !isSaving
        val availableSavings = savingsGoals.sumOf { it.currentAmount.coerceAtLeast(0.0) }
        val accent = if (isExpense) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary

        fun startBudgetEditor(budget: Budget? = null, initialType: BudgetPeriodType = BudgetPeriodType.DAILY) {
            editingBudget = budget
            budgetPeriodType = budget?.periodType ?: initialType
            budgetAmountInput = budget?.let { String.format(Locale.US, "%.2f", AppSettings.convertFromBaseCurrency(it.amount)) }.orEmpty()
            budgetError = null
            showBudgetEditor = true
        }

        fun saveTransaction(wallet: Wallet, category: Category, baseAmount: Double) {
            val transaction = Transaction(
                walletId = wallet.id,
                categoryId = category.id,
                userId = userId,
                amount = baseAmount,
                type = if (isExpense) TransactionType.EXPENSE else TransactionType.INCOME,
                note = note.trim().ifBlank { null },
                date = System.currentTimeMillis()
            )
            scope.launch {
                isSaving = true
                error = null
                try {
                    withContext(Dispatchers.IO) { repo.insertTransaction(transaction) }
                    appFeedback.success(tr("Transaction saved", "交易已保存"))
                    onTransactionSaved()
                } catch (cancelled: kotlinx.coroutines.CancellationException) {throw cancelled}
                catch (exception: Exception) {
                    error = exception.message ?: tr("Could not save this transaction.", "无法保存此笔交易。")
                } finally {
                    isSaving = false
                }
            }
        }

        if (showBudgetEditor) {
            AlertDialog(
                onDismissRequest = { showBudgetEditor = false },
                title = { Text(if (editingBudget == null) tr("Set budget", "设置预算") else tr("Edit budget", "编辑预算")) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            com.example.myexpenseapp.ui.components.FilterChip(selected = budgetPeriodType == BudgetPeriodType.DAILY, onClick = { budgetPeriodType = BudgetPeriodType.DAILY }, label = { Text(tr("Daily", "每日")) })
                            com.example.myexpenseapp.ui.components.FilterChip(selected = budgetPeriodType == BudgetPeriodType.MONTHLY, onClick = { budgetPeriodType = BudgetPeriodType.MONTHLY }, label = { Text(tr("Monthly", "每月")) })
                        }
                        OutlinedTextField(
                            value = budgetAmountInput,
                            onValueChange = { budgetAmountInput = it.filter { c -> c.isDigit() || c == '.' }; budgetError = null },
                            label = { Text("${tr("Limit", "限额")} (${AppSettings.currentCurrency.symbol})") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true
                        )
                        
                    }
                },
                confirmButton = {
                    com.example.myexpenseapp.ui.components.Button(onClick = {
                        val value = budgetAmountInput.toDoubleOrNull()
                        if (value == null || value <= 0) {
                            budgetError = tr("Enter a valid budget amount.", "请输入有效预算金额。")
                        } else {
                            appFeedback.launch(scope, tr("Budget saved", "预算已保存")) {
                                val (start, end) = budgetPeriodBounds(budgetPeriodType)
                                val refreshedBudgets = withContext(Dispatchers.IO) {
                                    val old = editingBudget ?: budgets.firstOrNull { it.periodType == budgetPeriodType }
                                    val collision = budgets.firstOrNull { it.periodType == budgetPeriodType && it.id != old?.id }
                                    if (collision != null) repo.deleteBudget(collision.id, userId)
                                    val updated = Budget(
                                        id = old?.id ?: 0,
                                        userId = userId,
                                        amount = AppSettings.convertToBaseCurrency(value),
                                        periodMonth = Calendar.getInstance().get(Calendar.MONTH) + 1,
                                        startDate = start,
                                        endDate = end,
                                        alertThreshold = old?.alertThreshold ?: 0.8,
                                        periodType = budgetPeriodType
                                    )
                                    if (old == null) repo.insertBudget(updated) else repo.updateBudget(updated)
                                    repo.getBudgetsByUser(userId)
                                }
                                budgets = refreshedBudgets
                                showBudgetEditor = false
                            }
                        }
                    }) { Text(tr("Save", "保存")) }
                },
                dismissButton = { com.example.myexpenseapp.ui.components.OutlinedButton(onClick = { showBudgetEditor = false }) { Text(tr("Cancel", "取消")) } }
            )
        }

        if (showBalanceWarning) {
            val warningWallet = selectedWallet
            val warningCategory = selectedCategory
            val warningAmount = amountValue?.let {runCatching {AppSettings.convertToBaseMoney(it)}.getOrDefault(0.0)} ?: 0.0
            val shortfall = (warningAmount - (warningWallet?.balance ?: 0.0)).coerceAtLeast(0.0)
            AlertDialog(
                onDismissRequest = { showBalanceWarning = false }, stackActions=true,
                icon = {
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.errorContainer) {
                        Box(Modifier.size(56.dp), contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Outlined.WarningAmber,
                                contentDescription = tr("Warning", "警告"),
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }
                },
                title = {
                    Text(
                        tr("Not enough money", "余额不足"),
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                text = {
                    Text(
                        tr(
                            "This expense is ${AppSettings.formatAmount(shortfall)} over your wallet balance. You have ${AppSettings.formatAmount(availableSavings)} in savings goals. Would you like to use savings?",
                            "这笔支出还差 ${AppSettings.formatAmount(shortfall)}。储蓄目标中共有 ${AppSettings.formatAmount(availableSavings)}，要动用储蓄吗？"
                        ),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                },
                confirmButton = {
                    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        com.example.myexpenseapp.ui.components.OutlinedButton(modifier=Modifier.fillMaxWidth(),onClick = {
                            showBalanceWarning = false
                            val wallet = warningWallet
                            val category = warningCategory
                            if (wallet != null && category != null) saveTransaction(wallet, category, warningAmount)
                        }) { Text(tr("Continue anyway", "仍然继续")) }
                        if (availableSavings > 0.0) {
                            com.example.myexpenseapp.ui.components.Button(modifier=Modifier.fillMaxWidth(),onClick = {
                                val wallet = warningWallet
                                val category = warningCategory
                                showBalanceWarning = false
                                if (wallet != null && category != null) {
                                    scope.launch {
                                        isSaving = true
                                        error = null
                                        try {
                                            withContext(Dispatchers.IO) {
                                                repo.insertTransactionUsingSavings(
                                                    Transaction(
                                                        walletId = wallet.id,
                                                        categoryId = category.id,
                                                        userId = userId,
                                                        amount = warningAmount,
                                                        type = TransactionType.EXPENSE,
                                                        note = note.trim().ifBlank { null },
                                                        date = System.currentTimeMillis()
                                                    )
                                                )
                                            }
                                            appFeedback.success(tr("Transaction saved", "交易已保存"))
                    onTransactionSaved()
                                        } catch (cancelled: kotlinx.coroutines.CancellationException) {throw cancelled}
                catch (exception: Exception) {
                                            error = exception.message ?: tr("Could not use savings for this expense.", "无法动用储蓄支付这笔支出。")
                                        } finally {
                                            isSaving = false
                                        }
                                    }
                                }
                            }) { Text(tr("Use savings", "动用储蓄"), color = MaterialTheme.colorScheme.onPrimary) }
                        }
                    }
                },
                dismissButton = {
                    com.example.myexpenseapp.ui.components.OutlinedButton(onClick = { showBalanceWarning = false }) {
                        Text(tr("Cancel", "取消"))
                    }
                }
            )
        }

        Box(
            modifier = modifier
                .fillMaxSize()
                .mooOnBackground()
        ) {
            RemoteContent(loadState, SkeletonLayout.FORM, additionalState = categoryLoadState, onBack = onBack) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(PaddingValues(start = 20.dp, top = 16.dp, end = 20.dp, bottom = 28.dp)),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BackButton(onClick = onBack)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = if (isExpense) tr("Add expense", "添加支出") else tr("Add income", "添加收入"),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = tr("Choose a wallet and category for this entry", "为这笔记录选择钱包与分类"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                ExpenseCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        FormLabel(tr("Transaction type", "交易类型"))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            TypeChoice(
                                modifier = Modifier.weight(1f),
                                label = tr("Expense", "支出"),
                                icon = ExpenseIcon.ArrowDown,
                                selected = isExpense,
                                tint = MaterialTheme.colorScheme.error,
                                onClick = {
                                    isExpense = true
                                    selectedCategory = null
                                }
                            )
                            TypeChoice(
                                modifier = Modifier.weight(1f),
                                label = tr("Income", "收入"),
                                icon = ExpenseIcon.ArrowUp,
                                selected = !isExpense,
                                tint = MaterialTheme.colorScheme.tertiary,
                                onClick = {
                                    isExpense = false
                                    selectedCategory = null
                                }
                            )
                        }
                    }
                }

                Column {
                    FormLabel(tr("Amount", "金额"))
                    OutlinedTextField(
                        value = amount,
                        onValueChange = { value ->
                            amount = value.filter { it.isDigit() || it == '.' }
                            error = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("${tr("Amount in", "金额")} ${AppSettings.currentCurrency.symbol}") },
                        leadingIcon = {
                            Text(AppSettings.currentCurrency.symbol, fontWeight = FontWeight.Medium, color = accent)
                        },
                        visualTransformation = CompactAmountVisualTransformation,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(10.dp)
                    )
                }

                if (isExpense) {
                    ExpandableSection(tr("Expense budgets", "支出预算"),"expense-budgets") {
                            if (budgetStatuses.isEmpty()) {
                                Text(tr("No daily or monthly budget set yet.", "还没有设置每日或每月预算。"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TextButton(onClick = { startBudgetEditor(initialType = BudgetPeriodType.DAILY) }) { Text(tr("Set daily", "设置每日")) }
                                    TextButton(onClick = { startBudgetEditor(initialType = BudgetPeriodType.MONTHLY) }) { Text(tr("Set monthly", "设置每月")) }
                                }
                            } else {
                                budgetStatuses.forEach { status ->
                                    RecordActions(tr("Budget", "预算"), listOf(
                                        RecordAction(tr("Edit", "编辑"), ExpenseIcon.Settings) { startBudgetEditor(status.budget) }
                                    ), tag = "expense-budget-" + status.budget.id) { interaction ->
                                    Column(interaction.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                if (status.budget.periodType == BudgetPeriodType.DAILY) tr("Today", "今天") else tr("This month", "本月"),
                                                modifier = Modifier.weight(1f),
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(tr("Spent", "已花"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(
                                                "−${AppSettings.formatAmount(status.spent)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        }
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(tr("Limit", "限额"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(AppSettings.formatAmount(status.budget.amount), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                        }
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(tr("Remaining", "剩余"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(AppSettings.formatAmount(status.remaining.coerceAtLeast(0.0)), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, color = if (status.remaining < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                                        }
                                        LinearProgressIndicator(
                                            progress = { (status.spent / status.budget.amount).toFloat().coerceIn(0f, 1f) },
                                            modifier = Modifier.fillMaxWidth(),
                                            color = if (status.remaining < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (budgets.none { it.periodType == BudgetPeriodType.DAILY }) TextButton(onClick = { startBudgetEditor(initialType = BudgetPeriodType.DAILY) }) { Text(tr("+ Daily", "+ 每日")) }
                                    if (budgets.none { it.periodType == BudgetPeriodType.MONTHLY }) TextButton(onClick = { startBudgetEditor(initialType = BudgetPeriodType.MONTHLY) }) { Text(tr("+ Monthly", "+ 每月")) }
                                }
                            }
                    }
                }

                TransactionWalletPicker(userId,wallets,selectedWallet,availableSavings,
                    onSelected={selectedWallet=it;AppSettings.setSelectedWallet(context,userId,it.id,it.name,it.color)},onAddCard={showCardEditor=true})
                TransactionCategoryPicker(categories,selectedCategory) {selectedCategory=it}

                Column {
                    FormLabel(if (isExpense) tr("What was this expense for?", "这笔支出是什么？") else tr("What was this income for?", "这笔收入是什么？"))
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(if (isExpense) tr("Optional, e.g. lunch or taxi", "选填，例如午餐或打车") else tr("Optional description", "选填备注说明")) },
                        leadingIcon = { ExpenseIcon(ExpenseIcon.Receipt, modifier = Modifier.size(20.dp)) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp)
                    )
                }

                

                Button(
                    onClick = {
                        if (!canSave) {
                            error = tr("Choose a valid amount, wallet and category.", "请输入有效金额，并选择钱包和分类。")
                            return@Button
                        }
                        val wallet = selectedWallet ?: return@Button
                        val category = selectedCategory ?: return@Button
                        val baseAmount = try {AppSettings.convertToBaseMoney(amountValue ?: 0.0)}
                                    catch(failure: IllegalArgumentException) {error=failure.message;return@Button}
                        if (isExpense && baseAmount > wallet.balance) {
                            showBalanceWarning = true
                        } else {
                            saveTransaction(wallet, category, baseAmount)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp),
                    enabled = !isSaving,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    if (isSaving) {
                        Text(tr("Saving…", "保存中..."))
                    } else {
                        Text(tr("Save transaction", "保存交易"), fontWeight = FontWeight.Medium)
                    }
                }
            }
            }
        }
    }
}

private data class AddTransactionSnapshot(
    val wallets: List<Wallet>,
    val budgets: List<Budget>,
    val transactions: List<Transaction>,
    val goals: List<SavingsGoal>
)

private data class AddBudgetStatus(val budget: Budget, val spent: Double, val remaining: Double)

@Composable
private fun TypeChoice(
    label: String,
    icon: ExpenseIcon,
    selected: Boolean,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(
            width = 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ExpenseIcon(icon = icon, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun SelectorField(
    label: String,
    icon: ExpenseIcon,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 15.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ExpenseIcon(icon = icon, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.width(10.dp))
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
            ExpenseIcon(icon = ExpenseIcon.ChevronRight, modifier = Modifier.size(19.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
