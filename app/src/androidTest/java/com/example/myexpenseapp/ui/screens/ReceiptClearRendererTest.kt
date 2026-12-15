package com.example.myexpenseapp.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.myexpenseapp.data.entity.ReceiptParser
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReceiptClearRendererTest {
    private fun pixels(bitmap: Bitmap, rect: Rect): IntArray = IntArray(rect.width() * rect.height()).also {
        bitmap.getPixels(it, 0, rect.width(), rect.left, rect.top, rect.width(), rect.height())
    }

    @Test fun rebuildsTiltedBlackTextOnCreamPaperWithoutRecolouringALogo() {
        val source = Bitmap.createBitmap(800, 900, Bitmap.Config.ARGB_8888)
        source.eraseColor(Color.rgb(238, 220, 180))
        val canvas = Canvas(source)
        val mesh = Paint().apply { color = Color.rgb(160, 148, 120); strokeWidth = 1f }
        for (x in 0 until source.width step 3) canvas.drawLine(x.toFloat(), 0f, x.toFloat(), source.height.toFloat(), mesh)
        for (y in 0 until source.height step 3) canvas.drawLine(0f, y.toFloat(), source.width.toFloat(), y.toFloat(), mesh)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(42, 38, 30); textSize = 28f; typeface = Typeface.MONOSPACE }
        val pieces = mutableListOf<ScanTextPiece>()
        fun word(text: String, x: Float, y: Float, angle: Double) {
            val bounds = Rect()
            paint.getTextBounds(text, 0, text.length, bounds)
            canvas.save(); canvas.translate(x, y); canvas.rotate(Math.toDegrees(angle).toFloat())
            canvas.drawText(text, 0f, 0f, paint); canvas.restore()
            val u = bounds.exactCenterX(); val v = bounds.exactCenterY()
            pieces.add(ScanTextPiece(text, x + u * kotlin.math.cos(angle) - v * kotlin.math.sin(angle),
                y + u * kotlin.math.sin(angle) + v * kotlin.math.cos(angle), bounds.width().toDouble(), bounds.height().toDouble(),
                angle, confidence = 1f))
        }
        word("RECEIPT", 55f, 80f, 0.0)
        repeat(4) { row -> word("ITEM LONG DESCRIPTION 2.00", 55f, 220f + row * 38, .08) }
        paint.color = Color.rgb(25, 65, 150)
        word("SPECIAL", 55f, 650f, 0.0)
        val logoRect = Rect(45, 610, 220, 670)
        val logoBefore = pixels(source, logoRect)
        val recognition = clearReceiptRecognitionImage(source)
        val result = renderClearReceipt(source, pieces, inkSource = recognition)
        try {
            check(result.redrawn >= 4) { "Tilt or paper tint blocked the body text: " + result.redrawn }
            check(logoBefore.contentEquals(pixels(result.bitmap, logoRect))) { "A coloured logo was redrawn as black text." }
        } finally { result.bitmap.recycle(); recognition.recycle(); source.recycle() }
    }

    @Test fun rebuildsAlignedTextInsideTheOriginalGridAndPreservesEveryPrintedCode() = runBlocking<Unit> {
        val source = Bitmap.createBitmap(1000, 1400, Bitmap.Config.ARGB_8888)
        source.eraseColor(Color.WHITE)
        val canvas = Canvas(source)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(32, 80, 170) }
        canvas.drawCircle(500f, 90f, 55f, paint)
        paint.color = Color.BLACK; paint.strokeWidth = 2f
        for (y in listOf(400f, 570f, 670f, 780f)) canvas.drawLine(50f, y, 950f, y, paint)
        for (x in listOf(50f, 700f, 950f)) canvas.drawLine(x, 400f, x, 780f, paint)
        val pieces = mutableListOf<ScanTextPiece>()
        paint.color = Color.rgb(105, 105, 105); paint.typeface = Typeface.SANS_SERIF; paint.textSize = 32f
        fun text(value: String, x: Float, baseline: Float, confidence: Float = 1f, observed: String = value) {
            canvas.drawText(value, x, baseline, paint)
            val box = Rect()
            paint.getTextBounds(value, 0, value.length, box)
            pieces.add(ScanTextPiece(observed, (x + box.exactCenterX()).toDouble(), (baseline + box.exactCenterY()).toDouble(),
                box.width().toDouble(), box.height().toDouble(), confidence = confidence))
        }
        paint.textSize = 44f; text("INVOICE", 60f, 220f)
        paint.textSize = 32f
        text("Date: 2026-11-18", 60f, 290f)
        text("Order Items:", 60f, 365f)
        text("crystal Lamps (Qty:", 65f, 460f)
        // Deliberately wrong, low-confidence OCR. Keep the source's actual "1)".
        text("1)", 65f, 505f, .3f, "7)")
        text("RM 199.00", 740f, 505f)
        text("Delivery Fee:", 65f, 630f); text("RM 50.00", 740f, 630f)
        text("Total Amount:", 65f, 740f); text("RM 249.00", 740f, 740f)
        fun code(value: String, format: BarcodeFormat, rect: Rect) {
            val matrix = MultiFormatWriter().encode(value, format, rect.width(), rect.height())
            source.setPixels(IntArray(rect.width() * rect.height()) { i ->
                if (matrix[i % rect.width(), i / rect.width()]) Color.BLACK else Color.WHITE
            }, 0, rect.width(), rect.left, rect.top, rect.width(), rect.height())
        }
        val qr = Rect(60, 920, 380, 1240)
        val barcode = Rect(450, 980, 920, 1160)
        code("https://example.com/receipt/demo", BarcodeFormat.QR_CODE, qr)
        code("DEMO24900", BarcodeFormat.CODE_128, barcode)
        val protected = listOf(qr, barcode).map {
            ClearReceiptRect(it.left.toDouble(), it.top.toDouble(), it.right.toDouble(), it.bottom.toDouble())
        }
        val before = pixels(source, Rect(0, 0, source.width, source.height))
        val result = renderClearReceipt(source, pieces, codes = protected)
        val reader = BarcodeScanning.getClient()
        try {
            check(result.redrawn >= 5) { "The clear view did not redraw reliable text." }
            check(before.contentEquals(pixels(source, Rect(0, 0, source.width, source.height)))) { "Source image changed." }
            for (rect in listOf(Rect(420, 20, 580, 160), qr, barcode)) {
                check(pixels(source, rect).contentEquals(pixels(result.bitmap, rect))) { "Artwork or a printed code was modified." }
            }
            for (y in listOf(400, 570, 670, 780)) {
                val strip = Rect(50, y - 1, 951, y + 2)
                check(pixels(source, strip).contentEquals(pixels(result.bitmap, strip))) { "An original table ruling was removed." }
            }
            val qty = result.placements.single { it.source.text == "7)" }
            val name = result.placements.single { it.source.text.startsWith("crystal") }
            val price = result.placements.single { it.source.text == "RM 199.00" }
            check(qty.target.y == name.target.y && price.target.y == name.target.y)
            check(pixels(result.bitmap, qty.source.clearBounds().expanded(1.0).let {
                Rect(it.left.toInt(), it.top.toInt(), it.right.toInt(), it.bottom.toInt())
            }).all { Color.red(it) > 240 }) { "The detached quantity was duplicated." }
            val values = reader.process(InputImage.fromBitmap(result.bitmap, 0)).awaitResult().mapNotNull { it.rawValue }.toSet()
            check(values == setOf("https://example.com/receipt/demo", "DEMO24900")) { "A printed code changed: " + values }
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val preview = File(checkNotNull(context.externalCacheDir), "synthetic-clear-layout.png")
            preview.outputStream().use { check(result.bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            File(checkNotNull(context.externalCacheDir), "synthetic-clear-layout-source.png").outputStream().use {
                check(source.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
            val parsed = ReceiptParser.parse(recognizeReceiptPages(listOf(ReceiptScanPage(preview))).map { it.text })
            check(parsed.items.single().quantity == "1") { "Uncertain OCR replaced the original quantity: " + parsed.items }
            check(parsed.items.single().amount == "199.00" && parsed.charges.single().amount == "50.00" && parsed.total == "249.00") { parsed.toString() }
        } finally { reader.close(); result.bitmap.recycle(); source.recycle() }
    }

    @Test fun distinguishesARealGridFromABroadFoldShadow() {
        val source = Bitmap.createBitmap(800, 1000, Bitmap.Config.ARGB_8888)
        source.eraseColor(Color.rgb(240, 235, 225))
        val canvas = Canvas(source)
        val paint = Paint().apply { color = Color.rgb(95, 95, 95) }
        canvas.drawRect(130f, 100f, 430f, 850f, paint)
        paint.color = Color.BLACK; paint.strokeWidth = 2f
        canvas.drawLine(50f, 930f, 750f, 930f, paint)
        canvas.drawLine(700f, 100f, 700f, 850f, paint)
        try {
            val rules = receiptRulings(source)
            check(rules.any { it.top < 931 && it.bottom > 929 && it.right - it.left > 600 }) { "A real horizontal ruling was lost." }
            check(rules.any { it.left < 701 && it.right > 699 && it.bottom - it.top > 600 }) { "A real vertical ruling was lost." }
            check(rules.none { it.intersects(ClearReceiptRect(135.0, 110.0, 425.0, 840.0)) }) {
                "A broad fold shadow was mistaken for table rulings: " + rules.size
            }
        } finally { source.recycle() }
    }

    @Test fun keepsUnruledPaperUnruledAndDoesNotInventUnreadableWords() {
        val source = Bitmap.createBitmap(500, 700, Bitmap.Config.ARGB_8888)
        source.eraseColor(Color.WHITE)
        val result = renderClearReceipt(source, emptyList())
        try {
            check(receiptRulings(source).isEmpty())
            check(result.redrawn == 0 && pixels(source, Rect(0, 0, 500, 700)).contentEquals(pixels(result.bitmap, Rect(0, 0, 500, 700))))
        } finally { result.bitmap.recycle(); source.recycle() }
    }
}
