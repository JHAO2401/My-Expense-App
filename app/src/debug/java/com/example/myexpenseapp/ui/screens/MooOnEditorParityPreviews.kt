package com.example.myexpenseapp.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.entity.AppUser
import com.example.myexpenseapp.data.entity.Group
import com.example.myexpenseapp.data.entity.MemberGroupBudget
import com.example.myexpenseapp.data.entity.MemberGroupCard
import com.example.myexpenseapp.data.entity.Wallet
import com.example.myexpenseapp.data.preferences.AppearanceStyle
import com.example.myexpenseapp.ui.components.AppFeedbackProvider
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme

@Preview(name="Home and group card settings share a design",widthDp=1080,heightDp=1100,showBackground=true)
@Composable
private fun MooOnEditorParityPreview() {
    MyExpenseAppTheme(appearance=AppearanceStyle.CREAM) {AppFeedbackProvider {Surface {
        Row(Modifier.fillMaxSize(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) {
                WalletCardsContent(-81001,listOf(Wallet(-81002,-81001,"Holiday",balance=20.0,
                    color="#A97832",isDefault=true)),-81002,0.0,false,{},{},{},{},{})
            }
            listOf("#A97832","#2E9D72").forEachIndexed {index,color->
                Box(Modifier.weight(1f)) {
                    val user=AppUser(-81011-index.toLong(),"preview@test.invalid","","Alex")
                    val group=Group(-81020-index.toLong(),"Holiday",user.id)
                    val card=MemberGroupCard(user.id,"Alex · Holiday",color,50000)
                    GroupCardSettingsScreen(user,group,MemberGroupBudget(user.id,user.name,true,card,6120,0),
                        onBack={},onSave={_,_->},onSaved={})
                }
            }
        }
    }}}
}
