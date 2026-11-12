package com.example.myexpenseapp.ui.components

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
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import java.io.File

@Composable
fun WalletCardMedia(path: String?, mimeType: String?, modifier: Modifier = Modifier) {
    if (path.isNullOrBlank()) return
    val file = remember(path) { File(path) }
    if (!file.exists()) return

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
                            start()
                        }
                    }
                }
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
                        val drawable = ImageDecoder.decodeDrawable(ImageDecoder.createSource(file))
                        setImageDrawable(drawable)
                        (drawable as? AnimatedImageDrawable)?.let {
                            it.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
                            it.start()
                        }
                    }
                }
            )
            DisposableEffect(path) {
                onDispose { (imageView?.drawable as? AnimatedImageDrawable)?.stop() }
            }
        }

        else -> AndroidView(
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
