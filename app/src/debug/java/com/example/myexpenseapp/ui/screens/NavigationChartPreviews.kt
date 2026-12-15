package com.example.myexpenseapp.ui.screens

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.entity.*
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme

@Preview(name = "Navigation and chart · light", widthDp = 390, heightDp = 844, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Preview(name = "Navigation and chart · dark", widthDp = 390, heightDp = 844, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
internal fun NavigationChartPreview() {
    MyExpenseAppTheme {
        MainNavigationFrame(true, 0, {}, {}, {}, {}) {
            Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Text("My ledger", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
                Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text("Income & spending", style = MaterialTheme.typography.titleMedium)
                        var selected by remember { mutableIntStateOf(3) }
                        IncomeSpendingChart(
                            listOf(120.0, -40.0, -50.0).mapIndexed { i, amount ->
                                FinanceTrendPoint(1795046400000L + i * 86400000L,
                                    amount.coerceAtLeast(0.0), (-amount).coerceAtLeast(0.0))
                            }, 2, selected, { selected = it })
                    }
                }
                TransactionRecordCard(Transaction(42, 1, userId = 1, amount = 12.10, note = "Lunch with Mei"),
                    "Food & Dining", "restaurant", null, {}, {}, {}, {})
                repeat(3) { TransactionRecordCard(Transaction(it.toLong(), 1, userId = 1, amount = 25.0),
                    "Transport", "transport", null, {}, {}, {}, {}) }
                Spacer(Modifier.height(100.dp))
            }
        }
    }
}
