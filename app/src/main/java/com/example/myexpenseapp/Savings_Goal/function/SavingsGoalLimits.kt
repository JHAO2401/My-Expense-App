package com.example.myexpenseapp.data.entity

/** Check whether a savings contribution needs confirmation. */
internal fun requireSavingsRoom(goal: SavingsGoal, amount: Double) {
    require(amount.isFinite() && moneyCents(amount)>0) {"Enter a valid contribution."}
    val remaining=(moneyCents(goal.targetAmount)-moneyCents(goal.currentAmount)).coerceAtLeast(0)
    if(moneyCents(amount)>remaining)throw FinanceConfirmationRequired(FinanceLimitKind.SAVINGS)
}
