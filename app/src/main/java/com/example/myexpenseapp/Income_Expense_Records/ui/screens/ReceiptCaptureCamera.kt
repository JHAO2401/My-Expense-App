package com.example.myexpenseapp.ui.screens

import android.os.SystemClock
import android.util.Size
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FlashlightOff
import androidx.compose.material.icons.outlined.FlashlightOn
import androidx.compose.material3.Icon
import com.example.myexpenseapp.ui.components.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.myexpenseapp.ui.components.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.myexpenseapp.data.preferences.tr
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch

/** Keep the action used to capture a receipt photo. */
@Stable
internal class ReceiptCaptureController {
    var ready by mutableStateOf(false)
        internal set
    var capturing by mutableStateOf(false)
        internal set
    internal var shutter: (() -> Unit)? = null
    /** Request a photo from the receipt camera. */
    fun capture() { shutter?.invoke() }
}

/** One in-app camera: both shutters feed the same full-resolution crop/enhancement pipeline. */
@Composable
internal fun ReceiptCaptureCamera(
    controller: ReceiptCaptureController,
    active: Boolean, permission: Boolean, automatic: Boolean,
    onRequestPermission: () -> Unit, onPhoto: (ReceiptScanPage) -> Unit,
    onBusy: (Boolean) -> Unit, onError: () -> Unit, modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val executor = remember(context) { ContextCompat.getMainExecutor(context) }
    val scope = rememberCoroutineScope()
    val currentPhoto by rememberUpdatedState(onPhoto)
    val currentBusy by rememberUpdatedState(onBusy)
    val currentError by rememberUpdatedState(onError)
    val currentActive by rememberUpdatedState(active)
    val previewView = remember(context) {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FIT_CENTER
        }
    }
    val providerFuture = remember(context) { ProcessCameraProvider.getInstance(context) }
    val preview = remember { Preview.Builder().build() }
    val capture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
            .setJpegQuality(98)
            .setResolutionSelector(ResolutionSelector.Builder().setResolutionStrategy(
                ResolutionStrategy(Size(4032, 3024), ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER)
            ).build()).build()
    }
    val zoom = rememberSaveable(saver = ReceiptCameraZoomState.Saver) { ReceiptCameraZoomState() }
    val gate = remember { ReceiptAutoCaptureGate() }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var streaming by remember { mutableStateOf(false) }
    var outline by remember { mutableStateOf<List<Offset>?>(null) }
    var torch by remember { mutableStateOf(false) }
    var scanHint by remember { mutableStateOf(tr("Point at the receipt", "对准收据")) }
    var alive by remember { mutableStateOf(true) }

    fun takePhoto() {
        if (!controller.ready || controller.capturing || !currentActive ||
            !owner.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)) return
        controller.capturing = true
        controller.ready = false
        currentBusy(true)
        gate.captured()
        val framing = receiptCaptureFraming(previewView, 1f, outline)
        capture.targetRotation = previewView.display?.rotation ?: android.view.Surface.ROTATION_0
        try {
            capture.takePicture(executor, object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    if (!alive) { image.close(); return }
                    scope.launch(start = CoroutineStart.UNDISPATCHED) {
                        var page: ReceiptScanPage? = null
                        try {
                            val result = saveCapturedReceipt(context, image, framing)
                            page = result
                            currentPhoto(result)
                            page = null
                        } catch (cancelled: CancellationException) { throw cancelled }
                        catch (_: Exception) { if (alive) currentError() }
                        finally {
                            page?.deleteTemporaryFiles()
                            image.close()
                            controller.capturing = false
                            controller.ready = alive && currentActive && streaming && camera != null
                            if (alive) currentBusy(false)
                        }
                    }
                }
                override fun onError(exception: ImageCaptureException) {
                    controller.capturing = false
                    controller.ready = alive && currentActive && streaming && camera != null
                    if (alive) { currentBusy(false); currentError() }
                }
            })
        } catch (_: Exception) {
            controller.capturing = false
            controller.ready = streaming && camera != null
            currentBusy(false)
            currentError()
        }
    }

    DisposableEffect(controller) {
        alive = true
        controller.shutter = ::takePhoto
        onDispose { alive = false; controller.shutter = null; controller.ready = false; controller.capturing = false }
    }
    // The shutter must see the newest crop, callbacks, and readiness after every recomposition.
    androidx.compose.runtime.SideEffect { controller.shutter = ::takePhoto }
    DisposableEffect(active, permission, owner) {
        var attached = true
        var provider: ProcessCameraProvider? = null
        val observer = Observer<PreviewView.StreamState> { state ->
            streaming = state == PreviewView.StreamState.STREAMING
            controller.ready = attached && active && !controller.capturing && streaming && camera != null
        }
        previewView.previewStreamState.observe(owner, observer)
        if (active && permission) providerFuture.addListener({
            if (attached) try {
                val ready = providerFuture.get()
                provider = ready
                preview.setSurfaceProvider(previewView.surfaceProvider)
                camera = ready.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, capture)
                controller.ready = streaming && !controller.capturing
            } catch (_: Exception) { currentError() }
        }, executor)
        onDispose {
            attached = false
            previewView.previewStreamState.removeObserver(observer)
            camera?.cameraControl?.enableTorch(false)
            provider?.unbind(preview, capture)
            camera = null; streaming = false; outline = null; torch = false; controller.ready = false
        }
    }
    Box(modifier.fillMaxSize()) {
        if (permission) {
            AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize().semantics { contentDescription = tr("Receipt camera preview", "收据相机预览") })
            ReceiptDetectionOverlay(
                preview = previewView, active = active && streaming && !controller.capturing,
                modifier = Modifier.fillMaxSize(),
                onOutline = { outline = it },
                onCaptureCandidate = { found, readable ->
                    if (automatic && controller.ready && !controller.capturing) {
                        val corners = found?.flatMap { listOf(it.x, it.y) }?.toFloatArray()
                        scanHint = when {
                            gate.awaitingNewPage -> tr("Captured · Remove the page for the next scan", "已拍摄 · 移开这页后可自动拍下一页")
                            corners == null -> tr("Point at the receipt", "对准收据")
                            corners.any { it !in .01f.. .99f } -> tr("Move back to fit all four edges", "稍微后退，让四条纸边完整入镜")
                            !readable -> tr("Move closer or tap to focus", "靠近一点或点击文字对焦")
                            else -> tr("Hold still · Auto capture", "保持稳定 · 即将自动拍摄")
                        }
                        if (gate.update(corners, readable, SystemClock.elapsedRealtime())) takePhoto()
                    }
                }
            )
            if (automatic && active && !controller.capturing) Surface(
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 54.dp, start = 12.dp, end = 12.dp),
                shape = RoundedCornerShape(12.dp), color = Color.Black, contentColor = Color.White
            ) { Text(scanHint, Modifier.padding(horizontal = 12.dp, vertical = 8.dp), style = MaterialTheme.typography.labelMedium) }
            ReceiptCameraZoom(camera, previewView, active && !controller.capturing, zoom, Modifier.align(Alignment.BottomCenter).padding(10.dp))
            if (camera?.cameraInfo?.hasFlashUnit() == true) IconButton(
                onClick = { torch = !torch; camera?.cameraControl?.enableTorch(torch) },
                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)
            ) { Icon(if (torch) Icons.Outlined.FlashlightOn else Icons.Outlined.FlashlightOff, contentDescription = tr("Flashlight", "手电筒")) }
        } else TextButton(onClick = onRequestPermission, modifier = Modifier.align(Alignment.Center)) {
            Text(tr("Enable camera", "启用相机"))
        }
    }
}
