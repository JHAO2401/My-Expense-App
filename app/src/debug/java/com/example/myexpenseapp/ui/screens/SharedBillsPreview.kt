package com.example.myexpenseapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.entity.*
import com.example.myexpenseapp.ui.components.AppFeedbackProvider
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme

@Preview(name = "Shared bills compact list", widthDp = 390, heightDp = 500)
@Composable
internal fun SharedBillsCompactPreview() {
    MyExpenseAppTheme(darkTheme = true) { AppFeedbackProvider {
        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("Shared bills", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
            Text("Tap for details · Swipe to remove", style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            repeat(3) { index ->
                val bill = GroupExpense(index.toLong(), 1, 1, 12.5 + index * 10, listOf("Dinner", "Weekend groceries", "Taxi")[index])
                SharedBillRow(bill, (1..if (index == 0) 40 else 2).map {
                    ExpenseShare(bill.id, it.toLong(), 2.0, index == 0 || it == 1)
                }, {}, {})
            }
        }
    } }
}
