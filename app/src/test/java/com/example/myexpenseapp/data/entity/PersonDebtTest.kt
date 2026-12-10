package com.example.myexpenseapp.data.entity

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.*
import org.junit.Test

class PersonDebtTest {
    private val alex=SplitPerson("user:1","Alex",1)
    private val john=SplitPerson("user:2","John",2)
    private fun quote(receipt:Long=950,base:Long=950,leftReceipt:Long=receipt,leftBase:Long=base)=
        PersonLoanQuote(1,"bill",john,"MYR","Cafe",receipt,base,leftReceipt,leftBase,buildJsonObject{put("id","bill")})
    private fun loan(id:String,lender:SplitPerson=alex,borrower:SplitPerson=john,principal:Long=950,
        remaining:Long=principal,offset:Long=0,repaid:Long=0)=PersonDebtLoan(id,lender,borrower,
            principal,remaining,offset,repaid,1,"bill","Cafe","MYR",principal,principal,0,1,2)
    @Test fun tenGivenForNineFiftyReturnsChangeAndLendsOnlyNineFifty(){
        assertEquals(PersonLoanPreview(1000,950,50,950),quote().preview(1000))
        assertEquals(PersonLoanPreview(400,400,0,400),quote().preview(400))
    }
    @Test fun aSingleItemCostCanBeLowerThanTheWholeRemainingShare(){
        assertEquals(PersonLoanPreview(1000,950,50,950),quote(receipt=2000,base=2000).preview(1000,950))
        assertThrows(IllegalArgumentException::class.java){quote().preview(1000,951)}
        assertThrows(IllegalArgumentException::class.java){quote().preview(1000,0)}
    }
    @Test fun partialFundingAndForeignCurrencyConserveTheFinalBaseCurrencyCent(){
        val first=quote(receipt=300,base=1000).preview(100)
        assertEquals(333L,first.principalCents)
        val second=quote(300,1000,200,667).preview(100)
        val third=quote(300,1000,100,333).preview(200)
        assertEquals(1000L,first.principalCents+second.principalCents+third.principalCents)
        assertEquals(100L,third.changeReceiptCents)
    }
    @Test fun selectedItemsLimitTheCostAndPreserveTheirTaxAndChange(){
        val q=quote(receipt=1802,base=1802).copy(items=listOf(
            PersonDebtItem(0,"Lorem","1",1200,1272,1272),PersonDebtItem(1,"Tea","1",500,530,530)))
        assertEquals(530L,q.itemCapacity(listOf(1)))
        assertEquals(PersonLoanPreview(600,530,70,530),q.preview(600,530,listOf(1)))
        assertEquals(listOf("Tea"),q.fundedItems(530,listOf(1)).map {it.name})
        assertEquals(530L,q.fundedItems(530,listOf(1)).sumOf {it.receiptCents})
        assertThrows(IllegalArgumentException::class.java){q.preview(600,531,listOf(1))}
        assertThrows(IllegalArgumentException::class.java){q.preview(100,100,emptyList())}
        assertThrows(IllegalArgumentException::class.java){q.itemCapacity(listOf(1,1))}
        assertThrows(IllegalArgumentException::class.java){q.itemCapacity(listOf(9))}
    }
    @Test fun partialItemFundingUsesReceiptOrderAndDoesNotReassignTheItem(){
        val q=quote(receipt=1802,base=1802).copy(items=listOf(
            PersonDebtItem(0,"Lorem","1",1200,1272,272),PersonDebtItem(1,"Tea","1",500,530,530)),
            remainingReceiptCents=802,remainingBaseCents=802)
        val funded=q.fundedItems(500,listOf(1,0))
        assertEquals(listOf(0,1),funded.map {it.itemIndex})
        assertEquals(listOf(272L,228L),funded.map {it.receiptCents})
        assertEquals(500L,funded.sumOf {it.receiptCents})
    }
    @Test fun aGuestLenderCreatesAnAmountOwedToThatGuest(){
        val guest=SplitPerson("guest:cat","Cat",animal="🐱")
        val rows=listOf(loan("cash",guest,alex,1272))
        val debt=rows.debtAccounts(1).single()
        assertEquals(guest,debt.person)
        assertFalse(debt.owedToYou)
        assertEquals(1272L,debt.outstandingCents)
        assertTrue(rows.debtAccounts(2).isEmpty())
    }
    @Test fun alreadyFundedOrZeroBaseAmountsCannotCreateAnotherLoan(){
        assertThrows(IllegalArgumentException::class.java){quote(leftReceipt=0,leftBase=0).preview(1000)}
        assertThrows(IllegalArgumentException::class.java){quote(receipt=1000,base=1).preview(1)}
        assertThrows(IllegalArgumentException::class.java){quote().preview(-1)}
    }
    @Test fun moneyInputRejectsNegativeNonFiniteExponentAndExcessPrecision(){
        assertEquals(950L,debtInputCents("9.50"))
        assertEquals(1L,debtInputCents("0.01"))
        listOf("0","-1","NaN","Infinity","1e3","1.001","9,50","").forEach{assertNull(debtInputCents(it))}
    }
    @Test fun bilateralNetIsShownFromEachPersonsPerspectiveAndDoesNotMixPeople(){
        val other=SplitPerson("user:3","Mei",3)
        val rows=listOf(loan("a",remaining=750,offset=200),loan("b",john,alex,200,0,200),
            loan("c",alex,other,100,100))
        val lender=rows.debtAccounts(1)
        assertEquals(2,lender.size)
        assertEquals(750L,lender.first{it.person.id==john.id}.netCents)
        assertEquals(-750L,rows.debtAccounts(2).single().netCents)
        assertEquals(-100L,rows.debtAccounts(3).single().netCents)
        assertTrue(rows.debtAccounts(99).isEmpty())
    }
    @Test fun billSummaryCombinesBothDirectionsAndSettledHistoryIntoOneRow(){
        val rows=listOf(loan("a",principal=1640,remaining=550,offset=1090),loan("b",john,alex,1090,0,1090))
        val pair=rows.splitDebtPairs().single()
        assertEquals(alex,pair.lender)
        assertEquals(john,pair.borrower)
        assertEquals(550L,pair.remainingCents)
        assertTrue(pair.involves(1));assertFalse(pair.involves(3))
        val settled=rows.map {it.copy(remainingCents=0)}.splitDebtPairs().single()
        assertEquals(0L,settled.remainingCents)
    }
    @Test fun settlementScopeSurvivesSerializationForExactRetries(){
        val key=SplitSessionKey(1,"bill-a")
        val request=PersonDebtRequest("REPAY",2,alex,7,550,550,true,settlementKey=key)
        val json=kotlinx.serialization.json.Json {encodeDefaults=true}
        val decoded=json.decodeFromString<PersonDebtRequest>(json.encodeToString(PersonDebtRequest.serializer(),request))
        assertEquals(request,decoded)
        assertNotEquals(request,decoded.copy(settlementKey=key.copy(billId="bill-b")))
    }
    @Test fun partialAndFullRepaymentKeepTheLoanHistoryAndOrdinaryRecordsHaveNoOwedAccount(){
        assertTrue(emptyList<PersonDebtLoan>().debtAccounts(1).isEmpty())
        val partial=listOf(loan("a",remaining=450,repaid=500)).debtAccounts(1).single()
        assertEquals(450L,partial.outstandingCents)
        assertTrue(partial.owedToYou)
        val full=listOf(loan("a",remaining=0,repaid=950)).debtAccounts(1).single()
        assertEquals(0L,full.outstandingCents)
        assertEquals(1,full.loans.size)
    }
}
