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

@Preview(name="Finance tabs and category icons",widthDp=390,heightDp=360)
@Composable
internal fun FinanceIconsPolishPreview() {
    MyExpenseAppTheme(darkTheme=false) {
        Surface(Modifier.fillMaxSize()) {
            Column(verticalArrangement=Arrangement.spacedBy(20.dp)) {
                FinanceManagementTabs(0,{})
                Column(Modifier.padding(horizontal=20.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
                    Text("Category icons",style=MaterialTheme.typography.titleMedium)
                    CATEGORY_AVATARS.chunked(4).forEach {row->
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                            row.forEach {CategoryGlyph(it,Modifier.size(32.dp))}
                        }
                    }
                }
            }
        }
    }
}

@Preview(name="Delete account compact light",widthDp=390,heightDp=844)
@Composable
internal fun DeleteAccountPolishPreview() {
    MyExpenseAppTheme(darkTheme=false) {AppFeedbackProvider {
        DeleteAccountDialog(AppUser(-8844,"alex@test.invalid","","Alex"),{},{},{})
    }}
}

@Preview(name="Group editor with fixed save",widthDp=390,heightDp=844)
@Composable
internal fun GroupEditorPolishPreview() {
    MyExpenseAppTheme(darkTheme=false) {AppFeedbackProvider {
        val user=AppUser(-8844,"alex@test.invalid","","Alex")
        // Layoutlib captures the first frame before the editor suppression effect runs.
        MainNavigationFrame(false,1,{},{},{},{}) {
            GroupCardSettingsScreen(user,Group(-8845,"Weekend",user.id),null,{},{_,_->},{},
                overview=true,overviewBudgetCents=60000,overviewExpenseCents=1250)
        }
    }}
}
