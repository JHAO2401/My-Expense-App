package com.example.myexpenseapp.data.entity

/** Group loans by person and calculate net debt. */
internal fun List<PersonDebtLoan>.debtAccounts(userId: Long): List<PersonDebtAccount> {
    val own="user:$userId"
    return filter {it.lender.id==own || it.borrower.id==own}
        .groupBy {if(it.lender.id==own)it.borrower.id else it.lender.id}
        .map {(_,rows)->
            val person=rows.first().let {if(it.lender.id==own)it.borrower else it.lender}
            val net=rows.fold(0L){sum,loan->Math.addExact(sum,if(loan.lender.id==own)loan.remainingCents else -loan.remainingCents)}
            PersonDebtAccount(person,rows.sortedByDescending {it.createdAt},net)
        }.sortedWith(compareByDescending<PersonDebtAccount>{it.outstandingCents>0}.thenByDescending {it.updatedAt})
}

/** Read a positive debt amount in cents. */
internal fun debtInputCents(input: String): Long? =
    input.trim().takeIf {it.length<=24 && Regex("^[0-9]+(\\.[0-9]{1,2})?$").matches(it)}?.let {
        runCatching {it.toBigDecimal().movePointRight(2).longValueExact()}.getOrNull()
    }?.takeIf {it in 1..100_000_000_000_000L}

/** Combine debts between each pair of people. */
internal fun List<PersonDebtLoan>.splitDebtPairs():List<SplitDebtPair> =
    groupBy {listOf(it.lender.id,it.borrower.id).sorted().joinToString("|")}.map { (key,rows)->
        val first=key.substringBefore("|")
        val net=rows.fold(0L){total,row->Math.addExact(total,if(row.lender.id==first)row.remainingCents else -row.remainingCents)}
        val representative=rows.firstOrNull {it.remainingCents>0 && (it.lender.id==first)==(net>0)}
            ?: rows.maxWith(compareBy<PersonDebtLoan>{it.updatedAt}.thenBy {it.repaidCents>0}.thenBy {it.createdAt})
        SplitDebtPair(key,representative.lender,representative.borrower,kotlin.math.abs(net),rows)
    }.sortedWith(compareByDescending<SplitDebtPair>{it.remainingCents>0}.thenBy {it.key})
