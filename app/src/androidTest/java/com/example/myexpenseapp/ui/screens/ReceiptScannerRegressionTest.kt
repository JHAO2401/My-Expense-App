package com.example.myexpenseapp.ui.screens

import android.Manifest
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.swipeLeft
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.viewinterop.AndroidView
import com.example.myexpenseapp.data.entity.LocalReceipts
import com.example.myexpenseapp.data.entity.ReceiptLineItem
import com.example.myexpenseapp.data.entity.SavedReceipt
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.size
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.example.myexpenseapp.data.entity.ReceiptParser
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReceiptScannerRegressionTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @org.junit.Before
    fun keepScreenAwakeWhileTesting() {
        compose.runOnUiThread { compose.activity.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
        if (android.os.Build.VERSION.SDK_INT >= 28) {
            val instrumentation = InstrumentationRegistry.getInstrumentation()
            instrumentation.uiAutomation.grantRuntimePermission(instrumentation.targetContext.packageName, Manifest.permission.CAMERA)
        }
    }

    @Test
    @SdkSuppress(minSdkVersion = 28)
    fun opensGoogleAutoScanOnceAndKeepsLiveCodeCameraSeparate() {
        val launches = java.util.concurrent.atomic.AtomicInteger()
        val scanner = ReceiptDocumentScanner {
            launches.incrementAndGet()
            throw IllegalStateException("Synthetic scanner unavailable")
        }
        val restoration = androidx.compose.ui.test.junit4.StateRestorationTester(compose)
        restoration.setContent { MyExpenseAppTheme { ReceiptScannerScreen(documentScanner = scanner) } }
        fun ready() = compose.waitUntil(10_000) {
            compose.onAllNodes(hasText(" Auto scan") and isEnabled()).fetchSemanticsNodes().isNotEmpty()
        }
        ready()
        check(launches.get() == 1)
        compose.onNodeWithContentDescription("Receipt camera preview").assertDoesNotExist()
        compose.onNodeWithContentDescription("Camera zoom").assertDoesNotExist()
        restoration.emulateSavedInstanceStateRestore()
        ready()
        check(launches.get() == 1) { "Restoration reopened the scanner." }
        compose.onNodeWithText(" Auto scan").performClick()
        ready()
        check(launches.get() == 2)
        compose.onNodeWithText("QR / Barcode").performClick()
        compose.waitUntil(30_000) { compose.onAllNodes(hasContentDescription("Camera zoom")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(" Scan code from image").assertIsDisplayed()
        compose.onNodeWithText("Receipt").performClick()
        compose.waitUntil(10_000) { launches.get() == 3 && compose.onAllNodes(hasText(" Scan code from image")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("Receipt camera preview").assertDoesNotExist()
    }

    @Test
    @SdkSuppress(minSdkVersion = 28)
    fun opensLiveQrAndBarcodeEntryWithoutLaunchingTheDocumentScanner() {
        val launches = java.util.concurrent.atomic.AtomicInteger()
        val closes = java.util.concurrent.atomic.AtomicInteger()
        val scanner = ReceiptDocumentScanner {
            launches.incrementAndGet()
            throw IllegalStateException("The QR entry must not call the document scanner.")
        }
        compose.setContent { MyExpenseAppTheme {
            ReceiptScannerScreen(startWithCode = true, documentScanner = scanner, onClose = { closes.incrementAndGet() })
        } }
        compose.waitUntil(30_000) { compose.onAllNodes(hasContentDescription("Camera zoom")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Scan QR / Barcode").assertIsDisplayed()
        compose.onNodeWithText(" Scan code from image").assertExists()
        compose.onNodeWithContentDescription("Receipt camera preview").assertDoesNotExist()
        check(launches.get() == 0)
        compose.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.CREATED)
        compose.activityRule.scenario.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
        compose.onNodeWithContentDescription("Camera zoom").assertExists()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitUntil(5_000) { closes.get() == 1 }
        check(launches.get() == 0)
    }

    @Test
    fun opensSavedReceiptHistoryFromTheLiveQrAndBarcodePage() = runBlocking<Unit> {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val userId = -20261120L
        val record = SavedReceipt(
            id = LocalReceipts.newId(), userId = userId, merchant = "DEMO QR HISTORY",
            purchaseDate = 1795046400000L, timeKnown = true, savedAt = System.currentTimeMillis(),
            total = "249.00", currency = "MYR", tax = null, category = null, wallet = null,
            codes = listOf("DEMO-HISTORY-QR"), pages = emptyList(),
            sourceUrl = "https://example.com/receipt/history-test",
            items = listOf(ReceiptLineItem("Lamp", "1", "199.00")),
            charges = listOf(com.example.myexpenseapp.data.entity.ReceiptCharge("Delivery Fee", "50.00"))
        )
        val saved = LocalReceipts.save(context, record, emptyList())
        try {
            val user = com.example.myexpenseapp.data.entity.AppUser(userId, "history@example.test", "", "History test")
            compose.setContent { MyExpenseAppTheme {
                ReceiptScannerScreen(user = user, startWithCode = true)
            } }
            compose.onNodeWithContentDescription("Receipt history").assertIsDisplayed().performClick()
            compose.waitUntil(10_000) { compose.onAllNodes(hasText("DEMO QR HISTORY")).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("DEMO QR HISTORY").performClick()
            compose.onNodeWithText("Receipt details").assertIsDisplayed()
            compose.onNodeWithText("1 × Lamp").assertExists()
            compose.onNodeWithContentDescription("Total paid · 249.00").assertExists()
            compose.onNodeWithContentDescription("Back to history").performClick()
            compose.onNodeWithText("Scan history").assertIsDisplayed()
            compose.onNode(hasContentDescription("Close") and hasAnyAncestor(isDialog())).performClick()
            compose.onNodeWithText("Scan QR / Barcode").assertIsDisplayed()
        } finally {
            File(File(File(context.noBackupFilesDir, "receipts"), userId.toString()), saved.id).deleteRecursively()
        }
    }

    @Test
    @SdkSuppress(minSdkVersion = 28)
    fun keepsGoogleProcessedPhotosAndReturnsToThemAfterCodeMode() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = newReceiptPhoto(context)
        val bitmap = Bitmap.createBitmap(400, 600, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.WHITE)
        file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.JPEG, 98, it)) }
        bitmap.recycle()
        val launches = java.util.concurrent.atomic.AtomicInteger()
        val scanner = ReceiptDocumentScanner {
            launches.incrementAndGet()
            throw IllegalStateException("Synthetic scanner unavailable")
        }
        try {
            compose.setContent { MyExpenseAppTheme {
                ReceiptScannerScreen(documentScanner = scanner, initialPages = listOf(ReceiptScanPage(file)))
            } }
            compose.waitUntil(5_000) { compose.onAllNodes(hasContentDescription("Scanned receipt preview")).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("1 photos").assertExists()
            compose.onNodeWithContentDescription("Receipt camera preview").assertDoesNotExist()
            compose.onNodeWithContentDescription("Camera zoom").assertDoesNotExist()
            check(launches.get() == 0)
            compose.onNodeWithContentDescription("Scanned receipt preview").performClick()
            compose.onNodeWithText("Original").assertDoesNotExist()
            compose.onNodeWithText("Clear text").assertIsDisplayed()
            compose.onNodeWithContentDescription("Close photo").performClick()
            compose.onNodeWithText("QR / Barcode").performClick()
            compose.onNodeWithText("Receipt").performClick()
            compose.onNodeWithText("1 photos").assertExists()
            check(launches.get() == 0)
            compose.onNodeWithText(" Scan more").performClick()
            compose.waitUntil(10_000) {
                launches.get() == 1 && compose.onAllNodes(hasText(" Scan more") and isEnabled()).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText("1 photos").assertExists()
        } finally { file.delete() }
    }

    @Test
    fun quickActionsExposeOneSharedQrAndBarcodeEntry() {
        val receipts = java.util.concurrent.atomic.AtomicInteger()
        val codes = java.util.concurrent.atomic.AtomicInteger()
        val legacyFriends = java.util.concurrent.atomic.AtomicInteger()
        compose.setContent { MyExpenseAppTheme {
            ExpenseBottomBar(
                items = emptyList(), selectedIndex = 0, onItemClick = {},
                onCenterClick = { receipts.incrementAndGet() },
                onQrScanClick = { legacyFriends.incrementAndGet() },
                onReceiptCodeScanClick = { codes.incrementAndGet() }
            )
        } }
        for (title in listOf("Scan Receipt", "QR / Barcode")) {
            compose.onNodeWithContentDescription("Open quick actions").performClick()
            compose.onNodeWithText("Friends QR").assertDoesNotExist()
            compose.onNodeWithText("Receipts & friends").assertIsDisplayed()
            compose.onNodeWithText(title).assertIsDisplayed().performClick()
        }
        check(receipts.get() == 1 && codes.get() == 1 && legacyFriends.get() == 0)
    }

    @Test
    fun friendCodeShowsTransientValidationWithoutWritingAReceipt() {
        var closed by androidx.compose.runtime.mutableStateOf(false)
        compose.setContent { MyExpenseAppTheme {
            com.example.myexpenseapp.ui.components.AppFeedbackProvider {
                if (!closed) ScannedFriendResultDialog("qr-test@example.com", user = null, onClose = { closed = true })
            }
        } }
        compose.waitUntil(5_000) { closed }
        compose.onNodeWithText("Sign in to add this friend.").assertIsDisplayed()
        compose.onNodeWithText("Friend QR").assertDoesNotExist()
        compose.onNodeWithText("Barcode number detected").assertDoesNotExist()
    }

    @Test
    fun canLeaveWhileGoogleAutoScanIsStillStarting() {
        val started = java.util.concurrent.atomic.AtomicBoolean()
        val cancelled = java.util.concurrent.atomic.AtomicBoolean()
        val scanner = ReceiptDocumentScanner {
            started.set(true)
            try { kotlinx.coroutines.awaitCancellation() }
            finally { cancelled.set(true) }
        }
        var open by androidx.compose.runtime.mutableStateOf(true)
        compose.setContent { MyExpenseAppTheme {
            if (open) ReceiptScannerScreen(documentScanner = scanner, onClose = { open = false })
        } }
        compose.waitUntil(5_000) { started.get() }
        compose.onNodeWithContentDescription("Close").performClick()
        compose.waitUntil(5_000) { cancelled.get() }
    }

    @Test
    fun canExpandALongScannedCodeWithoutLosingAnyCharacters() {
        val code = "DEMO-CODE-" + "ABCD0123456789".repeat(12)
        compose.setContent { MyExpenseAppTheme {
            androidx.compose.material3.Surface {
                ReceiptScannedCode(code, Modifier.padding(16.dp))
            }
        } }
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("Show full code")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Show full code").performClick()
        compose.onNodeWithText("Hide code").assertExists()
        val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        compose.onNodeWithText(code).performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) { it(layouts) }
        check(layouts.single().layoutInput.text.text == code && !layouts.single().hasVisualOverflow) { "The expanded code was truncated." }
        compose.onNodeWithText("Hide code").performClick()
        compose.onNodeWithText("Show full code").assertExists()
    }

    @Test
    fun hidesTheFrameOnEmptyScenesAndFollowsOnlyDetectedContent() {
        var outline by androidx.compose.runtime.mutableStateOf<List<androidx.compose.ui.geometry.Offset>?>(null)
        compose.setContent { MyExpenseAppTheme {
            androidx.compose.material3.Surface(color = androidx.compose.ui.graphics.Color.Black) {
                ReceiptDetectionOutline(outline, Modifier.size(200.dp, 300.dp))
            }
        } }
        fun blueBounds(description: String): IntArray {
            val bitmap = compose.onNodeWithContentDescription(description).captureToImage().asAndroidBitmap()
            var left = bitmap.width; var top = bitmap.height; var right = -1; var bottom = -1; var count = 0
            for (y in 0 until bitmap.height step 2) for (x in 0 until bitmap.width step 2) {
                val pixel = bitmap.getPixel(x, y)
                if (Color.red(pixel) < 100 && Color.green(pixel) > 110 && Color.blue(pixel) > 190) {
                    left = minOf(left, x); top = minOf(top, y); right = maxOf(right, x); bottom = maxOf(bottom, y); count++
                }
            }
            return intArrayOf(left, top, right, bottom, count)
        }
        fun detect(left: Float, top: Float, right: Float, bottom: Float): List<androidx.compose.ui.geometry.Offset> {
            val bitmap = Bitmap.createBitmap(400, 600, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.drawColor(Color.rgb(110, 60, 30))
            canvas.drawRect(left, top, right, bottom, Paint().apply { color = Color.rgb(225, 220, 200) })
            try {
                val corners = checkNotNull(receiptPaperCorners(bitmap))
                return (0..3).map { i -> androidx.compose.ui.geometry.Offset(corners[i * 2] / 400, corners[i * 2 + 1] / 600) }
            } finally { bitmap.recycle() }
        }
        check(blueBounds("Searching for receipt")[4] == 0) { "An empty scene must not show a fixed blue frame." }
        val small = detect(130f, 150f, 270f, 450f)
        compose.runOnIdle { outline = small }
        val smallBounds = blueBounds("Receipt detected")
        val large = detect(60f, 50f, 340f, 550f)
        compose.runOnIdle { outline = large }
        val largeBounds = blueBounds("Receipt detected")
        check(smallBounds[4] > 0 && largeBounds[4] > 0)
        check(largeBounds[0] < smallBounds[0] - 60 && largeBounds[2] > smallBounds[2] + 60)
        check(largeBounds[1] < smallBounds[1] - 60 && largeBounds[3] > smallBounds[3] + 60)
        compose.runOnIdle { outline = null }
        check(blueBounds("Searching for receipt")[4] == 0) { "The frame must disappear when detected content is removed." }
    }

    @Test
    fun keepsWrappedInvoiceTextTogetherAfterRealOcr() = runBlocking<Unit> {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = newReceiptPhoto(context)
        val bitmap = Bitmap.createBitmap(1000, 1100, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 34f; typeface = Typeface.SANS_SERIF }
        fun line(text: String, y: Float, x: Float = 60f) { canvas.drawText(text, x, y, paint) }
        paint.textSize = 48f
        line("INVOICE", 90f)
        paint.textSize = 34f
        line("Invoice #: INV-DEMO-123", 170f)
        line("Date: 2026-11-18", 230f)
        line("Payment: PayPal Developer Portal", 290f)
        line("Bill To:", 370f)
        line("member", 425f)
        line("Phone: 011-1234 5678", 480f)
        line("Email: member@example.com", 535f)
        line("Order Items:", 620f)
        line("crystal Lamps (Qty:", 690f)
        line("1)", 735f); line("RM 199.00", 735f, 730f)
        line("Delivery Fee:", 815f); line("RM 50.00", 815f, 730f)
        line("Total Amount:", 895f); line("RM 249.00", 895f, 730f)
        file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        bitmap.recycle()
        try {
            val document = recognizeReadableScan(listOf(file))
            val item = document.rows.single { row -> row.cells.first().text.contains("crystal", ignoreCase = true) }
            check(item.cells.first().text.contains("Qty: 1)", ignoreCase = true)) { document.text }
            check(item.cells.last().text == "RM 199.00") { document.text }
            compose.setContent { MyExpenseAppTheme { ReceiptReadableText(document, Modifier.fillMaxSize().testTag("invoice-transcript")) } }
            compose.onNodeWithText(item.cells.first().text).assertExists()
            compose.onNodeWithText("RM 199.00").assertExists()
            // Only this generated public fixture is exported for layout inspection.
            val preview = File(checkNotNull(context.externalCacheDir), "synthetic-invoice-transcript.png")
            compose.onNodeWithTag("invoice-transcript").captureToImage().asAndroidBitmap().let { rendered ->
                preview.outputStream().use { check(rendered.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            }
        } finally { file.delete() }
    }

    @Test
    fun defaultsToTheScannedPhotoWithoutRebuildingItsText() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = newReceiptPhoto(context)
        val bitmap = Bitmap.createBitmap(800, 1100, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 42f; typeface = Typeface.SANS_SERIF }
        listOf("TEST SHOP", "08/04/2025 11:18", "Fresh milk 2.00", "Bread 3.00", "TOTAL 5.00").forEachIndexed { index, text -> canvas.drawText(text, 80f, 140f + index * 140, paint) }
        file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        bitmap.recycle()
        val original = file.readBytes()
        try {
            compose.setContent { MyExpenseAppTheme {
                ReceiptPhotoZoomDialog("scan-photo-ui", { file }, { file }) {}
            } }
            compose.waitUntil(5_000) { compose.onAllNodes(hasContentDescription("Scanned receipt photo")).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Straightened").assertIsDisplayed()
            compose.onNodeWithText("Clear text").assertIsDisplayed()
            compose.onNodeWithText("TEST SHOP").assertDoesNotExist()
            compose.onNodeWithContentDescription("Zoom in photo").performClick()
            compose.onNodeWithText("2.0×").assertExists()
            compose.onNodeWithText("Original").performClick()
            compose.waitUntil(5_000) { compose.onAllNodes(hasContentDescription("Original receipt photo")).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Straightened").performClick()
            compose.onNodeWithContentDescription("Scanned receipt photo").assertExists()
            val transcriptsBefore = context.cacheDir.listFiles().orEmpty().filter { it.name.startsWith("receipt-readable-") }.toSet()
            compose.onNodeWithText("Clear text").performClick()
            compose.waitUntil(60_000) { compose.onAllNodes(hasContentDescription("Clear receipt")).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Full receipt").assertDoesNotExist()
            compose.onNodeWithText("Text only").assertDoesNotExist()
            compose.onNodeWithContentDescription("Zoom in clear receipt").performClick()
            compose.onNodeWithText("2.0×").assertExists()
            check(context.cacheDir.listFiles().orEmpty().filter { it.name.startsWith("receipt-readable-") }.toSet() == transcriptsBefore) { "Viewing text must not generate a substitute receipt image." }
            compose.onNodeWithText("Straightened").performClick()
            compose.onNodeWithContentDescription("Scanned receipt photo").assertExists()
            check(original.contentEquals(file.readBytes()))
        } finally { file.delete() }
    }

    @Test
    fun opensReceiptPhotoAndZoomsWithoutChangingItsFile() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = newReceiptPhoto(context)
        val bitmap = Bitmap.createBitmap(300, 500, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.WHITE)
        file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        bitmap.recycle()
        val originalBytes = file.readBytes()
        try {
            compose.setContent { MyExpenseAppTheme {
                ReceiptImage("zoom-test", Modifier.padding(16.dp).size(160.dp), contentDescription = "Test receipt photo", allowZoom = true, originalFile = { file }, loadFile = { file })
            } }
            compose.waitUntil(5_000) { compose.onAllNodes(hasContentDescription("Test receipt photo")).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithContentDescription("Test receipt photo").performClick()
            compose.onNodeWithContentDescription("Zoom in photo").performClick()
            compose.onNodeWithText("2.0×").assertExists()
            compose.onNodeWithText("Original").performClick()
            compose.onNodeWithText("Straightened").assertExists()
            compose.onNodeWithText("Straightened").performClick()
            compose.onNodeWithContentDescription("Close photo").performClick()
            compose.onNodeWithContentDescription("Test receipt photo").assertExists()
            check(originalBytes.contentEquals(file.readBytes())) { "Viewing a photo modified its source image." }
        } finally {
            file.delete()
        }
    }

    @Test
    fun historyOpensDetailsAndReturnsToTheList() = runBlocking<Unit> {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val userId = -android.os.SystemClock.uptimeMillis()
        val record = SavedReceipt(
            id = LocalReceipts.newId(), userId = userId, merchant = "FOO CAFE",
            purchaseDate = 1795046400000L, timeKnown = true, savedAt = System.currentTimeMillis(),
            total = "10.00", currency = "MYR", tax = null, category = "Food & Dining",
            wallet = "Main Wallet", codes = listOf("RCP-123"), pages = emptyList(),
            items = listOf(ReceiptLineItem("Milk", "2", "10.00", "5.00")),
            sourceUrl = "https://example.com/receipt/123"
        )
        val saved = LocalReceipts.save(context, record, emptyList())
        try {
            val duplicate = LocalReceipts.save(context, record.copy(id = LocalReceipts.newId()), emptyList())
            check(duplicate.id == saved.id) { "The same electronic receipt was archived twice." }
            compose.setContent { MyExpenseAppTheme { ReceiptHistoryDialog(listOf(saved), onClose = {}) } }
            compose.onNodeWithText("FOO CAFE").performClick()
            compose.onNodeWithText("Receipt details").assertExists()
            compose.onNodeWithText("2 × Milk").assertExists()
            compose.onNodeWithContentDescription("Total paid · 10.00").assertExists()
            compose.onNodeWithText("Re-read receipt photo").assertDoesNotExist()
            compose.onNodeWithContentDescription("Back to history").performClick()
            compose.onNodeWithText("Scan history").assertExists()
            compose.onNodeWithText("FOO CAFE").assertExists()
        } finally {
            File(File(File(context.noBackupFilesDir, "receipts"), userId.toString()), saved.id).deleteRecursively()
        }
    }


    @Test
    fun swipingHistoryDeletesOnlyThatReceiptAndItsPhotos() = runBlocking<Unit> {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val userId = -android.os.SystemClock.uptimeMillis()
        val photo = newReceiptPhoto(context)
        val bitmap = Bitmap.createBitmap(80, 120, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.WHITE)
        photo.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        bitmap.recycle()
        val record = SavedReceipt(
            id = LocalReceipts.newId(), userId = userId, merchant = "FOO CAFE",
            purchaseDate = 1795046400000L, timeKnown = true, savedAt = System.currentTimeMillis(),
            total = "10.00", currency = "MYR", tax = null, category = "Food & Dining",
            wallet = "Main Wallet", codes = listOf("TEST-DELETE"), pages = emptyList(),
            reviewed = true, transactionId = 123,
            items = listOf(ReceiptLineItem("Milk", "2", "10.00", "5.00"))
        )
        val first = LocalReceipts.save(context, record, listOf(photo))
        val second = LocalReceipts.save(context, record.copy(
            id = LocalReceipts.newId(), merchant = "SECOND SHOP", sourceUrl = "https://example.com/receipt/keep"
        ), emptyList())
        val storedPhoto = LocalReceipts.photo(context, first, first.pages.single())
        try {
            var deletedId: String? = null
            compose.setContent { MyExpenseAppTheme {
                ReceiptHistoryDialog(listOf(first, second), onClose = {}, onDeleted = { deletedId = it })
            } }
            compose.onNodeWithText("FOO CAFE").performClick()
            compose.onNodeWithText("Re-read receipt photo").assertDoesNotExist()
            compose.onNodeWithContentDescription("Back to history").performClick()
            compose.onNodeWithTag("receipt-history-" + first.id).performTouchInput { swipeLeft() }
            compose.waitUntil(5_000) { deletedId == first.id }
            compose.onNodeWithText("FOO CAFE").assertDoesNotExist()
            compose.onNodeWithText("SECOND SHOP").assertExists()
            check(!storedPhoto.exists()) { "Deleted receipt photo was retained." }
            val remaining = LocalReceipts.list(context, userId)
            check(remaining.map { it.id } == listOf(second.id)) { "Deletion affected a different receipt." }
            check(remaining.single().transactionId == 123L)
        } finally {
            photo.delete()
            LocalReceipts.delete(context, first)
            LocalReceipts.delete(context, second)
        }
    }

    @Test
    fun extractsReceiptTextFromAMerchantWebPage() {
        val ready = CountDownLatch(1)
        var extracted = ""
        compose.setContent {
            AndroidView(factory = { context ->
                WebView(context).apply {
                    settings.javaScriptEnabled = true
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView, url: String?) {
                            view.readReceiptText { extracted = it; ready.countDown() }
                        }
                    }
                    loadDataWithBaseURL(
                        "https://receipt.example/",
                        "<html><body><h1>FOO CAFE</h1><p>Date: 19/11/2026</p><table><tr><td>2 Milk</td><td>10.00</td></tr><tr><td>TOTAL RM</td><td>10.00</td></tr></table></body></html>",
                        "text/html", "UTF-8", null
                    )
                }
            }, onRelease = { it.destroy() })
        }
        check(ready.await(10, TimeUnit.SECONDS)) { "Merchant page text was not available." }
        val parsed = ReceiptParser.parse(listOf(extracted))
        check(parsed.merchant == "FOO CAFE") { "Unexpected merchant " + parsed.merchant }
        check(parsed.total == "10.00") { "Unexpected total " + parsed.total }
        check(parsed.items.single().name == "Milk") { "Unexpected items " + parsed.items }
    }



    @Test
    fun reviewKeepsGoodsFeesTimeAndCurrencySeparate() {
        val parsed = ReceiptParser.parse(listOf(
            "Kmart Australia Ltd\nDate: 08/04/2025 ll:l8\n1. RM Limited Edition Chihuahua RM 1997.00\n2. Melissa Mitchell, Ltd, Ed. RM 19.95\n3. Reese's Peanut Butter Cups 3 RM 3.95\nDelivery fee RM 5.00\nPlatform fee RM 2.00\nSubtotal RM 2020.90\nTOTAL RM 2027.90"
        ))
        compose.setContent {
            MyExpenseAppTheme {
                var draft by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(ReceiptDraft.from(parsed, "", emptyList())) }
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)) {
                    ReceiptReviewForm(draft, { draft = it }, emptyList(), null, {}, emptyList(), null, {}, -1, 0.0, false, false, {}, {})
                }
            }
        }
        compose.onNodeWithText("11:18 AM").assertExists()
        compose.onNodeWithText("Items (3)").assertExists()
        compose.onNodeWithContentDescription("Edit item 4").assertDoesNotExist()
        compose.onNodeWithText("RM 1997.00").assertDoesNotExist()
        compose.onNodeWithText("1997.00").assertExists()
        compose.onNodeWithText("Fees").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("+ Delivery fee").assertExists()
        compose.onNodeWithText("+ Platform fee").assertExists()
        compose.onNodeWithText("− Discount").assertDoesNotExist()
        compose.onNodeWithContentDescription("Edit item 1").performScrollTo().performClick()
        compose.onNode(hasSetTextAction() and hasContentDescription("Line total")).assertDoesNotExist()
        compose.onNodeWithTag("receipt-line-total", useUnmergedTree = true).assertTextEquals("1997.00")
        compose.onNode(hasSetTextAction() and hasContentDescription("Unit price")).assertExists()
        compose.onNodeWithText("Line total (RM)").assertDoesNotExist()
    }

    @Test
    fun quantityAndUnitPriceRecalculateTheLineTotal() {
        var draft = ReceiptDraft(items = listOf(
            ReceiptLineItem("Ipsum", "2", "10.00"),
            ReceiptLineItem("Dolor sit amet", "1", "25.00")
        )).withItemTotalFallback()
        compose.setContent {
            MyExpenseAppTheme {
                var state by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(draft) }
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)) {
                    ReceiptReviewForm(state, { state = it; draft = it }, emptyList(), null, {}, emptyList(),
                        null, {}, -1, 0.0, false, false, {}, {})
                }
            }
        }
        compose.onNodeWithContentDescription("Edit item 1").performScrollTo().performClick()
        val qty = compose.onNode(hasSetTextAction() and hasContentDescription("Qty"))
        val unitPrice = compose.onNode(hasSetTextAction() and hasContentDescription("Unit price"))
        val lineTotal = compose.onNodeWithTag("receipt-line-total", useUnmergedTree = true)
        qty.performScrollTo().performTextReplacement("")
        qty.performTextReplacement("1")
        qty.performTextReplacement("12")
        compose.runOnIdle { org.junit.Assert.assertEquals("60.00", draft.items.first().amount) }
        qty.performTextReplacement("5")
        unitPrice.performScrollTo().performTextReplacement("20")
        compose.runOnIdle {
            org.junit.Assert.assertEquals("100.00", draft.items.first().amount)
            org.junit.Assert.assertEquals("125.00", draft.total)
        }
        lineTotal.assertTextEquals("100.00")
        compose.onNode(hasSetTextAction() and hasContentDescription("Line total")).assertDoesNotExist()
    }

    @Test
    fun addsEditsAndRemovesMissedTaxFromTheTotals() {
        var draft = ReceiptDraft(
            items = listOf(ReceiptLineItem("Meal", "1", "100.00"))
        ).withItemTotalFallback()
        compose.setContent {
            MyExpenseAppTheme {
                var state by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(draft) }
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)) {
                    ReceiptReviewForm(state, { state = it; draft = it }, emptyList(), null, {}, emptyList(), null, {}, -1, 0.0, false, false, {}, {})
                }
            }
        }

        compose.onNodeWithText("Add adjustment").performScrollTo().performClick()
        compose.onNodeWithText("Tax / SST").performClick()
        compose.onNode(hasSetTextAction() and hasContentDescription("Value")).performTextReplacement("6")
        compose.onNode(hasText("Amount") and hasClickAction() and hasAnyAncestor(isDialog())).performClick()
        compose.onNode(hasText("Add") and hasClickAction() and hasAnyAncestor(isDialog())).performClick()
        compose.runOnIdle { org.junit.Assert.assertEquals("106.00", draft.total) }

        val taxField = compose.onNode(hasSetTextAction() and hasContentDescription("+ Tax / SST"))
        taxField.performScrollTo().performTextReplacement("")
        taxField.performTextReplacement("8")
        compose.runOnIdle { org.junit.Assert.assertEquals("108.00", draft.total) }
        compose.onNodeWithContentDescription("Remove adjustment").performScrollTo().performClick()
        compose.runOnIdle {
            org.junit.Assert.assertEquals("100.00", draft.total)
            org.junit.Assert.assertEquals("", draft.tax)
        }
    }

    @Test
    fun wrappedInvoiceItemCanBeEditedWithoutAddingDeliveryToGoods() {
        val parsed = ReceiptParser.parse(listOf(
            "INVOICE\nDate: 2026-11-18\nPayment Status RM 249.00\nOrder Items:\nCrystal Lama (Qty:\n1) RM 199.00\nDelivery Fee RM 50.00\nTotal Amount RM 249.00"
        ))
        var draft = ReceiptDraft.from(parsed, "", emptyList())
        compose.setContent {
            MyExpenseAppTheme {
                var state by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(draft) }
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)) {
                    ReceiptReviewForm(state, { state = it; draft = it }, emptyList(), null, {}, emptyList(), null, {}, -1, 0.0, false, false, {}, {})
                }
            }
        }
        compose.onNodeWithText("Items (1)").assertExists()
        compose.onNodeWithText("Crystal Lama").assertIsDisplayed()
        compose.onNodeWithContentDescription("Edit item 1").performClick()
        val itemField = compose.onNode(hasSetTextAction() and hasContentDescription("Item"))
        val priceField = compose.onNode(hasSetTextAction() and hasContentDescription("Unit price"))
        val priceLabel = compose.onNodeWithText("Unit price", useUnmergedTree = true)
        val lineTotal = compose.onNodeWithTag("receipt-line-total", useUnmergedTree = true)
        itemField.performScrollTo()
        val nameBounds = itemField.fetchSemanticsNode().boundsInRoot
        val priceBounds = priceField.fetchSemanticsNode().boundsInRoot
        val totalBounds = lineTotal.fetchSemanticsNode().boundsInRoot
        val labelBounds = priceLabel.fetchSemanticsNode().boundsInRoot
        org.junit.Assert.assertEquals(nameBounds.left, priceBounds.left, 1f)
        org.junit.Assert.assertEquals(nameBounds.right, priceBounds.right, 1f)
        org.junit.Assert.assertTrue(totalBounds.left > labelBounds.left)
        org.junit.Assert.assertEquals(labelBounds.center.y, totalBounds.center.y, 1f)
        org.junit.Assert.assertEquals(priceBounds.right, totalBounds.right, 1f)
        val deleteBounds = compose.onNodeWithContentDescription("Remove item").fetchSemanticsNode().boundsInRoot
        org.junit.Assert.assertTrue(deleteBounds.top < nameBounds.top)
        compose.onNode(hasSetTextAction() and hasContentDescription("No.")).performScrollTo().performTextReplacement("A0955E")
        compose.runOnIdle {
            org.junit.Assert.assertEquals("A0955E", draft.items.single().itemCode)
            org.junit.Assert.assertEquals("249.00", draft.total)
        }
        compose.onNode(hasSetTextAction() and hasContentDescription("Qty")).performScrollTo().performTextReplacement("2")
        compose.runOnIdle {
            org.junit.Assert.assertEquals("398.00", draft.subtotal)
            org.junit.Assert.assertEquals("50.00", draft.charges.single().amount)
            org.junit.Assert.assertEquals("448.00", draft.total)
            org.junit.Assert.assertEquals(1, draft.items.size)
        }
        compose.onNodeWithText("+ Delivery Fee").performScrollTo().assertIsDisplayed()
        compose.onNode(hasText("Amount") and hasClickAction()).performScrollTo().performClick()
        compose.runOnIdle {
            org.junit.Assert.assertEquals(com.example.myexpenseapp.data.entity.ReceiptAdjustmentUnit.PERCENT, draft.charges.single().unit)
            org.junit.Assert.assertEquals("597.00", draft.total)
        }
        compose.onNode(hasText("%") and hasClickAction()).performClick()
        compose.runOnIdle { org.junit.Assert.assertEquals("448.00", draft.total) }
    }

    @Test
    fun reviewsAllSixRecoveredItemsFromTheSuppliedPhoto() {
        val fileName = InstrumentationRegistry.getArguments().getString("blackHidePhoto")
        org.junit.Assume.assumeTrue(fileName != null && fileName == File(fileName).name)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val source = File(context.cacheDir, checkNotNull(fileName))
        val photo = newReceiptPhoto(context)
        try {
            source.copyTo(photo, overwrite = true)
            compose.setContent {
                MyExpenseAppTheme { ReceiptScannerScreen(initialPages = listOf(ReceiptScanPage(photo))) }
            }
            compose.onNodeWithText("Recognize receipt").assertIsDisplayed().performClick()
            compose.waitUntil(30_000) {
                compose.onAllNodes(hasText("Review receipt")).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText("Items (6)").performScrollTo().assertIsDisplayed()
            for (name in listOf("STRIPLOIN 300G", "EYE FILLET 270G", "RIB EYE 350G", "CHEDDAR MASH", "RED WINE")) {
                compose.onNode(hasText(name, ignoreCase = true)).assertExists()
            }
            compose.onNodeWithContentDescription("Edit item 5").performScrollTo().performClick()
            compose.onNode(hasSetTextAction() and hasText("2")).assertExists()
            compose.onNodeWithText("7:22 PM").assertExists()
        } finally {
            photo.delete()
        }
    }

    @Test
    fun selectsDateAndTimeWhenReceiptOcrMissesThem() {
        var draft = ReceiptDraft(merchant = "SHOP")
        compose.setContent {
            MyExpenseAppTheme {
                var state by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(draft) }
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)) {
                    ReceiptReviewForm(state, { state = it; draft = it }, emptyList(), null, {}, emptyList(), null, {}, -1, 0.0, false, false, {}, {})
                }
            }
        }

        compose.onNodeWithText("Select date").assertIsDisplayed()
        compose.onNodeWithText("Select time").assertIsDisplayed()
        compose.onNodeWithContentDescription("Edit time").performClick()
        compose.onNodeWithText("Cancel").performClick()
        compose.runOnIdle { org.junit.Assert.assertEquals("", draft.time) }

        val chosenDate=java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"))
        compose.onNodeWithContentDescription("Edit date").performClick()
        compose.onNodeWithTag("dialog-date-confirm").performClick()
        compose.onNodeWithText(chosenDate).assertIsDisplayed()

        compose.onNodeWithContentDescription("Edit time").performClick()
        compose.onAllNodes(hasSetTextAction() and hasAnyAncestor(hasTestTag("dialog-time-input")))[0].performTextReplacement("1")
        compose.onAllNodes(hasSetTextAction() and hasAnyAncestor(hasTestTag("dialog-time-input")))[1].performTextReplacement("05")
        compose.onNodeWithText("PM").performClick()
        compose.onNodeWithTag("dialog-time-confirm").performClick()
        compose.onNodeWithText("1:05 PM").assertIsDisplayed()
        compose.runOnIdle {
            org.junit.Assert.assertEquals(chosenDate, draft.date)
            org.junit.Assert.assertEquals("1:05 PM", draft.time)
        }

        compose.onNodeWithContentDescription("Clear time").performClick()
        compose.runOnIdle { org.junit.Assert.assertEquals("", draft.time) }
        compose.onNodeWithContentDescription("Edit time").performScrollTo()
        compose.onNodeWithText("Select time").assertIsDisplayed()
    }

    @Test
    fun showsDetectedDatesAndSixCompactItems() {
        val parsed = ReceiptParser.parse(listOf(
            "BLACK HIDE\nQUEEN'S WHARF\nDate: 25/03/25 Time: 07:22 PM\n" +
                "1 ENTREE PLATTER 39.0\n1 STRIPLOIN 300G 78.0\n1 EYE FILLET 270G 85.0\n" +
                "1 RIB EYE 350G 96.0\n2 CHEDDAR MASH 21.0\n1 RED WINE 15.0\nSubtotal 334.0\nTOTAL 334.0"
        ))
        compose.setContent {
            MyExpenseAppTheme {
                var draft by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(ReceiptDraft.from(parsed, "", emptyList())) }
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)) {
                    ReceiptReviewForm(draft, { draft = it }, emptyList(), null, {}, emptyList(), null, {}, -1, 0.0, false, false, {}, {})
                }
            }
        }
        compose.onNode(hasSetTextAction() and hasText("25/03/2025")).assertDoesNotExist()
        compose.onNode(hasSetTextAction() and hasText("7:22 PM")).assertDoesNotExist()
        compose.onNodeWithText("7:22 PM").assertExists()
        compose.onNodeWithText("Items (6)").assertExists()
        compose.onNode(hasSetTextAction() and hasText("RED WINE")).assertDoesNotExist()
        compose.onNodeWithText("RED WINE").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Edit item 6").performClick()
        compose.onNode(hasSetTextAction() and hasText("RED WINE")).assertExists()
        compose.onNodeWithContentDescription("Edit date").performScrollTo().performClick()
        compose.onNodeWithText("Choose date").assertIsDisplayed()
        compose.onNodeWithTag("dialog-date-confirm").performClick()
        compose.onNodeWithText("25/03/2025").assertExists()
    }


}
