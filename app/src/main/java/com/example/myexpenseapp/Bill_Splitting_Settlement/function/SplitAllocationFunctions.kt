package com.example.myexpenseapp.data.entity

import java.math.BigDecimal
import java.math.RoundingMode

/** Read a percentage as an integer from 0 to 10000. */
internal fun percentageBasisPoints(input: String): Int? {
    if (input.isBlank()) return 0
    if (!Regex("^[0-9]+(\\.[0-9]{0,2})?$").matches(input)) return null
    return runCatching { input.toBigDecimal().movePointRight(2).intValueExact() }
        .getOrNull()?.takeIf { it in 0..10000 }
}
/** Format the stored percentage for display. */
internal fun percentageText(basisPoints: Int): String =
    BigDecimal.valueOf(basisPoints.toLong(),2).stripTrailingZeros().toPlainString()

/** Add up all assigned percentages. */
internal fun SplitBillDocument.percentageTotal(): Long = percentages.values.sumOf { it.toLong() }

/** Check that the split percentages are valid. */
internal fun SplitBillDocument.allocationError(complete: Boolean): String? {
    if (allocationMode != SplitAllocationMode.PERCENTAGE) return null
    fun text(en: String,zh: String)=com.example.myexpenseapp.data.preferences.AppSettings.tr(en,zh)
    if (percentages.any { (id,value)-> people.none {it.id==id} || value !in 0..10000 })
        return text("Enter a percentage from 0 to 100 for each person.","请为每人输入 0 至 100 的百分比。")
    val total=percentageTotal()
    if (total>10000) return text("The percentages cannot exceed 100%.","百分比合计不能超过 100%。")
    if (complete && total!=10000L) return text("The percentages must total 100% before confirming.","百分比合计达到 100% 后才能确认。")
    return null
}
/** Change the split mode and reset assignments. */
internal fun SplitBillDocument.withAllocationMode(mode: SplitAllocationMode): SplitBillDocument =
    copy(allocationMode=mode,percentages=if(mode==SplitAllocationMode.PERCENTAGE)people.associate {it.id to 0} else emptyMap(),
        portions=emptyList(),paidPeople=emptyList(),groupCardPayments=emptyMap())

/** Update a person's percentage and reset confirmations. */
internal fun SplitBillDocument.withPercentage(person: String,basisPoints: Int): SplitBillDocument {
    require(allocationMode==SplitAllocationMode.PERCENTAGE && people.any {it.id==person})
    require(basisPoints in 0..10000)
    val next=copy(percentages=percentages+(person to basisPoints),paidPeople=emptyList(),groupCardPayments=emptyMap())
    require(next.percentageTotal()<=10000) {"The percentages cannot exceed 100%."}
    return next
}

/** Each column and each receipt line conserve cents, without repeatedly giving all line remainders to one person. */
internal fun SplitBillDocument.automaticTotals(): List<PersonSplitTotal> {
    if(people.isEmpty())return emptyList()
    val valid=allocationError(false)==null
    val weights=people.map { person ->
        BigDecimal(if(allocationMode==SplitAllocationMode.EQUAL)1L
            else if(valid)(percentages[person.id] ?: 0).toLong() else 0L)
    }
    val fraction=if(allocationMode==SplitAllocationMode.EQUAL)BigDecimal.ONE else
        BigDecimal.valueOf(if(valid)percentageTotal() else 0L,4)
    fun assigned(value: Long)=BigDecimal.valueOf(value).multiply(fraction).setScale(0,RoundingMode.HALF_UP).longValueExact()
    val lines=receipt.items.map {splitMoneyCents(it.amount)}
    val subtotal=assigned(lines.sum())
    val subtotalShares=splitCents(subtotal,weights)
    val remaining=subtotalShares.toMutableList()
    val itemShares=people.map {mutableMapOf<Int,Long>()}
    val assignedLines=splitCents(subtotal,lines.map {BigDecimal.valueOf(it)})
    assignedLines.forEachIndexed {index,cents->
        val values=splitCents(cents,remaining.map {BigDecimal.valueOf(it)})
        values.forEachIndexed {person,amount->
            itemShares[person][index]=amount
            remaining[person]-=amount
        }
    }
    val total=splitMoneyCents(receipt.total)
    val shares=splitCents(assigned(total),weights)
    val base=BigDecimal.valueOf(total).multiply(splitDecimal(exchangeRate) ?: BigDecimal.ONE)
        .setScale(0,RoundingMode.HALF_UP).longValueExact()
    val baseShares=splitCents(assigned(base),weights)
    return people.mapIndexed {index,person->
        PersonSplitTotal(person,itemShares[index],subtotalShares[index],shares[index],baseShares[index])
    }
}
