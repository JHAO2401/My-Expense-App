package com.example.myexpenseapp.data.entity

import java.math.BigDecimal
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** A recognized text line or word in image coordinates, with its actual rotated text height. */
internal data class ReceiptTextFragment(
    val text: String,
    val x: Double,
    val y: Double,
    val width: Double,
    val height: Double,
    val angle: Double
)

internal data class ReceiptOcrLayout(
    val text: String,
    val merchantHints: List<String>,
    val missingQuantities: List<ReceiptTextFragment> = emptyList()
)

private data class PositionedReceiptText(val fragment: ReceiptTextFragment, val x: Double, val y: Double) {
    val text get() = fragment.text.trim()
    val height get() = fragment.height
    val left get() = x - fragment.width / 2
    val right get() = x + fragment.width / 2
}

private data class PricedReceiptRow(val price: PositionedReceiptText, val words: MutableList<PositionedReceiptText>)
private data class PriceAlignedReceipt(val text: String, val missingQuantities: List<ReceiptTextFragment>)

private val priceCell = Regex("""[-+−]?\s*\p{Sc}?\s*(?:\d{1,3}(?:[.,]\d{3})+|\d+)[.,]\s*\d{1,2}[-−]?""")
private val openDecimalCell = Regex("""[-+−]?\d[\d.,]*[.,]""")
private val decimalTail = Regex("""\d{1,2}""")
private val quantityCell = Regex("""\d{1,3}(?:[.,]\d{1,3})?""")
private val subtotalTolerance = BigDecimal("0.05")

/** Locates receipt prices with word bounds before associating fields in their printed rows. */
internal fun receiptOcrLayout(
    fragments: List<ReceiptTextFragment>,
    words: List<ReceiptTextFragment> = fragments
): ReceiptOcrLayout {
    if (fragments.isEmpty()) return ReceiptOcrLayout("", emptyList())
    val angles = fragments.filter {
        it.text.count(Char::isLetter) >= 4 && it.width > it.height * 2 && abs(it.angle) < Math.PI / 6
    }.map { it.angle }.sorted()
    val angle = angles.getOrNull(angles.size / 2) ?: 0.0
    val cosine = cos(angle)
    val sine = sin(angle)
    fun position(fragment: ReceiptTextFragment) = PositionedReceiptText(
        fragment, fragment.x * cosine + fragment.y * sine, fragment.y * cosine - fragment.x * sine
    )

    val rows = groupReceiptLines(fragments.map(::position))
    val header = rows.take(20).takeWhile { ReceiptParser.parseDate(receiptRowText(it)) == null }
        .filter { ReceiptParser.isMerchant(receiptRowText(it)) }
    val headingHeight = header.maxOfOrNull { row -> row.maxOf { it.height } } ?: 0.0
    val merchantHints = header.filter { row -> row.maxOf { it.height } >= headingHeight * 0.65 }.map(::receiptRowText)

    val fallback = rows.joinToString("\n", transform = ::receiptRowText)
    val priced = priceAlignedReceiptText(words.map(::position), rows)
    if (priced == null || !preservesReceiptEvidence(priced.text, fallback)) return ReceiptOcrLayout(fallback, merchantHints)
    val spots = priced.missingQuantities.map { spot ->
        spot.copy(x = spot.x * cosine - spot.y * sine, y = spot.x * sine + spot.y * cosine, angle = angle)
    }
    return ReceiptOcrLayout(priced.text, merchantHints, spots)
}

private fun groupReceiptLines(parts: List<PositionedReceiptText>): List<List<PositionedReceiptText>> {
    val rows = mutableListOf<MutableList<PositionedReceiptText>>()
    for (part in parts.sortedBy { it.y }) {
        val row = rows.asReversed().take(4).filter { row ->
            abs(row.map { it.y }.average() - part.y) < minOf(row.minOf { it.height }, part.height) * .65
        }.minByOrNull { row -> abs(row.map { it.y }.average() - part.y) }
        if (row == null) rows += mutableListOf(part) else row += part
    }
    return rows.sortedBy { row -> row.map { it.y }.average() }
}

private fun receiptRowText(row: List<PositionedReceiptText>): String =
    row.sortedBy { it.x }.joinToString(" ") { it.text }

private fun joinSplitPrices(parts: List<PositionedReceiptText>): List<PositionedReceiptText> {
    val used = mutableSetOf<PositionedReceiptText>()
    val joined = mutableListOf<PositionedReceiptText>()
    val tails = parts.filter { decimalTail.matches(it.text) }
    for (start in parts.filter { openDecimalCell.matches(ReceiptParser.cleanItemName(it.text)) }) {
        val tail = tails.filter {
            it !in used && it.left - start.right in -start.height * .15..start.height &&
                abs(it.y - start.y) <= minOf(it.height, start.height) * .55
        }.minByOrNull { it.left } ?: continue
        used += start
        used += tail
        joined += start.copy(
            fragment = start.fragment.copy(text = start.text + tail.text, width = tail.right - start.left),
            x = (start.left + tail.right) / 2,
            y = (start.y + tail.y) / 2
        )
    }
    return if (joined.isEmpty()) parts else parts.filterNot { it in used } + joined
}

private fun priceAlignedReceiptText(
    fragments: List<PositionedReceiptText>,
    fallbackRows: List<List<PositionedReceiptText>>
): PriceAlignedReceipt? {
    val parts = joinSplitPrices(fragments)
    val prices = parts.filter { priceCell.matches(ReceiptParser.cleanItemName(it.text)) }
    if (prices.size < 2) return null
    val medianHeight = prices.map { it.height }.sorted()[prices.size / 2]
    val columns = mutableListOf<MutableList<PositionedReceiptText>>()
    for (price in prices.sortedBy { it.right }) {
        val column = columns.lastOrNull()
        if (column != null && price.right - column.first().right <= medianHeight) column += price
        else columns += mutableListOf(price)
    }
    val strongest = columns.maxOf { it.size }
    val priceColumn = columns.lastOrNull { it.size >= maxOf(2, (strongest * .7).toInt()) } ?: return null
    val anchors = priceColumn.sortedBy { it.y }
    // A single row must have one line-total anchor, even if a nearby column has a similar amount.
    if (anchors.zipWithNext().any { (a, b) -> b.y - a.y < minOf(a.height, b.height) * .65 }) return null
    val anchorSet = anchors.toSet()
    val pricedRows = anchors.map { PricedReceiptRow(it, mutableListOf()) }
    val remaining = mutableListOf<PositionedReceiptText>()
    for (part in parts) {
        if (part in anchorSet) continue
        val nearest = pricedRows.minBy { abs(it.price.y - part.y) }
        val price = nearest.price
        val trailingMinus = part.text in setOf("-", "−") && part.left >= price.left &&
            part.left - price.right <= price.height
        if ((part.left < price.left || trailingMinus) && abs(price.y - part.y) <= maxOf(price.height, part.height) * .8) {
            nearest.words += part
        } else {
            remaining += part
        }
    }

    fun hasTrailingMinus(row: PricedReceiptRow) = row.words.any { part ->
        part.left >= row.price.left && part.text in setOf("-", "−")
    }
    fun hasItemDescription(row: PricedReceiptRow): Boolean =
        row.price.text.none { it == '-' || it == '−' } &&
            !hasTrailingMinus(row) && ReceiptParser.canLookForQuantity(receiptRowText(row.words))

    val itemRows = pricedRows.filter(::hasItemDescription)
    val firstItem = itemRows.firstOrNull() ?: return null
    val lastItem = itemRows.last()
    val itemTop = minOf(firstItem.price.y, firstItem.words.minOf { it.y }) - medianHeight * .4
    val itemBottom = maxOf(lastItem.price.y, lastItem.words.maxOf { it.y }) + medianHeight * .4

    fun leadingQuantity(row: PricedReceiptRow): PositionedReceiptText? {
        val ordered = row.words.sortedBy { it.x }.dropWhile { ReceiptParser.isPrintedItemCode(it.text) }
        val first = ordered.getOrNull(0) ?: return null
        val next = ordered.getOrNull(1) ?: return null
        return first.takeIf { quantityCell.matches(first.text) && ordered.drop(1).any { it.text.any(Char::isLetter) } &&
            next.left - first.right >= first.height * .55 }
    }

    val quantities = itemRows.mapNotNull { row -> leadingQuantity(row)?.let { row.price to it } }
    val edges = quantities.map { (_, quantity) -> quantity.right }.sorted()
    val quantityEdge = edges.getOrNull(edges.size / 2)
    val aligned = quantities.filter { (_, quantity) -> quantityEdge != null && abs(quantity.right - quantityEdge) <= medianHeight }
    val hasQuantityColumn = aligned.size >= 2
    val typicalWidth = aligned.map { (_, qty) -> qty.fragment.width }.sorted().let { it.getOrElse(it.size / 2) { 0.0 } }
    val typicalHeight = aligned.map { (_, qty) -> qty.height }.sorted().let { it.getOrElse(it.size / 2) { 0.0 } }
    val typicalOffset = aligned.map { (price, qty) -> qty.y - price.y }.sorted().let { it.getOrElse(it.size / 2) { 0.0 } }
    // Require a repeated quantity column before treating an empty cell as unreadable.
    val canLocateMissing = aligned.size >= 3 && aligned.size * 2 >= itemRows.size
    val missing = mutableListOf<ReceiptTextFragment>()

    val assembled = pricedRows.filter { it.price.y in itemTop..itemBottom }.map { row ->
        val price = row.price
        val quantity = leadingQuantity(row)?.takeIf {
            hasQuantityColumn && quantityEdge != null && abs(it.right - quantityEdge) <= medianHeight
        }
        val description = receiptRowText(row.words.filter { it != quantity && it.left < price.left })
        val amount = if (hasTrailingMinus(row) && price.text.none { it == '-' || it == '−' }) price.text + "-" else price.text
        val quantityText = when {
            quantity != null -> quantity.text.replace(',', '.')
            canLocateMissing && quantityEdge != null &&
                hasItemDescription(row) -> {
                missing += ReceiptTextFragment(
                    "", quantityEdge - typicalWidth / 2, price.y + typicalOffset, typicalWidth, typicalHeight, 0.0
                )
                "?"
            }
            else -> null
        }
        val body = if (quantityText != null) "$description (Qty: $quantityText)" else description
        price.y to listOf(body, amount).filter(String::isNotBlank).joinToString(" ")
    }
    val inside = groupReceiptLines(remaining.filter { it.y in itemTop..itemBottom })
        .map { row -> row.map { it.y }.average() to receiptRowText(row) }
    val outside = fallbackRows.map { row -> row.map { it.y }.average() to receiptRowText(row) }
        .filter { it.first !in itemTop..itemBottom }
    val text = (assembled + inside + outside).sortedBy { it.first }.joinToString("\n") { it.second }
    return PriceAlignedReceipt(text, missing)
}

private fun preservesReceiptEvidence(candidate: String, fallback: String): Boolean {
    val positioned = ReceiptParser.parse(listOf(candidate))
    val previous = ReceiptParser.parse(listOf(fallback))
    if (positioned.items.isEmpty() || positioned.items.size < previous.items.size) return false
    if (previous.total != null && positioned.total != previous.total) return false
    if (previous.subtotal != null && positioned.subtotal != previous.subtotal) return false
    if (previous.date != null && positioned.date != previous.date) return false
    if (previous.time != null && positioned.time != previous.time) return false
    val subtotal = receiptMoney(positioned.subtotal ?: return true) ?: return true
    fun difference(receipt: RecognizedReceipt): BigDecimal {
        val items = receipt.items.sumOf { receiptMoney(it.amount) ?: BigDecimal.ZERO }
        val discount = if (receipt.discountUnit == ReceiptAdjustmentUnit.AMOUNT) {
            receiptMoney(receipt.discount.orEmpty()) ?: BigDecimal.ZERO
        } else BigDecimal.ZERO
        return minOf((items - subtotal).abs(), (items - discount - subtotal).abs())
    }
    return difference(positioned) <= difference(previous) + subtotalTolerance
}
