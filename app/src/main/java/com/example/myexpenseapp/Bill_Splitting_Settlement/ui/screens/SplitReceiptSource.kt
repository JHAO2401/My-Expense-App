package com.example.myexpenseapp.ui.screens

import android.content.Context
import androidx.compose.runtime.saveable.Saver
import com.example.myexpenseapp.data.entity.SavedReceipt
import com.example.myexpenseapp.data.entity.splitBillJson
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

/** Keep the receipt photos used by a split. */
@Serializable
internal data class SplitReceiptSource(
    val draft: ReceiptDraft,
    val photos: List<String> = emptyList(),
    val originals: List<String?> = emptyList(),
    val archive: SavedReceipt? = null
)

internal val splitReceiptSourceSaver = Saver<SplitReceiptSource?, String>(
    save = { value -> value?.let { splitBillJson.encodeToString(it) } },
    restore = { splitBillJson.decodeFromString<SplitReceiptSource>(it) }
)

/** The split flow owns these copies; returning to the receipt must keep the scanner's originals. */
internal suspend fun copySplitReceipt(
    context: Context, draft: ReceiptDraft, pages: List<ReceiptScanPage>, archive: SavedReceipt?
): SplitReceiptSource = withContext(Dispatchers.IO) {
    draft.splitTimestampError()?.let { throw IllegalArgumentException(it) }
    require(draft.amountCheck().matched) {draft.amountCheck().issue?.message.orEmpty()}
    val copied = mutableListOf<File>()
    fun copy(source: File): String = File.createTempFile("split-receipt-", ".jpg", context.cacheDir).let { target ->
        copied += target
        source.copyTo(target, overwrite = true)
        target.absolutePath
    }
    try {
        SplitReceiptSource(draft, pages.map { copy(it.file) }, pages.map { it.originalFile?.let(::copy) }, archive)
    } catch (error: Exception) { copied.forEach(File::delete); throw error }
}

/** Remove temporary copies of the receipt photos. */
internal fun SplitReceiptSource.deleteCopies() {
    (photos + originals.filterNotNull()).distinct().forEach { path ->
        File(path).takeIf { it.name.startsWith("split-receipt-") }?.delete()
    }
}
