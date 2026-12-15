package com.example.myexpenseapp.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.entity.*
import com.example.myexpenseapp.ui.components.ExpandableSection
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme

@Preview(widthDp=360,heightDp=650,showBackground=true)
@Composable
internal fun FinanceChangesPreview() {
    val wallets=listOf(Wallet(901,0,"Main Wallet",balance=-7.7,isDefault=true,color="#6200EE"))
    MyExpenseAppTheme(darkTheme=true) {
        Surface {
            Column(Modifier.fillMaxSize().padding(20.dp),verticalArrangement=Arrangement.spacedBy(18.dp)) {
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                    Text("My money",style=MaterialTheme.typography.titleLarge)
                    HomeNotificationButton(12) {}
                }
                WalletCardCarousel(0,wallets,901,-7.7,0.0,0.0,{}, {}, {})
                ExpandableSection("Expense budgets","preview-budget") {Text("Daily and monthly limits")}
                TransactionWalletPicker(0,wallets,wallets[0],0.0,{}, {})
                TransactionCategoryPicker(listOf(Category(1,0,"Food & Dining",icon="restaurant")),
                    Category(1,0,"Food & Dining",icon="restaurant")) {}
            }
        }
    }
}
