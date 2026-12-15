package com.example.myexpenseapp.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.ui.theme.LocalMooOnPalette

/** Show a highlighted message inside a dialog. */
@Composable
internal fun MooOnDialogBanner(title: String, icon: @Composable ()->Unit) {
    val palette=LocalMooOnPalette.current
    Surface(shape=RoundedCornerShape(18.dp),color=palette.raised,contentColor=palette.ink) {
        Row(Modifier.fillMaxWidth().padding(14.dp),verticalAlignment=Alignment.CenterVertically,
            horizontalArrangement=Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(38.dp),contentAlignment=Alignment.Center) {icon()}
            Text(title,Modifier.weight(1f),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.ExtraBold)
        }
    }
}

/** Show an amount inside a dialog. */
@Composable
internal fun MooOnDialogAmount(amount: String) {
    val palette=LocalMooOnPalette.current
    Surface(shape=RoundedCornerShape(24.dp),color=palette.highlight,contentColor=palette.ink) {
        Text(amount,Modifier.padding(horizontal=20.dp,vertical=8.dp),
            style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.ExtraBold)
    }
}

/** Show one labelled detail in a dialog. */
@Composable
internal fun MooOnDialogDetailRow(icon: ImageVector,label: String,value: String,
    valueColor: Color=LocalMooOnPalette.current.ink,divider: Boolean=true) {
    val palette=LocalMooOnPalette.current
    Column {
        Row(Modifier.fillMaxWidth().padding(vertical=10.dp),horizontalArrangement=Arrangement.spacedBy(12.dp),
            verticalAlignment=Alignment.CenterVertically) {
            Icon(icon,null,Modifier.size(24.dp),tint=palette.accent)
            Text(label,Modifier.weight(.9f),style=MaterialTheme.typography.bodyMedium,color=palette.ink)
            Text(value,Modifier.weight(1.2f),style=MaterialTheme.typography.bodyMedium,
                fontWeight=FontWeight.SemiBold,color=valueColor,textAlign=TextAlign.End)
        }
        if(divider)HorizontalDivider(Modifier.padding(start=36.dp),color=palette.softLine)
    }
}
