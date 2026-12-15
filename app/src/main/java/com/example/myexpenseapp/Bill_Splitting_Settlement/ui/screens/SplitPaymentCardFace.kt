package com.example.myexpenseapp.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myexpenseapp.data.preferences.tr
import com.example.myexpenseapp.ui.components.WalletCardChip
import com.example.myexpenseapp.ui.components.MooOnCardWaves
import com.example.myexpenseapp.ui.components.MooOnMascot
import com.example.myexpenseapp.ui.components.mooOnLift
import com.example.myexpenseapp.ui.theme.LocalMooOnPalette
import com.example.myexpenseapp.ui.theme.mooOnCardPalette

/** Show the wallet chosen for a split payment. */
@Composable
internal fun SplitPaymentCardFace(name: String,color: String,amount: String,group: Boolean,onClick: (()->Unit)? = null,
    modifier: Modifier = Modifier,mediaPath: String? = null,mediaMime: String? = null,ownerCard: Boolean = false) {
    val p=mooOnCardPalette(color,LocalMooOnPalette.current)
    val media=!mediaPath.isNullOrBlank()
    val ink=if(media)Color.White else p.heroInk
    val negative=amount.trimStart().startsWith("−") || amount.trimStart().startsWith("-")
    val red=if(!media && p.hero.luminance()>.5f)Color(0xFFB63943) else CardNegativeAmountColor
    BoxWithConstraints(modifier.fillMaxWidth(),contentAlignment=Alignment.Center) {
        Surface(shape=RoundedCornerShape(24.dp),color=p.hero,
            border=BorderStroke(1.5.dp,if(media)Color.White.copy(alpha=.24f) else p.line),
            modifier=Modifier.width(minOf(maxWidth,240.dp)).aspectRatio(1.586f).mooOnLift(24f,p)
                .then(if(onClick!=null)Modifier.clickable(onClick=onClick) else Modifier)) {
            BoxWithConstraints {
                if(media) {
                    GroupCardArt(mediaPath,mediaMime,Modifier.matchParentSize())
                    PaymentCardScrim(Modifier.matchParentSize())
                } else {
                    MooOnCardWaves(Modifier.matchParentSize(),p)
                    MooOnMascot(Modifier.align(Alignment.BottomEnd).padding(end=4.dp,bottom=12.dp)
                        .size(maxHeight*.65f),palette=p)
                }
                val nameWidth=maxWidth*.57f
                Column(Modifier.fillMaxSize().padding(12.dp),verticalArrangement=Arrangement.SpaceBetween) {
                    Row(verticalAlignment=Alignment.CenterVertically) {
                        WalletCardChip(gold=false,modifier=Modifier.size(25.dp,19.dp))
                        Icon(Icons.Outlined.Sensors,null,Modifier.padding(start=4.dp).size(16.dp),tint=ink)
                        Spacer(Modifier.weight(1f))
                        CardNameBadge(name,ink,p.line,Modifier.widthIn(max=nameWidth),media,tag="payment-card-name",fill=p.hero)
                    }
                    Column(Modifier.fillMaxWidth(if(media)1f else .66f),verticalArrangement=Arrangement.spacedBy(2.dp)) {
                        val labelStyle=MaterialTheme.typography.labelSmall.copy(color=if(media)ink else p.heroMuted)
                        BasicText(if(group)tr("Group balance","群组剩余额度") else tr("Card balance","卡片余额"),
                            style=if(media)cardTextStyle(labelStyle) else labelStyle,maxLines=1,softWrap=false,
                            autoSize=TextAutoSize.StepBased(minFontSize=9.sp,maxFontSize=11.sp))
                        CardAmountHighlight(p.highlight,media=media) {
                            val style=MaterialTheme.typography.titleLarge.copy(color=if(negative)red else ink,
                                fontWeight=FontWeight.ExtraBold,lineHeight=28.sp)
                            BasicText(amount,Modifier.padding(horizontal=3.dp),style=if(media)cardTextStyle(style) else style,
                                maxLines=1,softWrap=false,autoSize=TextAutoSize.StepBased(minFontSize=10.sp,maxFontSize=23.sp))
                        }
                    }
                }
            }
        }
    }
}
