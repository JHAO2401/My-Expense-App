package com.example.myexpenseapp.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.myexpenseapp.data.chat.LiveChatCoordinator
import com.example.myexpenseapp.data.chat.SocialRefreshBus
import com.example.myexpenseapp.data.entity.AppUser
import com.example.myexpenseapp.data.repository.ExpenseRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

internal val LocalLiveChat = staticCompositionLocalOf<LiveChatCoordinator?> { null }

/** Keep live chat available while this screen is active. */
@Composable
internal fun LiveChatProvider(user: AppUser, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val coordinator = remember(user.id) {
        LiveChatCoordinator(user.id, ExpenseRepository.getInstance(context),
            com.example.myexpenseapp.data.preferences.GroupActivityReadState(context, user.id))
    }
    LaunchedEffect(coordinator, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            try {
                coroutineScope {
                    val foregroundScope = this
                    merge(SocialRefreshBus.changes, flow {
                        while (isActive) { delay(20_000); emit(0L) }
                    }).collect {
                        try { coordinator.refreshFriends(foregroundScope) }
                        catch (cancelled: CancellationException) { throw cancelled }
                        catch (_: Exception) { /* Contact refresh retries without showing automatic error popups. */ }
                    }
                }
            } finally {
                withContext(NonCancellable) { coordinator.disconnect() }
            }
        }
    }
    CompositionLocalProvider(LocalLiveChat provides coordinator, content = content)
}
