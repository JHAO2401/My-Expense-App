package com.example.myexpenseapp.data.entity

import java.math.BigDecimal
import java.math.RoundingMode
import java.util.UUID
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/** Store a loan, repayment, or offset event. */
@Serializable
internal data class PersonDebtEvent(
    val id: String, val kind: String, val cents: Long, val actorId: Long,
    val timestamp: Long
)

/** Store an item covered by a personal loan. */
@Serializable
internal data class PersonDebtItem(
    val itemIndex:Int,val name:String,val quantity:String="1",
    val subtotalCents:Long=0,val totalCents:Long=0,
    val remainingCents:Long=0,val receiptCents:Long=0
)

/** Store a loan and its remaining unpaid amount. */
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
    /** Check whether this unpaid loan can be removed. */
    fun canRemove(userId: Long) = recordOnly && !paidWithSplit && remainingCents > 0 && remainingCents == principalCents &&
        events.firstOrNull()?.actorId == userId
}

/** Store the net debt between the user and one person. */
internal data class PersonDebtAccount(val person: SplitPerson,val loans: List<PersonDebtLoan>,val netCents: Long) {
    val outstandingCents: Long get()=kotlin.math.abs(netCents)
    val owedToYou: Boolean get()=netCents>0
    val updatedAt: Long get()=loans.maxOfOrNull {it.updatedAt} ?: 0
}


/** Store the amount that can still be lent. */
@Serializable
internal data class PersonLoanQuote(
    val ownerId: Long,val billId: String,val person: SplitPerson,
    val currency: String,val merchant: String,
    val shareReceiptCents: Long,val shareBaseCents: Long,
    val remainingReceiptCents: Long,val remainingBaseCents: Long,
    val basis: JsonObject,val items:List<PersonDebtItem> = emptyList()
) {
    /** Calculate how much the selected items can receive. */
    fun itemCapacity(selected:List<Int>):Long {
        require(selected.distinct().size==selected.size && selected.all {id->items.any {it.itemIndex==id}})
        return items.filter {it.itemIndex in selected}.sumOf {it.remainingCents}.coerceAtMost(remainingReceiptCents)
    }
    /** Apply a loan amount to the selected items. */
    fun fundedItems(receiptCents:Long,selected:List<Int>):List<PersonDebtItem> {
        require(receiptCents in 1..itemCapacity(selected))
        var left=receiptCents
        return items.filter {it.itemIndex in selected}.mapNotNull {item->
            val take=minOf(left,item.remainingCents);left-=take
            item.copy(receiptCents=take,remainingCents=0).takeIf {take>0}
        }
    }
    /** Calculate the loan amount and returned change. */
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


/** Store the confirmed details of a debt action. */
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
/** Store the remaining debt between two participants. */
internal data class SplitDebtPair(val key:String,val lender:SplitPerson,val borrower:SplitPerson,
    val remainingCents:Long,val loans:List<PersonDebtLoan>){
    /** Check whether the user is part of this debt. */
    fun involves(userId:Long)=lender.userId==userId || borrower.userId==userId
    /** Find the other person in this debt. */
    fun other(userId:Long)=if(lender.userId==userId)borrower else lender
}


/** Store whether this bill has unpaid personal debt. */
@Serializable
internal data class SplitDebtBillStatus(val ownerId:Long,val billId:String,val hasLoans:Boolean,val outstandingCents:Long){
    val key get()=SplitSessionKey(ownerId,billId)
    val pending get()=outstandingCents>0
}

/** Store updated loans and wallets after a debt action. */
@Serializable
internal data class PersonDebtResult(val loans: List<PersonDebtLoan>,val wallets: List<Wallet>,
    val principalCents: Long=0,val changeReceiptCents: Long=0)
