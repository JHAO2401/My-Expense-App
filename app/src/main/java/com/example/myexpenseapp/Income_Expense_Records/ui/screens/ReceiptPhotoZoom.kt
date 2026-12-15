package com.example.myexpenseapp.ui.screens


import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material.icons.outlined.ZoomOut
import androidx.compose.material3.CircularProgressIndicator
import com.example.myexpenseapp.ui.components.FilterChip
import androidx.compose.material3.Icon
import com.example.myexpenseapp.ui.components.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.ui.components.AppDialog as Dialog
import com.example.myexpenseapp.ui.components.MooOnDialogFrame
import com.example.myexpenseapp.ui.components.MooOnDialogArt
import androidx.compose.ui.window.DialogProperties
import com.example.myexpenseapp.data.preferences.tr
import java.io.File
import java.util.Locale
import kotlinx.coroutines.CancellationException

/** Open a receipt photo with zoom controls. */
@Composable
internal fun ReceiptPhotoZoomDialog(fileKey: String, loadFile: suspend () -> File, originalFile: (suspend () -> File)? = null, onClose: () -> Unit) {
    var scale by remember(fileKey) { mutableFloatStateOf(1f) }
    var showOriginal by remember(fileKey) { mutableStateOf(false) }
    var showText by remember(fileKey) { mutableStateOf(false) }
    var clearFile by remember(fileKey) { mutableStateOf<File?>(null) }
    var offset by remember(fileKey) { mutableStateOf(Offset.Zero) }
    var reading by remember(fileKey) { mutableStateOf(false) }
    var textError by remember(fileKey) { mutableStateOf(false) }
    LaunchedEffect(showText, fileKey) {
        if (showText && clearFile == null) {
            reading = true
            textError = false
            try { clearFile = loadFile() }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { textError = true }
            finally { reading = false }
        }
    }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        MooOnDialogFrame(title={Text(tr("Scanned photo","扫描照片"))},onClose=onClose,
            closeDescription=tr("Close photo","关闭照片"),art=MooOnDialogArt.RECEIPT_VIEW,
            scrollBody=false,expandBody=true,bodyPadding=0.dp,preferredWidth=560.dp) {
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                    if (originalFile != null) {
                        FilterChip(selected = !showText && showOriginal, onClick = { showText = false; showOriginal = true; scale = 1f; offset = Offset.Zero }, label = { Text(tr("Original", "原图")) })
                    }
                    FilterChip(selected = !showText && !showOriginal, onClick = { showText = false; showOriginal = false; scale = 1f; offset = Offset.Zero }, label = { Text(if (originalFile != null) tr("Straightened", "整理后") else tr("Photo", "照片")) })
                    FilterChip(selected = showText, onClick = { showText = true }, label = { Text(tr("Clear text", "清晰文字")) })
                }
                if (showText) {
                    Box(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 12.dp)) {
                        when {
                            clearFile != null -> ReceiptClearPage(checkNotNull(clearFile), Modifier.fillMaxSize())
                            reading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                            textError -> Text(tr("Could not open this scan.", "无法打开这张扫描图。"))
                        }
                    }
                } else {
                    BoxWithConstraints(Modifier.fillMaxWidth().weight(1f).background(Color.Black).clipToBounds()) {
                        val width = with(LocalDensity.current) { maxWidth.toPx() }
                        val height = with(LocalDensity.current) { maxHeight.toPx() }
                        Box(
                            Modifier.fillMaxSize().pointerInput(width, height) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    scale = (scale * zoom).coerceIn(1f, 6f)
                                    val next = offset + pan
                                    offset = Offset(next.x.coerceIn(-width * (scale - 1) / 2, width * (scale - 1) / 2), next.y.coerceIn(-height * (scale - 1) / 2, height * (scale - 1) / 2))
                                }
                            }.pointerInput(Unit) {
                                detectTapGestures(onDoubleTap = { scale = if (scale > 1f) 1f else 3f; offset = Offset.Zero })
                            }
                        ) {
                            ReceiptImage(
                                fileKey = "zoom:" + fileKey + if (showOriginal) ":original" else ":scanned",
                                loadFile = if (showOriginal && originalFile != null) originalFile else loadFile,
                                contentDescription = if (showOriginal) tr("Original receipt photo", "原始收据照片") else tr("Scanned receipt photo", "扫描后的收据照片"),
                                maxEdge = 4096,
                                modifier = Modifier.fillMaxSize().graphicsLayer { scaleX = scale; scaleY = scale; translationX = offset.x; translationY = offset.y }
                            )
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { scale = (scale - 1).coerceAtLeast(1f); offset = Offset.Zero }) { Icon(Icons.Outlined.ZoomOut, contentDescription = tr("Zoom out photo", "缩小照片")) }
                        Text(String.format(Locale.ROOT, "%.1f×", scale))
                        IconButton(onClick = { scale = (scale + 1).coerceAtMost(6f) }) { Icon(Icons.Outlined.ZoomIn, contentDescription = tr("Zoom in photo", "放大照片")) }
                    }
                    Text(tr("Pinch or double-tap to zoom · Drag to move", "双指或双击缩放 · 拖动查看"), Modifier.align(Alignment.CenterHorizontally).padding(bottom = 12.dp), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
