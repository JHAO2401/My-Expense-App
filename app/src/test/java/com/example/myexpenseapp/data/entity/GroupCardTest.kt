package com.example.myexpenseapp.data.entity

import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class GroupCardTest {
    private val people=listOf(AppUser(1,"a@test.invalid","","Alice"),AppUser(2,"b@test.invalid","","Bob"))
    private val bills=listOf(GroupExpense(10,7,1,30.0,"Dinner",date=0))
    private val shares=mapOf(10L to listOf(ExpenseShare(10,1,10.0),ExpenseShare(10,2,20.0)))
    private val state=GroupCardState(7,listOf(MemberGroupCard(1,"Alice card",budgetCents=10000),MemberGroupCard(2,"Bob card",budgetCents=20000)))
    @Test fun groupBalanceIsTheSumOfExistingMemberCardBalances() {
        val report=groupBudgetReport(people,bills,shares,state)
        assertEquals(30000L,report.budgetCents);assertEquals(3000L,report.expenseCents);assertEquals(27000L,report.remainingCents)
    }
    @Test fun ownExpenseIsTheAssignedShareAndPaidForGroupIsReportedSeparately() {
        val report=groupBudgetReport(people,bills,shares,state)
        val alice=report.members.single {it.userId==1L};val bob=report.members.single {it.userId==2L}
        assertEquals(1000L,alice.expenseCents);assertEquals(3000L,alice.paidForGroupCents);assertEquals(9000L,alice.remainingCents)
        assertEquals(2000L,bob.expenseCents);assertEquals(0L,bob.paidForGroupCents)
    }
    @Test fun paymentStatusChangesDoNotCountTheSameExpenseAgain() {
        val initial=groupBudgetReport(people,bills,shares,state)
        val settled=groupBudgetReport(people,bills,shares.mapValues {(_,rows)->rows.map {it.copy(isSettled=true)}},state)
        assertEquals(initial,settled)
    }
    @Test fun changingACardBudgetDoesNotRewriteAnyExpense() {
        val report=groupBudgetReport(people,bills,shares,state.copy(cards=state.cards.map {it.copy(budgetCents=500)}))
        assertEquals(1000L,report.budgetCents);assertEquals(-2000L,report.remainingCents)
        assertEquals(3000L,report.expenseCents)
    }
    @Test fun formerMemberBudgetsLeaveTheTotalButTheirExpenseHistoryRemains() {
        val report=groupBudgetReport(people.take(1),bills,shares,state.copy(names=mapOf("2" to "Bob")))
        assertEquals(10000L,report.budgetCents);assertEquals(1000L,report.expenseCents)
        assertEquals(9000L,report.remainingCents);assertEquals(3000L,report.totalExpenseCents)
        val former=report.members.single {it.userId==2L}
        assertEquals("Bob",former.name);assertFalse(former.currentMember);assertEquals(2000L,former.expenseCents)
    }
    @Test fun noCardAndUnassignedExpensesDoNotBecomeASpendingCardForTheGroup() {
        val report=groupBudgetReport(people,bills,shares,state.copy(cards=state.cards.take(1)))
        assertEquals(10000L,report.budgetCents);assertEquals(1000L,report.expenseCents);assertEquals(9000L,report.remainingCents)
        assertEquals(3000L,report.totalExpenseCents);assertEquals(1,report.memberCards.size)
    }
    @Test fun hiddenListRowsPreserveAllBalancesAndCharts() {
        val hidden=state.copy(hiddenViews=mapOf("group" to GroupCardHiddenView(listOf("10"),listOf("event"))))
        assertEquals(groupBudgetReport(people,bills,shares,state),groupBudgetReport(people,bills,shares,hidden))
    }
    @Test fun memberChartUsesLocalMondayThroughSundayAndOnlyTheirOwnShares() {
        val zone=ZoneId.of("Asia/Singapore")
        fun stamp(utc:String)=Instant.parse(utc).toEpochMilli()
        val now=stamp("2026-11-19T12:00:00Z")
        val rows=listOf(
            "2026-11-15T15:59:59Z", // Sunday 23:59, previous week
            "2026-11-15T16:00:00Z", // Monday 00:00
            "2026-11-18T04:00:00Z", // Wednesday
            "2026-11-22T15:59:59Z", // Sunday 23:59
            "2026-11-22T16:00:00Z"  // Next Monday
        ).mapIndexed {index,date->GroupExpense(index+1L,7,2,10.0,"Meal",date=stamp(date))}
        val assigned=rows.associate {it.id to listOf(ExpenseShare(it.id,1,1.25),ExpenseShare(it.id,2,8.75))}
        assertEquals(listOf(125L,0L,125L,0L,0L,0L,125L),memberGroupWeek(rows,assigned,1,now,zone))
        assertEquals(List(7){0L},memberGroupWeek(rows,assigned,3,now,zone))
    }
    @Test fun memberWeekChangesAtMondayWithoutMovingHistoricalExpenses() {
        val zone=ZoneId.of("UTC")
        val sunday=GroupExpense(1,7,1,5.0,"Sunday",date=Instant.parse("2026-11-22T23:59:59Z").toEpochMilli())
        val assigned=mapOf(1L to listOf(ExpenseShare(1,1,5.0)))
        assertEquals(500L,memberGroupWeek(listOf(sunday),assigned,1,sunday.date,zone)[6])
        assertEquals(List(7){0L},memberGroupWeek(listOf(sunday),assigned,1,sunday.date+1000,zone))
    }
    @Test fun donutPercentagesSumToOneHundredAndKeepAllMoneyWhenGroupingMembers() {
        val rows=groupCardChartParts(listOf("A" to 1L,"B" to 1L,"C" to 1L))
        assertEquals(100L,rows.sumOf {it.percent})
        val many=groupCardChartParts((1..8).map {"Member $it" to it.toLong()})
        assertEquals(4,many.size);assertEquals("Others",many.last().label)
        assertEquals(36L,many.sumOf {it.cents});assertEquals(100L,many.sumOf {it.percent})
    }
    @Test fun weeklyDonutKeepsAllSevenDaysAndZeroSpendingHasNoFalsePercentages() {
        val week=groupCardChartParts((1..7).map {"Day $it" to if(it==3)400L else 0L},weekly=true)
        assertEquals(7,week.size);assertEquals(100L,week[2].percent);assertEquals("Day 1",week[0].label)
        assertTrue(groupCardChartParts((1..7).map {"Day $it" to 0L},weekly=true).all {it.percent==0L})
    }
    @Test fun budgetsUseIntegerCentsAndConvertAtTheEnteredCurrencyRate() {
        assertEquals(10L,groupBudgetCents("0.10"));assertEquals(350L,groupBudgetCents("7.00",.5))
        assertEquals(33L,groupBudgetCents("1.00",.3333));assertEquals(30L,groupAmountCents(.1+.2))
        assertEquals(0L,groupBudgetCents("0"));assertEquals(100000000000000L,groupBudgetCents("1000000000000.00"))
    }
    @Test fun invalidAndOverpreciseBudgetValuesAreRejected() {
        listOf("-1","NaN","1.001","","1e3","1000000000000.01","0.1.2").forEach {
            assertThrows(IllegalArgumentException::class.java) {groupBudgetCents(it)}
        }
        assertThrows(IllegalArgumentException::class.java) {groupBudgetCents("1",Double.NaN)}
    }
    @Test fun memberPrivacyRestrictsEveryOtherViewerIncludingGroupOwner() {
        val privateState=state.copy(cards=state.cards.map {if(it.userId==2L)it.copy(hideMoney=true,hideInformation=true) else it})
        assertFalse(privateState.moneyHiddenFor(2,2,1));assertFalse(privateState.informationHiddenFor(2,2,1))
        assertTrue(privateState.moneyHiddenFor(1,2,1));assertTrue(privateState.informationHiddenFor(1,2,1))
        assertFalse(privateState.moneyHiddenFor(1,null,1));assertFalse(privateState.informationHiddenFor(1,null,1))
        assertFalse(privateState.moneyHiddenFor(2,null,1));assertFalse(privateState.informationHiddenFor(2,null,1))
        assertFalse(privateState.moneyHiddenFor(1,1,1));assertFalse(privateState.informationHiddenFor(1,1,1))
    }
    @Test fun legacyOverviewPrivacyCannotHideTheSharedOverviewOrOtherMembers() {
        val hidden=state.copy(overview=MemberGroupCard(1,"Group",hideMoney=true,hideInformation=true),
            overviewMoneyHidden=true,overviewInformationHidden=true,overviewBudgetCents=30000,overviewExpenseCents=3000)
        for(viewer in listOf(1L,2L)) {
            assertFalse(hidden.moneyHiddenFor(viewer,null,1));assertFalse(hidden.informationHiddenFor(viewer,null,1))
            assertFalse(hidden.moneyHiddenFor(viewer,2,1));assertFalse(hidden.informationHiddenFor(viewer,2,1))
        }
    }
    @Test fun sharedTotalsStayCorrectWhenAnotherMembersBudgetHasBeenRedacted() {
        val redacted=state.copy(cards=state.cards.map {if(it.userId==2L)it.copy(budgetCents=0,moneyHidden=true,informationHidden=true) else it},
            overviewBudgetCents=30000,overviewExpenseCents=3000)
        val report=groupBudgetReport(people,bills,shares,redacted)
        assertEquals(30000L,report.budgetCents);assertEquals(3000L,report.expenseCents);assertEquals(27000L,report.remainingCents)
        assertTrue(redacted.moneyHiddenFor(1,2,1));assertTrue(redacted.informationHiddenFor(1,2,1))
        assertFalse(redacted.moneyHiddenFor(1,null,1));assertFalse(redacted.informationHiddenFor(1,null,1))
    }
    @Test fun olderBackendRedactionNeverBecomesAnIncorrectVisibleBalance() {
        val legacy=state.copy(overviewMoneyHidden=true,overviewInformationHidden=true)
        assertTrue(legacy.moneyHiddenFor(1,null,1))
        assertFalse(legacy.informationHiddenFor(1,null,1))
    }
    @Test fun deletePermissionDependsOnTheSelectedViewRatherThanWhoseDataIsVisible() {
        assertTrue(canDeleteGroupCardRecords(1,null,1));assertFalse(canDeleteGroupCardRecords(2,null,1))
        assertTrue(canDeleteGroupCardRecords(2,2,1));assertFalse(canDeleteGroupCardRecords(1,2,1))
        assertFalse(canDeleteGroupCardRecords(2,1,1))
    }
    @Test fun transientGalleryDraftIsNotPublishedAsAServerFilePath() {
        val card=MemberGroupCard(2,"Bob",mediaPath="group-card/7/2/photo.png",mediaMimeType="image/png",
            pendingMediaPath="/cache/draft.png",hideMoney=true)
        val encoded=kotlinx.serialization.json.Json.encodeToString(MemberGroupCard.serializer(),card)
        assertFalse(encoded.contains("draft.png"));assertTrue(encoded.contains("photo.png"))
        assertTrue(kotlinx.serialization.json.Json.decodeFromString(MemberGroupCard.serializer(),encoded).hideMoney)
    }
    @Test fun anEmptyGroupReportHasNoInventedSpending() {
        val report=groupBudgetReport(people,emptyList(),emptyMap(),GroupCardState(7))
        assertEquals(0L,report.budgetCents);assertEquals(0L,report.expenseCents);assertEquals(0L,report.remainingCents)
    }
}
