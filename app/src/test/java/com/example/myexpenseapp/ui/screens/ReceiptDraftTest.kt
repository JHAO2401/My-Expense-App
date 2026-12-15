package com.example.myexpenseapp.ui.screens

import com.example.myexpenseapp.data.entity.ReceiptAdjustmentUnit
import com.example.myexpenseapp.data.entity.ReceiptLineItem
import com.example.myexpenseapp.data.entity.ReceiptParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

@RunWith(JUnit4::class)
class ReceiptDraftTest {

    @Test
    fun offersAnOcrNameCorrectionOnlyWhenAUserRequestedReview() {
        val text = "SHOP\nOrder Items:\n1 TEHM RM 4.20\nSubtotal RM 4.20\nTOTAL RM 4.20"
        val original = ReceiptDraft.from(ReceiptParser.parse(listOf(text)), text, emptyList())
        val reading = ReceiptParser.parse(listOf(text.replace("TEHM", "TEH")))
        assertNull(original.withOcrReread(reading, emptyList(), allowPartial = true))
        val candidate = requireNotNull(
            original.withOcrReread(reading, emptyList(), allowPartial = true, manualReview = true)
        )
        assertEquals("TEH", candidate.items.single().name)
        assertEquals("4.20", candidate.total)
    }

    @Test
    fun acceptsConfirmedOcrRowsAfterManualItemEditsAndKeepsEditedMerchantAndTotal() {
        val text = "SHOP\nOrder Items:\n2 Tea RM 8.00\nSubtotal RM 8.00\nTOTAL RM 8.00"
        val reading = ReceiptParser.parse(listOf(text))
        val original = ReceiptDraft.from(reading, text, emptyList())
        val edited = original.copy(
            merchant = "My shop", total = "9.50",
            items = listOf(ReceiptLineItem("OCR typo", "1", "4.00"))
        )
        assertNull(original.withOcrReread(reading, emptyList(), allowPartial = true, manualReview = true))
        val suggestion = requireNotNull(
            original.withOcrReread(reading, listOf(reading), allowPartial = true, manualReview = true)
        )
        val applied = requireNotNull(edited.mergeRereadProposal(original, suggestion, itemsWereRead = true))
        assertEquals(original.items, applied.items)
        assertEquals("My shop", applied.merchant)
        assertEquals("9.50", applied.total)
        assertNull(original.withOcrReread(reading.copy(currency = "USD"), listOf(reading), allowPartial = true, manualReview = true))
    }

    @Test
    fun replacesAnItemSumWithAReadTotalAndRecoversMissingTax() {
        val first = ReceiptParser.parse(listOf("SHOP\nOrder Items:\n1 Tea RM 8.00"))
        val original = ReceiptDraft.from(first, "", emptyList())
        val reading = ReceiptParser.parse(listOf(
            "SHOP\nOrder Items:\n1 Tea RM 8.00\n1 Roll RM 2.00\nSubtotal RM 10.00\nSST RM 0.60\nTOTAL RM 10.60"
        ))
        val suggestion = requireNotNull(
            original.withOcrReread(reading, emptyList(), allowPartial = true, manualReview = true)
        )
        val applied = requireNotNull(original.mergeRereadProposal(original, suggestion, itemsWereRead = true))
        assertEquals(listOf("Tea", "Roll"), applied.items.map { it.name })
        assertEquals("10.00", applied.subtotal)
        assertEquals("0.60", applied.tax)
        assertEquals("10.60", applied.total)
        assertEquals(false, applied.totalFromItems)
    }

    @Test
    fun showsInvoiceGoodsAlongsideTheirSubtotalAndSeparateDeliveryFee() {
        val parsed = ReceiptParser.parse(listOf(
            "INVOICE\nDate: 2026-11-18\nPayment Status RM 249.00\nOrder Items:\nCrystal Lama (Qty:\n1) RM 199.00\nDelivery Fee RM 50.00\nTotal Amount RM 249.00"
        ))
        val draft = ReceiptDraft.from(parsed, "", emptyList())
        assertEquals(listOf(ReceiptLineItem("Crystal Lama", "1", "199.00", "199.00")), draft.items)
        assertEquals("199.00", draft.subtotal)
        assertEquals("50.00", draft.charges.single().amount)
        assertEquals("249.00", draft.total)
        assertEquals("249.00", draft.recalculate().total)
    }

    @Test
    fun avoidsDoubleAddingFeesAlreadyIncludedInThePrintedSubtotal() {
        val parsed = ReceiptParser.parse(listOf("SHOP\n08/04/2025\n1 Milk RM 20.00\n1 Delivery bag RM 2.00\nDelivery fee RM 5.00\nService charge RM 1.00\nSubtotal RM 28.00\nTax 6%\nTOTAL RM 29.68"))
        val draft = ReceiptDraft.from(parsed, "", emptyList())
        assertEquals("22.00", draft.subtotal)
        assertEquals("29.68", draft.total)
        assertEquals("29.68", draft.recalculate().total)
        assertEquals(2, draft.snapshot(1, null, null).charges.size)
    }

    @Test
    fun keepsFeePercentagesWhenConvertingCurrenciesAndBack() {
        val original = ReceiptDraft(
            currency = "MYR", subtotal = "100.00", tax = "6", taxUnit = ReceiptAdjustmentUnit.PERCENT,
            charges = listOf(
                com.example.myexpenseapp.data.entity.ReceiptCharge("Delivery", "5.00"),
                com.example.myexpenseapp.data.entity.ReceiptCharge("Service charge", "10", ReceiptAdjustmentUnit.PERCENT)
            )
        ).recalculate()
        assertEquals("121.90", original.total)
        val converted = requireNotNull(original.convertCurrency("USD", mapOf("MYR" to 1.0, "USD" to 0.23)))
        assertEquals("1.15", converted.charges[0].amount)
        assertEquals("10", converted.charges[1].amount)
        val restored = requireNotNull(converted.convertCurrency("MYR", mapOf("MYR" to 1.0, "USD" to 0.23)))
        assertEquals("5.00", restored.charges[0].amount)
        assertEquals("121.90", restored.total)
    }

    @Test
    fun derivesMissingItemSubtotalWithAmountAndPercentageFees() {
        val parsed = ReceiptParser.parse(listOf("SHOP\n08/04/2025\nDelivery RM 5.00\nService charge 10%\nTax 6%\nTOTAL RM 121.90"))
        val draft = ReceiptDraft.from(parsed, "", emptyList())
        assertEquals("100.00", draft.subtotal)
        assertEquals("121.90", draft.recalculate().total)
    }

    @Test
    fun remembersWhichDateAndTimeWereDetected() {
        val parsed = ReceiptParser.parse(listOf("BLACK HIDE\nDate: 25/03/25 Time: 07:22 PM\nTOTAL 334.0"))
        val draft = ReceiptDraft.from(parsed, "", emptyList())
        assertEquals("25/03/2025", draft.date)
        assertEquals("7:22 PM", draft.time)
        assertEquals(java.time.LocalTime.of(19, 22), ReceiptParser.parseTime(draft.time))
        assertEquals(true, draft.dateDetected)
        assertEquals(true, draft.timeDetected)
        val missing = ReceiptDraft.from(ReceiptParser.parse(listOf("FOO CAFE\nTOTAL 10.0")), "", emptyList())
        assertEquals(false, missing.dateDetected)
        assertEquals(false, missing.timeDetected)
    }

    @Test
    fun preservesPrintedTaxRateWhenConvertingAndSavingDetails() {
        val parsed = ReceiptParser.parse(listOf("Austin, TX 73301\n03/04/2026 2:37 PM\nSubtotal $35.73\nTax (8.25%) $2.95\nTOTAL $38.68"))
        val converted = requireNotNull(ReceiptDraft.from(parsed, "", emptyList()).convertCurrency("MYR", mapOf("MYR" to 1.0, "USD" to 0.2)))
        assertEquals("14.75", converted.tax)
        assertEquals("8.25", converted.taxRate)
        val saved = converted.snapshot(userId = 1, wallet = null, category = null)
        assertEquals("14.75", saved.tax)
        assertEquals("8.25", saved.taxRate)
        assertEquals(ReceiptAdjustmentUnit.AMOUNT, saved.taxUnit)
    }

    @Test
    fun currencyRoundTripKeepsOriginalMoneyAndPercentage() {
        val rates = mapOf("MYR" to 1.0, "USD" to 0.23)
        val original = ReceiptDraft(
            currency = "MYR", subtotal = "1.00", total = "1.06",
            tax = "6", taxUnit = ReceiptAdjustmentUnit.PERCENT,
            items = listOf(ReceiptLineItem("Milk", "1", "1.00"))
        )
        val dollars = requireNotNull(original.convertCurrency("USD", rates))
        assertEquals("0.24", dollars.total)
        assertEquals("0.23", dollars.items.single().amount)
        assertEquals("6", dollars.tax)
        val restored = requireNotNull(dollars.convertCurrency("MYR", rates))
        assertEquals("1.06", restored.total)
        assertEquals("1.00", restored.subtotal)
    }

    @Test
    fun addsTaxPercentageAndSubtractsDiscountAmount() {
        val draft = ReceiptDraft(
            currency = "MYR", subtotal = "100.00",
            tax = "6", taxUnit = ReceiptAdjustmentUnit.PERCENT,
            discount = "10.00", discountUnit = ReceiptAdjustmentUnit.AMOUNT
        )
        assertEquals("96.00", draft.recalculate().total)
    }

    @Test
    fun preservesPrintedTotalWithoutAddingTaxTwice() {
        val result = ReceiptParser.parse(listOf("FOO CAFE\n19/11/2026\nSubtotal 34.91\nGST 6%\nTotal RM 37.00"))
        val draft = ReceiptDraft.from(result, "", emptyList())
        assertEquals("37.00", draft.total)
        assertEquals("37.00", draft.recalculate().total)
    }

    @Test
    fun rereadRestoresTheMissingBlackHideItemUsingThePrintedSubtotal() {
        val original = ReceiptDraft.from(ReceiptParser.parse(listOf(
            "BLACK HIDE\n25/03/25 07:22 PM\n1 ENTREE PLATTER 39.0\n1 EYE FILLET 270G 85.0\n" +
                "1 RIB EYE 350G 96.0\n2 CHEDDAR MASH 21.0\n1 RED WINE 15.0\nSubtotal 334.0\nTOTAL 334.0"
        )), "", emptyList())
        val rereadText = """
            Order Items:
            1 ENTREE PLATTER 39.0
            1 STRIPLOIN 300G 78.0
            1 EYE FILLET 270G 85.0
            1 RIB EYE 350G 96.0
            2 CHEDDAR MASH 21.0
            1 RED WINE 15.0
        """.trimIndent()
        val rows = ReceiptParser.parse(listOf(rereadText)).items
        val updated = requireNotNull(original.withReconciledItems(rows))
        assertEquals(5, original.items.size)
        assertEquals(6, updated.items.size)

        val falseMatch = original.copy(items = listOf(ReceiptLineItem("Subtoa", "1", "334.00")))
        assertEquals(true, falseMatch.needsItemReread())
        assertEquals(rows, falseMatch.withReconciledItems(rows)?.items)
        assertNull(original.copy(items = emptyList()).withReconciledItems(falseMatch.items))
        assertEquals(ReceiptLineItem("STRIPLOIN 300G", "1", "78.00", "78.00"), updated.items[1])
        assertEquals(ReceiptLineItem("CHEDDAR MASH", "2", "21.00", "10.50"), updated.items[4])
        assertEquals("334.00", updated.total)

        val incorrect = ReceiptParser.parse(listOf(rereadText.replace("78.0", "73.0"))).items
        assertNull(original.withReconciledItems(incorrect))
    }

    @Test
    fun rereadRecoversMissingItemsEvenWhenTheFirstReadHasNoSubtotal() {
        val initialText = "SHOP\nOrder Items:\n1 MILK RM8.00"
        val original = ReceiptDraft.from(ReceiptParser.parse(listOf(initialText)), initialText, emptyList())
        val text = "$initialText\n2 BREAD RM5.20"
        val read = ReceiptParser.parse(listOf(text))

        assertNull(original.withOcrReread(read, emptyList(), allowPartial = false))
        val confirmed = requireNotNull(original.withOcrReread(read, listOf(read), allowPartial = false))
        assertEquals(listOf("MILK", "BREAD"), confirmed.items.map { it.name })
        assertEquals("13.20", confirmed.total)
        assertEquals(true, confirmed.totalFromItems)

        val printedSummary = ReceiptParser.parse(listOf("$text\nSubtotal RM13.20\nTOTAL RM13.20"))
        val verified = requireNotNull(original.withOcrReread(printedSummary, emptyList(), allowPartial = false))
        assertEquals("13.20", verified.subtotal)
        assertEquals("13.20", verified.total)
        assertEquals(false, verified.totalFromItems)
    }

    @Test
    fun rereadUsesTheItemSubtotalWhenAPrintedSubtotalIncludesFees() {
        val original = ReceiptDraft.from(ReceiptParser.parse(listOf(
            "SHOP\n08/04/2025\n1 Milk 20.00\nDelivery fee 5.00\nSubtotal 27.00\nTOTAL 27.00"
        )), "", emptyList())
        val rows = ReceiptParser.parse(listOf("Order Items:\n1 Milk 20.00\n1 Bread 2.00")).items
        val updated = requireNotNull(original.withReconciledItems(rows))

        assertEquals("22.00", updated.subtotal)
        assertEquals("27.00", updated.total)
        assertEquals(original.charges, updated.charges)
    }

    @Test
    fun keepsNetSubtotalDiscountAndServiceChargeFromBeingAppliedTwice() {
        val receipt = ReceiptParser.parse(listOf(
            "GUEST CHECK\nDate: 23/08/2025\n1 Dessert 25.00\nF.O.C. -25.00\n" +
                "2 Dinner 675.00\nSubtotal 675.00\nServ. Charge (10%) 67.50\nTOTAL 742.50"
        ))
        val draft = ReceiptDraft.from(receipt, "", emptyList())

        assertEquals(listOf("Dessert", "Dinner"), draft.items.map { it.name })
        assertEquals("700.00", draft.subtotal)
        assertEquals("25.00", draft.discount)
        assertEquals("67.50", draft.charges.single().amount)
        assertEquals("742.50", draft.total)
        assertEquals("742.50", draft.recalculate().total)
    }

    @Test
    fun separatesThePenangKayuGoodsTaxRoundingAndCashFromThePrintedRows() {
        val text = """
            ORIGINAL PENANG KAYU
            NASI KANDAR SDN BHD
            REG MC#03 KANDAR
            19/06/2024 10:40 PM 160628
            Table No. 22 1CT
            TEH TARIK RM4. 30
            TEA O LIMAU SEJUK RM4. 50
            2 No
            TAXABLE AMT RM8. 80
            SERVICE TAX 6% RM0. 53
            SUBTOTAL RM9. 33
            ROUNDING RM0. 02
            SUBTOTAL RM9. 35
            RM20 RM20. 00
            CHANGE RM10. 65
            Invoice No. 157444
        """.trimIndent()
        val recognized = ReceiptParser.parse(listOf(text))
        val draft = ReceiptDraft.from(recognized, text, emptyList())

        assertEquals(listOf(
            ReceiptLineItem("TEH TARIK", "1", "4.30", "4.30"),
            ReceiptLineItem("TEA O LIMAU SEJUK", "1", "4.50", "4.50")
        ), draft.items)
        assertEquals("ORIGINAL PENANG KAYU", draft.merchant)
        assertEquals("19/06/2024", draft.date)
        assertEquals("10:40 PM", draft.time)
        assertEquals("MYR", draft.currency)
        assertEquals("8.80", draft.subtotal)
        assertEquals("0.53", draft.tax)
        assertEquals("6", draft.taxRate)
        assertEquals("0.02", draft.charges.single().amount)
        assertEquals("9.35", draft.total)
        assertEquals("9.35", draft.recalculate().total)
        assertEquals("Cash", recognized.paymentMethod)
        assertEquals("157444", recognized.receiptNumber)

        val unconfirmed = text.replace("ROUNDING RM0. 02", "").replace("CHANGE RM10. 65", "")
        assertNull(ReceiptParser.parse(listOf(unconfirmed)).total)
    }

    @Test
    fun fillsAnUnreadTotalFromTheItemAmountsAndUpdatesItWhenItemsChange() {
        val text = "SHOP\n19/06/2024\nOrder Items:\n1 TEH TARIK RM4.30\n1 TEA O LIMAU RM4.50\nSERVICE TAX RM0.53"
        val draft = ReceiptDraft.from(ReceiptParser.parse(listOf(text)), text, emptyList())

        assertEquals("8.80", draft.total)
        assertEquals(true, draft.totalFromItems)
        val edited = draft.updateItem(0, draft.items[0].copy(amount = "4.40"), true)
        assertEquals("8.90", edited.total)
        assertEquals(true, edited.totalFromItems)
        val removed = edited.copy(items = edited.items.drop(1)).onItemAmountsChanged()
        assertEquals("4.50", removed.total)

        val numbered = draft.updateItem(0, draft.items[0].copy(itemCode = "A0955E"), false)
        val rereadText = text.replace("RM4.30", "RM4.40")
        val reread = ReceiptDraft.from(ReceiptParser.parse(listOf(rereadText)), rereadText, emptyList())
        val merged = numbered.updateSuggestions(draft, reread)
        assertEquals("A0955E", merged.items[0].itemCode)
        assertEquals("8.80", merged.total)

        val foundTotal = ReceiptDraft.from(ReceiptParser.parse(listOf(text + "\nTOTAL RM9.33")), text, emptyList())
        assertEquals("9.33", draft.updateSuggestions(draft, foundTotal).total)
        assertEquals(false, foundTotal.totalFromItems)
        val noPrices = ReceiptDraft.from(ReceiptParser.parse(listOf("SHOP\nReceipt unavailable")), "", emptyList())
        assertEquals("", noPrices.total)
    }

    @Test
    fun recalculatesSubtotalAfterAnItemAmountChanges() {
        val original = ReceiptDraft(
            currency = "MYR", subtotal = "10.00", total = "10.60",
            tax = "6", taxUnit = ReceiptAdjustmentUnit.PERCENT,
            items = listOf(ReceiptLineItem("Milk", "2", "10.00", "5.00"))
        )
        val updated = original.updateItem(0, ReceiptLineItem("Milk", "3", "15.00", "5.00"), true)
        assertEquals("15.00", updated.subtotal)
        assertEquals("15.90", updated.total)
    }
}
