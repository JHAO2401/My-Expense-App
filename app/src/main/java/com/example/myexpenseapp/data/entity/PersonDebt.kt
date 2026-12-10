package com.example.myexpenseapp.data.entity

import java.math.BigDecimal
import java.math.RoundingMode
import java.util.UUID
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
internal data class PersonDebtEvent(
    val id: String, val kind: String, val cents: Long, val actorId: Long,
    val timestamp: Long
)

@Serializable
internal data class PersonDebtItem(
    val itemIndex:Int,val name:String,val quantity:String="1",
    val subtotalCents:Long=0,val totalCents:Long=0,
    val remainingCents:Long=0,val receiptCents:Long=0
)

@Serializable
internal data class PersonDebtLoan(
    val id: String, val lender: SplitPerson, val borrower: SplitPerson,
    val principalCents: Long, val remainingCents: Long,
    val offsetCents: Long = 0, val repaidCents: Long = 0,
    val ownerId: Long, val billId: String, val merchant: String,
    val currency: String, val givenReceiptCents: Long, val principalReceiptCents: Long,
    val changeReceiptCents: Long, val createdAt: Long, val updatedAt: Long,
    val events: List<PersonDebtEvent> = emptyList(),
    val sourceWalletId: Long? = null,val sourceWalletName: String? = null,val costReceiptCents: Long? = null,
    val items:List<PersonDebtItem> = emptyList(),
    val recordOnly: Boolean = false,
    val paidWithSplit: Boolean = false
) {
    fun canRemove(userId: Long) = recordOnly && !paidWithSplit && remainingCents > 0 && remainingCents == principalCents &&
        events.firstOrNull()?.actorId == userId
}

internal data class PersonDebtAccount(val person: SplitPerson,val loans: List<PersonDebtLoan>,val netCents: Long) {
    val outstandingCents: Long get()=kotlin.math.abs(netCents)
    val owedToYou: Boolean get()=netCents>0
    val updatedAt: Long get()=loans.maxOfOrNull {it.updatedAt} ?: 0
}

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

@Serializable
internal data class PersonLoanQuote(
    val ownerId: Long,val billId: String,val person: SplitPerson,
    val currency: String,val merchant: String,
    val shareReceiptCents: Long,val shareBaseCents: Long,
    val remainingReceiptCents: Long,val remainingBaseCents: Long,
    val basis: JsonObject,val items:List<PersonDebtItem> = emptyList()
) {
    fun itemCapacity(selected:List<Int>):Long {
        require(selected.distinct().size==selected.size && selected.all {id->items.any {it.itemIndex==id}})
        return items.filter {it.itemIndex in selected}.sumOf {it.remainingCents}.coerceAtMost(remainingReceiptCents)
    }
    fun fundedItems(receiptCents:Long,selected:List<Int>):List<PersonDebtItem> {
        require(receiptCents in 1..itemCapacity(selected))
        var left=receiptCents
        return items.filter {it.itemIndex in selected}.mapNotNull {item->
            val take=minOf(left,item.remainingCents);left-=take
            item.copy(receiptCents=take,remainingCents=0).takeIf {take>0}
        }
    }
    fun preview(givenReceiptCents: Long,costReceiptCents: Long=remainingReceiptCents,
        selected:List<Int>?=null): PersonLoanPreview {
        require(givenReceiptCents in 1..100_000_000_000_000L)
        require(shareReceiptCents>0 && shareBaseCents>=0 &&
            remainingReceiptCents in 1..shareReceiptCents && remainingBaseCents in 0..shareBaseCents)
        require(costReceiptCents in 1..remainingReceiptCents)
        if(items.isNotEmpty())require(costReceiptCents<=itemCapacity(selected ?: items.map {it.itemIndex}))
        val principal=givenReceiptCents.coerceAtMost(costReceiptCents)
        val fundedReceipt=shareReceiptCents-remainingReceiptCents
        val fundedBase=shareBaseCents-remainingBaseCents
        val base=BigDecimal.valueOf(shareBaseCents).multiply(BigDecimal.valueOf(fundedReceipt+principal))
            .divide(BigDecimal.valueOf(shareReceiptCents),0,RoundingMode.HALF_UP).longValueExact()-fundedBase
        require(base>0) {"This loan is smaller than one base-currency cent."}
        return PersonLoanPreview(givenReceiptCents,principal,givenReceiptCents-principal,base)
    }
}
internal data class PersonLoanPreview(val givenReceiptCents: Long,val principalReceiptCents: Long,
    val changeReceiptCents: Long,val principalCents: Long)

internal fun debtInputCents(input: String): Long? =
    input.trim().takeIf {it.length<=24 && Regex("^[0-9]+(\\.[0-9]{1,2})?$").matches(it)}?.let {
        runCatching {it.toBigDecimal().movePointRight(2).longValueExact()}.getOrNull()
    }?.takeIf {it in 1..100_000_000_000_000L}

@Serializable
internal data class PersonDebtRequest(
    val kind: String, val userId: Long,val person: SplitPerson,val walletId: Long,
    val amountCents: Long,val expectedCents: Long=0,val full: Boolean=false,
    val quote: PersonLoanQuote?=null,val id: String=UUID.randomUUID().toString(),
    val costReceiptCents: Long?=null,val selectedItems:List<Int>?=null,
    val settlementKey:SplitSessionKey?=null,
    val loanKey: SplitSessionKey? = null,
    val recordOnly: Boolean = false
)
internal data class SplitDebtPair(val key:String,val lender:SplitPerson,val borrower:SplitPerson,
    val remainingCents:Long,val loans:List<PersonDebtLoan>){
    fun involves(userId:Long)=lender.userId==userId || borrower.userId==userId
    fun other(userId:Long)=if(lender.userId==userId)borrower else lender
}

internal fun List<PersonDebtLoan>.splitDebtPairs():List<SplitDebtPair> =
    groupBy {listOf(it.lender.id,it.borrower.id).sorted().joinToString("|")}.map { (key,rows)->
        val first=key.substringBefore("|")
        val net=rows.fold(0L){total,row->Math.addExact(total,if(row.lender.id==first)row.remainingCents else -row.remainingCents)}
        val representative=rows.firstOrNull {it.remainingCents>0 && (it.lender.id==first)==(net>0)}
            ?: rows.maxWith(compareBy<PersonDebtLoan>{it.updatedAt}.thenBy {it.repaidCents>0}.thenBy {it.createdAt})
        SplitDebtPair(key,representative.lender,representative.borrower,kotlin.math.abs(net),rows)
    }.sortedWith(compareByDescending<SplitDebtPair>{it.remainingCents>0}.thenBy {it.key})

@Serializable
internal data class SplitDebtBillStatus(val ownerId:Long,val billId:String,val hasLoans:Boolean,val outstandingCents:Long){
    val key get()=SplitSessionKey(ownerId,billId)
    val pending get()=outstandingCents>0
}

@Serializable
internal data class PersonDebtResult(val loans: List<PersonDebtLoan>,val wallets: List<Wallet>,
    val principalCents: Long=0,val changeReceiptCents: Long=0)
