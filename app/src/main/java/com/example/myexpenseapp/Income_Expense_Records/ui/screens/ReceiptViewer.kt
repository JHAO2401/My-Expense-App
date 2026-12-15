package com.example.myexpenseapp.ui.screens

import com.example.myexpenseapp.ui.components.rememberAppFeedback
import com.example.myexpenseapp.ui.components.rememberFeedbackMessage
import com.example.myexpenseapp.ui.components.FeedbackTone

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import com.example.myexpenseapp.ui.components.IconButton
import androidx.compose.material3.MaterialTheme
import com.example.myexpenseapp.ui.components.OutlinedButton
import com.example.myexpenseapp.ui.components.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.example.myexpenseapp.ui.components.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.ui.components.AppDialog as Dialog
import com.example.myexpenseapp.ui.components.MooOnDialogFrame
import com.example.myexpenseapp.ui.components.MooOnDialogArt
import androidx.compose.ui.window.DialogProperties
import com.example.myexpenseapp.data.entity.LocalReceipts
import com.example.myexpenseapp.data.entity.ReceiptAdjustmentUnit
import com.example.myexpenseapp.data.entity.ReceiptParser
import com.example.myexpenseapp.data.entity.SavedReceipt
import com.example.myexpenseapp.data.entity.receiptMoney
import com.example.myexpenseapp.data.entity.receiptAmount
import com.example.myexpenseapp.data.entity.receiptWebLink
import com.example.myexpenseapp.data.preferences.tr
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Show the saved receipt and its linked transaction. */
@Composable
internal fun SavedReceiptDialog(receipt: SavedReceipt, onClose: () -> Unit) {
    ReceiptDialogFrame(tr("Receipt details", "小票详情"), onClose) {
        ReceiptDetails(receipt, Modifier.weight(1f, fill = false))
    }
}

/** Show previously saved receipts. */
@Composable
internal fun ReceiptHistoryDialog(
    receipts: List<SavedReceipt>?,
    onClose: () -> Unit,
    onDeleted: (String) -> Unit = {}
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<SavedReceipt?>(null) }
    var error by rememberFeedbackMessage(FeedbackTone.ERROR)
    val appFeedback = rememberAppFeedback()
    val deleted = remember { mutableStateMapOf<String, Boolean>() }
    val visible = receipts?.filter { receipt ->
        deleted[receipt.id] != true && (
            receipt.merchant.contains(query.trim(), ignoreCase = true) ||
                receipt.codes.any { it.contains(query.trim(), ignoreCase = true) }
        )
    }
    val back = if (selected != null) ({ selected = null }) else null
    ReceiptDialogFrame(
        title = if (selected == null) tr("Scan history", "扫描历史") else tr("Receipt details", "小票详情"),
        onClose = onClose,
        onBack = back,
        onDismiss = { if (selected == null) onClose() else selected = null }
    ) {
        val receipt = selected
        if (receipt != null) {
            ReceiptDetails(receipt, Modifier.weight(1f, fill = false))
        } else {
            Column(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = query, onValueChange = { query = it },
                    label = { Text(tr("Merchant or receipt number", "商户或小票编号")) },
                    modifier = Modifier.fillMaxWidth(), singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )
                Text(tr("Tap to view · Swipe to delete", "轻点查看 · 滑动删除"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                
                when {
                    visible == null -> Box(Modifier.fillMaxWidth().height(100.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(Modifier.size(24.dp)) }
                    visible.isEmpty() -> Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) { Text(tr("No receipts found.", "未找到小票。"), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    else -> LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(max = 440.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(visible, key = { it.id }) { item ->
                            ReceiptHistoryRow(
                                receipt = item,
                                onClick = { selected = item },
                                modifier = Modifier.animateItem(),
                                onDelete = {
                                    try {
                                        LocalReceipts.delete(context, item)
                                        appFeedback.success(tr("Receipt deleted", "收据已删除"))
                                        deleted[item.id] = true
                                        error = null
                                        onDeleted(item.id)
                                        true
                                    } catch (cancelled: CancellationException) {
                                        throw cancelled
                                    } catch (_: Exception) {
                                        error = tr("Could not delete this receipt. Try again.", "未能删除这张小票，请重试。")
                                        false
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReceiptDialogFrame(
    title: String,onClose: ()->Unit,onBack: (()->Unit)?=null,onDismiss: ()->Unit=onClose,
    content: @Composable ColumnScope.()->Unit
) {
    Dialog(onDismissRequest=onDismiss) {
        MooOnDialogFrame(title={Text(title,fontWeight=FontWeight.ExtraBold)},onClose=onClose,
            art=MooOnDialogArt.RECEIPT_VIEW,preferredWidth=560.dp,
            scrollBody=false,expandBody=true,bodyPadding=16.dp,
            icon=if(onBack==null)null else ({
                IconButton(onClick=onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack,tr("Back to history","返回历史"))
                }
            }),content=content)
    }
}

@Composable
private fun ReceiptHistoryRow(
    receipt: SavedReceipt,
    onClick: () -> Unit,
    onDelete: suspend () -> Boolean,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var deleting by remember(receipt.id) { mutableStateOf(false) }
    RecordActions(displayMerchant(receipt), listOf(
        RecordAction(tr("Delete", "删除"), ExpenseIcon.Delete, true,
            tr("Delete this receipt?", "确定删除这张收据？")) {
            scope.launch {
                deleting = true
                try { onDelete() } finally { deleting = false }
            }
        }
    ), modifier, enabled = !deleting, onOpen = onClick, openLabel = tr("View receipt", "查看小票"),
        onSwipeDelete = { if (!deleting) scope.launch {
            deleting = true
            try { onDelete() } finally { deleting = false }
        } },
        tag = "receipt-history-" + receipt.id) { interaction ->
        ReceiptHistoryCard(receipt, onClick = null, modifier = interaction, enabled = !deleting)
    }
}

@Composable
private fun ReceiptHistoryCard(receipt: SavedReceipt, onClick: (() -> Unit)?, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val context = LocalContext.current
    Surface(
        modifier = modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(enabled = enabled, onClick = onClick) else Modifier),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Row(Modifier.height(96.dp).padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(
                Modifier.size(56.dp), shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                val page = receipt.pages.firstOrNull()
                if (page != null) {
                    ReceiptImage(fileKey = receipt.id + "/" + page, modifier = Modifier.fillMaxSize().padding(3.dp), maxEdge = 180, loadFile = { LocalReceipts.photo(context, receipt, page) })
                } else {
                    Box(contentAlignment = Alignment.Center) { Icon(Icons.AutoMirrored.Outlined.ReceiptLong, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(displayMerchant(receipt), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(receiptDateLabel(receipt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(receipt.currency + " " + formattedReceiptAmount(receipt.total), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ReceiptDetails(receipt: SavedReceipt, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    LazyColumn(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            ReceiptDetailSection {
                Text(displayMerchant(receipt), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
                Text(receiptDateLabel(receipt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (receipt.category != null || receipt.wallet != null) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                receipt.category?.let { ReceiptDetailRow(tr("Category", "分类"), (receipt.categoryIcon?.let(::categoryAvatar) ?: "🧾") + " " + translatedCategoryName(it)) }
                ReceiptDetailRow(tr("Currency", "币种"), receipt.currency)
                receipt.wallet?.let { ReceiptDetailRow(tr("Wallet", "钱包"), it) }
                receipt.codes.firstOrNull { receiptWebLink(it) == null }?.let { code ->
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ReceiptScannedCode(code)
                }
            }
        }
        if (receipt.items.isNotEmpty()) {
            item {
                ReceiptDetailSection {
                    Text(tr("Items", "商品明细") + " (" + receipt.items.size + ")", fontWeight = FontWeight.SemiBold)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    receipt.items.forEachIndexed { index, item ->
                        if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        Row(Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(item.quantity + " × " + ReceiptParser.cleanItemName(item.name), style = MaterialTheme.typography.bodyMedium)
                                if (receiptMoney(item.quantity)?.compareTo(java.math.BigDecimal.ONE) != 0) item.unitPrice?.let {
                                    Text(tr("Unit price", "单价") + " · " + formattedReceiptAmount(it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Text(formattedReceiptAmount(item.amount), textAlign = TextAlign.End, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
        item {
            ReceiptDetailSection {
                Text(tr("Payment summary", "金额汇总"), fontWeight = FontWeight.SemiBold)
                receipt.subtotal?.let { ReceiptDetailRow(tr("Items subtotal", "商品小计"), formattedReceiptAmount(it)) }
                receipt.charges.forEach { fee -> ReceiptDetailRow("+ " + fee.name, adjustmentLabel(fee.amount, fee.unit)) }
                receipt.tax?.let { ReceiptDetailRow(tr("+ Tax / SST", "+ 税费 / SST"), adjustmentLabel(it, receipt.taxUnit)) }
                if (receipt.taxUnit == ReceiptAdjustmentUnit.AMOUNT) receipt.taxRate?.let {
                    ReceiptDetailRow(tr("Printed tax rate", "小票所示税率"), it + "%")
                }
                receipt.discount?.let { ReceiptDetailRow(tr("− Discount", "− 折扣"), adjustmentLabel(it, receipt.discountUnit)) }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ReceiptDetailRow(tr("Total paid", "支付总额"), formattedReceiptAmount(receipt.total), emphasized = true)
            }
        }
        receipt.sourceUrl?.let { source ->
            item {
                OutlinedButton(onClick = {
                    receiptWebLink(source)?.let { link ->
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link))) }
                    }
                }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) { Text(tr("View merchant receipt", "查看商家原始小票")) }
            }
        }
        itemsIndexed(receipt.pages) { index, page ->
            ReceiptDetailSection {
                Text(tr("Receipt photo", "小票照片") + " " + (index + 1), style = MaterialTheme.typography.labelLarge)
                ReceiptImage(
                    fileKey = receipt.id + "/" + page,
                    modifier = Modifier.fillMaxWidth().height(300.dp).clip(RoundedCornerShape(10.dp)),
                    contentDescription = tr("Receipt photo", "小票照片") + " " + (index + 1),
                    allowZoom = true,
                    originalFile = if (!receipt.originalPages.getOrNull(index).isNullOrBlank()) ({ LocalReceipts.photo(context, receipt, receipt.originalPages[index]) }) else null,
                    loadFile = { LocalReceipts.photo(context, receipt, page) }
                )
            }
        }
    }
}

@Composable
private fun ReceiptDetailSection(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
private fun ReceiptDetailRow(label: String, value: String, emphasized: Boolean = false) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 3.dp).semantics(mergeDescendants = true) { contentDescription = "$label · $value" },
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = if (emphasized) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = if (emphasized) FontWeight.SemiBold else FontWeight.Normal)
        Text(value, Modifier.weight(1f), textAlign = TextAlign.End, style = if (emphasized) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium, fontWeight = if (emphasized) FontWeight.Medium else FontWeight.Medium, color = if (emphasized) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
    }
}

private fun displayMerchant(receipt: SavedReceipt): String =
    receipt.merchant.takeIf { receipt.reviewed || ReceiptParser.isMerchant(it) }?.ifBlank { null } ?: tr("Receipt", "小票")

private fun formattedReceiptAmount(value: String): String =
    receiptMoney(value)?.receiptAmount() ?: value.ifBlank { tr("Amount unread", "金额未识别") }

private fun adjustmentLabel(value: String, unit: ReceiptAdjustmentUnit): String =
    if (unit == ReceiptAdjustmentUnit.PERCENT) "$value%" else formattedReceiptAmount(value)

private fun receiptDateLabel(receipt: SavedReceipt): String {
    if (!receipt.dateKnown) return tr("Date unread", "日期未识别")
    val purchase = Instant.ofEpochMilli(receipt.purchaseDate).atZone(ZoneId.systemDefault())
    val date = purchase.format(DateTimeFormatter.ofPattern("dd/MM/uuuu"))
    return if (receipt.timeKnown) "$date · ${com.example.myexpenseapp.data.preferences.AppSettings.formatDateTime(receipt.purchaseDate,"h:mm a")}" else date
}


private fun receiptViewerPreviewData(): SavedReceipt = SavedReceipt(
    id = "00000000-0000-0000-0000-000000000000", userId = -1,
    merchant = "BLACK HIDE", purchaseDate = 1742901720000L, timeKnown = true,
    savedAt = 0, total = "334.00", currency = "MYR", tax = null,
    category = "Food & Dining", categoryIcon = "restaurant", wallet = "Main Wallet",
    codes = emptyList(), pages = emptyList(), reviewed = true, subtotal = "334.00",
    items = listOf(
        com.example.myexpenseapp.data.entity.ReceiptLineItem("ENTREE PLATTER", "1", "39.00"),
        com.example.myexpenseapp.data.entity.ReceiptLineItem("STRIPLOIN 300G", "1", "78.00"),
        com.example.myexpenseapp.data.entity.ReceiptLineItem("EYE FILLET 270G", "1", "85.00"),
        com.example.myexpenseapp.data.entity.ReceiptLineItem("RIB EYE 350G", "1", "96.00"),
        com.example.myexpenseapp.data.entity.ReceiptLineItem("CHEDDAR MASH", "2", "21.00"),
        com.example.myexpenseapp.data.entity.ReceiptLineItem("RED WINE", "1", "15.00")
    )
)

@androidx.compose.ui.tooling.preview.Preview(name = "History - dark", widthDp = 360, heightDp = 440, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@androidx.compose.ui.tooling.preview.Preview(name = "History - light", widthDp = 360, heightDp = 440)
@Composable
private fun ReceiptHistoryCardsPreview() {
    com.example.myexpenseapp.ui.theme.MyExpenseAppTheme {
        Surface {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Scan history", style = MaterialTheme.typography.titleLarge)
                Text("Tap to view · Swipe to delete", style = MaterialTheme.typography.bodySmall)
                val sample = receiptViewerPreviewData()
                ReceiptHistoryCard(sample, {})
                ReceiptHistoryCard(sample.copy(merchant = "A merchant with a much longer name", total = "12.00"), {})
                ReceiptHistoryCard(sample.copy(merchant = "", total = "5.00", reviewed = false), {})
            }
        }
    }
}

@androidx.compose.ui.tooling.preview.Preview(name = "Details - dark", widthDp = 360, heightDp = 860, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@androidx.compose.ui.tooling.preview.Preview(name = "Details - light", widthDp = 360, heightDp = 860)
@Composable
private fun ReceiptDetailsCardsPreview() {
    com.example.myexpenseapp.ui.theme.MyExpenseAppTheme {
        Surface {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Receipt details", style = MaterialTheme.typography.titleLarge)
                ReceiptDetails(receiptViewerPreviewData())
            }
        }
    }
}

private data class ReceiptImageState(val bitmap: Bitmap? = null, val failed: Boolean = false)

/** Show the selected receipt image. */
@Composable
internal fun ReceiptImage(
    fileKey: String,
    modifier: Modifier = Modifier,
    maxEdge: Int = 1500,
    contentDescription: String? = null,
    allowZoom: Boolean = false,
    originalFile: (suspend () -> File)? = null,
    onViewingChange: (Boolean) -> Unit = {},
    loadFile: suspend () -> File
) {
    var attempt by remember(fileKey) { mutableStateOf(0) }
    var zoomOpen by remember(fileKey) { mutableStateOf(false) }
    val state by produceState(ReceiptImageState(), fileKey, attempt) {
        value = ReceiptImageState()
        try {
            val file = loadFile()
            val bitmap = withContext(Dispatchers.IO) { decodeReceiptBitmap(file, maxEdge) }
            value = ReceiptImageState(bitmap = bitmap)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            value = ReceiptImageState(failed = true)
        }
    }
    Surface(modifier = modifier.then(if (allowZoom) Modifier.clickable(enabled = state.bitmap != null) { zoomOpen = true; onViewingChange(true) } else Modifier), color = MaterialTheme.colorScheme.surfaceVariant) {
        Box(contentAlignment = Alignment.Center) {
            val bitmap = state.bitmap
            when {
                bitmap != null -> Image(
                    bitmap.asImageBitmap(),
                    contentDescription = contentDescription,
                    modifier = Modifier.matchParentSize(),
                    contentScale = ContentScale.Fit
                )
                state.failed -> TextButton(onClick = { attempt++ }) {
                    Text(tr("Retry photo", "重试图片"), style = MaterialTheme.typography.labelSmall)
                }
                else -> CircularProgressIndicator(Modifier.padding(4.dp).size(18.dp), strokeWidth = 2.dp)
            }
        }
    }
    if (allowZoom && zoomOpen) ReceiptPhotoZoomDialog(fileKey, loadFile, originalFile) { zoomOpen = false; onViewingChange(false) }
}
