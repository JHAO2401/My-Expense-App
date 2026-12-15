package com.example.myexpenseapp.ui.screens

import com.example.myexpenseapp.ui.components.TextButton

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.preferences.tr
import com.example.myexpenseapp.ui.components.WalletCardChip
import com.example.myexpenseapp.ui.components.MooOnCardWaves
import com.example.myexpenseapp.ui.components.MooOnMascot
import com.example.myexpenseapp.ui.components.mooOnLift
import com.example.myexpenseapp.ui.theme.LocalMooOnPalette
import com.example.myexpenseapp.ui.theme.mooOnCardPalette
import kotlin.math.abs

/** Format a group card amount for display. */
internal fun groupCardAmount(cents: Long): String = AppSettings.formatAmount(cents / 100.0)

/** Show the small badge on a group card. */
@Composable
internal fun GroupCardBadge(modifier: Modifier = Modifier,ink: Color = Color.White) {
    Row(modifier,verticalAlignment = Alignment.CenterVertically,horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(Icons.Outlined.Groups,null,Modifier.size(15.dp),tint = ink)
        Text(tr("Group","群组"),color = ink,style = MaterialTheme.typography.labelSmall)
    }
}

/** Show the group's budget and spending progress. */
@Composable
internal fun GroupBudgetCard(groupId: Long, title: String, budgetCents: Long, expenseCents: Long,
    chart: List<Pair<String,Long>>, onOpen: (() -> Unit)?, modifier: Modifier = Modifier,
    memberId: Long? = null, color: String = "#7968F2",
    onOpenExpenses: (() -> Unit)? = onOpen, initiallyFlipped: Boolean = false,
    onLongPress: (()->Unit)? = null,moneyHidden: Boolean = false,informationHidden: Boolean = false,
    mediaPath: String? = null,mediaMime: String? = null,ownerCard: Boolean = false) {
    var flipped by rememberSaveable(groupId,memberId) { mutableStateOf(initiallyFlipped) }
    var distance by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    val threshold = with(density) { 42.dp.toPx() }
    val angle by animateFloatAsState(if(flipped)180f else 0f,tween(320),label = "Group card flip")
    val remaining = budgetCents-expenseCents
    val height = if(density.fontScale>1.3f)264.dp else 216.dp
    val p=mooOnCardPalette(color,LocalMooOnPalette.current)
    val media=!mediaPath.isNullOrBlank()
    val ink=if(media)Color.White else p.heroInk
    val muted=if(media)Color.White.copy(alpha=.86f) else p.heroMuted
    val red=if(!media && p.hero.luminance()>.5f)Color(0xFFB63943) else CardNegativeAmountColor
    val photoShadow=cardTextStyle(MaterialTheme.typography.bodyMedium).shadow
    val titleStyle=MaterialTheme.typography.labelMedium.copy(color=muted,
        shadow=if(media)photoShadow else null)
    Surface(shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.5.dp,if(media)Color.White.copy(alpha=.24f) else p.line),color = p.hero,
        modifier = modifier.fillMaxWidth().height(height).mooOnLift(24f,p).combinedClickable(
                enabled=(onOpen!=null || onLongPress!=null),
                onClick={if(flipped)onOpenExpenses?.invoke() else onOpen?.invoke()},
                onLongClick=onLongPress,onLongClickLabel=if(onLongPress!=null)tr("Card settings","卡片设置") else null).testTag(if(memberId==null)"group-budget-card" else "member-budget-card")
            .semantics {
                stateDescription = if(flipped)"Group expense chart" else "Group budget balance"
                customActions = listOf(CustomAccessibilityAction(tr("Flip card","翻转卡片")) {flipped=!flipped;true})
            }
            .draggable(state = rememberDraggableState {distance+=it},orientation = Orientation.Horizontal,
                onDragStopped = {
                    if(abs(distance)>threshold)flipped=!flipped
                    distance=0f
                })
            .graphicsLayer { rotationY=angle;cameraDistance=14*density.density }) {
        BoxWithConstraints(Modifier.fillMaxSize().graphicsLayer {rotationY=if(angle>90f)180f else 0f}) {
            if(media) {
                GroupCardArt(mediaPath,mediaMime,Modifier.matchParentSize(),angle<=90f)
                PaymentCardScrim(Modifier.matchParentSize())
            } else {
                MooOnCardWaves(Modifier.matchParentSize(),p)
                if(angle<=90f)MooOnMascot(Modifier.align(Alignment.TopEnd).padding(end=8.dp,top=46.dp)
                    .size(minOf(maxWidth*.38f,maxHeight*.42f,112.dp)),palette=p)
            }
            val nameWidth=maxWidth*.56f
            Column(Modifier.fillMaxSize().padding(16.dp),verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    WalletCardChip(gold = false,modifier = Modifier.size(30.dp,23.dp))
                    Icon(Icons.Outlined.Sensors,null,Modifier.padding(start=8.dp).size(20.dp),tint=ink)
                    Spacer(Modifier.weight(1f))
                    CardNameBadge(title,ink,p.line,Modifier.widthIn(max=nameWidth),media,tag="group-card-name-badge",fill=p.hero)
                }
                if(angle<=90f) {
                    Spacer(Modifier.weight(1f))
                    Column(Modifier.fillMaxWidth(if(media)1f else .64f)) {
                        BasicText(if(memberId==null)tr("Combined balance","成员卡总余额") else tr("Remaining budget","剩余额度"),
                            style=titleStyle,maxLines=1,softWrap=false,
                            autoSize=TextAutoSize.StepBased(minFontSize=10.sp,maxFontSize=12.sp))
                        CardAmountHighlight(p.highlight,media=media) {
                            BasicText(if(moneyHidden)"****" else groupCardAmount(remaining),
                                style = MaterialTheme.typography.headlineLarge.copy(
                                    color = if (remaining < 0 && !moneyHidden) red else ink,
                                    fontWeight = FontWeight.ExtraBold,lineHeight=36.sp,shadow=if(media)photoShadow else null),
                                maxLines = 1,softWrap = false,autoSize = TextAutoSize.StepBased(minFontSize = 12.sp,maxFontSize = 28.sp),
                                modifier = Modifier.padding(horizontal=3.dp).testTag("group-card-balance"))
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        GroupCardFigure(tr("Total budget","总预算"),if(moneyHidden)"****" else groupCardAmount(budgetCents),Modifier.weight(1f),ink,muted,media)
                        GroupCardFigure(tr("Expenses","已消费"),if(moneyHidden)"****" else groupCardAmount(expenseCents),Modifier.weight(1f),ink,muted,media)
                    }
                } else {
                    if(moneyHidden || informationHidden)Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center) {
                        Text(tr("Private information","私密资料"),color=ink,style=MaterialTheme.typography.bodyMedium)
                    } else GroupCardExpenseChart(chart,memberId!=null,Modifier.weight(1f).fillMaxWidth(),ink=ink)
                }
                Row(verticalAlignment = Alignment.CenterVertically,horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Outlined.SwapHoriz,null,Modifier.size(16.dp),tint = muted)
                    Text(if(onOpen==null) tr("Swipe to flip","左右滑动翻面")
                        else if(density.fontScale>1.3f) {
                            if(angle<=90f)tr("Flip · Details","翻面 · 明细") else tr("Flip · Expenses","翻面 · 消费")
                        } else if(angle<=90f)tr("Swipe to flip · Tap for details","滑动翻面 · 点击看明细")
                        else tr("Swipe to flip · Tap for expenses","滑动翻面 · 点击看消费"),
                        modifier=Modifier.weight(1f),color = muted,style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,overflow = TextOverflow.Ellipsis)
                    GroupCardBadge(ink=ink)
                }
            }
        }
    }
}

/** Reserve the final height without inventing a card design or financial values. */
@Composable
internal fun GroupCardPending(failed: Boolean,onRetry: ()->Unit,modifier: Modifier=Modifier) {
    val height=if(LocalDensity.current.fontScale>1.3f)264.dp else 216.dp
    Box(modifier.fillMaxWidth().height(height)
        .testTag(if(failed)"group-card-unavailable" else "group-card-loading")
        .semantics {stateDescription=if(failed)tr("Group card unavailable","群组卡片暂时无法读取")
            else tr("Loading group card","正在读取群组卡片")},
        contentAlignment=Alignment.Center) {
        if(failed)Column(horizontalAlignment=Alignment.CenterHorizontally,
            verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Text(tr("Could not load group budgets.","无法加载群组预算。"),
                style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick=onRetry,modifier=Modifier.testTag("retry-group-cards")) {
                Text(tr("Retry","重试"))
            }
        } else com.example.myexpenseapp.ui.components.MooOnLoadingAnimation(Modifier.width(160.dp))
    }
}

@Composable
private fun GroupCardFigure(label: String,value: String,modifier: Modifier,ink: Color,muted: Color,media: Boolean) {
    Column(modifier,verticalArrangement = Arrangement.spacedBy(2.dp)) {
        val style=MaterialTheme.typography.labelSmall.copy(color=muted)
        Text(label,style=if(media)cardTextStyle(style) else style,
            maxLines = 1,overflow = TextOverflow.Ellipsis)
        val amountStyle=MaterialTheme.typography.titleSmall.copy(color=ink,fontWeight=FontWeight.SemiBold)
        BasicText(value,style=if(media)cardTextStyle(amountStyle) else amountStyle,
            maxLines = 1,softWrap = false,autoSize = TextAutoSize.StepBased(minFontSize = 9.sp,maxFontSize = 14.sp))
    }
}
