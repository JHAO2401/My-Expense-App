package com.example.myexpenseapp.ui.screens

import com.example.myexpenseapp.ui.components.Button
import com.example.myexpenseapp.ui.components.OutlinedButton

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.myexpenseapp.data.chat.ChatMessage
import com.example.myexpenseapp.data.preferences.tr
import com.example.myexpenseapp.ui.components.AppDialog
import com.example.myexpenseapp.ui.components.MooOnDialogFrame
import com.example.myexpenseapp.ui.components.MooOnDialogActions
import com.example.myexpenseapp.ui.components.MooOnDialogArt

internal val SocialDestructive: Color
    @Composable get() = MaterialTheme.colorScheme.error

/** Confirm the selected friend or group action. */
@Composable
internal fun SocialActionDialog(
    title: String, subtitle: String, icon: ImageVector,
    confirmLabel: String, onConfirm: () -> Unit, onDismiss: () -> Unit,
    busy: Boolean = false, destructive: Boolean = false,
    confirmTag: String = "social-dialog-confirm", showCancel: Boolean = true,
    confirmEnabled: Boolean = true,
    art: MooOnDialogArt = MooOnDialogArt.GROUP,
    content: @Composable ColumnScope.() -> Unit = {}
) {
    val accent=if(destructive)SocialDestructive else MaterialTheme.colorScheme.primary
    val density=LocalDensity.current
    val measurer=rememberTextMeasurer()
    val cancelLabel=tr("Cancel","取消")
    val cancelNeeded=measurer.measure(cancelLabel,style=MaterialTheme.typography.labelLarge).size.width
    val confirmNeeded=measurer.measure(confirmLabel,style=MaterialTheme.typography.labelLarge).size.width
    AppDialog(onDismissRequest={if(!busy)onDismiss()},
        properties=DialogProperties(usePlatformDefaultWidth=false,dismissOnBackPress=!busy,dismissOnClickOutside=!busy)) {
        MooOnDialogFrame(
            title={Text(title,Modifier.testTag("social-dialog-title"),style=MaterialTheme.typography.titleLarge,
                fontWeight=FontWeight.ExtraBold,maxLines=3,overflow=TextOverflow.Ellipsis)},
            onClose=onDismiss,closeEnabled=!busy,art=art,headerTag="social-dialog-header",
            bodyModifier=Modifier.testTag("social-dialog-scroll"),
            icon={Box(Modifier.testTag("social-dialog-icon")) {Icon(icon,null,Modifier.size(21.dp),tint=accent)}},
            actions={
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val half=(constraints.maxWidth-with(density){10.dp.toPx()})/2
                    val stacked=showCancel && (cancelNeeded+with(density){32.dp.toPx()}>half ||
                        confirmNeeded+with(density){(if(busy)48.dp else 24.dp).toPx()}>half)
                    val cancel: (@Composable ()->Unit)?=if(showCancel) ({
                        OutlinedButton(onClick=onDismiss,enabled=!busy,shape=RoundedCornerShape(24.dp),
                            modifier=Modifier.heightIn(min=48.dp).testTag("social-dialog-cancel")) {Text(cancelLabel,maxLines=2)}
                    }) else null
                    MooOnDialogActions(primary={
                        Button(onClick=onConfirm,enabled=!busy && confirmEnabled,shape=RoundedCornerShape(24.dp),
                            colors=ButtonDefaults.buttonColors(containerColor=accent,
                                contentColor=if(destructive)MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary),
                            contentPadding=PaddingValues(horizontal=12.dp,vertical=12.dp),
                            modifier=Modifier.heightIn(min=48.dp).testTag(confirmTag)) {
                            if(busy) {CircularProgressIndicator(Modifier.size(17.dp),strokeWidth=2.dp,color=LocalContentColor.current);Spacer(Modifier.width(8.dp))}
                            Text(confirmLabel,maxLines=2)
                        }
                    },secondary=cancel,stacked=stacked)
                }
            }
        ) {
            if(subtitle.isNotBlank())Text(subtitle,style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
            content()
        }
    }
}

/** Confirm deletion of the selected chat message. */
@Composable
internal fun DeleteChatMessageDialog(
    message: ChatMessage, busy: Boolean,
    onDismiss: () -> Unit, onDelete: () -> Unit
) {
    SocialActionDialog(
        title = tr("Delete message?", "删除消息？"),
        subtitle = tr("This removes the message for everyone in this chat.", "这条消息会从所有人的聊天记录中删除。"),
        icon = Icons.Outlined.DeleteOutline, destructive = true, busy = busy,
        confirmLabel = if (busy) tr("Deleting…", "删除中…") else tr("Delete", "删除"),
        confirmTag = "confirm-delete-message", onConfirm = onDelete, onDismiss = onDismiss
    ) {
        Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(15.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .4f))) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(tr("Message", "消息"), style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(message.text, style = MaterialTheme.typography.bodyLarge, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
