package com.example.myexpenseapp.ui.screens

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
import androidx.compose.foundation.layout.height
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LinearProgressIndicator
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
import com.example.myexpenseapp.ui.theme.ExpenseLavender
import com.example.myexpenseapp.ui.theme.ExpensePurple
import com.example.myexpenseapp.ui.theme.ExpenseRed
import com.example.myexpenseapp.ui.theme.ExpenseRedSoft
import com.example.myexpenseapp.ui.theme.ExpenseTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Locale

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

        var isExpense by remember { mutableStateOf(true) }
        var amount by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }
        var wallets by remember { mutableStateOf<List<Wallet>>(emptyList()) }
        var categories by remember { mutableStateOf<List<Category>>(emptyList()) }
        var selectedWallet by remember { mutableStateOf<Wallet?>(null) }
        var selectedCategory by remember { mutableStateOf<Category?>(null) }
        var walletMenuOpen by remember { mutableStateOf(false) }
        var categoryMenuOpen by remember { mutableStateOf(false) }
        var error by remember { mutableStateOf<String?>(null) }
        var isSaving by remember { mutableStateOf(false) }
        var showBalanceWarning by remember { mutableStateOf(false) }
        var showBudgetWarning by remember { mutableStateOf(false) }
        var showBudgetEditor by remember { mutableStateOf(false) }
        var budgets by remember { mutableStateOf<List<Budget>>(emptyList()) }
        var transactions by remember { mutableStateOf<List<Transaction>>(emptyList()) }
        var savingsGoals by remember { mutableStateOf<List<SavingsGoal>>(emptyList()) }
        var editingBudget by remember { mutableStateOf<Budget?>(null) }
        var budgetPeriodType by remember { mutableStateOf(BudgetPeriodType.DAILY) }
        var budgetAmountInput by remember { mutableStateOf("") }
        var budgetError by remember { mutableStateOf<String?>(null) }

        LaunchedEffect(userId) {
            var loadedWallets = withContext(Dispatchers.IO) { repo.getWalletsByUser(userId) }
            if (loadedWallets.isEmpty()) {
                withContext(Dispatchers.IO) {
                    repo.insertWallet(Wallet(userId = userId, name = "Main Wallet", isDefault = true))
                }
                loadedWallets = withContext(Dispatchers.IO) { repo.getWalletsByUser(userId) }
            }
            wallets = loadedWallets
            selectedWallet = loadedWallets.firstOrNull { it.isDefault } ?: loadedWallets.firstOrNull()
            budgets = withContext(Dispatchers.IO) { repo.getBudgetsByUser(userId) }
            transactions = withContext(Dispatchers.IO) { repo.getTransactionsByUser(userId) }
            savingsGoals = withContext(Dispatchers.IO) { repo.getSavingsGoalsByUser(userId) }
        }

        LaunchedEffect(userId, isExpense) {
            val type = if (isExpense) CategoryType.EXPENSE else CategoryType.INCOME
            val loadedCategories = withContext(Dispatchers.IO) { repo.getCategories(userId, type.name) }
            categories = loadedCategories
            selectedCategory = loadedCategories.firstOrNull()
        }

        val amountValue = amount.toDoubleOrNull()
        val budgetStatuses = budgets.distinctBy { it.periodType }.map { budget ->
            val (start, end) = budgetPeriodBounds(budget.periodType)
            val spent = transactions.filter { tx ->
                tx.type == TransactionType.EXPENSE && tx.date in start..end &&
                    (budget.categoryId == null || tx.categoryId == budget.categoryId)
            }.sumOf { it.amount }
            AddBudgetStatus(budget, spent, budget.amount - spent)
        }.sortedBy { if (it.budget.periodType == BudgetPeriodType.DAILY) 0 else 1 }
        val baseAmountValue = amountValue?.let(AppSettings::convertToBaseCurrency)
        val exceededBudgets = if (isExpense && baseAmountValue != null) budgetStatuses.filter { baseAmountValue > it.remaining } else emptyList()
        val canSave = amountValue != null && amountValue > 0.0 && selectedWallet != null && selectedCategory != null && !isSaving
        val availableSavings = savingsGoals.sumOf { it.currentAmount.coerceAtLeast(0.0) }
        val accent = if (isExpense) ExpenseRed else ExpenseGreen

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
                    onTransactionSaved()
                } catch (exception: Exception) {
                    error = exception.message ?: tr("Could not save this transaction.", "无法保存此笔交易。")
                } finally {
                    isSaving = false
                }
            }
        }

        if (showBudgetWarning) {
            val exceededDescription = exceededBudgets.joinToString("\n") { status ->
                val periodName = if (status.budget.periodType == BudgetPeriodType.DAILY) tr("Daily", "每日") else tr("Monthly", "每月")
                "$periodName: ${AppSettings.formatAmount(status.spent + (baseAmountValue ?: 0.0))} / ${AppSettings.formatAmount(status.budget.amount)}"
            }
            AlertDialog(
                onDismissRequest = { showBudgetWarning = false },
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
                        tr("Budget exceeded", "超出预算"),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            tr("This expense will exceed your budget:", "这笔支出会超出预算："),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer
                        ) {
                            Text(
                                exceededDescription,
                                modifier = Modifier.padding(12.dp),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                        Text(
                            tr("Continue to save the real expense?", "仍要保存这笔实际支出吗？"),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        showBudgetWarning = false
                        val wallet = selectedWallet
                        val category = selectedCategory
                        val value = baseAmountValue ?: 0.0
                        if (wallet != null && category != null) {
                            if (isExpense && value > wallet.balance) showBalanceWarning = true
                            else saveTransaction(wallet, category, value)
                        }
                    }) { Text(tr("Continue", "继续")) }
                },
                dismissButton = { TextButton(onClick = { showBudgetWarning = false }) { Text(tr("Cancel", "取消")) } }
            )
        }

        if (showBudgetEditor) {
            AlertDialog(
                onDismissRequest = { showBudgetEditor = false },
                title = { Text(if (editingBudget == null) tr("Set budget", "设置预算") else tr("Edit budget", "编辑预算")) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            androidx.compose.material3.FilterChip(selected = budgetPeriodType == BudgetPeriodType.DAILY, onClick = { budgetPeriodType = BudgetPeriodType.DAILY }, label = { Text(tr("Daily", "每日")) })
                            androidx.compose.material3.FilterChip(selected = budgetPeriodType == BudgetPeriodType.MONTHLY, onClick = { budgetPeriodType = BudgetPeriodType.MONTHLY }, label = { Text(tr("Monthly", "每月")) })
                        }
                        OutlinedTextField(
                            value = budgetAmountInput,
                            onValueChange = { budgetAmountInput = it.filter { c -> c.isDigit() || c == '.' }; budgetError = null },
                            label = { Text("${tr("Limit", "限额")} (${AppSettings.currentCurrency.symbol})") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true
                        )
                        budgetError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        val value = budgetAmountInput.toDoubleOrNull()
                        if (value == null || value <= 0) {
                            budgetError = tr("Enter a valid budget amount.", "请输入有效预算金额。")
                        } else {
                            scope.launch {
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
                dismissButton = { TextButton(onClick = { showBudgetEditor = false }) { Text(tr("Cancel", "取消")) } }
            )
        }

        if (showBalanceWarning) {
            val warningWallet = selectedWallet
            val warningCategory = selectedCategory
            val warningAmount = amountValue?.let(AppSettings::convertToBaseCurrency) ?: 0.0
            val shortfall = (warningAmount - (warningWallet?.balance ?: 0.0)).coerceAtLeast(0.0)
            AlertDialog(
                onDismissRequest = { showBalanceWarning = false },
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
                        fontWeight = FontWeight.Bold,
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = {
                            showBalanceWarning = false
                            val wallet = warningWallet
                            val category = warningCategory
                            if (wallet != null && category != null) saveTransaction(wallet, category, warningAmount)
                        }) { Text(tr("Continue anyway", "仍然继续")) }
                        if (availableSavings > 0.0) {
                            TextButton(onClick = {
                                val wallet = warningWallet
                                val category = warningCategory
                                showBalanceWarning = false
                                if (wallet != null && category != null) {
                                    scope.launch {
                                        isSaving = true
                                        error = null
                                        try {
                                            withContext(Dispatchers.IO) {
                                                val freshGoals = repo.getSavingsGoalsByUser(userId)
                                                var remaining = (warningAmount - wallet.balance).coerceAtLeast(0.0)
                                                var transferred = 0.0
                                                freshGoals.forEach { goal ->
                                                    if (remaining > 0.0 && goal.currentAmount > 0.0) {
                                                        val fromGoal = minOf(goal.currentAmount, remaining)
                                                        repo.updateSavingsGoal(goal.copy(currentAmount = goal.currentAmount - fromGoal))
                                                        remaining -= fromGoal
                                                        transferred += fromGoal
                                                    }
                                                }
                                                val freshWallet = repo.getWalletsByUser(userId).firstOrNull { it.id == wallet.id } ?: wallet
                                                repo.updateWallet(freshWallet.copy(balance = freshWallet.balance + transferred))
                                                repo.insertTransaction(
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
                                            onTransactionSaved()
                                        } catch (exception: Exception) {
                                            error = exception.message ?: tr("Could not use savings for this expense.", "无法动用储蓄支付这笔支出。")
                                        } finally {
                                            isSaving = false
                                        }
                                    }
                                }
                            }) { Text(tr("Use savings", "动用储蓄"), color = ExpenseGreen) }
                        }
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showBalanceWarning = false }) {
                        Text(tr("Cancel", "取消"))
                    }
                }
            )
        }

        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(PaddingValues(start = 20.dp, top = 16.dp, end = 20.dp, bottom = 28.dp)),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BackButton(onClick = onBack)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = if (isExpense) tr("Add expense", "添加支出") else tr("Add income", "添加收入"),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = tr("Keep your money story up to date.", "记录每一笔收支，让财务更清晰。"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                ExpenseCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        FormLabel(tr("Transaction type", "交易类型"))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            TypeChoice(
                                modifier = Modifier.weight(1f),
                                label = tr("Expense", "支出"),
                                icon = ExpenseIcon.ArrowDown,
                                selected = isExpense,
                                tint = ExpenseRed,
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
                                tint = ExpenseGreen,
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
                            Text(AppSettings.currentCurrency.symbol, fontWeight = FontWeight.Bold, color = accent)
                        },
                        visualTransformation = CompactAmountVisualTransformation,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(15.dp)
                    )
                }

                if (isExpense) {
                    ExpenseCard(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(tr("Expense budgets", "支出预算"), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            if (budgetStatuses.isEmpty()) {
                                Text(tr("No daily or monthly budget set yet.", "还没有设置每日或每月预算。"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TextButton(onClick = { startBudgetEditor(initialType = BudgetPeriodType.DAILY) }) { Text(tr("Set daily", "设置每日")) }
                                    TextButton(onClick = { startBudgetEditor(initialType = BudgetPeriodType.MONTHLY) }) { Text(tr("Set monthly", "设置每月")) }
                                }
                            } else {
                                budgetStatuses.forEach { status ->
                                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                if (status.budget.periodType == BudgetPeriodType.DAILY) tr("Today", "今天") else tr("This month", "本月"),
                                                modifier = Modifier.weight(1f),
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            TextButton(onClick = { startBudgetEditor(status.budget) }) { Text(tr("Edit", "编辑")) }
                                        }
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(tr("Spent", "已花"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(
                                                "−${AppSettings.formatAmount(status.spent)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = ExpenseRed
                                            )
                                        }
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(tr("Limit", "限额"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(AppSettings.formatAmount(status.budget.amount), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                        }
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(tr("Remaining", "剩余"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(AppSettings.formatAmount(status.remaining.coerceAtLeast(0.0)), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = if (status.remaining < 0) ExpenseRed else MaterialTheme.colorScheme.onSurface)
                                        }
                                        LinearProgressIndicator(
                                            progress = { (status.spent / status.budget.amount).toFloat().coerceIn(0f, 1f) },
                                            modifier = Modifier.fillMaxWidth(),
                                            color = if (status.remaining < 0) ExpenseRed else ExpensePurple
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (budgets.none { it.periodType == BudgetPeriodType.DAILY }) TextButton(onClick = { startBudgetEditor(initialType = BudgetPeriodType.DAILY) }) { Text(tr("+ Daily", "+ 每日")) }
                                    if (budgets.none { it.periodType == BudgetPeriodType.MONTHLY }) TextButton(onClick = { startBudgetEditor(initialType = BudgetPeriodType.MONTHLY) }) { Text(tr("+ Monthly", "+ 每月")) }
                                }
                            }
                        }
                    }
                }

                Column {
                    FormLabel(tr("Wallet", "钱包/账户"))
                    Box {
                        SelectorField(
                            label = selectedWallet?.name ?: tr("Select wallet", "选择钱包"),
                            icon = ExpenseIcon.Wallet,
                            onClick = { walletMenuOpen = true }
                        )
                        DropdownMenu(
                            expanded = walletMenuOpen,
                            onDismissRequest = { walletMenuOpen = false }
                        ) {
                            wallets.forEach { wallet ->
                                DropdownMenuItem(
                                    text = { Text(wallet.name) },
                                    leadingIcon = { ExpenseIcon(ExpenseIcon.Wallet, modifier = Modifier.size(18.dp)) },
                                    onClick = {
                                        selectedWallet = wallet
                                        walletMenuOpen = false
                                    }
                                )
                            }
                        }
                    }
                }

                Column {
                    FormLabel(tr("Category", "分类"))
                    Box {
                        SelectorField(
                            label = selectedCategory?.name ?: tr("Select category", "选择分类"),
                            icon = ExpenseIcon.Category,
                            onClick = { categoryMenuOpen = true }
                        )
                        DropdownMenu(
                            expanded = categoryMenuOpen,
                            onDismissRequest = { categoryMenuOpen = false }
                        ) {
                            categories.forEach { category ->
                                DropdownMenuItem(
                                    text = { Text(category.name) },
                                    leadingIcon = { ExpenseIcon(ExpenseIcon.Category, modifier = Modifier.size(18.dp)) },
                                    onClick = {
                                        selectedCategory = category
                                        categoryMenuOpen = false
                                    }
                                )
                            }
                        }
                    }
                }

                Column {
                    FormLabel(if (isExpense) tr("What was this expense for?", "这笔支出是什么？") else tr("What was this income for?", "这笔收入是什么？"))
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(if (isExpense) tr("Optional, e.g. lunch or taxi", "选填，例如午餐或打车") else tr("Optional description", "选填备注说明")) },
                        leadingIcon = { ExpenseIcon(ExpenseIcon.Receipt, modifier = Modifier.size(20.dp)) },
                        singleLine = true,
                        shape = RoundedCornerShape(15.dp)
                    )
                }

                if (error != null) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = ExpenseRedSoft
                    ) {
                        Text(
                            text = error.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                Button(
                    onClick = {
                        if (!canSave) {
                            error = tr("Choose a valid amount, wallet and category.", "请输入有效金额，并选择钱包和分类。")
                            return@Button
                        }
                        val wallet = selectedWallet ?: return@Button
                        val category = selectedCategory ?: return@Button
                        val baseAmount = AppSettings.convertToBaseCurrency(amountValue ?: 0.0)
                        if (exceededBudgets.isNotEmpty()) {
                            showBudgetWarning = true
                        } else if (isExpense && baseAmount > wallet.balance) {
                            showBalanceWarning = true
                        } else {
                            saveTransaction(wallet, category, baseAmount)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    enabled = !isSaving,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ExpensePurple)
                ) {
                    if (isSaving) {
                        Text(tr("Saving…", "保存中..."))
                    } else {
                        Text(tr("Save transaction", "保存交易"), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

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
        shape = RoundedCornerShape(15.dp),
        color = if (selected) tint.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(
            width = 1.dp,
            color = if (selected) tint else MaterialTheme.colorScheme.outline
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ExpenseIcon(icon = icon, modifier = Modifier.size(19.dp), tint = tint)
            Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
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
        shape = RoundedCornerShape(15.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 15.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ExpenseIcon(icon = icon, modifier = Modifier.size(20.dp), tint = ExpenseBlue)
            Spacer(modifier = Modifier.width(10.dp))
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
            ExpenseIcon(icon = ExpenseIcon.ChevronRight, modifier = Modifier.size(19.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
