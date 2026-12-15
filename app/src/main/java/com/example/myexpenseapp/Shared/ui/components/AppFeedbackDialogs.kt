package com.example.myexpenseapp.ui.components

import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.LocalContentColor
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/** Show a styled alert with app feedback support. */
@Composable
internal fun AppAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    shape: Shape = AlertDialogDefaults.shape,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    iconContentColor: Color = MaterialTheme.colorScheme.primary,
    titleContentColor: Color = MaterialTheme.colorScheme.onSurface,
    textContentColor: Color = MaterialTheme.colorScheme.onSurface,
    tonalElevation: Dp = 0.dp,
    properties: DialogProperties = DialogProperties(usePlatformDefaultWidth=false),
    art: MooOnDialogArt = MooOnDialogArt.GENERAL,
    stackActions: Boolean = false
) {
    val decoratedIcon: (@Composable ()->Unit)?=icon?.let {body->{
        CompositionLocalProvider(LocalContentColor provides iconContentColor) {body()}
    }}
    val actionContent: (@Composable ()->Unit)?=if(confirmButton==null && dismissButton==null)null else ({
        MooOnDialogActions(confirmButton ?: checkNotNull(dismissButton),
            if(confirmButton!=null)dismissButton else null,stackActions)
    })
    AppDialog(onDismissRequest,properties) {
        MooOnDialogFrame(title=title ?: {},onClose=onDismissRequest,modifier=modifier,art=art,
            icon=decoratedIcon,shape=shape,containerColor=containerColor,tonalElevation=tonalElevation,
            titleColor=titleContentColor,bodyColor=textContentColor,
            closeEnabled=properties.dismissOnBackPress || properties.dismissOnClickOutside,
            actions=actionContent) {
            text?.invoke()
        }
    }
}

/** Show an app dialog with shared feedback support. */
@Composable
internal fun AppDialog(
    onDismissRequest: () -> Unit,
    properties: DialogProperties = DialogProperties(usePlatformDefaultWidth=false),
    content: @Composable () -> Unit
) {
    Dialog(onDismissRequest=onDismissRequest,properties=properties) {FeedbackWindowScope(content)}
}
