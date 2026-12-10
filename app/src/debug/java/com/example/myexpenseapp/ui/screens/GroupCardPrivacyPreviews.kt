package com.example.myexpenseapp.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.example.myexpenseapp.data.entity.*
import com.example.myexpenseapp.ui.components.AppFeedbackProvider
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme

@Preview(widthDp=360,heightDp=800)
@Preview(widthDp=320,heightDp=800,fontScale=1.6f)
@Composable
private fun GroupCardPrivacyPreview() {
    MyExpenseAppTheme(darkTheme=true) {AppFeedbackProvider {
        val owner=AppUser(1,"","","JHAO")
        val member=AppUser(2,"","","JUNHAO")
        GroupDetailsContent(owner,Group(1,"GOLD",1),listOf(owner,member),listOf(member),
            groupCards=GroupCardState(1,cards=listOf(MemberGroupCard(1,"JHAO · GOLD",budgetCents=50000),
                MemberGroupCard(2,"JUNHAO · GOLD",budgetCents=10000))))
    }}
}
