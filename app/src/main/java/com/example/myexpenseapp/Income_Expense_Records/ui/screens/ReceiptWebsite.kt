package com.example.myexpenseapp.ui.screens

import com.example.myexpenseapp.ui.components.rememberFeedbackMessage
import com.example.myexpenseapp.ui.components.FeedbackTone

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Canvas
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import com.example.myexpenseapp.ui.components.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import com.example.myexpenseapp.ui.components.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.example.myexpenseapp.ui.components.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.myexpenseapp.ui.components.AppDialog as Dialog
import com.example.myexpenseapp.ui.components.MooOnDialogFrame
import com.example.myexpenseapp.ui.components.MooOnDialogArt
import androidx.compose.ui.window.DialogProperties
import com.example.myexpenseapp.data.entity.receiptWebLink
import com.example.myexpenseapp.data.preferences.tr
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/** Load receipt text from a web address. */
internal fun WebView.readReceiptText(onRead: (String) -> Unit) {
    evaluateJavascript("(function(){return (document.body ? document.body.innerText : '').slice(0,200000);})()") { result ->
        onRead(runCatching { Json.decodeFromString<String>(result) }.getOrDefault(""))
    }
}

/** Load a receipt from its web address. */
@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun ReceiptWebsiteDialog(
    url: String,
    onClose: () -> Unit,
    onUse: (String, String, ReceiptScanPage?) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var loading by remember(url) { mutableStateOf(true) }
    var processing by remember(url) { mutableStateOf(false) }
    var failure by rememberFeedbackMessage(FeedbackTone.ERROR, url)
    var active by remember { mutableStateOf(true) }
    val web = remember(url, context) {
        WebView(context).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            settings.setSupportMultipleWindows(false)
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                    receiptWebLink(request.url.toString()) == null

                override fun onPageStarted(view: WebView, pageUrl: String?, favicon: Bitmap?) {
                    loading = true
                    failure = null
                }

                override fun onPageFinished(view: WebView, pageUrl: String?) {
                    loading = false
                }

                override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, response: WebResourceResponse) {
                    if (request.isForMainFrame && response.statusCode >= 400) {
                        loading = false
                        failure = tr("The merchant could not provide this receipt. Check that the receipt link is current.", "商户未能提供这张小票，请确认电子小票链接仍有效。")
                    }
                }

                override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                    if (request.isForMainFrame) {
                        loading = false
                        failure = tr("Could not load this receipt website. Retry after checking your connection.", "无法加载电子小票网站，请检查网络后重试。")
                    }
                }
            }
            loadUrl(requireNotNull(receiptWebLink(url)))
        }
    }
    DisposableEffect(web) {
        onDispose {
            active = false
            web.stopLoading()
            web.destroy()
        }
    }
    Dialog(
        onDismissRequest = { if (!processing) onClose() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        MooOnDialogFrame(title={Text(tr("Merchant receipt","商家电子小票"))},onClose=onClose,closeEnabled=!processing,
            closeDescription=tr("Close website","关闭网站"),art=MooOnDialogArt.RECEIPT_VIEW,
            scrollBody=false,expandBody=true,bodyPadding=12.dp,preferredWidth=560.dp) {
            Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Text(android.net.Uri.parse(web.url ?: url).host.orEmpty(),style=MaterialTheme.typography.bodySmall,
                    color=MaterialTheme.colorScheme.onSurfaceVariant)
                if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                AndroidView(factory = { web }, modifier = Modifier.weight(1f).fillMaxWidth())
                failure?.let {
                    
                    TextButton(onClick = { failure = null; web.reload() }) { Text(tr("Retry website", "重试网页")) }
                }
                Button(
                    onClick = {
                        val pageUrl = receiptWebLink(web.url.orEmpty()) ?: return@Button
                        processing = true
                        web.readReceiptText { text ->
                            if (active) {
                                val screenshot = if (web.width > 0 && web.height > 0) {
                                    val scale = minOf(1f, 1280f / web.width, 2048f / web.height)
                                    Bitmap.createBitmap((web.width * scale).toInt().coerceAtLeast(1), (web.height * scale).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888).also { bitmap ->
                                        Canvas(bitmap).apply { scale(scale, scale); web.draw(this) }
                                    }
                                } else null
                                scope.launch {
                                    var page: ReceiptScanPage? = null
                                    try {
                                        if (screenshot != null) {
                                            page = withContext(Dispatchers.IO) {
                                                val file = newReceiptPhoto(context)
                                                try {
                                                    file.outputStream().use { check(screenshot.compress(Bitmap.CompressFormat.JPEG, 95, it)) }
                                                    ReceiptScanPage(file)
                                                } catch (failure: Exception) {
                                                    file.delete()
                                                    throw failure
                                                }
                                            }
                                        }
                                        if (text.isBlank() && page == null) {
                                            failure = tr("The receipt is still loading. Wait until it is visible and try again.", "小票尚未显示，请等小票内容出现后再试。")
                                        } else {
                                            onUse(text, pageUrl, page)
                                            page = null
                                        }
                                    } catch (cancelled: CancellationException) {
                                        throw cancelled
                                    } catch (_: Exception) {
                                        failure = tr("Could not read this receipt. Retry when its details are visible.", "未能读取电子小票，请在明细显示后重试。")
                                    } finally {
                                        page?.file?.delete()
                                        screenshot?.recycle()
                                        processing = false
                                    }
                                }
                            }
                        }
                    },
                    enabled = !loading && !processing && failure == null,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (processing) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    else Text(tr("Use this receipt", "使用这张小票"))
                }
            }
        }
    }
}
