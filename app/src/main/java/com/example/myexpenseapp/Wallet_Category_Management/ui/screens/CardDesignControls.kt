package com.example.myexpenseapp.ui.screens

import com.example.myexpenseapp.ui.components.OutlinedButton
import com.example.myexpenseapp.ui.components.TextButton

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myexpenseapp.data.preferences.tr
import com.example.myexpenseapp.ui.theme.LocalMooOnPalette
import com.example.myexpenseapp.ui.theme.isDefaultCardFinish
import com.example.myexpenseapp.ui.theme.mooOnCardPalette

/** Shared presentation; wallet and group editors retain their own fields, permissions and save flows. */
@Composable
internal fun CardDesignPicker(color: String,enabled: Boolean,onSelected: (String)->Unit,group: Boolean=false) {
    Text(tr("Card design","卡片设计"),style=MaterialTheme.typography.labelLarge)
    val appPalette=LocalMooOnPalette.current
    Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
        cardDesigns.chunked(4).forEach {row->
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                row.forEach {design->
                    val default=design.color==NO_WALLET_CARD_DESIGN_COLOR
                    val chosen=color==design.color || default && isDefaultCardFinish(color)
                    val finish=mooOnCardPalette(design.color,appPalette)
                    val tag=if(group)"group-card-design-"+design.nameEn
                        else if(default)"remove-card-design" else "card-design-"+design.nameEn
                    Surface(Modifier.weight(1f).heightIn(min=84.dp).testTag(tag)
                        .semantics {selected=chosen}.clickable(enabled=enabled) {onSelected(design.color)},
                        shape=RoundedCornerShape(14.dp),color=MaterialTheme.colorScheme.surface,
                        border=BorderStroke(if(chosen)2.dp else 1.dp,
                            if(chosen)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)) {
                        Column(Modifier.padding(horizontal=4.dp,vertical=8.dp),
                            horizontalAlignment=Alignment.CenterHorizontally,
                            verticalArrangement=Arrangement.spacedBy(4.dp,Alignment.CenterVertically)) {
                            Box(Modifier.size(28.dp).background(finish.accent,CircleShape),contentAlignment=Alignment.Center) {
                                if(chosen)Icon(Icons.Outlined.Check,null,Modifier.size(16.dp),tint=finish.onAccent)
                            }
                            BasicText(if(default)tr(if(group)"Default" else "Remove design",if(group)"默认" else "移除设计")
                                else tr(design.nameEn,design.nameZh),Modifier.fillMaxWidth(),
                                maxLines=2,autoSize=TextAutoSize.StepBased(minFontSize=9.sp,maxFontSize=11.sp),
                                style=MaterialTheme.typography.labelSmall.copy(color=MaterialTheme.colorScheme.onSurface,textAlign=TextAlign.Center))
                        }
                    }
                }
                repeat(4-row.size) {Spacer(Modifier.weight(1f))}
            }
        }
    }
}

/** Choose or remove a custom card image. */
@Composable
internal fun CardImageControls(enabled: Boolean,onPick: ()->Unit,onRemove: ()->Unit,
    galleryTag: String,removeTag: String?=null,syncing: Boolean=false,showRemove: Boolean=true) {
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick=onPick,enabled=enabled,
            modifier=Modifier.weight(1f).heightIn(min=40.dp).testTag(galleryTag),
            shape=RoundedCornerShape(12.dp),border=BorderStroke(1.dp,MaterialTheme.colorScheme.outline),
            contentPadding=PaddingValues(horizontal=10.dp,vertical=8.dp)) {
            ExpenseIcon(ExpenseIcon.Gallery,Modifier.size(18.dp),MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(6.dp))
            Text(tr(if(syncing)"Syncing…" else "Gallery",if(syncing)"同步中…" else "相册"))
        }
        if(showRemove)TextButton(onClick=onRemove,enabled=enabled,
            modifier=Modifier.weight(1f).then(if(removeTag==null)Modifier else Modifier.testTag(removeTag))) {
            Text(tr("Remove image","移除图片"))
        } else Spacer(Modifier.weight(1f))
    }
}
