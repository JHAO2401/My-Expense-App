package com.example.myexpenseapp.ui.screens

import com.example.myexpenseapp.ui.components.rememberAppFeedback
import com.example.myexpenseapp.ui.components.FeedbackEffect

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.PhotoLibrary
import com.example.myexpenseapp.ui.components.AppAlertDialog as AlertDialog
import com.example.myexpenseapp.ui.components.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.example.myexpenseapp.data.entity.localizedSystemMessage
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myexpenseapp.data.entity.Category
import com.example.myexpenseapp.data.entity.LocalReceipts
import com.example.myexpenseapp.data.entity.ReceiptAdjustmentUnit
import com.example.myexpenseapp.data.entity.ReceiptLineItem
import com.example.myexpenseapp.data.entity.ReceiptCharge
import androidx.compose.ui.text.style.TextAlign
import com.example.myexpenseapp.data.entity.ReceiptParser
import com.example.myexpenseapp.data.entity.RecognizedReceipt
import com.example.myexpenseapp.data.entity.SavedReceipt
import com.example.myexpenseapp.data.entity.Wallet
import com.example.myexpenseapp.data.entity.receiptAmount
import com.example.myexpenseapp.data.entity.receiptMoney
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.preferences.tr
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.serialization.Serializable

private val receiptDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/uuuu")
internal val receiptTimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.US)

/** Track the currency used for receipt amounts. */
@Serializable
internal data class ReceiptCurrencyBasis(
    val currency: String,
    val total: String,
    val subtotal: String,
    val tax: String,
    val discount: String,
    val taxUnit: ReceiptAdjustmentUnit,
    val discountUnit: ReceiptAdjustmentUnit,
    val items: List<ReceiptLineItem>,
    val charges: List<ReceiptCharge> = emptyList()
)

/** Store editable receipt details before saving. */
@Serializable
internal data class ReceiptDraft(
    val merchant: String = "",
    val date: String = "",
    val time: String = "",
    val total: String = "",
    val subtotal: String = "",
    val tax: String = "",
    val taxUnit: ReceiptAdjustmentUnit = ReceiptAdjustmentUnit.AMOUNT,
    val taxRate: String? = null,
    val discount: String = "",
    val discountUnit: ReceiptAdjustmentUnit = ReceiptAdjustmentUnit.AMOUNT,
    val currency: String = AppSettings.currentCurrency.code,
    val detectedCurrency: String? = null,
    val category: String? = null,
    val walletHint: String? = null,
    val codes: List<String> = emptyList(),
    val items: List<ReceiptLineItem> = emptyList(),
    val charges: List<ReceiptCharge> = emptyList(),
    val sourceUrl: String? = null,
    val rawText: String = "",
    val dateDetected: Boolean = false,
    val timeDetected: Boolean = false,
    val currencyBasis: ReceiptCurrencyBasis? = null,
    val totalFromItems: Boolean = false
) {
    /** Check that the receipt date and time are known. */
    fun splitTimestampError() = com.example.myexpenseapp.data.entity.splitTimestampError(
        ReceiptParser.parseDate(date) != null, ReceiptParser.parseTime(time) != null)

    /** Check that the receipt amounts match. */
    fun amountCheck()=com.example.myexpenseapp.data.entity.receiptAmountCheck(items,subtotal,total,tax,taxUnit,discount,discountUnit,charges)

    /** Read the current details as one snapshot. */
    fun snapshot(
        userId: Long,
        wallet: Wallet?,
        category: Category?,
        previous: SavedReceipt? = null,
        reviewed: Boolean = false
    ): SavedReceipt {
        val now = System.currentTimeMillis()
        val purchaseDate = ReceiptParser.parseDate(date)
        val purchaseTime = ReceiptParser.parseTime(time)
        return SavedReceipt(
            id = previous?.id ?: LocalReceipts.newId(),
            userId = userId,
            merchant = merchant.trim(),
            purchaseDate = purchaseDate?.atTime(purchaseTime ?: LocalTime.MIDNIGHT)
                ?.atZone(ZoneId.systemDefault())?.toInstant()?.toEpochMilli() ?: now,
            dateKnown = purchaseDate != null,
            timeKnown = purchaseTime != null,
            savedAt = previous?.savedAt ?: now,
            total = receiptMoney(total)?.receiptAmount().orEmpty(),
            currency = currency,
            tax = tax.ifBlank { null },
            category = category?.name ?: this.category,
            categoryIcon = category?.icon,
            wallet = wallet?.name ?: walletHint,
            walletId = wallet?.id,
            codes = codes,
            pages = previous?.pages.orEmpty(),
            originalPages = previous?.originalPages.orEmpty(),
            items = items.map { it.copy(name = ReceiptParser.cleanItemName(it.name)) },
            charges = charges,
            subtotal = subtotal.ifBlank { null },
            taxUnit = taxUnit,
            taxRate = taxRate,
            discount = discount.ifBlank { null },
            discountUnit = discountUnit,
            sourceUrl = sourceUrl,
            fingerprint = previous?.fingerprint,
            transactionId = previous?.transactionId,
            reviewed = reviewed,
            rawText = rawText
        )
    }

    /** Recalculate the receipt totals after an edit. */
    fun recalculate(): ReceiptDraft {
        val base = receiptMoney(subtotal)
            ?: items.mapNotNull { receiptMoney(it.amount) }.takeIf { it.isNotEmpty() }?.sumOf { it }
            ?: return this
        val fees = charges.sumOf { adjustment(it.amount, it.unit, base) }
        val result = base + fees + adjustment(tax, taxUnit, base + fees) - adjustment(discount, discountUnit, base)
        return copy(total = result.coerceAtLeast(BigDecimal.ZERO).receiptAmount(), currencyBasis = null, totalFromItems = false)
    }

    /** Update one item in the receipt draft. */
    fun updateItem(index: Int, item: ReceiptLineItem, recalculate: Boolean): ReceiptDraft {
        val updated = items.mapIndexed { position, old -> if (position == index) item else old }
        val draft = copy(items = updated)
        return if (recalculate) draft.onItemAmountsChanged() else draft
    }

    /** Use item totals when the printed subtotal is missing. */
    fun withItemTotalFallback(): ReceiptDraft {
        if (total.isNotBlank() && !totalFromItems) return this
        val amounts = items.mapNotNull { receiptMoney(it.amount) }
        if (amounts.isEmpty()) {
            return if (totalFromItems) copy(total = "", totalFromItems = false, currencyBasis = null) else this
        }
        val sum = amounts.fold(BigDecimal.ZERO, BigDecimal::add)
        return copy(total = sum.receiptAmount(), totalFromItems = true, currencyBasis = null)
    }

    /** Update totals after editing receipt item amounts. */
    fun onItemAmountsChanged(): ReceiptDraft {
        val refreshed = copy(subtotal = items.sumOf { receiptMoney(it.amount) ?: BigDecimal.ZERO }.receiptAmount())
        return if (totalFromItems) refreshed.withItemTotalFallback() else refreshed.recalculate()
    }

    private fun moneyBasis(): ReceiptCurrencyBasis = ReceiptCurrencyBasis(
        currency, total, subtotal, tax, discount, taxUnit, discountUnit,
        items.map { it.copy(name = "", quantity = "", itemCode = null) }, charges
    )

    /** Apply the edited receipt fields. */
    fun withEdits(next: ReceiptDraft): ReceiptDraft =
        if (currency == next.currency && moneyBasis() != next.moneyBasis()) next.copy(currencyBasis = null) else next

    /** Convert receipt amounts to the selected currency. */
    fun convertCurrency(target: String, rates: Map<String, Double> = AppSettings.exchangeRates): ReceiptDraft? {
        if (target == currency) return this
        val basis = currencyBasis ?: moneyBasis()
        val sourceRate = if (basis.currency == "MYR") 1.0 else rates[basis.currency] ?: return null
        val targetRate = if (target == "MYR") 1.0 else rates[target] ?: return null
        if (!sourceRate.isFinite() || !targetRate.isFinite() || sourceRate <= 0 || targetRate <= 0) return null
        val factor = BigDecimal.valueOf(targetRate).divide(BigDecimal.valueOf(sourceRate), 16, RoundingMode.HALF_UP)
        fun converted(value: String): String = receiptMoney(value)?.multiply(factor)?.receiptAmount() ?: value
        return copy(
            currency = target,
            currencyBasis = basis,
            total = converted(basis.total),
            subtotal = converted(basis.subtotal),
            tax = if (taxUnit == ReceiptAdjustmentUnit.AMOUNT) converted(basis.tax) else tax,
            discount = if (discountUnit == ReceiptAdjustmentUnit.AMOUNT) converted(basis.discount) else discount,
            charges = charges.mapIndexed { index, fee -> fee.copy(amount = if (fee.unit == ReceiptAdjustmentUnit.AMOUNT) converted(basis.charges[index].amount) else fee.amount) },
            items = items.mapIndexed { index, item ->
                val amounts = basis.items[index]
                item.copy(amount = converted(amounts.amount), unitPrice = amounts.unitPrice?.let(::converted))
            }
        )
    }

    /** Update suggested wallet and category choices. */
    fun updateSuggestions(previous: ReceiptDraft?, detected: ReceiptDraft): ReceiptDraft {
        if (previous == null) return detected
        val original = if (currency != previous.currency) previous.convertCurrency(currency) ?: previous else previous
        val next = if (currency != previous.currency) detected.convertCurrency(currency) ?: detected else detected
        val useSuggestedTotal = total == original.total && totalFromItems == original.totalFromItems
        val merged = next.copy(
            merchant = if (merchant == original.merchant) next.merchant else merchant,
            date = if (date == original.date) next.date else date,
            time = if (time == original.time) next.time else time,
            total = if (useSuggestedTotal) next.total else total,
            totalFromItems = if (useSuggestedTotal) next.totalFromItems else totalFromItems,
            subtotal = if (subtotal == original.subtotal) next.subtotal else subtotal,
            tax = if (tax == original.tax) next.tax else tax,
            taxUnit = if (taxUnit == original.taxUnit) next.taxUnit else taxUnit,
            discount = if (discount == original.discount) next.discount else discount,
            discountUnit = if (discountUnit == original.discountUnit) next.discountUnit else discountUnit,
            items = if (items == original.items) next.items else items,
            charges = if (charges == original.charges) next.charges else charges
        )
        val itemsUsedForTotal = if (useSuggestedTotal) next.items else items
        val updated = if (merged.totalFromItems && merged.items != itemsUsedForTotal) {
            merged.withItemTotalFallback()
        } else merged
        return if (updated.moneyBasis() == next.moneyBasis()) updated else updated.copy(currencyBasis = null)
    }

    companion object {
        /** Create this value from the loaded data. */
        fun from(result: RecognizedReceipt, text: String, codes: List<String>, sourceUrl: String? = null): ReceiptDraft {
            var draft = ReceiptDraft(
                merchant = result.merchant.orEmpty(),
                date = result.date?.format(receiptDateFormatter).orEmpty(),
                time = result.time?.format(receiptTimeFormatter).orEmpty(),
                dateDetected = result.date != null,
                timeDetected = result.time != null,
                total = result.total.orEmpty(),
                subtotal = result.subtotal.orEmpty(),
                tax = result.tax.orEmpty(),
                taxUnit = result.taxUnit,
                taxRate = result.taxRate,
                discount = result.discount.orEmpty(),
                discountUnit = result.discountUnit,
                currency = result.currency ?: AppSettings.currentCurrency.code,
                detectedCurrency = result.currency,
                category = result.category,
                walletHint = result.walletHint,
                codes = codes,
                items = result.items,
                charges = result.charges,
                sourceUrl = sourceUrl,
                rawText = text
            )
            val itemSum = draft.items.sumOf { receiptMoney(it.amount) ?: BigDecimal.ZERO }
            val statedSubtotal = receiptMoney(draft.subtotal)
            if (draft.items.isNotEmpty() && statedSubtotal != null &&
                (draft.charges.isNotEmpty() || draft.discount.isNotBlank())) {
                val fees = draft.charges.sumOf { adjustment(it.amount, it.unit, itemSum) }
                val discount = adjustment(draft.discount, draft.discountUnit, itemSum)
                val printedSubtotals = listOf(itemSum + fees, itemSum - discount, itemSum - discount + fees)
                if (printedSubtotals.any { (statedSubtotal - it).abs() <= BigDecimal("0.05") }) {
                    draft = draft.copy(subtotal = itemSum.receiptAmount())
                }
            }
            val total = receiptMoney(draft.total)
            if (draft.subtotal.isBlank() && total != null) {
                val taxRate = if (draft.taxUnit == ReceiptAdjustmentUnit.PERCENT) (receiptMoney(draft.tax) ?: BigDecimal.ZERO).movePointLeft(2) else BigDecimal.ZERO
                val discountRate = if (draft.discountUnit == ReceiptAdjustmentUnit.PERCENT) (receiptMoney(draft.discount) ?: BigDecimal.ZERO).movePointLeft(2) else BigDecimal.ZERO
                val taxAmount = if (draft.taxUnit == ReceiptAdjustmentUnit.AMOUNT) receiptMoney(draft.tax) ?: BigDecimal.ZERO else BigDecimal.ZERO
                val discountAmount = if (draft.discountUnit == ReceiptAdjustmentUnit.AMOUNT) receiptMoney(draft.discount) ?: BigDecimal.ZERO else BigDecimal.ZERO
                val feeRate = draft.charges.filter { it.unit == ReceiptAdjustmentUnit.PERCENT }.sumOf { (receiptMoney(it.amount) ?: BigDecimal.ZERO).movePointLeft(2) }
                val feeAmount = draft.charges.filter { it.unit == ReceiptAdjustmentUnit.AMOUNT }.sumOf { receiptMoney(it.amount) ?: BigDecimal.ZERO }
                val divisor = (BigDecimal.ONE + feeRate) * (BigDecimal.ONE + taxRate) - discountRate
                if (divisor.signum() > 0) draft = draft.copy(subtotal = (total - taxAmount + discountAmount - feeAmount * (BigDecimal.ONE + taxRate)).divide(divisor, 2, RoundingMode.HALF_UP).receiptAmount())
            }
            return draft.withItemTotalFallback()
        }
    }
}

/** Format a receipt tax, fee, or discount amount. */
internal fun adjustment(value: String, unit: ReceiptAdjustmentUnit, subtotal: BigDecimal): BigDecimal {
    val amount = receiptMoney(value) ?: BigDecimal.ZERO
    return if (unit == ReceiptAdjustmentUnit.PERCENT) subtotal.multiply(amount).movePointLeft(2) else amount
}

/** Show a photo action beside the receipt review. */
@Composable
internal fun ReceiptReviewPhotoAction(enabled: Boolean, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick, enabled = enabled,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = RoundedCornerShape(12.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(tr("Add or replace photos", "添加或重拍照片"), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Review and edit recognised receipt details. */
@Composable
internal fun ReceiptReviewForm(
    draft: ReceiptDraft,
    onChange: (ReceiptDraft) -> Unit,
    categories: List<Category>,
    selectedCategoryId: Long?,
    onCategory: (Long?) -> Unit,
    wallets: List<Wallet>,
    selectedWalletId: Long?,
    onWallet: (Wallet) -> Unit,
    userId: Long,
    savingsTotal: Double,
    locked: Boolean,
    saving: Boolean,
    onSave: () -> Unit,
    onSplit: () -> Unit,
    splitOnly: Boolean = false,
    showActions: Boolean = true,
    showPaymentCard: Boolean = true,
    showTimestampErrors: Boolean = false
) {
    var menu by remember { mutableStateOf("") }
    val appFeedback = rememberAppFeedback()
    var expandedItem by remember { mutableStateOf<Int?>(null) }
    val currency = AppSettings.SUPPORTED_CURRENCIES.firstOrNull { it.code == draft.currency } ?: AppSettings.currentCurrency
    val selectedCategory = categories.firstOrNull { it.id == selectedCategoryId }
    val amounts=draft.amountCheck()
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ReceiptField(draft.merchant, { onChange(draft.copy(merchant = it)) }, tr("Merchant name", "商户名称"), enabled = !locked)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
            ReceiptTimestamp(draft.date, time = false, { onChange(draft.copy(date = it)) }, !locked, Modifier.weight(1f),
                error = showTimestampErrors && ReceiptParser.parseDate(draft.date) == null)
            ReceiptTimestamp(draft.time, time = true, { onChange(draft.copy(time = it)) }, !locked, Modifier.weight(1f),
                error = showTimestampErrors && ReceiptParser.parseTime(draft.time) == null)
        }
        if (showTimestampErrors) draft.splitTimestampError()?.let { message ->
            Text(localizedSystemMessage(message, AppSettings.currentLanguage), Modifier.testTag("receipt-date-time-error"),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) {
                OutlinedButton(
                    onClick = { menu = "category" }, enabled = !locked,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        selectedCategory?.let { Text(categoryAvatar(it.icon), fontSize = 20.sp) }
                        Text(
                            selectedCategory?.name?.let(::translatedCategoryName) ?: tr("Category", "分类"),
                            Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                        Icon(Icons.Outlined.ExpandMore, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                }
                DropdownMenu(expanded = menu == "category", onDismissRequest = { menu = "" }) {
                    DropdownMenuItem(text = { Text(tr("Uncategorized", "未分类")) }, onClick = { onCategory(null); menu = "" })
                    categories.forEach { category ->
                        DropdownMenuItem(
                            text = { Text(translatedCategoryName(category.name)) },
                            leadingIcon = { Text(categoryAvatar(category.icon), fontSize = 24.sp) },
                            onClick = { onCategory(category.id); menu = "" }
                        )
                    }
                }
            }
            Box(Modifier.weight(1f)) {
                OutlinedButton(
                    onClick = { menu = "currency" }, enabled = !locked,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(currency.flag, fontSize = 20.sp)
                        Text(currency.code, Modifier.weight(1f), maxLines = 1)
                        Icon(Icons.Outlined.ExpandMore, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                }
                DropdownMenu(expanded = menu == "currency", onDismissRequest = { menu = "" }) {
                    AppSettings.SUPPORTED_CURRENCIES.forEach { target ->
                        DropdownMenuItem(
                            text = { Text(target.flag + " " + target.code + " · " + target.symbol) },
                            onClick = {
                                val converted = draft.convertCurrency(target.code)
                                if (converted == null) appFeedback.error(tr("Exchange rate unavailable. Try again after rates refresh.", "汇率暂不可用，请等待汇率更新后重试。"))
                                if (converted != null) onChange(converted)
                                menu = ""
                            }
                        )
                    }
                }
            }
        }
        
        if (draft.detectedCurrency != null && draft.detectedCurrency != draft.currency) {
            Text(tr("Converted from", "原币种") + " · " + draft.detectedCurrency, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tr("Items", "商品明细") + " (" + draft.items.size + ")", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            TextButton(onClick = {
                expandedItem = draft.items.size
                onChange(draft.copy(items = draft.items + ReceiptLineItem("")))
            }, enabled = !locked) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(tr("Add", "添加"))
            }
        }
        if (draft.items.isEmpty()) {
            Text(tr("Item text was not readable. Add or correct items here.", "商品文字未能识别，可在这里添加或补全。"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            val numberWidth = if (draft.items.any { !it.itemCode.isNullOrBlank() }) 50.dp else 30.dp
            val quantityWidth = 36.dp
            val amountWidth = 68.dp
            val actionWidth = 40.dp
            val colors = MaterialTheme.colorScheme
            Surface(shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(tr("No.", "编号"), Modifier.width(numberWidth), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(tr("Qty", "数量"), Modifier.width(quantityWidth), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(tr("Item", "商品"), Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(tr("Line total", "小计"), Modifier.width(amountWidth), textAlign = TextAlign.End, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Box(Modifier.width(actionWidth))
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    draft.items.forEachIndexed { index, item ->
                        if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        val expanded = expandedItem == index
                        Row(
                            Modifier.fillMaxWidth()
                                .semantics {
                                    contentDescription = tr("Edit item", "编辑商品") + " " + (index + 1)
                                    selected = expanded
                                }
                                .background(if (expanded) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)
                                .clickable(enabled = !locked) { expandedItem = if (expanded) null else index }
                                .padding(horizontal = 12.dp).heightIn(min = 48.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                item.itemCode?.takeIf(String::isNotBlank) ?: (index + 1).toString(),
                                modifier = Modifier.width(numberWidth)
                                    .background(colors.primaryContainer, RoundedCornerShape(6.dp))
                                    .padding(horizontal = 3.dp, vertical = 2.dp),
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = colors.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                item.quantity.ifBlank { "?" }, Modifier.width(quantityWidth),
                                textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurface
                            )
                            Text(ReceiptParser.cleanItemName(item.name).ifBlank { tr("New item", "新商品") }, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
                            BasicText(receiptMoney(item.amount)?.receiptAmount() ?: item.amount, Modifier.width(amountWidth),
                                maxLines = 1, softWrap = false,
                                autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 14.sp),
                                style = MaterialTheme.typography.bodyMedium.copy(textAlign = TextAlign.End, color = colors.onSurface,
                                    fontFeatureSettings = "tnum", fontWeight = FontWeight.Medium))
                            if (expanded && !locked) {
                                IconButton(
                                    onClick = {
                                        expandedItem = null
                                        val remaining = draft.items.filterIndexed { position, _ -> position != index }
                                        onChange(draft.copy(items = remaining).onItemAmountsChanged())
                                    },
                                    modifier = Modifier.width(actionWidth)
                                ) {
                                    Icon(
                                        Icons.Outlined.DeleteOutline,
                                        contentDescription = tr("Remove item", "移除商品"),
                                        modifier = Modifier.size(19.dp),
                                        tint = colors.error
                                    )
                                }
                            } else {
                                Box(Modifier.width(actionWidth), contentAlignment = Alignment.Center) {
                                    Icon(
                                        if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                        if (expanded) {
                            ReceiptItemEditor(
                                item = item,
                                rowNumber = index + 1,
                                enabled = !locked,
                                onChange = { revised, recalculate -> onChange(draft.updateItem(index, revised, recalculate)) }
                            )
                        }
                    }
                }
            }
        }
        ReceiptTotalsEditor(draft, enabled = !locked, onChange = onChange)
        ReceiptAmountNotice(amounts,draft.currency)
        if (!splitOnly) {
        if(showPaymentCard)SplitPaymentCardPanel(userId,wallets,selectedWalletId,onWallet,locked,
            modifier=Modifier.fillMaxWidth(),tagPrefix="receipt-payment")
        val wallet = wallets.firstOrNull { it.id == selectedWalletId }
        val total = receiptMoney(draft.total)?.toDouble()
        if (wallet != null && total != null && AppSettings.hasExchangeRate(draft.currency) && AppSettings.hasExchangeRate(wallet.currency)) {
            val converted = AppSettings.convertFromBaseCurrency(AppSettings.convertToBaseCurrency(total, draft.currency), wallet.currency)
            Text(tr("Wallet charge", "钱包扣款") + " · " + AppSettings.formatAmountInCurrency(converted, wallet.currency), style = MaterialTheme.typography.bodySmall)
        }
        Button(
            onClick = {if(amounts.matched)onSave()}, enabled = !locked && wallet != null && amounts.matched,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = RoundedCornerShape(12.dp)
        ) {
            if (saving) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            else Text(tr("Save expense", "保存支出"))
        }
        }
        if (showActions) OutlinedButton(
            onClick = {if(amounts.matched)onSplit()}, enabled = !locked && amounts.matched,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = RoundedCornerShape(12.dp)
        ) { Text(if (splitOnly) tr("Use receipt", "使用这张收据") else tr("Split bill", "好友分账")) }
    }
}



@Composable
private fun ReceiptItemEditor(
    item: ReceiptLineItem,
    rowNumber: Int,
    enabled: Boolean,
    onChange: (ReceiptLineItem, Boolean) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val leftFieldWidth = 72.dp
    val unitPrice = item.unitPrice ?: receiptMoney(item.quantity)?.takeIf { it.signum() > 0 }?.let { quantity ->
        receiptMoney(item.amount)?.divide(quantity, 6, RoundingMode.HALF_UP)?.stripTrailingZeros()?.toPlainString()
    }.orEmpty()

    fun lineTotal(quantity: String, price: String): String? {
        val count = receiptMoney(quantity)?.takeIf { it.signum() > 0 } ?: return null
        return receiptMoney(price)?.multiply(count)?.receiptAmount()
    }

    Surface(
        modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
        shape = RoundedCornerShape(12.dp),
        color = colors.primary.copy(alpha = .10f).compositeOver(colors.surface),
        border = BorderStroke(1.dp, colors.primary.copy(alpha = .40f))
    ) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CompactReceiptField(
                    value = item.itemCode.orEmpty(),
                    label = tr("No.", "编号"),
                    onChange = { code -> onChange(item.copy(itemCode = code.ifBlank { null }), false) },
                    modifier = Modifier.width(leftFieldWidth),
                    placeholder = rowNumber.toString(),
                    enabled = enabled
                )
                CompactReceiptField(
                    value = item.name,
                    label = tr("Item", "商品"),
                    onChange = { name -> onChange(item.copy(name = name), false) },
                    modifier = Modifier.weight(1f),
                    enabled = enabled
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                CompactReceiptField(
                    value = item.quantity,
                    label = tr("Qty", "数量"),
                    onChange = { quantity ->
                        val total = lineTotal(quantity, unitPrice) ?: item.amount
                        onChange(item.copy(quantity = quantity, amount = total, unitPrice = unitPrice.ifBlank { null }),
                            total != item.amount)
                    },
                    modifier = Modifier.width(leftFieldWidth),
                    enabled = enabled,
                    decimal = true
                )
                CompactReceiptField(
                    value = unitPrice,
                    label = tr("Unit price", "单价"),
                    onChange = { price ->
                        val total = lineTotal(item.quantity, price).orEmpty()
                        onChange(item.copy(unitPrice = price, amount = total), total != item.amount)
                    },
                    modifier = Modifier.weight(1f),
                    enabled = enabled,
                    decimal = true,
                    trailingLabel = {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(tr("Total", "小计"), style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = colors.onSurfaceVariant)
                            BasicText(
                                receiptMoney(item.amount)?.receiptAmount() ?: item.amount.ifBlank { "—" },
                                modifier = Modifier.widthIn(max = 100.dp).testTag("receipt-line-total"),
                                maxLines = 1,
                                softWrap = false,
                                autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 10.sp),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = colors.onSurfaceVariant,
                                    fontFeatureSettings = "tnum"
                                )
                            )
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun CompactReceiptField(
    value: String,
    label: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    decimal: Boolean = false,
    placeholder: String? = null,
    emphasized: Boolean = false,
    trailingLabel: (@Composable () -> Unit)? = null
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val color = MaterialTheme.colorScheme
    val accent = color.primary
    val typography = MaterialTheme.typography
    val style = if (emphasized) typography.titleMedium.copy(fontWeight = FontWeight.SemiBold) else typography.bodyMedium
    val outline = if (focused) accent else color.outline
    val fieldColor = if (focused) accent.copy(alpha = .14f).compositeOver(color.surface) else color.surface
    BasicTextField(
        value = value,
        onValueChange = onChange,
        modifier = modifier.semantics { contentDescription = label },
        enabled = enabled,
        singleLine = true,
        interactionSource = interaction,
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Text),
        cursorBrush = SolidColor(accent),
        textStyle = style.copy(color = if (enabled) color.onSurface else color.onSurfaceVariant),
        decorationBox = { content ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        label,
                        modifier = Modifier.weight(1f),
                        style = typography.labelMedium,
                        fontWeight = if (emphasized) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (focused) accent else color.onSurface
                    )
                    trailingLabel?.invoke()
                }
                Box(
                    Modifier.fillMaxWidth().heightIn(min = 40.dp)
                        .background(fieldColor, RoundedCornerShape(8.dp))
                        .border(if (focused) 2.dp else 1.dp, outline, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (value.isEmpty() && placeholder != null) {
                        Text(placeholder, style = style, color = color.onSurfaceVariant)
                    }
                    content()
                }
            }
        }
    )
}

@androidx.compose.ui.tooling.preview.Preview(
    name = "Expanded item - dark", widthDp = 320, heightDp = 165,
    uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun ExpandedReceiptItemPreview() {
    com.example.myexpenseapp.ui.theme.MyExpenseAppTheme(darkTheme = true) {
        Surface {
            ReceiptItemEditor(
                item = ReceiptLineItem("LOTUSS ROS", "1", "1.79", itemCode = "A0955E"),
                rowNumber = 1, enabled = true, onChange = { _, _ -> }
            )
        }
    }
}

@androidx.compose.ui.tooling.preview.Preview(name = "Receipt review - dark", widthDp = 360, heightDp = 1360, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@androidx.compose.ui.tooling.preview.Preview(name = "Receipt review - light", widthDp = 360, heightDp = 1360)
@Composable
private fun CompactReceiptReviewPreview() {
    com.example.myexpenseapp.ui.theme.MyExpenseAppTheme {
        Surface {
            val parsed = ReceiptParser.parse(listOf(
                "BLACK HIDE\nQUEEN'S WHARF\nDate: 25/03/25 Time: 07:22 PM\n" +
                    "1 ENTREE PLATTER 39.0\n1 STRIPLOIN 300G 78.0\n1 EYE FILLET 270G 85.0\n" +
                    "1 RIB EYE 350G 96.0\n2 CHEDDAR MASH 21.0\n1 RED WINE 15.0\nSubtotal 334.0\nTOTAL 334.0"
            ))
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                ReceiptReviewForm(
                    draft = ReceiptDraft.from(parsed, "", emptyList()),
                    onChange = {},
                    categories = listOf(Category(id = 1, name = "Food & Dining", icon = "restaurant")),
                    selectedCategoryId = 1, onCategory = {},
                    wallets = listOf(Wallet(id = -1, userId = -1, name = "Maybank", balance = 860.50, color = "#7048E8")),
                    selectedWalletId = -1, onWallet = {}, userId = -1, savingsTotal = 0.0,
                    locked = false, saving = false, onSave = {}, onSplit = {}
                )
            }
        }
    }
}

@androidx.compose.ui.tooling.preview.Preview(name = "Invoice review - dark", widthDp = 360, heightDp = 1160, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@androidx.compose.ui.tooling.preview.Preview(name = "Invoice review - narrow", widthDp = 320, heightDp = 1160)
@Composable
private fun InvoiceReceiptReviewPreview() {
    com.example.myexpenseapp.ui.theme.MyExpenseAppTheme {
        Surface {
            val parsed = ReceiptParser.parse(listOf(
                "INVOICE\nDate: 2026-11-18\nPayment Status RM 249.00\nOrder Items:\n" +
                    "Crystal Lama (Qty:\n1) RM 199.00\nDelivery Fee RM 50.00\nTotal Amount RM 249.00"
            ))
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ReceiptReviewPhotoAction(enabled = true, onClick = {})
                ReceiptReviewForm(
                    draft = ReceiptDraft.from(parsed, "", emptyList()).copy(merchant = "Demo Store"),
                    onChange = {}, categories = emptyList(), selectedCategoryId = null, onCategory = {},
                    wallets = emptyList(), selectedWalletId = null, onWallet = {}, userId = -1, savingsTotal = 0.0,
                    locked = false, saving = false, onSave = {}, onSplit = {}
                )
            }
        }
    }
}

@Composable
private fun ReceiptTimestamp(
    value: String,
    time: Boolean,
    onChange: (String) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    error: Boolean = false
) {
    val context = LocalContext.current
    val updateValue by rememberUpdatedState(onChange)
    var pickerOpen by rememberSaveable { mutableStateOf(false) }
    val label = if (time) tr("Time", "时间") else tr("Date", "日期")
    val selectedDate = if (time) null else ReceiptParser.parseDate(value)
    val selectedTime = if (time) ReceiptParser.parseTime(value) else null
    val display = selectedDate?.format(receiptDateFormatter) ?: selectedTime?.format(DateTimeFormatter.ofPattern(tr("h:mm a","ah:mm"),AppSettings.locale))
    val placeholder = if (time) tr("Select time", "选择时间") else tr("Select date", "选择日期")

    Surface(
        onClick = { pickerOpen = true },
        enabled = enabled,
        modifier = modifier.testTag(if (time) "receipt-time-field" else "receipt-date-field").semantics {
            contentDescription = if (time) tr("Edit time", "修改时间") else tr("Edit date", "修改日期")
        },
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            Modifier.heightIn(min = 56.dp).padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    display ?: placeholder,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (error) MaterialTheme.colorScheme.error else if (display == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                )
            }
            if (time && enabled && value.isNotBlank()) {
                IconButton(onClick = { onChange("") }, modifier = Modifier.size(40.dp)) {
                    Icon(
                        Icons.Outlined.Close,
                        contentDescription = tr("Clear time", "清除时间"),
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Icon(
                    if (time) Icons.Outlined.AccessTime else Icons.Outlined.CalendarToday,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }

    if(pickerOpen && enabled) {
        if(time) {
            val initial=selectedTime ?: LocalTime.now()
            com.example.myexpenseapp.ui.components.MooOnTimePickerDialog(initial.hour,initial.minute,
                onDismiss={pickerOpen=false},onSelected={hour,minute->
                    updateValue(LocalTime.of(hour,minute).format(receiptTimeFormatter));pickerOpen=false
                })
        } else {
            val initial=selectedDate ?: LocalDate.now()
            com.example.myexpenseapp.ui.components.MooOnDatePickerDialog(initial.year,initial.monthValue-1,initial.dayOfMonth,
                onDismiss={pickerOpen=false},onSelected={year,month,day->
                    updateValue(LocalDate.of(year,month+1,day).format(receiptDateFormatter));pickerOpen=false
                })
        }
    }
}

@Composable
private fun ReceiptAdjustmentField(
    label: String,
    value: String,
    unit: ReceiptAdjustmentUnit,
    enabled: Boolean,
    onRemove: (() -> Unit)? = null,
    onChange: (String, ReceiptAdjustmentUnit) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
        CompactReceiptField(
            value = value,
            label = label,
            onChange = { onChange(it, unit) },
            modifier = Modifier.weight(1f),
            enabled = enabled,
            decimal = true
        )
        OutlinedButton(
            onClick = { onChange(value, if (unit == ReceiptAdjustmentUnit.PERCENT) ReceiptAdjustmentUnit.AMOUNT else ReceiptAdjustmentUnit.PERCENT) },
            enabled = enabled,
            modifier = Modifier.widthIn(min = 72.dp),
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.onSurfaceVariant),
            border = BorderStroke(1.dp, if (enabled) colors.outline else colors.outlineVariant),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Text(
                if (unit == ReceiptAdjustmentUnit.PERCENT) "%" else tr("Amount", "金额"),
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1
            )
        }
        if (onRemove != null) {
            IconButton(onClick = onRemove, enabled = enabled, modifier = Modifier.size(48.dp)) {
                Icon(
                    Icons.Outlined.Close,
                    contentDescription = tr("Remove adjustment", "移除费用调整"),
                    modifier = Modifier.size(18.dp),
                    tint = if (enabled) colors.onSurfaceVariant else colors.onSurface.copy(alpha = .38f)
                )
            }
        }
    }
}

private enum class ReceiptAdjustmentKind {
    TAX, FEE, DISCOUNT;

    /** Get the label shown for this option. */
    @Composable
    fun label(): String = when (this) {
        TAX -> tr("Tax / SST", "税费 / SST")
        FEE -> tr("Other fee", "其他费用")
        DISCOUNT -> tr("Discount", "折扣")
    }
}

@Composable
private fun ReceiptTotalsEditor(
    draft: ReceiptDraft,
    enabled: Boolean,
    onChange: (ReceiptDraft) -> Unit
) {
    var addMenu by remember { mutableStateOf(false) }
    var adjustment by rememberSaveable { mutableStateOf<ReceiptAdjustmentKind?>(null) }
    var editingTax by rememberSaveable { mutableStateOf(false) }
    var editingDiscount by rememberSaveable { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.surfaceVariant,
        border = BorderStroke(1.dp, colors.outline)
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CompactReceiptField(
                value = draft.subtotal,
                label = tr("Items subtotal", "商品小计"),
                onChange = { onChange(draft.copy(subtotal = it).recalculate()) },
                enabled = enabled, decimal = true
            )
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(tr("Fees", "费用调整"), style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
                Box {
                    TextButton(
                        onClick = { addMenu = true },
                        enabled = enabled,
                        colors = ButtonDefaults.textButtonColors(contentColor = colors.onSurfaceVariant)
                    ) {
                        Icon(Icons.Outlined.Add, null, Modifier.size(16.dp))
                        Text(
                            tr("Add adjustment", "添加费用调整"),
                            modifier = Modifier.padding(start = 4.dp),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    DropdownMenu(expanded = addMenu, onDismissRequest = { addMenu = false }) {
                        ReceiptAdjustmentKind.entries.forEach { kind ->
                            val available = when (kind) {
                                ReceiptAdjustmentKind.TAX -> draft.tax.isBlank() && !editingTax
                                ReceiptAdjustmentKind.FEE -> true
                                ReceiptAdjustmentKind.DISCOUNT -> draft.discount.isBlank() && !editingDiscount
                            }
                            DropdownMenuItem(
                                text = { Text(kind.label()) },
                                enabled = available,
                                onClick = { adjustment = kind; addMenu = false }
                            )
                        }
                    }
                }
            }
            draft.charges.forEachIndexed { index, fee ->
                ReceiptAdjustmentField(
                    label = "+ " + fee.name,
                    value = fee.amount,
                    unit = fee.unit,
                    enabled = enabled,
                    onRemove = {
                        onChange(draft.copy(charges = draft.charges.filterIndexed { position, _ -> position != index }).recalculate())
                    }
                ) { value, unit ->
                    val charges = draft.charges.mapIndexed { position, old ->
                        if (position == index) old.copy(amount = value, unit = unit) else old
                    }
                    onChange(draft.copy(charges = charges).recalculate())
                }
            }
            if (draft.tax.isNotBlank() || editingTax) {
                ReceiptAdjustmentField(
                    label = tr("+ Tax / SST", "+ 税费 / SST"),
                    value = draft.tax,
                    unit = draft.taxUnit,
                    enabled = enabled,
                    onRemove = {
                        editingTax = false
                        onChange(draft.copy(tax = "", taxRate = null).recalculate())
                    }
                ) { value, unit ->
                    editingTax = true
                    onChange(draft.copy(tax = value, taxUnit = unit).recalculate())
                }
                if (draft.taxUnit == ReceiptAdjustmentUnit.AMOUNT) draft.taxRate?.let { rate ->
                    Text(tr("Printed tax rate", "小票所示税率") + " · " + rate + "%",
                        style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                }
            }
            if (draft.discount.isNotBlank() || editingDiscount) {
                ReceiptAdjustmentField(
                    label = tr("− Discount", "− 折扣"),
                    value = draft.discount,
                    unit = draft.discountUnit,
                    enabled = enabled,
                    onRemove = {
                        editingDiscount = false
                        onChange(draft.copy(discount = "").recalculate())
                    }
                ) { value, unit ->
                    editingDiscount = true
                    onChange(draft.copy(discount = value, discountUnit = unit).recalculate())
                }
            }
            HorizontalDivider(color = colors.outline)
            CompactReceiptField(
                value = draft.total,
                label = tr("Total paid", "支付总额"),
                onChange = { onChange(draft.copy(total = it, totalFromItems = false)) },
                enabled = enabled, decimal = true, emphasized = true
            )
            if (draft.totalFromItems) {
                Text(tr("Calculated from item amounts", "按商品金额合计"),
                    style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            }
        }
    }
    adjustment?.let { kind ->
        AddReceiptAdjustmentDialog(
            kind = kind,
            onDismiss = { adjustment = null },
            onAdd = { name, amount, unit ->
                val updated = when (kind) {
                    ReceiptAdjustmentKind.TAX -> draft.copy(tax = amount, taxUnit = unit, taxRate = null)
                    ReceiptAdjustmentKind.FEE -> draft.copy(charges = draft.charges + ReceiptCharge(name, amount, unit))
                    ReceiptAdjustmentKind.DISCOUNT -> draft.copy(discount = amount, discountUnit = unit)
                }
                onChange(updated.recalculate())
                adjustment = null
            }
        )
    }
}

@Composable
private fun AddReceiptAdjustmentDialog(
    kind: ReceiptAdjustmentKind,
    onDismiss: () -> Unit,
    onAdd: (String, String, ReceiptAdjustmentUnit) -> Unit
) {
    var name by rememberSaveable { mutableStateOf("") }
    var amount by rememberSaveable { mutableStateOf("") }
    var unit by rememberSaveable { mutableStateOf(ReceiptAdjustmentUnit.AMOUNT) }
    val isFee = kind == ReceiptAdjustmentKind.FEE
    val value = receiptMoney(amount)
    val appFeedback = rememberAppFeedback()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(kind.label()) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (isFee) {
                    ReceiptField(name, { name = it }, tr("Fee name", "费用名称"))
                }
                ReceiptAdjustmentField(
                    label = tr("Value", "数值"), value = amount, unit = unit, enabled = true
                ) { nextAmount, nextUnit ->
                    amount = nextAmount
                    unit = nextUnit
                }
            }
        },
        confirmButton = {
            com.example.myexpenseapp.ui.components.Button(
                onClick = {
                    when {
                        value == null -> appFeedback.error(tr("Enter a valid amount.", "请输入有效金额。"))
                        isFee && name.isBlank() -> appFeedback.error(tr("Enter a fee name.", "请输入费用名称。"))
                        !isFee && value.signum() < 0 -> appFeedback.error(tr("Amount cannot be negative.", "金额不能小于零。"))
                        unit == ReceiptAdjustmentUnit.PERCENT && value > BigDecimal("100") -> appFeedback.error(tr("Percentage cannot exceed 100%.", "百分比不能超过 100%。"))
                        else -> {
                            onAdd(name.trim(), amount.trim(), unit)
                            appFeedback.success(tr("Adjustment added", "调整项已添加"))
                        }
                    }
                }
            ) { Text(tr("Add", "添加")) }
        },
        dismissButton = { com.example.myexpenseapp.ui.components.OutlinedButton(onClick = onDismiss) { Text(tr("Cancel", "取消")) } }
    )
}

@androidx.compose.ui.tooling.preview.Preview(
    name = "Receipt totals - dark", widthDp = 320, heightDp = 365,
    uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES
)
@androidx.compose.ui.tooling.preview.Preview(name = "Receipt totals - light", widthDp = 320, heightDp = 365)
@Composable
private fun ReceiptTotalsPreview() {
    com.example.myexpenseapp.ui.theme.MyExpenseAppTheme {
        Surface {
            Box(Modifier.padding(12.dp)) {
                ReceiptTotalsEditor(
                    draft = ReceiptDraft(
                        subtotal = "865.00", total = "916.88", tax = "51.90",
                        charges = listOf(ReceiptCharge("Rounding", "-0.02"))
                    ),
                    enabled = true, onChange = {}
                )
            }
        }
    }
}
