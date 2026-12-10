package com.example.myexpenseapp.data.entity

import java.math.BigDecimal
import java.math.RoundingMode

internal fun moneyCents(value: Double): Long {
    require(value.isFinite()) {"Enter a valid amount."}
    return BigDecimal.valueOf(value).movePointRight(2).setScale(0,RoundingMode.HALF_UP).longValueExact()
}

internal fun requireSavingsRoom(goal: SavingsGoal, amount: Double) {
    require(amount.isFinite() && moneyCents(amount)>0) {"Enter a valid contribution."}
    val remaining=(moneyCents(goal.targetAmount)-moneyCents(goal.currentAmount)).coerceAtLeast(0)
    if(moneyCents(amount)>remaining)throw FinanceConfirmationRequired(FinanceLimitKind.SAVINGS)
}

internal fun requireBudgetRoom(transaction: Transaction,budgets:List<Budget>,transactions:List<Transaction>) {
    if(transaction.type!=TransactionType.EXPENSE)return
    budgets.filter {it.userId==transaction.userId && (it.categoryId==null || it.categoryId==transaction.categoryId)}.forEach {budget->
        val (start,end)=budgetPeriodBounds(budget.periodType,transaction.date,budget.timeZoneId)
        val effectiveStart=maxOf(start,budget.startDate)
        if(transaction.date !in effectiveStart..end)return@forEach
        val spent=transactions.filter {it.id!=transaction.id && it.userId==transaction.userId &&
            it.type==TransactionType.EXPENSE && it.date in effectiveStart..end &&
            (budget.categoryId==null || it.categoryId==budget.categoryId)}.sumOf {moneyCents(it.amount)}
        val old=transactions.firstOrNull {it.id==transaction.id && it.userId==transaction.userId &&
            it.type==TransactionType.EXPENSE && it.date in effectiveStart..end &&
            (budget.categoryId==null || it.categoryId==budget.categoryId)}?.let {moneyCents(it.amount)} ?: 0L
        val next=moneyCents(transaction.amount)
        if(next>old && spent+next>moneyCents(budget.amount))throw FinanceConfirmationRequired(FinanceLimitKind.BUDGET)
    }
}
