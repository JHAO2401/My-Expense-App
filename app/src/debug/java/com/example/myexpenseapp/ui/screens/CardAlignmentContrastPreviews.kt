package com.example.myexpenseapp.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.preferences.AppearanceStyle
import com.example.myexpenseapp.ui.components.AppFeedbackProvider
import com.example.myexpenseapp.ui.components.mooOnBackground
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme

@Preview(name="Card alignment and dark recovery text",widthDp=780,heightDp=860)
@Composable
private fun CardAlignmentContrastPreview() {
    Row(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxHeight()) {
            MyExpenseAppTheme(appearance=AppearanceStyle.COCOA) {
                AppFeedbackProvider {ResetPasswordScreen(onBack={},initialEmail="sample@example.invalid")}
            }
        }
        Box(Modifier.weight(1f).fillMaxHeight()) {
            MyExpenseAppTheme(appearance=AppearanceStyle.ICE) {
                Column(Modifier.fillMaxSize().mooOnBackground().padding(16.dp),
                    verticalArrangement=Arrangement.spacedBy(24.dp)) {
                    MooOnWalletFace("Main Wallet","Total money","RM 38.80",false,false,
                        244.dp,false,false,true,-99901,true,{},{},{},{},null)
                    MooOnWalletFace("Compact","Total money","RM 20.00",false,false,
                        151.dp,true,true,true,-99902,true,{},{},{},{},null,
                        modifier=Modifier.width(240.dp))
                    SplitPaymentCardFace("Group card","#7968F2","RM 100.00",true)
                }
            }
        }
    }
}
