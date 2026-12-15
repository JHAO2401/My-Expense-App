package com.example.myexpenseapp.ui.components

import android.content.Context
import android.graphics.Canvas
import android.graphics.Movie
import android.os.SystemClock
import android.view.View
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.net.Uri
import android.os.Build
import android.widget.ImageView
import android.widget.VideoView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import java.io.File

/** Show a custom card image or animation. */
@Composable
fun WalletCardMedia(
    path: String?,
    mimeType: String?,
    modifier: Modifier = Modifier,
    playbackEnabled: Boolean = true
) {
    if (path.isNullOrBlank()) return
    val file = remember(path) { File(path) }
    if (!file.exists()) return
    val shouldPlay by rememberUpdatedState(playbackEnabled)

    when {
        mimeType?.startsWith("video/") == true -> key(path) {
            var videoView: VideoView? = null
            AndroidView(
                modifier = modifier,
                factory = { viewContext ->
                    VideoView(viewContext).apply {
                        videoView = this
                        setVideoURI(Uri.fromFile(file))
                        setOnPreparedListener { player ->
                            player.isLooping = true
                            player.setVolume(0f, 0f)
                            if (shouldPlay) start()
                        }
                    }
                },
                update = { view -> if (shouldPlay) view.start() else view.pause() }
            )
            DisposableEffect(path) {
                onDispose { videoView?.stopPlayback() }
            }
        }

        mimeType == "image/gif" && Build.VERSION.SDK_INT >= 28 -> key(path) {
            var imageView: ImageView? = null
            AndroidView(
                modifier = modifier,
                factory = { viewContext ->
                    ImageView(viewContext).apply {
                        imageView = this
                        scaleType = ImageView.ScaleType.CENTER_CROP
                        val drawable = runCatching { ImageDecoder.decodeDrawable(ImageDecoder.createSource(file)) }.getOrNull()
                        setImageDrawable(drawable)
                        (drawable as? AnimatedImageDrawable)?.let {
                            it.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
                            if (shouldPlay) it.start()
                        }
                    }
                },
                update = { view ->
                    (view.drawable as? AnimatedImageDrawable)?.let {
                        if (shouldPlay) it.start() else it.stop()
                    }
                }
            )
            DisposableEffect(path) {
                onDispose { (imageView?.drawable as? AnimatedImageDrawable)?.stop() }
            }
        }

        mimeType == "image/gif" -> key(path) {
            AndroidView(
                modifier = modifier,
                factory = { LegacyGifView(it, file) },
                update = { it.animationEnabled = shouldPlay }
            )
        }

        else -> key(path, mimeType) {
            AndroidView(
                modifier = modifier,
                factory = { viewContext ->
                    ImageView(viewContext).apply {
                        scaleType = ImageView.ScaleType.CENTER_CROP
                        if (mimeType == "image/gif") {
                            setImageBitmap(BitmapFactory.decodeFile(file.absolutePath))
                        } else {
                            setImageURI(Uri.fromFile(file))
                        }
                    }
                }
            )
        }
    }
}

@Suppress("DEPRECATION")
private class LegacyGifView(context: Context, file: File) : View(context) {
    private val movie = file.inputStream().use { Movie.decodeStream(it) }
    private val startedAt = SystemClock.uptimeMillis()
    var animationEnabled: Boolean = true
        set(value) {
            if (field == value) return
            field = value
            if (value) invalidate()
        }

    init { setLayerType(LAYER_TYPE_SOFTWARE, null) }

    /** Draw the current animation frame. */
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val animation = movie ?: return
        if (animation.width() <= 0 || animation.height() <= 0) return
        val duration = animation.duration().takeIf { it > 0 } ?: 1000
        animation.setTime(((SystemClock.uptimeMillis() - startedAt) % duration).toInt())
        val scale = maxOf(width.toFloat() / animation.width(), height.toFloat() / animation.height())
        val checkpoint = canvas.save()
        canvas.translate((width - animation.width() * scale) / 2f, (height - animation.height() * scale) / 2f)
        canvas.scale(scale, scale)
        animation.draw(canvas, 0f, 0f)
        canvas.restoreToCount(checkpoint)
        if (animationEnabled && isAttachedToWindow && isShown) postInvalidateOnAnimation()
    }

    /** Update animation playback when visibility changes. */
    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        if (visibility == VISIBLE && animationEnabled) invalidate()
    }
}
