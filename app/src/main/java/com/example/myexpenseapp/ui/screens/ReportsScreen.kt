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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.DonutSmall
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.example.myexpenseapp.data.preferences.AppSettings
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.entity.AppUser
import com.example.myexpenseapp.data.entity.CategoryType
import com.example.myexpenseapp.data.entity.Transaction
import com.example.myexpenseapp.data.entity.TransactionType
import com.example.myexpenseapp.data.repository.ExpenseRepository
import com.example.myexpenseapp.ui.theme.ExpenseBlue
import com.example.myexpenseapp.ui.theme.ExpenseGreen
import com.example.myexpenseapp.ui.theme.ExpenseOrange
import com.example.myexpenseapp.ui.theme.ExpenseLavender
import com.example.myexpenseapp.ui.theme.ExpensePink
import com.example.myexpenseapp.ui.theme.ExpensePurple
import com.example.myexpenseapp.ui.theme.ExpensePurpleSoft
import com.example.myexpenseapp.ui.theme.ExpenseTeal
import com.example.myexpenseapp.ui.theme.ExpenseRed
import com.example.myexpenseapp.ui.theme.ExpenseTheme
import com.example.myexpenseapp.ui.theme.ExpenseYellow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Calendar

@Composable
fun ReportsScreen(
    user: AppUser,
    onBack: () -> Unit = {},
    onBottomNavItem: (Int) -> Unit = {},
    onScan: () -> Unit = {},
    adminMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    ExpenseTheme {
        val context = LocalContext.current
        val repo = remember(context) { ExpenseRepository.getInstance(context) }

        var selectedPeriod by remember { mutableStateOf(0) } // 0: Today, 1: This Month, 2: Last Month, 3: This Year
        var selectedType by remember { mutableStateOf(TransactionType.EXPENSE) }
        var selectedChartIndex by remember { mutableStateOf(-1) }
        var selectedTrendIndex by remember { mutableStateOf(-1) }
        var showBars by remember { mutableStateOf(false) }
        var transactionsList by remember { mutableStateOf<List<Transaction>>(emptyList()) }
        var trendTransactions by remember { mutableStateOf<List<Transaction>>(emptyList()) }
        var totalSpending by remember { mutableStateOf(0.0) }
        var incomeCategoryTotals by remember { mutableStateOf<List<Triple<String, Double, Color>>>(emptyList()) }
        var spendingCategoryTotals by remember { mutableStateOf<List<Triple<String, Double, Color>>>(emptyList()) }

        LaunchedEffect(selectedChartIndex) {
            if (selectedChartIndex >= 0) {
                delay(1_700)
                selectedChartIndex = -1
            }
        }

        LaunchedEffect(selectedPeriod, selectedType) {
            selectedTrendIndex = -1
        }

        LaunchedEffect(user.id, selectedPeriod, selectedType, adminMode) {
            val dbTxs = withContext(Dispatchers.IO) {
                if (adminMode) repo.getAllTransactions() else repo.getTransactionsByUser(user.id)
            }
            val now = Calendar.getInstance()
            val rangeStart = (now.clone() as Calendar).apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                when (selectedPeriod) {
                    1 -> add(Calendar.DAY_OF_MONTH, -1)
                    2 -> set(Calendar.DAY_OF_MONTH, 1)
                    3 -> { set(Calendar.DAY_OF_MONTH, 1); add(Calendar.MONTH, -1) }
                    4 -> set(Calendar.DAY_OF_YEAR, 1)
                }
            }
            val rangeEnd = (rangeStart.clone() as Calendar).apply {
                when (selectedPeriod) {
                    0, 1 -> add(Calendar.DAY_OF_MONTH, 1)
                    2, 3 -> add(Calendar.MONTH, 1)
                    4 -> add(Calendar.YEAR, 1)
                }
            }
            val periodTransactions = dbTxs.filter { tx ->
                tx.date >= rangeStart.timeInMillis && tx.date < rangeEnd.timeInMillis
            }
            val selectedTransactions = periodTransactions.filter { tx ->
                tx.type == (if (adminMode) TransactionType.INCOME else selectedType)
            }
            transactionsList = selectedTransactions
            trendTransactions = if (adminMode) selectedTransactions else periodTransactions
            totalSpending = selectedTransactions.sumOf { it.amount }
            val categoriesForChart = withContext(Dispatchers.IO) {
                if (adminMode) {
                    selectedTransactions.mapNotNull { it.categoryId }.distinct()
                        .mapNotNull { categoryId -> repo.getCategoryById(categoryId) }
                } else {
                    repo.getCategories(
                        user.id,
                        (if (selectedType == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE).name
                    )
                }
            }
            val totalsByCategoryId = selectedTransactions
                .filter { it.categoryId != null }
                .groupBy { it.categoryId!! }
                .mapValues { (_, items) -> items.sumOf { it.amount } }
            val categoryTotals = categoriesForChart.map { category ->
                Triple(
                    category.name,
                    totalsByCategoryId[category.id] ?: 0.0,
                    categoryChartColor(category.color)
                )
            }.toMutableList()
            val uncategorizedTotal = selectedTransactions.filter { it.categoryId == null }.sumOf { it.amount }
            if (uncategorizedTotal > 0.0) {
                categoryTotals += Triple(tr("Other", "其他"), uncategorizedTotal, ExpensePurple)
            }
            incomeCategoryTotals = categoryTotals.sortedByDescending { it.second }

            if (!adminMode) {
                val expenseTransactions = periodTransactions.filter { it.type == TransactionType.EXPENSE }
                val expenseCategories = withContext(Dispatchers.IO) {
                    repo.getCategories(user.id, CategoryType.EXPENSE.name)
                }
                val expenseTotals = expenseTransactions.filter { it.categoryId != null }
                    .groupBy { it.categoryId!! }
                    .mapValues { (_, items) -> items.sumOf { it.amount } }
                val expenseBreakdown = expenseCategories.mapNotNull { category ->
                    val amount = expenseTotals[category.id] ?: return@mapNotNull null
                    Triple(category.name, amount, categoryChartColor(category.color))
                }.toMutableList()
                val visibleExpenseCategoryIds = expenseCategories.mapTo(mutableSetOf()) { it.id }
                val uncategorizedExpenses = expenseTransactions
                    .filter { it.categoryId == null || it.categoryId !in visibleExpenseCategoryIds }
                    .sumOf { it.amount }
                if (uncategorizedExpenses > 0.0) expenseBreakdown += Triple(tr("Other", "其他"), uncategorizedExpenses, ExpensePurple)
                spendingCategoryTotals = expenseBreakdown.sortedByDescending { it.second }
            } else {
                spendingCategoryTotals = emptyList()
            }
        }

        val navItems = if (adminMode) listOf(
            ExpenseNavItem("Dashboard", ExpenseIcon.Dashboard),
            ExpenseNavItem("Users", ExpenseIcon.Users),
            ExpenseNavItem("Reports", ExpenseIcon.Reports),
            ExpenseNavItem("Profile", ExpenseIcon.Profile)
        ) else listOf(
            ExpenseNavItem("Home", ExpenseIcon.Home),
            ExpenseNavItem("Groups", ExpenseIcon.Groups),
            ExpenseNavItem("Bills", ExpenseIcon.Bills),
            ExpenseNavItem("Profile", ExpenseIcon.Profile)
        )

        val displayTotal = totalSpending
        val categoryTotal = incomeCategoryTotals.sumOf { it.second }
        val donutLabels = incomeCategoryTotals.map { it.first }
        val donutSections = incomeCategoryTotals.map { (_, amount, color) ->
            Pair(if (categoryTotal > 0.0) (amount / categoryTotal).toFloat() else 0f, color)
        }
        val trendChanges = remember(trendTransactions) {
            trendTransactions.sortedBy { it.date }.map { tx ->
                (if (tx.type == TransactionType.INCOME) tx.amount else -tx.amount).toFloat()
            }
        }
        val displayedIncome = if (selectedTrendIndex >= 0) {
            trendChanges.getOrNull(selectedTrendIndex)?.takeIf { it > 0f }?.toDouble() ?: 0.0
        } else trendTransactions.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
        val displayedSpending = if (selectedTrendIndex >= 0) {
            trendChanges.getOrNull(selectedTrendIndex)?.takeIf { it < 0f }?.let { -it.toDouble() } ?: 0.0
        } else trendTransactions.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }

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
                // Header Row
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BackButton(onClick = onBack)
                        Text(
                            text = if (adminMode) tr("Income Report", "收入报表") else tr("Reports & Analytics", "报表与统计"),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 12.dp)
                        )
                    }
                }

                // Time and transaction type filters
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row {
                                TimePill(
                                    tr("Today", "今天"),
                                    selectedPeriod == 0,
                                    shape = RoundedCornerShape(topStart = 18.dp, bottomStart = 18.dp)
                                ) { selectedPeriod = 0 }
                                TimePill(
                                    tr("Yesterday", "昨天"),
                                    selectedPeriod == 1,
                                    shape = RoundedCornerShape(topEnd = 18.dp, bottomEnd = 18.dp)
                                ) { selectedPeriod = 1 }
                            }
                            Row {
                                TimePill(
                                    tr("This Month", "本月"),
                                    selectedPeriod == 2,
                                    shape = RoundedCornerShape(topStart = 18.dp, bottomStart = 18.dp)
                                ) { selectedPeriod = 2 }
                                TimePill(
                                    tr("Last Month", "上月"),
                                    selectedPeriod == 3,
                                    shape = RoundedCornerShape(topEnd = 18.dp, bottomEnd = 18.dp)
                                ) { selectedPeriod = 3 }
                            }
                            TimePill(tr("This Year", "今年"), selectedPeriod == 4) { selectedPeriod = 4 }
                        }
                    }
                }

                // Donut Chart Main Card
                item {
                    ExpenseCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column {
                                    Text(
                                        text = AppSettings.formatAmount(displayTotal),
                                        style = MaterialTheme.typography.headlineLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = if (adminMode || selectedType == TransactionType.INCOME) tr("Total Income", "总收入") else tr("Total Spending", "总支出"),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                MetricChip(
                                    text = if (adminMode || selectedType == TransactionType.INCOME) tr("Income", "收入") else tr("Expenses", "支出"),
                                    icon = ExpenseIcon.TrendingUp,
                                    tint = ExpenseGreen
                                )
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (!adminMode) {
                                    Row {
                                        TimePill(
                                            tr("Expense", "支出"),
                                            selectedType == TransactionType.EXPENSE,
                                            shape = RoundedCornerShape(topStart = 18.dp, bottomStart = 18.dp)
                                        ) { selectedType = TransactionType.EXPENSE }
                                        TimePill(
                                            tr("Income", "收入"),
                                            selectedType == TransactionType.INCOME,
                                            shape = RoundedCornerShape(topEnd = 18.dp, bottomEnd = 18.dp)
                                        ) { selectedType = TransactionType.INCOME }
                                    }
                                } else {
                                    Spacer(Modifier.width(1.dp))
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                ChartTypeButton(
                                    selected = !showBars,
                                    icon = Icons.Outlined.DonutSmall,
                                    description = tr("Donut chart", "环形图"),
                                    onClick = { showBars = false }
                                )
                                Spacer(Modifier.width(8.dp))
                                ChartTypeButton(
                                    selected = showBars,
                                    icon = Icons.Outlined.BarChart,
                                    description = tr("Bar chart", "条形图"),
                                    onClick = { showBars = true }
                                )
                                }
                            }

                            Spacer(modifier = Modifier.height(18.dp))

                            if (showBars) {
                                CategoryBars(
                                    labels = donutLabels,
                                    sections = donutSections,
                                    selectedIndex = selectedChartIndex,
                                    onItemClick = { selectedChartIndex = it },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            } else {
                                DonutChart(
                                    sections = donutSections,
                                    labels = donutLabels,
                                    centerText = AppSettings.formatAmount(displayTotal),
                                    selectedIndex = selectedChartIndex,
                                    onSectionClick = { selectedChartIndex = it },
                                    modifier = Modifier.fillMaxWidth(0.85f).aspectRatio(1f)
                                )

                                Spacer(modifier = Modifier.height(24.dp))

                                Spacer(modifier = Modifier.height(6.dp))
                                if (donutLabels.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        listOf(0, 1).forEach { columnIndex ->
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                donutLabels.forEachIndexed { index, label ->
                                                    if (index % 2 == columnIndex) {
                                                        LegendItem(
                                                            color = donutSections[index].second,
                                                            label = label,
                                                            percent = "${(donutSections[index].first * 100).toInt()}%",
                                                            selected = selectedChartIndex == index,
                                                            onClick = { selectedChartIndex = index }
                                                        )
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

                // Income or spending trend section
                item {
                    SectionHeader(title = if (adminMode) tr("Income Trend", "收入趋势") else tr("Income & Spending Trend", "收入与支出趋势"))
                }

                item {
                    ExpenseCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            // Line Graph with Tooltip node
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp)
                            ) {
                                IncomeSpendingLineChart(
                                    changes = trendChanges,
                                    modifier = Modifier.fillMaxSize(),
                                    incomeColor = ExpenseTeal,
                                    spendingColor = ExpenseRed,
                                    selectedPointIndex = selectedTrendIndex,
                                    onPointSelected = { selectedTrendIndex = it }
                                )

                                Surface(
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(start = 4.dp, top = 2.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Column(Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                                        Text(
                                            text = "+${AppSettings.formatAmount(displayedIncome)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = ExpenseTeal
                                        )
                                        Text(
                                            text = "−${AppSettings.formatAmount(displayedSpending)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = ExpenseRed
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                                TrendLegend(color = ExpenseTeal, label = tr("Income", "收入"))
                                TrendLegend(color = ExpenseRed, label = tr("Spending", "支出"))
                            }
                            if (!adminMode && spendingCategoryTotals.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(18.dp))
                                Text(tr("Spending breakdown", "支出分类占比"), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                val periodSpendingTotal = spendingCategoryTotals.sumOf { it.second }
                                spendingCategoryTotals.forEach { (name, amount, color) ->
                                    val share = if (periodSpendingTotal > 0.0) (amount / periodSpendingTotal).toFloat().coerceIn(0f, 1f) else 0f
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(Modifier.size(9.dp).background(color, CircleShape))
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                            Text(name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                                            Box(Modifier.fillMaxWidth().height(5.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(5.dp))) {
                                                Box(Modifier.fillMaxWidth(share).height(5.dp).background(color, RoundedCornerShape(5.dp)))
                                            }
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(AppSettings.formatAmount(amount), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                            Text("${(share * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Nav Bar
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
            ) {
                ExpenseBottomBar(
                    items = navItems,
                    selectedIndex = if (adminMode) 2 else 0,
                    onItemClick = onBottomNavItem,
                    onCenterClick = onScan,
                    centerLabel = "Scan"
                )
            }
        }
    }
}

@Composable
private fun TrendLegend(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(8.dp).background(color, CircleShape))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun categoryChartColor(hex: String): Color =
    runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(ExpensePurple)

@Composable
private fun ChartTypeButton(
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .size(38.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) ExpensePurpleSoft else MaterialTheme.colorScheme.surfaceVariant,
        border = if (selected) androidx.compose.foundation.BorderStroke(1.dp, ExpensePurple) else null
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = description,
                modifier = Modifier.size(20.dp),
                tint = if (selected) ExpensePurple else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun TimePill(
    label: String,
    selected: Boolean,
    shape: RoundedCornerShape = RoundedCornerShape(20.dp),
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier.clickable(onClick = onClick),
        shape = shape,
        color = if (selected) ExpensePurpleSoft else Color.White,
        border = if (selected) androidx.compose.foundation.BorderStroke(1.dp, ExpensePurple) else null
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) ExpensePurple else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun LegendItem(
    color: Color,
    label: String,
    percent: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .background(color, CircleShape)
        ) { }
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1
        )
        Text(
            text = percent,
            modifier = Modifier.width(38.dp),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Bold,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
    }
}
