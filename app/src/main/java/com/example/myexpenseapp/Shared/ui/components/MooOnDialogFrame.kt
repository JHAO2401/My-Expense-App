package com.example.myexpenseapp.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.preferences.tr
import com.example.myexpenseapp.ui.theme.LocalMooOnPalette

/** Arrange the dialog heading, content, and actions. */
@Composable
internal fun MooOnDialogFrame(
    title: @Composable ()->Unit,
    onClose: ()->Unit,
    modifier: Modifier=Modifier,
    art: MooOnDialogArt=MooOnDialogArt.GENERAL,
    icon: (@Composable ()->Unit)?=null,
    actions: (@Composable ()->Unit)?=null,
    closeEnabled: Boolean=true,
    closeTag: String="app-dialog-close",
    closeDescription: String=tr("Close","关闭"),
    headerTag: String="app-dialog-header",
    scrollBody: Boolean=true,
    expandBody: Boolean=false,
    bodyModifier: Modifier=Modifier,
    bodyPadding: Dp=20.dp,
    shape: Shape=RoundedCornerShape(28.dp),
    containerColor: Color=LocalMooOnPalette.current.surface,
    titleColor: Color=LocalMooOnPalette.current.ink,
    bodyColor: Color=LocalMooOnPalette.current.ink,
    preferredWidth: Dp=440.dp,
    tonalElevation: Dp=0.dp,
    content: @Composable ColumnScope.()->Unit
) {
    val palette=LocalMooOnPalette.current
    BoxWithConstraints(Modifier.fillMaxWidth().safeDrawingPadding().imePadding().padding(horizontal=16.dp,vertical=12.dp),
        contentAlignment=Alignment.Center) {
        val panelHeight=(maxHeight-40.dp).coerceAtLeast(1.dp)
        Box(Modifier.widthIn(max=preferredWidth).fillMaxWidth().heightIn(max=maxHeight)) {
            Surface(modifier.padding(top=40.dp).fillMaxWidth().heightIn(max=panelHeight)
                .mooOnLift(28f).testTag("moo-on-dialog-panel"),
                shape=shape,color=opaqueControlColour(containerColor,palette.surface),contentColor=bodyColor,tonalElevation=tonalElevation,
                border=BorderStroke(1.3.dp,palette.line)) {
                Box {
                    Canvas(Modifier.matchParentSize()) {
                        val w=size.width;val h=size.height;val band=56.dp.toPx().coerceAtMost(h*.25f)
                        fun wave(y: Float,invert: Float)=Path().apply {
                            moveTo(0f,y)
                            cubicTo(w*.2f,y-band*.25f*invert,w*.32f,y+band*.6f*invert,w*.53f,y+band*.2f)
                            cubicTo(w*.76f,y-band*.45f*invert,w*.9f,y+band*.35f*invert,w,y-band*.1f)
                            lineTo(w,h);lineTo(0f,h);close()
                        }
                        drawPath(wave(h-band,1f),palette.wave.copy(alpha=.52f))
                        drawPath(wave(h-band*.57f,-1f),palette.highlight.copy(alpha=.34f))
                    }
                    Column(Modifier.fillMaxWidth().padding(top=32.dp,bottom=18.dp),
                        verticalArrangement=Arrangement.spacedBy(16.dp)) {
                        Row(Modifier.fillMaxWidth().padding(horizontal=20.dp).testTag(headerTag),
                            verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                            if(icon!=null)Surface(Modifier.size(38.dp).testTag("app-dialog-icon"),
                                shape=RoundedCornerShape(12.dp),color=palette.raised,contentColor=palette.accent) {
                                Box(contentAlignment=Alignment.Center) {icon()}
                            }
                            Box(Modifier.weight(1f).testTag("app-dialog-title")) {
                                CompositionLocalProvider(LocalContentColor provides titleColor) {
                                    ProvideTextStyle(MaterialTheme.typography.titleLarge.copy(fontWeight=FontWeight.ExtraBold)) {title()}
                                }
                            }
                            IconButton(onClick=onClose,enabled=closeEnabled,modifier=Modifier.size(36.dp).testTag(closeTag)) {
                                Icon(Icons.Outlined.Close,closeDescription,Modifier.size(20.dp),
                                    tint=palette.ink.copy(alpha=if(closeEnabled)1f else .38f))
                            }
                        }
                        Column(Modifier.weight(1f,fill=expandBody).fillMaxWidth().padding(horizontal=bodyPadding)
                            .then(if(scrollBody)Modifier.verticalScroll(rememberScrollState()) else Modifier)
                            .then(bodyModifier),verticalArrangement=Arrangement.spacedBy(12.dp),content=content)
                        if(art.footer!=null)MooOnDialogSticker(art.footer,
                            Modifier.padding(start=20.dp).size(76.dp,54.dp).align(Alignment.Start))
                        actions?.let {Box(Modifier.fillMaxWidth().padding(horizontal=20.dp).testTag("app-dialog-actions")) {it()}}
                    }
                }
            }
            MooOnDialogSticker(art.header,Modifier.align(Alignment.TopCenter).size(144.dp,68.dp).testTag("moo-on-dialog-mascot"))
        }
    }
}

/** Arrange the dialog's confirm and cancel buttons. */
@Composable
internal fun MooOnDialogActions(
    primary: @Composable ()->Unit,
    secondary: (@Composable ()->Unit)?=null,
    stacked: Boolean=false
) {
    if(stacked)Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Box(Modifier.fillMaxWidth().heightIn(min=44.dp),propagateMinConstraints=true) {primary()}
        secondary?.let {Box(Modifier.fillMaxWidth().heightIn(min=44.dp),propagateMinConstraints=true) {it()}}
    } else Row(Modifier.fillMaxWidth().heightIn(min=44.dp).height(IntrinsicSize.Min),
        horizontalArrangement=Arrangement.spacedBy(10.dp),verticalAlignment=Alignment.CenterVertically) {
        if(secondary!=null)Box(Modifier.weight(1f).fillMaxHeight(),propagateMinConstraints=true) {secondary()}
        Box(Modifier.weight(1f).fillMaxHeight(),propagateMinConstraints=true) {primary()}
    }
}
