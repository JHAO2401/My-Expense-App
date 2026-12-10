package com.example.myexpenseapp.data.entity

internal enum class FinanceLimitKind { BUDGET, SAVINGS }
internal class FinanceConfirmationRequired(val kind:FinanceLimitKind):IllegalArgumentException(
    if(kind==FinanceLimitKind.BUDGET)"finance_budget_limit" else "finance_savings_limit")
internal data class FinanceConsent(val budget:Boolean=false,val savings:Boolean=false)

internal fun financeLimitKind(error:Exception):FinanceLimitKind?=when {
    error is FinanceConfirmationRequired -> error.kind
    error.message.orEmpty().contains("finance_budget_limit") -> FinanceLimitKind.BUDGET
    error.message.orEmpty().contains("finance_savings_limit") -> FinanceLimitKind.SAVINGS
    else -> null
}
