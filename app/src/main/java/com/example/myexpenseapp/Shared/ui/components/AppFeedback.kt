package com.example.myexpenseapp.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Icon
import com.example.myexpenseapp.ui.components.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import android.view.View
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.example.myexpenseapp.data.preferences.tr
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** List the available feedback message styles. */
internal enum class FeedbackTone { SUCCESS, ERROR }

/** Store a message shown after an app action. */
internal data class FeedbackNotice(val id: Long, val message: String, val tone: FeedbackTone)

/** Stores one notice only. Repeated identical messages also get a new expiry. */
internal class AppFeedbackState {
    private val ids = AtomicLong()
    var notice by mutableStateOf<FeedbackNotice?>(null)
        private set
    private data class WindowHost(val id: Long, val depth: Int)
    private var windows by mutableStateOf(emptyList<WindowHost>())
    val activeWindow: Long get() = windows.maxWithOrNull(
        compareBy<WindowHost> { it.depth }.thenBy { it.id }
    )?.id ?: 0L

    /** Show a success message. */
    fun success(message: String) = show(message, FeedbackTone.SUCCESS)
    /** Show an error message. */
    fun error(message: String) = show(message, FeedbackTone.ERROR)
    /** Show the next feedback message. */
    fun show(message: String, tone: FeedbackTone) {
        val trimmed = message.trim()
        if (trimmed.isEmpty()) return
        val technical = trimmed.length > 280 || trimmed.startsWith("{") ||
            listOf("SQLSTATE", "RestException", "Stacktrace", "https://", "http://")
                .any { trimmed.contains(it, ignoreCase = true) }
        val display = if (tone == FeedbackTone.ERROR && technical)
            tr("Could not complete this action. Please try again.", "操作未能完成，请重试。")
        else trimmed
        notice = FeedbackNotice(ids.incrementAndGet(), display, tone)
    }
    /** Close the current feedback message. */
    fun dismiss(id: Long) { if (notice?.id == id) notice = null }
    /** Create an ID for the next feedback window. */
    fun nextWindowId(): Long = ids.incrementAndGet()
    /** Register a window that can show feedback. */
    fun registerWindow(id: Long, depth: Int = 1) { windows = windows + WindowHost(id, depth) }
    /** Remove a closed feedback window. */
    fun unregisterWindow(id: Long) { windows = windows.filterNot { it.id == id } }

    /** Run an action and report its result. */
    fun launch(scope: CoroutineScope, successMessage: String, action: suspend () -> Unit): Job =
        scope.launch {
            try { action(); success(successMessage) }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (exception: Exception) {
                error(exception.message ?: tr("Could not complete this action. Please try again.", "操作未能完成，请重试。"))
            }
        }
}

private val LocalAppFeedback = staticCompositionLocalOf<AppFeedbackState?> { null }
private val LocalFeedbackWindowDepth = staticCompositionLocalOf { 0 }

/** Get the feedback state for this screen. */
@Composable
internal fun rememberAppFeedback(): AppFeedbackState =
    LocalAppFeedback.current ?: remember { AppFeedbackState() }

/** Provide feedback messages to the current screen. */
@Composable
internal fun AppFeedbackProvider(content: @Composable () -> Unit) {
    val feedback = remember { AppFeedbackState() }
    val notice = feedback.notice
    LaunchedEffect(notice?.id) {
        if (notice != null) {
            delay(3_000)
            feedback.dismiss(notice.id)
        }
    }
    CompositionLocalProvider(LocalAppFeedback provides feedback) {
        Box(Modifier.fillMaxSize()) {
            content()
            FeedbackPopup(feedback, windowId = 0L)
            FinanceConfirmationHost()
        }
    }
}

/** Attaches the same notice to the frontmost dialog window instead of hiding it behind the dialog. */
@Composable
internal fun FeedbackWindowScope(content: @Composable () -> Unit) {
    val feedback = rememberAppFeedback()
    val id = remember(feedback) { feedback.nextWindowId() }
    val depth = LocalFeedbackWindowDepth.current + 1
    DisposableEffect(feedback, id, depth) {
        feedback.registerWindow(id, depth)
        onDispose { feedback.unregisterWindow(id) }
    }
    CompositionLocalProvider(LocalFeedbackWindowDepth provides depth) {
        Box {
            content()
            FeedbackPopup(feedback, id)
        }
    }
}

@Composable
private fun FeedbackPopup(feedback: AppFeedbackState, windowId: Long) {
    val notice = feedback.notice ?: return
    if (feedback.activeWindow != windowId) return
    val density = LocalDensity.current
    val root = LocalView.current.rootView
    val fallback = LocalWindowInfo.current.containerSize
    var nativeSize by remember(root) { mutableStateOf(IntSize(root.width, root.height)) }
    DisposableEffect(root) {
        val listener = View.OnLayoutChangeListener { view, _, _, _, _, _, _, _, _ ->
            nativeSize = IntSize(view.width, view.height)
        }
        root.addOnLayoutChangeListener(listener)
        nativeSize = IntSize(root.width, root.height)
        onDispose { root.removeOnLayoutChangeListener(listener) }
    }
    val host = if (nativeSize.width > 0 && nativeSize.height > 0) nativeSize else fallback
    val margin = with(density) { 16.dp.roundToPx() }
    val top = WindowInsets.statusBars.getTop(density) + with(density) { 72.dp.roundToPx() }
    val availableWidth = with(density) { (host.width - 2 * margin).coerceAtLeast(1).toDp() }.coerceAtMost(480.dp)
    val availableHeight = with(density) { (host.height - 2 * margin).coerceAtLeast(1).toDp() }
    val position = remember(host, top, margin) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection,
                popupContentSize: IntSize
            ) = feedbackPopupOffset(host, popupContentSize, top, margin)
        }
    }
    val palette=com.example.myexpenseapp.ui.theme.LocalMooOnPalette.current
    val success=notice.tone==FeedbackTone.SUCCESS
    val background=if(success)palette.raised else MaterialTheme.colorScheme.errorContainer
    val foreground=if(success)palette.ink else MaterialTheme.colorScheme.onErrorContainer
    val border=if(success)palette.line else MaterialTheme.colorScheme.error
    Popup(
        popupPositionProvider = position,
        properties = PopupProperties(
            focusable = false, dismissOnBackPress = false,
            dismissOnClickOutside = false, clippingEnabled = true, usePlatformDefaultWidth = false
        )
    ) {
        Surface(
            modifier = Modifier.width(availableWidth).heightIn(max = availableHeight)
                .testTag("app-feedback")
                .semantics { liveRegion = if (success) LiveRegionMode.Polite else LiveRegionMode.Assertive },
            shape = RoundedCornerShape(16.dp), color = background,
            contentColor = foreground, border = BorderStroke(1.dp, border.copy(alpha = .65f)),
            shadowElevation = 8.dp
        ) {
            Row(
                Modifier.padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    if (success) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
                    contentDescription = null, modifier = Modifier.size(22.dp), tint = foreground
                )
                Text(
                    com.example.myexpenseapp.data.entity.localizedSystemMessage(notice.message,
                    com.example.myexpenseapp.data.preferences.AppSettings.currentLanguage),
                Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                    maxLines = 4, overflow = TextOverflow.Ellipsis, color = foreground
                )
                IconButton(onClick = { feedback.dismiss(notice.id) }, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Outlined.Close, tr("Dismiss message", "关闭提示"), Modifier.size(18.dp), tint = foreground)
                }
            }
        }
    }
}

/** Delegation keeps existing form state, but every assignment emits a fresh notice, even when equal. */
private class FeedbackMessageState(
    private val feedback: AppFeedbackState, private val tone: FeedbackTone
) : MutableState<String?> {
    private val backing = mutableStateOf<String?>(null)
    override var value: String?
        get() = backing.value
        set(value) {
            backing.value = value
            if (!value.isNullOrBlank()) feedback.show(value, tone)
        }
    override fun component1(): String? = value
    override fun component2(): (String?) -> Unit = { value = it }
}

/** Keep the current feedback message state. */
@Composable
internal fun rememberFeedbackMessage(
    tone: FeedbackTone = FeedbackTone.ERROR, vararg keys: Any?
): MutableState<String?> {
    val feedback = rememberAppFeedback()
    return remember(feedback, tone, *keys) { FeedbackMessageState(feedback, tone) }
}

/** For derived warnings and external errors rather than button events. */
@Composable
internal fun FeedbackEffect(message: String?, tone: FeedbackTone = FeedbackTone.ERROR) {
    val feedback = rememberAppFeedback()
    val previous = remember { arrayOfNulls<String>(1) }
    SideEffect {
        if (previous[0] != message) {
            previous[0] = message
            if (!message.isNullOrBlank()) feedback.show(message, tone)
        }
    }
}
