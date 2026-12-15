package com.example.myexpenseapp.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.example.myexpenseapp.ui.components.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myexpenseapp.data.preferences.tr

/** Handle a code received from the receipt scanner. */
@Composable
internal fun ReceiptScannedCode(code: String, modifier: Modifier = Modifier) {
    var expanded by remember(code) { mutableStateOf(false) }
    var overflowed by remember(code) { mutableStateOf(code.length > 48 || '\n' in code) }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(tr("Scanned code", "条码编号"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
            SelectionContainer {
                Text(code, Modifier.padding(10.dp), fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp, lineHeight = 20.sp, maxLines = if (expanded) Int.MAX_VALUE else 2,
                    overflow = TextOverflow.Ellipsis, onTextLayout = { if (!expanded) overflowed = it.hasVisualOverflow })
            }
        }
        if (overflowed || expanded) TextButton(onClick = { expanded = !expanded }) {
            Text(if (expanded) tr("Hide code", "收起编号") else tr("Show full code", "查看完整编号"))
        }
    }
}

@androidx.compose.ui.tooling.preview.Preview(widthDp = 360, heightDp = 230)
@Composable
private fun ReceiptScannedCodePreview() {
    com.example.myexpenseapp.ui.theme.MyExpenseAppTheme(darkTheme = true) {
        Surface { ReceiptScannedCode("DEMO-RECEIPT-CODE-" + "ABCD0123456789".repeat(8), Modifier.padding(16.dp)) }
    }
}
