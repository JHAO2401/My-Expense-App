package com.example.myexpenseapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.example.myexpenseapp.ui.components.AppFeedbackProvider
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme

@Preview(name = "Add card confirmation", widthDp = 390, heightDp = 844)
@Composable
internal fun AddCardConfirmationPreview() {
    MyExpenseAppTheme(darkTheme = true) {
        AppFeedbackProvider {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                RecordConfirmationDialog("Add a card?", "Add card", "preview-wallet-add", {}, {})
            }
        }
    }
}
