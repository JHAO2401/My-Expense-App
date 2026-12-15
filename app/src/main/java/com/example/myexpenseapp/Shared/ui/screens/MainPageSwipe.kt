package com.example.myexpenseapp.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Choose the destination after a navigation swipe. */
internal fun navigationSwipeTarget(index: Int, distance: Float, threshold: Float, pageCount: Int = 4): Int? {
    if(index !in 0 until pageCount || abs(distance)<threshold || distance==0f)return null
    return (index+if(distance<0f)1 else -1).takeIf {it in 0 until pageCount}
}

/** Children receive horizontal drags first, preserving card flips, carousels and swipe actions. */
@Composable
internal fun Modifier.mainPageSwipe(enabled: Boolean,index: Int,onNavigate: (Int)->Unit): Modifier =
    boundedTabSwipe(enabled,index,4,onNavigate,animateContent=false)

/** Choose a tab within the available range. */
@Composable
internal fun Modifier.boundedTabSwipe(enabled: Boolean,index: Int,pageCount: Int,onNavigate: (Int)->Unit,
    startAfterY: Float = 0f,contentOffset: MutableFloatState? = null,animateContent: Boolean = true): Modifier {
    val ownOffset=remember {mutableFloatStateOf(0f)}
    var offset by (contentOffset ?: ownOffset)
    var settling by remember {mutableStateOf(false)}
    val scope=rememberCoroutineScope()
    var animation by remember {mutableStateOf<kotlinx.coroutines.Job?>(null)}
    val latestIndex by rememberUpdatedState(index)
    val latestEnabled by rememberUpdatedState(enabled)
    val latestNavigate by rememberUpdatedState(onNavigate)
    val latestStartY by rememberUpdatedState(startAfterY)
    val edge=with(LocalDensity.current) {24.dp.toPx()}
    LaunchedEffect(enabled,index) {
        if(!enabled) {animation?.cancel();offset=0f}
        else if(!settling)offset=0f
    }
    // A supplied offset lets the caller move its content while keeping the gesture area fixed.
    return (if(contentOffset==null && animateContent)graphicsLayer {translationX=offset} else this).pointerInput(enabled,index,pageCount,animateContent) {
        if(!enabled)return@pointerInput
        awaitEachGesture {
            val down=awaitFirstDown(requireUnconsumed=false)
            val width=size.width.toFloat()
            if(settling || down.position.y<latestStartY || down.position.x<edge || down.position.x>width-edge)return@awaitEachGesture
            var distance=0f
            fun follow(delta: Float) {
                distance+=delta
                if(!animateContent) {offset=0f;return}
                val inBounds=(index+if(distance<0f)1 else -1) in 0 until pageCount
                offset=if(inBounds)distance.coerceIn(-width*.9f,width*.9f)
                    else (distance*.18f).coerceIn(-edge*2,edge*2)
            }
            val drag=awaitHorizontalTouchSlopOrCancellation(down.id) {change,over->
                change.consume();follow(over)
            }
            if(drag!=null) {
                val released=horizontalDrag(drag.id) {change->
                    follow(change.position.x-change.previousPosition.x)
                    change.consume()
                }
                val target=if(released)navigationSwipeTarget(index,distance,width*.18f,pageCount) else null
                // Main pages switch in place on release; translating an uncomposed neighbour exposes a blank window.
                if(!animateContent) {
                    offset=0f
                    if(target!=null && latestEnabled && latestIndex==index)latestNavigate(target)
                    return@awaitEachGesture
                }
                settling=true
                animation=scope.launch {
                    try {
                        if(target!=null) {
                            val direction=if(target>index)-1f else 1f
                            Animatable(offset).animateTo(direction*width,tween(110,easing=FastOutSlowInEasing)) {offset=value}
                            if(!latestEnabled || latestIndex!=index)return@launch
                            latestNavigate(target)
                            offset=-direction*width
                            withFrameNanos {}
                        }
                        Animatable(offset).animateTo(0f,tween(180,easing=FastOutSlowInEasing)) {offset=value}
                    } finally {offset=0f;settling=false}
                }
            }
        }
    }
}
