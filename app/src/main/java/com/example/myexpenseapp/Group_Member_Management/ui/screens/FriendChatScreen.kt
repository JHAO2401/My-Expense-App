package com.example.myexpenseapp.ui.screens

import com.example.myexpenseapp.ui.components.TextButton
import com.example.myexpenseapp.ui.components.OutlinedTextField

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.myexpenseapp.ui.components.mooOnBackground
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.chat.*
import com.example.myexpenseapp.data.entity.AppUser
import com.example.myexpenseapp.data.entity.Group
import com.example.myexpenseapp.data.preferences.tr
import com.example.myexpenseapp.ui.components.LocalLiveChat
import com.example.myexpenseapp.ui.components.rememberAppFeedback
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Show the private conversation with a friend. */
@Composable
internal fun FriendChatScreen(user: AppUser, friend: AppUser, onBack: () -> Unit) =
    ServerChatScreen(user, friend, onBack = onBack)

/** Show the group conversation. */
@Composable
internal fun GroupChatPanel(user: AppUser, group: Group, members: List<AppUser>) =
    ServerChatScreen(user, AppUser(-group.id, "", "", group.name), members, embedded = true)

@Composable
private fun ServerChatScreen(
    user: AppUser, peer: AppUser, members: List<AppUser> = emptyList(),
    embedded: Boolean = false, onBack: () -> Unit = {}
) {
    val thread = peer.id
    val chat = LocalLiveChat.current
    val snapshot by chat?.state?.collectAsState() ?: remember { mutableStateOf(LiveChatSnapshot()) }
    val scope = rememberCoroutineScope()
    val feedback = rememberAppFeedback()
    var sending by remember(thread) { mutableStateOf(false) }
    var deleting by remember(thread) { mutableStateOf(false) }
    DisposableEffect(chat, thread) {
        chat?.store?.reading(thread)
        onDispose { chat?.store?.reading(null) }
    }
    LaunchedEffect(chat, thread) {
        try { chat?.sync(thread) } catch (cancelled: CancellationException) { throw cancelled } catch (_: Exception) { }
    }
    ChatConversationContent(
        user, peer, snapshot, sending, deleting, onBack,
        onSend = { text, clear ->
            when {
                text.isBlank() -> feedback.error(tr("Enter a message.", "请输入消息。"))
                text.trim().length > 2_000 -> feedback.error(tr("Keep the message under 2000 characters.", "消息请勿超过 2000 个字符。"))
                chat == null -> feedback.error(tr("Chat is unavailable. Please reconnect.", "聊天暂时不可用，请重新连接。"))
                else -> scope.launch {
                    sending = true
                    try { chat.send(thread, text); clear() }
                    catch (cancelled: CancellationException) { throw cancelled }
                    catch (failure: Exception) { feedback.error(failure.message ?: tr("Message not sent. Check the connection and retry.", "消息未发送，请检查网络后重试。")) }
                    finally { sending = false }
                }
            }
        },
        onDelete = { message, everyone, close ->
            scope.launch {
                deleting = true
                try {
                    checkNotNull(chat).delete(thread, message, everyone)
                    close()
                    feedback.success(tr("Message deleted for everyone", "已为所有人删除消息"))
                } catch (cancelled: CancellationException) { throw cancelled }
                catch (failure: Exception) { feedback.error(failure.message ?: tr("Could not delete. Please retry.", "无法删除，请重试。")) }
                finally { deleting = false }
            }
        }, embedded = embedded, members = members,
        onRetry = { scope.launch {
            try { chat?.sync(thread) } catch (cancelled: CancellationException) { throw cancelled }
            catch (failure: Exception) { feedback.error(failure.message ?: tr("Could not load chat.", "无法读取聊天。")) }
        } }
    )
}

/** Show messages and controls for the conversation. */
@Composable
internal fun ChatConversationContent(
    user: AppUser, friend: AppUser, snapshot: LiveChatSnapshot,
    sending: Boolean = false, deleting: Boolean = false,
    onBack: () -> Unit = {},
    onSend: (String, () -> Unit) -> Unit = { _, _ -> },
    onDelete: (ChatMessage, Boolean, () -> Unit) -> Unit = { _, _, _ -> },
    embedded: Boolean = false, members: List<AppUser> = emptyList(), onRetry: () -> Unit = {}
) {
    HideFloatingNavigation()
    val thread = friend.id
    var text by remember(thread) { mutableStateOf("") }
    var pendingDelete by remember(thread) { mutableStateOf<ChatMessage?>(null) }
    val messages = snapshot.messages[thread].orEmpty()
    val online = thread in snapshot.online
    val listState = rememberLazyListState()
    if (!embedded) BackHandler(onBack = onBack)
    LaunchedEffect(messages.lastOrNull()?.id) { if (messages.isNotEmpty()) listState.animateScrollToItem(0) }
    // Keep the IME inset on this column; another full-window Surface can trigger adjustPan.
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
        Column(Modifier.fillMaxSize().mooOnBackground()
            .then(if (embedded) Modifier else Modifier.statusBarsPadding())
            .navigationBarsPadding().imePadding()) {
            if (!embedded) Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                BackButton(onClick = onBack)
                Box {
                    SocialAvatar(friend.id, friend.name, size = 42.dp)
                    SocialPresenceDot(online, Modifier.align(Alignment.BottomEnd))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(friend.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(if (online) tr("Online", "在线") else tr("Offline", "离线"),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (snapshot.problems.containsKey(thread)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("Could not refresh chat", "无法刷新聊天"), Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(onClick = onRetry) { Text(tr("Retry", "重试")) }
                }
            } else if (thread in snapshot.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            LazyColumn(Modifier.weight(1f).fillMaxWidth().testTag("chat-messages"),
                state = listState, reverseLayout = true, contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (messages.isEmpty()) item {
                    Text(tr("Start a conversation. Messages stay here when someone is offline.", "开始聊天吧，对方离线时消息也会保留。"),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                items(messages.asReversed(), key = { it.id }) { message ->
                    val own = message.senderId == user.id
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (own) Arrangement.End else Arrangement.Start) {
                        Surface(Modifier.widthIn(max = 300.dp).testTag("chat-message-${message.id}")
                            .then(if (own) Modifier.combinedClickable(onClick = {}, onLongClick = { pendingDelete = message }) else Modifier),
                            shape = RoundedCornerShape(16.dp),
                            color = if (own) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant) {
                            Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (embedded && !own) Text(members.firstOrNull { it.id == message.senderId }?.name ?: tr("Member", "成员"),
                                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                Text(message.text, style = MaterialTheme.typography.bodyLarge)
                                Text(com.example.myexpenseapp.data.preferences.AppSettings.formatDateTime(message.createdAt,"h:mm a") +
                                    if (own) " · " + tr("Sent", "已发送") else "",
                                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(text, onValueChange = { text = it.take(2_000) },
                    placeholder = { Text(tr("Message", "消息")) }, maxLines = 4, enabled = !sending,
                    modifier = Modifier.weight(1f).testTag("chat-input"), shape = RoundedCornerShape(16.dp))
                val colors = MaterialTheme.colorScheme
                FilledIconButton(
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = colors.primary, contentColor = colors.onPrimary,
                        disabledContainerColor = colors.surfaceVariant, disabledContentColor = colors.onSurface),
                    onClick = { onSend(text) { text = "" } }, enabled = !sending,
                    modifier = Modifier.size(48.dp).testTag("send-message")) {
                    if (sending) CircularProgressIndicator(color = colors.onSurface,
                        strokeWidth = 2.dp, modifier = Modifier.size(22.dp).testTag("send-message-progress"))
                    else Icon(Icons.AutoMirrored.Filled.Send, tr("Send message", "发送消息"),
                        Modifier.size(24.dp), tint = colors.onPrimary)
                }
            }
        }
    }
    pendingDelete?.takeIf { it.senderId == user.id }?.let { message ->
        DeleteChatMessageDialog(message, deleting,
            onDismiss = { pendingDelete = null },
            onDelete = { onDelete(message, true) { pendingDelete = null } })
    }
}
