package com.example.myexpenseapp.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Provide the shared expense screen theme. */
@Composable
fun ExpenseTheme(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    content()
}
