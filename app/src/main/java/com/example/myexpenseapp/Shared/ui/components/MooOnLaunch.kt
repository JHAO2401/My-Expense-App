package com.example.myexpenseapp.ui.components

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.activity.ComponentActivity
import androidx.core.animation.doOnEnd
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.doOnPreDraw
import com.example.myexpenseapp.R
import kotlin.math.roundToInt

internal const val MooOnLaunchTag = "moo-on-launch"

/** Continue the system splash in place; resuming an existing Activity never replays it. */
internal fun ComponentActivity.installMooOnLaunch(restored: Boolean) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        splashScreen.setOnExitAnimationListener { splash ->
            val logo=splash.iconView
            if (restored || isFinishing || isDestroyed) splash.remove()
            else if (logo==null) {splash.remove();showMooOnLaunchOverlay()}
            else playMooOnLaunch(splash,logo) {splash.remove()}
        }
    } else if (!restored) {
        showMooOnLaunchOverlay()
    }
}

/** Android 8–11 use the same artwork, size and animation over the already loading app. */
internal fun ComponentActivity.showMooOnLaunchOverlay(): View {
    val root=findViewById<ViewGroup>(android.R.id.content)
    root.findViewWithTag<View>(MooOnLaunchTag)?.let {return it}
    val overlay=FrameLayout(this).apply {
        tag=MooOnLaunchTag
        setBackgroundColor(ContextCompat.getColor(context,R.color.moo_on_cream))
        isClickable=true
        isFocusable=true
    }
    val logo=ImageView(this).apply {
        setImageResource(R.drawable.moo_on_logo)
        contentDescription=getString(R.string.app_name)
        scaleType=ImageView.ScaleType.FIT_CENTER
    }
    val size=(184*resources.displayMetrics.density).roundToInt()
    overlay.addView(logo,FrameLayout.LayoutParams(size,size,Gravity.CENTER))
    root.addView(overlay,ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.MATCH_PARENT))
    overlay.doOnPreDraw {playMooOnLaunch(overlay,logo) {root.removeView(overlay)}}
    return overlay
}

private fun ComponentActivity.playMooOnLaunch(container: View,logo: View,onFinished: ()->Unit) {
    if (!ValueAnimator.areAnimatorsEnabled()) {onFinished();return}
    val bars=WindowCompat.getInsetsController(window,window.decorView)
    val lightStatus=bars.isAppearanceLightStatusBars
    val lightNavigation=bars.isAppearanceLightNavigationBars
    bars.isAppearanceLightStatusBars=true
    bars.isAppearanceLightNavigationBars=true
    container.isClickable=true
    val lift=10*container.resources.displayMetrics.density
    val greet=AnimatorSet().apply {
        playTogether(
            ObjectAnimator.ofFloat(logo,View.SCALE_X,1f,1.12f,1.04f),
            ObjectAnimator.ofFloat(logo,View.SCALE_Y,1f,1.12f,1.04f),
            ObjectAnimator.ofFloat(logo,View.ROTATION,0f,-3f,1f,0f),
            ObjectAnimator.ofFloat(logo,View.TRANSLATION_Y,0f,-lift,0f)
        )
        duration=620
        interpolator=AccelerateDecelerateInterpolator()
    }
    val pause=ObjectAnimator.ofFloat(logo,View.ALPHA,1f,1f).apply {duration=180}
    val reveal=ObjectAnimator.ofFloat(container,View.ALPHA,1f,0f).apply {duration=200}
    val animation=AnimatorSet().apply {playSequentially(greet,pause,reveal)}
    val detach=object : View.OnAttachStateChangeListener {
        override fun onViewAttachedToWindow(view: View) = Unit
        override fun onViewDetachedFromWindow(view: View) {animation.cancel()}
    }
    container.addOnAttachStateChangeListener(detach)
    animation.doOnEnd {
        container.removeOnAttachStateChangeListener(detach)
        if (!isDestroyed) {
            bars.isAppearanceLightStatusBars=lightStatus
            bars.isAppearanceLightNavigationBars=lightNavigation
        }
        onFinished()
    }
    animation.start()
}
