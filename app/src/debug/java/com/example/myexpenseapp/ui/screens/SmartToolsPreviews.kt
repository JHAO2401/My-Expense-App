package com.example.myexpenseapp.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme

@Preview(widthDp=360,heightDp=300,showBackground=true)
@Preview(widthDp=320,heightDp=500,fontScale=1.6f,showBackground=true)
@Composable
internal fun MatchingSmartToolsPreview() {
    MyExpenseAppTheme(darkTheme=true) {Surface {
        Column(Modifier.fillMaxSize().padding(20.dp)) {SmartToolsOptions({}, {})}
    }}
}
