package com.example.myexpenseapp.ui.screens

import com.example.myexpenseapp.ui.theme.LocalMooOnPalette
import com.example.myexpenseapp.ui.components.MooOnMascot
import com.example.myexpenseapp.ui.components.MooOnFlourish
import com.example.myexpenseapp.ui.components.mooOnLift
import com.example.myexpenseapp.data.preferences.AppearanceStyle

import androidx.compose.foundation.BorderStroke
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Text
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.myexpenseapp.ui.components.mooOnBackground
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.preferences.tr

internal val LocalNavigationManaged = staticCompositionLocalOf { false }
private val LocalNavigationEditors = staticCompositionLocalOf<androidx.compose.runtime.snapshots.SnapshotStateList<Any>?> { null }

/** Hide the floating bar while this screen is open. */
@Composable
internal fun HideFloatingNavigation() {
    val editors = LocalNavigationEditors.current
    val token = remember { Any() }
    DisposableEffect(editors, token) {
        editors?.add(token)
        onDispose { editors?.remove(token) }
    }
}

/** Pages and their solid navigation controls keep separate gesture areas. */
@Composable
internal fun MainNavigationFrame(
    visible: Boolean,selectedIndex: Int,onItemClick: (Int)->Unit,onScan: ()->Unit,onScanQr: ()->Unit,
    onReceiptCodeScan: ()->Unit,pageSwipesEnabled: Boolean=false,content: @Composable ()->Unit
) {
    val editors=remember {mutableStateListOf<Any>()}
    val showNavigation=visible && editors.isEmpty()
    Box(Modifier.fillMaxSize().mooOnBackground()) {
        Box(Modifier.fillMaxSize().mainPageSwipe(pageSwipesEnabled && showNavigation,selectedIndex,onItemClick)) {
            CompositionLocalProvider(LocalNavigationManaged provides true,LocalNavigationEditors provides editors,content=content)
        }
        if(showNavigation)Box(Modifier.align(Alignment.BottomCenter).navigationBarsPadding()) {
            ExpenseBottomBar(listOf(ExpenseNavItem("Home",ExpenseIcon.Home),ExpenseNavItem("Groups",ExpenseIcon.Groups),
                ExpenseNavItem("Bills",ExpenseIcon.Bills),ExpenseNavItem("Profile",ExpenseIcon.Profile)),
                selectedIndex,onItemClick,onScan,onScanQr,onReceiptCodeScan)
        }
    }
}

/** Five equal spaces; the middle belongs exclusively to the click action. */
internal fun navigationTabAt(x: Float, width: Float): Int? {
    if (width <= 0f || x < 0f || x > width) return null
    return when ((x / width * 5).toInt().coerceIn(0, 4)) {
        0 -> 0
        1 -> 1
        3 -> 2
        4 -> 3
        else -> null
    }
}

private fun navigationTabCenter(index: Int, width: Float): Float {
    val slot = if (index.coerceIn(0, 3) >= 2) index.coerceIn(0, 3) + 1 else index.coerceIn(0, 3)
    return (slot + .5f) * width / 5
}

private fun closestNavigationTab(x: Float, width: Float): Int =
    (0..3).minBy { kotlin.math.abs(navigationTabCenter(it, width) - x) }

/** Show the floating navigation bar and quick actions. */
@Composable
internal fun FloatingNavigation(
    items: List<ExpenseNavItem>,
    selectedIndex: Int,
    onItemClick: (Int) -> Unit,
    actionLabel: String,
    expanded: Boolean,
    onCenterClick: () -> Unit,
    centerText: String,
    quickActions: @Composable () -> Unit
) {
    val p=LocalMooOnPalette.current
    val dark=p.style.dark
    val tint=p.surface
    val metallic=p.style==AppearanceStyle.GOLD || p.style==AppearanceStyle.SILVER
    val border=Brush.verticalGradient(if(metallic)listOf(p.accent,p.line,p.accent.copy(alpha=.8f)) else listOf(p.line,p.line))
    val indicatorFill=if(metallic)p.accent else p.highlight
    val selectedInk=if(dark && indicatorFill.luminance()>.5f)p.onAccent else p.ink
    val barHeight=if(LocalDensity.current.fontScale>1.2f)76.dp else 64.dp
    val onNavigate by rememberUpdatedState(onItemClick)
    var dragCenter by remember { mutableStateOf<Float?>(null) }
    val density = LocalDensity.current
    Column(Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (expanded) quickActions()
        BoxWithConstraints(Modifier.fillMaxWidth().height(barHeight+20.dp), contentAlignment = Alignment.BottomCenter) {
            val width = with(density) { maxWidth.toPx() }
            val indicatorWidth = (maxWidth / 5 - 8.dp).coerceAtMost(56.dp)
            val indicatorWidthPx = with(density) { indicatorWidth.toPx() }
            val animatedCenter by animateFloatAsState(
                targetValue = dragCenter ?: navigationTabCenter(selectedIndex, width),
                animationSpec = if (dragCenter != null) snap() else tween(220, easing = FastOutSlowInEasing),
                label = "navigation selection"
            )
            val indicatorCenter = dragCenter ?: animatedCenter
            Box(Modifier.fillMaxWidth().height(barHeight)) {
                Surface(Modifier.matchParentSize().testTag("bottom-navigation-surface"),
                    shape=RoundedCornerShape(32.dp),color=tint,border=BorderStroke(1.5.dp,border),shadowElevation=0.dp) {}
                // One piece of selection chrome follows the pointer; tabs never create their own white backgrounds.
                Surface(Modifier.width(indicatorWidth).height(barHeight-8.dp)
                    .graphicsLayer {
                        translationX = indicatorCenter - indicatorWidthPx / 2
                        translationY = 4.dp.toPx()
                    }.testTag("bottom-navigation-indicator"),
                    shape = RoundedCornerShape(28.dp), color = indicatorFill,
                    border = BorderStroke(1.dp,p.line.copy(alpha=.5f)),
                    shadowElevation = 0.dp) {}
                Row(Modifier.fillMaxSize().testTag("bottom-navigation").selectableGroup()
                    .pointerInput(width) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val barWidth = size.width.toFloat()
                            if (navigationTabAt(down.position.x, barWidth) == null) return@awaitEachGesture
                            var cursor = down.position.x
                            val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ ->
                                change.consume()
                                cursor = change.position.x
                                dragCenter = cursor.coerceIn(navigationTabCenter(0, barWidth), navigationTabCenter(3, barWidth))
                            }
                            if (drag != null) try {
                                val released = horizontalDrag(drag.id) { change ->
                                    change.consume()
                                    cursor = change.position.x
                                    dragCenter = cursor.coerceIn(navigationTabCenter(0, barWidth), navigationTabCenter(3, barWidth))
                                }
                                if (released) onNavigate(closestNavigationTab(cursor, barWidth))
                            } finally { dragCenter = null }
                        }
                    }, verticalAlignment = Alignment.CenterVertically) {
                    repeat(5) { slot ->
                        if (slot == 2) Spacer(Modifier.weight(1f))
                        else {
                            val index = if (slot > 2) slot - 1 else slot
                            val item = items.getOrNull(index)
                            val selected = selectedIndex == index
                            val label = when (item?.label) {
                                "Home" -> tr("Home", "首页")
                                "Groups" -> tr("Groups", "群组")
                                "Bills" -> tr("Bills", "账单")
                                "Profile" -> tr("Profile", "我的")
                                else -> item?.label.orEmpty()
                            }
                            val distance = kotlin.math.abs(indicatorCenter - navigationTabCenter(index, width))
                            val proximity = (1f - distance / (indicatorWidthPx * .6f)).coerceIn(0f, 1f)
                            Column(Modifier.weight(1f).fillMaxHeight().testTag("bottom-tab-" + index)
                                .selectable(selected, role = Role.Tab, onClick = { onItemClick(index) })
                                .semantics { contentDescription = label }.padding(vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp,Alignment.CenterVertically)) {
                                item?.let { ExpenseIcon(it.icon, Modifier.size(22.dp).testTag("bottom-tab-icon-"+index),
                                    lerp(p.ink,selectedInk,proximity)) }
                                BasicText(label, Modifier.padding(horizontal = 2.dp).testTag("bottom-tab-label-"+index), maxLines = 1, softWrap = false,
                                    autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 11.sp),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = lerp(p.ink,selectedInk,proximity), lineHeight = 14.sp,
                                        fontWeight = FontWeight.Bold))
                            }
                        }
                    }
                }
            }
            MooOnMascot(Modifier.align(Alignment.TopEnd).offset(x=(-maxWidth*.15f),y=(-24).dp).size(64.dp),peek=true)
            MooOnFlourish(Modifier.align(Alignment.TopCenter).offset(x=38.dp,y=(-4).dp).size(18.dp))
            Column(Modifier.align(Alignment.TopCenter).width(56.dp).testTag("bottom-center-action")
                .pointerInput(Unit) { detectHorizontalDragGestures { change, _ -> change.consume() } }
                .clickable(role = Role.Button, onClick = onCenterClick)
                .semantics { contentDescription = actionLabel; stateDescription = centerText },
                horizontalAlignment = Alignment.CenterHorizontally) {
                Surface(Modifier.size(56.dp).mooOnLift(28f), shape = CircleShape, color = p.accent,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    border = BorderStroke(1.5.dp,p.line)) {
                    Box(contentAlignment = Alignment.Center) {
                        ExpenseIcon(if (expanded) ExpenseIcon.Close else ExpenseIcon.Add, Modifier.size(24.dp),
                            MaterialTheme.colorScheme.onPrimary)
                    }
                }

            }
        }
    }
}
