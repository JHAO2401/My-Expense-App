package com.example.myexpenseapp.data.entity

/** Identify a budget or savings limit. */
internal enum class FinanceLimitKind { BUDGET, SAVINGS }
/** Request confirmation before exceeding a financial limit. */
internal class FinanceConfirmationRequired(val kind:FinanceLimitKind):IllegalArgumentException(
    if(kind==FinanceLimitKind.BUDGET)"finance_budget_limit" else "finance_savings_limit")
/** Store the financial limits accepted by the user. */
internal data class FinanceConsent(val budget:Boolean=false,val savings:Boolean=false)

