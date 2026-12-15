package com.example.myexpenseapp.ui.screens


import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.selection.SelectionContainer
import com.example.myexpenseapp.ui.components.AppAlertDialog as AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.example.myexpenseapp.ui.components.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.preferences.tr

/** Enter an identifier for looking up a receipt. */
@Composable
internal fun ReceiptIdentifierDialog(
    code: String,
    loading: Boolean,
    error: Boolean,
    onScanPhoto: () -> Unit,
    onRetry: () -> Unit,
    onClose: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(tr("Barcode number detected", "已读到条码编号")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SelectionContainer { Text(code, style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Monospace) }
                when {
                    loading -> CircularProgressIndicator(Modifier.size(22.dp))
                    error -> {
                        Text(tr("Could not check saved receipts. Retry or scan the printed receipt.", "暂时无法查询已保存的小票，可重试或拍摄纸质小票。"))
                        TextButton(onClick = onRetry) { Text(tr("Retry history lookup", "重试查询历史")) }
                    }
                    else -> Text(tr(
                        "This code has no receipt website link. Its number alone cannot provide the item details. Take or import a photo of the whole receipt to read its items, tax and total.",
                        "这个码没有电子小票网址，只有编号无法取得商品明细。请拍摄或导入整张小票，读取商品、税费和总额。"
                    ))
                }
            }
        },
        confirmButton = { com.example.myexpenseapp.ui.components.Button(onClick = onScanPhoto, enabled = !loading) { Text(tr("Scan printed receipt", "拍摄纸质小票")) } },
        dismissButton = { com.example.myexpenseapp.ui.components.OutlinedButton(onClick = onClose) { Text(tr("Close", "关闭")) } }
    )
}
