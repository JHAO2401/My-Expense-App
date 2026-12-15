package com.example.myexpenseapp.ui.screens

import android.app.Activity
import android.content.IntentSender
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** Define how the receipt document scanner opens. */
internal fun interface ReceiptDocumentScanner {
    /** Create the intent for opening the document scanner. */
    suspend fun createIntent(activity: Activity): IntentSender
}

/** Open the Google document scanner for receipt capture. */
internal class PlayServicesReceiptDocumentScanner : ReceiptDocumentScanner {
    private val scanner = GmsDocumentScanning.getClient(receiptAutoScanOptions())
    /** Create the intent for opening the document scanner. */
    override suspend fun createIntent(activity: Activity): IntentSender = scanner.getStartScanIntent(activity).awaitResult()
}

/** Uses the document scanner's full-resolution JPEGs and its automatic document capture UI. */
internal fun receiptAutoScanOptions(): GmsDocumentScannerOptions =
    GmsDocumentScannerOptions.Builder()
        .setGalleryImportAllowed(true)
        .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG)
        .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
        .build()

/** Already enhanced by the scanner: copy losslessly, without re-cropping, whitening or OCR rendering. */
internal suspend fun importAutoScannedReceipts(context: Context, uris: List<Uri>): List<ReceiptScanPage> {
    require(uris.isNotEmpty())
    val imported = mutableListOf<ReceiptScanPage>()
    var complete = false
    try {
        for (uri in uris) {
            currentCoroutineContext().ensureActive()
            imported.add(importReceiptPhoto(context, uri, prepare = false))
        }
        complete = true
        return imported
    } finally {
        if (!complete) imported.forEach { it.deleteTemporaryFiles() }
    }
}
