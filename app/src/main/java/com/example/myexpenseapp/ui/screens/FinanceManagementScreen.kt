package com.example.myexpenseapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.Image
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.animateFloat
import com.example.myexpenseapp.data.entity.AppUser
import com.example.myexpenseapp.data.entity.Budget
import com.example.myexpenseapp.data.entity.BudgetPeriodType
import com.example.myexpenseapp.data.entity.budgetPeriodBounds
import com.example.myexpenseapp.data.entity.Category
import com.example.myexpenseapp.data.entity.CategoryType
import com.example.myexpenseapp.data.entity.SavingsGoal
import com.example.myexpenseapp.data.entity.Transaction
import com.example.myexpenseapp.data.entity.TransactionType
import com.example.myexpenseapp.data.entity.Wallet
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.preferences.tr
import com.example.myexpenseapp.data.repository.ExpenseRepository
import com.example.myexpenseapp.data.reminder.AchievementNotificationHelper
import com.example.myexpenseapp.ui.theme.ExpenseGreen
import com.example.myexpenseapp.ui.theme.ExpensePurple
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Locale

@Composable
fun FinanceManagementScreen(
    user: AppUser,
    onBack: () -> Unit,
    onAddTransaction: () -> Unit,
    initialTab: Int = 0,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val repo = remember(context) { ExpenseRepository.getInstance(context) }
    val scope = rememberCoroutineScope()
    val notificationPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    var tab by remember { mutableStateOf(initialTab.coerceIn(0, 3)) }
    var transactionFilter by remember { mutableStateOf<TransactionType?>(null) }
    var wallets by remember { mutableStateOf<List<Wallet>>(emptyList()) }
    var categories by remember { mutableStateOf<List<Category>>(emptyList()) }
    var transactionCategories by remember { mutableStateOf<Map<Long, Category>>(emptyMap()) }
    var transactions by remember { mutableStateOf<List<Transaction>>(emptyList()) }
    var budgets by remember { mutableStateOf<List<Budget>>(emptyList()) }
    var goals by remember { mutableStateOf<List<SavingsGoal>>(emptyList()) }
    var dialog by remember { mutableStateOf("") }
    var nameInput by remember { mutableStateOf("") }
    var amountInput by remember { mutableStateOf("") }
    var noteInput by remember { mutableStateOf("") }
    var recordGoalIncome by remember { mutableStateOf(false) }
    var goalIncomeAmountInput by remember { mutableStateOf("") }
    var categoryType by remember { mutableStateOf(CategoryType.EXPENSE) }
    val categoryCount = categories.count { it.type == categoryType }
    val maxCategoriesPerType = 8
    var selectedCategory by remember { mutableStateOf<Category?>(null) }
    var selectedCategoryAvatar by remember { mutableStateOf(CATEGORY_AVATARS.first()) }
    var selectedCategoryColor by remember { mutableStateOf(CATEGORY_COLORS.first()) }
    var showCategoryAvatarChoices by remember { mutableStateOf(false) }
    var selectedTransaction by remember { mutableStateOf<Transaction?>(null) }
    var selectedGoal by remember { mutableStateOf<SavingsGoal?>(null) }
    var selectedBudget by remember { mutableStateOf<Budget?>(null) }
    var budgetPeriodType by remember { mutableStateOf(BudgetPeriodType.MONTHLY) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }
    var pendingWalletDelete by remember { mutableStateOf<Wallet?>(null) }
    var selectedWallet by remember { mutableStateOf<Wallet?>(null) }
    var walletColor by remember { mutableStateOf("#7968F2") }
    var includeSavings by remember { mutableStateOf(false) }
    var showWalletDesignPicker by remember { mutableStateOf(false) }
    var pendingWalletMediaUri by remember { mutableStateOf<Uri?>(null) }
    var pendingWalletMediaMime by remember { mutableStateOf<String?>(null) }
    val walletImagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            val mimeType = context.contentResolver.getType(uri)
            val walletId = selectedWallet?.id
            if (walletId != null) {
                scope.launch {
                    runCatching { withContext(Dispatchers.IO) { AppSettings.saveWalletCardMedia(context, walletId, uri, mimeType) } }
                        .onFailure { errorMessage = tr("Could not load that media.", "无法读取这个媒体文件。") }
                }
            } else if (dialog == "wallet") {
                pendingWalletMediaUri = uri
                pendingWalletMediaMime = mimeType
            }
        }.onFailure { errorMessage = tr("Could not load that media.", "无法读取这个媒体文件。") }
    }
    var pendingCategoryDelete by remember { mutableStateOf<Category?>(null) }
    var pendingBudgetReset by remember { mutableStateOf<Budget?>(null) }
    var pendingGoalReset by remember { mutableStateOf<SavingsGoal?>(null) }

    fun reload() {
        scope.launch {
            val data = withContext(Dispatchers.IO) {
                val loadedTransactions = repo.getTransactionsByUser(user.id)
                val usedCategories = loadedTransactions.mapNotNull { it.categoryId }.distinct()
                    .mapNotNull { id -> repo.getCategoryById(id)?.let { id to it } }
                    .toMap()
                FinanceScreenData(
                    wallets = repo.getWalletsByUser(user.id),
                    categories = repo.getCategories(user.id, CategoryType.EXPENSE.name) + repo.getCategories(user.id, CategoryType.INCOME.name),
                    transactions = loadedTransactions,
                    transactionCategories = usedCategories,
                    budgets = repo.getBudgetsByUser(user.id),
                    goals = repo.getSavingsGoalsByUser(user.id)
                )
            }
            wallets = data.wallets
            categories = data.categories
            transactionCategories = data.transactionCategories
            transactions = data.transactions
            budgets = data.budgets
            goals = data.goals
        }
    }

    LaunchedEffect(user.id) { reload() }

    fun startDialog(which: String, presetName: String = "", presetAmount: String = "") {
        if (which == "wallet") { walletColor = "#7968F2"; includeSavings = false; selectedWallet = null; pendingWalletMediaUri = null; pendingWalletMediaMime = null }
        dialog = which
        nameInput = presetName
        amountInput = presetAmount
        noteInput = ""
        errorMessage = null
        recordGoalIncome = false
        goalIncomeAmountInput = ""
    }

    fun startBudgetDialog(budget: Budget? = null) {
        selectedBudget = budget
        budgetPeriodType = budget?.periodType ?: BudgetPeriodType.MONTHLY
        val preset = budget?.let { String.format(Locale.US, "%.2f", AppSettings.convertFromBaseCurrency(it.amount)) }.orEmpty()
        startDialog(if (budget == null) "budget" else "editBudget", presetAmount = preset)
    }

    fun startCategoryDialog(type: CategoryType, category: Category? = null) {
        categoryType = type
        selectedCategory = category
        selectedCategoryAvatar = category?.icon?.let(::categoryAvatar) ?: CATEGORY_AVATARS.first()
        selectedCategoryColor = category?.color ?: CATEGORY_COLORS.first()
        showCategoryAvatarChoices = false
        dialog = if (category == null) {
            if (type == CategoryType.EXPENSE) "expenseCategory" else "incomeCategory"
        } else "editCategory"
        nameInput = category?.name.orEmpty()
        errorMessage = null
    }

    fun saveAction() {
        val amount = amountInput.toDoubleOrNull()
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    when (dialog) {
                        "wallet", "editWallet" -> {
                            require(nameInput.isNotBlank()) { tr("Enter a wallet name.", "请输入钱包名称。") }
                            if (dialog == "editWallet") {
                                val wallet = selectedWallet ?: return@withContext
                                repo.updateWallet(wallet.copy(name = nameInput.trim(), color = walletColor, includeSavingsInBalance = includeSavings))
                            } else {
                                val newWalletId = repo.insertWallet(Wallet(userId = user.id, name = nameInput.trim(), currency = AppSettings.currentCurrency.code, color = walletColor, includeSavingsInBalance = includeSavings))
                                pendingWalletMediaUri?.let { mediaUri -> AppSettings.saveWalletCardMedia(context, newWalletId, mediaUri, pendingWalletMediaMime) }
                            }
                        }
                        "expenseCategory", "incomeCategory" -> {
                            require(nameInput.isNotBlank()) { tr("Enter a category name.", "请输入分类名称。") }
                            val kind = if (dialog == "expenseCategory") CategoryType.EXPENSE else CategoryType.INCOME
                            require(repo.getCategories(user.id, kind.name).size < maxCategoriesPerType) {
                                tr("You can add up to 8 categories for each type.", "每种类型最多可添加 8 个分类。")
                            }
                            repo.insertCategory(Category(userId = user.id, name = nameInput.trim(), type = kind, icon = selectedCategoryAvatar, color = selectedCategoryColor))
                        }
                        "editCategory" -> {
                            val category = selectedCategory ?: return@withContext
                            require(nameInput.isNotBlank()) { tr("Enter a category name.", "请输入分类名称。") }
                            repo.updateCategory(category.copy(name = nameInput.trim(), icon = selectedCategoryAvatar, color = selectedCategoryColor))
                        }
                        "budget", "editBudget" -> {
                            require(amount != null && amount > 0) { tr("Enter a valid budget amount.", "请输入有效的预算金额。") }
                            val amountInBaseCurrency = AppSettings.convertToBaseCurrency(amount)
                            if (dialog == "editBudget") {
                                val existing = selectedBudget ?: throw IllegalStateException(
                                    tr("Budget not found.", "找不到此预算。")
                                )
                                repo.updateBudget(existing.copy(amount = amountInBaseCurrency))
                            } else {
                                val existing = repo.getBudgetsByUser(user.id).firstOrNull { it.periodType == budgetPeriodType }
                                require(existing == null) {
                                    if (budgetPeriodType == BudgetPeriodType.DAILY) {
                                        tr("A daily budget already exists. Edit or delete it first.", "每日预算已存在，请先编辑或删除现有预算。")
                                    } else {
                                        tr("A monthly budget already exists. Edit or delete it first.", "每月预算已存在，请先编辑或删除现有预算。")
                                    }
                                }
                                val (start, end) = budgetPeriodBounds(budgetPeriodType)
                                repo.insertBudget(
                                    Budget(
                                        userId = user.id,
                                        amount = amountInBaseCurrency,
                                        periodMonth = Calendar.getInstance().get(Calendar.MONTH) + 1,
                                        startDate = start,
                                        endDate = end,
                                        periodType = budgetPeriodType
                                    )
                                )
                            }
                        }
                        "goal" -> {
                            require(nameInput.isNotBlank() && amount != null && amount > 0) { tr("Enter a name and target amount.", "请输入储蓄目标名称和金额。") }
                            val due = Calendar.getInstance().apply { add(Calendar.MONTH, 1) }.timeInMillis
                            repo.insertSavingsGoal(SavingsGoal(userId = user.id, name = nameInput.trim(), targetAmount = AppSettings.convertToBaseCurrency(amount), targetDate = due))
                        }
                        "editGoal" -> {
                            val goal = selectedGoal ?: return@withContext
                            require(nameInput.isNotBlank() && amount != null && amount > 0) {
                                tr("Enter a name and target amount.", "请输入目标名称和目标金额。")
                            }
                            val autoSaveAmount = if (recordGoalIncome) goalIncomeAmountInput.toDoubleOrNull() else null
                            if (recordGoalIncome) {
                                require(autoSaveAmount != null && autoSaveAmount > 0) {
                                    tr("Enter an amount to save from each income.", "请输入每次收入要存入的金额。")
                                }
                            }
                            repo.updateSavingsGoal(
                                goal.copy(
                                    name = nameInput.trim(),
                                    targetAmount = AppSettings.convertToBaseCurrency(amount),
                                    autoSaveIncome = recordGoalIncome,
                                    autoSaveAmount = autoSaveAmount?.let(AppSettings::convertToBaseCurrency) ?: 0.0
                                )
                            )
                        }
                        "editTransaction" -> {
                            val old = selectedTransaction ?: return@withContext
                            require(amount != null && amount > 0) { tr("Enter a valid amount.", "请输入有效金额。") }
                            repo.updateTransaction(old.copy(amount = AppSettings.convertToBaseCurrency(amount), note = noteInput.trim().ifBlank { null }))
                        }
                        "contribute" -> {
                            val goal = selectedGoal ?: return@withContext
                            require(amount != null && amount > 0) { tr("Enter a valid contribution.", "请输入有效的存入金额。") }
                            val wallet = repo.getDefaultWallet(user.id)
                                ?: repo.getWalletsByUser(user.id).firstOrNull()
                                ?: throw IllegalStateException(tr("Add a wallet before saving money.", "请先添加钱包，再存入储蓄。"))
                            val baseAmount = AppSettings.convertToBaseCurrency(amount)
                            val updatedGoal = repo.contributeToSavingsGoal(goal.id, user.id, wallet.id, baseAmount)
                                ?: throw IllegalStateException(
                                    tr(
                                        "Not enough money in the selected wallet for this contribution.",
                                        "钱包余额不足，无法存入这笔金额。"
                                    )
                                )
                            AchievementNotificationHelper.onSavingsGoalUpdated(context, goal, updatedGoal)
                        }
                    }
                }
                dialog = ""
                selectedTransaction = null
                selectedGoal = null
                reload()
            } catch (e: Exception) {
                errorMessage = e.message ?: tr("Could not save. Please try again.", "无法保存，请重试。")
            }
        }
    }

    Column(
        modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().padding(top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) { BackButton(onClick = onBack) }
            Text(tr("My finances", "我的财务"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(start = 12.dp))
        }
        ScrollableTabRow(selectedTabIndex = tab) {
            listOf(tr("Wallets & Categories", "钱包与分类"), tr("Income & expenses", "收支记录"), tr("Budgets", "预算"), tr("Savings", "储蓄")).forEachIndexed { index, title ->
                Tab(selected = tab == index, onClick = { tab = index }, text = { Text(title) })
            }
        }
        when (tab) {
            0 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(tr("Wallets", "钱包"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = { startDialog("wallet") }) { Text(tr("Add", "添加")) }
                    }
                }
                items(wallets, key = { "wallet-${it.id}" }) { wallet ->
                    ManagementCard {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(wallet.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                val displayedBalance = if (kotlin.math.abs(wallet.balance) < 0.005) 0.0 else wallet.balance
                                Text(AppSettings.formatAmount(displayedBalance), fontWeight = FontWeight.Bold)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = {
                                    selectedWallet = wallet
                                    walletColor = wallet.color.takeIf { color -> WALLET_CARD_DESIGNS.any { it.primary == color } } ?: WALLET_CARD_DESIGNS.first().primary
                                    includeSavings = wallet.includeSavingsInBalance
                                    startDialog("editWallet", wallet.name)
                                }) { Text(tr("Edit", "编辑")) }
                                TextButton(onClick = {
                                    scope.launch {
                                        withContext(Dispatchers.IO) { repo.updateWallet(wallet.copy(isDefault = true)) }
                                        reload()
                                    }
                                }) { Text(if (wallet.isDefault) tr("Default wallet", "默认钱包") else tr("Make default", "设为默认"), color = MaterialTheme.colorScheme.primary) }
                                Spacer(Modifier.weight(1f))
                                TextButton(onClick = { pendingWalletDelete = wallet }) {
                                    Text(tr("Delete", "删除"), color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            tr("Categories", "分类"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            " $categoryCount/$maxCategoriesPerType",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.weight(1f))
                        TextButton(
                            enabled = categoryCount < maxCategoriesPerType,
                            onClick = { startCategoryDialog(categoryType) }
                        ) {
                            Text(tr("Add", "添加"))
                        }
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = categoryType == CategoryType.EXPENSE,
                            onClick = { categoryType = CategoryType.EXPENSE },
                            label = { Text(tr("Expense", "支出")) }
                        )
                        FilterChip(
                            selected = categoryType == CategoryType.INCOME,
                            onClick = { categoryType = CategoryType.INCOME },
                            label = { Text(tr("Income", "收入")) }
                        )
                    }
                }
                items(categories.filter { it.type == categoryType }, key = { "category-${it.id}" }) { category ->
                    ManagementCard {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.size(38.dp)) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(categoryAvatar(category.icon), style = MaterialTheme.typography.titleMedium)
                                }
                            }
                            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                                Text(translatedCategoryName(category.name), fontWeight = FontWeight.SemiBold)
                                Text(if (category.type == CategoryType.EXPENSE) tr("Expense", "支出") else tr("Income", "收入"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            TextButton(onClick = { startCategoryDialog(category.type, category) }) { Text(tr("Edit", "编辑")) }
                            TextButton(onClick = { pendingCategoryDelete = category }) {
                                Text(tr("Delete", "删除"), color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
            1 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            SectionHeader(
                                tr("Income & expense records", "收支记录"),
                                action = tr("Add record", "添加记录"),
                                onAction = onAddTransaction
                            )
                            if (transactions.isNotEmpty()) {
                                Text(
                                    tr("${transactions.size} records", "${transactions.size} 条记录"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = transactionFilter == null, onClick = { transactionFilter = null }, label = { Text(tr("All", "全部")) })
                            FilterChip(selected = transactionFilter == TransactionType.EXPENSE, onClick = { transactionFilter = TransactionType.EXPENSE }, label = { Text(tr("Expense", "支出")) })
                            FilterChip(selected = transactionFilter == TransactionType.INCOME, onClick = { transactionFilter = TransactionType.INCOME }, label = { Text(tr("Income", "收入")) })
                        }
                        val incomeTotal = transactions.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
                        val expenseTotal = transactions.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
                        val remainingIncome = incomeTotal - expenseTotal
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ManagementCard(modifier = Modifier.weight(1f)) {
                                Column(Modifier.fillMaxWidth().padding(12.dp)) {
                                    Text(tr("Remaining income", "剩余收入"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        "${if (remainingIncome < 0.0) "−" else "+"}${AppSettings.formatAmount(kotlin.math.abs(remainingIncome))}",
                                        fontWeight = FontWeight.Bold,
                                        color = if (remainingIncome < 0.0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary
                                    )
                                }
                            }
                            ManagementCard(modifier = Modifier.weight(1f)) {
                                Column(Modifier.fillMaxWidth().padding(12.dp)) {
                                    Text(tr("Expense", "支出"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("−${AppSettings.formatAmount(expenseTotal)}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
                val visibleTransactions = transactions.filter { transactionFilter == null || it.type == transactionFilter }
                if (visibleTransactions.isEmpty()) {
                    item {
                        ManagementCard {
                            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(tr("No records yet", "还没有收支记录"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    tr("Add an income or expense to track your spending and see it here.", "添加一笔收入或支出，之后就能在这里查看和管理。"),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(onClick = onAddTransaction) { Text(tr("Add first record", "添加第一笔记录")) }
                            }
                        }
                    }
                }
                items(visibleTransactions, key = { "transaction-${it.id}" }) { tx ->
                    val category = tx.categoryId?.let(transactionCategories::get)
                    val categoryName = category?.name?.let(::translatedCategoryName) ?: if (tx.type == TransactionType.INCOME) tr("Income", "收入") else tr("Expense", "支出")
                    val avatar = category?.icon?.let(::categoryAvatar)
                        ?: if (tx.type == TransactionType.INCOME) "💰" else "🧾"
                    ManagementCard {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.size(42.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(avatar, style = MaterialTheme.typography.titleMedium)
                                    }
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        tx.note?.ifBlank { categoryName } ?: categoryName,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1
                                    )
                                    Text(
                                        categoryName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                                Text(
                                    "${if (tx.type == TransactionType.EXPENSE) "−" else "+"}${AppSettings.formatAmount(tx.amount)}",
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    java.text.SimpleDateFormat(
                                        if (AppSettings.currentLanguage == "zh") "yyyy年MM月dd日 HH:mm" else "dd MMM yyyy · HH:mm",
                                        Locale.getDefault()
                                    ).format(java.util.Date(tx.date)),
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                                TextButton(onClick = {
                                    selectedTransaction = tx
                                    startDialog(
                                        "editTransaction",
                                        presetAmount = String.format(Locale.US, "%.2f", AppSettings.convertFromBaseCurrency(tx.amount))
                                    )
                                    noteInput = tx.note.orEmpty()
                                }) { Text(tr("Edit", "编辑")) }
                                TextButton(onClick = {
                                    scope.launch {
                                        withContext(Dispatchers.IO) { repo.deleteTransaction(tx.id) }
                                        reload()
                                    }
                                }) { Text(tr("Delete", "删除")) }
                            }
                        }
                    }
                }
            }
            2 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item { SectionHeader(tr("Budgets", "预算"), action = tr("Add", "添加"), onAction = { requestNotificationPermission(); startBudgetDialog() }) }
                items(budgets, key = { "budget-${it.id}" }) { budget ->
                    val (periodStart, periodEnd) = budgetPeriodBounds(budget.periodType)
                    val effectiveStart = maxOf(periodStart, budget.startDate)
                    val spent = transactions.filter { it.type == TransactionType.EXPENSE && it.date in effectiveStart..periodEnd && (budget.categoryId == null || it.categoryId == budget.categoryId) }.sumOf { it.amount }
                    val progress = (spent / budget.amount).toFloat().coerceIn(0f, 1f)
                    ManagementCard {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(if (budget.periodType == BudgetPeriodType.DAILY) tr("Daily budget", "每日预算") else tr("Monthly budget", "每月预算"), fontWeight = FontWeight.SemiBold)
                                    Text(categories.firstOrNull { it.id == budget.categoryId }?.name?.let(::translatedCategoryName) ?: tr("All categories", "所有分类"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                TextButton(onClick = { startBudgetDialog(budget) }) { Text(tr("Edit", "编辑")) }
                                TextButton(onClick = {
                                    scope.launch {
                                        withContext(Dispatchers.IO) { repo.deleteBudget(budget.id, user.id) }
                                        reload()
                                    }
                                }) { Text(tr("Delete", "删除"), color = MaterialTheme.colorScheme.error) }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("${AppSettings.formatAmount(spent)} / ${AppSettings.formatAmount(budget.amount)}", modifier = Modifier.weight(1f))
                                IconButton(onClick = { pendingBudgetReset = budget }, modifier = Modifier.size(36.dp)) {
                                    Icon(Icons.Outlined.Refresh, contentDescription = tr("Reset budget", "重置预算"), tint = ExpensePurple)
                                }
                            }
                            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth(), color = if (progress >= budget.alertThreshold.toFloat()) MaterialTheme.colorScheme.error else ExpensePurple)
                        }
                    }
                }
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item { SectionHeader(tr("Savings goals", "储蓄目标"), action = tr("Add", "添加"), onAction = { requestNotificationPermission(); startDialog("goal") }) }
                items(goals, key = { "goal-${it.id}" }) { goal ->
                    val progress = (goal.currentAmount / goal.targetAmount).toFloat().coerceIn(0f, 1f)
                    ManagementCard {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(goal.name, fontWeight = FontWeight.SemiBold, maxLines = 2)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("${AppSettings.formatAmount(goal.currentAmount)} / ${AppSettings.formatAmount(goal.targetAmount)}", modifier = Modifier.weight(1f))
                                IconButton(onClick = { pendingGoalReset = goal }, modifier = Modifier.size(36.dp)) {
                                    Icon(Icons.Outlined.Refresh, contentDescription = tr("Reset savings progress", "重置储蓄进度"), tint = ExpensePurple)
                                }
                            }
                            if (goal.autoSaveIncome && goal.autoSaveAmount > 0.0) {
                                Text(
                                    tr(
                                        "Auto-save ${AppSettings.formatAmount(goal.autoSaveAmount)} from each income",
                                        "每笔收入自动存入 ${AppSettings.formatAmount(goal.autoSaveAmount)}"
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(onClick = {
                                    selectedGoal = goal
                                    startDialog(
                                        "editGoal",
                                        presetName = goal.name,
                                        presetAmount = String.format(Locale.US, "%.2f", AppSettings.convertFromBaseCurrency(goal.targetAmount))
                                    )
                                    recordGoalIncome = goal.autoSaveIncome
                                    goalIncomeAmountInput = if (goal.autoSaveIncome) {
                                        String.format(Locale.US, "%.2f", AppSettings.convertFromBaseCurrency(goal.autoSaveAmount))
                                    } else ""
                                }) { Text(tr("Edit", "编辑")) }
                                TextButton(onClick = {
                                    selectedGoal = goal
                                    startDialog("contribute")
                                }) { Text(tr("Add money", "存入"), color = ExpenseGreen) }
                                TextButton(onClick = {
                                    scope.launch {
                                        withContext(Dispatchers.IO) { repo.deleteSavingsGoal(goal.id, user.id) }
                                        reload()
                                    }
                                }) { Text(tr("Delete", "删除"), color = MaterialTheme.colorScheme.error) }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingBudgetReset?.let { budget ->
        AlertDialog(
            onDismissRequest = { pendingBudgetReset = null },
            title = { Text(tr("Reset budget progress?", "重置预算进度？")) },
            text = { Text(tr("Expenses before now will stay in your transaction history but will no longer count toward this budget period.", "之前的支出仍保留在交易记录中，但不会再计入本预算周期。")) },
            confirmButton = {
                TextButton(onClick = {
                    pendingBudgetReset = null
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            val (_, periodEnd) = budgetPeriodBounds(budget.periodType)
                            repo.updateBudget(budget.copy(startDate = System.currentTimeMillis(), endDate = periodEnd))
                        }
                        reload()
                    }
                }) { Text(tr("Reset", "重置")) }
            },
            dismissButton = { TextButton(onClick = { pendingBudgetReset = null }) { Text(tr("Cancel", "取消")) } }
        )
    }

    pendingGoalReset?.let { goal ->
        AlertDialog(
            onDismissRequest = { pendingGoalReset = null },
            title = { Text(tr("Reset savings progress?", "重置储蓄进度？")) },
            text = { Text(tr("This sets the goal's saved progress to zero. Wallet balances will not change.", "此操作会将目标的已存进度清零，钱包余额不会改变。")) },
            confirmButton = {
                TextButton(onClick = {
                    pendingGoalReset = null
                    scope.launch {
                        withContext(Dispatchers.IO) { repo.updateSavingsGoal(goal.copy(currentAmount = 0.0)) }
                        reload()
                    }
                }) { Text(tr("Reset", "重置")) }
            },
            dismissButton = { TextButton(onClick = { pendingGoalReset = null }) { Text(tr("Cancel", "取消")) } }
        )
    }

    pendingWalletDelete?.let { wallet ->
        AlertDialog(
            onDismissRequest = { pendingWalletDelete = null },
            title = { Text(tr("Delete wallet?", "删除钱包？")) },
            text = { Text(tr("The wallet will be deleted. If it has transactions, its balance and transactions will be moved to another wallet.", "确定删除这个钱包吗？如果里面有交易记录，余额和记录会转移到另一个钱包。")) },
            confirmButton = {
                TextButton(onClick = {
                    pendingWalletDelete = null
                    scope.launch {
                        val deleted = withContext(Dispatchers.IO) { repo.deleteWallet(wallet.id, user.id) }
                        if (!deleted) infoMessage = tr("This is your only wallet and it has transactions. Add another wallet first so the transactions and balance can be moved safely.", "这是唯一的钱包且已有交易记录。请先添加另一个钱包，之后才能安全转移余额和记录并删除。")
                        reload()
                    }
                }) { Text(tr("Delete", "删除"), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { pendingWalletDelete = null }) { Text(tr("Cancel", "取消")) } }
        )
    }

    pendingCategoryDelete?.let { category ->
        AlertDialog(
            onDismissRequest = { pendingCategoryDelete = null },
            title = { Text(tr("Delete category?", "删除分类？")) },
            text = { Text(tr("The category will be removed from your list. Existing transactions will be kept.", "此分类会从列表中移除，已有交易记录会保留。")) },
            confirmButton = {
                TextButton(onClick = {
                    pendingCategoryDelete = null
                    scope.launch {
                        val deleted = withContext(Dispatchers.IO) { repo.deleteCategory(category.id, user.id) }
                        if (!deleted) infoMessage = tr("Could not delete this category.", "无法删除此分类。")
                        reload()
                    }
                }) { Text(tr("Delete", "删除"), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { pendingCategoryDelete = null }) { Text(tr("Cancel", "取消")) } }
        )
    }

    infoMessage?.let { message ->
        AlertDialog(
            onDismissRequest = { infoMessage = null },
            title = { Text(tr("Unable to delete", "无法删除")) },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { infoMessage = null }) { Text(tr("OK", "确定")) } }
        )
    }

    if (showWalletDesignPicker) {
        val previewTransition = androidx.compose.animation.core.rememberInfiniteTransition(label = "wallet-design-preview")
        val previewPulse by previewTransition.animateFloat(initialValue = 0.72f, targetValue = 1f, animationSpec = androidx.compose.animation.core.infiniteRepeatable(animation = androidx.compose.animation.core.tween(900), repeatMode = androidx.compose.animation.core.RepeatMode.Reverse), label = "wallet-design-pulse")
        AlertDialog(
            onDismissRequest = { showWalletDesignPicker = false },
            title = { Text(tr("Choose card design", "选择卡片设计")) },
            text = {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    WALLET_CARD_DESIGNS.forEach { design ->
                        Surface(
                            modifier = Modifier.fillMaxWidth().height(112.dp).clickable { walletColor = design.primary; showWalletDesignPicker = false },
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(if (walletColor == design.primary) 2.dp else 1.dp, if (walletColor == design.primary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Box(Modifier.background(Brush.linearGradient(listOf(design.primaryColor, design.secondaryColor))).padding(16.dp)) {
                                Column(Modifier.align(Alignment.BottomStart)) {
                                    Text(tr(design.nameEn, design.nameZh), color = androidx.compose.ui.graphics.Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                    Text(tr(design.effectEn, design.effectZh), color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.82f), style = MaterialTheme.typography.labelSmall)
                                }
                                Text(design.decoration, modifier = Modifier.align(Alignment.CenterEnd), color = androidx.compose.ui.graphics.Color.White.copy(alpha = previewPulse), fontSize = 46.sp)
                                Text("•••• 8824", modifier = Modifier.align(Alignment.TopStart), color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.76f), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    Text(tr("Choose a design, then add your own photo from the wallet editor.", "先选卡面，也可以返回钱包编辑页添加自己的照片。"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = { TextButton(onClick = { showWalletDesignPicker = false }) { Text(tr("Done", "完成")) } }
        )
    }

    if (dialog.isNotEmpty() && !showWalletDesignPicker) {
        val dialogTitle = when (dialog) {
            "wallet" -> tr("Add wallet", "添加钱包")
            "editWallet" -> tr("Edit wallet", "编辑钱包")
            "expenseCategory" -> tr("Add expense category", "添加支出分类")
            "incomeCategory" -> tr("Add income category", "添加收入分类")
            "editCategory" -> tr("Edit category", "编辑分类")
            "budget" -> tr("Set budget", "设置预算")
            "editBudget" -> tr("Edit budget", "编辑预算")
            "goal" -> tr("Create savings goal", "创建储蓄目标")
            "editGoal" -> tr("Edit savings goal", "编辑储蓄目标")
            "contribute" -> tr("Add to savings goal", "存入储蓄目标")
            else -> tr("Edit transaction", "编辑收支记录")
        }
        AlertDialog(
            onDismissRequest = { dialog = "" },
            title = { Text(dialogTitle) },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when (dialog) {
                        "expenseCategory", "incomeCategory", "editCategory" -> {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.size(48.dp)) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(selectedCategoryAvatar, style = MaterialTheme.typography.titleLarge)
                                    }
                                }
                                Button(onClick = { showCategoryAvatarChoices = !showCategoryAvatarChoices }, modifier = Modifier.weight(1f)) {
                                    Text(tr("Choose avatar", "选择头像"))
                                }
                            }
                            if (showCategoryAvatarChoices) {
                                CATEGORY_AVATARS.chunked(4).forEach { rowAvatars ->
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)) {
                                        rowAvatars.forEach { avatar ->
                                            Surface(
                                                modifier = Modifier.size(42.dp).clickable { selectedCategoryAvatar = avatar; showCategoryAvatarChoices = false },
                                                shape = CircleShape,
                                                color = if (selectedCategoryAvatar == avatar) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                                border = if (selectedCategoryAvatar == avatar) androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null
                                            ) { Box(contentAlignment = Alignment.Center) { Text(avatar) } }
                                        }
                                    }
                                }
                            }
                            if (dialog == "editCategory") {
                                Text(tr("Category color", "分类颜色"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                CATEGORY_COLORS.chunked(4).forEach { colorRow ->
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally)) {
                                        colorRow.forEach { hex ->
                                            val swatchColor = runCatching { androidx.compose.ui.graphics.Color(android.graphics.Color.parseColor(hex)) }
                                                .getOrDefault(MaterialTheme.colorScheme.primary)
                                            Surface(
                                                modifier = Modifier.size(34.dp).clickable { selectedCategoryColor = hex },
                                                shape = CircleShape,
                                                color = swatchColor,
                                                border = if (selectedCategoryColor == hex) androidx.compose.foundation.BorderStroke(3.dp, MaterialTheme.colorScheme.onSurface) else null
                                            ) { }
                                        }
                                    }
                                }
                            }
                            OutlinedTextField(value = nameInput, onValueChange = { nameInput = it }, label = { Text(tr("Category name", "分类名称")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        }
                        "wallet", "editWallet", "goal", "editGoal" ->
                            OutlinedTextField(
                                value = nameInput,
                                onValueChange = { nameInput = it },
                                label = { Text(if (dialog in listOf("wallet", "editWallet")) tr("Wallet name", "钱包名称") else tr("Goal name", "目标名称")) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                    }
                    if (dialog == "wallet" || dialog == "editWallet") {
                        Text(tr("Card design", "卡片设计"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        val activeDesign = WALLET_CARD_DESIGNS.firstOrNull { it.primary == walletColor } ?: WALLET_CARD_DESIGNS.first()
                        Surface(
                            modifier = Modifier.fillMaxWidth().height(72.dp).clickable { showWalletDesignPicker = true },
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Box(Modifier.background(Brush.linearGradient(listOf(activeDesign.primaryColor, activeDesign.secondaryColor))).padding(horizontal = 16.dp, vertical = 12.dp)) {
                                Column(Modifier.align(Alignment.CenterStart)) {
                                    Text(tr(activeDesign.nameEn, activeDesign.nameZh), color = androidx.compose.ui.graphics.Color.White, fontWeight = FontWeight.Bold)
                                    Text(tr("Tap to explore designs", "点此浏览卡面设计"), color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.78f), style = MaterialTheme.typography.labelSmall)
                                }
                                Text(activeDesign.decoration, modifier = Modifier.align(Alignment.CenterEnd), fontSize = 30.sp)
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                modifier = Modifier.weight(1f).height(40.dp),
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                                onClick = { walletImagePicker.launch(arrayOf("image/*", "video/*")) }
                            ) {
                                Text(tr("Gallery", "相册"), maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelMedium)
                            }
                            TextButton(
                                modifier = Modifier.weight(1f).height(40.dp),
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                                onClick = {
                                    selectedWallet?.let { AppSettings.clearWalletCardImage(context, it.id) }
                                    pendingWalletMediaUri = null
                                    pendingWalletMediaMime = null
                                }
                            ) {
                                Text(tr("Remove image", "移除图片"), maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = includeSavings, onCheckedChange = { includeSavings = it })
                            Text(tr("Include savings goals in wallet total", "钱包总额包含储蓄目标"))
                        }
                    }
                    if (dialog == "budget") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = budgetPeriodType == BudgetPeriodType.DAILY,
                                onClick = { budgetPeriodType = BudgetPeriodType.DAILY; errorMessage = null },
                                label = { Text(tr("Daily", "每日")) }
                            )
                            FilterChip(
                                selected = budgetPeriodType == BudgetPeriodType.MONTHLY,
                                onClick = { budgetPeriodType = BudgetPeriodType.MONTHLY; errorMessage = null },
                                label = { Text(tr("Monthly", "每月")) }
                            )
                        }
                    }
                    if (dialog == "contribute") {
                        val availableWallet = wallets.firstOrNull { it.isDefault } ?: wallets.firstOrNull()
                        Text(
                            if (availableWallet != null) {
                                tr(
                                    "Available in ${availableWallet.name}: ${AppSettings.formatAmount(availableWallet.balance)}",
                                    "${availableWallet.name}可用余额：${AppSettings.formatAmount(availableWallet.balance)}"
                                )
                            } else {
                                tr("Add a wallet before saving money.", "请先添加钱包，再存入储蓄。")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (dialog !in listOf("expenseCategory", "incomeCategory", "editCategory") && dialog != "editWallet") {
                        val amountMagnitude = amountInput.toDoubleOrNull()?.let(::managementAmountMagnitudeLabel)
                        OutlinedTextField(
                            value = amountInput,
                            onValueChange = { amountInput = it.filter { c -> c.isDigit() || c == '.' } },
                            label = { Text(if (dialog == "wallet") tr("Opening balance", "初始余额") else tr("Amount (${AppSettings.currentCurrency.symbol})", "金额 (${AppSettings.currentCurrency.symbol})")) },
                            suffix = {
                                amountMagnitude?.let {
                                    Text(it, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                }
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true
                        )
                    }
                    if (dialog == "editGoal") {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = recordGoalIncome,
                                onCheckedChange = { recordGoalIncome = it }
                            )
                            Text(tr("Auto-save from each income", "每次收入时自动存入"))
                        }
                        if (recordGoalIncome) {
                            OutlinedTextField(
                                value = goalIncomeAmountInput,
                                onValueChange = { goalIncomeAmountInput = it.filter { c -> c.isDigit() || c == '.' } },
                                label = { Text(tr("Amount to save per income", "每次收入存入金额")) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true
                            )
                        }
                    }
                    if (dialog == "editTransaction") {
                        OutlinedTextField(value = noteInput, onValueChange = { noteInput = it }, label = { Text(tr("Note", "备注")) }, singleLine = true)
                    }
                    if (errorMessage != null) Text(errorMessage.orEmpty(), color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = { Button(onClick = { saveAction() }) { Text(tr("Save", "保存")) } },
            dismissButton = { TextButton(onClick = { dialog = "" }) { Text(tr("Cancel", "取消")) } }
        )
    }
}

@Composable
private fun ManagementCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) { content() }
}

private data class FinanceScreenData(
    val wallets: List<Wallet>,
    val categories: List<Category>,
    val transactions: List<Transaction>,
    val transactionCategories: Map<Long, Category>,
    val budgets: List<Budget>,
    val goals: List<SavingsGoal>
)

private val CATEGORY_AVATARS = listOf("🍜", "🚗", "🛍️", "🧾", "🌿", "💰", "🎁", "✨", "🏠", "✈️", "🐾", "⚡")
private val CATEGORY_COLORS = listOf("#6750A4", "#D94F70", "#E67E22", "#D4A017", "#2E9D72", "#168AAD", "#3973C6", "#8A55C7")

private data class WalletCardDesign(val nameEn: String, val nameZh: String, val primary: String, val secondary: String, val decoration: String, val effectEn: String, val effectZh: String) {
    val primaryColor get() = androidx.compose.ui.graphics.Color(android.graphics.Color.parseColor(primary))
    val secondaryColor get() = androidx.compose.ui.graphics.Color(android.graphics.Color.parseColor(secondary))
}

private val WALLET_CARD_DESIGNS = listOf(
    WalletCardDesign("Amethyst", "紫晶", "#7968F2", "#30285F", "✦", "Soft shimmer", "柔光流动"),
    WalletCardDesign("Ocean", "海洋", "#168AAD", "#123B69", "〰", "Flowing waves", "流动波纹"),
    WalletCardDesign("Sunset", "晚霞", "#B63D52", "#5F173A", "☼", "Warm glow", "暖色光晕"),
    WalletCardDesign("Evergreen", "青森", "#2E9D72", "#124C43", "❋", "Floating leaves", "浮动叶影")
)

private fun managementAmountMagnitudeLabel(amount: Double): String? = when {
    amount >= 1_000_000_000_000 -> "T"
    amount >= 1_000_000_000 -> "B"
    amount >= 1_000_000 -> "M"
    amount >= 1_000 -> "K"
    else -> null
}

private fun translatedCategoryName(name: String): String = when (name.trim().lowercase()) {
    "bills" -> tr("Bills", "账单")
    "food & dining" -> tr("Food & Dining", "餐饮")
    "lifestyle" -> tr("Lifestyle", "生活")
    "shopping" -> tr("Shopping", "购物")
    "transport" -> tr("Transport", "交通")
    "allowance" -> tr("Allowance", "零用钱")
    "other income" -> tr("Other Income", "其他收入")
    "salary" -> tr("Salary", "薪水")
    else -> name
}

private fun categoryAvatar(icon: String): String = when (icon) {
    "restaurant" -> "🍜"
    "directions_car" -> "🚗"
    "shopping_bag" -> "🛍️"
    "receipt" -> "🧾"
    "spa" -> "🌿"
    "attach_money" -> "💰"
    "card_giftcard" -> "🎁"
    "add" -> "✨"
    else -> icon.takeIf { it in CATEGORY_AVATARS } ?: "💳"
}

