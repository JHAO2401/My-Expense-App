package com.example.myexpenseapp.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.R
import com.example.myexpenseapp.data.preferences.AppearanceStyle
import com.example.myexpenseapp.ui.components.AppFeedbackProvider
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme

@Preview(name="Card names and soft amount highlights",widthDp=720,heightDp=1000,showBackground=true)
@Composable
private fun MooOnCardFinishGallery() {
    MyExpenseAppTheme(appearance=AppearanceStyle.CREAM) {AppFeedbackProvider {
        Surface {
            Column(Modifier.fillMaxSize().padding(20.dp),verticalArrangement=Arrangement.spacedBy(20.dp)) {
                Row(horizontalArrangement=Arrangement.spacedBy(16.dp)) {
                    FinishSample(AppearanceStyle.CREAM,"Personal · Cream",Modifier.weight(1f)) {FinishWallet()}
                    FinishSample(AppearanceStyle.ICE,"Personal · Ice blue",Modifier.weight(1f)) {FinishWallet()}
                }
                Row(horizontalArrangement=Arrangement.spacedBy(16.dp)) {
                    FinishSample(AppearanceStyle.SILVER,"Image · Transparent frame",Modifier.weight(1f)) {FinishWallet(true)}
                    FinishSample(AppearanceStyle.ROSE,"Group · Rose",Modifier.weight(1f)) {
                        GroupBudgetCard(-82001,"Trip wallet",50000,6120,listOf("Dining" to 6120),{})
                    }
                }
                Row(horizontalArrangement=Arrangement.spacedBy(16.dp)) {
                    FinishSample(AppearanceStyle.COCOA,"Group · Expense side",Modifier.weight(1f)) {
                        GroupBudgetCard(-82002,"Weekend fund",50000,6120,
                            listOf("Dining" to 3120,"Transport" to 3000),{},initiallyFlipped=true)
                    }
                    FinishSample(AppearanceStyle.ICE,"Payment card · Same finish",Modifier.weight(1f)) {
                        SplitPaymentCardFace("Trip wallet","#7968F2","RM 438.80",true)
                    }
                }
            }
        }
    }}
}

@Composable
private fun FinishSample(style: AppearanceStyle,label: String,modifier: Modifier,content: @Composable ()->Unit) {
    MyExpenseAppTheme(appearance=style) {
        Column(modifier,verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Text(label,style=MaterialTheme.typography.labelMedium)
            content()
        }
    }
}

@Composable
private fun FinishWallet(photo: Boolean=false) {
    MooOnWalletFace("Main Wallet","Total money","RM 38.80",false,false,224.dp,false,false,true,-82003,
        true,{},{},{},{},{},mediaBackground=if(photo)({
            Image(painterResource(R.drawable.moo_on_logo),null,Modifier.fillMaxSize(),contentScale=ContentScale.Crop)
        }) else null)
}
