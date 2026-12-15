package com.example.myexpenseapp.ui.screens

import com.example.myexpenseapp.ui.components.mooOnBackground

import com.example.myexpenseapp.ui.components.rememberAppFeedback
import com.example.myexpenseapp.ui.components.rememberFeedbackMessage
import com.example.myexpenseapp.ui.components.FeedbackTone
import com.example.myexpenseapp.ui.components.FeedbackEffect

import android.Manifest
import android.app.Activity
import androidx.activity.result.IntentSenderRequest
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.History
import com.example.myexpenseapp.ui.components.AppAlertDialog as AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import com.example.myexpenseapp.ui.components.FilterChip
import androidx.compose.material3.Icon
import com.example.myexpenseapp.ui.components.IconButton
import androidx.compose.material3.MaterialTheme
import com.example.myexpenseapp.ui.components.OutlinedButton
import com.example.myexpenseapp.ui.components.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.example.myexpenseapp.ui.components.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.myexpenseapp.data.entity.AppUser
import com.example.myexpenseapp.data.entity.Category
import com.example.myexpenseapp.data.entity.CategoryType
import com.example.myexpenseapp.data.entity.LocalReceipts
import com.example.myexpenseapp.data.entity.SavedReceipt
import com.example.myexpenseapp.data.entity.ReceiptParser
import com.example.myexpenseapp.data.entity.ReceiptAdjustmentUnit
import com.example.myexpenseapp.data.entity.receiptMoney
import java.math.BigDecimal
import com.example.myexpenseapp.data.entity.receiptWebLink
import com.example.myexpenseapp.data.entity.Transaction
import com.example.myexpenseapp.data.entity.Wallet
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.preferences.tr
import com.example.myexpenseapp.data.repository.ExpenseRepository
import java.io.File
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private enum class ReceiptScanMode { PHOTO, QR, BARCODE, CODE }

private data class ReceiptRereadProposal(val source: ReceiptDraft, val updated: ReceiptDraft)

private val scanArchiveSaver = Saver<SavedReceipt?, String>(
    save = { receipt -> receipt?.let { Json.encodeToString(it) } },
    restore = { Json.decodeFromString<SavedReceipt>(it) }
)

private val receiptDraftSaver = Saver<ReceiptDraft, String>(
    save = { Json.encodeToString(it) },
    restore = { Json { ignoreUnknownKeys = true }.decodeFromString<ReceiptDraft>(it) }
)
private val savedSuggestionSaver = Saver<ReceiptDraft?, String>(
    save = { suggestion -> suggestion?.let { Json.encodeToString(it) } },
    restore = { Json { ignoreUnknownKeys = true }.decodeFromString<ReceiptDraft>(it) }
)

/** Scan, review, and save receipt details. */
@Composable
internal fun ReceiptScannerScreen(
    user: AppUser? = null,
    onClose: () -> Unit = {},
    onScanCaptured: (String, Double) -> Unit = { _, _ -> },
    onExpenseSaved: () -> Unit = {},
    modifier: Modifier = Modifier,
    startWithCode: Boolean = false,
    documentScanner: ReceiptDocumentScanner? = null,
    initialPages: List<ReceiptScanPage> = emptyList(),
    splitCaptureOnly: Boolean = false,
    onReceiptForSplit: ((SplitReceiptSource) -> Unit)? = null,
    onSplitSaved: (Long?) -> Unit = { onExpenseSaved() },
    initialDraft: ReceiptDraft? = null
) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val repo = remember(context) { ExpenseRepository.getInstance(context) }
    val scope = rememberCoroutineScope()
    val appFeedback = rememberAppFeedback()
    val pageSaver = remember(context) {
        listSaver<List<ReceiptScanPage>, String>(
            save = { current -> current.map { it.file.name + "|" + it.originalFile?.name.orEmpty() } },
            restore = { names ->
                fun cached(name: String): File? = File(context.cacheDir, name).takeIf { name == it.name && name.startsWith("receipt-scan-") && it.isFile }
                names.mapNotNull { entry ->
                    val names = entry.split("|", limit = 2)
                    cached(names[0])?.let { ReceiptScanPage(it, names.getOrNull(1)?.let(::cached)) }
                }
            }
        )
    }
    var splitSource by rememberSaveable(stateSaver = splitReceiptSourceSaver) { mutableStateOf<SplitReceiptSource?>(null) }
    var pages by rememberSaveable(stateSaver = pageSaver) { mutableStateOf(initialPages) }
    var draft by rememberSaveable(stateSaver = receiptDraftSaver) { mutableStateOf(initialDraft ?: ReceiptDraft()) }
    var lastSuggestion by rememberSaveable(stateSaver = savedSuggestionSaver) { mutableStateOf<ReceiptDraft?>(null) }
    var splitTimestampAttempted by rememberSaveable { mutableStateOf(false) }
    var reviewing by rememberSaveable { mutableStateOf(initialDraft != null) }
    var scanArchive by rememberSaveable(stateSaver = scanArchiveSaver) { mutableStateOf<SavedReceipt?>(null) }
    var finished by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var documentScanning by rememberSaveable { mutableStateOf(false) }
    var initialScanRequested by rememberSaveable { mutableStateOf(false) }
    var returnToCode by rememberSaveable { mutableStateOf(startWithCode) }
    var saving by remember { mutableStateOf(false) }
    var scanMode by rememberSaveable { mutableStateOf(if (startWithCode) ReceiptScanMode.CODE else ReceiptScanMode.PHOTO) }
    val scanningCode = scanMode != ReceiptScanMode.PHOTO
    var requestedCode by remember { mutableStateOf<String?>(null) }
    var scannedFriendEmail by rememberSaveable { mutableStateOf<String?>(null) }
    var matches by remember { mutableStateOf<List<SavedReceipt>?>(null) }
    var codeError by remember { mutableStateOf(false) }
    var codeAttempt by remember { mutableStateOf(0) }
    var viewedReceipt by remember { mutableStateOf<SavedReceipt?>(null) }
    var historyOpen by remember { mutableStateOf(false) }
    var savedReceipts by remember { mutableStateOf<List<SavedReceipt>?>(null) }
    var electronicUrl by rememberSaveable { mutableStateOf<String?>(null) }
    var savingsTotal by remember { mutableStateOf(0.0) }
    var feedback by rememberFeedbackMessage(FeedbackTone.ERROR)
    
    var rereading by remember { mutableStateOf(false) }
    var rereadProposal by remember { mutableStateOf<ReceiptRereadProposal?>(null) }
    var permission by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var wallets by remember { mutableStateOf(emptyList<Wallet>()) }
    var categories by remember { mutableStateOf(emptyList<Category>()) }
    var walletId by rememberSaveable { mutableStateOf<Long?>(null) }
    var categoryId by rememberSaveable { mutableStateOf<Long?>(null) }
    var selectedWalletManually by rememberSaveable { mutableStateOf(false) }
    var selectedCategoryManually by rememberSaveable { mutableStateOf(false) }
    var optionsLoaded by remember { mutableStateOf(false) }
    var optionsFailed by remember { mutableStateOf(false) }
    var optionsAttempt by remember { mutableStateOf(0) }

    val locked = busy || saving || finished || documentScanning
    DisposableEffect(Unit) {
        onDispose {
            finished = true
            if (activity?.isChangingConfigurations != true) pages.forEach { it.deleteTemporaryFiles() }
        }
    }
    BackHandler {
        if (documentScanning) onClose()
        else if (!locked) {
            when {
                reviewing -> reviewing = false
                scanningCode && (!startWithCode || pages.isNotEmpty()) -> scanMode = ReceiptScanMode.PHOTO
                else -> onClose()
            }
            feedback = null
        }
    }

    val permissionRequest = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        permission = it
        if (!it) feedback = tr("Allow camera access to scan, or import a photo.", "请允许相机权限扫描，也可从相册导入照片。")
    }
    LaunchedEffect(Unit) {
        if (pages.isEmpty() && draft.sourceUrl == null) reviewing = false
    }
    LaunchedEffect(scanningCode, permission) {
        if (scanningCode && !permission) permissionRequest.launch(Manifest.permission.CAMERA)
    }

    LaunchedEffect(user?.id, optionsAttempt, reviewing) {
        val userId = user?.id ?: return@LaunchedEffect
        if (!reviewing || optionsLoaded) return@LaunchedEffect
        try {
            val options = withContext(Dispatchers.IO) {
                Triple(
                    repo.getWalletsByUser(userId),
                    repo.getCategories(userId, CategoryType.EXPENSE.name),
                    repo.getSavingsGoalsByUser(userId).sumOf { it.currentAmount }
                )
            }
            wallets = options.first
            categories = options.second
            savingsTotal = options.third
            optionsLoaded = true
            optionsFailed = false
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            optionsFailed = true
        }
    }
    LaunchedEffect(wallets, draft.walletHint, selectedWalletManually) {
        if (selectedWalletManually) return@LaunchedEffect
        walletId = draft.walletHint?.let { hint ->
            wallets.firstOrNull { it.name.contains(hint, ignoreCase = true) }
        }?.id ?: wallets.firstOrNull { it.isDefault }?.id ?: wallets.firstOrNull()?.id
    }
    LaunchedEffect(categories, draft.category, selectedCategoryManually) {
        if (selectedCategoryManually) return@LaunchedEffect
        val hint = draft.category
        categoryId = categories.firstOrNull { it.name.equals(hint, ignoreCase = true) }?.id
            ?: categories.firstOrNull { hint == "Groceries" && it.name.equals("Food & Dining", ignoreCase = true) }?.id
    }
    LaunchedEffect(requestedCode, codeAttempt, user?.id) {
        val code = requestedCode ?: return@LaunchedEffect
        val target = resolveScannedCode(code)
        if (target is ScannedCodeTarget.Friend) {
            scannedFriendEmail = target.email
            requestedCode = null
            return@LaunchedEffect
        }
        draft = draft.copy(codes = (draft.codes + code).distinct())
        try {
            val found = user?.id?.let { id -> LocalReceipts.list(context, id).filter { code in it.codes } }.orEmpty()
            val link = receiptWebLink(code)
            when {
                found.isNotEmpty() -> {
                    viewedReceipt = found.first()
                    requestedCode = null
                }
                link != null -> {
                    electronicUrl = link
                    requestedCode = null
                }
                else -> matches = emptyList()
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            codeError = true
        }
    }

    LaunchedEffect(historyOpen, user?.id) {
        if (historyOpen) savedReceipts = user?.id?.let { LocalReceipts.list(context, it) }.orEmpty()
    }

    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        if (uris.isNotEmpty() && !busy) {
            val readCodes = scanningCode
            busy = true
            feedback = null
            scope.launch {
                val imported = mutableListOf<ReceiptScanPage>()
                try {
                    var failed = false
                    for (uri in uris) {
                        try {
                            val page = importReceiptPhoto(context, uri, prepare = !readCodes)
                            if (readCodes) imported += page else pages = pages + page
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            failed = true
                        }
                    }
                    if (readCodes) {
                        val codes = readReceiptCodes(imported)
                        if (codes.isEmpty()) {
                            feedback = tr("No readable code found. Choose a clear close-up of the QR code or barcode.", "图片中未读到条码，请选择清晰的二维码或条码近照。")
                        } else {
                            draft = draft.copy(codes = receiptLookupCodes(draft.codes + codes))
                            codeError = false
                            matches = null
                            requestedCode = codes.first()
                        }
                    } else if (failed) {
                        feedback = tr("Some photos could not be added. Try those photos again.", "部分照片添加失败，请重新选择。")
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    Log.e("ReceiptScanner", "Could not read imported receipt code", failure)
                    feedback = tr("Could not read this image. Choose another photo and try again.", "无法读取图片，请换一张图片重试。")
                } finally {
                    imported.forEach { it.deleteTemporaryFiles() }
                    busy = false
                }
            }
        }
    }

    val defaultDocumentScanner = remember { PlayServicesReceiptDocumentScanner() }
    val activeDocumentScanner = documentScanner ?: defaultDocumentScanner
    val documentScanLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        documentScanning = false
        val uris = if (result.resultCode == Activity.RESULT_OK) {
            GmsDocumentScanningResult.fromActivityResultIntent(result.data)?.pages.orEmpty().map { it.imageUri }
        } else emptyList()
        if (uris.isNotEmpty() && !finished) {
            busy = true
            feedback = null
            scope.launch {
                var imported = emptyList<ReceiptScanPage>()
                try {
                    imported = importAutoScannedReceipts(context, uris)
                    pages = pages + imported
                    imported = emptyList()
                } catch (cancelled: CancellationException) { throw cancelled }
                catch (failure: Exception) {
                    Log.e("ReceiptScanner", "Could not import automatic scan", failure)
                    feedback = tr("Could not add the scan. Please try Auto scan again.", "未能添加扫描结果，请重新自动扫描。")
                } finally { imported.forEach { it.deleteTemporaryFiles() }; busy = false }
            }
        } else if (!finished && pages.isEmpty() && draft.sourceUrl == null) {
            if (returnToCode) scanMode = ReceiptScanMode.CODE else onClose()
        }
    }
    fun autoScan() {
        if (locked) return
        val host = activity ?: return
        returnToCode = scanningCode
        scanMode = ReceiptScanMode.PHOTO
        feedback = null
        documentScanning = true
        scope.launch {
            try {
                val sender = activeDocumentScanner.createIntent(host)
                ensureActive()
                if (!finished) documentScanLauncher.launch(IntentSenderRequest.Builder(sender).build())
            } catch (cancelled: CancellationException) { documentScanning = false; throw cancelled }
            catch (failure: Exception) {
                documentScanning = false
                if (returnToCode) scanMode = ReceiptScanMode.CODE
                Log.e("ReceiptScanner", "Could not start automatic scanner", failure)
                feedback = tr("Auto scan is unavailable right now. Retry or use QR / Barcode.", "自动扫描暂时不可用，请重试或使用二维码 / 条码入口。")
            }
        }
    }
    LaunchedEffect(Unit) {
        if (!initialScanRequested) {
            initialScanRequested = true
            if (!startWithCode && pages.isEmpty() && draft.sourceUrl == null && !documentScanning) autoScan()
        }
    }

    suspend fun reviewRecognizedText(
        texts: List<String>,
        codes: List<String>,
        merchantHints: List<String> = emptyList(),
        sourceUrl: String? = null,
        recoverPhotoItems: Boolean = false
    ) {
        val detected = ReceiptParser.parse(texts, merchantHints)
        val initial = ReceiptDraft.from(
            detected, texts.joinToString("\n\n"),
            receiptLookupCodes(draft.codes + codes + listOfNotNull(detected.receiptNumber)),
            sourceUrl
        )
        val suggestion = if (recoverPhotoItems && initial.needsItemReread()) {
            try {
                initial.rereadItemsWithOcr(pages, allowPartial = true) ?: initial
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                initial
            }
        } else initial
        draft = draft.updateSuggestions(lastSuggestion, suggestion)
        lastSuggestion = suggestion
        reviewing = true
        feedback = if (suggestion.total.isBlank() || detected.date == null) {
            tr("Review the unread fields before saving.", "请核对并补全未识别的字段。")
        } else null
        val userId = user?.id ?: return
        if (splitCaptureOnly) return
        try {
            scanArchive = LocalReceipts.save(
                context,
                draft.snapshot(userId, wallets.firstOrNull { it.id == walletId }, categories.firstOrNull { it.id == categoryId }),
                pages.map { it.file }, pages.originalPhotos()
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            Log.e("ReceiptScanner", "Could not archive receipt", failure)
            scanArchive = null
            feedback = tr("History could not be saved. Try Save expense after reviewing.", "历史保存失败，核对后可点击保存支出重试。")
        }
    }

    fun recognize() {
        if (pages.isEmpty() || locked) return
        busy = true
        feedback = null
        
        scope.launch {
            try {
                val results = recognizeReceiptPages(pages)
                reviewRecognizedText(
                    results.map { it.text }, results.flatMap { it.codes },
                    results.firstOrNull()?.merchantHints.orEmpty(),
                    recoverPhotoItems = true
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                reviewing = true
                feedback = tr("Could not read the photos. Fill in the details or retake a photo.", "未能读取照片，请补全信息或重拍。")
            } finally {
                busy = false
            }
        }
    }

    fun rereadItems() {
        if (pages.isEmpty() || locked) return
        val original = lastSuggestion ?: draft
        if (original.convertCurrency(draft.currency) == null) {
            appFeedback.error(tr("Exchange rate unavailable. Try again after rates refresh.", "汇率暂不可用，请等待汇率更新后重试。"))
            return
        }

        val scanPages = pages
        busy = true
        rereading = true
        
        scope.launch {
            try {
                val corrected = original.rereadItemsWithOcr(scanPages, allowPartial = true, manualReview = true)
                val proposed = corrected?.let {
                    draft.mergeRereadProposal(original, it, itemsWereRead = it.items.isNotEmpty())
                }
                if (corrected != null && proposed != null && proposed != draft) {
                    rereadProposal = ReceiptRereadProposal(corrected, proposed)
                    
                } else {
                    appFeedback.success(tr("Re-read completed. No new suggestions found.", "重新识别完成，未找到新的建议。"))
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                appFeedback.error(tr("Could not re-read the receipt photos.", "暂时无法重新识别收据照片。"))
            } finally {
                rereading = false
                busy = false
            }
        }
    }

    fun validatedTotal(): Double? {
        val amounts=draft.amountCheck()
        if(!amounts.matched) {
            feedback=receiptAmountMessage(checkNotNull(amounts.issue))
            return null
        }
        val total = amounts.total?.toDouble()
        if (total == null || !total.isFinite() || total <= 0.0) {
            feedback = tr("Enter a valid positive total amount.", "请输入大于 0 的有效总额。")
            return null
        }
        if (!AppSettings.hasExchangeRate(draft.currency)) {
            feedback = tr("Exchange rate unavailable for this currency.", "暂时无法获取该货币的汇率。")
            return null
        }
        return AppSettings.convertToBaseCurrency(total, draft.currency).takeIf { it.isFinite() && it > 0 }
    }

    fun save() {
        if (locked || (pages.isEmpty() && draft.sourceUrl == null)) return
        val myr = validatedTotal() ?: return
        val date = ReceiptParser.parseDate(draft.date)
        val time = if (draft.time.isBlank()) LocalTime.MIDNIGHT else ReceiptParser.parseTime(draft.time)
        if (date == null || time == null) {
            feedback = tr("Check the receipt date and time.", "请核对小票日期和时间。")
            return
        }
        if (draft.charges.any { fee ->
                fee.name.isBlank() || receiptMoney(fee.amount)?.let { amount ->
                    fee.unit == ReceiptAdjustmentUnit.PERCENT && (amount < BigDecimal.ZERO || amount > BigDecimal(100))
                } != false
            }) {
            feedback = tr("Check the detected fees and their units.", "请核对附加费用的金额和单位。")
            return
        }
        val adjustments = listOf(draft.tax to draft.taxUnit, draft.discount to draft.discountUnit)
        if (adjustments.any { (value, unit) ->
            value.isNotBlank() && (receiptMoney(value)?.let {
                it.signum() < 0 || (unit == ReceiptAdjustmentUnit.PERCENT && it > BigDecimal(100))
            } != false)
        }) {
            feedback = tr("Check the tax and discount values. Percentages must be between 0 and 100.", "请核对税费和折扣，百分比须为 0 到 100。")
            return
        }
        if (draft.items.any {
            ReceiptParser.cleanItemName(it.name).isBlank() || receiptMoney(it.quantity)?.signum() != 1 ||
                receiptMoney(it.amount)?.signum()?.let { sign -> sign >= 0 } != true
        }) {
            feedback = tr("Complete the item names, quantities and amounts.", "请补全商品名称、数量和金额。")
            return
        }
        val userId = user?.id
        val wallet = wallets.firstOrNull { it.id == walletId }
        if (userId == null || wallet == null) {
            feedback = tr("Sign in and choose a wallet before saving.", "请登录并选择钱包后保存。")
            return
        }
        scanArchive?.takeIf { it.transactionId != null }?.let {
            viewedReceipt = it
            feedback = tr("This receipt has already been recorded.", "这张小票已经记账。")
            return
        }
        val receipt = draft.snapshot(userId, wallet, categories.firstOrNull { it.id == categoryId }, scanArchive, reviewed = true)
        saving = true
        feedback = null
        scope.launch {
            try {
                val saved = if (scanArchive == null) LocalReceipts.save(context, receipt, pages.map { it.file }, pages.originalPhotos())
                    else LocalReceipts.update(context, receipt)
                scanArchive = saved
                val reference = "local-receipt:" + saved.id
                val transactionId = withContext(Dispatchers.IO) {
                    repo.findReceiptTransaction(userId, reference)?.id ?: repo.insertTransaction(
                        Transaction(
                            walletId = wallet.id, categoryId = categoryId, userId = userId, amount = myr,
                            date = receipt.purchaseDate, note = receipt.merchant.ifBlank { tr("Receipt expense", "小票支出") },
                            receiptImageUri = reference
                        )
                    )
                }
                LocalReceipts.linkTransaction(context, saved, transactionId)
                pages.forEach { it.deleteTemporaryFiles() }
                pages = emptyList()
                scanArchive = null
                finished = true
                appFeedback.success(tr("Receipt expense saved", "收据支出已保存"))
                onExpenseSaved()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                Log.e("ReceiptScanner", "Could not complete receipt expense", failure)
                feedback = tr("Could not confirm the save. Retry to check the existing record and finish.", "未能确认保存结果，请重试以核对已有记录并完成保存。")
            } finally {
                saving = false
            }
        }
    }

    fun startSplit() {
        if (locked) return
        splitTimestampAttempted = true
        draft.splitTimestampError()?.let { feedback = it; return }
        val total = validatedTotal() ?: return
        if (user == null) { onScanCaptured(draft.merchant.trim(), total); return }
        if (scanArchive?.transactionId != null) {
            appFeedback.error(tr("This receipt has already been recorded.", "这张小票已经记账。"))
            return
        }
        saving = true
        scope.launch {
            try {
                val source = copySplitReceipt(context, draft, pages, scanArchive)
                if (onReceiptForSplit != null) onReceiptForSplit(source) else splitSource = source
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { appFeedback.error(tr("Could not open this receipt for splitting.", "无法打开这张收据进行分账，请重试。")) }
            finally { saving = false }
        }
    }

    val activeSplitSource = splitSource
    if (activeSplitSource != null && user != null) {
        SplitBillScreen(user = user, initialReceipt = activeSplitSource, backToReceipt = true,
            onBack = { splitSource = null },
            onReceiptChanged = { draft = it },
            onSaved = { groupId ->
                scanArchive = null
                finished = true
                onSplitSaved(groupId)
            })
        return
    }

    fun selectReviewWallet(wallet: Wallet) {
        walletId=wallet.id
        selectedWalletManually=true
        user?.id?.let {id->AppSettings.setSelectedWallet(context,id,wallet.id,wallet.name,wallet.color)}
    }
    Surface(modifier = modifier.fillMaxSize().mooOnBackground(), color = androidx.compose.ui.graphics.Color.Transparent) {
        Column(
            modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose, enabled = !locked || documentScanning) {
                    Icon(Icons.Outlined.Close, contentDescription = tr("Close", "关闭"))
                }
                Text(
                    text = when {
                        reviewing -> tr("Review receipt", "核对小票")
                        scanningCode -> tr("Scan QR / Barcode", "扫描二维码 / 条码")
                        else -> tr("Scan receipt", "扫描小票")
                    },
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLarge
                )
                if (!reviewing && !splitCaptureOnly) {
                    IconButton(onClick = {
                        savedReceipts = null
                        historyOpen = true
                    }, enabled = !locked) {
                        Icon(Icons.Outlined.History, contentDescription = tr("Receipt history", "小票历史"))
                    }
                }

            }

            if (!reviewing) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        ReceiptScanMode.PHOTO to tr("Receipt", "小票"),
                        ReceiptScanMode.CODE to tr("QR / Barcode", "二维码 / 条码")
                    ).forEach { (mode, label) ->
                        FilterChip(
                            selected = scanMode == mode,
                            onClick = {
                                if (mode == ReceiptScanMode.PHOTO && pages.isEmpty() && draft.sourceUrl == null) autoScan()
                                else { scanMode = mode; feedback = null }
                            },
                            label = { Text(label) },
                            enabled = !locked,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Text(
                    if (scanningCode) tr("Scan a receipt QR / barcode or a MyExpense friend QR.", "可扫描小票二维码 / 条码，也可扫描 MyExpense 好友二维码。")
                    else tr("Auto scan crops and enhances your receipts. Use QR / Barcode for live code scanning.", "自动扫描会裁正并美化小票；实时扫码请用二维码 / 条码入口。"),
                    style = MaterialTheme.typography.bodySmall
                )
                Surface(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(16.dp)
                ) {
                    val processing = documentScanning || busy
                    Box {
                        if (scanningCode) {
                            ReceiptCodeCamera(
                                active = !locked && !historyOpen && requestedCode == null && viewedReceipt == null && electronicUrl == null && scannedFriendEmail == null,
                                permission = permission,
                                onRequestPermission = {
                                    if (!processing) permissionRequest.launch(Manifest.permission.CAMERA)
                                },
                                onCode = { code ->
                                    if (requestedCode == null) {
                                        codeError = false; matches = null; requestedCode = code
                                    }
                                },
                                onError = { feedback = tr("Code camera unavailable. Import a code image instead.", "扫码相机暂不可用，请导入条码图片。") },
                                modifier = if (processing) Modifier.clearAndSetSemantics {} else Modifier
                            )
                        } else if (!processing) {
                            if (pages.isNotEmpty()) {
                                val page = pages.last()
                                ReceiptImage(fileKey = page.file.name, loadFile = { page.file }, modifier = Modifier.fillMaxSize(),
                                    contentDescription = tr("Scanned receipt preview", "扫描收据预览"), maxEdge = 2400,
                                    allowZoom = true, originalFile = page.originalLoader())
                            } else {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text(tr("Use Auto scan for photos or QR / Barcode to find a receipt.", "用自动扫描拍照，或通过二维码 / 条码查找小票。"), Modifier.padding(24.dp))
                                }
                            }
                        }
                        if (processing) {
                            Column(
                                Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                CircularProgressIndicator()
                                Text(
                                    if (documentScanning) tr("Opening Auto scan…", "正在打开自动扫描…")
                                    else tr("Processing receipt…", "正在处理小票…"),
                                    Modifier.padding(16.dp)
                                )
                            }
                        }
                    }
                }
                if (scanningCode) {
                    OutlinedButton(
                        onClick = { gallery.launch("image/*") },
                        enabled = !locked,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(tr(" Scan code from image", " 从图片读取条码"))
                    }
                } else {
                    if (pages.isNotEmpty()) {
                        Text(tr("${pages.size} photos", "已拍摄 ${pages.size} 张"), style = MaterialTheme.typography.labelLarge)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(pages, key = { it.file.name }) { page ->
                                Box(Modifier.size(76.dp)) {
                                    ReceiptImage(loadFile = { page.file }, fileKey = page.file.name, modifier = Modifier.fillMaxSize(), maxEdge = 240, contentDescription = tr("Compare receipt photo", "对比收据照片"), allowZoom = true, originalFile = page.originalLoader())
                                    Surface(Modifier.align(Alignment.BottomCenter), color = MaterialTheme.colorScheme.surface) {
                                        Text(tr("View photo", "查看照片"), Modifier.padding(horizontal = 6.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall)
                                    }
                                    IconButton(
                                        onClick = {
                                            page.deleteTemporaryFiles()
                                            pages = pages - page
                                        },
                                        enabled = !locked,
                                        modifier = Modifier.align(Alignment.TopEnd).size(40.dp)
                                    ) {
                                        Surface(shape = RoundedCornerShape(10.dp)) {
                                            Icon(Icons.Outlined.Close, contentDescription = tr("Remove photo", "移除照片"), modifier = Modifier.padding(3.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                    ReceiptScanActions(pages.isNotEmpty(), !locked, ::autoScan, ::recognize)
                }
                
            } else {
                ReceiptReviewLayout(user?.id ?: 0,wallets,walletId,::selectReviewWallet,locked,splitCaptureOnly,
                    modifier=Modifier.weight(1f).fillMaxWidth()) {
                    if (pages.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(pages, key = { it.file.name }) { page ->
                                ReceiptImage(loadFile = { page.file }, fileKey = page.file.name, modifier = Modifier.size(120.dp), maxEdge = 480, allowZoom = true, originalFile = page.originalLoader())
                            }
                        }
                        ReceiptReviewPhotoAction(enabled = !locked, onClick = { reviewing = false; feedback = null; autoScan() })
                        OutlinedButton(
                            onClick = ::rereadItems,
                            enabled = !locked,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            if (rereading) {
                                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Text(tr("Re-read receipt", "重新识别收据"), Modifier.padding(start = 8.dp))
                        }
                        
                    }
                    ReceiptReviewForm(
                        draft = draft,
                        onChange = { draft = draft.withEdits(it) },
                        categories = categories,
                        selectedCategoryId = categoryId,
                        onCategory = { categoryId = it; selectedCategoryManually = true },
                        wallets = wallets,
                        selectedWalletId = walletId,
                        onWallet = ::selectReviewWallet,
                        userId = user?.id ?: 0,
                        savingsTotal = savingsTotal,
                        locked = locked,
                        saving = saving,
                        onSave = ::save,
                        onSplit = ::startSplit,
                        splitOnly = splitCaptureOnly, showPaymentCard = false, showTimestampErrors = splitTimestampAttempted
                    )
                    if (optionsFailed) {
                        TextButton(onClick = { optionsFailed = false; optionsAttempt++ }) {
                            Text(tr("Retry loading wallets and categories", "重试加载钱包和分类"))
                        }
                    }
                    
                }
            }
        }
    }
    rereadProposal?.let { proposal ->
        val suggestion = proposal.updated
        AlertDialog(
            onDismissRequest = { rereadProposal = null },
            title = { Text(tr("Re-read suggestions", "重新识别建议")) },
            text = {
                Column(
                    Modifier.heightIn(max = 350.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (suggestion.items != draft.items) {
                        Text(
                            tr("These rows will replace the current items.", "这些明细将替换当前商品行。"),
                            style = MaterialTheme.typography.bodySmall
                        )
                        suggestion.items.forEach { item ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                val code = item.itemCode?.let { " [$it]" }.orEmpty()
                                Text(item.quantity + " × " + item.name + code, Modifier.weight(1f))
                                Text(item.amount)
                            }
                        }
                    }
                    if (suggestion.merchant != draft.merchant) Text(tr("Merchant", "商户") + " · " + suggestion.merchant)
                    if (suggestion.date != draft.date) Text(tr("Date", "日期") + " · " + suggestion.date)
                    if (suggestion.time != draft.time) Text(tr("Time", "时间") + " · " + suggestion.time)
                    if (suggestion.subtotal != draft.subtotal) Text(tr("Items subtotal", "商品小计") + " · " + suggestion.subtotal)
                    if (suggestion.tax != draft.tax) {
                        val unit = if (suggestion.taxUnit == ReceiptAdjustmentUnit.PERCENT) "%" else ""
                        Text(tr("Tax / SST", "税费 / SST") + " · " + suggestion.tax + unit)
                    }
                    if (suggestion.discount != draft.discount) {
                        val unit = if (suggestion.discountUnit == ReceiptAdjustmentUnit.PERCENT) "%" else ""
                        Text(tr("Discount", "折扣") + " · " + suggestion.discount + unit)
                    }
                    if (suggestion.charges != draft.charges) {
                        suggestion.charges.forEach { charge ->
                            val unit = if (charge.unit == ReceiptAdjustmentUnit.PERCENT) "%" else ""
                            Text(charge.name + " · " + charge.amount + unit)
                        }
                    }
                    if (suggestion.total != draft.total) Text(tr("Total paid", "支付总额") + " · " + suggestion.total)
                    FeedbackEffect(if (suggestion.needsItemReread()) tr("The item amounts differ from the subtotal. Check the printed prices.", "商品金额与小计不一致，请核对原价。") else null)
                }
            },
            confirmButton = {
                com.example.myexpenseapp.ui.components.Button(onClick = {
                    draft = suggestion
                    lastSuggestion = proposal.source
                    rereadProposal = null
                    appFeedback.success(tr("Suggestions applied. Review the receipt before saving.", "建议已填入，请核对收据后保存。"))
                }) { Text(tr("Apply suggestions", "填入建议")) }
            },
            dismissButton = {
                com.example.myexpenseapp.ui.components.OutlinedButton(onClick = { rereadProposal = null }) { Text(tr("Cancel", "取消")) }
            }
        )
    }
    scannedFriendEmail?.let { email ->
        ScannedFriendResultDialog(email, user, onClose = { scannedFriendEmail = null })
    }
    val code = requestedCode?.takeIf { resolveScannedCode(it) is ScannedCodeTarget.Receipt }
    if (code != null && viewedReceipt == null && electronicUrl == null) {
        ReceiptIdentifierDialog(
            code = code, loading = matches == null && !codeError, error = codeError,
            onScanPhoto = { requestedCode = null; autoScan() },
            onRetry = { codeError = false; matches = null; codeAttempt++ },
            onClose = { requestedCode = null }
        )
    }
    electronicUrl?.let { url ->
        ReceiptWebsiteDialog(
            url = url,
            onClose = { electronicUrl = null },
            onUse = { text, loadedUrl, image ->
                electronicUrl = null
                busy = true
                scope.launch {
                    try {
                        pages.forEach { it.deleteTemporaryFiles() }
                        pages = listOfNotNull(image)
                        lastSuggestion = null
                        val parsedText = if (ReceiptParser.parse(listOf(text)).total == null && image != null) {
                            val images = recognizeReceiptPages(listOf(image))
                            images.map { it.text } + text
                        } else listOf(text)
                        reviewRecognizedText(parsedText, listOf(url, loadedUrl), sourceUrl = loadedUrl)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (failure: Exception) {
                        Log.e("ReceiptScanner", "Could not import merchant receipt", failure)
                        feedback = tr("Could not read the merchant receipt. Retry when its details are visible.", "未能读取商家小票，请在明细显示后重试。")
                    } finally {
                        busy = false
                    }
                }
            }
        )
    }

    if (historyOpen && viewedReceipt == null) {
        ReceiptHistoryDialog(
            receipts = savedReceipts, onClose = { historyOpen = false },
            onDeleted = { id -> savedReceipts = savedReceipts?.filterNot { it.id == id } }
        )
    }
    viewedReceipt?.let { receipt -> SavedReceiptDialog(receipt = receipt, onClose = { viewedReceipt = null }) }
}

/** Show an editable receipt detail. */
@Composable
internal fun ReceiptField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    example: String? = null,
    decimal: Boolean = false,
    enabled: Boolean = true
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = modifier.fillMaxWidth(),
        label = { Text(label) },
        placeholder = example?.let { { Text(it) } },
        singleLine = true,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Text)
    )
}

