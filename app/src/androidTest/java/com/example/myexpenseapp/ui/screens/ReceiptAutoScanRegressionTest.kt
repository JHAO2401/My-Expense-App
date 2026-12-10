package com.example.myexpenseapp.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.exifinterface.media.ExifInterface
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.myexpenseapp.data.entity.LocalReceipts
import com.example.myexpenseapp.data.entity.ReceiptParser
import com.example.myexpenseapp.data.entity.SavedReceipt
import java.io.File
import java.nio.ByteBuffer
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReceiptAutoScanRegressionTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun readsAllPrintedItemsFromTheSuppliedBlackHideScan() = runBlocking<Unit> {
        val name = InstrumentationRegistry.getArguments().getString("blackHidePhoto")
        assumeTrue(name != null && name == File(name).name)
        val file = File(context.cacheDir, checkNotNull(name))
        check(file.isFile) { "The supplied receipt photo was not found." }
        val pages = listOf(ReceiptScanPage(file))
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity {
                it.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            val standard = recognizeReceiptPages(pages).single()
            val detected = ReceiptParser.parse(listOf(standard.text), standard.merchantHints)
            check(detected.merchant.orEmpty().contains("BLACK HIDE", ignoreCase = true))
            val initial = ReceiptDraft.from(detected, standard.text, emptyList())
            val reviewed = if (initial.needsItemReread()) initial.rereadItemsWithOcr(pages, allowPartial = true) ?: initial
            else initial
            val names = reviewed.items.map { it.name.uppercase().replace('É', 'E') }
            check(names == listOf("ENTREE PLATTER", "STRIPLOIN 300G", "EYE FILLET 270G", "RIB EYE 350G", "CHEDDAR MASH", "RED WINE")) {
                "Expected all six printed items, got ${reviewed.items}"
            }
            check(reviewed.items.map { it.quantity } == listOf("1", "1", "1", "1", "2", "1"))
            check(reviewed.items.map { it.amount } == listOf("39.00", "78.00", "85.00", "96.00", "21.00", "15.00"))
            check(reviewed.subtotal == "334.00" && reviewed.total == "334.00")
        }
    }

    @Test
    fun readsTheSuppliedOriginalPenangKayuPhotoWithOcr() = runBlocking<Unit> {
        val name = InstrumentationRegistry.getArguments().getString("kayuPhoto")
        assumeTrue(name != null && name == File(name).name)
        val file = File(context.cacheDir, checkNotNull(name))
        check(file.isFile) { "The supplied original receipt photo is missing." }
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity {
                it.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            val pages = listOf(ReceiptScanPage(file))
            val page = recognizeReceiptPages(pages).single()
            val recognized = ReceiptParser.parse(listOf(page.text), page.merchantHints)
            val first = ReceiptDraft.from(recognized, page.text, emptyList())
            val reviewed = if (first.needsItemReread()) first.rereadItemsWithOcr(pages, allowPartial = true) ?: first else first
            check(reviewed.merchant.equals("ORIGINAL PENANG KAYU", ignoreCase = true)) { "The supplied image does not match the receipt." }
            check(reviewed.items.map { it.name.uppercase() } == listOf("TEH TARIK", "TEA O LIMAU SEJUK"))
            check(reviewed.items.map { it.quantity } == listOf("1", "1"))
            check(reviewed.items.map { it.amount } == listOf("4.30", "4.50"))
            check(reviewed.subtotal == "8.80" && reviewed.tax == "0.53")
            check(reviewed.charges.single().amount == "0.02" && reviewed.total == "9.35")
            check(reviewed.date == "19/06/2024" && reviewed.time == "10:40 PM")
        }
    }

    @Test
    fun detailOcrKeepsPriceColumnsAlignedAcrossOverlappingStrips() = runBlocking<Unit> {
        val file = newReceiptPhoto(context)
        val bitmap = Bitmap.createBitmap(800, 1850, Bitmap.Config.ARGB_8888)
        try {
            bitmap.eraseColor(Color.WHITE)
            val canvas = Canvas(bitmap)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 40f }
            fun row(y: Float, name: String, amount: String) {
                canvas.drawText(name, 90f, y, paint)
                canvas.drawText(amount, 580f, y, paint)
            }
            canvas.drawText("Order Items:", 90f, 675f, paint)
            row(766f, "2 GRANOLA", "12.50")
            row(831f, "1 YOGURT", "4.30")
            row(896f, "1 BANANA", "2.00")
            row(985f, "Subtotal", "18.80")
            file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.JPEG, 98, it)) }

            val reading = recognizeReceiptPages(listOf(ReceiptScanPage(file)), ReceiptOcrPass.DETAIL).single()
            val parsed = ReceiptParser.parse(listOf(reading.text))
            check(parsed.items.map { it.name } == listOf("GRANOLA", "YOGURT", "BANANA")) { reading.text }
            check(parsed.items.map { it.quantity } == listOf("2", "1", "1")) { reading.text }
            check(parsed.items.map { it.amount } == listOf("12.50", "4.30", "2.00")) { reading.text }
            check(parsed.subtotal == "18.80") { reading.text }
        } finally {
            bitmap.recycle()
            file.delete()
        }
    }

    @Test
    fun recognizesMalayAndChineseReceiptPhotos() = runBlocking<Unit> {
        val receipts = listOf(
            listOf(
                "KEDAI SERI", "Tarikh: 21/11/2026", "Nama Barang Kuantiti Amaun",
                "2 Nasi goreng RM 12.00", "1 Teh tarik RM 4.50", "Jumlah kecil RM 16.50",
                "Cukai RM 1.00", "Jumlah bayar RM 17.50"
            ) to listOf("Nasi goreng", "Teh tarik"),
            listOf(
                "小林茶館", "日期: 2026年11月21日", "商品名稱 數量 金額",
                "2 奶茶 RM 12.00", "1 菠蘿包 RM 4.50", "小計 RM 16.50",
                "稅額 RM 1.00", "實付 RM 17.50"
            ) to listOf("奶茶", "菠蘿包")
        )
        for ((lines, expectedNames) in receipts) {
            val file = newReceiptPhoto(context)
            val bitmap = Bitmap.createBitmap(920, 1000, Bitmap.Config.ARGB_8888)
            try {
                bitmap.eraseColor(Color.WHITE)
                val canvas = Canvas(bitmap)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 46f }
                lines.forEachIndexed { index, line ->
                    canvas.drawText(line, 60f, 120f + index * 92f, paint)
                }
                file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.JPEG, 98, it)) }
                val reading = recognizeReceiptPages(listOf(ReceiptScanPage(file))).single()
                val parsed = ReceiptParser.parse(listOf(reading.text))
                check(parsed.items.map { it.name } == expectedNames) { reading.text }
                check(parsed.items.map { it.quantity } == listOf("2", "1")) { reading.text }
                check(parsed.items.map { it.amount } == listOf("12.00", "4.50")) { reading.text }
                check(parsed.subtotal == "16.50" && parsed.tax == "1.00" && parsed.total == "17.50") {
                    reading.text
                }
            } finally {
                bitmap.recycle()
                file.delete()
            }
        }
    }

    private fun jpeg(width: Int = 4032, height: Int = 3024): File {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.rgb(220, 215, 200))
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(100, 95, 80); textSize = 64f }
        repeat(12) { row -> canvas.drawText("ORIGINAL LINE " + row + " 12.50", 200f, 300f + row * 180, paint) }
        val file = newReceiptPhoto(context)
        try { file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.JPEG, 98, it)) } }
        finally { bitmap.recycle() }
        return file
    }

    @Test
    fun preservesEveryByteAndFullResolutionOfAutomaticScanOutput() = runBlocking<Unit> {
        val source = jpeg()
        val before = source.readBytes()
        var imported = emptyList<ReceiptScanPage>()
        try {
            imported = importAutoScannedReceipts(context, listOf(Uri.fromFile(source)))
            val page = imported.single()
            check(page.originalFile == null)
            check(before.contentEquals(page.file.readBytes())) { "The automatic scan was reprocessed or recompressed." }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(page.file.absolutePath, bounds)
            check(bounds.outWidth == 4032 && bounds.outHeight == 3024) { "The scan was downsampled." }
        } finally { source.delete(); imported.forEach { it.deleteTemporaryFiles() } }
    }

    @Test
    fun keepsNativeJpegPixelsAndOrientationWithoutASmallPreviewCopy() = runBlocking<Unit> {
        val source = jpeg()
        var page: ReceiptScanPage? = null
        try {
            val saved = saveCapturedReceiptJpeg(context, ByteBuffer.wrap(source.readBytes()), 4032, 3024, 90, null)
            page = saved
            val original = checkNotNull(saved.originalFile)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(original.absolutePath, bounds)
            check(bounds.outWidth == 4032 && bounds.outHeight == 3024)
            check(ExifInterface(original.absolutePath).rotationDegrees == 90)
            val full = decodeReceiptBitmap(original, 4096)
            try { check(full.width == 3024 && full.height == 4032) } finally { full.recycle() }
            val preparedBounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(saved.file.absolutePath, preparedBounds)
            check(preparedBounds.outWidth.toLong() * preparedBounds.outHeight > 3_000_000) { "The processed photo still discards detail at the old 3MP limit." }
        } finally { source.delete(); page?.deleteTemporaryFiles() }
    }

    @Test
    fun rollsBackPartialAutomaticImportsAndDoesNotDuplicatePriorPages() = runBlocking<Unit> {
        val source = jpeg(800, 1100)
        val missing = File(context.cacheDir, "missing-document-scan-test-" + System.nanoTime() + ".jpg")
        val before = context.cacheDir.listFiles().orEmpty().map { it.name }.toSet()
        try {
            check(runCatching { importAutoScannedReceipts(context, listOf(Uri.fromFile(source), Uri.fromFile(missing))) }.isFailure)
            val after = context.cacheDir.listFiles().orEmpty().map { it.name }.toSet()
            check(before == after) { "A partial automatic scan was left in the cache." }
        } finally { source.delete() }
    }

    @Test
    fun archivesMixedPagesWithoutClaimingAScannedImageIsItsOriginal() = runBlocking<Unit> {
        val manual = jpeg(800, 1100)
        val auto = jpeg(800, 1100)
        val original = jpeg(900, 1200)
        val record = SavedReceipt(
            id = LocalReceipts.newId(), userId = -android.os.SystemClock.uptimeMillis(),
            merchant = "SYNTHETIC SCAN TEST", purchaseDate = 0, timeKnown = false, savedAt = System.currentTimeMillis(),
            total = "1.00", currency = "MYR", tax = null, category = null, wallet = null, codes = emptyList(), pages = emptyList()
        )
        var archived: SavedReceipt? = null
        try {
            val pages = listOf(ReceiptScanPage(manual, original), ReceiptScanPage(auto))
            val saved = LocalReceipts.save(context, record, pages.map { it.file }, pages.originalPhotos())
            archived = saved
            check(saved.originalPages.size == 2 && saved.originalPages[0].isNotBlank() && saved.originalPages[1].isBlank())
            check(LocalReceipts.list(context, record.userId).single().originalPages == saved.originalPages)
        } finally { archived?.let { LocalReceipts.delete(context, it) }; manual.delete(); auto.delete(); original.delete() }
    }
}
