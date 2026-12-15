package com.example.myexpenseapp.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.entity.*
import com.example.myexpenseapp.ui.components.AppFeedbackProvider
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme

@Preview(name="Short amount notice and password requirements",widthDp=360,heightDp=600)
@Preview(name="Security controls large font",widthDp=320,heightDp=650,fontScale=1.6f)
@Composable
private fun AccountSecurityPreview() {
    MyExpenseAppTheme(darkTheme=true) {AppFeedbackProvider {
        Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background) {
            Column(Modifier.padding(20.dp),verticalArrangement=Arrangement.spacedBy(20.dp)) {
                Text("Review receipt",style=MaterialTheme.typography.titleLarge)
                ReceiptAmountNotice(ReceiptDraft(total="1.20",subtotal="11.20",
                    items=listOf(ReceiptLineItem("Lunch","1","11.20"))).amountCheck(),"MYR")
                Text("New password",style=MaterialTheme.typography.titleMedium)
                PasswordRequirements(evaluatePassword(""))
                Row(horizontalArrangement=Arrangement.spacedBy(18.dp)) {
                    SocialUnreadDot("New messages",count=1)
                    SocialUnreadDot("New messages",count=12)
                    SocialUnreadDot("New messages",count=101)
                }
            }
        }
    }}
}
