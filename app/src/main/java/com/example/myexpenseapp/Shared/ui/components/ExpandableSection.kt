package com.example.myexpenseapp.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.core.tween
import com.example.myexpenseapp.data.preferences.tr
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.*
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Show a section that can expand or collapse. */
@Composable
internal fun ExpandableSection(
    title: String, tag: String, modifier: Modifier=Modifier,
    subtitle: String?=null, initiallyExpanded: Boolean=false,
    leading: (@Composable ()->Unit)?=null,
    content: @Composable ColumnScope.()->Unit
) {
    var expanded by rememberSaveable {mutableStateOf(initiallyExpanded)}
    var drag by remember {mutableFloatStateOf(0f)}
    val threshold=with(LocalDensity.current) {18.dp.toPx()}
    Surface(modifier.fillMaxWidth(),shape=RoundedCornerShape(16.dp),color=MaterialTheme.colorScheme.surface) {
        Column {
            Row(Modifier.fillMaxWidth().testTag("${tag}-toggle")
                .semantics {stateDescription=if(expanded)tr("Expanded","已展开") else tr("Collapsed","已折叠")}
                .clickable {expanded=!expanded}
                .draggable(orientation=Orientation.Vertical,state=rememberDraggableState {drag+=it},
                    onDragStarted={drag=0f},onDragStopped={
                        if(drag>threshold)expanded=true else if(drag < -threshold)expanded=false
                        drag=0f
                    }).padding(16.dp),
                verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                leading?.invoke()
                Column(Modifier.weight(1f)) {
                    Text(title,fontWeight=FontWeight.SemiBold)
                    subtitle?.let {Text(it,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)}
                }
                Icon(if(expanded)Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,null)
            }
            AnimatedVisibility(expanded,enter=fadeIn(tween(180))+slideInVertically(tween(180)) {-it/12},exit=fadeOut(tween(120))) {
                Column(Modifier.fillMaxWidth().padding(start=16.dp,end=16.dp,bottom=16.dp)
                    .testTag("${tag}-content"),verticalArrangement=Arrangement.spacedBy(12.dp),content=content)
            }
        }
    }
}
