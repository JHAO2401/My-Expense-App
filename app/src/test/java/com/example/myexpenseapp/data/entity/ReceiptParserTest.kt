package com.example.myexpenseapp.data.entity

import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

@RunWith(JUnit4::class)
class ReceiptParserTest {

    @Test
    fun readsMalayItemsAndKeepsSubtotalTaxDiscountAndPaymentSeparate() {
        val receipt = ReceiptParser.parse(listOf(
            """
            Kedai Seri
            Resit Jualan
            Tarikh: 21/11/2026 Masa: 15:20
            Nama Barang Kuantiti Harga Amaun
            Nasi goreng (Kuantiti: 2)
            RM 15.00
            Teh tarik (Kuantiti: 1) RM 3.00
            Jumlah kecil RM 18.00
            Caj perkhidmatan RM 1.00
            Cukai perkhidmatan RM 1.08
            Diskaun RM 0.50
            Jumlah perlu dibayar RM 19.58
            Tunai RM 20.00
            Baki RM 0.42
            """.trimIndent()
        ))

        assertEquals("Kedai Seri", receipt.merchant)
        assertEquals(LocalDate.of(2026, 11, 21), receipt.date)
        assertEquals(LocalTime.of(15, 20), receipt.time)
        assertEquals(listOf("Nasi goreng", "Teh tarik"), receipt.items.map { it.name })
        assertEquals(listOf("2", "1"), receipt.items.map { it.quantity })
        assertEquals(listOf("15.00", "3.00"), receipt.items.map { it.amount })
        assertEquals(listOf(ReceiptCharge("Caj perkhidmatan", "1.00")), receipt.charges)
        assertEquals("18.00", receipt.subtotal)
        assertEquals("1.08", receipt.tax)
        assertEquals("0.50", receipt.discount)
        assertEquals("19.58", receipt.total)
    }

    @Test
    fun readsTraditionalChineseAndFullWidthReceiptNumbers() {
        val receipt = ReceiptParser.parse(listOf(
            """
            收據
            小林茶館
            日期：２０２６年１１月２１日　時間：１５：２０
            商品名稱 數量 單價 金額
            奶茶（數量：２） RM １２．００
            １×菠蘿包 RM ４．５０
            小計 RM １６．５０
            服務費 RM １．００
            稅額 RM １．０５
            折扣 RM ０．５０
            實付金額 RM １８．０５
            現金 RM ２０．００
            找零 RM １．９５
            """.trimIndent()
        ))

        assertEquals("小林茶館", receipt.merchant)
        assertEquals(LocalDate.of(2026, 11, 21), receipt.date)
        assertEquals(LocalTime.of(15, 20), receipt.time)
        assertEquals(listOf("奶茶", "菠蘿包"), receipt.items.map { it.name })
        assertEquals(listOf("2", "1"), receipt.items.map { it.quantity })
        assertEquals(listOf("12.00", "4.50"), receipt.items.map { it.amount })
        assertEquals(listOf(ReceiptCharge("服務費", "1.00")), receipt.charges)
        assertEquals("16.50", receipt.subtotal)
        assertEquals("1.05", receipt.tax)
        assertEquals("0.50", receipt.discount)
        assertEquals("18.05", receipt.total)
    }

    @Test
    fun keepsWrappedInvoiceItemsSeparateFromPaymentAndDelivery() {
        val receipt = ReceiptParser.parse(listOf(
            """
            INVOICE
            Invoice # INV-2026-000123
            Date: 2026-11-18
            Bill To:
            member
            Phone: 011-1234 5678
            Email: member@example.com
            Address: N/A
            Payment Status: RM 249.00
            Order Items:
            Crystal Lama (Qty:
            1) RM 199.00
            Bracelet: 18K - L
            Delivery Fee: RM 50.00
            Total Amount: RM 249.00
            """.trimIndent()
        ))

        assertEquals(listOf(ReceiptLineItem("Crystal Lama", "1", "199.00", "199.00")), receipt.items)
        assertEquals(listOf(ReceiptCharge("Delivery Fee", "50.00")), receipt.charges)
        assertEquals("249.00", receipt.total)
    }

    @Test
    fun readsQuantityLabelsAndPricesAcrossInvoiceRows() {
        val rows = listOf(
            "Crystal Lama (Qty: 2) RM 199.00",
            "Crystal Lama (Qty: 2)\nRM 199.00",
            "Crystal Lama (Qty:\n2) RM 199.00",
            "Crystal Lama (Qty: RM 199.00\n2)",
            "Crystal Lama\n(Qty: 2)\nRM 199.00"
        )
        rows.forEach { row ->
            val receipt = ReceiptParser.parse(listOf("SHOP\n2026-11-18\nOrder Items:\n$row\nTotal Amount RM 199.00"))
            assertEquals(row, listOf(ReceiptLineItem("Crystal Lama", "2", "199.00", "99.50")), receipt.items)
        }
    }

    @Test
    fun joinsItemNamesWithTheirOwnFollowingPrice() {
        val receipt = ReceiptParser.parse(listOf(
            "SHOP\n2026-11-18\nItems:\nCrystal Lama\nRM 199.00\nGift Box\nRM 10.00\nSubtotal RM 209.00\nDelivery Fee RM 50.00\nTotal RM 259.00"
        ))
        assertEquals(listOf("Crystal Lama", "Gift Box"), receipt.items.map { it.name })
        assertEquals(listOf("199.00", "10.00"), receipt.items.map { it.amount })
        assertEquals("209.00", receipt.subtotal)
    }

    @Test
    fun doesNotUseFeesOrTotalsAsAMissingProductPrice() {
        val receipt = ReceiptParser.parse(listOf(
            "SHOP\n2026-11-18\nOrder Items:\nCrystal Lama (Qty: 1)\nDelivery Fee:\nRM 50.00\nTotal Amount:\nRM 249.00"
        ))
        assertEquals(emptyList<ReceiptLineItem>(), receipt.items)
        assertEquals(listOf(ReceiptCharge("Delivery Fee", "50.00")), receipt.charges)
        assertEquals("249.00", receipt.total)
    }

    @Test
    fun recoversHeaderTimeWithoutMistakingPricesForTime() {
        for (timestamp in listOf("ll:l8", "11 18", "11.18", "11：18")) {
            val receipt = ReceiptParser.parse(listOf("Kmart Australia Ltd\nDate: 08/04/2025 " + timestamp + "\n1 Milk RM 11.18\nTOTAL RM 11.18\nClosed at 12:50"))
            assertEquals(LocalTime.of(11, 18), receipt.time)
        }
        assertNull(ReceiptParser.parse(listOf("SHOP\nDate: 08/04/2025\n1 Milk RM 11.18\nTOTAL RM 11.18")).time)
    }

    @Test
    fun separatesDeliveryAndFeesFromGoodsAndRemovesEmbeddedCurrencies() {
        val receipt = ReceiptParser.parse(listOf(
            "SHOP\n08/04/2025 11:18\n1 RM Milk RM 20.00\n1 Delivery bag RM 2.00\nDelivery fee RM 5.00\nService charge RM 1.00\nSubtotal RM 28.00\nTax 6%\nTOTAL RM 29.68"
        ))
        assertEquals(listOf("Milk", "Delivery bag"), receipt.items.map { it.name })
        assertEquals(listOf("Delivery fee", "Service charge"), receipt.charges.map { it.name })
        assertEquals(listOf("5.00", "1.00"), receipt.charges.map { it.amount })
        assertEquals("28.00", receipt.subtotal)
        assertEquals("29.68", receipt.total)
    }

    @Test
    fun keepsTheKmartItemsWithoutCurrencyWordsOrEmptyFees() {
        val receipt = ReceiptParser.parse(listOf(
            "Kmart Australia Ltd\nDate: 08/04/2025 11:18\nItem Description\n1. RM Limited Edition Chihuahua RM 1997.00\n2. Melissa Mitchell, Ltd, Ed. RM 19.95\n3. Reese's Peanut Butter Cups 3 RM 3.95\nSubtotal RM 2020.90\nTOTAL RM 2020.90"
        ))
        assertEquals(3, receipt.items.size)
        assertEquals("Limited Edition Chihuahua", receipt.items[0].name)
        assertEquals("Melissa Mitchell, Ltd, Ed.", receipt.items[1].name)
        assertEquals("Reese's Peanut Butter Cups 3", receipt.items[2].name)
        assertEquals(LocalTime.of(11, 18), receipt.time)
        assertEquals(emptyList<ReceiptCharge>(), receipt.charges)
    }


    @Test
    fun readsNumberedUsItemsTaxRateAndLocaleWithoutInventingALogoMerchant() {
        val receipt = ReceiptParser.parse(listOf(
            """
            350 River Road
            Austin, TX 73301
            (512) 555-0142
            03/04/2026, 2:37 PM
            1. Thermal Roll 80mm 3pk $8.99
            2. Receipt Holder Binder $14.50
            3. Archival Ink Ribbon $6.75
            4. Label Maker Tape 12mm $5.49
            Subtotal $35.73
            Tax (8.25%) $2.95
            TOTAL $38.68
            Visa Debit ****4821
            Auth Code A73190
            Entry Chip
            Amount 38.68
            ITEMS SOLD: 4
            TC842010304261533
            Thank you for shopping
            """.trimIndent()
        ))
        assertNull(receipt.merchant)
        assertEquals("USD", receipt.currency)
        assertEquals(LocalDate.of(2026, 3, 4), receipt.date)
        assertEquals(LocalTime.of(14, 37), receipt.time)
        assertEquals(4, receipt.items.size)
        assertEquals(listOf("Thermal Roll 80mm 3pk", "Receipt Holder Binder", "Archival Ink Ribbon", "Label Maker Tape 12mm"), receipt.items.map { it.name })
        assertEquals(listOf("1", "1", "1", "1"), receipt.items.map { it.quantity })
        assertEquals("35.73", receipt.subtotal)
        assertEquals("2.95", receipt.tax)
        assertEquals("8.25", receipt.taxRate)
        assertEquals(ReceiptAdjustmentUnit.AMOUNT, receipt.taxUnit)
        assertEquals("38.68", receipt.total)
        assertEquals("Shopping", receipt.category)
    }

    @Test
    fun ignoresWebsiteControlsAndReadsPurchasedItems() {
        val receipt = ReceiptParser.parse(listOf(
            """
            Tripadvi... ^ Edit mage
            Google Images
            FOO FOOD CAFE
            TAX INVOICE
            Date: 24/09/2015 Time: 13:04
            2 MILK 5.00 10.00
            1 CHICKEN RICE 24.91
            Subtotal 34.91
            GST 6% 34.91
            TOTAL RM 37.00
            """.trimIndent()
        ))

        assertEquals("FOO FOOD CAFE", receipt.merchant)
        assertEquals(2, receipt.items.size)
        assertEquals(ReceiptLineItem("MILK", "2", "10.00", "5.00"), receipt.items[0])
        assertEquals("CHICKEN RICE", receipt.items[1].name)
        assertEquals("34.91", receipt.subtotal)
        assertEquals("37.00", receipt.total)
        assertEquals("6", receipt.tax)
        assertEquals(ReceiptAdjustmentUnit.PERCENT, receipt.taxUnit)
    }

    @Test
    fun prefersTheTotalCurrencyOverForeignCurrencyTender() {
        val receipt = ReceiptParser.parse(listOf("FOO CAFE\n19/11/2026\nTOTAL RM 10.00\nTender SGD 5.00"))
        assertEquals("MYR", receipt.currency)
        assertEquals("10.00", receipt.total)
    }

    @Test
    fun avoidsDuplicatingOverlappingLongReceiptPhotos() {
        val receipt = ReceiptParser.parse(listOf(
            "FOO CAFE\n19/11/2026\n1 LATTE 5.00\n1 TOAST 4.00",
            "1 LATTE 5.00\n1 TOAST 4.00\n1 TEA 3.00\nTOTAL RM 12.00"
        ))
        assertEquals(3, receipt.items.size)
        assertEquals("12.00", receipt.total)
    }

    @Test
    fun recognizesAmountsFromTheBlackHideExample() {
        val receipt = ReceiptParser.parse(listOf(
            """
            BLACK HIDE
            QUEEN'S WHARF
            Level 4, The Terrace
            RECEIPT
            Date: 25/03/25 Time: 07:22 PM
            1 ENTRÉE PLATTER 39.0
            1 STRIPLOIN 300G
            78.0
            1 EYE FILLET 270G 85.0
            1 RIB EYE 350G 96.0
            2 CHEDDAR MASH 21.0
            1 RED WINE 15.0
            Subtotal 334.0
            TOTAL 334.0
            """.trimIndent()
        ), merchantHints = listOf("QUEEN'S WHARF", "BLACK HIDE"))

        assertEquals("BLACK HIDE", receipt.merchant)
        assertEquals(6, receipt.items.size)
        assertEquals(ReceiptLineItem("STRIPLOIN 300G", "1", "78.00", "78.00"), receipt.items[1])
        assertEquals("CHEDDAR MASH", receipt.items[4].name)
        assertEquals("2", receipt.items[4].quantity)
        assertEquals("334.00", receipt.total)
        assertEquals(LocalDate.of(2025, 3, 25), receipt.date)
        assertEquals(LocalTime.of(19, 22), receipt.time)
    }

    @Test
    fun treatsTruncatedSubtotalAsASummaryEvenWhenEveryItemIsMissing() {
        val firstRead = ReceiptParser.parse(listOf(
            "BLACK HIDE\nDate: 25/03/25 Time: 07:22 PM\nSubtoa 334.0\nTOTAL 334.0"
        ))
        assertEquals(emptyList<ReceiptLineItem>(), firstRead.items)
        assertEquals("334.00", firstRead.subtotal)
        assertEquals("334.00", firstRead.total)

        val reread = ReceiptParser.parse(listOf(
            "BLACK HIDE\n25/03/25\n1 STRIPLOIN 300G 78.00\nSubtoa\n78.00\nTOTAL 78.00"
        ))
        assertEquals(listOf(ReceiptLineItem("STRIPLOIN 300G", "1", "78.00", "78.00")), reread.items)
        assertEquals("78.00", reread.subtotal)
    }

    @Test
    fun readsItemCodesSeparatelyFromQuantitiesAndDescriptions() {
        val receipt = ReceiptParser.parse(listOf(
            """
            SHOP
            Date: 13/05/2025
            Order Items:
            0009555123456 LOTUSS ROS RM1.79
            2 A0955E BROWN RICE RM8.50
            RM98765 3 CURRY PASTE RM6.00
            SKU X7
            TEH TARIK RM4.30
            1 100 PLUS 350ML RM2.60
            1 7-UP RM2.50
            1 3-IN-1 COFFEE RM3.00
            GRAND TOTAL RM28.69
            """.trimIndent()
        ))

        assertEquals(listOf("0009555123456", "A0955E", "RM98765", "X7", null, null, null), receipt.items.map { it.itemCode })
        assertEquals(listOf("1", "2", "3", "1", "1", "1", "1"), receipt.items.map { it.quantity })
        assertEquals(
            listOf("LOTUSS ROS", "BROWN RICE", "CURRY PASTE", "TEH TARIK", "100 PLUS 350ML", "7-UP", "3-IN-1 COFFEE"),
            receipt.items.map { it.name }
        )
        assertEquals(listOf("1.79", "8.50", "6.00", "4.30", "2.60", "2.50", "3.00"), receipt.items.map { it.amount })
    }

    @Test
    fun acceptsWebsiteQrLinksAndRejectsNonWebPayloads() {
        assertEquals("https://example.com/receipt/123", receiptWebLink("https://example.com/receipt/123"))
        assertEquals("https://www.example.com/receipt?id=123", receiptWebLink("www.example.com/receipt?id=123"))
        assertNull(receiptWebLink("123456789"))
        assertNull(receiptWebLink("javascript:alert(1)"))
        assertNull(receiptWebLink("https://login@example.com/receipt"))
    }

    @Test
    fun combinesHeaderAndPaymentFromDifferentPhotos() {
        val receipt = ReceiptParser.parse(listOf(
            """
            TAX INVOICE
            AEON
            Date: 19/11/2026
            Time: 14:30
            Receipt No: 00452-A
            Subtotal 81.00
            """.trimIndent(),
            """
            Subtotal 81.00
            SST 6% RM 4.50
            GRAND TOTAL RM 85.50
            Debit Card Maybank
            Total items 5
            """.trimIndent()
        ))

        assertEquals("AEON", receipt.merchant)
        assertEquals(LocalDate.of(2026, 11, 19), receipt.date)
        assertEquals(LocalTime.of(14, 30), receipt.time)
        assertEquals("Shopping", receipt.category)
        assertEquals("85.50", receipt.total)
        assertEquals("MYR", receipt.currency)
        assertEquals("4.50", receipt.tax)
        assertEquals("Debit Card", receipt.paymentMethod)
        assertEquals("Maybank", receipt.walletHint)
        assertEquals("00452-A", receipt.receiptNumber)
    }

    @Test
    fun recognizesTotalFromNextLineAndPreservesGrouping() {
        val receipt = ReceiptParser.parse(listOf("IKEA\n19 Nov 2026 2:30 PM\nTotal due\nRM 1,234.56"))

        assertEquals("1234.56", receipt.total)
        assertEquals(LocalDate.of(2026, 11, 19), receipt.date)
        assertEquals(LocalTime.of(14, 30), receipt.time)
    }

    @Test
    fun keepsUnprintedTotalsEmptyAndRetainsTaxRate() {
        val receipt = ReceiptParser.parse(listOf("RECEIPT\nSST 6%\nSUBTOTAL 19.00\nTotal items 2\nDate 31/02/2026"))

        assertNull(receipt.merchant)
        assertNull(receipt.total)
        assertNull(receipt.date)
        assertEquals("6", receipt.tax)
        assertEquals(ReceiptAdjustmentUnit.PERCENT, receipt.taxUnit)
        assertNull(receipt.walletHint)
    }

    @Test
    fun preservesTaxInclusiveTotalAndIgnoresZeroBalance() {
        val receipt = ReceiptParser.parse(listOf(
            "AEON\nTotal (incl. SST) RM 85.50\nTotal SST RM 4.50\nBalance Due RM 0.00"
        ))

        assertEquals("85.50", receipt.total)
        assertEquals("4.50", receipt.tax)
    }

    @Test
    fun recognizesMalayTotalAndChineseTax() {
        val receipt = ReceiptParser.parse(listOf("商店名稱\n2026-11-19\n税额 RM 4.50\nJumlah bayar RM 85.50\nTunai 100.00"))

        assertEquals("商店名稱", receipt.merchant)
        assertEquals("85.50", receipt.total)
        assertEquals("Cash", receipt.paymentMethod)
        assertEquals("4.50", receipt.tax)
    }
}
