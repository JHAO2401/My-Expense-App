package com.example.myexpenseapp.data.entity

/** Check whether spending needs budget confirmation. */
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
