package com.example.myexpenseapp.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.myexpenseapp.data.entity.LocalReceipts
import com.example.myexpenseapp.data.entity.ReceiptParser
import com.example.myexpenseapp.data.entity.SavedReceipt
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReceiptPreparationRegressionTest {
    @Test
    fun automaticallyMeasuresCurvedWordsAndFlattensTheirBaselines() = runBlocking<Unit> {
        val source = Bitmap.createBitmap(900, 1200, Bitmap.Config.ARGB_8888)
        source.eraseColor(Color.WHITE)
        val canvas = Canvas(source)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 32f; typeface = Typeface.MONOSPACE }
        val starts = (0..5).map { 80f + it * 140f }
        for (baseline in listOf(200f, 350f, 500f, 650f, 800f, 950f)) {
            for (x in starts) {
                val u = (x + paint.measureText("MILK") / 2) * 2 / source.width - 1
                canvas.drawText("MILK", x, baseline + 32f * u * u + 8f * u, paint)
            }
        }
        val reader = com.google.mlkit.vision.text.TextRecognition.getClient(
            com.google.mlkit.vision.text.latin.TextRecognizerOptions.DEFAULT_OPTIONS
        )
        var flat: Bitmap? = null
        try {
            val text = reader.process(com.google.mlkit.vision.common.InputImage.fromBitmap(source, 0)).awaitResult()
            val curves = receiptCurvesFromText(text, source.width)
            check(curves.size >= 3 && curves.count { it.bend > 8f } >= 3) { "OCR did not measure the curved word baselines: " + curves + "; fixture word counts: " + text.textBlocks.flatMap { it.lines }.map { it.elements.size } }
            val corrected = flattenReceiptText(source)
            flat = corrected
            check(corrected !== source) { "Automatic preparation did not apply the measured geometry." }
            fun bottom(bitmap: Bitmap, start: Float): Int =
                (450..560).last { y -> (start.toInt()..(start + 76).toInt()).any { x -> Color.red(bitmap.getPixel(x, y)) < 80 } }
            val before = starts.map { bottom(source, it) }
            val after = starts.map { bottom(corrected, it) }
            check(before.max() - before.min() > 15)
            check(after.max() - after.min() < 5) { "Automatically recognized words remain curved after preparation." }
        } finally {
            reader.close()
            if (flat !== source) flat?.recycle()
            source.recycle()
        }
    }


    @Test
    fun straightensCurvedPrintedLinesByMovingPixelsAndKeepsColour() {
        val source = Bitmap.createBitmap(600, 900, Bitmap.Config.ARGB_8888)
        source.eraseColor(Color.WHITE)
        val canvas = Canvas(source)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; style = Paint.Style.STROKE; strokeWidth = 4f }
        for (baseline in listOf(200f, 400f, 600f)) {
            val path = android.graphics.Path()
            for (x in 0..600) {
                val u = x * 2f / 600 - 1
                val y = baseline + 30f * u * u + 8f * u
                if (x == 0) path.moveTo(x.toFloat(), y) else path.lineTo(x.toFloat(), y)
            }
            canvas.drawPath(path, paint)
        }
        paint.style = Paint.Style.FILL
        paint.color = Color.RED
        canvas.drawRect(270f, 470f, 330f, 530f, paint)
        var flat: Bitmap? = null
        try {
            val corrected = checkNotNull(dewarpReceiptBitmap(source, listOf(
                ReceiptLineCurve(200f, 30f, 8f), ReceiptLineCurve(400f, 30f, 8f), ReceiptLineCurve(600f, 30f, 8f)
            )))
            flat = corrected
            fun lineY(bitmap: Bitmap, x: Int): Double = (360..450).filter { y -> Color.red(bitmap.getPixel(x, y)) < 50 }.average()
            val originalY = listOf(60, 300, 540).map { lineY(source, it) }
            val correctedY = listOf(60, 300, 540).map { lineY(corrected, it) }
            check(originalY.max() - originalY.min() > 20) { "The fixture was not curved." }
            check(correctedY.all { it.isFinite() } && correctedY.max() - correctedY.min() < 3) { "Printed baselines were not flattened." }
            val logo = corrected.getPixel(300, 500)
            check(Color.red(logo) > 200 && Color.green(logo) < 60) { "Dewarp removed the coloured logo." }
        } finally { source.recycle(); flat?.recycle() }
    }

    @Test
    fun captureOutlineProducesAStraightColourPhotoAndPreservesTheFullOriginal() = runBlocking<Unit> {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val source = Bitmap.createBitmap(600, 900, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(source)
        canvas.drawColor(Color.rgb(90, 55, 25))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(235, 235, 220) }
        canvas.drawRect(100f, 60f, 500f, 840f, paint)
        paint.color = Color.rgb(230, 35, 40)
        canvas.drawRect(140f, 100f, 190f, 145f, paint)
        paint.color = Color.rgb(30, 60, 230)
        canvas.drawRect(390f, 100f, 450f, 145f, paint)
        paint.color = Color.BLACK; paint.textSize = 25f; paint.typeface = Typeface.MONOSPACE
        listOf("TEST SHOP", "08/04/2025 11:18", "Milk 2.00", "TOTAL 2.00").forEachIndexed { index, line -> canvas.drawText(line, 140f, 220f + index * 100, paint) }
        var page: ReceiptScanPage? = null
        try {
            val prepared = saveReceiptCaptureBitmap(context, source, 0, null, floatArrayOf(100f, 60f, 500f, 60f, 500f, 840f, 100f, 840f))
            page = prepared
            val original = decodeReceiptBitmap(checkNotNull(prepared.originalFile), 2000)
            val flat = decodeReceiptBitmap(prepared.file, 2000)
            try {
                check(original.width == 600 && original.height == 900)
                check(flat.width == 400 && flat.height == 780) { "The blue capture outline was not used to straighten the photo." }
                val red = flat.getPixel(60, 60); val blue = flat.getPixel(320, 60)
                check(Color.red(red) > Color.green(red) + 80 && Color.red(red) > Color.blue(red) + 80)
                check(Color.blue(blue) > Color.red(blue) + 80) { "The tidy photo was converted to black and white." }
            } finally { original.recycle(); flat.recycle() }
            val normalized = checkNotNull(uprightReceiptCorners(floatArrayOf(0f, 900f, 0f, 0f, 600f, 0f, 600f, 900f), 600, 900, 90))
            val expected = floatArrayOf(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f)
            check(normalized.indices.all { kotlin.math.abs(normalized[it] - expected[it]) < .001f })
        } finally { source.recycle(); page?.deleteTemporaryFiles() }
    }

    @Test
    fun digitalCropUsesCameraXCoordinatesAndKeepsTheFullNativeOriginal() = runBlocking<Unit> {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val crop = checkNotNull(receiptDigitalCrop(
            400, 600, android.graphics.Rect(0, 0, 400, 600), 4f, null, android.graphics.Matrix()
        ))
        check(crop == android.graphics.Rect(150, 225, 250, 375))
        val mapped = receiptDigitalCrop(
            800, 1200, android.graphics.Rect(0, 0, 800, 1200), 4f,
            android.graphics.RectF(100f, 200f, 300f, 500f),
            android.graphics.Matrix().apply { setScale(2f, 2f) }
        )
        check(mapped == android.graphics.Rect(200, 400, 600, 1000))
        val rotated = receiptDigitalCrop(
            600, 400, android.graphics.Rect(0, 0, 600, 400), 4f,
            android.graphics.RectF(150f, 225f, 250f, 375f),
            android.graphics.Matrix().apply { setRotate(90f); postTranslate(600f, 0f) }
        )
        check(rotated == android.graphics.Rect(225, 150, 375, 250))

        val bitmap = Bitmap.createBitmap(400, 600, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.BLUE)
        Canvas(bitmap).drawRect(android.graphics.RectF(crop), Paint().apply { color = Color.RED })
        var page: ReceiptScanPage? = null
        try {
            val prepared = saveReceiptCaptureBitmap(context, bitmap, 90, crop)
            page = prepared
            val full = decodeReceiptBitmap(checkNotNull(prepared.originalFile), 2000)
            val zoomed = decodeReceiptBitmap(prepared.file, 2000)
            try {
                check(full.width == 600 && full.height == 400)
                check(zoomed.width == 150 && zoomed.height == 100) { "Saved photo does not match the software zoom crop." }
            } finally { full.recycle(); zoomed.recycle() }
        } finally { bitmap.recycle(); page?.deleteTemporaryFiles() }
    }

    @Test
    fun followsThePhysicalPaperAtDifferentSizesWithoutWaitingForOcr() {
        val bitmap = Bitmap.createBitmap(600, 900, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(223, 218, 198) }
        fun sheet(points: FloatArray): FloatArray {
            canvas.drawColor(Color.rgb(120, 65, 35))
            val path = android.graphics.Path().apply {
                moveTo(points[0], points[1]); for (i in 1..3) lineTo(points[i * 2], points[i * 2 + 1]); close()
            }
            canvas.drawPath(path, paint)
            return checkNotNull(receiptPaperCorners(bitmap))
        }
        try {
            val small = sheet(floatArrayOf(200f, 200f, 380f, 210f, 400f, 650f, 180f, 640f))
            val large = sheet(floatArrayOf(100f, 50f, 500f, 70f, 520f, 820f, 80f, 830f))
            check(small[0] > large[0] + 70 && small[2] < large[2] - 70)
            check(small[1] > large[1] + 100 && small[5] < large[5] - 100)
            check(kotlin.math.abs(large[0] - 100f) < 12 && kotlin.math.abs(large[2] - 500f) < 12)
            canvas.drawColor(Color.rgb(120, 65, 35))
            canvas.drawCircle(300f, 430f, 160f, paint)
            check(receiptPaperCorners(bitmap) == null) { "A round cup/plate must not acquire a receipt frame." }
        } finally { bitmap.recycle() }
    }

    @Test
    fun findsTheCompleteWhiteLabelInsteadOfTheClippedSilverBackground() {
        val bitmap = Bitmap.createBitmap(600, 900, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.rgb(175, 175, 170))
        val paint = Paint().apply { color = Color.rgb(35, 35, 35) }
        for (x in 20..500 step 120) canvas.drawRect(x.toFloat(), 0f, x + 90f, 180f, paint)
        paint.color = Color.rgb(230, 230, 225)
        canvas.drawRect(100f, 350f, 510f, 700f, paint)
        paint.color = Color.rgb(50, 50, 50)
        paint.textSize = 28f
        canvas.drawText("TEST RECEIPT", 140f, 420f, paint)
        canvas.drawText("TOTAL 25.00", 140f, 520f, paint)
        try {
            val corners = checkNotNull(receiptPaperCorners(bitmap))
            check(corners[0] in 85f..115f && corners[1] in 335f..365f)
            check(corners[4] in 495f..525f && corners[5] in 685f..715f) {
                "The frame followed the clipped background rather than the complete label."
            }
        } finally { bitmap.recycle() }
    }

    @Test
    fun locatesCreamPaperOnAWhiteSurface() {
        val bitmap = Bitmap.createBitmap(600, 900, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.rgb(253, 253, 253))
        val canvas = Canvas(bitmap)
        canvas.drawRect(140f, 70f, 460f, 830f, Paint().apply { color = Color.rgb(230, 228, 216) })
        try {
            val corners = checkNotNull(receiptPaperCorners(bitmap))
            check(kotlin.math.abs(corners[0] - 140f) < 12 && kotlin.math.abs(corners[4] - 460f) < 12)
        } finally { bitmap.recycle() }
    }

    @Test
    fun evensPaperShadowsWithoutWashingOutFaintInkOrChangingColouredLogos() {
        val bitmap = Bitmap.createBitmap(600, 900, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint()
        for (x in 0 until bitmap.width) {
            val paper = 130 + x * 100 / bitmap.width
            paint.color = Color.rgb(paper, paper, paper)
            canvas.drawRect(x.toFloat(), 0f, x + 1f, 900f, paint)
            paint.color = Color.rgb(paper - 25, paper - 25, paper - 25)
            canvas.drawRect(x.toFloat(), 400f, x + 1f, 420f, paint)
        }
        paint.color = Color.RED
        canvas.drawRect(50f, 50f, 100f, 100f, paint)
        paint.color = Color.rgb(20, 20, 20)
        canvas.drawRect(250f, 600f, 350f, 620f, paint)
        try {
            val beforeSpread = Color.red(bitmap.getPixel(550, 200)) - Color.red(bitmap.getPixel(50, 200))
            enhanceReceiptBitmap(bitmap)
            val afterSpread = Color.red(bitmap.getPixel(550, 200)) - Color.red(bitmap.getPixel(50, 200))
            check(kotlin.math.abs(afterSpread) < beforeSpread / 2) { "Paper illumination was not evened out." }
            for (x in listOf(50, 300, 550)) {
                check(Color.red(bitmap.getPixel(x, 200)) - Color.red(bitmap.getPixel(x, 410)) >= 25) { "Enhancement washed out faint ink." }
            }
            check(Color.red(bitmap.getPixel(300, 610)) < 40)
            check(bitmap.getPixel(75, 75) == Color.RED) { "Enhancement changed a coloured logo." }
        } finally { bitmap.recycle() }
    }

    @Test
    fun keepsFaintThermalInkAtItsOriginalBrightnessAfterStraightening() {
        val source = Bitmap.createBitmap(600, 900, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(source)
        canvas.drawColor(Color.rgb(100, 60, 30))
        val paper = Paint().apply { color = Color.rgb(215, 208, 187) }
        canvas.drawRect(100f, 60f, 500f, 840f, paper)
        val ink = Paint().apply { color = Color.rgb(185, 178, 157) }
        canvas.drawRect(180f, 240f, 300f, 260f, ink)
        var flat: Bitmap? = null
        try {
            val result = tidyReceiptBitmap(source, floatArrayOf(100f, 60f, 500f, 60f, 500f, 840f, 100f, 840f))
            flat = result
            val background = result.getPixel(100, 100)
            val faintText = result.getPixel(100, 190)
            check(kotlin.math.abs(Color.red(background) - 215) <= 1 && kotlin.math.abs(Color.green(background) - 208) <= 1)
            check(kotlin.math.abs(Color.red(faintText) - 185) <= 1)
            check(Color.red(background) - Color.red(faintText) >= 29) { "Straightening washed out faint thermal ink." }
        } finally { source.recycle(); flat?.recycle() }
    }

    @Test
    fun keepsBothSidesOfThePaperWhenAFoldShadowRunsAcrossIt() {
        val bitmap = Bitmap.createBitmap(600, 900, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.rgb(80, 45, 25))
        val paint = Paint().apply { color = Color.WHITE }
        canvas.drawRect(100f, 70f, 500f, 830f, paint)
        paint.color = Color.rgb(70, 70, 70)
        canvas.drawRect(296f, 70f, 304f, 830f, paint)
        try {
            val corners = checkNotNull(receiptPaperCorners(bitmap))
            check(listOf(corners[0], corners[6]).min() < 120f)
            check(listOf(corners[2], corners[4]).max() > 480f) { "A fold split the receipt boundary in half." }
        } finally { bitmap.recycle() }
    }

    @Test
    fun detectsAPaperBoundaryWithoutDrawingAFalseBoxOnABlankFrame() {
        val bitmap = Bitmap.createBitmap(600, 900, Bitmap.Config.ARGB_8888)
        try {
            bitmap.eraseColor(Color.WHITE)
            check(receiptPaperCorners(bitmap) == null)
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.rgb(80, 45, 25))
            val paint = Paint().apply { color = Color.WHITE }
            val paper = android.graphics.Path().apply {
                moveTo(100f, 70f); lineTo(510f, 100f); lineTo(490f, 800f); lineTo(80f, 830f); close()
            }
            canvas.drawPath(paper, paint)
            val outline = checkNotNull(receiptPaperCorners(bitmap))
            check(outline.size == 8)
            for (i in 0..3) {
                check(outline[i * 2] in 0f..600f && outline[i * 2 + 1] in 0f..900f)
            }
        } finally {
            bitmap.recycle()
        }
    }

    @Test
    fun tidiesTheReceiptInPlaceAndArchivesItsUntouchedOriginal() = runBlocking<Unit> {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val source = newReceiptPhoto(context)
        val bitmap = Bitmap.createBitmap(800, 1200, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.rgb(95, 55, 25))
        val paper = android.graphics.Path().apply {
            moveTo(140f, 80f); lineTo(690f, 110f); lineTo(650f, 1100f); lineTo(90f, 1120f); close()
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        canvas.drawPath(paper, paint)
        paint.color = Color.BLACK
        paint.textSize = 28f
        paint.typeface = Typeface.MONOSPACE
        listOf("TEST SHOP", "Date: 08/04/2025 11:18", "1 Milk RM 2.00", "Delivery RM 3.00", "Subtotal RM 2.00", "TOTAL RM 5.00").forEachIndexed { index, text ->
            canvas.drawText(text, 165f, 210f + index * 66, paint)
        }
        source.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        bitmap.recycle()
        val before = source.readBytes()
        var page: ReceiptScanPage? = null
        var saved: SavedReceipt? = null
        try {
            val prepared = prepareReceiptPhoto(context, source)
            page = prepared
            check(prepared.originalFile == source)
            check(prepared.file != source && prepared.file.isFile)
            check(before.contentEquals(source.readBytes())) { "Automatic tidy changed the original photo." }
            val flat = decodeReceiptBitmap(prepared.file, 2000)
            try { check(flat.width < 750 && flat.height > 800) { "Receipt boundaries were not corrected." } } finally { flat.recycle() }
            val ocr = recognizeReceiptPages(listOf(prepared)).single()
            val parsed = ReceiptParser.parse(listOf(ocr.text), ocr.merchantHints)
            check(parsed.time?.toString() == "11:18") { "Receipt time was not recovered." }
            check(parsed.items.size == 1 && parsed.items.single().name == "Milk") { "Delivery was treated as an item." }
            check(parsed.charges.single().name == "Delivery")
            val userId = -android.os.SystemClock.uptimeMillis()
            val record = ReceiptDraft.from(parsed, ocr.text, emptyList()).snapshot(userId, null, null)
            val archived = LocalReceipts.save(context, record, listOf(prepared.file), listOf(source))
            saved = archived
            check(archived.originalPages.size == 1)
            check(before.contentEquals(LocalReceipts.photo(context, archived, archived.originalPages.single()).readBytes()))
        } finally {
            saved?.let { LocalReceipts.delete(context, it) }
            page?.deleteTemporaryFiles()
            source.delete()
        }
    }

    @Test
    fun readsAllSixItemsFromASlantedReceiptPhoto() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val bitmap = Bitmap.createBitmap(900, 1240, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        canvas.rotate(3f, 450f, 620f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; typeface = Typeface.SANS_SERIF }
        fun line(text: String, x: Float, y: Float, size: Float) {
            paint.textSize = size
            canvas.drawText(text, x, y, paint)
        }
        line("BLACK HIDE", 260f, 100f, 48f)
        line("QUEEN'S WHARF", 180f, 165f, 58f)
        line("Level 4, The Terrace", 265f, 225f, 30f)
        line("The Star Brisbane", 290f, 270f, 30f)
        line("33 William Street", 280f, 315f, 30f)
        line("Brisbane QLD 4000", 265f, 360f, 30f)
        line("07 3505 7422", 310f, 405f, 30f)
        line("RECEIPT", 315f, 485f, 52f)
        line("Date: 25/03/25", 95f, 555f, 30f)
        line("Time: 07:22 PM", 525f, 555f, 30f)
        val names = listOf("ENTREE PLATTER", "STRIPLOIN 300G", "EYE FILLET 270G", "RIB EYE 350G", "CHEDDAR MASH", "RED WINE")
        val amounts = listOf("39.0", "78.0", "85.0", "96.0", "21.0", "15.0")
        names.forEachIndexed { index, name ->
            val y = 650f + index * 53f
            line(if (index == 4) "2" else "1", 95f, y, 34f)
            line(name, 145f, y, 34f)
            line(amounts[index], 730f, y, 34f)
        }
        line("Subtotal", 95f, 1020f, 36f)
        line("334.0", 720f, 1020f, 36f)
        line("TOTAL", 95f, 1120f, 48f)
        line("334.0", 695f, 1120f, 48f)
        val file = newReceiptPhoto(context)
        try {
            file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            val result = recognizeReceiptPages(listOf(ReceiptScanPage(file))).single()
            val receipt = ReceiptParser.parse(listOf(result.text), result.merchantHints)
            check(receipt.merchant == "BLACK HIDE") { "The first business heading should be selected." }
            check(receipt.items.map { it.name } == names) { "Slanted columns lost or mixed item rows: " + receipt.items }
            check(receipt.items[4].quantity == "2")
            check(receipt.total == "334.00")
            check(receipt.date?.toString() == "2025-03-25")
            check(receipt.time?.toString() == "19:22")
        } finally {
            bitmap.recycle()
            file.delete()
        }
    }

    @Test
    fun readsPricesThenQuantitiesFromALongPrintedGuestCheck() = runBlocking<Unit> {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val receipt = Bitmap.createBitmap(840, 1500, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(receipt)
        canvas.drawColor(Color.rgb(247, 243, 233))
        canvas.rotate(-2.5f, 420f, 750f)
        val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(45, 45, 45)
            typeface = Typeface.MONOSPACE
            textSize = 30f
        }
        val names = listOf(
            "DESSERT", "MISOYAKI", "EBI TEMPURA", "ASPARAGUS", "SALMON YUZU",
            "HOKKAIDO HOTATE", "KURUMA EBI", "HOMEMADE GYOZA", "TRUFFLE SALMON",
            "CAESAR SALAD", "SOFT SHELL CRAB", "SALMON ABURI DON", "UMESHU",
            "GREEN TEA", "HIGHBALL", "SAPPORO", "SELECTION 3 KINDS"
        )
        val amounts = listOf(25, 88, 15, 18, 15, 28, 9, 26, 46, 18, 48, 38, 30, 8, 152, 60, 76)
        val quantities = listOf(1, 2, 1, 2, 1, 1, 1, 1, 2, 1, 1, 1, 1, 2, 4, 1, 1)
        fun price(value: String, y: Float) = canvas.drawText(value, 735f - ink.measureText(value), y, ink)

        canvas.drawText("DEMO IZAKAYA", 260f, 140f, ink)
        canvas.drawText("GUEST CHECK", 280f, 210f, ink)
        canvas.drawText("Table 2", 100f, 280f, ink)
        canvas.drawText("Date: 23/08/2025  Time: 7:27 PM", 100f, 334f, ink)
        for ((index, name) in names.withIndex()) {
            val y = 410f + (if (index == 0) 0 else index + 1) * 46
            canvas.drawText(quantities[index].toString(), 100f, y, ink)
            canvas.drawText(name, 185f, y, ink)
            price("${amounts[index]}.00", y - 8)
        }
        canvas.drawText("F.O.C.", 185f, 456f, ink)
        price("25.00-", 448f)
        canvas.drawText("Subtotal", 105f, 1290f, ink)
        price("675.00", 1290f)
        canvas.drawText("Serv. Charge (10%)", 105f, 1344f, ink)
        price("67.50", 1344f)
        canvas.drawText("TOTAL", 105f, 1404f, ink)
        price("742.50", 1404f)

        val file = newReceiptPhoto(context)
        try {
            file.outputStream().use { check(receipt.compress(Bitmap.CompressFormat.JPEG, 96, it)) }
            val result = recognizeReceiptPages(listOf(ReceiptScanPage(file))).single()
            val parsed = ReceiptParser.parse(listOf(result.text), result.merchantHints)
            check(parsed.items.map { it.name } == names) { "Incorrect product positions: ${parsed.items}\n${result.text}" }
            check(parsed.items.map { it.quantity } == quantities.map(Int::toString)) {
                "Incorrect quantity column: ${parsed.items}\n${result.text}"
            }
            check(parsed.items.map { it.amount } == amounts.map { "$it.00" }) { "Incorrect price positions: ${parsed.items}" }
            check(parsed.subtotal == "675.00" && parsed.discount == "25.00")
            check(parsed.charges.single().amount == "67.50" && parsed.total == "742.50")
        } finally {
            file.delete()
            receipt.recycle()
        }
    }

    @Test
    fun readsQrAndLinearBarcodeFromExampleImages() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        for ((format, value) in listOf(
            BarcodeFormat.QR_CODE to "https://example.com/receipt/12345",
            BarcodeFormat.CODE_128 to "RCP20261119001"
        )) {
            val matrix = MultiFormatWriter().encode(value, format, 1200, 600)
            val bitmap = Bitmap.createBitmap(matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
            val pixels = IntArray(matrix.width * matrix.height) { index ->
                if (matrix[index % matrix.width, index / matrix.width]) Color.BLACK else Color.WHITE
            }
            bitmap.setPixels(pixels, 0, matrix.width, 0, 0, matrix.width, matrix.height)
            val file = newReceiptPhoto(context)
            try {
                file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
                val actual = readReceiptCodes(listOf(ReceiptScanPage(file)))
                check(value in actual) { "Expected $format payload. Actual payloads were $actual" }
            } finally {
                bitmap.recycle()
                file.delete()
            }
        }
    }

    @Test
    fun recognizesWebsiteExampleAcrossTwoPhotos() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val files = mutableListOf<File>()
        try {
            for (lines in listOf(
                listOf("BLACK HIDE", "QUEEN'S WHARF", "RECEIPT", "Date: 25/03/25", "Time: 07:22 PM"),
                listOf("ENTREE PLATTER      39.0", "STRIPLOIN 300G      78.0", "Subtotal          334.0", "TOTAL             334.0")
            )) {
                val bitmap = Bitmap.createBitmap(1200, 800, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bitmap)
                canvas.drawColor(Color.WHITE)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    textSize = 52f
                    typeface = Typeface.MONOSPACE
                }
                lines.forEachIndexed { index, line -> canvas.drawText(line, 50f, 95f + index * 100f, paint) }
                val file = newReceiptPhoto(context)
                files += file
                file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
                bitmap.recycle()
            }
            val result = ReceiptParser.parse(recognizeReceiptPages(files.map(::ReceiptScanPage)).map { it.text })
            check(result.total == "334.00") { "Expected 334.00, got ${result.total}" }
            check(result.date?.toString() == "2025-03-25") { "Unexpected date ${result.date}" }
            check(result.time?.toString() == "19:22") { "Unexpected time ${result.time}" }
        } finally {
            files.forEach(File::delete)
        }
    }
}
