package com.example.myexpenseapp.data.entity

import org.junit.Assert.*
import org.junit.Test

class FinanceLimitsTest {
    private val at=java.time.Instant.parse("2026-11-23T04:00:00Z").toEpochMilli()
    private val budget=Budget(1,1,amount=20.0,periodMonth=11,startDate=0,endDate=0,
        periodType=BudgetPeriodType.DAILY,timeZoneId="Asia/Kuala_Lumpur")
    private fun tx(amount:Double,id:Long=0,date:Long=at,category:Long?=1)=Transaction(id,1,category,1,amount,date=date)
    @Test fun exactCentsFitButOneCentOverIsRejected() {
        val history=listOf(tx(.1,1),tx(.2,2))
        requireBudgetRoom(tx(19.7),listOf(budget),history)
        assertThrows(IllegalArgumentException::class.java) {requireBudgetRoom(tx(19.71),listOf(budget),history)}
    }
    @Test fun resetCategoryAndTimezoneBoundariesMatchTheBudget() {
        val localMidnight=java.time.Instant.parse("2026-11-23T16:00:00Z").toEpochMilli()
        requireBudgetRoom(tx(20.0,date=localMidnight),listOf(budget),listOf(tx(20.0,1)))
        requireBudgetRoom(tx(20.0),listOf(budget.copy(startDate=at)),listOf(tx(20.0,1,date=at-1)))
        requireBudgetRoom(tx(20.0,category=2),listOf(budget.copy(categoryId=1)),listOf(tx(20.0,1)))
        assertThrows(IllegalArgumentException::class.java) {
            requireBudgetRoom(tx(.01),listOf(budget),listOf(tx(20.0,1,date=at-1)))
        }
    }
    @Test fun correctingOldOverBudgetSpendingIsAllowedButIncreasingItIsNot() {
        requireBudgetRoom(tx(25.0,1),listOf(budget),listOf(tx(30.0,1)))
        assertThrows(IllegalArgumentException::class.java) {
            requireBudgetRoom(tx(31.0,1),listOf(budget),listOf(tx(30.0,1)))
        }
    }
    @Test fun targetStopsManualDepositsIncludingExistingOverTargetGoals() {
        val goal=SavingsGoal(1,1,"Trip",20.0,currentAmount=19.0,targetDate=0)
        requireSavingsRoom(goal,1.0)
        listOf(1.01,Double.NaN,Double.POSITIVE_INFINITY).forEach {amount->
            assertThrows(IllegalArgumentException::class.java) {requireSavingsRoom(goal,amount)}
        }
        assertThrows(IllegalArgumentException::class.java) {requireSavingsRoom(goal.copy(currentAmount=20.0),.01)}
        assertThrows(IllegalArgumentException::class.java) {requireSavingsRoom(goal.copy(currentAmount=200.0),.01)}
    }
}
