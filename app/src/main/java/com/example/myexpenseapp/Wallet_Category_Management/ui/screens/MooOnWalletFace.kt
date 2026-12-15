package com.example.myexpenseapp.ui.screens

import androidx.compose.material3.Button as MaterialButton
import androidx.compose.material3.IconButton as MaterialIconButton

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myexpenseapp.data.preferences.tr
import com.example.myexpenseapp.ui.components.MooOnCardWaves
import com.example.myexpenseapp.ui.components.WalletCardChip
import com.example.myexpenseapp.ui.components.MooOnMascot
import com.example.myexpenseapp.ui.components.MooOnPaw
import com.example.myexpenseapp.ui.components.mooOnLift
import com.example.myexpenseapp.ui.theme.LocalMooOnPalette
import com.example.myexpenseapp.ui.theme.mooOnCardPalette
import com.example.myexpenseapp.ui.theme.isDefaultCardFinish
import androidx.compose.material.icons.filled.Star

/** Check whether the wallet uses the built-in card design. */
internal fun isMooOnDefaultCard(color: String?): Boolean = isDefaultCardFinish(color)

/** Draw the built-in wallet card design. */
@Composable
internal fun MooOnWalletFace(
    name: String,amountLabel: String,amount: String,negative: Boolean,hidden: Boolean,
    height: Dp,compact: Boolean,balanceOnly: Boolean,goldChip: Boolean,walletId: Long,
    enabled: Boolean,onToggleBalance: ()->Unit,onVisibility: ()->Unit,onExpense: ()->Unit,
    onSettings: ()->Unit,onLongPress: (() -> Unit)?,cardColor: String?=null,modifier: Modifier=Modifier,
    mediaBackground: (@Composable () -> Unit)? = null,isDefault: Boolean=false
) {
    val p=mooOnCardPalette(cardColor,LocalMooOnPalette.current)
    val media=mediaBackground!=null
    val labelSize=if(compact)12.sp else 14.sp
    val ink=if(media)Color.White else p.heroInk
    val muted=if(media)Color.White.copy(alpha=.88f) else p.heroMuted
    val red=if(!media && p.hero.luminance()>.5f)Color(0xFFB63943) else CardNegativeAmountColor
    val primary=if(p.style==com.example.myexpenseapp.data.preferences.AppearanceStyle.COCOA && isDefaultCardFinish(cardColor))ink else p.accent
    val onPrimary=if(primary==ink)p.hero else p.onAccent
    val photoShadow=cardTextStyle(MaterialTheme.typography.bodyMedium).shadow
    fun textStyle(style: TextStyle)=if(media)style.copy(shadow=photoShadow) else style

    Surface(modifier.fillMaxWidth().height(height).mooOnLift(24f,p)
        .testTag("wallet-card-surface").combinedClickable(enabled=enabled,onClick=onToggleBalance,
            onLongClick=onLongPress,onLongClickLabel=tr("Add card","添加卡片")),
        shape=RoundedCornerShape(24.dp),color=p.hero,
        border=BorderStroke(1.8.dp,if(media)Color.White.copy(alpha=.24f) else p.line)) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            if(mediaBackground!=null) {
                Box(Modifier.matchParentSize()) {mediaBackground()}
                PaymentCardScrim(Modifier.matchParentSize())
            } else {
                MooOnCardWaves(Modifier.matchParentSize(),p)
                val art=minOf(maxWidth*.38f,maxHeight*.58f)
                MooOnMascot(Modifier.align(Alignment.CenterEnd).padding(end=8.dp,bottom=if(balanceOnly)0.dp else 24.dp)
                    .size(art).testTag("wallet-card-mascot"),palette=p)
                if(!balanceOnly)MooOnPaw(Modifier.align(Alignment.CenterEnd).padding(end=8.dp,bottom=8.dp).size(20.dp),p.highlight)
            }
            val nameWidth=maxWidth*.55f
            val headerWidth=(maxWidth-(if(compact)24.dp else 32.dp))*.62f
            Column(Modifier.fillMaxSize().padding(if(compact)12.dp else 16.dp)) {
                Row(verticalAlignment=Alignment.CenterVertically) {
                    WalletCardChip(goldChip,Modifier.size(if(compact)32.dp else 36.dp,if(compact)25.dp else 28.dp)
                        .testTag("wallet-chip-"+walletId).semantics {stateDescription=tr(if(goldChip)"Gold chip" else "Silver chip",if(goldChip)"金色芯片" else "银色芯片")})
                    Icon(Icons.Outlined.Sensors,tr("Contactless","非接触支付"),Modifier.padding(start=8.dp).size(22.dp),tint=ink)
                    Spacer(Modifier.weight(1f))
                    if(isDefault) {
                        Icon(Icons.Filled.Star,tr("Default card","默认卡片"),Modifier.padding(end=6.dp).size(14.dp),tint=ink)
                    }
                    CardNameBadge(name,ink,p.line,Modifier.widthIn(max=nameWidth),media=media,tag="wallet-card-name",fill=p.hero)
                }
                Spacer(Modifier.weight(1f))
                Column(Modifier.fillMaxWidth()) {
                    Row(Modifier.widthIn(max=headerWidth).height(40.dp).testTag("wallet-balance-header"),
                        verticalAlignment=Alignment.CenterVertically) {
                        BasicText(amountLabel,Modifier.widthIn(max=(headerWidth-36.dp).coerceAtLeast(1.dp))
                            .testTag("wallet-balance-label"),
                            maxLines=1,softWrap=false,
                            autoSize=TextAutoSize.StepBased(minFontSize=if(compact)8.sp else 10.sp,
                                maxFontSize=labelSize),
                            style=textStyle(MaterialTheme.typography.bodyMedium.copy(color=muted,fontWeight=FontWeight.Bold,
                                fontSize=labelSize,lineHeight=if(compact)16.sp else 22.sp)))
                        MaterialIconButton(onClick=onVisibility,enabled=enabled,
                            colors=IconButtonDefaults.iconButtonColors(containerColor=Color.Transparent,contentColor=ink,
                                disabledContainerColor=Color.Transparent,disabledContentColor=muted),
                            modifier=Modifier.size(36.dp).testTag("wallet-visibility-toggle")) {
                            Icon(if(hidden)Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                if(hidden)tr("Show amounts","显示金额") else tr("Hide amounts","隐藏金额"),
                                Modifier.size(18.dp).testTag("wallet-visibility-icon"),tint=ink)
                        }
                    }
                    Box(Modifier.fillMaxWidth(if(media).90f else if(balanceOnly).70f else .58f)) {
                        CardAmountHighlight(p.highlight,media=media) {
                            BasicText(amount,Modifier.padding(horizontal=3.dp).testTag("wallet-balance-amount"),
                                maxLines=1,softWrap=false,autoSize=TextAutoSize.StepBased(minFontSize=10.sp,maxFontSize=if(compact)28.sp else 34.sp),
                                style=textStyle(MaterialTheme.typography.headlineLarge.copy(color=if(negative)red else ink,
                                    fontWeight=FontWeight.ExtraBold,lineHeight=if(balanceOnly)28.sp else 40.sp)))
                        }
                    }
                }
                if(!balanceOnly) {
                    Spacer(Modifier.weight(1f))
                    Row(horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                        listOf(true,false).forEach {expense->
                            val buttonInk=if(media)Color.White else if(expense)onPrimary else p.heroInk
                            val buttonFill=if(media)Color(0xFF74777C).copy(alpha=.32f) else if(expense)primary else p.hero
                            MaterialButton(onClick=if(expense)onExpense else onSettings,enabled=enabled,
                                modifier=Modifier.weight(1f).height(40.dp),
                                shape=RoundedCornerShape(24.dp),
                                border=BorderStroke(1.4.dp,if(media)Color.White.copy(alpha=.42f) else if(expense)primary else p.line),
                                colors=ButtonDefaults.buttonColors(containerColor=buttonFill,
                                    contentColor=buttonInk,
                                    disabledContainerColor=buttonFill,disabledContentColor=buttonInk),
                                contentPadding=PaddingValues(horizontal=8.dp,vertical=0.dp)) {
                                ExpenseIcon(if(expense)ExpenseIcon.Add else ExpenseIcon.Settings,Modifier.size(18.dp),buttonInk)
                                Spacer(Modifier.width(4.dp))
                                BasicText(if(expense)tr("Add expense","添加支出") else tr("Card settings","卡片设置"),
                                    Modifier.weight(1f),maxLines=1,softWrap=false,
                                    autoSize=TextAutoSize.StepBased(minFontSize=10.sp,maxFontSize=14.sp),
                                    style=textStyle(MaterialTheme.typography.labelLarge.copy(color=buttonInk,textAlign=TextAlign.Center)))
                            }
                        }
                    }
                }
            }
        }
    }
}
