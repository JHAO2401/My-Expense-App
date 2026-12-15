package com.example.myexpenseapp.ui.screens

import com.example.myexpenseapp.ui.components.mooOnBackground

import com.example.myexpenseapp.ui.components.rememberAppFeedback
import com.example.myexpenseapp.ui.components.rememberFeedbackMessage
import com.example.myexpenseapp.ui.components.FeedbackTone
import com.example.myexpenseapp.ui.components.FeedbackEffect

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.DeleteOutline
import com.example.myexpenseapp.ui.components.AppAlertDialog as AlertDialog
import com.example.myexpenseapp.ui.components.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import com.example.myexpenseapp.ui.components.IconButton
import androidx.compose.material3.MaterialTheme
import com.example.myexpenseapp.ui.components.OutlinedButton
import com.example.myexpenseapp.ui.components.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.example.myexpenseapp.ui.components.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import kotlin.random.Random
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.entity.AppUser
import com.example.myexpenseapp.data.entity.Wallet
import com.example.myexpenseapp.data.entity.canDeleteCard
import com.example.myexpenseapp.data.entity.walletNameExists
import com.example.myexpenseapp.ui.components.MooOnActionLabel
import androidx.compose.ui.semantics.contentDescription
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.preferences.tr
import com.example.myexpenseapp.data.repository.ExpenseRepository
import com.example.myexpenseapp.ui.components.RemoteContent
import com.example.myexpenseapp.ui.components.RemoteLoadEffect
import com.example.myexpenseapp.ui.components.rememberRemoteContentState
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Identify the wallet card action to open. */
enum class WalletCardAction { ADD, SETTINGS }

/** Add wallets and edit wallet card settings. */
@Composable
fun WalletCardsScreen(
    user: AppUser,
    initialAction: WalletCardAction = WalletCardAction.SETTINGS,
    initialWalletId: Long? = null,
    onBack: () -> Unit
) {
    WalletCardsScreen(user.id,initialAction,initialWalletId,onBack)
}

/** Add wallets and edit wallet card settings. */
@Composable
internal fun WalletCardsScreen(
    userId: Long,
    initialAction: WalletCardAction=WalletCardAction.SETTINGS,
    initialWalletId: Long?=null,
    onBack: ()->Unit
) {
    val context = LocalContext.current
    val repo = remember(context) { ExpenseRepository.getInstance(context) }
    val scope = rememberCoroutineScope()
    val appFeedback = rememberAppFeedback()
    var wallets by remember(userId) { mutableStateOf(emptyList<Wallet>()) }
    var savingsTotal by remember(userId) { mutableStateOf(0.0) }
    var selectedId by rememberSaveable(userId) { mutableStateOf(initialWalletId) }
    var adding by rememberSaveable(userId) { mutableStateOf(initialAction == WalletCardAction.ADD) }
    var createdCardId by rememberSaveable(userId) { mutableStateOf<Long?>(null) }
    var pendingPhoto by rememberSaveable(userId) { mutableStateOf<String?>(null) }
    var pendingMime by rememberSaveable(userId) { mutableStateOf<String?>(null) }
    var photoTargetId by rememberSaveable(userId) { mutableStateOf<Long?>(null) }
    var syncingPhoto by remember { mutableStateOf(false) }
    var mediaError by rememberFeedbackMessage(FeedbackTone.ERROR)
    val loadState = rememberRemoteContentState(userId)

    RemoteLoadEffect(loadState) {
        loadState.load(
            fetch = {
                withContext(Dispatchers.IO) {
                    coroutineScope {
                        val cards = async { repo.getWalletsByUser(userId) }
                        val savings = async { repo.getSavingsGoalsByUser(userId).sumOf { it.currentAmount } }
                        cards.await() to savings.await()
                    }
                }
            },
            publish = { (cards, savings) -> wallets = cards; savingsTotal = savings }
        )
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val mime = context.contentResolver.getType(uri)
            val targetId = photoTargetId
            if (targetId == null) {
                pendingPhoto = uri.toString()
                pendingMime = mime
            } else {
                scope.launch {
                    syncingPhoto = true
                    mediaError = null
                    try {
                        withContext(Dispatchers.IO) { AppSettings.saveWalletCardMedia(context, targetId, uri, mime) }
                        appFeedback.success(tr("Card image updated", "卡片图片已更新"))
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        mediaError = tr("Could not sync the card photo. Please retry.", "卡片图片未能同步，请重试。")
                    } finally {
                        syncingPhoto = false
                    }
                }
            }
        }
    }

    RemoteContent(loadState, onBack = onBack) {
        WalletCardsContent(
            userId = userId, wallets = wallets, selectedWalletId = selectedId,
            savingsTotal = savingsTotal, adding = adding, syncingPhoto = syncingPhoto,
            photoSelected = pendingPhoto != null, mediaError = mediaError, onBack = onBack,
            onWalletSelected = { wallet ->
                selectedId = wallet.id
                AppSettings.setSelectedWallet(context, userId, wallet.id, wallet.name, wallet.color)
            },
            onAddCard = { adding = true; createdCardId = null; pendingPhoto = null; pendingMime = null },
            onPickPhoto = { id ->
                photoTargetId = if (adding) createdCardId else id
                photoPicker.launch(arrayOf("image/*", "video/*"))
            },
            onRemovePhoto = { id ->
                val targetId = if (adding) createdCardId else id
                if (targetId == null) {
                    pendingPhoto = null
                    pendingMime = null
                } else withContext(Dispatchers.IO) { AppSettings.clearWalletCardImage(context, targetId) }
            },
            onSave = { edited ->
                val saved = if (adding) {
                    val id = withContext(Dispatchers.IO) {
                        createdCardId ?: repo.insertWallet(edited).also { createdCardId = it }
                    }
                    val card = edited.copy(id = id)
                    withContext(Dispatchers.IO) {
                        repo.updateWallet(card)
                        pendingPhoto?.let { AppSettings.saveWalletCardMedia(context, id, Uri.parse(it), pendingMime) }
                    }
                    card
                } else {
                    withContext(Dispatchers.IO) { repo.updateWallet(edited) }
                    edited
                }
                selectedId = saved.id
                AppSettings.setSelectedWallet(context, userId, saved.id, saved.name, saved.color)
                if (adding) onBack()
                else wallets = withContext(Dispatchers.IO) { repo.getWalletsByUser(userId) }
            },
            onDelete = { wallet ->
                val deleted = withContext(Dispatchers.IO) { repo.deleteWallet(wallet.id, userId) }
                wallets = withContext(Dispatchers.IO) { repo.getWalletsByUser(userId) }
                check(deleted) {
                    tr(
                        "The card could not be deleted. Its balance must be zero; keep another card for existing records.",
                        "卡片未能删除。余额必须为零；已有收支记录时，需保留另一张卡片接收记录。"
                    )
                }
                selectedId = wallets.firstOrNull { it.isDefault }?.id ?: wallets.firstOrNull()?.id
            }
        )
    }
}

private data class CardDraft(
    val name: String, val color: String, val includeSavings: Boolean,
    val isDefault: Boolean, val openingBalance: String = ""
) {
    /** Apply the edited card settings to this wallet. */
    fun applyTo(wallet: Wallet) = wallet.copy(
        name = name, color = color, includeSavingsInBalance = includeSavings, isDefault = isDefault
    )
}

private val cardDraftsSaver = listSaver<Map<Long, CardDraft>, Any>(
    save = { drafts ->
        drafts.flatMap { (id, draft) ->
            listOf(id, draft.name, draft.color, draft.includeSavings, draft.isDefault, draft.openingBalance)
        }
    },
    restore = { values ->
        values.chunked(6).associate { row ->
            row[0] as Long to CardDraft(row[1] as String, row[2] as String, row[3] as Boolean, row[4] as Boolean, row[5] as String)
        }
    }
)

/** Display wallet cards and their editing controls. */
@Composable
internal fun WalletCardsContent(
    userId: Long,
    wallets: List<Wallet>,
    selectedWalletId: Long?,
    savingsTotal: Double,
    adding: Boolean,
    onWalletSelected: (Wallet) -> Unit,
    onAddCard: () -> Unit,
    onBack: () -> Unit,
    onSave: suspend (Wallet) -> Unit,
    onDelete: suspend (Wallet) -> Unit,
    onPickPhoto: (Long?) -> Unit = {},
    onRemovePhoto: suspend (Long?) -> Unit = {},
    syncingPhoto: Boolean = false,
    photoSelected: Boolean = false,
    mediaError: String? = null
) {
    var drafts by rememberSaveable(userId, stateSaver = cardDraftsSaver) {
        mutableStateOf(emptyMap<Long, CardDraft>())
    }
    val newCardGoldChip = rememberSaveable(userId, adding) { Random.nextBoolean() }
    var pendingDeleteId by rememberSaveable(userId) { mutableStateOf<Long?>(null) }
    var working by remember { mutableStateOf(false) }
    var error by rememberFeedbackMessage(FeedbackTone.ERROR)
    var savedMessage by rememberFeedbackMessage(FeedbackTone.SUCCESS)
    val scope = rememberCoroutineScope()
    val appFeedback = rememberAppFeedback()
    FeedbackEffect(mediaError)
    val busy = working || syncingPhoto
    val active = if (adding) Wallet(userId = userId, name = "", currency = AppSettings.currentCurrency.code, isDefault = wallets.isEmpty())
        else wallets.firstOrNull { it.id == selectedWalletId }
            ?: wallets.firstOrNull { it.isDefault } ?: wallets.firstOrNull()
    val draftId = active?.id ?: 0L
    val draft = drafts[draftId] ?: active?.let {
        CardDraft(it.name, it.color, it.includeSavingsInBalance, it.isDefault)
    }
    val duplicateName=draft!=null && walletNameExists(wallets,userId,draft.name,if(adding)null else active?.id)
    val duplicateNameMessage=tr("A card with this name already exists. Choose another name.","这个卡片名称已存在，请换一个名称。")
    fun updateDraft(value: CardDraft) {
        drafts = drafts + (draftId to value)
        error = null
        savedMessage = null
    }
    fun runAction(action: suspend () -> Unit) {
        if (busy) return
        scope.launch {
            working = true
            error = null
            savedMessage = null
            try { action() }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (exception: Exception) {
                error = exception.message ?: tr("Could not update this card. Please retry.", "卡片更新失败，请重试。")
            } finally { working = false }
        }
    }
    val deleteAllowed = !adding && active?.canDeleteCard(savingsTotal) == true && !busy

    Column(
        Modifier.fillMaxSize().mooOnBackground().statusBarsPadding()
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BackButton(onClick = onBack)
            Text(
                tr(if (adding) "Add card" else "Edit card", if (adding) "添加卡片" else "编辑卡片"),
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f).padding(start = 12.dp)
            )
            if (!adding && active != null) {
                val deleteDescription=tr("Delete card","删除卡片")
                OutlinedButton(onClick={
                    error=null
                    pendingDeleteId=active.id
                },enabled=deleteAllowed,
                    modifier=Modifier.heightIn(min=44.dp).testTag("delete-card").semantics {contentDescription=deleteDescription},
                    colors=ButtonDefaults.outlinedButtonColors(
                        containerColor=MaterialTheme.colorScheme.errorContainer,
                        contentColor=MaterialTheme.colorScheme.onErrorContainer),
                    border=BorderStroke(1.dp,MaterialTheme.colorScheme.error)) {
                    Icon(Icons.Outlined.DeleteOutline,null,Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    MooOnActionLabel(tr("Delete","删除"))
                }
            }
        }
        LazyColumn(
            Modifier.fillMaxSize().testTag("card-settings-list"),
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (active != null && draft != null) {
                item(key = "card-preview", contentType = "preview") {
                    val previewCards = if (adding) listOf(
                        draft.applyTo(active).copy(
                            name = draft.name.ifBlank { tr("New card", "新卡片") },
                            balance = AppSettings.convertToBaseCurrency(draft.openingBalance.toDoubleOrNull() ?: 0.0)
                        )
                    ) else wallets.map { wallet ->
                        // The star identifies the saved default; checkbox changes take effect on Save.
                        (drafts[wallet.id]?.applyTo(wallet) ?: wallet).copy(isDefault = wallet.isDefault)
                    }
                    WalletCardCarousel(
                        userId = userId, wallets = previewCards, selectedWalletId = active.id,
                        totalMoney = active.balance, savingsTotal = savingsTotal, totalSpent = 0.0,
                        onWalletSelected = { preview ->
                            wallets.firstOrNull { it.id == preview.id }?.let(onWalletSelected)
                        },
                        onAddExpense = {}, onCardSettings = {}, balanceOnly = true,
                        matchHomeSize = true, modifier = Modifier.padding(horizontal = 4.dp),
                        chipGoldOverride = if (adding) newCardGoldChip else null,
                        onAddCard = if (!adding && !busy) onAddCard else null
                    )
                    if (!adding && !active.canDeleteCard(savingsTotal)) {
                        Text(
                            if(active.balance==0.0 && active.includeSavingsInBalance && savingsTotal!=0.0)
                                tr("Turn off Include savings in total and save before deleting this card.","请先关闭「总额包含储蓄目标」并保存，再删除此卡片。")
                            else tr("The card balance must be zero before deleting.", "卡片余额必须为零才可删除。"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 10.dp, start = 4.dp)
                        )
                    }
                }
                item(key = "card-editor", contentType = "editor") {
                    Surface(
                        shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedTextField(
                                value = draft.name, onValueChange = { updateDraft(draft.copy(name = it)) },
                                label = { Text(tr("Card name", "卡片名称")) }, singleLine = true,
                                isError=duplicateName,
                                supportingText=if(duplicateName)({Text(duplicateNameMessage,Modifier.testTag("card-name-error"))}) else null,
                                enabled = !busy, modifier = Modifier.fillMaxWidth().testTag("card-name")
                            )
                            CardDesignPicker(draft.color,!busy,{ updateDraft(draft.copy(color=it)) })
                            CardImageControls(!busy,
                                onPick={onPickPhoto(if(adding)null else active.id)},
                                onRemove={runAction {
                                    onRemovePhoto(if(adding)null else active.id)
                                    appFeedback.success(tr("Image removed","图片已移除"))
                                }},galleryTag="card-gallery",syncing=syncingPhoto)
                            if (adding && photoSelected) {
                                Text(tr("Photo selected", "已选择图片"), style = MaterialTheme.typography.bodySmall)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = draft.includeSavings, onCheckedChange = { updateDraft(draft.copy(includeSavings = it)) }, enabled = !busy)
                                Text(tr("Include savings in total", "总额包含储蓄目标"), style = MaterialTheme.typography.bodyMedium)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = draft.isDefault, enabled = !busy,
                                    onCheckedChange = { updateDraft(draft.copy(isDefault = it)) },
                                    modifier = Modifier.testTag("default-card-toggle")
                                )
                                Text(tr("Default card", "默认卡片"), style = MaterialTheme.typography.bodyMedium)
                            }
                            if (adding) {
                                OutlinedTextField(
                                    value = draft.openingBalance,
                                    onValueChange = { updateDraft(draft.copy(openingBalance = it.filter { c -> c.isDigit() || c == '.' })) },
                                    label = { Text(tr("Opening balance", "初始余额") + " (${AppSettings.currentCurrency.code})") },
                                    singleLine = true, enabled = !busy,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.fillMaxWidth().testTag("card-opening-balance")
                                )
                            }
                            
                            Button(
                                onClick = {
                                    runAction {
                                        require(draft.name.isNotBlank()) { tr("Enter a card name.", "请输入卡片名称。") }
                                        require(!walletNameExists(wallets,userId,draft.name,if(adding)null else active.id)) {duplicateNameMessage}
                                        val opening = if (draft.openingBalance.isBlank()) 0.0 else draft.openingBalance.toDoubleOrNull()
                                        require(!adding || (opening != null && opening.isFinite() && opening >= 0.0)) {
                                            tr("Enter a valid opening balance.", "请输入有效的初始余额。")
                                        }
                                        val edited = draft.applyTo(active).copy(name = draft.name.trim())
                                        onSave(if (adding) edited.copy(balance = AppSettings.convertToBaseCurrency(opening ?: 0.0)) else edited)
                                        drafts = drafts - draftId
                                        savedMessage = if (adding) tr("Card added", "卡片已添加") else tr("Card saved", "卡片已保存")
                                    }
                                },
                                enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("save-card"),
                                shape = RoundedCornerShape(14.dp)
                            ) { Text(tr(if (busy) "Saving…" else "Save card", if (busy) "保存中…" else "保存卡片")) }
                        }
                    }
                }
            } else {
                item(key = "no-cards", contentType = "empty") {
                    Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text(tr("No cards yet", "还没有卡片"), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                        EmptyWalletCard(onAddCard)
                        
                    }
                }
            }
        }
    }
    val pendingCard = wallets.firstOrNull { it.id == pendingDeleteId }
    if (pendingCard != null) {
        AlertDialog(
            onDismissRequest = { if (!busy) pendingDeleteId = null },
            title = { Text(tr("Delete card?", "删除卡片？")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr(
                        "Delete ${pendingCard.name}? Existing records will be kept in another card.",
                        "删除「${pendingCard.name}」？已有收支记录将保留在另一张卡片中。"
                    ))
                    
                }
            },
            confirmButton = {
                com.example.myexpenseapp.ui.components.Button(colors=androidx.compose.material3.ButtonDefaults.buttonColors(containerColor=MaterialTheme.colorScheme.error,contentColor=MaterialTheme.colorScheme.onError),
                    onClick = {
                        runAction {
                            check(pendingCard.canDeleteCard(savingsTotal)) { tr("The card still has a balance.", "卡片仍有余额，不能删除。") }
                            onDelete(pendingCard)
                            drafts = drafts - pendingCard.id
                            pendingDeleteId = null
                            appFeedback.success(tr("Card deleted", "卡片已删除"))
                        }
                    },
                    enabled = !busy && pendingCard.canDeleteCard(savingsTotal),
                    modifier = Modifier.testTag("confirm-delete-card")
                ) { Text(tr("Delete card", "删除卡片"), color = MaterialTheme.colorScheme.onError) }
            },
            dismissButton = {
                com.example.myexpenseapp.ui.components.OutlinedButton(onClick = { pendingDeleteId = null }, enabled = !busy) { Text(tr("Cancel", "取消")) }
            }
        )
    }
}

/** Show the card used when no wallets exist. */
@Composable
internal fun EmptyWalletCard(onAddCard: () -> Unit, modifier: Modifier = Modifier) {
    CreateActionButton(tr("Add your first card", "添加第一张卡片"), onAddCard,
        modifier.heightIn(min = 160.dp), tag = "empty-wallet-card", fillWidth = true, icon = ExpenseIcon.Wallet)
}

/** Store a built-in wallet card design. */
internal data class CardDesign(val nameEn: String, val nameZh: String, val color: String)
internal val cardDesigns = listOf(
    CardDesign("Remove design", "移除设计", NO_WALLET_CARD_DESIGN_COLOR),
    CardDesign("Graphite", "石墨", "#3D4248"),
    CardDesign("Ocean", "海洋", "#168AAD"),
    CardDesign("Sunset", "晚霞", "#B63D52"),
    CardDesign("Evergreen", "青森", "#2E9D72"),
    CardDesign("Gold", "香槟金", "#A97832"),
    CardDesign("Silver", "银灰", "#68778D"),
    CardDesign("Rose", "玫瑰粉", "#B56992")
)

@Preview(name = "Edit cards", widthDp = 360, heightDp = 820, showBackground = true)
@Composable
private fun WalletCardsPreview() {
    MyExpenseAppTheme(darkTheme = true) {
        WalletCardsContent(
            userId = 0,
            wallets = listOf(
                Wallet(11, 0, "Main Wallet", balance = 500.0, isDefault = true),
                Wallet(12, 0, "Travel", color = "#168AAD")
            ),
            selectedWalletId = 12, savingsTotal = 0.0, adding = false,
            onWalletSelected = {}, onAddCard = {}, onBack = {}, onSave = {}, onDelete = {}
        )
    }
}
