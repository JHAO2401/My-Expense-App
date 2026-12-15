package com.example.myexpenseapp.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myexpenseapp.ui.theme.LocalMooOnPalette
import androidx.compose.material3.Button as MaterialButton
import androidx.compose.material3.OutlinedButton as MaterialOutlinedButton
import androidx.compose.material3.TextButton as MaterialTextButton
import androidx.compose.material3.IconButton as MaterialIconButton
import androidx.compose.material3.FilterChip as MaterialFilterChip
import androidx.compose.material3.OutlinedTextField as MaterialOutlinedTextField

/** Every control owns an opaque surface, including disabled and explicitly tinted variants. */
internal fun opaqueControlColour(colour: Color,base: Color): Color =
    if(colour==Color.Unspecified)base.copy(alpha=1f) else colour.compositeOver(base.copy(alpha=1f)).copy(alpha=1f)

/** Small icons need readable ink against the final, opaque control surface. */
internal fun readableIconColour(requested: Color,background: Color,fallback: Color): Color {
    fun contrast(ink: Color): Float {
        val first=ink.luminance();val second=background.luminance()
        return (maxOf(first,second)+.05f)/(minOf(first,second)+.05f)
    }
    val preferred=opaqueControlColour(if(requested==Color.Unspecified)fallback else requested,background)
    if(contrast(preferred)>=4.5f)return preferred
    val alternative=opaqueControlColour(fallback,background)
    if(contrast(alternative)>=4.5f)return alternative
    return if(contrast(Color.Black)>=contrast(Color.White))Color.Black else Color.White
}

@Composable
private fun ButtonColors.opaque()=copy(
    containerColor=opaqueControlColour(containerColor,LocalMooOnPalette.current.surface),
    disabledContainerColor=opaqueControlColour(disabledContainerColor,LocalMooOnPalette.current.surface)
)

/** Show a button using the app's style. */
@Composable
internal fun Button(
    onClick: ()->Unit,modifier: Modifier=Modifier,enabled: Boolean=true,
    shape: Shape=ButtonDefaults.shape,colors: ButtonColors=ButtonDefaults.buttonColors(),
    elevation: ButtonElevation?=ButtonDefaults.buttonElevation(),border: BorderStroke?=null,
    contentPadding: PaddingValues=ButtonDefaults.ContentPadding,interactionSource: MutableInteractionSource?=null,
    content: @Composable RowScope.()->Unit
)=MaterialButton(onClick,modifier,enabled,shape,colors.opaque(),elevation,border,contentPadding,interactionSource,content)

/** Show an outlined button using the app's style. */
@Composable
internal fun OutlinedButton(
    onClick: ()->Unit,modifier: Modifier=Modifier,enabled: Boolean=true,
    shape: Shape=ButtonDefaults.outlinedShape,
    colors: ButtonColors=ButtonDefaults.outlinedButtonColors(containerColor=LocalMooOnPalette.current.surface),
    elevation: ButtonElevation?=null,border: BorderStroke?=BorderStroke(1.dp,LocalMooOnPalette.current.line),
    contentPadding: PaddingValues=ButtonDefaults.ContentPadding,interactionSource: MutableInteractionSource?=null,
    content: @Composable RowScope.()->Unit
)=MaterialOutlinedButton(onClick,modifier,enabled,shape,colors.opaque(),elevation,border,contentPadding,interactionSource,content)

/** Show a text button using the app's style. */
@Composable
internal fun TextButton(
    onClick: ()->Unit,modifier: Modifier=Modifier,enabled: Boolean=true,
    shape: Shape=ButtonDefaults.textShape,
    colors: ButtonColors=ButtonDefaults.textButtonColors(containerColor=LocalMooOnPalette.current.raised),
    elevation: ButtonElevation?=null,border: BorderStroke?=null,
    contentPadding: PaddingValues=ButtonDefaults.TextButtonContentPadding,interactionSource: MutableInteractionSource?=null,
    content: @Composable RowScope.()->Unit
)=MaterialTextButton(onClick,modifier,enabled,shape,colors.opaque(),elevation,border,contentPadding,interactionSource,content)

/** Show a styled button containing an icon. */
@Composable
internal fun IconButton(
    onClick: ()->Unit,modifier: Modifier=Modifier,enabled: Boolean=true,
    colors: IconButtonColors=IconButtonDefaults.iconButtonColors(
        containerColor=LocalMooOnPalette.current.raised,contentColor=LocalMooOnPalette.current.ink),
    interactionSource: MutableInteractionSource?=null,shape: Shape=CircleShape,content: @Composable ()->Unit
) {
    val base=LocalMooOnPalette.current.surface
    MaterialIconButton(onClick,modifier,enabled,colors.copy(
        containerColor=opaqueControlColour(colors.containerColor,base),
        disabledContainerColor=opaqueControlColour(colors.disabledContainerColor,base)),interactionSource,shape,content)
}

/** Show a chip for selecting a filter. */
@Composable
internal fun FilterChip(
    selected: Boolean,onClick: ()->Unit,label: @Composable ()->Unit,modifier: Modifier=Modifier,
    enabled: Boolean=true,leadingIcon: (@Composable ()->Unit)?=null,trailingIcon: (@Composable ()->Unit)?=null,
    shape: Shape=FilterChipDefaults.shape,
    colors: SelectableChipColors=FilterChipDefaults.filterChipColors(
        containerColor=LocalMooOnPalette.current.raised,labelColor=LocalMooOnPalette.current.ink,
        iconColor=LocalMooOnPalette.current.ink,
        selectedContainerColor=LocalMooOnPalette.current.accent,selectedLabelColor=LocalMooOnPalette.current.onAccent,
        selectedLeadingIconColor=LocalMooOnPalette.current.onAccent,selectedTrailingIconColor=LocalMooOnPalette.current.onAccent),
    elevation: SelectableChipElevation?=FilterChipDefaults.filterChipElevation(),
    border: BorderStroke?=FilterChipDefaults.filterChipBorder(enabled,selected),
    interactionSource: MutableInteractionSource?=null
) {
    val p=LocalMooOnPalette.current
    MaterialFilterChip(selected,onClick,label,modifier,enabled,leadingIcon,trailingIcon,shape,
        colors.copy(containerColor=p.raised,labelColor=p.ink,
            selectedContainerColor=p.accent,selectedLabelColor=p.onAccent,
            selectedLeadingIconColor=p.onAccent,selectedTrailingIconColor=p.onAccent,
            disabledContainerColor=p.raised,disabledSelectedContainerColor=p.raised),
        elevation,border,interactionSource)
}

/** Show a text field using the app's style. */
@Composable
internal fun OutlinedTextField(
    value: String,onValueChange: (String)->Unit,modifier: Modifier=Modifier,
    enabled: Boolean=true,readOnly: Boolean=false,textStyle: TextStyle=LocalTextStyle.current,
    label: (@Composable ()->Unit)?=null,placeholder: (@Composable ()->Unit)?=null,
    leadingIcon: (@Composable ()->Unit)?=null,trailingIcon: (@Composable ()->Unit)?=null,
    prefix: (@Composable ()->Unit)?=null,suffix: (@Composable ()->Unit)?=null,
    supportingText: (@Composable ()->Unit)?=null,isError: Boolean=false,
    visualTransformation: VisualTransformation=VisualTransformation.None,
    keyboardOptions: KeyboardOptions=KeyboardOptions.Default,keyboardActions: KeyboardActions=KeyboardActions.Default,
    singleLine: Boolean=false,maxLines: Int=if(singleLine)1 else Int.MAX_VALUE,minLines: Int=1,
    interactionSource: MutableInteractionSource?=null,shape: Shape=OutlinedTextFieldDefaults.shape,
    colors: TextFieldColors=OutlinedTextFieldDefaults.colors()
) {
    val base=LocalMooOnPalette.current.surface
    MaterialOutlinedTextField(value,onValueChange,modifier,enabled,readOnly,textStyle,label,placeholder,
        leadingIcon,trailingIcon,prefix,suffix,supportingText,isError,visualTransformation,
        keyboardOptions,keyboardActions,singleLine,maxLines,minLines,interactionSource,shape,
        colors.copy(focusedContainerColor=opaqueControlColour(colors.focusedContainerColor,base),
            unfocusedContainerColor=opaqueControlColour(colors.unfocusedContainerColor,base),
            disabledContainerColor=opaqueControlColour(colors.disabledContainerColor,base),
            errorContainerColor=opaqueControlColour(colors.errorContainerColor,base)))
}

/** Short footer captions shrink on narrow screens instead of dropping onto a second line. */
@Composable
internal fun MooOnActionLabel(label: String) {
    BasicText(label,maxLines=1,softWrap=false,
        autoSize=TextAutoSize.StepBased(minFontSize=10.sp,maxFontSize=13.sp),
        style=MaterialTheme.typography.labelLarge.copy(color=LocalContentColor.current,
            fontWeight=FontWeight.Bold,textAlign=TextAlign.Center))
}
