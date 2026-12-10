package com.example.myexpenseapp.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme

@Preview(name="Split card and Call window",widthDp=320,heightDp=230)
@Preview(name="Split card at large text",widthDp=320,heightDp=280,fontScale=1.6f)
@Composable
private fun SplitCardAndCountdownPreview() {
    MyExpenseAppTheme(darkTheme=true) {
        androidx.compose.material3.Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background) {
            Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
                SplitCallWindow("JUNHAO",61000,30000)
                SplitGroupCardPanel(1,com.example.myexpenseapp.data.entity.GroupCardState(10,
                    listOf(com.example.myexpenseapp.data.entity.MemberGroupCard(1,"JHAO · GOLD",color="#B56992",budgetCents=10000))),false,{},{})
            }
        }
    }
}
