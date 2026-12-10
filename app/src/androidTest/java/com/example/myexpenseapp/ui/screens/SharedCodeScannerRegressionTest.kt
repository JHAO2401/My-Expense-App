package com.example.myexpenseapp.ui.screens

import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SharedCodeScannerRegressionTest {
    @Test
    fun routesDecodedFriendQrReceiptQrAndLinearBarcodeToTheirOwnActions() = runBlocking<Unit> {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        suspend fun decode(bitmap: Bitmap): String {
            val file = newReceiptPhoto(context)
            try {
                file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
                return readReceiptCodes(listOf(ReceiptScanPage(file))).single()
            } finally { bitmap.recycle(); file.delete() }
        }
        fun encode(value: String, format: BarcodeFormat): Bitmap {
            val matrix = MultiFormatWriter().encode(value, format, 1200, 800)
            return Bitmap.createBitmap(matrix.width, matrix.height, Bitmap.Config.ARGB_8888).apply {
                val pixels = IntArray(matrix.width * matrix.height) { index ->
                    if (matrix[index % matrix.width, index / matrix.width]) Color.BLACK else Color.WHITE
                }
                setPixels(pixels, 0, matrix.width, 0, 0, matrix.width, matrix.height)
            }
        }
        val friendEmail = "qr+friend-test@example.com"
        val friendCode = decode(checkNotNull(createFriendQrBitmap(friendEmail, 900)))
        check(resolveScannedCode(friendCode) == ScannedCodeTarget.Friend(friendEmail)) {
            "A friend QR must not enter receipt lookup."
        }
        check(receiptLookupCodes(listOf(friendCode, "001234567890", friendCode, "001234567890")) == listOf("001234567890")) {
            "Friend codes must never be attached to receipt history."
        }
        for ((value, format) in listOf(
            "https://example.com/receipt/123?email=shop@example.com" to BarcodeFormat.QR_CODE,
            "001234567890" to BarcodeFormat.CODE_128
        )) {
            val decoded = decode(encode(value, format))
            check(decoded == value)
            check(resolveScannedCode(decoded) == ScannedCodeTarget.Receipt(value)) {
                "Receipt links and barcode identifiers must not enter friend lookup."
            }
        }
    }
}
