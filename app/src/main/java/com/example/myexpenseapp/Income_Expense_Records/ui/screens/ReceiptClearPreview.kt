package com.example.myexpenseapp.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.tooling.preview.Preview
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter

/** Preview cleaned receipt text with the original layout. */
@Preview(name = "Clear text with original grid and graphics", widthDp = 360, heightDp = 640)
@Composable
private fun ReceiptClearTextPreview() {
    val bitmap = remember {
        val source = Bitmap.createBitmap(1000, 1400, Bitmap.Config.ARGB_8888)
        source.eraseColor(Color.WHITE)
        val canvas = Canvas(source)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(32, 80, 170) }
        canvas.drawCircle(500f, 90f, 55f, paint)
        paint.color = Color.BLACK; paint.strokeWidth = 2f
        for (y in listOf(400f, 570f, 670f, 780f)) canvas.drawLine(50f, y, 950f, y, paint)
        for (x in listOf(50f, 700f, 950f)) canvas.drawLine(x, 400f, x, 780f, paint)
        val pieces = mutableListOf<ScanTextPiece>()
        paint.color = Color.rgb(105, 105, 105); paint.typeface = Typeface.SANS_SERIF
        fun text(value: String, x: Float, y: Float, size: Float = 32f, confidence: Float = 1f) {
            paint.textSize = size
            canvas.drawText(value, x, y, paint)
            val bounds = Rect()
            paint.getTextBounds(value, 0, value.length, bounds)
            pieces.add(ScanTextPiece(value, (x + bounds.exactCenterX()).toDouble(), (y + bounds.exactCenterY()).toDouble(),
                bounds.width().toDouble(), bounds.height().toDouble(), confidence = confidence))
        }
        text("INVOICE", 60f, 220f, 44f)
        text("Date: 2026-11-18", 60f, 290f)
        text("Order Items:", 60f, 365f)
        text("crystal Lamps (Qty:", 65f, 460f)
        text("1)", 65f, 505f, confidence = .3f); text("RM 199.00", 740f, 505f)
        text("Delivery Fee:", 65f, 630f); text("RM 50.00", 740f, 630f)
        text("Total Amount:", 65f, 740f); text("RM 249.00", 740f, 740f)
        val codes = listOf(Rect(60, 920, 380, 1240), Rect(450, 980, 920, 1160))
        for ((index, rect) in codes.withIndex()) {
            val matrix = MultiFormatWriter().encode(if (index == 0) "https://example.com/receipt/demo" else "DEMO24900",
                if (index == 0) BarcodeFormat.QR_CODE else BarcodeFormat.CODE_128, rect.width(), rect.height())
            source.setPixels(IntArray(rect.width() * rect.height()) { pixel ->
                if (matrix[pixel % rect.width(), pixel / rect.width()]) Color.BLACK else Color.WHITE
            }, 0, rect.width(), rect.left, rect.top, rect.width(), rect.height())
        }
        val result = renderClearReceipt(source, pieces, codes = codes.map {
            ClearReceiptRect(it.left.toDouble(), it.top.toDouble(), it.right.toDouble(), it.bottom.toDouble())
        }).bitmap
        source.recycle()
        result
    }
    Surface(Modifier.fillMaxSize(), color = androidx.compose.ui.graphics.Color.White) {
        Image(bitmap.asImageBitmap(), contentDescription = "Synthetic clear receipt", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
    }
}
