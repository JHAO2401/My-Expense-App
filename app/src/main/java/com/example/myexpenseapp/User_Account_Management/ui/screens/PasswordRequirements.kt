package com.example.myexpenseapp.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myexpenseapp.data.preferences.tr

/** Show which password requirements have been met. */
@Composable
internal fun PasswordRequirements(check: PasswordCheck,modifier: Modifier=Modifier) {
    var expanded by rememberSaveable {mutableStateOf(false)}
    var drag by remember {mutableFloatStateOf(0f)}
    val threshold=with(LocalDensity.current) {18.dp.toPx()}
    val rules=listOf(
        tr("At least 8 characters","至少 8 个字符") to check.hasMinLength,
        tr("1 uppercase letter (A–Z)","1 个大写字母（A–Z）") to check.hasUppercase,
        tr("1 number (0–9)","1 个数字（0–9）") to check.hasDigit,
        tr("1 special character (!@#$…)","1 个特殊字符（!@#$…）") to check.hasSpecial)
    Surface(modifier.fillMaxWidth(),shape=RoundedCornerShape(12.dp),
        color=MaterialTheme.colorScheme.surfaceVariant,
        border=BorderStroke(1.dp,MaterialTheme.colorScheme.outlineVariant)) {
        Column {
            Row(Modifier.fillMaxWidth().testTag("password-requirements-toggle")
                .semantics {stateDescription=if(expanded)tr("Expanded","已展开") else tr("Collapsed","已折叠")}
                .clickable {expanded=!expanded}
                .draggable(orientation=Orientation.Vertical,state=rememberDraggableState {drag+=it},
                    onDragStarted={drag=0f},onDragStopped={if(drag>threshold)expanded=true else if(drag < -threshold)expanded=false;drag=0f})
                .padding(12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                Text(tr("Password requirements","密码要求"),Modifier.weight(1f),
                    style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.onSurface,maxLines=2)
                Text("${rules.count {it.second}}/4",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                Icon(if(expanded)Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,null,Modifier.size(18.dp))
            }
            AnimatedVisibility(expanded,enter=fadeIn(tween(180))+slideInVertically(tween(180)) {-it/12},exit=fadeOut(tween(120))) {
                Column(Modifier.padding(start=12.dp,end=12.dp,bottom=12.dp).testTag("password-requirements-list"),
                    verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    rules.forEach {(text,met)->
                        Row(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically) {
                            Icon(if(met)Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,null,Modifier.size(16.dp),
                                tint=if(met)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(text,style=MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}
