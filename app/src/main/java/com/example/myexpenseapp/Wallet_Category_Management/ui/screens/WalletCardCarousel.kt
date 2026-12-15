package com.example.myexpenseapp.ui.screens

import android.content.res.Configuration
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.myexpenseapp.data.entity.Wallet
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.preferences.tr
import com.example.myexpenseapp.ui.components.WalletCardMedia
import com.example.myexpenseapp.ui.theme.MyExpenseAppTheme
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.random.Random

internal const val NO_WALLET_CARD_DESIGN_COLOR = "#302E37"

/** Show and switch between the user's wallet cards. */
@Composable
internal fun WalletCardCarousel(
    userId: Long,
    wallets: List<Wallet>,
    selectedWalletId: Long?,
    totalMoney: Double,
    savingsTotal: Double,
    totalSpent: Double,
    onWalletSelected: (Wallet) -> Unit,
    onAddExpense: () -> Unit,
    onCardSettings: (Wallet) -> Unit,
    modifier: Modifier = Modifier,
    balanceOnly: Boolean = false,
    matchHomeSize: Boolean = false,
    chipGoldOverride: Boolean? = null,
    onAddCard: (() -> Unit)? = null
) {
    var confirmingAdd by remember { mutableStateOf(false) }
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    var showTotalMoney by rememberSaveable(userId) { mutableStateOf(true) }
    var hideMoney by rememberSaveable(userId) { mutableStateOf(false) }
    var visibleWalletId by rememberSaveable(userId) { mutableStateOf(selectedWalletId) }
    var lastRequestedWalletId by rememberSaveable(userId) { mutableStateOf(selectedWalletId) }
    val latestOnSelected by rememberUpdatedState(onWalletSelected)
    val publishedWalletId = remember(userId) { arrayOfNulls<Long>(1) }
    val requestedWallet = wallets.firstOrNull { it.id == selectedWalletId }
    val currentWallet = requestedWallet.takeIf { selectedWalletId != lastRequestedWalletId }
        ?: wallets.firstOrNull { it.id == visibleWalletId }
        ?: requestedWallet
        ?: wallets.firstOrNull { it.isDefault }
        ?: wallets.firstOrNull()
    val currentIndex = wallets.indexOf(currentWallet).coerceAtLeast(0)
    SideEffect {
        lastRequestedWalletId = selectedWalletId
        currentWallet?.let {
            visibleWalletId = it.id
            if (publishedWalletId[0] != it.id) {
                publishedWalletId[0] = it.id
                latestOnSelected(it)
            }
        }
    }

    BoxWithConstraints(modifier.fillMaxWidth(),contentAlignment=Alignment.Center) {
        val paymentCard = balanceOnly && !matchHomeSize
        val cardWidth = if(paymentCard)minOf(maxWidth,240.dp) else maxWidth
        val cardHeight = if(paymentCard)cardWidth / 1.586f else (cardWidth * .70f).coerceIn(216.dp,252.dp)+48.dp*(LocalDensity.current.fontScale-1f).coerceAtLeast(0f)
        val rearCards = (wallets.size - 1).coerceIn(0, 2)
        val stackStep = if(paymentCard)10.dp else 14.dp
        val cardWidthPx = with(LocalDensity.current) { cardWidth.toPx() }
        val velocityThreshold = with(LocalDensity.current) { 900.dp.toPx() }
        // Keep the card compositions alive when the front wallet changes.
        key(userId, wallets.map { it.id }) {
            val scope = rememberCoroutineScope()
            var dragOffset by remember { mutableFloatStateOf(0f) }
            var settling by remember { mutableStateOf(false) }
            val nextWallet = wallets.getOrNull(WalletCarouselPages.walletIndex(currentIndex + 1, wallets.size))

            suspend fun moveCard(velocity: Float = 0f, force: Boolean = false) {
                if (wallets.size < 2 || settling) return
                settling = true
                try {
                    val advance = force || abs(dragOffset) > cardWidthPx * .24f || abs(velocity) > velocityThreshold
                    val direction = if (dragOffset < -1f || (abs(dragOffset) <= 1f && velocity < 0f)) -1f else 1f
                    val target = if (advance) direction * cardWidthPx * 1.25f else 0f
                    Animatable(dragOffset).animateTo(target, tween(if (advance) 220 else 180)) {
                        dragOffset = value
                    }
                    if (advance) {
                        visibleWalletId = nextWallet?.id
                    }
                } finally {
                    dragOffset = 0f
                    settling = false
                }
            }

            val dragState = rememberDraggableState { distance ->
                if (!settling) dragOffset += distance
            }
            Box(
                Modifier.width(cardWidth).height(cardHeight + stackStep * rearCards)
                    .testTag("wallet-deck")
                    .semantics {
                        stateDescription = tr(
                            "Card ${currentIndex + 1} of ${wallets.size.coerceAtLeast(1)}",
                            "第 ${currentIndex + 1} 张，共 ${wallets.size.coerceAtLeast(1)} 张卡"
                        )
                        if (wallets.size > 1 && !settling) {
                            customActions = listOf(
                                CustomAccessibilityAction(tr("Next card", "下一张卡")) {
                                    scope.launch { moveCard(force = true) }
                                    true
                                }
                            )
                        }
                    }
            ) {
                for (depth in rearCards downTo 0) {
                    val wallet = wallets.getOrNull(WalletCarouselPages.walletIndex(currentIndex + depth, wallets.size))
                    val front = depth == 0
                    key(wallet?.id) {
                        val layer = Modifier.zIndex(-depth.toFloat())
                            .offset(y = stackStep * (rearCards - depth))
                            .graphicsLayer {
                                if (front) {
                                    translationX = dragOffset
                                    rotationZ = dragOffset / cardWidthPx * 9f
                                } else {
                                    val progress = (abs(dragOffset) / (cardWidthPx * .6f)).coerceIn(0f, 1f)
                                    val scale = 1f - (depth - progress) * .035f
                                    scaleX = scale
                                    scaleY = scale
                                    translationY = stackStep.toPx() * progress
                                    transformOrigin = TransformOrigin(.5f, 0f)
                                }
                            }
                        val interactions = if (front) {
                            layer.draggable(
                                state = dragState,
                                orientation = Orientation.Horizontal,
                                enabled = wallets.size > 1 && !settling,
                                onDragStopped = { velocity ->
                                    scope.launch { moveCard(velocity) }
                                }
                            )
                        } else layer.clearAndSetSemantics { }

                        WalletCarouselCard(
                            wallet = wallet,
                            cardWidth = cardWidth,
                            cardHeight = cardHeight,
                            chipGoldOverride = chipGoldOverride,
                            cachedWalletId = selectedWalletId,
                            userId = userId,
                            totalMoney = totalMoney,
                            savingsTotal = savingsTotal,
                            totalSpent = totalSpent,
                            showTotalMoney = balanceOnly || showTotalMoney,
                            balanceOnly = balanceOnly,
                            hideMoney = hideMoney,
                            isCurrentPage = front,
                            onToggleBalance = { if (!balanceOnly) showTotalMoney = !showTotalMoney },
                            onToggleVisibility = { hideMoney = !hideMoney },
                            onAddExpense = onAddExpense,
                            onCardSettings = { wallet?.let(onCardSettings) },
                            onLongPress = onAddCard?.let { {
                                haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                confirmingAdd = true
                            } },
                            modifier = interactions
                        )
                    }
                }
            }
        }
    }
    if (confirmingAdd) RecordConfirmationDialog(
        title = tr("Add a card?", "要添加卡片吗？"), label = tr("Add card", "添加卡片"), tag = "wallet-add",
        onClose = { confirmingAdd = false },
        onConfirm = { confirmingAdd = false; onAddCard?.invoke() }
    )
}

@Composable
private fun WalletCarouselCard(
    wallet: Wallet?,
    cardWidth: Dp,
    cardHeight: Dp,
    chipGoldOverride: Boolean?,
    cachedWalletId: Long?,
    userId: Long,
    totalMoney: Double,
    savingsTotal: Double,
    totalSpent: Double,
    showTotalMoney: Boolean,
    balanceOnly: Boolean,
    hideMoney: Boolean,
    isCurrentPage: Boolean,
    onToggleBalance: () -> Unit,
    onToggleVisibility: () -> Unit,
    onAddExpense: () -> Unit,
    onCardSettings: () -> Unit,
    onLongPress: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val walletCardColor = wallet?.color ?: AppSettings.getSelectedWalletColor(context, userId)
    val walletCardName = wallet?.name ?: AppSettings.getSelectedWalletName(context, userId) ?: tr("Wallet", "钱包")
    val mediaWalletId = wallet?.id ?: cachedWalletId
    val mediaTick = AppSettings.walletCardImageChangeTick
    val walletCardMedia = remember(mediaWalletId, mediaTick) {
        mediaWalletId?.let { AppSettings.getWalletCardImagePath(context, it) to AppSettings.getWalletCardMimeType(context, it) }
    }
    val mediaPath = walletCardMedia?.first
    val assignedGoldChip = remember(userId, mediaWalletId) {
        Random(userId * 31L + (mediaWalletId ?: 0L)).nextBoolean()
    }
    val raw = wallet?.let { it.balance + if (it.includeSavingsInBalance) savingsTotal else 0.0 } ?: totalMoney
    val balance = if (abs(raw) < .005) 0.0 else raw
    val owed = showTotalMoney && balance < 0
    val spending = abs(totalSpent).let { if (it < .005) 0.0 else it }
    val display = if (hideMoney) (if (showTotalMoney) "" else "−") + AppSettings.currentCurrency.symbol + " ****"
        else if (showTotalMoney) AppSettings.formatAmount(abs(balance)) else "−" + AppSettings.formatAmount(spending)
    MooOnWalletFace(walletCardName,
        if (owed) tr("Amount owed", "欠款") else if (showTotalMoney) tr("Total money", "总余额") else tr("Total spending", "总支出"),
        display, owed || !showTotalMoney, hideMoney, cardHeight, cardWidth < 300.dp, balanceOnly,
        chipGoldOverride ?: assignedGoldChip, mediaWalletId ?: 0,
        isCurrentPage, onToggleBalance, onToggleVisibility, onAddExpense, onCardSettings, onLongPress,
        cardColor = walletCardColor,
        modifier = modifier, isDefault = wallet?.isDefault == true,
        mediaBackground = if (mediaPath.isNullOrBlank()) null else ({
            WalletCardMedia(mediaPath, walletCardMedia.second, Modifier.fillMaxSize(), playbackEnabled = isCurrentPage)
        }))
}

@Preview(name="Payment card proportions",widthDp=360,heightDp=210)
@Preview(name="Payment card · large text",widthDp=320,heightDp=210,fontScale=1.6f)
@Preview(name="Payment card · wide screen",widthDp=480,heightDp=210)
@Composable
private fun WalletPaymentCardPreview() {
    MyExpenseAppTheme(darkTheme=true) {
        Surface(color=MaterialTheme.colorScheme.background) {
            WalletCardCarousel(0,listOf(
                Wallet(1,0,"Main Wallet",balance=483.30,isDefault=true),
                Wallet(2,0,"Travel",balance=100.0),Wallet(3,0,"Daily",balance=50.0)),
                1,483.30,0.0,0.0,{},{},{},balanceOnly=true,modifier=Modifier.padding(12.dp))
        }
    }
}

@Preview(name = "Wallet carousel · dark", widthDp = 360, showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Wallet carousel · compact", widthDp = 320, showBackground = true)
@Preview(name = "Wallet carousel · narrow", widthDp = 280, showBackground = true)
@Composable
private fun WalletCardCarouselPreview() {
    MyExpenseAppTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            WalletCardCarousel(
                userId = 0,
                wallets = listOf(
                    Wallet(id = 1, userId = 0, name = "MAIN", color = "#7968F2", isDefault = true),
                    Wallet(id = 2, userId = 0, name = "Travel", balance = 1240.0, color = "#168AAD"),
                    Wallet(id = 3, userId = 0, name = "Savings", color = "#B63D52")
                ),
                selectedWalletId = 2,
                totalMoney = 1240.0,
                savingsTotal = 0.0,
                totalSpent = 258.50,
                onWalletSelected = {},
                onAddExpense = {},
                onCardSettings = {},
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
            )
        }
    }
}
