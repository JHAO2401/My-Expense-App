package com.example.myexpenseapp.data.entity

import kotlinx.serialization.Serializable

/** Store one member's group card settings. */
@Serializable
internal data class MemberGroupCard(
    val userId: Long, val name: String, val color: String = "#7968F2",
    val budgetCents: Long = 0, val revision: Long = 0, val updatedAt: Long = 0,
    val mediaPath: String? = null,val mediaMimeType: String? = null,
    val hideMoney: Boolean = false,val hideInformation: Boolean = false,
    val moneyHidden: Boolean = false,val informationHidden: Boolean = false,
    @kotlinx.serialization.Transient val pendingMediaPath: String? = null
)
/** Store a change made to a group card. */
@Serializable
internal data class GroupCardEvent(
    val id: String, val userId: Long, val memberName: String, val cardName: String,
    val kind: String, val beforeBudgetCents: Long, val afterBudgetCents: Long, val timestamp: Long,
    val moneyHidden: Boolean = false,val scope: String = "member"
)
/** Store records hidden from a group card view. */
@Serializable
internal data class GroupCardHiddenView(val expenses: List<String> = emptyList(),val activity: List<String> = emptyList())


/** Store the loaded group and member card details. */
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

/** Store one member's group budget and spending. */
internal data class MemberGroupBudget(
    val userId: Long, val name: String, val currentMember: Boolean, val card: MemberGroupCard?,
    val expenseCents: Long, val paidForGroupCents: Long,
    val weeklyExpenses: List<Long> = List(7) {0L}
) {
    val budgetCents get() = card?.budgetCents ?: 0L
    val remainingCents get() = budgetCents - expenseCents
}
/** Store the group's budget and spending summary. */
internal data class GroupBudgetReport(
    val budgetCents: Long, val expenseCents: Long, val members: List<MemberGroupBudget>,
    val totalExpenseCents: Long = expenseCents
) {
    val memberCards get() = members.filter {it.currentMember && it.card!=null}
    val remainingCents get() = Math.subtractExact(budgetCents,expenseCents)
}

/** Store one value and percentage for a group chart. */
internal data class GroupCardChartPart(val label: String,val cents: Long,val percent: Long)
