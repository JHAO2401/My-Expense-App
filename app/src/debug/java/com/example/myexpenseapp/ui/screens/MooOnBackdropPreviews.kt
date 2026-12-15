package com.example.myexpenseapp.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.example.myexpenseapp.data.preferences.AppearanceStyle
import com.example.myexpenseapp.ui.components.AppFeedbackProvider
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme

@Preview(name="Reference backdrop · Blue login / Gold signup",widthDp=780,heightDp=980)
@Composable
private fun MooOnBackdropAuthPreview() {
    Row(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxHeight()) {
            MyExpenseAppTheme(appearance=AppearanceStyle.ICE) {
                AppFeedbackProvider {LoginScreen(onLogin={})}
            }
        }
        Box(Modifier.weight(1f).fillMaxHeight()) {
            MyExpenseAppTheme(appearance=AppearanceStyle.GOLD) {
                AppFeedbackProvider {LoginScreen(onLogin={},startInLoginMode=false)}
            }
        }
    }
}
