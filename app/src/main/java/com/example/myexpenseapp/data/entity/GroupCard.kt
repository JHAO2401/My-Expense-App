package com.example.myexpenseapp.data.entity

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import kotlinx.serialization.Serializable

@Serializable
internal data class MemberGroupCard(
    val userId: Long, val name: String, val color: String = "#7968F2",
    val budgetCents: Long = 0, val revision: Long = 0, val updatedAt: Long = 0,
    val mediaPath: String? = null,val mediaMimeType: String? = null,
    val hideMoney: Boolean = false,val hideInformation: Boolean = false,
    val moneyHidden: Boolean = false,val informationHidden: Boolean = false,
    @kotlinx.serialization.Transient val pendingMediaPath: String? = null
)
@Serializable
internal data class GroupCardEvent(
    val id: String, val userId: Long, val memberName: String, val cardName: String,
    val kind: String, val beforeBudgetCents: Long, val afterBudgetCents: Long, val timestamp: Long,
    val moneyHidden: Boolean = false,val scope: String = "member"
)
@Serializable
internal data class GroupCardHiddenView(val expenses: List<String> = emptyList(),val activity: List<String> = emptyList())

internal fun groupCardViewKey(memberId: Long?) = memberId?.let {"member:$it"} ?: "group"

@Serializable
internal data class GroupCardState(
    val groupId: Long = 0, val cards: List<MemberGroupCard> = emptyList(),
    val events: List<GroupCardEvent> = emptyList(), val names: Map<String, String> = emptyMap(),
    val groupName: String = "Group", val expenseCents: Map<String,Long> = emptyMap(),
    val hiddenViews: Map<String,GroupCardHiddenView> = emptyMap(),
    val ownerId: Long = 0,val overview: MemberGroupCard? = null,
    val overviewMoneyHidden: Boolean = false,val overviewInformationHidden: Boolean = false,
    val overviewBudgetCents: Long? = null,val overviewExpenseCents: Long? = null
)
// Older backends may omit private budgets from the cards array. Keep their totals masked
// until the shared overview totals are available; member privacy never removes group tabs.
@Suppress("UNUSED_PARAMETER")
internal fun GroupCardState.moneyHiddenFor(viewer: Long,member: Long?,owner: Long): Boolean =
    if(member==null)overviewMoneyHidden && overviewBudgetCents==null
    else cards.firstOrNull {it.userId==member}?.let {it.moneyHidden || (it.hideMoney && viewer!=member)} ?: false
@Suppress("UNUSED_PARAMETER")
internal fun GroupCardState.informationHiddenFor(viewer: Long,member: Long?,owner: Long): Boolean =
    if(member==null)false
    else cards.firstOrNull {it.userId==member}?.let {it.informationHidden || (it.hideInformation && viewer!=member)} ?: false
internal fun canDeleteGroupCardRecords(viewer: Long,member: Long?,owner: Long)=
    if(member==null)viewer==owner else viewer==member

internal data class MemberGroupBudget(
    val userId: Long, val name: String, val currentMember: Boolean, val card: MemberGroupCard?,
    val expenseCents: Long, val paidForGroupCents: Long,
    val weeklyExpenses: List<Long> = List(7) {0L}
) {
    val budgetCents get() = card?.budgetCents ?: 0L
    val remainingCents get() = budgetCents - expenseCents
}
internal data class GroupBudgetReport(
    val budgetCents: Long, val expenseCents: Long, val members: List<MemberGroupBudget>,
    val totalExpenseCents: Long = expenseCents
) {
    val memberCards get() = members.filter {it.currentMember && it.card!=null}
    val remainingCents get() = Math.subtractExact(budgetCents,expenseCents)
}
internal fun groupAmountCents(amount: Double): Long {
    require(amount.isFinite() && amount >= 0) { "Check the expense amount." }
    return BigDecimal.valueOf(amount).movePointRight(2).setScale(0,RoundingMode.HALF_UP).longValueExact()
}
internal fun groupBudgetCents(input: String, baseRate: Double = 1.0): Long {
    require(Regex("^[0-9]+(\\.[0-9]{1,2})?$").matches(input.trim())) { "Enter a valid budget with up to two decimal places." }
    require(baseRate.isFinite() && baseRate > 0)
    val cents = BigDecimal(input.trim()).multiply(BigDecimal.valueOf(baseRate)).movePointRight(2)
        .setScale(0,RoundingMode.HALF_UP).longValueExact()
    require(cents in 0..100_000_000_000_000L) { "This budget exceeds the supported amount." }
    return cents
}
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

internal data class GroupCardChartPart(val label: String,val cents: Long,val percent: Long)
internal fun groupCardChartParts(values: List<Pair<String,Long>>,weekly: Boolean = false): List<GroupCardChartPart> {
    require(values.all {it.second>=0})
    val nonzero=values.filter {it.second>0}.sortedByDescending {it.second}
    val rows=if(weekly)values else if(nonzero.size>4)nonzero.take(3)+
        listOf("Others" to nonzero.drop(3).sumOf {it.second}) else nonzero.ifEmpty {values.take(4)}
    val total=rows.sumOf {it.second}
    val percentages=if(total>0)splitCents(100,rows.map {BigDecimal.valueOf(it.second)}) else List(rows.size) {0L}
    return rows.mapIndexed {i,(label,cents)->GroupCardChartPart(label,cents,percentages[i])}
}
