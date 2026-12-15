package com.example.myexpenseapp.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Movie
import android.graphics.drawable.AnimatedImageDrawable
import android.os.Build
import android.os.SystemClock
import android.view.View
import android.widget.ImageView
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.progressSemantics
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.myexpenseapp.R
import com.example.myexpenseapp.data.preferences.tr

internal const val MOO_ON_LOADING_ASPECT=724f/241f
internal const val MOO_ON_LOADING_VIEW_TAG="moo-on-loading-gif-view"

/** Plays the user's original transparent, nine-frame GIF and releases playback with the UI. */
@Composable
internal fun MooOnLoadingAnimation(modifier: Modifier=Modifier) {
    val description=tr("Loading","正在加载")
    val bounds=modifier.aspectRatio(MOO_ON_LOADING_ASPECT).testTag("moo-on-loading-animation")
        .progressSemantics().semantics {contentDescription=description}
    val resources=LocalResources.current
    if(LocalInspectionMode.current) {
        // Layoutlib cannot decode GIF resources; this lossless first frame is only for the IDE.
        val poster=remember(resources) {BitmapFactory.decodeResource(resources,R.drawable.moo_on_loading_poster).asImageBitmap()}
        Image(poster,null,bounds,contentScale=ContentScale.Fit)
        return
    }
    val owner=LocalLifecycleOwner.current
    var started by remember(owner) {mutableStateOf(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))}
    DisposableEffect(owner) {
        val observer=LifecycleEventObserver {source,_->started=source.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)}
        owner.lifecycle.addObserver(observer)
        onDispose {owner.lifecycle.removeObserver(observer)}
    }
    if(Build.VERSION.SDK_INT>=28) {
        AndroidView(factory={viewContext->
            ImageView(viewContext).apply {
                tag=MOO_ON_LOADING_VIEW_TAG
                scaleType=ImageView.ScaleType.FIT_CENTER
                val drawable=ImageDecoder.decodeDrawable(ImageDecoder.createSource(resources,R.raw.moo_on_loading))
                setImageDrawable(drawable)
                (drawable as? AnimatedImageDrawable)?.apply {
                    repeatCount=AnimatedImageDrawable.REPEAT_INFINITE
                    if(started)start()
                }
            }
        },modifier=bounds,onReset=null,
            onRelease={view->(view.drawable as? AnimatedImageDrawable)?.stop()},
            update={view->(view.drawable as? AnimatedImageDrawable)?.let {if(started)it.start() else it.stop()}})
    } else {
        AndroidView(factory={LegacyLoadingGifView(it)},modifier=bounds,onReset=null,
            onRelease={it.playing=false},update={it.playing=started})
    }
}

@Suppress("DEPRECATION")
private class LegacyLoadingGifView(context: Context):View(context) {
    private val movie=resources.openRawResource(R.raw.moo_on_loading).use {Movie.decodeStream(it)}
    private val startedAt=SystemClock.uptimeMillis()
    var playing=true
        set(value) {if(field!=value) {field=value;if(value)invalidate()}}
    init {tag=MOO_ON_LOADING_VIEW_TAG;setLayerType(LAYER_TYPE_SOFTWARE,null)}
    /** Draw the current animation frame. */
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val animation=movie ?: return
        if(animation.width()<=0 || animation.height()<=0)return
        animation.setTime(((SystemClock.uptimeMillis()-startedAt)%(animation.duration().takeIf {it>0} ?: 1080)).toInt())
        val scale=minOf(width.toFloat()/animation.width(),height.toFloat()/animation.height())
        val checkpoint=canvas.save()
        canvas.translate((width-animation.width()*scale)/2,(height-animation.height()*scale)/2)
        canvas.scale(scale,scale);animation.draw(canvas,0f,0f);canvas.restoreToCount(checkpoint)
        if(playing && isAttachedToWindow && isShown)postInvalidateOnAnimation()
    }
    /** Update animation playback when visibility changes. */
    override fun onVisibilityChanged(changedView: View,visibility: Int) {
        super.onVisibilityChanged(changedView,visibility)
        if(visibility==VISIBLE && playing)invalidate()
    }
}
