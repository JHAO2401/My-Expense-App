package com.example.myexpenseapp.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.preferences.tr

/** Undo the person's latest item selection. */
@Composable
internal fun SplitUndoButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    OutlinedIconButton(onClick=onClick, enabled=enabled, modifier=modifier.size(40.dp),
        shape=RoundedCornerShape(11.dp),
        border=BorderStroke(1.dp,SocialDestructive.copy(alpha=if(enabled).70f else .30f)),
        colors=IconButtonDefaults.outlinedIconButtonColors(contentColor=SocialDestructive,
            containerColor=androidx.compose.material3.MaterialTheme.colorScheme.errorContainer,
            disabledContainerColor=androidx.compose.material3.MaterialTheme.colorScheme.errorContainer)) {
        Icon(Icons.AutoMirrored.Outlined.Undo,tr("Undo one for the selected avatar","撤回当前头像的一份"),Modifier.size(19.dp))
    }
}
