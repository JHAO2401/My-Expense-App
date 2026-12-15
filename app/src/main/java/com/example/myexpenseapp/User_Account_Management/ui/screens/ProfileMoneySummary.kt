package com.example.myexpenseapp.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.preferences.tr
import com.example.myexpenseapp.ui.components.MooOnCardWaves
import com.example.myexpenseapp.ui.components.mooOnLift
import com.example.myexpenseapp.ui.theme.LocalMooOnPalette
import kotlin.math.abs

/** Choose the space needed for the account summary. */
@Composable
internal fun profileSummaryHeight()=if(LocalDensity.current.fontScale>1.3f)224.dp else 192.dp

/** Show the account's financial summary. */
@Composable
internal fun ProfileMoneySummary(totalMoney: Double,totalSpent: Double,showBalance: Boolean,hidden: Boolean,
    onBalance: (Boolean)->Unit,onVisibility: ()->Unit,modifier: Modifier=Modifier) {
    val p=LocalMooOnPalette.current
    val large=LocalDensity.current.fontScale>1.3f
    val owed=showBalance && totalMoney < -.005
    val negative=owed || !showBalance
    // Brown uses a light money panel, so its expense ink must also suit that surface.
    val negativeInk=if(p.hero.luminance()>.5f)Color(0xFFB63943) else p.negative
    val accent=if(negative)negativeInk else p.accent
    val label=if(owed)tr("Amount owed","欠款") else if(showBalance)tr("Total money","总余额") else tr("Total spending","总支出")
    val amount=if(hidden)"${if(showBalance)"" else "−"}${AppSettings.currentCurrency.symbol} ****"
        else if(showBalance)AppSettings.formatAmount(abs(totalMoney)) else "−${AppSettings.formatAmount(totalSpent)}"
    Surface(modifier.fillMaxWidth().height(profileSummaryHeight()).mooOnLift(24f,p).testTag("profile-money-summary"),
        shape=RoundedCornerShape(24.dp),color=p.hero,border=BorderStroke(1.8.dp,p.line)) {
        Box(Modifier.fillMaxSize()) {
            MooOnCardWaves(Modifier.matchParentSize(),p)
            Column(Modifier.fillMaxSize().clickable {onBalance(!showBalance)}.padding(14.dp),
                verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,
                    horizontalArrangement=Arrangement.spacedBy(7.dp)) {
                    ExpenseIcon(if(showBalance)ExpenseIcon.Wallet else ExpenseIcon.Receipt,Modifier.size(20.dp),p.heroInk)
                    BasicText(label,Modifier.weight(1f).testTag("profile-summary-label"),maxLines=1,softWrap=false,
                        autoSize=TextAutoSize.StepBased(minFontSize=10.sp,maxFontSize=16.sp),
                        style=MaterialTheme.typography.titleMedium.copy(color=p.heroInk,fontWeight=FontWeight.ExtraBold))
                    Surface(onClick=onVisibility,modifier=Modifier.heightIn(min=32.dp).testTag("profile-summary-visibility"),
                        shape=RoundedCornerShape(20.dp),color=p.hero,border=BorderStroke(1.2.dp,p.line)) {
                        Row(Modifier.padding(horizontal=9.dp,vertical=5.dp),
                            verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                            Text(AppSettings.currentCurrency.code,style=MaterialTheme.typography.labelSmall,
                                fontWeight=FontWeight.Bold,color=p.heroInk)
                            Icon(if(hidden)Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                if(hidden)tr("Show amounts","显示金额") else tr("Hide amounts","隐藏金额"),
                                Modifier.size(17.dp),tint=p.heroInk)
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().weight(1f),verticalAlignment=Alignment.CenterVertically,
                    horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.width(3.dp).height(38.dp).background(accent,RoundedCornerShape(4.dp)))
                    Box(Modifier.weight(1f)) {
                        val value: @Composable ()->Unit = {
                            BasicText(amount,Modifier.fillMaxWidth().padding(horizontal=3.dp).testTag("profile-summary-amount"),
                                maxLines=1,softWrap=false,autoSize=TextAutoSize.StepBased(minFontSize=14.sp,maxFontSize=32.sp),
                                style=MaterialTheme.typography.headlineLarge.copy(color=if(negative)negativeInk else p.heroInk,
                                    fontWeight=FontWeight.ExtraBold,fontFeatureSettings="tnum",lineHeight=38.sp))
                        }
                        if(showBalance && !negative)CardAmountHighlight(p.highlight,content=value) else value()
                    }
                    ProfileSummaryArtwork(showBalance,Modifier.size(if(large)106.dp else 98.dp,if(large)90.dp else 76.dp))
                }
                Surface(Modifier.fillMaxWidth().height(if(large)44.dp else 38.dp),
                    shape=RoundedCornerShape(24.dp),color=p.hero,border=BorderStroke(1.3.dp,p.line)) {
                    Row(Modifier.fillMaxSize().padding(3.dp)) {
                        listOf(false to tr("Spending","支出"),true to tr("Balance","余额")).forEach {(balance,title)->
                            val active=balance==showBalance
                            Surface(Modifier.weight(1f).fillMaxHeight()
                                .selectable(active,role=Role.Tab,onClick={onBalance(balance)})
                                .testTag(if(balance)"profile-summary-balance" else "profile-summary-spending"),
                                shape=RoundedCornerShape(20.dp),color=if(active)p.accent else p.hero) {
                                Box(Modifier.padding(horizontal=6.dp),contentAlignment=Alignment.Center) {
                                    BasicText(title,maxLines=1,softWrap=false,
                                        autoSize=TextAutoSize.StepBased(minFontSize=10.sp,maxFontSize=13.sp),
                                        style=MaterialTheme.typography.labelLarge.copy(fontWeight=FontWeight.Bold,
                                            color=if(active)p.onAccent else p.heroInk,textAlign=TextAlign.Center))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
