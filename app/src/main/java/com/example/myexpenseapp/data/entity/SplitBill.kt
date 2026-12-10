package com.example.myexpenseapp.data.entity

import java.math.BigDecimal
import java.math.RoundingMode
import java.util.UUID
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement

@Serializable
internal data class SplitPerson(
    val id: String,
    val name: String,
    val userId: Long? = null,
    val animal: String? = null
)

@Serializable
internal data class ItemPortion(
    val id: String = UUID.randomUUID().toString(),
    val itemIndex: Int,
    val quantity: String,
    val people: List<String>
)

@Serializable
internal data class SplitGroupCardRecord(val groupId: Long,val userId: Long,val cardName: String,
    val color: String,val baseCents: Long,val confirmedAt: Long)

@Serializable
internal data class SplitBillDocument(
    val id: String = UUID.randomUUID().toString(),
    val receipt: SavedReceipt,
    val people: List<SplitPerson>,
    val portions: List<ItemPortion> = emptyList(),
    val groupId: Long? = null,
    val exchangeRate: String = "1",
    val paidPeople: List<String> = emptyList(),
    val groupCardPayments: Map<String,SplitGroupCardRecord> = emptyMap(),
    val allocationMode: SplitAllocationMode = SplitAllocationMode.DEFAULT,
    val percentages: Map<String,Int> = emptyMap(),
    val coveredBy: Map<String, String> = emptyMap()
) {
    fun payableShares(personId: String, totals: List<PersonSplitTotal> = totals()): List<PersonSplitTotal> =
        totals.filter { (coveredBy[it.person.id] ?: it.person.id) == personId }

    fun needsPaymentCard(personId: String, totals: List<PersonSplitTotal>? = null): Boolean =
        coveredBy.isEmpty() || payableShares(personId, totals ?: totals()).any { it.baseCents > 0 }
    fun allocated(index: Int): BigDecimal =
        if (allocationMode != SplitAllocationMode.DEFAULT) {
            val fraction=if(allocationMode==SplitAllocationMode.EQUAL)BigDecimal.ONE
                else BigDecimal.valueOf(percentageTotal().coerceIn(0,10000),4)
            (splitDecimal(receipt.items[index].quantity) ?: BigDecimal.ZERO).multiply(fraction)
        } else portions.filter { it.itemIndex == index }.sumOf { splitDecimal(it.quantity) ?: BigDecimal.ZERO }

    fun remaining(index: Int): BigDecimal =
        (splitDecimal(receipt.items[index].quantity) ?: BigDecimal.ZERO) - allocated(index)

    fun itemComplete(index: Int): Boolean =
        splitDecimal(receipt.items[index].quantity)?.signum() == 1 && remaining(index).signum() == 0

    fun addPortion(index: Int, quantity: String, recipients: List<String>): SplitBillDocument {
        require(allocationMode==SplitAllocationMode.DEFAULT) {"Items are read-only in this mode."}
        require(index in receipt.items.indices) { "Choose a receipt item." }
        val amount = splitDecimal(quantity)
        require(amount != null && amount.signum() > 0) { "Enter a positive quantity." }
        require(amount <= remaining(index)) { "This quantity is greater than the amount left." }
        val selected = recipients.distinct()
        require(selected.isNotEmpty() && selected.all { key -> people.any { it.id == key } }) { "Choose at least one person." }
        return copy(portions = portions + ItemPortion(itemIndex = index, quantity = amount.stripTrailingZeros().toPlainString(), people = selected))
    }

    fun assignedTo(index: Int, personId: String): BigDecimal = portions
        .filter { it.itemIndex == index && it.people == listOf(personId) }
        .sumOf { splitDecimal(it.quantity) ?: BigDecimal.ZERO }

    fun assignUnit(index: Int, personId: String): SplitBillDocument {
        require(allocationMode==SplitAllocationMode.DEFAULT) {"Items are read-only in this mode."}
        require(index in receipt.items.indices && people.any { it.id == personId }) { "Choose a person and receipt item." }
        val quantity = remaining(index).min(BigDecimal.ONE)
        require(quantity.signum() > 0) { "This item is fully assigned." }
        val existing = portions.firstOrNull { it.itemIndex == index && it.people == listOf(personId) }
        return if (existing == null) addPortion(index, quantity.toPlainString(), listOf(personId)).copy(paidPeople = emptyList())
        else copy(portions = portions.map { if (it.id == existing.id) it.copy(
            quantity = ((splitDecimal(it.quantity) ?: BigDecimal.ZERO) + quantity).stripTrailingZeros().toPlainString()) else it },
            paidPeople = emptyList())
    }

    fun undoUnit(index: Int, activePersonId: String): SplitBillDocument {
        require(allocationMode==SplitAllocationMode.DEFAULT) {"Items are read-only in this mode."}
        val portion = portions.lastOrNull { it.itemIndex == index && it.people == listOf(activePersonId) }
            ?: throw IllegalArgumentException("This person has no assignment to undo.")
        val quantity = splitDecimal(portion.quantity) ?: BigDecimal.ZERO
        val left = quantity - quantity.min(BigDecimal.ONE)
        return copy(portions = if (left.signum() == 0) portions.filterNot { it.id == portion.id }
            else portions.map { if (it.id == portion.id) it.copy(quantity = left.stripTrailingZeros().toPlainString()) else it },
            paidPeople = emptyList())
    }

    fun removePerson(personId: String): SplitBillDocument {
        require(groupId == null) { "Group members are managed in the group." }
        require(people.none { it.id == personId && it.userId == receipt.userId }) { "You must stay on your own bill." }
        return copy(
            people = people.filterNot { it.id == personId },
            // Shared portions go back to unassigned instead of silently increasing another person's cost.
            portions = portions.filterNot { personId in it.people },
            paidPeople = if(allocationMode==SplitAllocationMode.DEFAULT)paidPeople - personId else emptyList(),
            percentages = percentages - personId,
            coveredBy = coveredBy.filter { (borrower, payer) -> borrower != personId && payer != personId },
            groupCardPayments = emptyMap()
        )
    }

    fun validationError(): String? {
        if (receipt.merchant.isBlank()) return "Enter a receipt description."
        receipt.splitTimestampError()?.let { return it }
        val total = splitDecimal(receipt.total)
        if (total == null || total < BigDecimal("0.01") || total > BigDecimal("1000000000000")) return "Enter a valid positive receipt total."
        if (receipt.items.isEmpty()) return "Add the receipt items before splitting."
        if (receipt.items.size > 200) return "Split receipts can contain up to 200 items."
        if (people.size < 2) return "Add at least one other person."
        if (people.size > 50 || people.map { it.id }.distinct().size != people.size ||
            people.any { it.name.isBlank() || it.name.length > 80 }) return "Check the people on this bill."
        if (groupId != null && people.any { it.userId == null }) return "Guests belong in Custom bills. Choose group members for a group bill."
        val guestAvatars = people.filter { it.userId == null }.map { it.animal ?: "🐱" }
        if (guestAvatars.distinct().size != guestAvatars.size) return "Choose a different animal avatar for each guest."
        if (receipt.items.any { it.name.isBlank() || splitDecimal(it.quantity)?.signum() != 1 ||
            splitDecimal(it.amount)?.signum()?.let { sign -> sign >= 0 } != true }) return "Check the item names, quantities and amounts."
        if (portions.size > 500 || portions.any { portion ->
            portion.itemIndex !in receipt.items.indices || splitDecimal(portion.quantity)?.signum() != 1 ||
                portion.people.isEmpty() || portion.people.distinct().size != portion.people.size ||
                portion.people.any { key -> people.none { it.id == key } }
        }) return "Check the item assignments."
        allocationError(true)?.let {return it}
        if (allocationMode != SplitAllocationMode.DEFAULT && portions.isNotEmpty()) return "Items are read-only in this mode."
        if (receipt.items.indices.any { !itemComplete(it) }) return "Assign all item quantities before confirming."
        receipt.amountCheck().issue?.let {return it.message}
        val rate = splitDecimal(exchangeRate)
        if (rate == null || rate.signum() != 1 || rate > BigDecimal("1000000")) return "Refresh the exchange rate before saving."
        if (total.multiply(rate) > BigDecimal("1000000000000")) return "This bill exceeds the supported amount."
        return null
    }

    fun totals(): List<PersonSplitTotal> {
        if(allocationMode!=SplitAllocationMode.DEFAULT)return automaticTotals()
        val lineAmounts = people.associate { it.id to mutableMapOf<Int, Long>() }
        val fallbackWeights = people.associate { it.id to BigDecimal.ZERO }.toMutableMap()
        receipt.items.forEachIndexed { index, item ->
            val quantity = splitDecimal(item.quantity) ?: return@forEachIndexed
            if (quantity.signum() <= 0) return@forEachIndexed
            val weights = people.associate { it.id to BigDecimal.ZERO }.toMutableMap()
            portions.filter { it.itemIndex == index }.forEach { portion ->
                val qty = splitDecimal(portion.quantity) ?: return@forEach
                val keys = portion.people.distinct().filter(weights::containsKey)
                if (keys.isNotEmpty()) {
                    val weight = qty.divide(BigDecimal(keys.size), 24, RoundingMode.HALF_UP)
                    keys.forEach { key -> weights[key] = weights.getValue(key) + weight }
                }
            }
            weights.forEach { (key, weight) -> fallbackWeights[key] = fallbackWeights.getValue(key) + weight }
            val assigned = weights.values.sumOf { it }.coerceAtMost(quantity)
            val cents = (splitDecimal(item.amount) ?: BigDecimal.ZERO).multiply(BigDecimal(100))
                .multiply(assigned).divide(quantity, 0, RoundingMode.HALF_UP).longValueExact()
            splitCents(cents, people.map { weights.getValue(it.id) }).forEachIndexed { personIndex, value ->
                lineAmounts.getValue(people[personIndex].id)[index] = value
            }
        }
        val subtotals = people.map { lineAmounts.getValue(it.id).values.sum() }
        val fullSubtotal = receipt.items.sumOf { splitMoneyCents(it.amount) }
        val assignedSubtotal = subtotals.sum()
        val complete = receipt.items.isNotEmpty() && receipt.items.indices.all(::itemComplete)
        val total = splitMoneyCents(receipt.total)
        val displayedTotal = when {
            complete -> total
            fullSubtotal > 0 -> BigDecimal(total).multiply(BigDecimal(assignedSubtotal))
                .divide(BigDecimal(fullSubtotal), 0, RoundingMode.HALF_UP).longValueExact()
            else -> 0
        }
        val weights = if (assignedSubtotal > 0) subtotals.map(::BigDecimal)
            else people.map { fallbackWeights.getValue(it.id) }
        val shares = splitCents(displayedTotal, weights)
        val baseTotal = BigDecimal(displayedTotal).multiply(splitDecimal(exchangeRate) ?: BigDecimal.ONE)
            .setScale(0, RoundingMode.HALF_UP).longValueExact()
        val baseShares = splitCents(baseTotal, shares.map(::BigDecimal))
        return people.mapIndexed { index, person ->
            PersonSplitTotal(person, lineAmounts.getValue(person.id), subtotals[index], shares[index], baseShares[index])
        }
    }

    fun unconfirmedPeople(): List<SplitPerson> = people.filter {it.id !in paidPeople}

    fun toJson(): JsonObject = splitBillJson.encodeToJsonElement(this) as JsonObject
}

internal data class PersonSplitTotal(
    val person: SplitPerson,
    val itemCents: Map<Int, Long>,
    val subtotalCents: Long,
    val totalCents: Long,
    val baseCents: Long
) {
    val adjustmentCents: Long get() = totalCents - subtotalCents
}

internal val splitBillJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }
internal fun JsonObject.splitBillDocument(): SplitBillDocument? =
    try { splitBillJson.decodeFromJsonElement<SplitBillDocument>(this) } catch (_: IllegalArgumentException) { null }

internal fun splitDecimal(value: String): BigDecimal? =
    value.trim().toBigDecimalOrNull()?.takeIf { it.scale() <= 12 && it.abs() <= BigDecimal("100000000000000") }

internal fun splitMoneyCents(value: String): Long =
    (splitDecimal(value) ?: BigDecimal.ZERO).multiply(BigDecimal(100)).setScale(0, RoundingMode.HALF_UP).longValueExact()

/** Largest-remainder apportionment: every cent is assigned, with stable person order for ties. */
internal fun splitCents(total: Long, weights: List<BigDecimal>): List<Long> {
    require(total >= 0 && weights.all { it.signum() >= 0 })
    val sum = weights.sumOf { it }
    if (sum.signum() == 0) return weights.map { 0L }
    val exact = weights.map { BigDecimal(total).multiply(it).divide(sum, 24, RoundingMode.HALF_UP) }
    val result = exact.map { it.setScale(0, RoundingMode.FLOOR).longValueExact() }.toMutableList()
    val order = exact.indices.sortedWith(compareByDescending<Int> { exact[it] - BigDecimal(result[it]) }.thenBy { it })
    val remaining = total - result.sum()
    require(remaining <= weights.size)
    repeat(remaining.toInt()) { result[order[it]]++ }
    return result
}
