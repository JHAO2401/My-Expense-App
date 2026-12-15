package com.example.myexpenseapp.ui.screens

import com.example.myexpenseapp.ui.components.Button

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.preferences.AppearanceStyle
import com.example.myexpenseapp.data.preferences.tr
import com.example.myexpenseapp.ui.components.AppDialog
import com.example.myexpenseapp.ui.components.MooOnDialogFrame
import com.example.myexpenseapp.ui.components.mooOnLift
import com.example.myexpenseapp.ui.theme.LocalMooOnPalette

/** Choose the app's colour style. */
@Composable
internal fun MooOnAppearanceDialog(onDismiss: ()->Unit) {
    val context=LocalContext.current
    val p=LocalMooOnPalette.current
    AppDialog(onDismiss) {
        MooOnDialogFrame(title={Text(tr("Appearance & Theme","外观与主题"),fontWeight=FontWeight.ExtraBold)},
            onClose=onDismiss,modifier=Modifier.testTag("appearance-picker"),
            actions={Button(onClick=onDismiss,modifier=Modifier.fillMaxWidth().heightIn(min=44.dp),
                shape=RoundedCornerShape(24.dp)) {Text(tr("Done","完成"))}}) {
            listOf(false,true).forEach {dark->
                Text(if(dark)tr("Dark mode","深色模式") else tr("Light mode","浅色模式"),
                    Modifier.testTag(if(dark)"appearance-dark-heading" else "appearance-light-heading"),
                    style=MaterialTheme.typography.labelLarge,color=p.ink,fontWeight=FontWeight.Bold)
                val styles=AppearanceStyle.entries.filter {it.dark==dark}
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    styles.forEach {style->
                        AppearanceColour(style,Modifier.weight(1f),AppSettings.currentAppearanceStyle==style) {
                            AppSettings.setAppearanceStyle(context,style)
                        }
                    }
                    repeat(4-styles.size) {Spacer(Modifier.weight(1f))}
                }
                if(!dark)HorizontalDivider(color=p.softLine)
            }
        }
    }
}

@Composable
private fun AppearanceColour(style: AppearanceStyle,modifier: Modifier,selected: Boolean,onSelected: ()->Unit) {
    val p=LocalMooOnPalette.current
    val fill=when(style) {
        AppearanceStyle.CREAM->Color(0xFFF0D6AF)
        AppearanceStyle.COCOA->Color(0xFF67432D)
        AppearanceStyle.GOLD->Color(0xFFE6B94F)
        AppearanceStyle.ROSE->Color(0xFFDB819D)
        AppearanceStyle.MACARON->Color(0xFFC3A9E0)
        AppearanceStyle.SILVER->Color(0xFFAAB0B5)
        AppearanceStyle.ICE->Color(0xFF58A5DD)
        AppearanceStyle.NAVY->Color(0xFF244A78)
    }
    val label=when(style) {
        AppearanceStyle.CREAM,AppearanceStyle.COCOA->tr("Default","默认")
        AppearanceStyle.GOLD->tr("Gold","金色")
        AppearanceStyle.ROSE->tr("Pink","粉色")
        AppearanceStyle.MACARON->tr("Pastel","彩色")
        AppearanceStyle.SILVER->tr("Silver","银色")
        AppearanceStyle.ICE->tr("Blue","蓝色")
        AppearanceStyle.NAVY->tr("Deep blue","深蓝色")
    }
    Column(modifier.selectable(selected,role=Role.RadioButton,onClick=onSelected)
        .testTag("appearance-theme-"+style.name).padding(vertical=6.dp),
        horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(52.dp).border(if(selected)2.dp else 1.dp,
            if(selected)p.accent else p.softLine,CircleShape).padding(4.dp)
            .background(fill,CircleShape),contentAlignment=Alignment.Center) {
            if(style==AppearanceStyle.MACARON)Canvas(Modifier.fillMaxSize()) {
                listOf(Color(0xFFE8B7CE),Color(0xFFBFD3EF),Color(0xFFBEE1CE),Color(0xFFD2B7E7))
                    .forEachIndexed {index,color->drawArc(color,index*90f,90f,true)}
            }
            if(selected)Icon(Icons.Outlined.Check,null,Modifier.size(22.dp),
                tint=if(style==AppearanceStyle.COCOA || style==AppearanceStyle.NAVY)Color.White else Color(0xFF3B2920))
        }
        Text(label,style=MaterialTheme.typography.labelSmall,color=p.ink,maxLines=1,textAlign=TextAlign.Center)
    }
}
