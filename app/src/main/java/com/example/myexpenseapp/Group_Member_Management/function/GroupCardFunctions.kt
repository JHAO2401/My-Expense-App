package com.example.myexpenseapp.data.entity

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/** Get the key for this group card view. */
internal fun groupCardViewKey(memberId: Long?) = memberId?.let {"member:$it"} ?: "group"

/** Check whether this viewer can see card amounts. */
// Older backends may omit private budgets from the cards array. Keep their totals masked
// until the shared overview totals are available; member privacy never removes group tabs.
@Suppress("UNUSED_PARAMETER")
internal fun GroupCardState.moneyHiddenFor(viewer: Long,member: Long?,owner: Long): Boolean =
    if(member==null)overviewMoneyHidden && overviewBudgetCents==null
    else cards.firstOrNull {it.userId==member}?.let {it.moneyHidden || (it.hideMoney && viewer!=member)} ?: false
/** Check whether this viewer can see card details. */
@Suppress("UNUSED_PARAMETER")
internal fun GroupCardState.informationHiddenFor(viewer: Long,member: Long?,owner: Long): Boolean =
    if(member==null)false
    else cards.firstOrNull {it.userId==member}?.let {it.informationHidden || (it.hideInformation && viewer!=member)} ?: false
/** Check whether the user can delete these records. */
internal fun canDeleteGroupCardRecords(viewer: Long,member: Long?,owner: Long)=
    if(member==null)viewer==owner else viewer==member

/** Convert a group expense amount into cents. */
internal fun groupAmountCents(amount: Double): Long {
    require(amount.isFinite() && amount >= 0) { "Check the expense amount." }
    return BigDecimal.valueOf(amount).movePointRight(2).setScale(0,RoundingMode.HALF_UP).longValueExact()
}
/** Read and convert the entered group budget. */
internal fun groupBudgetCents(input: String, baseRate: Double = 1.0): Long {
    require(Regex("^[0-9]+(\\.[0-9]{1,2})?$").matches(input.trim())) { "Enter a valid budget with up to two decimal places." }
    require(baseRate.isFinite() && baseRate > 0)
    val cents = BigDecimal(input.trim()).multiply(BigDecimal.valueOf(baseRate)).movePointRight(2)
        .setScale(0,RoundingMode.HALF_UP).longValueExact()
    require(cents in 0..100_000_000_000_000L) { "This budget exceeds the supported amount." }
    return cents
}
/** Calculate group and member budget totals. */
internal fun groupBudgetReport(members: List<AppUser>, expenses: List<GroupExpense>,
    shares: Map<Long,List<ExpenseShare>>, state: GroupCardState,nowMillis: Long = System.currentTimeMillis(),
    zone: ZoneId = ZoneId.systemDefault()): GroupBudgetReport {
    val current = members.associateBy { it.id }
    val memberIds = (members.map {it.id} + expenses.flatMap {shares[it.id].orEmpty().map(ExpenseShare::userId)} +
        expenses.map {it.paidBy}).distinct()
    val cards = state.cards.associateBy {it.userId}
    val result = memberIds.map { id ->
        MemberGroupBudget(id,current[id]?.name ?: state.names[id.toString()] ?: "Former member",id in current,cards[id],
            expenses.fold(0L) { total,bill -> Math.addExact(total,shares[bill.id].orEmpty().filter {it.userId==id}
                .fold(0L) { sum,share -> Math.addExact(sum,groupAmountCents(share.amountOwed)) }) },
            expenses.filter {it.paidBy==id}.fold(0L) { total,bill -> Math.addExact(total,groupAmountCents(bill.amount)) },
            memberGroupWeek(expenses,shares,id,nowMillis,zone))
    }
    val activeCards=result.filter {it.currentMember && it.card!=null}
    return GroupBudgetReport(state.overviewBudgetCents ?: activeCards.fold(0L) {sum,member->Math.addExact(sum,member.budgetCents)},
        state.overviewExpenseCents ?: activeCards.fold(0L) {sum,member->Math.addExact(sum,member.expenseCents)},result,
        expenses.fold(0L) {sum,bill->Math.addExact(sum,groupAmountCents(bill.amount))})
}

/** Calculate one member's spending for the week. */
internal fun memberGroupWeek(expenses: List<GroupExpense>,shares: Map<Long,List<ExpenseShare>>,userId: Long,
    nowMillis: Long = System.currentTimeMillis(),zone: ZoneId = ZoneId.systemDefault()): List<Long> {
    val monday=Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val nextMonday=monday.plusDays(7)
    val days=MutableList(7) {0L}
    expenses.forEach {bill->
        val day=Instant.ofEpochMilli(bill.date).atZone(zone).toLocalDate()
        if(!day.isBefore(monday) && day.isBefore(nextMonday)) {
            val amount=shares[bill.id].orEmpty().filter {it.userId==userId}.fold(0L) {sum,share->Math.addExact(sum,groupAmountCents(share.amountOwed))}
            val index=day.dayOfWeek.value-1
            days[index]=Math.addExact(days[index],amount)
        }
    }
    return days
}

/** Prepare spending values and percentages for the chart. */
internal fun groupCardChartParts(values: List<Pair<String,Long>>,weekly: Boolean = false): List<GroupCardChartPart> {
    require(values.all {it.second>=0})
    val nonzero=values.filter {it.second>0}.sortedByDescending {it.second}
    val rows=if(weekly)values else if(nonzero.size>4)nonzero.take(3)+
        listOf("Others" to nonzero.drop(3).sumOf {it.second}) else nonzero.ifEmpty {values.take(4)}
    val total=rows.sumOf {it.second}
    val percentages=if(total>0)splitCents(100,rows.map {BigDecimal.valueOf(it.second)}) else List(rows.size) {0L}
    return rows.mapIndexed {i,(label,cents)->GroupCardChartPart(label,cents,percentages[i])}
}
