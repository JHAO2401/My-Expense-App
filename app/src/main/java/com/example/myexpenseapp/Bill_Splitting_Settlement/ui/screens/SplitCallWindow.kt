package com.example.myexpenseapp.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.preferences.tr

/** Show live participants in the split. */
@Composable
internal fun SplitCallWindow(name: String?,until: Long,now: Long,modifier: Modifier = Modifier) {
    Surface(modifier,shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer,contentColor=MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp,MaterialTheme.colorScheme.primary.copy(alpha = .55f))) {
        Row(Modifier.padding(horizontal = 12.dp,vertical = 9.dp),verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Outlined.Schedule,null,Modifier.size(18.dp),tint = MaterialTheme.colorScheme.primary)
            Text(name ?: tr("Rejoin window","重新进入倒数"),Modifier.weight(1f),style = MaterialTheme.typography.labelMedium,
                maxLines = 1,overflow = TextOverflow.Ellipsis)
            Text(splitCountdown(until,now),fontFamily = FontFamily.Monospace,fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.titleSmall,color = MaterialTheme.colorScheme.primary)
        }
    }
}
