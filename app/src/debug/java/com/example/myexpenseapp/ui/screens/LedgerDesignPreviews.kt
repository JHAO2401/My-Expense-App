package com.example.myexpenseapp.ui.screens

import android.content.res.Configuration
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.entity.Wallet
import com.example.myexpenseapp.ui.components.ExpandableSection
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme

@Preview(name = "Ledger · dark", widthDp = 360, heightDp = 860, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Ledger · light", widthDp = 360, heightDp = 860, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
internal fun LedgerOverviewPreview() {
    MyExpenseAppTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize()) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Overview", style = MaterialTheme.typography.headlineMedium)
                            Text("Monday, 23 Nov", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        HomeNotificationButton(2) {}
                    }
                    WalletCardCarousel(0, listOf(Wallet(1, 0, "Daily wallet", balance = 1283.30, isDefault = true),
                        Wallet(2, 0, "Travel", balance = 246.0)), 1, 1283.30, 0.0, 86.20, {}, {}, {})
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        SectionHeader("Quick access")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Records" to ExpenseIcon.Receipt, "Groups" to ExpenseIcon.Groups,
                                "Reports" to ExpenseIcon.Reports, "Split bill" to ExpenseIcon.Groups).forEach { (label, icon) ->
                                QuickAccessItem(label, icon, MaterialTheme.colorScheme.surfaceVariant,
                                    MaterialTheme.colorScheme.onSurfaceVariant, {}, Modifier.weight(1f))
                            }
                        }
                    }
                    ExpandableSection("Expense budgets", "ledger-preview-budget", subtitle = "Today and this month") {}
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        SectionHeader("Your tools")
                        SmartToolsOptions({}, {})
                    }
                }
                ExpenseBottomBar(listOf(ExpenseNavItem("Home", ExpenseIcon.Home),
                    ExpenseNavItem("Groups", ExpenseIcon.Groups), ExpenseNavItem("Bills", ExpenseIcon.Bills),
                    ExpenseNavItem("Profile", ExpenseIcon.Profile)), 0, {}, {})
            }
        }
    }
}
