package com.example.myexpenseapp.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.entity.*
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme

@Preview(name="Receipt with fixed payment drawer",widthDp=360,heightDp=780)
@Preview(name="Receipt fixed drawer large text",widthDp=320,heightDp=820,fontScale=1.6f)
@Composable
private fun ReceiptReviewPinnedPreview() {
    MyExpenseAppTheme(darkTheme=true) {
        Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background) {
            val cards=listOf(Wallet(1,1,"Main Wallet",balance=483.30))
            var draft by remember {mutableStateOf(ReceiptDraft(merchant="SHOP NAME",date="22/11/2026",time="10:02 AM",
                total="16.50",subtotal="16.50",items=listOf(ReceiptLineItem("Lorem","1","1.30"),
                    ReceiptLineItem("Ipsum","1","2.20"),ReceiptLineItem("Dolor sit amet","1","3.30"),
                    ReceiptLineItem("Consectetur","1","4.60"))))}
            Column(Modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                Text("Review receipt",style=MaterialTheme.typography.titleLarge)
                ReceiptReviewLayout(1,cards,1,{},false,false,Modifier.weight(1f)) {
                    ReceiptReviewForm(draft,{draft=it},emptyList(),null,{},cards,1,{},1,0.0,false,false,{},{},showPaymentCard=false)
                }
            }
        }
    }
}
