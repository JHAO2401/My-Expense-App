package com.example.myexpenseapp.data.entity

import java.math.BigDecimal
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class SplitBillMathTest {
    private val people = listOf(SplitPerson("user:1", "Alice", 1), SplitPerson("user:2", "Bob", 2),
        SplitPerson("guest:10000000-0000-4000-8000-000000000003", "Cat", animal = "🐱"))
    private fun bill(items: List<ReceiptLineItem>, total: String, count: Int = 2, rate: String = "1") = SplitBillDocument(
        receipt = SavedReceipt("10000000-0000-4000-8000-000000000001", 1, "Cafe", 0, true, 0, total, "MYR", null,
            category = null, wallet = null, codes = emptyList(), pages = emptyList(), items = items),
        people = people.take(count), exchangeRate = rate
    )

    @Test fun removingAPersonReturnsTheirSharedPortionsToUnassignedWithoutRepricingOthers() {
        val guest = people.last()
        val document = bill(listOf(ReceiptLineItem("Tea","2","20.00")),"20.00",3)
            .addPortion(0,"1",listOf("user:1")).addPortion(0,"1",listOf("user:1",guest.id))
        val removed = document.removePerson(guest.id)
        assertEquals(listOf("user:1","user:2"),removed.people.map { it.id })
        assertEquals(BigDecimal.ONE,removed.remaining(0))
        assertEquals(1000L,removed.totals().sumOf { it.totalCents })
        assertFalse(removed.itemComplete(0))
        assertTrue(document.itemComplete(0))
    }
    @Test fun ownAccountAndGroupMembershipCannotBeRemovedFromTheBillEditor() {
        val document = bill(listOf(ReceiptLineItem("Tea","1","20.00")),"20.00")
        assertThrows(IllegalArgumentException::class.java) { document.removePerson("user:1") }
        assertThrows(IllegalArgumentException::class.java) { document.copy(groupId=10).removePerson("user:2") }
    }

    @Test fun repeatedTapsCountUnitsAndUndoOnlyTouchesTheSelectedAvatar() {
        var document = bill(listOf(ReceiptLineItem("Tea","3","30.00")),"30.00")
        document = document.assignUnit(0,"user:1").assignUnit(0,"user:1").assignUnit(0,"user:2")
        assertEquals(BigDecimal("2"), document.assignedTo(0,"user:1"))
        assertEquals(BigDecimal.ONE, document.assignedTo(0,"user:2"))
        assertEquals(2, document.portions.size)
        assertTrue(document.itemComplete(0))
        assertThrows(IllegalArgumentException::class.java) { document.assignUnit(0,"user:1") }
        val undone = document.undoUnit(0,"user:1")
        assertEquals(BigDecimal.ONE, undone.assignedTo(0,"user:1"))
        assertEquals(BigDecimal.ONE, undone.assignedTo(0,"user:2"))
        assertEquals(BigDecimal.ONE, undone.remaining(0))
        assertEquals(listOf(1000L,1000L),undone.totals().map { it.totalCents })
        val ownRemoved = undone.undoUnit(0,"user:1")
        assertThrows(IllegalArgumentException::class.java) { ownRemoved.undoUnit(0,"user:1") }
        assertEquals(BigDecimal.ONE, ownRemoved.assignedTo(0,"user:2"))
    }

    @Test fun fractionalLastTapStopsAtTheReceiptQuantityAndAssignmentsClearPaymentStatus() {
        val document = bill(listOf(ReceiptLineItem("Fruit","1.25","10.00")),"10.00")
            .copy(paidPeople=listOf("user:1")).assignUnit(0,"user:1").assignUnit(0,"user:1")
        assertTrue(document.itemComplete(0))
        assertEquals(BigDecimal("1.25"),document.assignedTo(0,"user:1"))
        assertTrue(document.paidPeople.isEmpty())
        assertEquals(BigDecimal("0.25"),document.undoUnit(0,"user:1").assignedTo(0,"user:1"))
    }

    @Test fun guestAnimalAvatarsCannotBeReusedOnTheSameBill() {
        val document = bill(listOf(ReceiptLineItem("Tea","1","10.00")),"10.00",3)
            .let { it.addPortion(0,"1",it.people.map(SplitPerson::id)) }
        val duplicate = document.copy(people=document.people + people.last().copy(id="guest:another",name="Other cat"))
        assertEquals("Choose a different animal avatar for each guest.",duplicate.validationError())
    }

    @Test fun wholeAndSharedQuantitiesUseThePrintedLineAmountOnce() {
        var document = bill(listOf(ReceiptLineItem("Bread","2","10.00"), ReceiptLineItem("Milk","1","5.00")),"16.20")
            .let {it.copy(receipt=it.receipt.copy(tax="1.20"))}
        document = document.addPortion(0,"1",listOf("user:1")).addPortion(0,"1",listOf("user:2"))
            .addPortion(1,"1",listOf("user:1","user:2"))
        assertTrue(document.itemComplete(0)); assertTrue(document.itemComplete(1))
        assertNull(document.validationError())
        assertEquals(listOf(750L,750L),document.totals().map { it.subtotalCents })
        assertEquals(listOf(810L,810L),document.totals().map { it.totalCents })
    }
    @Test fun thirdsAndConvertedAmountsDoNotLoseCents() {
        val document = bill(listOf(ReceiptLineItem("Tea","1","10.00")),"10.00",3,"1.5")
            .let { it.addPortion(0,"1",it.people.map(SplitPerson::id)) }
        assertEquals(listOf(334L,333L,333L),document.totals().map { it.totalCents })
        assertEquals(listOf(501L,500L,499L),document.totals().map { it.baseCents })
    }
    @Test fun oneSharedUnitCanBeAssignedToSeveralPeopleWithoutInventingQuantity() {
        val document = bill(listOf(ReceiptLineItem("Pizza","1","20.00")),"20.00",3)
            .let { it.addPortion(0,"1",it.people.map(SplitPerson::id)) }
        assertEquals(0,document.remaining(0).signum())
        assertEquals(2000L,document.totals().sumOf { it.totalCents })
    }
    @Test fun partialItemsStayUncheckedAndCannotBeConfirmed() {
        val document = bill(listOf(ReceiptLineItem("Tea","2","10.00")),"10.00").addPortion(0,"1",listOf("user:1"))
        assertFalse(document.itemComplete(0))
        assertEquals("Assign all item quantities before confirming.",document.validationError())
        assertEquals(BigDecimal.ONE,document.remaining(0))
    }
    @Test fun fractionalQuantitiesCanBeSharedWithoutOverAssigning() {
        val document = bill(listOf(ReceiptLineItem("Fruit","0.75","9.00")),"9.00")
            .addPortion(0,"0.25",listOf("user:1")).addPortion(0,"0.5",listOf("user:2"))
        assertEquals(listOf(300L,600L),document.totals().map { it.totalCents })
        assertNull(document.validationError())
        assertThrows(IllegalArgumentException::class.java) { document.addPortion(0,"0.01",listOf("user:1")) }
    }
    @Test fun badRecipientsAndQuantitiesAreRejected() {
        val document = bill(listOf(ReceiptLineItem("Tea","1","10.00")),"10.00")
        for (quantity in listOf("0","-1","NaN","2")) assertThrows(IllegalArgumentException::class.java) {
            document.addPortion(0,quantity,listOf("user:1"))
        }
        assertThrows(IllegalArgumentException::class.java) { document.addPortion(0,"1",emptyList()) }
        assertThrows(IllegalArgumentException::class.java) { document.addPortion(0,"1",listOf("unknown")) }
    }
    @Test fun undoReturnsTheEntireRowToItsUnfinishedState() {
        val done = bill(listOf(ReceiptLineItem("Tea","1","10.00")),"10.00").addPortion(0,"1",listOf("user:1"))
        val undone = done.copy(portions = emptyList())
        assertTrue(done.itemComplete(0)); assertFalse(undone.itemComplete(0))
        assertEquals(BigDecimal.ONE,undone.remaining(0))
    }
    @Test fun discountsAndFeesAreIncludedInEveryonesFinalAmount() {
        val document = bill(listOf(ReceiptLineItem("Tea","1","10.00"),ReceiptLineItem("Food","1","20.00")),"27.00")
            .addPortion(0,"1",listOf("user:1")).addPortion(1,"1",listOf("user:2"))
        assertEquals(listOf(900L,1800L),document.totals().map { it.totalCents })
        assertEquals(listOf(-100L,-200L),document.totals().map { it.adjustmentCents })
    }
    @Test fun zeroPricedItemsStillAllocateAReceiptAdjustment() {
        val document = bill(listOf(ReceiptLineItem("Voucher item","1","0")),"1.00")
            .addPortion(0,"1",listOf("user:1","user:2"))
        assertEquals(listOf(50L,50L),document.totals().map { it.totalCents })
    }
    @Test fun completedBillRestoresNamesAnimalPhotosAndAssignments() {
        val document = bill(listOf(ReceiptLineItem("Tea","1","10.00")),"10.00",3)
            .let { it.addPortion(0,"1",it.people.map(SplitPerson::id)) }
        assertEquals(document,document.toJson().splitBillDocument())
        assertEquals("🐱",document.toJson().splitBillDocument()?.people?.last()?.animal)
    }
    @Test fun largeAndSubcentTotalsAreRejectedBeforeRenderingOrSaving() {
        val document = bill(listOf(ReceiptLineItem("Tea","1","10.00")),"10.00").addPortion(0,"1",listOf("user:1"))
        assertNotNull(document.copy(receipt = document.receipt.copy(total="0.001")).validationError())
        assertNotNull(document.copy(receipt = document.receipt.copy(total="1000000000000"),exchangeRate="2").validationError())
    }
    @Test fun cardConsentBasisIgnoresPaymentFlagsAndHostWalletButTracksReviewedAmounts() {
        val original=bill(listOf(ReceiptLineItem("Tea","2","10.00")),"10.00")
            .assignUnit(0,"user:1").assignUnit(0,"user:2")
        val basis=original.cardPaymentBasis()
        assertEquals(basis,original.copy(paidPeople=listOf("user:1"),receipt=original.receipt.copy(walletId=42,wallet="New card"),
            portions=original.portions.map {it.copy(id="different-uuid")}).cardPaymentBasis())
        assertNotEquals(basis,original.copy(receipt=original.receipt.copy(total="12.00")).cardPaymentBasis())
        assertNotEquals(basis,original.copy(exchangeRate="1.2").cardPaymentBasis())
        assertNotEquals(basis,original.copy(people=original.people.reversed()).cardPaymentBasis())
        assertNotEquals(basis,original.undoUnit(0,"user:2").assignUnit(0,"user:1").cardPaymentBasis())
        assertEquals(basis,checkNotNull(original.toJson().splitBillDocument()).cardPaymentBasis())
    }

    @Test fun variedBillsAlwaysAllocateTheExactPrintedAndConvertedTotal() {
        val random = Random(42)
        repeat(300) {
            val cents = random.nextLong(1,10000000)
            val total = BigDecimal(cents).movePointLeft(2).toPlainString()
            val rate = listOf("1","0.22","4.37","1.5")[it % 4]
            val document = bill(listOf(ReceiptLineItem("Shared meal","1",total)),total,3,rate)
                .let { draft -> draft.addPortion(0,"1",draft.people.map(SplitPerson::id)) }
            val quote = document.totals()
            assertEquals(cents,quote.sumOf { person -> person.totalCents })
            assertEquals(BigDecimal(cents).multiply(BigDecimal(rate)).setScale(0,java.math.RoundingMode.HALF_UP).toLong(),
                quote.sumOf { person -> person.baseCents })
            assertTrue(quote.all { person -> person.totalCents >= 0 && person.baseCents >= 0 })
        }
    }
}
