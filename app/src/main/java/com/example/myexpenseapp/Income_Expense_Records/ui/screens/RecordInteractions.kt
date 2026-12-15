package com.example.myexpenseapp.ui.screens

import com.example.myexpenseapp.ui.components.Button

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import com.example.myexpenseapp.data.preferences.tr
import com.example.myexpenseapp.ui.components.AppDialog
import com.example.myexpenseapp.ui.components.MooOnDialogFrame
import com.example.myexpenseapp.ui.components.MooOnDialogArt
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow

/** List the actions available for a financial record. */
internal data class RecordAction(
    val label: String,
    val icon: ExpenseIcon,
    val destructive: Boolean = false,
    val confirmation: String? = null,
    val onSelect: () -> Unit
)

/** A tap opens content; a hold opens a modal. Optional swipe removal keeps each caller's permissions. */
@Composable
internal fun RecordActions(
    title: String,
    actions: List<RecordAction>,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onOpen: (() -> Unit)? = null,
    openLabel: String? = null,
    tag: String = "record",
    onSwipeDelete: (() -> Unit)? = null,
    art: MooOnDialogArt=MooOnDialogArt.GENERAL,
    content: @Composable (Modifier) -> Unit
) {
    var expanded by remember(title) { mutableStateOf(false) }
    var confirming by remember(title) { mutableStateOf<String?>(null) }
    val haptic = LocalHapticFeedback.current
    val optionsLabel = tr("Record options", "记录操作")
    Box(modifier.testTag(tag)) {
        val interaction = (if (actions.isEmpty() && onOpen == null) Modifier else Modifier.combinedClickable(
                enabled = enabled,
                onClickLabel = openLabel,
                onClick = { onOpen?.invoke() },
                onLongClickLabel = if (actions.isEmpty()) null else optionsLabel,
                onLongClick = if (actions.isEmpty()) null else ({
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    expanded = true
                })
            )).semantics {
                if (actions.isNotEmpty()) customActions = listOf(
                    CustomAccessibilityAction(optionsLabel) { if (enabled) { expanded = true; true } else false }
                )
            }
        if (onSwipeDelete != null && enabled) {
            SwipeToDeleteItem(tag, onSwipeDelete) { swipe -> content(swipe.then(interaction)) }
        } else content(interaction)
    }
    if (expanded && enabled && actions.isNotEmpty()) RecordDialogFrame(
        title = title, tag = tag + "-options", art=art, onClose = { expanded = false }
    ) {
        RecordActionButtons(actions) {action->
            expanded=false
            if(action.confirmation!=null)confirming=action.label else action.onSelect()
        }
    }
    actions.firstOrNull { it.label == confirming }?.let { action ->
        RecordConfirmationDialog(
            title = action.label + "?",
            message = action.confirmation,
            label = action.label,
            tag = tag,
            destructive = action.destructive,
            enabled = enabled,
            onClose = { confirming = null },
            onConfirm = { confirming = null; action.onSelect() }
        )
    }
}

/** Arrange a dialog for a selected financial record. */
@Composable
internal fun RecordDialogFrame(
    title: String,tag: String,onClose: ()->Unit,art: MooOnDialogArt=MooOnDialogArt.GENERAL,content: @Composable ColumnScope.()->Unit
) {
    AppDialog(onDismissRequest=onClose) {
        MooOnDialogFrame(title={Text(title,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.ExtraBold)},
            onClose=onClose,art=art,modifier=Modifier.testTag(tag),closeTag=tag+"-close",content=content)
    }
}

/** Ask the user to confirm a record action. */
@Composable
internal fun RecordConfirmationDialog(
    title: String,
    label: String,
    tag: String,
    onClose: () -> Unit,
    onConfirm: () -> Unit,
    message: String? = null,
    destructive: Boolean = false,
    enabled: Boolean = true,
    icon: ExpenseIcon = if (destructive) ExpenseIcon.Delete else ExpenseIcon.Add
) {
    RecordDialogFrame(title, tag + "-confirmation", onClose) {
        message?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            Button(onClick = onConfirm, enabled = enabled,
                modifier = Modifier.weight(1f).heightIn(min = 44.dp).testTag(tag + "-confirm"), shape = RoundedCornerShape(24.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    contentColor = if (destructive) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary)) {
                ExpenseIcon(icon, Modifier.size(16.dp), LocalContentColor.current)
                Spacer(Modifier.width(8.dp))
                Text(label, style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp))
            }
        }
    }
}

/** Show the hint for long-press record actions. */
@Composable
internal fun RecordGestureHint(modifier: Modifier = Modifier) {
    Text(tr("Tap to view · Hold for options", "轻点查看 · 长按操作"), modifier,
        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Show the button for adding a new record. */
@Composable
internal fun CreateActionButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tag: String = "create-action",
    enabled: Boolean = true,
    fillWidth: Boolean = false,
    icon: ExpenseIcon = ExpenseIcon.Add
) {
    val ink=if(enabled)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha=.38f)
    Surface(
        onClick=onClick,enabled=enabled,
        modifier=modifier.then(if(fillWidth)Modifier.fillMaxWidth() else Modifier)
            .heightIn(min=48.dp).testTag(tag),
        shape=RoundedCornerShape(12.dp),color=MaterialTheme.colorScheme.surface,
        border=BorderStroke(1.dp,MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(Modifier.padding(horizontal=16.dp,vertical=12.dp),
            horizontalArrangement=Arrangement.spacedBy(8.dp,Alignment.CenterHorizontally),
            verticalAlignment=Alignment.CenterVertically) {
            ExpenseIcon(icon,Modifier.size(20.dp),ink)
            Text(label,style=MaterialTheme.typography.labelLarge,color=ink,maxLines=2,overflow=TextOverflow.Ellipsis)
        }
    }
}

/** Short options share a row; longer captions get a full row and stay on one line. */
@Composable
internal fun RecordActionButtons(actions: List<RecordAction>,onSelect: (RecordAction)->Unit) {
    val measurer=rememberTextMeasurer()
    val density=LocalDensity.current
    val labelStyle=MaterialTheme.typography.labelMedium.copy(fontSize=13.sp,fontWeight=FontWeight.SemiBold)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val half=(constraints.maxWidth-with(density){12.dp.toPx()})/2f
        val twoColumns=actions.all {action->
            measurer.measure(action.label,style=labelStyle,maxLines=1,softWrap=false).size.width+
                with(density){48.dp.toPx()}<=half
        }
        Column(verticalArrangement=Arrangement.spacedBy(10.dp)) {
            actions.chunked(if(twoColumns)2 else 1).forEach {row->
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                    row.forEach {action->
                        val ink=if(action.destructive)MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                        Surface(onClick={onSelect(action)},modifier=Modifier.weight(1f).heightIn(min=48.dp),
                            shape=RoundedCornerShape(14.dp),contentColor=ink,
                            color=if(action.destructive)MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant,
                            border=BorderStroke(1.dp,if(action.destructive)MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant)) {
                            Row(Modifier.padding(horizontal=12.dp,vertical=12.dp),
                                verticalAlignment=Alignment.CenterVertically,
                                horizontalArrangement=Arrangement.spacedBy(8.dp,Alignment.CenterHorizontally)) {
                                ExpenseIcon(action.icon,Modifier.size(16.dp),ink)
                                BasicText(action.label,maxLines=1,softWrap=false,
                                    autoSize=TextAutoSize.StepBased(minFontSize=10.sp,maxFontSize=13.sp),
                                    style=labelStyle.copy(color=ink))
                            }
                        }
                    }
                }
            }
        }
    }
}
