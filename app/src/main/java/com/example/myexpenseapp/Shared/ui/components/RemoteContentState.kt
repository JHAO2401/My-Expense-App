package com.example.myexpenseapp.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** List the loading states of a remote screen. */
internal enum class RemoteContentPhase { LOADING, READY, ERROR }

/** Only the newest completed request may publish data or finish the loading placeholder. */
internal class RemoteContentState {
    var phase by mutableStateOf(RemoteContentPhase.LOADING)
        private set
    var failure by mutableStateOf<Exception?>(null)
        private set
    var retryKey by mutableStateOf(0)
        private set
    private var generation = 0L

    /** Mark the loaded screen data as outdated. */
    fun invalidate() {
        generation++
        phase = RemoteContentPhase.LOADING
        failure = null
    }

    /** Try loading the screen data again. */
    fun retry() {
        invalidate()
        retryKey++
    }

    /** Load data and update the screen's loading state. */
    suspend fun <T> load(fetch: suspend () -> T, publish: (T) -> Unit) {
        val request = ++generation
        phase = RemoteContentPhase.LOADING
        failure = null
        try {
            val value = fetch()
            currentCoroutineContext().ensureActive()
            if (request == generation) {
                publish(value)
                phase = RemoteContentPhase.READY
            }
        } catch (cancelled: CancellationException) {
            if (request == generation) invalidate()
            throw cancelled
        } catch (exception: Exception) {
            if (request == generation) {
                failure = exception
                phase = RemoteContentPhase.ERROR
            }
        }
    }
}

internal val LocalMediaContentState = staticCompositionLocalOf<RemoteContentState?> { null }

/** Keep the loading state for this screen. */
@Composable
internal fun rememberRemoteContentState(vararg keys: Any?): RemoteContentState =
    remember(*keys) { RemoteContentState() }

/** Refresh on return and hide the previous snapshot before the next foreground frame. */
@Composable
internal fun RemoteLoadEffect(
    state: RemoteContentState,
    enabled: Boolean = true,
    load: suspend () -> Unit
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestLoad by rememberUpdatedState(load)
    DisposableEffect(state, lifecycleOwner, enabled) {
        val observer = LifecycleEventObserver { _, event ->
            if (enabled && event == Lifecycle.Event.ON_STOP) state.invalidate()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            state.invalidate()
        }
    }
    LaunchedEffect(state, lifecycleOwner, enabled, state.retryKey) {
        if (enabled) lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            latestLoad()
        }
    }
}
