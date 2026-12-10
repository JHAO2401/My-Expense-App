package com.example.myexpenseapp.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.entity.Transaction
import com.example.myexpenseapp.data.entity.TransactionType
import com.example.myexpenseapp.data.entity.Wallet
import com.example.myexpenseapp.data.preferences.AppearanceStyle
import com.example.myexpenseapp.ui.components.AppFeedbackProvider
import com.example.myexpenseapp.ui.components.MooOnMascot
import com.example.myexpenseapp.ui.components.mooOnBackground
import com.example.myexpenseapp.ui.theme.LocalMooOnPalette
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme

@Preview(name="Moo On · seven complete themes",widthDp=1080,heightDp=2460,showBackground=true)
@Composable
private fun MooOnThemeGallery() {
    MyExpenseAppTheme(appearance=AppearanceStyle.CREAM) { AppFeedbackProvider {
        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(12.dp),
            verticalArrangement=Arrangement.spacedBy(12.dp)) {
            AppearanceStyle.entries.chunked(3).forEach {row->
                Row(Modifier.weight(1f),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                    row.forEach {style->
                        MyExpenseAppTheme(appearance=style) {
                                Surface(Modifier.weight(1f).fillMaxHeight(),shape=RoundedCornerShape(20.dp),
                                    border=BorderStroke(1.dp,MaterialTheme.colorScheme.outline)) {
                                    MooOnHomeSample(style)
                                }
                        }
                    }
                    repeat(3-row.size){Spacer(Modifier.weight(1f))}
                }
            }
        }
    } }
}

@Composable
private fun MooOnHomeSample(style: AppearanceStyle) {
    val p=LocalMooOnPalette.current
    MainNavigationFrame(true,0,{},{},{},{}) {
        Column(Modifier.fillMaxSize().mooOnBackground().padding(horizontal=16.dp,vertical=20.dp),
            verticalArrangement=Arrangement.spacedBy(14.dp)) {
            Text(style.english,style=MaterialTheme.typography.labelLarge,color=p.accent)
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                Surface(Modifier.size(44.dp),shape=CircleShape,color=p.highlight) {MooOnMascot(Modifier.padding(2.dp))}
                Column(Modifier.weight(1f)) {
                    Text("Hello, JHAO",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.ExtraBold)
                    Text("Tuesday, 24 Nov",style=MaterialTheme.typography.bodySmall,color=p.muted)
                }
                Text("MYR ▾",style=MaterialTheme.typography.labelLarge)
            }
            MooOnWalletFace(name="Main Wallet",amountLabel="Total money",amount="RM 38.80",negative=false,
                hidden=false,height=220.dp,compact=false,balanceOnly=false,goldChip=true,walletId=-99002,
                enabled=true,onToggleBalance={},onVisibility={},onExpense={},onSettings={},onLongPress={})
            SectionHeader("Quick access")
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                listOf("Records" to ExpenseIcon.Receipt,"Groups" to ExpenseIcon.Groups,
                    "Reports" to ExpenseIcon.Reports,"Split Bill" to ExpenseIcon.Swap).forEach { (label,icon)->
                    QuickAccessItem(label,icon,p.raised,p.ink,{},Modifier.weight(1f))
                }
            }
            SectionHeader("Recent activity","View all",{})
            Text("Last 7 days",style=MaterialTheme.typography.bodySmall,color=p.muted)
            TransactionRecordCard(Transaction(id=-99003,walletId=-99002,userId=-99001,amount=11.20,type=TransactionType.EXPENSE,categoryId=1,
                date=java.util.GregorianCalendar(2026,10,23,20,2).timeInMillis,note="SHOP NAME"),
                "Shopping","shopping_bag",null,{},{})
        }
    }
}

@Preview(name="Moo On · sign up",widthDp=390,heightDp=1080,showBackground=true)
@Composable
private fun MooOnSignupPreview() {
    MyExpenseAppTheme(appearance=AppearanceStyle.CREAM) {AppFeedbackProvider {LoginScreen(onLogin={},startInLoginMode=false)}}
}
