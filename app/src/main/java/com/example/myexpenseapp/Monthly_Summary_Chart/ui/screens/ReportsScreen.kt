package com.example.myexpenseapp.ui.screens

import com.example.myexpenseapp.ui.components.mooOnBackground

import com.example.myexpenseapp.data.preferences.tr
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.FlowRow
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
import com.example.myexpenseapp.ui.components.RemoteContent
import com.example.myexpenseapp.ui.components.RemoteLoadEffect
import com.example.myexpenseapp.ui.components.SkeletonLayout
import com.example.myexpenseapp.ui.components.rememberRemoteContentState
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
import com.example.myexpenseapp.ui.theme.ExpenseGreen
import com.example.myexpenseapp.ui.theme.ExpensePurple
import com.example.myexpenseapp.ui.theme.ExpensePurpleSoft
import com.example.myexpenseapp.ui.theme.ExpenseTeal
import com.example.myexpenseapp.ui.theme.ExpenseRed
import com.example.myexpenseapp.ui.theme.ExpenseTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Calendar

private data class ReportsSnapshot(
    val transactions: List<Transaction>,
    val trend: List<Transaction>,
    val total: Double,
    val categories: List<Triple<String, Double, Color>>
)

/** Show income, spending, and category reports. */
@Composable
fun ReportsScreen(
    user: AppUser,
    onBack: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    ExpenseTheme {
        HideFloatingNavigation()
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

        LaunchedEffect(selectedChartIndex) {
            if (selectedChartIndex >= 0) {
                delay(1_700)
                selectedChartIndex = -1
            }
        }

        LaunchedEffect(selectedPeriod, selectedType) {
            selectedTrendIndex = -1
        }

        val loadState = rememberRemoteContentState(user.id, selectedPeriod, selectedType)
        RemoteLoadEffect(loadState) {
            loadState.load(
                fetch = {
                    val dbTxs = withContext(Dispatchers.IO) {
                        repo.getTransactionsByUser(user.id)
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
                    val selectedTransactions = periodTransactions.filter { it.type == selectedType }
                    val loadedTrend = periodTransactions
                    val loadedTotal = selectedTransactions.sumOf { it.amount }
                    val categoriesForChart = withContext(Dispatchers.IO) {
                        repo.getCategories(
                            user.id,
                            (if (selectedType == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE).name
                        )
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
                        categoryTotals += Triple("Other", uncategorizedTotal, ExpensePurple)
                    }
                    val loadedCategories = categoryTotals.sortedByDescending { it.second }

                    ReportsSnapshot(selectedTransactions, loadedTrend, loadedTotal, loadedCategories)
                },
                publish = { data ->
                    transactionsList = data.transactions
                    trendTransactions = data.trend
                    totalSpending = data.total
                    incomeCategoryTotals = data.categories
                    selectedChartIndex = -1
                    selectedTrendIndex = -1
                }
            )
        }


        val displayTotal = totalSpending
        val categoryTotal = incomeCategoryTotals.sumOf { it.second }
        val donutLabels = incomeCategoryTotals.map { translatedCategoryName(it.first) }
        val donutSections = incomeCategoryTotals.map { (_, amount, color) ->
            Pair(if (categoryTotal > 0.0) (amount / categoryTotal).toFloat() else 0f, color)
        }
        val trendPoints = remember(trendTransactions, selectedPeriod) {
            financeTrendPoints(trendTransactions)
        }

        Box(
            modifier = modifier
                .fillMaxSize()
                .mooOnBackground()
        ) {
            RemoteContent(loadState, SkeletonLayout.REPORTS, onBack = onBack) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(start = 20.dp, top = 16.dp, end = 20.dp, bottom = 24.dp),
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
                            text = tr("Reports & Analytics", "报表与统计"),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 12.dp)
                        )
                    }
                }

                // Time and transaction type filters
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row {
                                TimePill(
                                    tr("Today", "今天"),
                                    selectedPeriod == 0,
                                    shape = RoundedCornerShape(topStart = 10.dp, bottomStart = 10.dp)
                                ) { selectedPeriod = 0 }
                                TimePill(
                                    tr("Yesterday", "昨天"),
                                    selectedPeriod == 1,
                                    shape = RoundedCornerShape(topEnd = 10.dp, bottomEnd = 10.dp)
                                ) { selectedPeriod = 1 }
                            }
                            Row {
                                TimePill(
                                    tr("This Month", "本月"),
                                    selectedPeriod == 2,
                                    shape = RoundedCornerShape(topStart = 10.dp, bottomStart = 10.dp)
                                ) { selectedPeriod = 2 }
                                TimePill(
                                    tr("Last Month", "上月"),
                                    selectedPeriod == 3,
                                    shape = RoundedCornerShape(topEnd = 10.dp, bottomEnd = 10.dp)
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
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = if (selectedType == TransactionType.INCOME) tr("Total Income", "总收入") else tr("Total Spending", "总支出"),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                MetricChip(
                                    text = if (selectedType == TransactionType.INCOME) tr("Income", "收入") else tr("Expenses", "支出"),
                                    icon = ExpenseIcon.TrendingUp,
                                    tint = MaterialTheme.colorScheme.tertiary
                                )
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row {
                                    TimePill(
                                        tr("Expense", "支出"),
                                        selectedType == TransactionType.EXPENSE,
                                        shape = RoundedCornerShape(topStart = 10.dp, bottomStart = 10.dp)
                                    ) { selectedType = TransactionType.EXPENSE }
                                    TimePill(
                                        tr("Income", "收入"),
                                        selectedType == TransactionType.INCOME,
                                        shape = RoundedCornerShape(topEnd = 10.dp, bottomEnd = 10.dp)
                                    ) { selectedType = TransactionType.INCOME }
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
                                                verticalArrangement = Arrangement.spacedBy(12.dp)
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
                    SectionHeader(title = tr("Income & Spending Trend", "收入与支出趋势"))
                }

                item {
                    ExpenseCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            IncomeSpendingChart(
                                points = trendPoints,
                                period = selectedPeriod,
                                selectedIndex = selectedTrendIndex,
                                onPointSelected = { selectedTrendIndex = it },
                                modifier = Modifier.fillMaxWidth()
                            )

                            Spacer(modifier = Modifier.height(12.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                TrendLegend(color = MaterialTheme.colorScheme.tertiary, label = tr("Income", "收入"))
                                TrendLegend(color = MaterialTheme.colorScheme.error, label = tr("Spending", "支出"))
                            }

                        }
                    }
                }
            }

            }


        }
    }
}

@Composable
private fun TrendLegend(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
            .size(48.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        border = if (selected) androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)) else null
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = description,
                modifier = Modifier.size(20.dp),
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun TimePill(
    label: String,
    selected: Boolean,
    shape: RoundedCornerShape = RoundedCornerShape(16.dp),
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier.clickable(onClick = onClick),
        shape = shape,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = if (selected) androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)) else null
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Medium,
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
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
        horizontalArrangement = Arrangement.spacedBy(8.dp)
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
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            maxLines = 1
        )
        Text(
            text = percent,
            modifier = Modifier.width(38.dp),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
    }
}
