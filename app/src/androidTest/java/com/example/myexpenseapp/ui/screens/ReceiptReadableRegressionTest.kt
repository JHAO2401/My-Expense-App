package com.example.myexpenseapp.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReceiptReadableRegressionTest {
    @Test
    fun detectsCurvedPackagingTextAndGeneratesAClearPngWithoutPaperBorders() = runBlocking<Unit> {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val source = Bitmap.createBitmap(900, 1400, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(source)
        canvas.drawColor(Color.rgb(110, 65, 35))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(30, 65, 150) }
        canvas.drawRoundRect(100f, 80f, 800f, 1320f, 220f, 180f, paint)
        val label = Bitmap.createBitmap(600, 1080, Bitmap.Config.ARGB_8888)
        label.eraseColor(Color.rgb(30, 65, 150))
        val labelCanvas = Canvas(label)
        paint.color = Color.WHITE; paint.typeface = Typeface.SANS_SERIF; paint.textSize = 44f
        listOf(
            "Nutrition Facts", "Per serving", "Calories 140", "Total Fat 3g", "Protein 2g",
            "Carbohydrate 10g", "Sodium 20mg", "Maklumat Pemakanan", "Tenaga 140 kcal", "Protein 2g"
        ).forEachIndexed { index, text ->
            paint.textSize = if (index == 0) 48f else 36f
            labelCanvas.drawText(text, 40f, 100f + index * 90, paint)
        }
        val columns = 24; val rows = 32
        val mesh = FloatArray((columns + 1) * (rows + 1) * 2)
        for (row in 0..rows) for (col in 0..columns) {
            val u = col * 2f / columns - 1f
            val index = (row * (columns + 1) + col) * 2
            mesh[index] = 450f + 290f * kotlin.math.sin(u * 1.05f)
            mesh[index + 1] = 180f + row * 1080f / rows + 28f * u * u
        }
        canvas.drawBitmapMesh(label, columns, rows, mesh, 0, null, 0, Paint(Paint.FILTER_BITMAP_FLAG))
        label.recycle()
        val file = newReceiptPhoto(context)
        file.outputStream().use { check(source.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        val bytes = file.readBytes()
        val reader = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        var result: ReadableScanResult? = null
        try {
            check(receiptPaperCorners(source) == null) { "The fixture must not supply four white paper borders." }
            val pieces = reader.process(InputImage.fromBitmap(source, 0)).awaitResult().scanTextPieces()
            val region = checkNotNull(scanTextRegion(pieces, source.width, source.height))
            check(region[0] in 100f..350f && region[2] in 550f..800f)
            val clear = buildReadableScan(context, listOf(file))
            result = clear
            check(clear.document.text.contains("Nutrition", ignoreCase = true) && "140" in clear.document.text && clear.document.text.contains("Protein", ignoreCase = true))
            check(clear.pages.isNotEmpty())
            // Public synthetic fixture artifacts for visual QA; never export a user's receipt.
            val previewDirectory = checkNotNull(context.externalCacheDir)
            file.copyTo(java.io.File(previewDirectory, "synthetic-curved-label.png"), overwrite = true)
            clear.pages.first().copyTo(java.io.File(previewDirectory, "synthetic-clear-text.png"), overwrite = true)
            val png = decodeReceiptBitmap(clear.pages.first(), 2400)
            try {
                check(png.width == 1000 && png.height == 2000)
                check(png.getPixel(5, 5) == Color.WHITE)
            } finally { png.recycle() }
            val renderedText = recognizeReceiptPages(clear.pages.map { ReceiptScanPage(it) }).joinToString("\n") { it.text }
            check(renderedText.contains("Nutrition", ignoreCase = true) && "140" in renderedText)
            check(bytes.contentEquals(file.readBytes()))
        } finally { reader.close(); source.recycle(); file.delete(); result?.pages?.forEach { it.delete() } }
    }

    @Test
    fun paginatesAllRowsAndHighlightsUncertainTextWithoutInventingTotals() = runBlocking<Unit> {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val document = ReadableScanDocument((1..70).map { index ->
            ReadableScanRow(listOf(
                ReadableScanCell(if (index == 1) "FIRST ITEM" else if (index == 70) "LAST ITEM" else "Item " + index, 0f),
                ReadableScanCell(index.toString() + ".25", .75f)
            ), needsReview = index == 3)
        })
        val files = renderReadableScan(context, document)
        try {
            check(files.size >= 3 && document.rows.size == 70 && document.reviewCount == 1)
            var highlighted = false
            for (file in files) {
                val bitmap = decodeReceiptBitmap(file, 2400)
                try {
                    check(bitmap.width.toLong() * bitmap.height <= 2_000_000)
                    if ((240..1850 step 8).any { y -> bitmap.getPixel(35, y) == Color.rgb(255, 246, 214) }) highlighted = true
                } finally { bitmap.recycle() }
            }
            check(highlighted)
            val first = recognizeReceiptPages(listOf(ReceiptScanPage(files.first()))).single().text
            val last = recognizeReceiptPages(listOf(ReceiptScanPage(files.last()))).single().text
            check(first.contains("FIRST ITEM") && "1.25" in first)
            check(last.contains("LAST ITEM") && "70.25" in last) { "The end of a long receipt was omitted." }
            check(!document.text.contains("TOTAL") && !document.text.contains("Tax"))
        } finally { files.forEach { it.delete() } }
    }

    @Test
    fun keepsTheFourPackagingFeatureParagraphsTogetherAfterRealOcr() = runBlocking<Unit> {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val bitmap = Bitmap.createBitmap(1800, 1000, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.WHITE)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; typeface = Typeface.SANS_SERIF; textSize = 48f }
        canvas.drawText("DEMO LABEL", 80f, 100f, paint)
        paint.textSize = 28f
        val columns = listOf(
            listOf("Expansive 16:10", "3-sided NanoEdge", "display"),
            listOf("FHD IR camera", "allows face login", "secure access"),
            listOf("Smart Gesture", "and larger", "touchpad"),
            listOf("ASUS AI noise-", "canceling for clear", "video calls")
        )
        columns.forEachIndexed { column, lines ->
            lines.forEachIndexed { line, text -> canvas.drawText(text, 80f + column * 430, 280f + line * 54, paint) }
        }
        canvas.drawText("15100-30052100", 80f, 700f, paint)
        val file = newReceiptPhoto(context)
        try {
            file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            val document = recognizeReadableScan(listOf(file))
            val paragraphs = document.rows.filter { it.paragraph }.map { it.cells.single().text }
            val expectedColumns = listOf(
                listOf("Expansive", "NanoEdge", "display"),
                listOf("camera", "login", "secure"),
                listOf("Gesture", "larger", "touchpad"),
                listOf("noise", "canceling", "video")
            )
            val indices = expectedColumns.map { words -> paragraphs.indexOfFirst { paragraph ->
                words.all { paragraph.contains(it, ignoreCase = true) }
            } }
            if (!(indices.all { it >= 0 } && indices.distinct().size == 4 && indices == indices.sorted())) {
                val reader = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                val observed = try { reader.process(InputImage.fromBitmap(bitmap, 0)).awaitResult().scanTextPieces() }
                    finally { reader.close() }
                error("OCR prose columns were mixed instead of kept together: " + document.text +
                    "\nSynthetic fixture pieces:\n" + observed.joinToString("\n") { "${it.blockId} (${it.x},${it.y},${it.width},${it.height}) ${it.text}" })
            }
            for (index in expectedColumns.indices) {
                val paragraph = paragraphs[indices[index]]
                check(expectedColumns.filterIndexed { other, _ -> other != index }.none { other ->
                    other.all { paragraph.contains(it, ignoreCase = true) }
                }) { "Two feature columns were combined into one paragraph." }
            }
        } finally { bitmap.recycle(); file.delete() }
    }

    @Test
    fun clearPagePreservesTheWholeLogoBarcodeAndQrWithoutTranscribingThem() = runBlocking<Unit> {
        val bitmap = Bitmap.createBitmap(1000, 1400, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.WHITE)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(32, 80, 170) }
        canvas.drawCircle(500f, 100f, 60f, paint)
        paint.color = Color.BLACK; paint.textSize = 38f; paint.typeface = Typeface.SANS_SERIF
        listOf("DEMO INVOICE", "Order Items:", "crystal Lamps (Qty:", "1) RM 199.00",
            "Delivery Fee: RM 50.00", "Total Amount: RM 249.00").forEachIndexed { index, text ->
            canvas.drawText(text, 80f, 250f + index * 85, paint)
        }
        fun code(value: String, format: com.google.zxing.BarcodeFormat, left: Int, top: Int, width: Int, height: Int) {
            val matrix = com.google.zxing.MultiFormatWriter().encode(value, format, width, height)
            val pixels = IntArray(width * height) { index -> if (matrix[index % width, index / width]) Color.BLACK else Color.WHITE }
            bitmap.setPixels(pixels, 0, width, left, top, width, height)
        }
        code("https://example.com/receipt/demo", com.google.zxing.BarcodeFormat.QR_CODE, 60, 920, 320, 320)
        code("DEMO24900", com.google.zxing.BarcodeFormat.CODE_128, 450, 980, 470, 180)
        val clear = checkNotNull(bitmap.copy(Bitmap.Config.ARGB_8888, true))
        val reader = com.google.mlkit.vision.barcode.BarcodeScanning.getClient()
        try {
            sharpenReceiptDetails(clear)
            check(clear.width == bitmap.width && clear.height == bitmap.height)
            // Every graphic pixel is retained; no generated logo or replacement code is used.
            for (y in 0 until bitmap.height) for (x in 0 until bitmap.width) {
                if (y < 180 || y >= 900) check(bitmap.getPixel(x, y) == clear.getPixel(x, y))
            }
            val values = reader.process(InputImage.fromBitmap(clear, 0)).awaitResult().mapNotNull { it.rawValue }.toSet()
            check(values == setOf("https://example.com/receipt/demo", "DEMO24900")) { "A printed code changed: $values" }
        } finally { reader.close(); clear.recycle(); bitmap.recycle() }
    }

    @Test
    fun refusesToCreateInventedDetailsFromAnUnreadableBlankPhoto() = runBlocking<Unit> {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = newReceiptPhoto(context)
        val bitmap = Bitmap.createBitmap(400, 600, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.WHITE)
        file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        bitmap.recycle()
        try {
            val failure = runCatching { buildReadableScan(context, listOf(file)) }.exceptionOrNull()
            check(failure is IllegalStateException)
        } finally { file.delete() }
    }
}
