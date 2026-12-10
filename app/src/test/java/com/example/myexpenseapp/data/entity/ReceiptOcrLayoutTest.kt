package com.example.myexpenseapp.data.entity

import kotlin.math.cos
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

@RunWith(JUnit4::class)
class ReceiptOcrLayoutTest {
    @Test
    fun startsFromRightAlignedPricesInALongRestaurantCheck() {
        fun part(text: String, x: Double, y: Double, width: Double, height: Double = 20.0) =
            ReceiptTextFragment(text, x, y, width, height, 0.0)
        fun price(text: String, y: Double, right: Double = 750.0): ReceiptTextFragment {
            val width = text.length * 10.0
            return part(text, right - width / 2, y, width)
        }

        val items = listOf(
            "Ferrero Love", "Misoyaki", "Ebi Tempura", "Asparagus", "Salmon Yuzu",
            "Hokkaido Hotate", "Kuruma Ebi", "Homemade Gyoza", "Truffle Salmon",
            "Caesar Salad", "Soft Shell Crab", "Salmon Aburi Don", "Umeshu",
            "Green Tea", "Highball", "Sapporo", "Selection 3 Kinds"
        )
        val quantities = listOf(1, 2, 1, 2, 1, 1, 1, 1, 2, 1, 1, 1, 1, 2, 4, 1, 1)
        val lineTotals = listOf(25, 88, 15, 18, 15, 28, 9, 26, 46, 18, 48, 38, 30, 8, 152, 60, 76)
        val fragments = mutableListOf(
            part("DEMO IZAKAYA", 420.0, 80.0, 160.0, 30.0),
            part("GUEST CHECK", 420.0, 145.0, 190.0),
            part("Table 2", 190.0, 190.0, 85.0),
            part("Date: 23/08/2025 Time: 07:27 PM", 310.0, 245.0, 390.0)
        )
        items.forEachIndexed { index, name ->
            val y = 315.0 + (if (index == 0) 0 else index + 1) * 36
            fragments += part(quantities[index].toString(), 65.0, y + 5, 18.0)
            fragments += part(name, 250.0, y + 5, name.length * 10.0)
            fragments += price("${lineTotals[index]}.00", y - 10)
        }
        fragments += part("F.O.C.", 180.0, 351.0 + 5, 90.0)
        fragments += price("25.00", 351.0 - 10)
        fragments += part("-", 759.0, 351.0 - 10, 8.0)
        fragments += part("Subtotal", 180.0, 985.0, 120.0)
        fragments += price("675.00", 985.0)
        fragments += part("Serv. Charge (10%)", 250.0, 1025.0, 255.0)
        fragments += price("67.50", 1025.0)
        fragments += part("TOTAL", 180.0, 1065.0, 110.0)
        fragments += price("742.50", 1065.0)

        val layout = receiptOcrLayout(fragments.reversed())
        val receipt = ReceiptParser.parse(listOf(layout.text), layout.merchantHints)
        assertEquals(items, receipt.items.map { it.name })
        assertEquals(quantities.map(Int::toString), receipt.items.map { it.quantity })
        assertEquals(lineTotals.map { "$it.00" }, receipt.items.map { it.amount })
        assertEquals("675.00", receipt.subtotal)
        assertEquals("25.00", receipt.discount)
        assertEquals("F.O.C. 25.00-", layout.text.lineSequence().first { it.startsWith("F.O.C.") })
        assertEquals(listOf(ReceiptCharge("Service Charge", "67.50")), receipt.charges)
        assertEquals("742.50", receipt.total)
    }

    @Test
    fun usesTheExtendedPriceColumnWhenAUnitPriceIsAlsoPrinted() {
        fun part(text: String, x: Double, y: Double, width: Double) =
            ReceiptTextFragment(text, x, y, width, 20.0, 0.0)
        val fragments = listOf(
            part("DEMO MARKET", 280.0, 50.0, 140.0),
            part("Date 25/03/2025", 230.0, 85.0, 200.0),
            part("2", 50.0, 133.0, 16.0),
            part("100 PLUS", 220.0, 133.0, 100.0),
            part("4.00", 430.0, 125.0, 40.0),
            part("8.00", 630.0, 117.0, 40.0),
            part("3", 50.0, 173.0, 16.0),
            part("Noodles", 220.0, 173.0, 100.0),
            part("6.00", 430.0, 165.0, 40.0),
            part("18.00", 625.0, 157.0, 50.0),
            part("Subtotal", 200.0, 210.0, 120.0),
            part("26.00", 625.0, 210.0, 50.0),
            part("TOTAL", 200.0, 245.0, 120.0),
            part("26.00", 625.0, 245.0, 50.0)
        )
        val receipt = ReceiptParser.parse(listOf(receiptOcrLayout(fragments).text))
        assertEquals(
            listOf(ReceiptLineItem("100 PLUS", "2", "8.00", "4.00"), ReceiptLineItem("Noodles", "3", "18.00", "6.00")),
            receipt.items
        )
    }

    @Test
    fun leavesAnUnreadQuantityBlankUntilTheSamePositionIsRead() {
        fun part(text: String, x: Double, y: Double, width: Double) =
            ReceiptTextFragment(text, x, y, width, 20.0, 0.0)
        val parts = mutableListOf(part("DEMO MARKET", 290.0, 80.0, 200.0))
        val names = listOf("Tea", "Toast", "Milk", "Highball")
        names.forEachIndexed { index, name ->
            val y = 120.0 + index * 38
            if (index != 3) parts += part("2", 55.0, y, 12.0)
            parts += part(name, 190.0, y, 100.0)
            parts += part("10.00", 520.0, y, 60.0)
        }
        parts += part("TOTAL", 170.0, 280.0, 110.0)
        parts += part("40.00", 520.0, 280.0, 60.0)

        val first = receiptOcrLayout(parts)
        val observed = ReceiptParser.parse(listOf(first.text)).items.last()
        assertEquals("", observed.quantity)
        assertEquals("10.00", observed.amount)

        val position = first.missingQuantities.single()
        val read = receiptOcrLayout(parts, parts + position.copy(text = "4"))
        val verified = ReceiptParser.parse(listOf(read.text)).items.last()
        assertEquals(ReceiptLineItem("Highball", "4", "10.00", "2.50"), verified)
    }

    @Test
    fun reconstructsAllSixItemsInSlantedSeparateColumns() {
        for (degrees in listOf(-4.0, 4.0)) {
            val angle = Math.toRadians(degrees)
            fun part(text: String, x: Double, y: Double, width: Double, height: Double = 26.0) =
                ReceiptTextFragment(text, x * cos(angle) - y * sin(angle), x * sin(angle) + y * cos(angle), width, height, angle)
            val fragments = mutableListOf(
                part("BLACK HIDE", 350.0, 80.0, 240.0, 40.0),
                part("QUEEN'S WHARF", 350.0, 140.0, 400.0, 48.0),
                part("Level 4, The Terrace", 350.0, 195.0, 300.0),
                part("RECEIPT", 350.0, 300.0, 220.0, 48.0),
                part("Date: 25/03/25", 200.0, 370.0, 240.0),
                part("Time: 07:22 PM", 600.0, 370.0, 240.0)
            )
            val names = listOf("ENTRÉE PLATTER", "STRIPLOIN 300G", "EYE FILLET 270G", "RIB EYE 350G", "CHEDDAR MASH", "RED WINE")
            val amounts = listOf("39.0", "78.0", "85.0", "96.0", "21.0", "15.0")
            names.forEachIndexed { index, name ->
                val y = 450.0 + index * 48
                fragments += part(if (index == 4) "2" else "1", 70.0, y, 20.0)
                fragments += part(name, 320.0, y, 380.0)
                fragments += part(amounts[index], 700.0, y + 2, 70.0)
            }
            fragments += part("Subtotal", 200.0, 770.0, 180.0)
            fragments += part("334.0", 700.0, 770.0, 90.0)
            fragments += part("TOTAL", 200.0, 830.0, 180.0, 40.0)
            fragments += part("334.0", 700.0, 830.0, 120.0, 40.0)
            val layout = receiptOcrLayout(fragments.reversed())
            val receipt = ReceiptParser.parse(listOf(layout.text), layout.merchantHints)
            assertEquals("BLACK HIDE", receipt.merchant)
            assertEquals(names, receipt.items.map { it.name })
            assertEquals("2", receipt.items[4].quantity)
            assertEquals(amounts.map { receiptMoney(it)!!.receiptAmount() }, receipt.items.map { it.amount })
            assertEquals("334.00", receipt.total)
        }
    }
}
