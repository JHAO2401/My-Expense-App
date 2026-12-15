package com.example.myexpenseapp.ui.screens

import com.example.myexpenseapp.ui.components.Button
import com.example.myexpenseapp.ui.components.OutlinedButton

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.CameraController
import androidx.camera.core.ImageAnalysis
import androidx.camera.mlkit.vision.MlKitAnalyzer
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.myexpenseapp.data.preferences.tr
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.util.concurrent.atomic.AtomicBoolean

/** Create a QR code for the account email. */
internal fun createFriendQrBitmap(email: String, size: Int = 720): Bitmap? = runCatching {
    val payload = Uri.Builder()
        .scheme("myexpense")
        .authority("friend")
        .appendQueryParameter("email", email)
        .build()
        .toString()
    val matrix = QRCodeWriter().encode(
        payload,
        BarcodeFormat.QR_CODE,
        size,
        size,
        mapOf(EncodeHintType.MARGIN to 1)
    )
    Bitmap.createBitmap(size, size, Bitmap.Config.RGB_565).apply {
        for (x in 0 until size) {
            for (y in 0 until size) {
                setPixel(x, y, if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
            }
        }
    }
}.getOrNull()

/** Read an email from a friend QR code. */
internal fun parseFriendQrEmail(rawValue: String): String? = runCatching {
    Uri.parse(rawValue).takeIf { it.scheme == "myexpense" && it.authority == "friend" }
        ?.getQueryParameter("email")
        ?.takeIf { it.isNotBlank() }
}.getOrNull()

/** Show the user's account QR code. */
@Composable
internal fun MyFriendQrDialog(user: com.example.myexpenseapp.data.entity.AppUser, onClose: () -> Unit) {
    val bitmap = remember(user.email) { createFriendQrBitmap(user.email) }
    com.example.myexpenseapp.ui.components.AppAlertDialog(
        onDismissRequest = onClose,
        title = { Text(tr("My QR", "我的二维码")) },
        text = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(user.name, style = MaterialTheme.typography.titleMedium)
                if (bitmap != null) Surface(color = Color.White, shape = RoundedCornerShape(16.dp)) {
                    Image(bitmap.asImageBitmap(), tr("My friend QR code", "我的好友二维码"),
                        Modifier.size(220.dp).padding(12.dp))
                }
                Text(user.email, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(tr("Friends can scan this to send you a request.", "好友扫描后，可以向你发送申请。"),
                    style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { com.example.myexpenseapp.ui.components.Button(onClick = onClose) { Text(tr("Done", "完成")) } }
    )
}

/** Scan a friend's account QR code. */
@Composable
internal fun FriendQrScannerScreen(
    onBack: () -> Unit,
    onQrRead: (String) -> Unit
) {
    HideFloatingNavigation()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var permissionGranted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    val scanHandled = remember { AtomicBoolean(false) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        permissionGranted = granted
    }
    val cameraController = remember(context) {
        LifecycleCameraController(context).apply {
            setEnabledUseCases(CameraController.IMAGE_ANALYSIS)
        }
    }
    val barcodeScanner = remember {
        BarcodeScanning.getClient(
            BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
        )
    }

    LaunchedEffect(Unit) {
        if (!permissionGranted) permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    DisposableEffect(barcodeScanner) { onDispose { barcodeScanner.close() } }
    DisposableEffect(cameraController, lifecycleOwner, permissionGranted, barcodeScanner) {
        if (permissionGranted) {
            cameraController.bindToLifecycle(lifecycleOwner)
            cameraController.setImageAnalysisAnalyzer(
                ContextCompat.getMainExecutor(context),
                MlKitAnalyzer(
                    listOf(barcodeScanner),
                    ImageAnalysis.COORDINATE_SYSTEM_VIEW_REFERENCED,
                    ContextCompat.getMainExecutor(context)
                ) { result ->
                    val rawValue = result?.getValue(barcodeScanner)?.firstOrNull()?.rawValue
                    if (!rawValue.isNullOrBlank() && scanHandled.compareAndSet(false, true)) {
                        onQrRead(rawValue)
                    }
                }
            )
        }
        onDispose {
            cameraController.clearImageAnalysisAnalyzer()
            cameraController.unbind()
        }
    }


    BackHandler(onBack = onBack)
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (permissionGranted) AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { viewContext -> PreviewView(viewContext).apply {
                scaleType = PreviewView.ScaleType.FILL_CENTER
                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                controller = cameraController
            } }
        )
        FriendQrScannerOverlay(permissionGranted, onBack,
            onAllowCamera = { permissionLauncher.launch(Manifest.permission.CAMERA) })
    }
}

/** Pure camera overlay: the frame stays above the instructions and clear of system bars. */
@Composable
internal fun FriendQrScannerOverlay(
    permissionGranted: Boolean, onBack: () -> Unit, onAllowCamera: () -> Unit = {}
) {
    com.example.myexpenseapp.ui.theme.LedgerSystemBars(dark = true)
    var frame by remember { mutableStateOf(Rect.Zero) }
    val accent = Color(0xFF9DC9B6)
    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            val shade = Color.Black.copy(alpha = .56f)
            if (frame == Rect.Zero) drawRect(shade)
            else {
                drawRect(shade, size = Size(size.width, frame.top))
                drawRect(shade, Offset(0f, frame.bottom), Size(size.width, (size.height - frame.bottom).coerceAtLeast(0f)))
                drawRect(shade, Offset(0f, frame.top), Size(frame.left, frame.height))
                drawRect(shade, Offset(frame.right, frame.top), Size((size.width - frame.right).coerceAtLeast(0f), frame.height))
            }
        }
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 24.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)) {
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                val side = minOf(maxWidth - 12.dp, maxHeight - 24.dp, 280.dp).coerceAtLeast(1.dp)
                Box(Modifier.size(side).testTag("friend-qr-frame")
                    .onGloballyPositioned { frame = it.boundsInRoot() }, contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        val inset = 2.dp.toPx()
                        val corner = 28.dp.toPx().coerceAtMost(size.minDimension / 4f)
                        val left = inset; val top = inset; val right = size.width - inset; val bottom = size.height - inset
                        drawRoundRect(Color.White.copy(alpha = .25f), Offset(left,top),
                            Size(right-left,bottom-top), CornerRadius(12.dp.toPx()), style = Stroke(1.dp.toPx()))
                        val path = Path().apply {
                            moveTo(left, top+corner); lineTo(left,top+8.dp.toPx()); quadraticTo(left,top,left+8.dp.toPx(),top); lineTo(left+corner,top)
                            moveTo(right-corner,top); lineTo(right-8.dp.toPx(),top); quadraticTo(right,top,right,top+8.dp.toPx()); lineTo(right,top+corner)
                            moveTo(right,bottom-corner); lineTo(right,bottom-8.dp.toPx()); quadraticTo(right,bottom,right-8.dp.toPx(),bottom); lineTo(right-corner,bottom)
                            moveTo(left+corner,bottom); lineTo(left+8.dp.toPx(),bottom); quadraticTo(left,bottom,left,bottom-8.dp.toPx()); lineTo(left,bottom-corner)
                        }
                        drawPath(path, accent, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
                    }
                    if (!permissionGranted) Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Outlined.CameraAlt, null, Modifier.size(36.dp), tint = accent)
                        Text(tr("Enable your camera", "开启相机"), color = Color.White, textAlign = TextAlign.Center)
                    }
                }
            }
            Surface(Modifier.fillMaxWidth().testTag("friend-qr-instructions"), shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface, contentColor = MaterialTheme.colorScheme.onSurface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Outlined.QrCodeScanner, null, Modifier.size(22.dp), tint = accent)
                        Text(tr("Scan friend's QR", "扫描好友二维码"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    }
                    Text(if (permissionGranted) tr("Place the QR code inside the square frame.", "将好友二维码对准中间的方框。")
                        else tr("Allow camera access to scan your friend's QR.", "允许使用相机后，即可扫描好友二维码。"),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (!permissionGranted) Button(onClick = onAllowCamera,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                        shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text(tr("Allow camera", "允许相机权限"))
                    }
                    OutlinedButton(onClick = onBack, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("cancel-friend-qr")) {
                        Text(tr("Cancel", "取消"))
                    }
                }
            }
        }
    }
}
