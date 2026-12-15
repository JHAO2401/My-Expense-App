package com.example.myexpenseapp.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.preferences.tr

/** Let the user choose a payment wallet. */
@Composable
internal fun PaymentCardDrawer(stateKey: String,title: String,panelTag: String,toggleTag: String,
    modifier: Modifier = Modifier,initiallyExpanded: Boolean = false,content: @Composable ColumnScope.()->Unit) {
    var expanded by rememberSaveable(stateKey) {mutableStateOf(initiallyExpanded)}
    var drag by remember {mutableFloatStateOf(0f)}
    val threshold=with(LocalDensity.current) {24.dp.toPx()}
    Surface(modifier.fillMaxWidth().testTag(panelTag),shape=RoundedCornerShape(16.dp),
        color=MaterialTheme.colorScheme.surfaceVariant,
        border=BorderStroke(1.dp,MaterialTheme.colorScheme.outlineVariant)) {
        Column {
            Surface(onClick={expanded=!expanded},color=MaterialTheme.colorScheme.surfaceVariant,
                modifier=Modifier.fillMaxWidth().testTag(toggleTag).semantics {
                    stateDescription=if(expanded)tr("Expanded","已展开") else tr("Collapsed","已收起")
                }.draggable(orientation=Orientation.Vertical,state=rememberDraggableState {delta->
                    drag+=delta
                    if(drag < -threshold) {expanded=true;drag=0f}
                    if(drag > threshold) {expanded=false;drag=0f}
                },onDragStopped={drag=0f})) {
                Column(Modifier.padding(horizontal=14.dp,vertical=4.dp).heightIn(min=44.dp),
                    horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
                    Icon(if(expanded)Icons.Outlined.KeyboardArrowDown else Icons.Outlined.KeyboardArrowUp,
                        if(expanded)tr("Collapse payment cards","收起付款卡片") else tr("Expand payment cards","展开付款卡片"),
                        Modifier.size(20.dp))
                    Text(title,style=MaterialTheme.typography.labelMedium,maxLines=1,overflow=TextOverflow.Ellipsis,
                        modifier=Modifier.padding(bottom=4.dp))
                }
            }
            AnimatedVisibility(expanded) {Column(Modifier.fillMaxWidth(),content=content)}
        }
    }
}
