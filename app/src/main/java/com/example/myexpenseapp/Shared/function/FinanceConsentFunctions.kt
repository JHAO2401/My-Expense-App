package com.example.myexpenseapp.data.entity

/** Find which financial limit caused the error. */
internal fun financeLimitKind(error:Exception):FinanceLimitKind?=when {
    error is FinanceConfirmationRequired -> error.kind
    error.message.orEmpty().contains("finance_budget_limit") -> FinanceLimitKind.BUDGET
    error.message.orEmpty().contains("finance_savings_limit") -> FinanceLimitKind.SAVINGS
    else -> null
}
