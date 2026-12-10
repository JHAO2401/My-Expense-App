package com.example.myexpenseapp.ui.screens

import com.example.myexpenseapp.ui.components.mooOnBackground

import com.example.myexpenseapp.ui.components.rememberAppFeedback
import com.example.myexpenseapp.ui.components.rememberFeedbackMessage
import com.example.myexpenseapp.ui.components.FeedbackTone

import androidx.compose.foundation.background
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import android.os.Build
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.FlowRow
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
import com.example.myexpenseapp.ui.components.AppAlertDialog as AlertDialog
import androidx.compose.material3.Icon
import com.example.myexpenseapp.ui.components.IconButton
import com.example.myexpenseapp.ui.components.FilterChip
import com.example.myexpenseapp.ui.components.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import com.example.myexpenseapp.ui.components.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import com.example.myexpenseapp.ui.components.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.example.myexpenseapp.ui.components.RemoteContent
import com.example.myexpenseapp.ui.components.RemoteLoadEffect
import com.example.myexpenseapp.ui.components.rememberRemoteContentState
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myexpenseapp.data.entity.AppUser
import com.example.myexpenseapp.data.entity.Budget
import com.example.myexpenseapp.data.entity.BudgetPeriodType
import com.example.myexpenseapp.data.entity.budgetPeriodBounds
import com.example.myexpenseapp.data.entity.Category
import com.example.myexpenseapp.data.entity.CategoryType
import com.example.myexpenseapp.data.entity.categoryNameExists
import com.example.myexpenseapp.data.entity.LocalReceipts
import com.example.myexpenseapp.data.entity.SavedReceipt
import com.example.myexpenseapp.data.entity.splitBillDocument
import com.example.myexpenseapp.data.entity.SavingsGoal
import com.example.myexpenseapp.data.entity.Transaction
import com.example.myexpenseapp.data.entity.TransactionTimeline
import com.example.myexpenseapp.ui.components.TransactionDateHeader
import com.example.myexpenseapp.ui.components.transactionTime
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
    initialEditTransactionId: Long? = null,
    onInitialEditHandled: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val repo = remember(context) { ExpenseRepository.getInstance(context) }
    val scope = rememberCoroutineScope()
    val appFeedback = rememberAppFeedback()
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
    var saving by remember { mutableStateOf(false) }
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
    var receiptToView by remember { mutableStateOf<SavedReceipt?>(null) }
    var splitBillToView by remember { mutableStateOf<Transaction?>(null) }
    var localReceiptsByTransaction by remember { mutableStateOf(emptyMap<Long, SavedReceipt>()) }
    LaunchedEffect(user.id) {
        localReceiptsByTransaction = LocalReceipts.list(context, user.id)
            .mapNotNull { receipt -> receipt.transactionId?.let { it to receipt } }
            .toMap()
    }
    var selectedGoal by remember { mutableStateOf<SavingsGoal?>(null) }
    var selectedBudget by remember { mutableStateOf<Budget?>(null) }
    var budgetPeriodType by remember { mutableStateOf(BudgetPeriodType.MONTHLY) }
    var errorMessage by rememberFeedbackMessage(FeedbackTone.ERROR)
    var pendingCategoryDelete by remember { mutableStateOf<Category?>(null) }
    var pendingBudgetReset by remember { mutableStateOf<Budget?>(null) }
    var pendingGoalReset by remember { mutableStateOf<SavingsGoal?>(null) }

    fun startDialog(which: String, presetName: String = "", presetAmount: String = "") {
        dialog = which
        nameInput = presetName
        amountInput = presetAmount
        noteInput = ""
        errorMessage = null
        recordGoalIncome = false
        goalIncomeAmountInput = ""
    }

    val loadState = rememberRemoteContentState(user.id)
    suspend fun refreshFinance() {
        loadState.load(
            fetch = {
                withContext(Dispatchers.IO) {
                    coroutineScope {
                        val walletRequest = async { repo.getWalletsByUser(user.id) }
                        val categoryRequest = async {
                            repo.getCategories(user.id, CategoryType.EXPENSE.name) + repo.getCategories(user.id, CategoryType.INCOME.name)
                        }
                        val transactionRequest = async { repo.getTransactionsByUser(user.id) }
                        val budgetRequest = async { repo.getBudgetsByUser(user.id) }
                        val goalRequest = async { repo.getSavingsGoalsByUser(user.id) }
                        val loadedTransactions = transactionRequest.await()
                        val loadedCategories = categoryRequest.await()
                        val knownCategories = loadedCategories.associateBy { it.id }
                        val usedCategories = loadedTransactions.mapNotNull { it.categoryId }.distinct().map { id ->
                            async { (knownCategories[id] ?: repo.getCategoryById(id))?.let { id to it } }
                        }.awaitAll().filterNotNull().toMap()
                        FinanceScreenData(walletRequest.await(), loadedCategories, loadedTransactions, usedCategories, budgetRequest.await(), goalRequest.await())
                    }
                }
            },
            publish = { data ->
                wallets = data.wallets
                categories = data.categories
                transactionCategories = data.transactionCategories
                transactions = data.transactions
                budgets = data.budgets
                goals = data.goals

            }
        )
    }
    fun reload() { loadState.invalidate(); scope.launch { refreshFinance() } }
    RemoteLoadEffect(loadState) { refreshFinance() }
    LaunchedEffect(initialEditTransactionId, transactions) {
        val requested = transactions.firstOrNull { it.id == initialEditTransactionId && it.splitBill == null }
        if (requested != null) {
            tab = 0
            selectedTransaction = requested
            startDialog("editTransaction", presetAmount = String.format(Locale.US, "%.2f", AppSettings.convertFromBaseCurrency(requested.amount)))
            noteInput = requested.note.orEmpty()
            onInitialEditHandled()
        }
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
        if(saving)return
        if(dialog in listOf("expenseCategory","incomeCategory","editCategory")) {
            val kind=if(dialog=="incomeCategory")CategoryType.INCOME else if(dialog=="editCategory")selectedCategory?.type ?: categoryType else CategoryType.EXPENSE
            val editingId=if(dialog=="editCategory")selectedCategory?.id else null
            if(categoryNameExists(categories,user.id,nameInput,kind,editingId)) {
                errorMessage=categoryNameTakenMessage()
                return
            }
        }
        val amount = amountInput.toDoubleOrNull()
        saving=true
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    when (dialog) {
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
                            check(repo.updateCategory(category.copy(name = nameInput.trim(), icon = selectedCategoryAvatar, color = selectedCategoryColor))) {
                                tr("Default categories cannot be edited.","默认分类不能编辑。")
                            }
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
                        }
                    }
                }
                appFeedback.success(tr("Saved successfully", "已保存"))
                dialog = ""
                selectedTransaction = null
                selectedGoal = null
                reload()
            } catch (cancelled: kotlinx.coroutines.CancellationException) {throw cancelled}
            catch (e: Exception) {
                errorMessage = e.message ?: tr("Could not save. Please try again.", "无法保存，请重试。")
            } finally {saving=false}
        }
    }

    RemoteContent(loadState, onBack = onBack) {
    Column(
        modifier = modifier.fillMaxSize().mooOnBackground().statusBarsPadding().padding(top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) { BackButton(onClick = onBack) }
            Text(tr("My finances", "我的财务"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f).padding(start = 12.dp))
        }
        FinanceManagementTabs(tab) { tab = it }
        RecordGestureHint(Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
        FinanceTabContent(tab, { tab = it }, Modifier.weight(1f).fillMaxWidth()) {
        when (tab) {
            1 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    CategorySectionHeader(categoryCount,maxCategoriesPerType) {startCategoryDialog(categoryType)}
                }
                item {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                    RecordActions(translatedCategoryName(category.name), listOf(
                        RecordAction(tr("Edit", "编辑"), ExpenseIcon.Settings) { startCategoryDialog(category.type, category) },
                        RecordAction(tr("Delete", "删除"), ExpenseIcon.Delete, destructive = true) { pendingCategoryDelete = category }
                    ), tag = "category-record-" + category.id) { interaction ->
                        ManagementCard(interaction) {
                            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                CategoryGlyph(category.icon, Modifier.size(24.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(translatedCategoryName(category.name), style = MaterialTheme.typography.titleSmall)
                                    Text(if (category.type == CategoryType.EXPENSE) tr("Expense", "支出") else tr("Income", "收入"),
                                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
            0 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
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
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            FilterChip(selected = transactionFilter == null, onClick = { transactionFilter = null }, label = { Text(tr("All", "全部")) })
                            FilterChip(selected = transactionFilter == TransactionType.EXPENSE, onClick = { transactionFilter = TransactionType.EXPENSE }, label = { Text(tr("Expense", "支出")) })
                            FilterChip(selected = transactionFilter == TransactionType.INCOME, onClick = { transactionFilter = TransactionType.INCOME }, label = { Text(tr("Income", "收入")) })
                        }
                        val incomeTotal = transactions.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
                        val expenseTotal = transactions.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
                        val remainingIncome = incomeTotal - expenseTotal
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            ManagementCard(modifier = Modifier.weight(1f)) {
                                Column(Modifier.fillMaxWidth().padding(12.dp)) {
                                    Text(tr("Remaining income", "剩余收入"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        "${if (remainingIncome < 0.0) "−" else "+"}${AppSettings.formatAmount(kotlin.math.abs(remainingIncome))}",
                                        fontWeight = FontWeight.Medium,
                                        color = if (remainingIncome < 0.0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary
                                    )
                                }
                            }
                            ManagementCard(modifier = Modifier.weight(1f)) {
                                Column(Modifier.fillMaxWidth().padding(12.dp)) {
                                    Text(tr("Expense", "支出"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("−${AppSettings.formatAmount(expenseTotal)}", fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
                if(transactionFilter==null)item {
                    PersonDebtRecords(user.id,wallets,onWalletsChanged={wallets=it})
                }
                val visibleTransactions = transactions.filter { transactionFilter == null || it.type == transactionFilter }
                if (visibleTransactions.isEmpty()) {
                    item {
                        ManagementCard {
                            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(tr("No records yet", "还没有收支记录"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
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
                TransactionTimeline.groupByDay(visibleTransactions).forEach { day ->
                    items(day.records, key = { "transaction-${it.id}" }) { tx ->
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (tx.id == day.records.first().id) TransactionDateHeader(day)
                            val category = tx.categoryId?.let(transactionCategories::get)
                            val categoryName = category?.name?.let(::translatedCategoryName) ?: if (tx.type == TransactionType.INCOME) tr("Income", "收入") else tr("Expense", "支出")
                            val avatar = category?.icon?.let(::categoryAvatar)
                                ?: if (tx.type == TransactionType.INCOME) "💰" else "🧾"
                            TransactionRecordCard(tx, categoryName, avatar, localReceiptsByTransaction[tx.id],
                                onViewBill = { splitBillToView = tx }, onViewReceipt = { receiptToView = it },
                                onEdit = {
                                    selectedTransaction = tx
                                    startDialog("editTransaction", presetAmount = String.format(Locale.US, "%.2f", AppSettings.convertFromBaseCurrency(tx.amount)))
                                    noteInput = tx.note.orEmpty()
                                }, onDelete = {
                                    appFeedback.launch(scope, tr("Transaction deleted", "交易已删除")) {
                                        withContext(Dispatchers.IO) { repo.deleteTransaction(tx.id) }
                                        reload()
                                    }
                                })
                        }
                    }
                }
            }
            2 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item { SectionHeader(tr("Budgets", "预算"), action = tr("Add", "添加"), onAction = { requestNotificationPermission(); startBudgetDialog() }) }
                items(budgets, key = { "budget-${it.id}" }) { budget ->
                    val (periodStart, periodEnd) = budgetPeriodBounds(budget.periodType,timeZoneId=budget.timeZoneId)
                    val effectiveStart = maxOf(periodStart, budget.startDate)
                    val spent = transactions.filter { it.type == TransactionType.EXPENSE && it.date in effectiveStart..periodEnd && (budget.categoryId == null || it.categoryId == budget.categoryId) }.sumOf { it.amount }
                    val progress = (spent / budget.amount).toFloat().coerceIn(0f, 1f)
                    RecordActions(
                        if (budget.periodType == BudgetPeriodType.DAILY) tr("Daily budget", "每日预算") else tr("Monthly budget", "每月预算"),
                        listOf(
                            RecordAction(tr("Edit", "编辑"), ExpenseIcon.Settings) { startBudgetDialog(budget) },
                            RecordAction(tr("Reset budget", "重置预算"), ExpenseIcon.Calendar) { pendingBudgetReset = budget },
                            RecordAction(tr("Delete", "删除"), ExpenseIcon.Delete, true,
                                tr("Delete this budget? Existing records will be kept.", "删除这个预算？已有记录会保留。")) {
                                appFeedback.launch(scope, tr("Budget deleted", "预算已删除")) {
                                    withContext(Dispatchers.IO) { repo.deleteBudget(budget.id, user.id) }
                                    reload()
                                }
                            }
                        ), tag = "budget-record-" + budget.id, art=com.example.myexpenseapp.ui.components.MooOnDialogArt.BUDGET
                    ) { interaction ->
                        ManagementCard(interaction) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(if (budget.periodType == BudgetPeriodType.DAILY) tr("Daily budget", "每日预算") else tr("Monthly budget", "每月预算"),
                                    style = MaterialTheme.typography.titleSmall)
                                Text(categories.firstOrNull { it.id == budget.categoryId }?.name?.let(::translatedCategoryName) ?: tr("All categories", "所有分类"),
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("${AppSettings.formatAmount(spent)} / ${AppSettings.formatAmount(budget.amount)}")
                                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth(),
                                    color = if (progress >= budget.alertThreshold.toFloat()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item { SectionHeader(tr("Savings goals", "储蓄目标"), action = tr("Add", "添加"), onAction = { requestNotificationPermission(); startDialog("goal") }) }
                items(goals, key = { "goal-${it.id}" }) { goal ->
                    val progress = (goal.currentAmount / goal.targetAmount).toFloat().coerceIn(0f, 1f)
                    RecordActions(goal.name, listOf(
                        RecordAction(tr("Edit", "编辑"), ExpenseIcon.Settings) {
                            selectedGoal = goal
                            startDialog("editGoal", presetName = goal.name,
                                presetAmount = String.format(Locale.US, "%.2f", AppSettings.convertFromBaseCurrency(goal.targetAmount)))
                            recordGoalIncome = goal.autoSaveIncome
                            goalIncomeAmountInput = if (goal.autoSaveIncome)
                                String.format(Locale.US, "%.2f", AppSettings.convertFromBaseCurrency(goal.autoSaveAmount)) else ""
                        },
                        RecordAction(tr("Reset savings progress", "重置储蓄进度"), ExpenseIcon.Savings) { pendingGoalReset = goal },
                        RecordAction(tr("Delete", "删除"), ExpenseIcon.Delete, true,
                            tr("Delete this savings goal?", "确定删除这个储蓄目标？")) {
                            appFeedback.launch(scope, tr("Savings goal deleted", "储蓄目标已删除")) {
                                withContext(Dispatchers.IO) { repo.deleteSavingsGoal(goal.id, user.id) }
                                reload()
                            }
                        }
                    ), art=com.example.myexpenseapp.ui.components.MooOnDialogArt.SAVINGS, tag = "goal-record-" + goal.id, onOpen = {
                        selectedGoal = goal
                        startDialog("contribute")
                    }, openLabel = tr("Add money", "存入")) { interaction ->
                        ManagementCard(interaction) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(goal.name, style = MaterialTheme.typography.titleSmall, maxLines = 2)
                                Text("${AppSettings.formatAmount(goal.currentAmount)} / ${AppSettings.formatAmount(goal.targetAmount)}")
                                if (goal.autoSaveIncome && goal.autoSaveAmount > 0.0) Text(
                                    tr("Auto-save ${AppSettings.formatAmount(goal.autoSaveAmount)} from each income",
                                        "每笔收入自动存入 ${AppSettings.formatAmount(goal.autoSaveAmount)}"),
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                                Text(tr("Tap to add money", "轻点存入"),
                                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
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
            art=com.example.myexpenseapp.ui.components.MooOnDialogArt.BUDGET,
            title = { Text(tr("Reset budget progress?", "重置预算进度？")) },
            text = { Text(tr("Expenses before now will stay in your transaction history but will no longer count toward this budget period.", "之前的支出仍保留在交易记录中，但不会再计入本预算周期。")) },
            confirmButton = {
                com.example.myexpenseapp.ui.components.Button(onClick = {
                    pendingBudgetReset = null
                    appFeedback.launch(scope, tr("Budget progress reset", "预算进度已重置")) {
                        withContext(Dispatchers.IO) {
                            val (_, periodEnd) = budgetPeriodBounds(budget.periodType,timeZoneId=budget.timeZoneId)
                            repo.updateBudget(budget.copy(startDate = System.currentTimeMillis(), endDate = periodEnd))
                        }
                        reload()
                    }
                }) { Text(tr("Reset", "重置")) }
            },
            dismissButton = { com.example.myexpenseapp.ui.components.OutlinedButton(onClick = { pendingBudgetReset = null }) { Text(tr("Cancel", "取消")) } }
        )
    }

    pendingGoalReset?.let { goal ->
        ResetSavingsProgressDialog(goal, onReset = {
            val updated = withContext(Dispatchers.IO) { repo.resetSavingsGoal(goal) }
            if (updated == null) {
                refreshFinance()
                pendingGoalReset = goals.firstOrNull { it.id == goal.id }
                error(tr("Savings changed. Check the current progress and retry.", "储蓄已更改，请查看当前进度后重试。"))
            }
            goals = goals.map { if (it.id == goal.id) updated else it }
            reload()
            appFeedback.success(tr("Savings progress reset", "储蓄进度已重置"))
        }, onClose = { pendingGoalReset = null })
    }

    pendingCategoryDelete?.let { category ->
        AlertDialog(
            onDismissRequest = { pendingCategoryDelete = null },
            title = { Text(tr("Delete category?", "删除分类？")) },
            text = { Text(tr("The category will be removed from your list. Existing transactions will be kept.", "此分类会从列表中移除，已有交易记录会保留。")) },
            confirmButton = {
                com.example.myexpenseapp.ui.components.Button(colors=androidx.compose.material3.ButtonDefaults.buttonColors(containerColor=MaterialTheme.colorScheme.error,contentColor=MaterialTheme.colorScheme.onError),onClick = {
                    pendingCategoryDelete = null
                    appFeedback.launch(scope, tr("Category deleted", "分类已删除")) {
                        val deleted = withContext(Dispatchers.IO) { repo.deleteCategory(category.id, user.id) }
                        check(deleted) { tr("Could not delete this category.", "无法删除此分类。") }
                        reload()
                    }
                }) { Text(tr("Delete", "删除"), color = MaterialTheme.colorScheme.onError) }
            },
            dismissButton = { com.example.myexpenseapp.ui.components.OutlinedButton(onClick = { pendingCategoryDelete = null }) { Text(tr("Cancel", "取消")) } }
        )
    }

    receiptToView?.let { receipt ->
        SavedReceiptDialog(receipt = receipt, onClose = { receiptToView = null })
    }
    splitBillToView?.let { transaction ->
        transaction.splitBill?.splitBillDocument()?.let { document ->
            SavedSplitBillDialog(document, user.id, onClose = { splitBillToView = null }, groupExpenseId = transaction.groupExpenseId,
                onChanged = { scope.launch { reload() } })
        }
    }

    

    if (dialog.isNotEmpty()) {
        val dialogTitle = when (dialog) {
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
            onDismissRequest = { if(!saving)dialog = "" },
            properties=androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth=false,
                dismissOnBackPress=!saving,dismissOnClickOutside=!saving),
            art=when(dialog) {
                "budget","editBudget" -> com.example.myexpenseapp.ui.components.MooOnDialogArt.BUDGET
                "goal","editGoal","contribute" -> com.example.myexpenseapp.ui.components.MooOnDialogArt.SAVINGS
                else -> com.example.myexpenseapp.ui.components.MooOnDialogArt.GENERAL
            },
            title = { Text(dialogTitle) },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when (dialog) {
                        "expenseCategory", "incomeCategory", "editCategory" -> {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.size(48.dp)) {
                                    Box(contentAlignment = Alignment.Center) {
                                        CategoryGlyph(selectedCategoryAvatar, Modifier.size(24.dp))
                                    }
                                }
                                Button(onClick = { showCategoryAvatarChoices = !showCategoryAvatarChoices }, modifier = Modifier.weight(1f)) {
                                    Text(tr("Choose icon", "选择图标"))
                                }
                            }
                            if (showCategoryAvatarChoices) {
                                CATEGORY_AVATARS.chunked(4).forEach { rowAvatars ->
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)) {
                                        rowAvatars.forEach { avatar ->
                                            Surface(
                                                modifier = Modifier.size(42.dp).clickable { selectedCategoryAvatar = avatar; showCategoryAvatarChoices = false },
                                                shape = CircleShape,
                                                color = if (selectedCategoryAvatar == avatar) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                                border = if (selectedCategoryAvatar == avatar) androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null
                                            ) { Box(contentAlignment = Alignment.Center) { CategoryGlyph(avatar, Modifier.size(24.dp)) } }
                                        }
                                    }
                                }
                            }
                            if (dialog == "editCategory") {
                                Text(tr("Category color", "分类颜色"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                CATEGORY_COLORS.chunked(4).forEach { colorRow ->
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)) {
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
                            CategoryNameField(nameInput,{nameInput=it},categories,user.id,categoryType,
                                editingId=if(dialog=="editCategory")selectedCategory?.id else null,enabled=!saving)
                        }
                        "goal", "editGoal" ->
                            OutlinedTextField(
                                value = nameInput,
                                onValueChange = { nameInput = it },
                                label = { Text(tr("Goal name", "目标名称")) },
                                leadingIcon={ExpenseIcon(ExpenseIcon.Savings,Modifier.size(22.dp))},
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                    }
                    if (dialog == "budget") {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                        selectedGoal?.let {goal->Text(tr("Remaining to target: ","距离目标还差：")+AppSettings.formatAmount((goal.targetAmount-goal.currentAmount).coerceAtLeast(0.0)),style=MaterialTheme.typography.bodySmall)}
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
                    if (dialog !in listOf("expenseCategory", "incomeCategory", "editCategory")) {
                        val amountMagnitude = amountInput.toDoubleOrNull()?.let(::managementAmountMagnitudeLabel)
                        OutlinedTextField(
                            value = amountInput,
                            onValueChange = { amountInput = it.filter { c -> c.isDigit() || c == '.' } },
                            label = { Text(tr("Amount (${AppSettings.currentCurrency.symbol})", "金额 (${AppSettings.currentCurrency.symbol})")) },
                            modifier=Modifier.fillMaxWidth(),
                            leadingIcon={ExpenseIcon(ExpenseIcon.Wallet,Modifier.size(22.dp))},
                            suffix = {
                                amountMagnitude?.let {
                                    Text(it, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.primary)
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
                    
                }
            },
            confirmButton = { Button(onClick = { saveAction() },enabled=!saving) {
                com.example.myexpenseapp.ui.components.MooOnActionLabel(if(saving)tr("Saving…","保存中…") else tr("Save","保存"))
            } },
            dismissButton = { com.example.myexpenseapp.ui.components.OutlinedButton(onClick = { dialog = "" },enabled=!saving) { Text(tr("Cancel", "取消")) } }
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

@Composable
internal fun FinanceTabContent(selected: Int,onSelected: (Int)->Unit,modifier: Modifier = Modifier,
    content: @Composable ()->Unit) {
    Box(modifier.boundedTabSwipe(true,selected,4,onSelected).testTag("finance-tab-content")) { content() }
}

@Composable
internal fun FinanceManagementTabs(selected: Int, onSelected: (Int) -> Unit) {
    ScrollableTabRow(selectedTabIndex = selected) {
        listOf(tr("Income & expenses", "收支记录"), tr("Categories", "分类"),
            tr("Budgets", "预算"), tr("Savings", "储蓄")).forEachIndexed { index, title ->
            Tab(selected = selected == index, onClick = { onSelected(index) }, text = { Text(title) },
                modifier = Modifier.testTag("finance-tab-" + index))
        }
    }
}

internal val CATEGORY_AVATARS = listOf("🍜", "🚗", "🛍️", "🧾", "🌿", "💰", "🎁", "✨", "🏠", "✈️", "🐾", "⚡")
private val CATEGORY_COLORS = listOf("#6750A4", "#D94F70", "#E67E22", "#D4A017", "#2E9D72", "#168AAD", "#3973C6", "#8A55C7")

private fun managementAmountMagnitudeLabel(amount: Double): String? = when {
    amount >= 1_000_000_000_000 -> "T"
    amount >= 1_000_000_000 -> "B"
    amount >= 1_000_000 -> "M"
    amount >= 1_000 -> "K"
    else -> null
}

internal fun translatedCategoryName(name:String):String =
    com.example.myexpenseapp.data.entity.localizedCategoryName(name,AppSettings.currentLanguage)

internal fun categoryAvatar(icon: String): String = when (icon) {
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

