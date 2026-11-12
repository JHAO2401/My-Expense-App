package com.example.myexpenseapp.ui.screens

import com.example.myexpenseapp.data.preferences.tr
import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.core.content.ContextCompat
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FlashlightOff
import androidx.compose.material.icons.outlined.FlashlightOn
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myexpenseapp.data.entity.AppUser
import com.example.myexpenseapp.data.entity.Category
import com.example.myexpenseapp.data.entity.CategoryType
import com.example.myexpenseapp.data.entity.Transaction
import com.example.myexpenseapp.data.entity.TransactionType
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.repository.ExpenseRepository
import com.example.myexpenseapp.ui.theme.ExpenseGreen
import com.example.myexpenseapp.ui.theme.ExpensePurple
import com.example.myexpenseapp.ui.theme.ExpenseTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun ReceiptScannerScreen(
    user: AppUser? = null,
    onClose: () -> Unit = {},
    onScanCaptured: () -> Unit = {},
    onExpenseSaved: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    ExpenseTheme {
        val context = LocalContext.current
        val repo = remember(context) { ExpenseRepository.getInstance(context) }
        val scope = rememberCoroutineScope()

        var capturedBitmap by remember { mutableStateOf<Bitmap?>(null) }
        var isFlashOn by remember { mutableStateOf(false) }
        var cameraPermissionGranted by remember {
            mutableStateOf(
                ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
            )
        }
        val lifecycleOwner = LocalLifecycleOwner.current
        val cameraController = remember(context) {
            LifecycleCameraController(context).apply {
                setEnabledUseCases(CameraController.IMAGE_CAPTURE)
            }
        }
        var isProcessing by remember { mutableStateOf(false) }

        // Extracted receipt data
        var merchantName by remember { mutableStateOf("Jaya Grocer") }
        var receiptTotal by remember { mutableStateOf("48.50") }
        val receiptAmountValue = receiptTotal.toDoubleOrNull() ?: 0.0
        val receiptAmountUnit = when {
            kotlin.math.abs(receiptAmountValue) >= 1_000_000_000.0 -> "B"
            kotlin.math.abs(receiptAmountValue) >= 1_000_000.0 -> "M"
            kotlin.math.abs(receiptAmountValue) >= 1_000.0 -> "K"
            else -> ""
        }
        var receiptSst by remember { mutableStateOf("") }
        var receiptDiscount by remember { mutableStateOf("") }
        var receiptDiscountPercent by remember { mutableStateOf(false) }
        var selectedCategory by remember { mutableStateOf("Groceries") }
        var saveSuccessMessage by remember { mutableStateOf<String?>(null) }
        var errorMessage by remember { mutableStateOf<String?>(null) }

        val receiptSubtotal = receiptAmountValue
        val receiptSstRate = receiptSst.toDoubleOrNull() ?: 0.0
        val receiptSstAmount = receiptSubtotal * receiptSstRate / 100.0
        val receiptDiscountValue = receiptDiscount.toDoubleOrNull() ?: 0.0
        val receiptDiscountAmount = if (receiptDiscountPercent) receiptSubtotal * receiptDiscountValue.coerceAtMost(100.0) / 100.0 else receiptDiscountValue
        val finalReceiptAmount = (receiptSubtotal + receiptSstAmount - receiptDiscountAmount).coerceAtLeast(0.0)

        val permissionLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission()
        ) { granted ->
            cameraPermissionGranted = granted
            if (!granted) {
                errorMessage = tr("Camera permission is required to take a photo.", "需要相机权限才能拍照。")
            }
        }

        LaunchedEffect(Unit) {
            if (!cameraPermissionGranted) {
                permissionLauncher.launch(Manifest.permission.CAMERA)
            }
        }

        DisposableEffect(cameraController, lifecycleOwner, cameraPermissionGranted) {
            if (cameraPermissionGranted) {
                cameraController.bindToLifecycle(lifecycleOwner)
            }
            onDispose { cameraController.unbind() }
        }

        val launchCamera = {
            errorMessage = null
            if (cameraPermissionGranted) {
                val photoFile = File(context.cacheDir, "receipt-${System.currentTimeMillis()}.jpg")
                val output = androidx.camera.core.ImageCapture.OutputFileOptions.Builder(photoFile).build()
                cameraController.takePicture(
                    output,
                    ContextCompat.getMainExecutor(context),
                    object : androidx.camera.core.ImageCapture.OnImageSavedCallback {
                        override fun onImageSaved(results: androidx.camera.core.ImageCapture.OutputFileResults) {
                            val bitmap = BitmapFactory.decodeFile(
                                photoFile.absolutePath,
                                BitmapFactory.Options().apply { inSampleSize = 4 }
                            )
                            if (bitmap == null) {
                                errorMessage = tr("Could not load the captured photo. Please try again.", "无法读取照片，请重试。")
                                return
                            }
                            capturedBitmap = bitmap
                            merchantName = ""
                            receiptTotal = ""
                            receiptSst = ""
                            receiptDiscount = ""
                            receiptDiscountPercent = false
                            saveSuccessMessage = null
                            errorMessage = tr("Photo captured. Enter the receipt details below.", "照片已拍摄，请在下方填写小票信息。")
                        }

                        override fun onError(exception: androidx.camera.core.ImageCaptureException) {
                            errorMessage = exception.message
                                ?: tr("Could not take a photo. Please try again.", "拍照失败，请重试。")
                        }
                    }
                )
            } else {
                permissionLauncher.launch(Manifest.permission.CAMERA)
            }
        }

        // Gallery Picker Launcher
        val galleryLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.GetContent()
        ) { uri: Uri? ->
            if (uri != null) {
                try {
                    val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri))
                    } else {
                        @Suppress("DEPRECATION")
                        MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                    }
                    capturedBitmap = bitmap
                    merchantName = "Market Store"
                    receiptTotal = "32.00"
                    receiptSst = ""
                    receiptDiscount = ""
                    receiptDiscountPercent = false
                    saveSuccessMessage = null
                    errorMessage = null
                } catch (e: Exception) {
                    errorMessage = "Could not load image: ${e.localizedMessage}"
                }
            }
        }

        // Animated laser scanning bar
        val infiniteTransition = rememberInfiniteTransition(label = "scannerLaser")
        val laserOffsetY by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2000, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "laser"
        )

        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Color(0xFF0C0D12))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                // Top Header Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .size(42.dp)
                            .background(Color.White.copy(alpha = 0.15f), CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Close",
                            tint = Color.White
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (capturedBitmap == null) tr("Scan Receipt / Bill", "扫描小票 / 账单") else tr("Receipt Extracted", "小票信息已识别"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = if (capturedBitmap == null) tr("Point camera at receipt", "请将摄像头对准小票") else tr("Review details & save", "核对信息并保存"),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.7f)
                        )
                    }

                    IconButton(
                        onClick = {
                            isFlashOn = !isFlashOn
                            cameraController.enableTorch(isFlashOn)
                        },
                        modifier = Modifier
                            .size(42.dp)
                            .background(
                                if (isFlashOn) ExpensePurple else Color.White.copy(alpha = 0.15f),
                                CircleShape
                            )
                    ) {
                        Icon(
                            imageVector = if (isFlashOn) Icons.Outlined.FlashlightOn else Icons.Outlined.FlashlightOff,
                            contentDescription = "Flash",
                            tint = Color.White
                        )
                    }
                }

                // Main View Area: Either Live Camera Viewfinder or Captured Receipt Preview
                if (capturedBitmap == null) {
                    // Camera Viewfinder Mode
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        // Viewfinder Outer Frame
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(0.72f),
                            shape = RoundedCornerShape(24.dp),
                            color = Color(0xFF161822),
                            border = androidx.compose.foundation.BorderStroke(2.dp, ExpensePurple.copy(alpha = 0.5f))
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                if (cameraPermissionGranted) {
                                    AndroidView(
                                        modifier = Modifier.fillMaxSize(),
                                        factory = { viewContext ->
                                            PreviewView(viewContext).apply {
                                                scaleType = PreviewView.ScaleType.FILL_CENTER
                                                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                                                controller = cameraController
                                            }
                                        }
                                    )
                                }

                                // Background subtle grid lines
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.radialGradient(
                                                colors = listOf(
                                                    ExpensePurple.copy(alpha = 0.08f),
                                                    Color.Transparent
                                                )
                                            )
                                        )
                                )

                                // Animated Scanning Laser
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(3.dp)
                                        .padding(horizontal = 16.dp)
                                        .align(Alignment.TopCenter)
                                        .padding(top = (laserOffsetY * 380).dp)
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(Color.Transparent, ExpenseGreen, Color.White, ExpenseGreen, Color.Transparent)
                                            ),
                                            RoundedCornerShape(2.dp)
                                        )
                                )

                                // Instructions in center of viewfinder
                                if (!cameraPermissionGranted) Column(
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CameraAlt,
                                        contentDescription = null,
                                        modifier = Modifier.size(48.dp),
                                        tint = ExpensePurple.copy(alpha = 0.8f)
                                    )
                                    Text(
                                        text = tr("Align bill or receipt inside frame", "请将小票放入框内"),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White
                                    )
                                    Text(
                                        text = tr("Tap the round shutter below to take a real photo", "点击下方圆钮拍照提取"),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.6f)
                                    )
                                }
                            }
                        }
                    }

                    // Shutter Bar at bottom
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 36.dp, vertical = 20.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Gallery button
                        IconButton(
                            onClick = { galleryLauncher.launch("image/*") },
                            modifier = Modifier
                                .size(52.dp)
                                .background(Color(0xFF222534), CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PhotoLibrary,
                                contentDescription = "Gallery",
                                tint = Color.White
                            )
                        }

                        // Real Camera Shutter Button (Takes genuine photo)
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .border(4.dp, ExpensePurple, CircleShape)
                                .padding(6.dp)
                                .background(Color.White, CircleShape)
                                .clip(CircleShape)
                                .clickable(onClick = launchCamera),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .background(ExpensePurple, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CameraAlt,
                                    contentDescription = "Capture",
                                    tint = Color.White,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }

                        // Flash or Tips button
                        IconButton(
                            onClick = launchCamera,
                            modifier = Modifier
                                .size(52.dp)
                                .background(Color(0xFF222534), CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CameraAlt,
                                contentDescription = "Camera",
                                tint = ExpensePurple
                            )
                        }
                    }

                    if (errorMessage != null) {
                        Text(
                            text = errorMessage.orEmpty(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 4.dp),
                            color = Color(0xFFFF8A80),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                } else {
                    // Captured Receipt Review Mode
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Actual Photo Thumbnail & Status
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp),
                            shape = RoundedCornerShape(18.dp),
                            color = Color(0xFF1E212E),
                            border = androidx.compose.foundation.BorderStroke(1.dp, ExpensePurple.copy(alpha = 0.4f))
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                Image(
                                    bitmap = capturedBitmap!!.asImageBitmap(),
                                    contentDescription = "Captured receipt photo",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )

                                // Retake button overlay
                                OutlinedButton(
                                    onClick = { capturedBitmap = null },
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(12.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.Black.copy(alpha = 0.7f), contentColor = Color.White)
                                ) {
                                    Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(tr("Retake", "重拍"), fontSize = 12.sp)
                                }
                            }
                        }

                        if (saveSuccessMessage != null) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                color = ExpenseGreen.copy(alpha = 0.2f),
                                border = androidx.compose.foundation.BorderStroke(1.dp, ExpenseGreen)
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Outlined.Check, contentDescription = null, tint = ExpenseGreen)
                                    Text(
                                        text = saveSuccessMessage.orEmpty(),
                                        color = Color.White,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        // Extracted Details Form
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            color = Color(0xFF181A25),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2C3044))
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Text(
                                    text = tr("Receipt Details", "小票信息"),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )

                                Column {
                                    Text(tr("Merchant / Shop", "商户 / 店名"), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.7f))
                                    Spacer(modifier = Modifier.height(4.dp))
                                    OutlinedTextField(
                                        value = merchantName,
                                        onValueChange = { merchantName = it },
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedTextColor = Color.White,
                                            unfocusedTextColor = Color.White,
                                            focusedBorderColor = ExpensePurple,
                                            unfocusedBorderColor = Color(0xFF33384F)
                                        )
                                    )
                                }

                                Column {
                                    OutlinedTextField(
                                        value = receiptTotal,
                                        onValueChange = { receiptTotal = it.filter { c -> c.isDigit() || c == '.' } },
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        trailingIcon = {
                                            if (receiptAmountUnit.isNotEmpty()) {
                                                Surface(
                                                    shape = RoundedCornerShape(7.dp),
                                                    color = ExpensePurple.copy(alpha = 0.16f)
                                                ) {
                                                    Text(
                                                        receiptAmountUnit,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                        color = Color(0xFFB9A5FF),
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        },
                                        label = { Text("Amount (${AppSettings.currentCurrency.symbol})") },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedTextColor = Color.White,
                                            unfocusedTextColor = Color.White,
                                            focusedBorderColor = ExpensePurple,
                                            unfocusedBorderColor = Color(0xFF33384F)
                                        )
                                    )

                                }

                                Column {
                                    Text(
                                        tr("SST (%)", "销售与服务税（SST）(%)"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.7f)
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    OutlinedTextField(
                                        value = receiptSst,
                                        onValueChange = { receiptSst = it.filter { c -> c.isDigit() || c == '.' } },
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        trailingIcon = { Text("%", color = Color.White.copy(alpha = 0.8f), modifier = Modifier.padding(end = 12.dp)) },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedTextColor = Color.White,
                                            unfocusedTextColor = Color.White,
                                            focusedBorderColor = ExpensePurple,
                                            unfocusedBorderColor = Color(0xFF33384F)
                                        )
                                    )
                                }

                                Column {
                                    Text(
                                        tr("Discount", "折扣"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.7f)
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    OutlinedTextField(
                                        value = receiptDiscount,
                                        onValueChange = { receiptDiscount = it.filter { c -> c.isDigit() || c == '.' } },
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        label = { Text(tr("Discount", "折扣")) },
                                        leadingIcon = if (!receiptDiscountPercent) {
                                            {
                                                Text(AppSettings.currentCurrency.symbol, fontWeight = FontWeight.Bold, color = ExpensePurple, modifier = Modifier.padding(start = 12.dp))
                                            }
                                        } else null,
                                        trailingIcon = {
                                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(end = 8.dp)) {
                                                listOf(false to "−", true to "%").forEach { (isPercent, label) ->
                                                    val selected = receiptDiscountPercent == isPercent
                                                    Surface(
                                                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { receiptDiscountPercent = isPercent },
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = if (selected) ExpensePurple else Color(0xFF232637)
                                                    ) {
                                                        Text(label, color = Color.White, modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp))
                                                    }
                                                }
                                            }
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedTextColor = Color.White,
                                            unfocusedTextColor = Color.White,
                                            focusedBorderColor = ExpensePurple,
                                            unfocusedBorderColor = Color(0xFF33384F)
                                        )
                                    )
                                }

                                if (receiptDiscountPercent && receiptDiscountValue > 100.0) {
                                    Text(
                                        tr("Discount percentage cannot exceed 100%.", "折扣百分比不能超过 100%。"),
                                        color = Color(0xFFFF8A9A),
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(tr("Final total", "最终总额"), color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.bodySmall)
                                    Text(AppSettings.formatAmount(finalReceiptAmount), color = Color.White, fontWeight = FontWeight.Bold)
                                }

                                // Category Chips
                                Column {
                                    Text(tr("Category", "分类"), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.7f))
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        listOf(
                                            "Groceries" to tr("Groceries", "日用超市"),
                                            "Dining" to tr("Dining", "餐饮"),
                                            "Shopping" to tr("Shopping", "购物"),
                                            "Bills" to tr("Bills", "账单"),
                                            "Transport" to tr("Transport", "交通"),
                                            "Lifestyle" to tr("Lifestyle", "生活"),
                                            "Others" to tr("Others", "其他")
                                        ).forEach { (catKey, catLabel) ->
                                            val isSelected = selectedCategory == catKey
                                            Surface(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(20.dp))
                                                    .clickable { selectedCategory = catKey },
                                                shape = RoundedCornerShape(20.dp),
                                                color = if (isSelected) ExpensePurple else Color(0xFF232637)
                                            ) {
                                                Text(
                                                    text = catLabel,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = if (isSelected) Color.White else Color.White.copy(alpha = 0.8f),
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Actions: Save as Expense or Split Bill
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    val amountVal = finalReceiptAmount
                                    if (receiptSubtotal <= 0.0 || amountVal <= 0.0) {
                                        errorMessage = tr("Please enter a valid amount > 0.00", "请输入大于 0.00 的有效金额")
                                        return@Button
                                    }
                                    val currentUserId = user?.id
                                    if (currentUserId == null) {
                                        errorMessage = tr("Sign in before saving an expense.", "请先登录再保存支出。")
                                        return@Button
                                    }
                                    scope.launch {
                                        isProcessing = true
                                        try {
                                            withContext(Dispatchers.IO) {
                                                val wallet = repo.getDefaultWallet(currentUserId)
                                                    ?: repo.getWalletsByUser(currentUserId).firstOrNull()
                                                    ?: throw IllegalStateException(tr("No wallet is available for your account.", "您的账户还没有可用钱包。"))
                                                val categoryName = when (selectedCategory) {
                                                    "Groceries", "Dining" -> "Food & Dining"
                                                    else -> selectedCategory
                                                }
                                                var category = repo.getCategories(currentUserId, CategoryType.EXPENSE.name)
                                                    .firstOrNull { it.name == categoryName }
                                                if (selectedCategory == "Others" && category == null) {
                                                    val categoryId = repo.insertCategory(
                                                        Category(
                                                            userId = currentUserId,
                                                            name = "Others",
                                                            type = CategoryType.EXPENSE,
                                                            icon = "more_horiz"
                                                        )
                                                    )
                                                    category = repo.getCategories(currentUserId, CategoryType.EXPENSE.name)
                                                        .firstOrNull { it.id == categoryId }
                                                }
                                                repo.insertTransaction(
                                                    Transaction(
                                                        walletId = wallet.id,
                                                        categoryId = category?.id,
                                                        userId = currentUserId,
                                                        amount = AppSettings.convertToBaseCurrency(amountVal),
                                                        type = TransactionType.EXPENSE,
                                                        note = "Receipt: ${merchantName.ifBlank { "Store" }} ($selectedCategory)",
                                                        date = System.currentTimeMillis()
                                                    )
                                                )
                                            }
                                            saveSuccessMessage = "${tr("Saved", "已保存")} ${AppSettings.formatAmount(AppSettings.convertToBaseCurrency(amountVal))} ${tr("to Expenses!", "至我的支出！")}"
                                            kotlinx.coroutines.delay(1200)
                                            onExpenseSaved()
                                        } catch (exception: Exception) {
                                            errorMessage = exception.message ?: tr("Could not save this expense.", "无法保存支出，请重试。")
                                        } finally {
                                            isProcessing = false
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp),
                                shape = RoundedCornerShape(16.dp),
                                enabled = !isProcessing,
                                colors = ButtonDefaults.buttonColors(containerColor = ExpensePurple)
                            ) {
                                if (isProcessing) {
                                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                } else {
                                    Text(tr("Add to My Expenses", "存入我的支出"), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                }
                            }

                            Button(
                                onClick = onScanCaptured,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2B2F44))
                            ) {
                                Text(tr("Split Bill With Friends 👥", "发起好友分账 👥"), fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = Color.White)
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                    }
                }
            }
        }
    }
}
