package com.example.myexpenseapp.ui.screens

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReceiptClearReadabilityTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    @Before fun keepScreenAwake() {
        compose.runOnUiThread { compose.activity.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }

    private fun releaseImages(vararg images: Bitmap) {
        compose.runOnUiThread { compose.activity.setContent { Box(Modifier.fillMaxSize()) } }
        compose.waitForIdle()
        images.forEach { it.recycle() }
    }

    @Test fun longReceiptsFillTheWidthAndScrollInsteadOfShrinking() {
        val source = Bitmap.createBitmap(500, 2500, Bitmap.Config.ARGB_8888)
        source.eraseColor(Color.WHITE)
        try {
            compose.setContent { MyExpenseAppTheme { ReceiptClearImage(source, Modifier.fillMaxSize()) } }
            val viewport = compose.onNodeWithTag("clear-receipt-viewport").getUnclippedBoundsInRoot()
            val before = compose.onNodeWithContentDescription("Clear receipt").getUnclippedBoundsInRoot()
            val viewportWidth = (viewport.right - viewport.left).value
            check(kotlin.math.abs((before.right - before.left).value - viewportWidth) < 1)
            check(before.bottom - before.top > (viewport.bottom - viewport.top) * 2) { "The whole long receipt was shrunk to fit." }
            compose.onNodeWithTag("clear-receipt-viewport").performTouchInput { swipeUp() }
            compose.waitForIdle()
            val after = compose.onNodeWithContentDescription("Clear receipt").getUnclippedBoundsInRoot()
            check(after.top.value < before.top.value - 30) { "Single-finger scrolling was blocked." }
            compose.onNodeWithContentDescription("Zoom in clear receipt").performClick()
            compose.onNodeWithText("2.0×").assertExists()
            val zoomed = compose.onNodeWithContentDescription("Clear receipt").getUnclippedBoundsInRoot()
            check((zoomed.right - zoomed.left).value > viewportWidth * 1.9)
        } finally { releaseImages(source) }
    }

    @Test fun makesShadowedThermalPaperReadableWithoutLosingItsFooterOrBarcode() = runBlocking<Unit> {
        val source = Bitmap.createBitmap(900, 2400, Bitmap.Config.ARGB_8888)
        source.eraseColor(Color.rgb(172, 105, 100))
        val canvas = Canvas(source)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(120f, 50f, 780f, 2330f,
                intArrayOf(Color.rgb(236, 236, 236), Color.rgb(203, 203, 203), Color.rgb(228, 228, 228)),
                floatArrayOf(0f, .5f, 1f), Shader.TileMode.CLAMP)
        }
        canvas.drawRect(120f, 50f, 780f, 2330f, paint)
        paint.shader = null
        paint.color = Color.rgb(188, 188, 188); paint.strokeWidth = 10f
        paint.maskFilter = BlurMaskFilter(12f, BlurMaskFilter.Blur.NORMAL)
        canvas.drawLine(335f, 340f, 350f, 1700f, paint)
        paint.maskFilter = null
        paint.color = Color.rgb(32, 80, 170)
        canvas.drawCircle(450f, 130f, 38f, paint)
        paint.typeface = Typeface.MONOSPACE; paint.color = Color.rgb(140, 140, 140); paint.textSize = 30f
        canvas.drawText("DEMO MARKET", 175f, 245f, paint)
        canvas.drawText("2026-11-20 11:18", 175f, 305f, paint)
        repeat(30) { index ->
            canvas.drawText("ITEM " + (index + 1).toString().padStart(2, '0'), 175f, 390f + index * 42, paint)
            canvas.drawText("2.00", 650f, 390f + index * 42, paint)
        }
        canvas.drawText("TOTAL", 175f, 1735f, paint)
        canvas.drawText("59.99", 635f, 1735f, paint)
        canvas.drawText("LAST LINE", 175f, 2200f, paint)
        val matrix = MultiFormatWriter().encode("DEMO5999", BarcodeFormat.CODE_128, 550, 170)
        source.setPixels(IntArray(550 * 170) { index -> if (matrix[index % 550, index / 550]) Color.BLACK else Color.WHITE },
            0, 550, 175, 1850, 550, 170)
        val before = IntArray(source.width * source.height).also { source.getPixels(it, 0, source.width, 0, 0, source.width, source.height) }
        val result = createClearReceipt(source)
        val reader = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val scanner = BarcodeScanning.getClient()
        try {
            compose.setContent { MyExpenseAppTheme { ReceiptClearImage(result.bitmap, Modifier.fillMaxSize()) } }
            compose.waitForIdle()
            // Optional visual QA uses only this generated public fixture, never a user's stored photo.
            if (InstrumentationRegistry.getArguments().getString("visual_review") == "true") {
                InstrumentationRegistry.getInstrumentation().sendStatus(2, Bundle().apply {
                    putString("stream", "CLEAR_READABILITY_PREVIEW_READY\n")
                })
                Thread.sleep(25000)
            }
            check(result.bitmap.height.toFloat() / result.bitmap.width > 3.0f) { "The surrounding table was not removed." }
            check(result.redrawn > 8) { "Too little faded text was rebuilt: " + result.redrawn }
            // Perspective detection can retain a few edge pixels; the paper itself must fill the view.
            for ((x, y) in listOf(.05f to .025f, .95f to .025f, .05f to .95f, .95f to .95f)) {
                val paper = result.bitmap.getPixel((result.bitmap.width * x).toInt(), (result.bitmap.height * y).toInt())
                check(kotlin.math.abs(Color.red(paper) - Color.green(paper)) < 12) { "Surrounding table still occupies the paper area." }
            }
            check(result.placements.count { it.source.text.startsWith("ITEM", ignoreCase = true) } >= 20) { "Faded item rows were lost." }
            val words = reader.process(InputImage.fromBitmap(result.bitmap, 0)).awaitResult().text
            check(words.contains("59.99") && words.contains("LAST LINE")) { "A total or footer was cut off: " + words }
            check(scanner.process(InputImage.fromBitmap(result.bitmap, 0)).awaitResult().any { it.rawValue == "DEMO5999" })
            val after = IntArray(source.width * source.height).also { source.getPixels(it, 0, source.width, 0, 0, source.width, source.height) }
            check(before.contentEquals(after)) { "The original photo was modified." }
        } finally { reader.close(); scanner.close(); releaseImages(result.bitmap, source) }
    }
}
