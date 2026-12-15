package com.example.myexpenseapp.ui.screens

import android.annotation.SuppressLint
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import androidx.camera.core.Camera
import androidx.camera.core.FocusMeteringAction
import java.util.concurrent.TimeUnit
import androidx.camera.core.ZoomState
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.example.myexpenseapp.ui.components.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.myexpenseapp.data.preferences.tr
import java.util.Locale

/** Track the selected receipt camera zoom. */
@Stable
internal class ReceiptCameraZoomState(initial: Float = 1f) {
    var requested by mutableFloatStateOf(initial.coerceIn(.1f, 15f))
    var nativeMinimum by mutableFloatStateOf(1f)
    var nativeMaximum by mutableFloatStateOf(1f)
    var nativeRatio by mutableFloatStateOf(1f)
    val maximum: Float get() = minOf(15f, nativeMaximum).coerceAtLeast(nativeMinimum)
    companion object {
        val Saver = Saver<ReceiptCameraZoomState, Float>(save = { it.requested }, restore = { ReceiptCameraZoomState(it) })
    }
}

/** Control zoom while scanning a receipt. */
@SuppressLint("ClickableViewAccessibility")
@Composable
internal fun ReceiptCameraZoom(
    camera: Camera?, preview: PreviewView, enabled: Boolean, state: ReceiptCameraZoomState,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentEnabled by rememberUpdatedState(enabled)
    val maximum = state.maximum

    fun request(value: Float) {
        if (!currentEnabled || camera == null) return
        val limit = state.maximum
        state.requested = value.coerceIn(state.nativeMinimum, limit)
        camera.cameraControl.setZoomRatio(state.requested.coerceIn(state.nativeMinimum, state.nativeMaximum))
    }
    DisposableEffect(camera, preview, lifecycleOwner) {
        camera?.cameraInfo?.zoomState?.value?.let {
            state.nativeMinimum = it.minZoomRatio
            state.nativeMaximum = it.maxZoomRatio
            state.nativeRatio = it.zoomRatio
            val limit = state.maximum
            state.requested = state.requested.coerceIn(state.nativeMinimum, limit)
            camera.cameraControl.setZoomRatio(state.requested.coerceIn(state.nativeMinimum, state.nativeMaximum))
        }
        val observer = Observer<ZoomState> {
            state.nativeRatio = it.zoomRatio
            state.nativeMinimum = it.minZoomRatio
            state.nativeMaximum = it.maxZoomRatio
        }
        camera?.cameraInfo?.zoomState?.observe(lifecycleOwner, observer)
        var gestureRatio = state.requested
        var downX = 0f
        var downY = 0f
        var dragged = false
        var pinched = false
        val touchSlop = 12 * preview.resources.displayMetrics.density
        val detector = ScaleGestureDetector(preview.context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
                gestureRatio = state.requested
                pinched = true
                return currentEnabled
            }
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                val limit = state.maximum
                gestureRatio = (gestureRatio * detector.scaleFactor).coerceIn(state.nativeMinimum, limit)
                request(gestureRatio)
                return true
            }
        })
        preview.setOnTouchListener { view, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> { downX = event.x; downY = event.y; dragged = false; pinched = false }
                MotionEvent.ACTION_POINTER_DOWN -> pinched = true
                MotionEvent.ACTION_MOVE -> if (kotlin.math.hypot(event.x - downX, event.y - downY) > touchSlop) dragged = true
            }
            if (currentEnabled) detector.onTouchEvent(event)
            if (event.actionMasked == MotionEvent.ACTION_UP && !detector.isInProgress) {
                view.performClick()
                if (currentEnabled && !dragged && !pinched && camera != null) {
                    val point = preview.meteringPointFactory.createPoint(event.x, event.y)
                    runCatching {
                        camera.cameraControl.startFocusAndMetering(
                            FocusMeteringAction.Builder(point, FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE)
                                .setAutoCancelDuration(3, TimeUnit.SECONDS).build()
                        )
                    }
                }
            }
            true
        }
        onDispose {
            camera?.cameraInfo?.zoomState?.removeObserver(observer)
            preview.setOnTouchListener(null)
        }
    }
    if (camera != null && maximum > state.nativeMinimum) {
        ReceiptZoomBar(state.requested, state.nativeMinimum, maximum, enabled, ::request, modifier)
    }
}

/** Choose the next available camera zoom level. */
internal fun nextReceiptZoomPreset(ratio: Float, minimum: Float, maximum: Float): Float {
    val levels = listOf(1f, 2f, 5f, 15f).filter { it in minimum..maximum }
    return levels.firstOrNull { it > ratio + 0.05f } ?: levels.firstOrNull() ?: minimum
}

/** Format the camera zoom ratio for display. */
internal fun receiptZoomLabel(ratio: Float): String =
    if (kotlin.math.abs(ratio - ratio.toInt()) < 0.05f) ratio.toInt().toString() + "×"
    else String.format(Locale.ROOT, "%.1f×", ratio)

/** Show the camera zoom controls. */
@Composable
internal fun ReceiptZoomBar(
    ratio: Float, minimum: Float, maximum: Float, enabled: Boolean, onZoom: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(modifier, color = Color.Black, contentColor = Color.White, shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                receiptZoomLabel(ratio),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.semantics { contentDescription = tr("Current camera zoom", "当前相机倍率") }
            )
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Slider(
                    value = ratio.coerceIn(minimum, maximum), onValueChange = { onZoom(it.coerceIn(minimum, maximum)) },
                    valueRange = minimum..maximum, enabled = enabled && maximum > minimum,
                    modifier = Modifier.weight(1f).semantics { contentDescription = tr("Camera zoom", "相机缩放") }
                )
                TextButton(
                    onClick = { onZoom(nextReceiptZoomPreset(ratio, minimum, maximum)) }, enabled = enabled,
                    modifier = Modifier.semantics { contentDescription = tr("Change camera zoom preset", "切换相机倍率") }
                ) { Text(if (kotlin.math.abs(ratio - 1f) < .05f) tr("Default", "默认") else receiptZoomLabel(ratio), color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.labelMedium) }
            }
        }
    }
}

@androidx.compose.ui.tooling.preview.Preview(widthDp = 360, heightDp = 100)
@Composable
private fun ReceiptZoomBarPreview() {
    com.example.myexpenseapp.ui.theme.MyExpenseAppTheme(darkTheme = true) {
        ReceiptZoomBar(1f, 1f, 15f, true, {})
    }
}
