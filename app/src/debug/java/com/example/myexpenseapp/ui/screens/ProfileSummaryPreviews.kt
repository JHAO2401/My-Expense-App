package com.example.myexpenseapp.ui.screens

import android.content.res.Configuration
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme

@Preview(name="Profile summary light",widthDp=390,heightDp=330,uiMode=Configuration.UI_MODE_NIGHT_NO)
@Preview(name="Profile summary dark",widthDp=390,heightDp=330,uiMode=Configuration.UI_MODE_NIGHT_YES)
@Preview(name="Profile summary large type",widthDp=320,heightDp=430,fontScale=1.6f)
@Composable
internal fun ProfileSummaryPreview() {
    MyExpenseAppTheme {
        Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background) {
            Column(Modifier.padding(20.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
                Text("Account",style=MaterialTheme.typography.titleLarge)
                var balance by remember {mutableStateOf(false)}
                var hidden by remember {mutableStateOf(false)}
                ProfileMoneySummary(487.90,61.20,balance,hidden,{balance=it},{hidden=!hidden})
            }
        }
    }
}
