package com.example.myexpenseapp.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.entity.*
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.preferences.tr
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import com.example.myexpenseapp.ui.components.MooOnDialogArt
import com.example.myexpenseapp.ui.components.MooOnDialogBanner
import com.example.myexpenseapp.ui.components.MooOnDialogDetailRow
import com.example.myexpenseapp.ui.components.AppAlertDialog
import com.example.myexpenseapp.ui.components.mooOnLift
import com.example.myexpenseapp.ui.components.transactionTime

/** Show one income or expense record. */
@Composable
internal fun TransactionRecordCard(
    transaction: Transaction,
    categoryName: String,
    categoryIcon: String,
    receipt: SavedReceipt?,
    onViewBill: () -> Unit,
    onViewReceipt: (SavedReceipt) -> Unit,
    onEdit: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null
) {
    var details by remember(transaction.id) { mutableStateOf(false) }
    val document = transaction.splitBill?.splitBillDocument()
    val title = document?.receipt?.merchant?.takeIf { it.isNotBlank() }
        ?: receipt?.merchant?.takeIf { it.isNotBlank() } ?: categoryName
    val note = transaction.note?.takeIf { it.isNotBlank() }
    val amount = (if (transaction.type == TransactionType.EXPENSE) "−" else "+") + AppSettings.formatAmount(transaction.amount)
    val actions = buildList {
        if (document != null && receipt != null) add(
            RecordAction(tr("View receipt", "查看小票"), ExpenseIcon.Receipt) { onViewReceipt(receipt) }
        )
        if (transaction.splitBill == null && onEdit != null)
            add(RecordAction(tr("Edit", "编辑"), ExpenseIcon.Settings, onSelect = onEdit))
        if (onDelete != null) add(RecordAction(
            tr("Delete", "删除"), ExpenseIcon.Delete, destructive = true,
            confirmation = tr("Delete this record?", "确定删除这条记录？"), onSelect = onDelete
        ))
    }
    RecordActions(title, actions, tag = "transaction-record-" + transaction.id,
        onOpen = {
            when {
                document != null -> onViewBill()
                receipt != null -> onViewReceipt(receipt)
                else -> details = true
            }
        }, openLabel = tr("View record", "查看记录")) { interaction ->
        Surface(interaction.fillMaxWidth().mooOnLift(22f), shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outlineVariant)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CategoryGlyph(categoryIcon, Modifier.size(24.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        TransactionTimeWithSplitBadge(transactionTime(transaction.date), document != null)
                        Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (title != categoryName) Text(categoryName, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text(amount, style = MaterialTheme.typography.titleSmall, maxLines = 1,
                        color = if (transaction.type == TransactionType.EXPENSE) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                }
                note?.let {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(it.replace('\n', ' ').replace('\r', ' '),
                        modifier = Modifier.testTag("transaction-note-preview-" + transaction.id),
                        style = MaterialTheme.typography.bodySmall, softWrap = false,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
    if (details) AppAlertDialog(
        onDismissRequest = { details = false },
        art=MooOnDialogArt.RECORD,
        title = { Text(tr("Record details", "记录详情")) },
        text = { Column(Modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            MooOnDialogBanner(title) {CategoryGlyph(categoryIcon,Modifier.size(32.dp))}
            MooOnDialogDetailRow(Icons.Outlined.Payments,tr("Amount","金额"),amount,
                valueColor=if(transaction.type==TransactionType.EXPENSE)MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
            MooOnDialogDetailRow(Icons.Outlined.Sell,tr("Category","分类"),categoryName)
            MooOnDialogDetailRow(Icons.Outlined.CalendarMonth,tr("Date","日期"), java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM,com.example.myexpenseapp.data.preferences.AppSettings.locale).format(java.util.Date(transaction.date)))
            MooOnDialogDetailRow(Icons.Outlined.Schedule,tr("Time","时间"), java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT,com.example.myexpenseapp.data.preferences.AppSettings.locale).format(java.util.Date(transaction.date)))
            note?.let {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("Note", "备注"), style = MaterialTheme.typography.labelMedium)
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        } },
        confirmButton = { com.example.myexpenseapp.ui.components.Button(onClick = { details = false }) { Text(tr("Done", "完成")) } }
    )
}

