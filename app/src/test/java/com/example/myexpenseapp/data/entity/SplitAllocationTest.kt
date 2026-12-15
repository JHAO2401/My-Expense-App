package com.example.myexpenseapp.data.entity

import java.math.BigDecimal
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class SplitAllocationTest {
    private fun bill(lines: List<ReceiptLineItem> = listOf(ReceiptLineItem("Lunch","1","10.00")),
        total: String = "10.00", rate: String = "1") = SplitBillDocument(
        receipt=SavedReceipt("10000000-0000-4000-8000-000000000001",1,"Cafe",0,true,0,total,"MYR",null,
            category=null,wallet=null,codes=emptyList(),pages=emptyList(),items=lines),
        people=(1L..3L).map {SplitPerson("user:$it","Person $it",it)},exchangeRate=rate)

    @Test fun equalConservesReceiptTaxAndCurrencyRemainders() {
        val doc=bill(total="10.01").withAllocationMode(SplitAllocationMode.EQUAL)
        val totals=doc.totals()
        assertEquals(listOf(334L,334L,333L),totals.map {it.totalCents})
        assertEquals(listOf(334L,333L,333L),totals.map {it.subtotalCents})
        assertEquals(1000L,totals.sumOf {it.itemCents.getValue(0)})
        assertTrue(doc.itemComplete(0))
        assertThrows(IllegalArgumentException::class.java){doc.assignUnit(0,"user:1")}
        assertThrows(IllegalArgumentException::class.java){doc.undoUnit(0,"user:1")}
    }

    @Test fun percentagesKeepTheirWeightsForBothReceiptAndBaseCurrency() {
        val doc=bill(rate="4.123").withAllocationMode(SplitAllocationMode.PERCENTAGE)
            .withPercentage("user:1",3333).withPercentage("user:2",3333).withPercentage("user:3",3334)
        assertNull(doc.allocationError(true))
        assertEquals(listOf(333L,333L,334L),doc.totals().map {it.totalCents})
        assertEquals(listOf(1374L,1374L,1375L),doc.totals().map {it.baseCents})
        assertEquals(doc,doc.toJson().splitBillDocument())
    }

    @Test fun incompletePercentagesPreviewOnlyTheAssignedPartAndCannotConfirm() {
        val doc=bill().withAllocationMode(SplitAllocationMode.PERCENTAGE)
            .withPercentage("user:1",2000).withPercentage("user:2",3000)
        assertEquals(listOf(200L,300L,0L),doc.totals().map {it.totalCents})
        assertNull(doc.allocationError(false))
        assertNotNull(doc.allocationError(true))
        assertFalse(doc.itemComplete(0))
        assertThrows(IllegalArgumentException::class.java){doc.withPercentage("user:3",5001)}
        assertNotNull(doc.copy(percentages=mapOf("stranger" to 10000)).allocationError(false))
        assertNotNull(doc.copy(percentages=mapOf("user:1" to -1)).allocationError(false))
    }

    @Test fun percentageInputAllowsTwoDecimalPlacesAndZeroButRejectsInvalidNumbers() {
        mapOf("" to 0,"0" to 0,"100" to 10000,"33.33" to 3333,"5." to 500,"0.01" to 1).forEach { (text,expected)->
            assertEquals(expected,percentageBasisPoints(text))
        }
        listOf("-1","100.01","1.001","NaN","Infinity","1e2","0,5").forEach {assertNull(percentageBasisPoints(it))}
        assertEquals("33.33",percentageText(3333))
        assertEquals("100",percentageText(10000))
    }

    @Test fun changingAllocationOrPercentagesInvalidatesPaymentAndAssignmentBasis() {
        val original=bill().addPortion(0,"1",listOf("user:1")).copy(paidPeople=listOf("user:1"))
        val changed=original.withAllocationMode(SplitAllocationMode.PERCENTAGE)
        assertTrue(changed.portions.isEmpty())
        assertTrue(changed.paidPeople.isEmpty())
        val approved=changed.withPercentage("user:1",5000).copy(paidPeople=listOf("user:1"))
        assertTrue(approved.withPercentage("user:2",5000).paidPeople.isEmpty())
        assertTrue(changed.withAllocationMode(SplitAllocationMode.DEFAULT).percentages.isEmpty())
    }

    @Test fun manySmallLinesConserveBothRowsAndPersonColumnsWithoutNegativeCents() {
        val random=Random(42)
        repeat(100) {
            val cents=List(random.nextInt(1,30)){random.nextInt(0,30).toLong()}
            val sum=cents.sum().coerceAtLeast(1)
            val lines=cents.mapIndexed {i,c->ReceiptLineItem("Item $i","1",BigDecimal.valueOf(c,2).toPlainString())}
            for(mode in listOf(SplitAllocationMode.EQUAL,SplitAllocationMode.PERCENTAGE)) {
                val doc=bill(lines,BigDecimal.valueOf(sum,2).toPlainString()).withAllocationMode(mode).let {
                    if(mode==SplitAllocationMode.PERCENTAGE)it.copy(percentages=mapOf("user:1" to 1250,"user:2" to 3750,"user:3" to 5000)) else it
                }
                val totals=doc.totals()
                assertEquals(sum,totals.sumOf {it.totalCents})
                cents.forEachIndexed {index,c->assertEquals(c,totals.sumOf {it.itemCents.getValue(index)})}
                totals.forEach {assertEquals(it.subtotalCents,it.itemCents.values.sum());assertTrue(it.itemCents.values.all {c->c>=0})}
            }
        }
    }
}
