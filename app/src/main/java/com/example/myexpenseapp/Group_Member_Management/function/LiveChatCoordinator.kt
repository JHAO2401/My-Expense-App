package com.example.myexpenseapp.data.chat

import com.example.myexpenseapp.data.remote.SupabaseClientProvider
import com.example.myexpenseapp.data.repository.ExpenseRepository
import io.github.jan.supabase.realtime.*
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.Serializable

internal object SocialRefreshBus {
    val changes = MutableStateFlow(0L)
    /** Refresh messages for the current conversation. */
    fun refresh() { changes.value += 1 }
}
@Serializable private data class ChatPresence(val userId: Long)
@Serializable private data class ChatChanged(val senderId: Long)

/** Server history + private realtime presence/change hints for friends and groups. No phone files. */
internal class LiveChatCoordinator(userId: Long, private val repository: ExpenseRepository, groupReads: GroupChatReadState? = null) {
    val store = LiveChatStore(userId, groupReads)
    val state = store.state
    private val cloud = CloudChatRepository()
    private val client get() = SupabaseClientProvider.client
    private val sessionKey = UUID.randomUUID().toString()
    private data class Peer(val channel: RealtimeChannel, val job: Job)
    private val peers = mutableMapOf<Long, Peer>()
    private val refreshLock = Mutex()
    private val syncLocks = ConcurrentHashMap<Long, Mutex>()
    private val sendLocks = ConcurrentHashMap<Long, Mutex>()
    private val pendingIds = mutableMapOf<Pair<Long, String>, String>()
    private var foreground: CoroutineScope? = null

    /** Refresh friends and their live chat connections. */
    suspend fun refreshFriends(scope: CoroutineScope) = refreshLock.withLock {
        foreground = scope
        val ids = coroutineScope {
            val friends = async { repository.getFriendsByUser(store.userId) }
            val groups = async { repository.getGroupsByUser(store.userId) }
            friends.await().map { it.id }.filter { it != store.userId }.toSet() + groups.await().map { -it.id }
        }
        (peers.keys - ids).toList().forEach { id ->
            peers.remove(id)?.job?.cancelAndJoin(); store.forgetFriend(id)
        }
        ids.forEach { id ->
            if (peers[id]?.job?.isActive != true) {
                peers.remove(id)?.job?.cancelAndJoin()
                val channel = client.channel(chatTopic(store.userId, id)) {
                    isPrivate = true
                    broadcast { acknowledgeBroadcasts = true; receiveOwnBroadcasts = false }
                    presence { key = "${store.userId}:$sessionKey" }
                }
                val job = scope.launch {
                    try {
                        coroutineScope {
                            launch(start = CoroutineStart.UNDISPATCHED) {
                                channel.broadcastFlow<ChatChanged>("changed").collect {
                                    // Broadcast is only a hint. Trust message contents from the authorized RPC.
                                    launch { runCatchingSync(id) }
                                }
                            }
                            launch(start = CoroutineStart.UNDISPATCHED) {
                                channel.presenceDataFlow<ChatPresence>().collect { users ->
                                    store.presence(id, users.map { it.userId }.toSet())
                                }
                            }
                            launch(start = CoroutineStart.UNDISPATCHED) {
                                channel.status.collect { status ->
                                    store.connected(id, status == RealtimeChannel.Status.SUBSCRIBED)
                                    if (status == RealtimeChannel.Status.SUBSCRIBED) {
                                        channel.track(ChatPresence(store.userId))
                                        launch { runCatchingSync(id) }
                                    }
                                }
                            }
                            yield() // Register callbacks before the SDK builds its presence join payload.
                            withTimeout(15_000) { channel.subscribe(blockUntilSubscribed = true) }
                            awaitCancellation()
                        }
                    } catch (cancelled: CancellationException) { throw cancelled }
                    catch (_: Exception) { /* Retry presence next refresh; RPC history works independently. */ }
                    finally {
                        store.connected(id, false)
                        withContext(NonCancellable) { runCatching { client.realtime.removeChannel(channel) } }
                    }
                }
                peers[id] = Peer(channel, job)
            }
        }
        val permits = Semaphore(4)
        coroutineScope { ids.map { id -> launch { permits.withPermit { runCatchingSync(id) } } }.joinAll() }
    }

    /** Keep the conversation in sync with the server. */
    suspend fun sync(thread: Long) = syncLocks.getOrPut(thread) { Mutex() }.withLock {
        if (!store.isLoaded(thread)) store.loading(thread)
        try {
            do {
                val page = cloud.read(thread, store.cursor(thread))
                store.applyPage(thread, page)
            } while (page.hasMore)
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (failure: Exception) {
            store.failed(thread, failure.message ?: "Could not load chat.")
            throw failure
        }
    }
    private suspend fun runCatchingSync(thread: Long) {
        try { sync(thread) } catch (cancelled: CancellationException) { throw cancelled } catch (_: Exception) { }
    }

    /** Send a message and update the conversation. */
    suspend fun send(thread: Long, text: String): Boolean = sendLocks.getOrPut(thread) { Mutex() }.withLock {
        val trimmed = text.trim()
        require(trimmed.isNotEmpty() && trimmed.length <= 2_000) { "Use 1 to 2000 characters." }
        val key = thread to trimmed
        val id = pendingIds.getOrPut(key) { UUID.randomUUID().toString() }
        val event = cloud.send(thread, id, trimmed) // Peer presence is not required.
        store.applyEvent(thread, event)
        pendingIds.remove(key)
        hint(thread)
        true
    }

    /** Delete a message and update the conversation. */
    suspend fun delete(thread: Long, message: ChatMessage, forEveryone: Boolean) {
        require(forEveryone && message.senderId == store.userId) {
            com.example.myexpenseapp.data.preferences.tr("You can only delete your own messages.", "只能删除自己发送的消息。")
        }
        store.applyEvent(thread, cloud.delete(thread, message.id))
        hint(thread)
    }
    private fun hint(thread: Long) {
        foreground?.launch {
            val channel = peers[thread]?.channel
            if (channel?.status?.value == RealtimeChannel.Status.SUBSCRIBED) {
                try { withTimeout(2_000) { channel.broadcast("changed", ChatChanged(store.userId)) } }
                catch (cancelled: CancellationException) { throw cancelled } catch (_: Exception) { }
            }
            runCatchingSync(thread)
        }
    }
    /** Remove this conversation from the local chat state. */
    suspend fun forgetConversation(thread: Long) = refreshLock.withLock {
        peers.remove(thread)?.job?.cancelAndJoin()
        syncLocks.getOrPut(thread) { Mutex() }.withLock { store.forgetFriend(thread) }
        pendingIds.keys.removeAll { it.first == thread }
    }

    /** Clear active chat connections and online users. */
    suspend fun disconnect() = refreshLock.withLock {
        foreground = null
        val jobs = peers.values.map { it.job }; peers.clear()
        jobs.forEach { it.cancel() }; jobs.joinAll()
        store.disconnect()
    }
}
