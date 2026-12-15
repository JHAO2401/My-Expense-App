package com.example.myexpenseapp.ui.screens

import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import android.os.SystemClock
import android.util.Size
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.mlkit.vision.MlKitAnalyzer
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
import com.example.myexpenseapp.ui.components.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.myexpenseapp.data.preferences.tr
import com.google.mlkit.vision.barcode.BarcodeScanning

/** CameraX exists only in QR/barcode mode; receipt capture belongs exclusively to the document scanner. */
@Composable
internal fun ReceiptCodeCamera(
    active: Boolean, permission: Boolean, onRequestPermission: () -> Unit,
    onCode: (String) -> Unit, onError: () -> Unit, modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val executor = remember(context) { ContextCompat.getMainExecutor(context) }
    val currentCode by rememberUpdatedState(onCode)
    val currentError by rememberUpdatedState(onError)
    val previewView = remember(context) { PreviewView(context).apply { implementationMode = PreviewView.ImplementationMode.COMPATIBLE; scaleType = PreviewView.ScaleType.FIT_CENTER } }
    val providerFuture = remember(context) { ProcessCameraProvider.getInstance(context) }
    val preview = remember { Preview.Builder().build() }
    val analysis = remember { ImageAnalysis.Builder()
        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
        .setResolutionSelector(ResolutionSelector.Builder().setResolutionStrategy(
            ResolutionStrategy(Size(1280, 960), ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER)
        ).build()).build() }
    val deliveryGate = remember { ReceiptCodeDeliveryGate() }
    val zoom = rememberSaveable(saver = ReceiptCameraZoomState.Saver) { ReceiptCameraZoomState() }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var torch by remember { mutableStateOf(false) }

    DisposableEffect(active, permission, owner) {
        var attached = true
        var provider: ProcessCameraProvider? = null
        val scanner = if (active && permission) BarcodeScanning.getClient() else null
        if (scanner != null) providerFuture.addListener({
            if (attached) try {
                val ready = providerFuture.get()
                provider = ready
                analysis.setAnalyzer(executor, MlKitAnalyzer(listOf(scanner), ImageAnalysis.COORDINATE_SYSTEM_ORIGINAL, executor) { result ->
                    val code = result.getValue(scanner)?.firstNotNullOfOrNull { receiptCode(it.url?.url ?: it.rawValue) }
                    if (attached) deliveryGate.accept(code, SystemClock.elapsedRealtime())?.let(currentCode)
                })
                preview.setSurfaceProvider(previewView.surfaceProvider)
                camera = ready.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
            } catch (_: Exception) { currentError() }
        }, executor)
        onDispose {
            attached = false
            analysis.clearAnalyzer()
            camera?.cameraControl?.enableTorch(false)
            provider?.unbind(preview, analysis)
            camera = null; torch = false
            scanner?.close()
        }
    }
    Box(modifier.fillMaxSize()) {
        if (permission && active) {
            AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
            ReceiptCameraZoom(camera, previewView, camera != null, zoom, Modifier.align(Alignment.BottomCenter).padding(10.dp))
            if (camera?.cameraInfo?.hasFlashUnit() == true) IconButton(
                onClick = { torch = !torch; camera?.cameraControl?.enableTorch(torch) },
                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)
            ) { Icon(if (torch) Icons.Outlined.FlashlightOn else Icons.Outlined.FlashlightOff, contentDescription = tr("Flashlight", "手电筒")) }
        } else if (!permission) TextButton(onClick = onRequestPermission, modifier = Modifier.align(Alignment.Center)) { Text(tr("Enable code camera", "启用扫码相机")) }
    }
}
