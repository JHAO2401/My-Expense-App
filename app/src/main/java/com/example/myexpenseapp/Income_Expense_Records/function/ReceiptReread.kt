package com.example.myexpenseapp.ui.screens

import com.example.myexpenseapp.data.entity.ReceiptLineItem
import com.example.myexpenseapp.data.entity.ReceiptParser
import com.example.myexpenseapp.data.entity.RecognizedReceipt
import com.example.myexpenseapp.data.entity.receiptAmount
import com.example.myexpenseapp.data.entity.receiptMoney
import java.math.BigDecimal
import kotlinx.coroutines.CancellationException

private val receiptItemTolerance = BigDecimal("0.05")

/** Check whether the receipt items need another reading. */
internal fun ReceiptDraft.needsItemReread(): Boolean {
    val expected = receiptMoney(subtotal)?.takeIf { it.signum() > 0 } ?: return false
    val itemSum = items.filterNot { ReceiptParser.isSummaryItemName(it.name) }
        .sumOf { receiptMoney(it.amount) ?: BigDecimal.ZERO }
    return (expected - itemSum).abs() > receiptItemTolerance
}

/** Uses the existing OCR subtotal as an independent check on the re-read rows. */
internal fun ReceiptDraft.withReconciledItems(rows: List<ReceiptLineItem>): ReceiptDraft? {
    val expected = receiptMoney(subtotal)?.takeIf { it.signum() >= 0 } ?: return null
    val previousItems = items.filterNot { ReceiptParser.isSummaryItemName(it.name) }
    if (rows.isEmpty() || rows == items || rows.size < previousItems.size) return null

    val actual = rows.sumOf { row ->
        if (receiptMoney(row.quantity)?.signum() != 1 || row.name.isBlank() || ReceiptParser.isSummaryItemName(row.name)) return null
        receiptMoney(row.amount)?.takeIf { it.signum() >= 0 } ?: return null
    }
    val oldSum = previousItems.sumOf { receiptMoney(it.amount) ?: BigDecimal.ZERO }
    val previouslyBalanced = previousItems.isNotEmpty() && (expected - oldSum).abs() <= receiptItemTolerance
    if (previouslyBalanced && rows.size == previousItems.size) {
        val withCodes = previousItems.zip(rows) { previous, observed ->
            previous.copy(itemCode = observed.itemCode).takeIf {
                previous.itemCode.isNullOrBlank() && observed.itemCode != null && it == observed
            } ?: previous
        }
        return if (withCodes == previousItems) null else copy(items = withCodes)
    }

    val addedFees = charges.sumOf { adjustment(it.amount, it.unit, actual) }
    val afterDiscount = actual - adjustment(discount, discountUnit, actual)
    val itemSubtotal = when {
        (expected - actual).abs() <= receiptItemTolerance -> subtotal
        listOf(actual + addedFees, afterDiscount, afterDiscount + addedFees).any {
            (expected - it).abs() <= receiptItemTolerance
        } -> actual.receiptAmount()
        else -> return null
    }
    return copy(items = rows, subtotal = itemSubtotal, currencyBasis = null).withItemTotalFallback()
}

/** Apply another OCR reading to the receipt draft. */
internal fun ReceiptDraft.withOcrReread(
    reading: RecognizedReceipt,
    priorReadings: List<RecognizedReceipt>,
    allowPartial: Boolean,
    manualReview: Boolean = false
): ReceiptDraft? {
    if (detectedCurrency != null && reading.currency != null && detectedCurrency != reading.currency) return null
    val rows = reading.items
    val oldRows = items.filterNot { ReceiptParser.isSummaryItemName(it.name) }
    if (rows.isEmpty() || rows.size < oldRows.size) return null
    val amounts = rows.map { row ->
        if (row.name.isBlank() || ReceiptParser.isSummaryItemName(row.name) || receiptMoney(row.quantity)?.signum() != 1) return null
        receiptMoney(row.amount)?.takeIf { it.signum() >= 0 } ?: return null
    }
    val sum = amounts.fold(BigDecimal.ZERO, BigDecimal::add)
    if (sum.signum() <= 0) return null

    val expected = receiptMoney(subtotal)
    if (expected == null && (reading.subtotal != null || reading.total != null)) {
        val newSummary = ReceiptDraft.from(reading, "", emptyList())
        val proposed = copy(
            subtotal = newSummary.subtotal,
            tax = tax.ifBlank { newSummary.tax },
            taxUnit = if (tax.isBlank()) newSummary.taxUnit else taxUnit,
            taxRate = taxRate ?: newSummary.taxRate,
            discount = discount.ifBlank { newSummary.discount },
            discountUnit = if (discount.isBlank()) newSummary.discountUnit else discountUnit,
            charges = charges.ifEmpty { newSummary.charges },
            total = reading.total?.takeIf { total.isBlank() || totalFromItems } ?: total,
            totalFromItems = totalFromItems && reading.total == null,
            currencyBasis = null
        )
        val basis = if (rows == items) proposed.copy(items = emptyList()) else proposed
        basis.withReconciledItems(rows)?.let { return it }
    }
    withReconciledItems(rows)?.let { return it }
    if (rows == items && !manualReview) return null

    val confirmed = priorReadings.any { other ->
        (other.currency == null || reading.currency == null || other.currency == reading.currency) &&
            other.items.size == rows.size &&
            rows.zip(other.items).all { (row, observed) ->
                row.name.equals(observed.name, ignoreCase = true) &&
                    receiptMoney(row.amount) == receiptMoney(observed.amount) &&
                    receiptMoney(row.quantity) == receiptMoney(observed.quantity)
            }
    }
    if (rows == items) return takeIf { confirmed }

    val sameLineAmounts = oldRows.size == rows.size && oldRows.zip(amounts).all { (row, amount) ->
        receiptMoney(row.amount)?.compareTo(amount) == 0
    }
    if (expected != null && sameLineAmounts && (confirmed || manualReview) &&
        (expected - sum).abs() <= receiptItemTolerance
    ) {
        return copy(items = rows).withItemTotalFallback()
    }

    if (expected != null && sum >= expected) return null
    if (!confirmed) {
        if (!allowPartial || expected == null || rows.size <= oldRows.size) return null
    } else {
        // Match each positive-price item at most once, including repeated purchases.
        val unmatched = rows.toMutableList()
        for (old in oldRows.filter { receiptMoney(it.amount)?.signum() == 1 }) {
            val match = unmatched.indexOfFirst { row ->
                row.name.equals(old.name, ignoreCase = true) && receiptMoney(row.amount) == receiptMoney(old.amount)
            }
            if (match < 0) return null
            unmatched.removeAt(match)
        }
    }
    return copy(items = rows, currencyBasis = null).withItemTotalFallback()
}

/** Merge suggested item corrections into the receipt draft. */
internal fun ReceiptDraft.mergeRereadProposal(
    original: ReceiptDraft,
    corrected: ReceiptDraft,
    itemsWereRead: Boolean = false
): ReceiptDraft? {
    val shownOriginal = original.convertCurrency(currency) ?: return null
    val shownCorrection = corrected.convertCurrency(currency) ?: return null
    val updated = updateSuggestions(original, corrected)
    if (updated.items == shownCorrection.items || (!itemsWereRead && shownOriginal.items == shownCorrection.items)) {
        return updated
    }
    val updatedItems = updated.copy(items = shownCorrection.items, currencyBasis = null)
    return if (updatedItems.totalFromItems) updatedItems.withItemTotalFallback() else updatedItems
}

/** Read the receipt items again from the photos. */
internal suspend fun ReceiptDraft.rereadItemsWithOcr(
    pages: List<ReceiptScanPage>,
    allowPartial: Boolean = false,
    manualReview: Boolean = false
): ReceiptDraft? {
    val original = pages.map { page -> ReceiptScanPage(page.originalFile?.takeIf { it.isFile } ?: page.file) }
    val sources = listOf(pages, original).distinctBy { source -> source.map { it.file } }
    val readings = mutableListOf<RecognizedReceipt>()
    var best: ReceiptDraft? = null
    var confirmedExistingItems = false

    for (pass in listOf(ReceiptOcrPass.CLEANED, ReceiptOcrPass.DETAIL, ReceiptOcrPass.MAGNIFIED)) {
        for (source in sources) {
            val result = try {
                recognizeReceiptPages(source, pass)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                continue
            }
            val reading = ReceiptParser.parse(result.map { it.text })
            val update = withOcrReread(reading, readings, allowPartial, manualReview)
            readings += reading
            if (update == null) continue
            if (update == this) {
                confirmedExistingItems = true
                continue
            }
            if (!update.needsItemReread() && update.subtotal.isNotBlank()) return update
            if (best == null || update.items.size > best.items.size) best = update
        }
    }
    val expected = receiptMoney(subtotal)
    if (expected != null) {
        for (source in sources) {
            val singlePage = source.singleOrNull() ?: continue
            val rows = try {
                rereadReceiptColumns(singlePage, expected)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
            rows?.let { withReconciledItems(it) }?.let { return it }
        }
    }
    return best ?: takeIf { confirmedExistingItems }
}
