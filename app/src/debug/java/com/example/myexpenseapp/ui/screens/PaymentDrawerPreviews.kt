package com.example.myexpenseapp.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.entity.*
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme

@Preview(name="Payment drawers and time badge",widthDp=360,heightDp=560)
@Preview(name="Payment drawers at large text",widthDp=320,heightDp=680,fontScale=1.6f)
@Composable
private fun PaymentDrawerPreview() {
    MyExpenseAppTheme(darkTheme=true) {
        Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background) {
            Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
                TransactionTimeWithSplitBadge("21:20",true)
                SplitGroupCardPanel(1,GroupCardState(10,listOf(MemberGroupCard(1,"JHAO · GOLD",budgetCents=50000))),false,{},{})
                PaymentCardDrawer("group-preview","JHAO · GOLD","preview-group","preview-toggle",initiallyExpanded=true) {
                    Box(Modifier.padding(start=10.dp,end=10.dp,bottom=10.dp)) {
                        SplitPaymentCardFace("JHAO · GOLD","#B56992","RM 493.20",true)
                    }
                }
                SplitPaymentCardPanel(1,listOf(Wallet(1,1,"Main Wallet",balance=492.10)),1,{},
                    modifier=Modifier.fillMaxWidth(),tagPrefix="receipt-payment")
            }
        }
    }
}
