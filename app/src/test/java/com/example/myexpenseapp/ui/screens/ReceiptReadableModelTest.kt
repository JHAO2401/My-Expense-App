package com.example.myexpenseapp.ui.screens

import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

@RunWith(JUnit4::class)
class ReceiptReadableModelTest {
    @Test fun keepsAWrappedProductQuantityWithItsOwnNameAndPrice() {
        val document = readableScanDocument(listOf(
            ScanTextPiece("Order Items:", 160.0, 100.0, 240.0, 24.0),
            ScanTextPiece("crystal Lamps (Qty:", 190.0, 150.0, 300.0, 24.0),
            ScanTextPiece("1)", 52.0, 184.0, 24.0, 24.0, confidence = .65f),
            ScanTextPiece("RM 199.00", 540.0, 184.0, 130.0, 24.0),
            ScanTextPiece("Delivery Fee:", 150.0, 250.0, 220.0, 24.0),
            ScanTextPiece("RM 50.00", 540.0, 250.0, 130.0, 24.0)
        ))
        check(document.rows.size == 3)
        check(document.rows[1].cells.map { it.text } == listOf("crystal Lamps (Qty: 1)", "RM 199.00"))
        check(document.rows[1].needsReview)
        check(document.rows[2].cells.map { it.text } == listOf("Delivery Fee:", "RM 50.00"))
    }

    @Test fun doesNotJoinQuantityFromAnotherColumnOrAnotherSection() {
        val document = readableScanDocument(listOf(
            ScanTextPiece("Lamp (Qty:", 180.0, 100.0, 280.0, 24.0),
            ScanTextPiece("2)", 550.0, 135.0, 30.0, 24.0),
            ScanTextPiece("1)", 55.0, 300.0, 30.0, 24.0),
            ScanTextPiece("RM 199.00", 540.0, 300.0, 130.0, 24.0)
        ))
        check(document.rows.size == 3)
        check(document.rows.first().cells.single().text == "Lamp (Qty:")
    }

    @Test fun locatesPrintedLabelWithoutFourPaperSidesOrReceiptKeywords() {
        val pieces = (0..12).map { index ->
            ScanTextPiece(if (index == 0) "Nutrition Facts" else "Protein 2g", 300.0 + index % 2 * 10, 180.0 + index * 40, 250.0, 24.0, confidence = .93f)
        } + listOf(
            ScanTextPiece("Other", 550.0, 40.0, 60.0, 20.0),
            ScanTextPiece("Background", 550.0, 65.0, 70.0, 20.0)
        )
        val quad = checkNotNull(scanTextRegion(pieces, 700, 1000))
        check(quad[0] in 130f..200f && quad[2] in 430f..500f)
        check(quad[1] < 180 && quad[5] > 660)
        check(scanTextRegion(listOf(ScanTextPiece("140", 30.0, 20.0, 40.0, 20.0)), 700, 1000) == null)
    }

    @Test fun preservesEveryObservedRowAndPairsLabelsWithTheirExactValues() {
        val pieces = mutableListOf(ScanTextPiece("Nutrition Facts", 230.0, 40.0, 360.0, 42.0))
        repeat(30) { index ->
            pieces.add(ScanTextPiece("Nutrient " + index, 170.0, 110.0 + index * 40, 220.0, 24.0))
            pieces.add(ScanTextPiece(index.toString() + ".25g", 450.0, 114.0 + index * 40, 100.0, 24.0, confidence = if (index == 17) .4f else .95f))
        }
        val document = readableScanDocument(pieces.asReversed())
        check(document.rows.size == 31)
        repeat(30) { index ->
            val row = document.rows[index + 1]
            check(row.cells.map { it.text } == listOf("Nutrient " + index, index.toString() + ".25g"))
            check(row.cells[0].left < row.cells[1].left)
        }
        check(document.reviewCount == 1 && document.rows[18].needsReview)
        check(!document.text.contains("TOTAL") && !document.text.contains("Tax"))
    }

    @Test fun flagsUncertainOrUnavailableTextWithoutReplacingItsDigits() {
        val document = readableScanDocument(listOf(
            ScanTextPiece("Calor?es", 100.0, 100.0, 130.0, 25.0, confidence = .5f),
            ScanTextPiece("140", 300.0, 100.0, 80.0, 25.0, confidence = 0f)
        ))
        check(document.reviewCount == 1)
        check(document.text == "Calor?es 140")
        check(readableScanDocument(emptyList()).rows.isEmpty())
    }

    @Test fun alignsCurvedRowsAndSplitsOnlyLiteralNumericSuffixes() {
        val document = readableScanDocument(listOf(
            ScanTextPiece("Nutrition Facts", 290.0, 50.0, 300.0, 30.0),
            ScanTextPiece("Calories 140", 265.0, 100.0, 300.0, 25.0),
            ScanTextPiece("Protein 2g", 230.0, 150.0, 280.0, 25.0),
            ScanTextPiece("Tenaga 140 kcal", 240.0, 200.0, 320.0, 25.0),
            ScanTextPiece("Milk RM 2.00", 240.0, 250.0, 320.0, 25.0),
            ScanTextPiece("Date 03/04/2026", 240.0, 300.0, 320.0, 25.0)
        ))
        check(document.rows.all { it.cells.first().left == 0f })
        check(document.rows[0].heading)
        check(document.rows[1].cells.map { it.text } == listOf("Calories", "140"))
        check(document.rows[2].cells.map { it.text } == listOf("Protein", "2g"))
        check(document.rows[3].cells.map { it.text } == listOf("Tenaga", "140 kcal"))
        check(document.rows[4].cells.map { it.text } == listOf("Milk", "RM 2.00"))
        check(document.rows[5].cells.map { it.text } == listOf("Date 03/04/2026"))
    }

    @Test fun keepsPackagingParagraphsTogetherInsteadOfJoiningAcrossColumns() {
        val columns = listOf(
            listOf("Expansive 16:10", "3-sided NanoEdge", "display"),
            listOf("FHD IR camera", "allows face login"),
            listOf("Smart Gesture", "and larger", "touchpad"),
            listOf("ASUS AI noise-", "canceling for clear", "video calls")
        )
        val pieces = mutableListOf(ScanTextPiece("ASUS Vivobook", 300.0, 50.0, 500.0, 40.0, blockId = 0))
        columns.forEachIndexed { column, lines ->
            lines.forEachIndexed { line, text ->
                pieces.add(ScanTextPiece(text, 150.0 + column * 250, 200.0 + line * 40, 180.0, 20.0, blockId = column + 1))
            }
        }
        pieces.add(ScanTextPiece("15100-30052100", 250.0, 400.0, 300.0, 20.0, blockId = 5))
        val document = readableScanDocument(pieces.asReversed())
        check(document.rows.filter { it.paragraph }.map { it.cells.single().text } == listOf(
            "Expansive 16:10 3-sided NanoEdge display",
            "FHD IR camera allows face login",
            "Smart Gesture and larger touchpad",
            "ASUS AI noise-canceling for clear video calls"
        ))
        check(document.rows.first().cells.single().text == "ASUS Vivobook")
        check(document.rows.last().cells.single().text == "15100-30052100")
    }

    @Test fun keepsItemPricesOnTheirOwnRowsDespiteOcrColumnBlocks() {
        val pieces = listOf("Fresh milk", "Wholemeal bread", "Eggs").flatMapIndexed { index, name ->
            listOf(ScanTextPiece(name, 250.0, 100.0 + index * 40, 360.0, 24.0, blockId = 1),
                ScanTextPiece((index + 1).toString() + ".50", 600.0, 100.0 + index * 40, 60.0, 24.0, blockId = 2))
        }
        val document = readableScanDocument(pieces)
        check(document.rows.none { it.paragraph })
        check(document.rows.map { it.cells.map { cell -> cell.text } } == listOf(
            listOf("Fresh milk", "1.50"), listOf("Wholemeal bread", "2.50"), listOf("Eggs", "3.50")
        ))
        check(document.rows.all { it.cells.last().left > .8f })
    }

    @Test fun keepsShortMetadataLabelsPairedWithTheirValues() {
        val document = readableScanDocument(listOf(
            ScanTextPiece("Payment method", 150.0, 100.0, 220.0, 24.0, blockId = 1),
            ScanTextPiece("Wallet", 150.0, 140.0, 220.0, 24.0, blockId = 1),
            ScanTextPiece("Visa Debit", 450.0, 100.0, 160.0, 24.0, blockId = 2),
            ScanTextPiece("Main Wallet", 450.0, 140.0, 160.0, 24.0, blockId = 2)
        ))
        check(document.rows.map { it.cells.map { cell -> cell.text } } == listOf(
            listOf("Payment method", "Visa Debit"), listOf("Wallet", "Main Wallet")
        ))
    }

    @Test fun prefersPaperWhenItContainsTextAndUsesTextForCurvedLabelsOtherwise() {
        val paper = floatArrayOf(10f, 10f, 400f, 10f, 400f, 800f, 10f, 800f)
        val inside = floatArrayOf(40f, 50f, 350f, 50f, 350f, 750f, 40f, 750f)
        val outside = floatArrayOf(450f, 40f, 650f, 40f, 650f, 700f, 450f, 700f)
        check(chooseScanOutline(paper, inside) === paper)
        check(chooseScanOutline(paper, outside) === outside)
        check(chooseScanOutline(null, inside) === inside)
        check(chooseScanOutline(null, null) == null)
    }
}
