package com.example.myexpenseapp.data.chat

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.Serializable

/** Store a chat update received from the server. */
@Serializable
internal data class ChatWireEvent(
    val kind: String, val id: String, val senderId: Long,
    val text: String = "", val createdAt: Long = 0, val revision: Long = 0
)
/** Store one loaded page of chat messages. */
@Serializable
internal data class ChatPage(val events: List<ChatWireEvent>, val cursor: Long, val hasMore: Boolean)

/** List the delivery states of a chat message. */
internal enum class MessageDelivery { SENT, DELIVERED }
/** Store a message shown in a conversation. */
internal data class ChatMessage(
    val id: String, val senderId: Long, val text: String, val createdAt: Long,
    val delivery: MessageDelivery = MessageDelivery.SENT
)
/** Positive keys are friend IDs; negative keys are group IDs. No disk cache or local outbox. */
internal data class LiveChatSnapshot(
    val messages: Map<Long, List<ChatMessage>> = emptyMap(),
    val online: Set<Long> = emptySet(),
    val connected: Set<Long> = emptySet(),
    val unread: Map<Long, Int> = emptyMap(),
    val groupOnline: Map<Long, Set<Long>> = emptyMap(),
    val loading: Set<Long> = emptySet(),
    val problems: Map<Long, String> = emptyMap()
)

/** Read and update seen group chat revisions. */
internal interface GroupChatReadState {
    /** Read the last seen group chat revision. */
    fun readRevision(groupId: Long): Long
    /** Save the latest group chat revision as read. */
    fun markRead(groupId: Long, revision: Long)
}

/** A session-only view of server history. Supabase is the sole persistent message store. */
internal class LiveChatStore(val userId: Long, private val groupReads: GroupChatReadState? = null) {
    private val mutable = MutableStateFlow(LiveChatSnapshot())
    val state = mutable.asStateFlow()
    private val versions = mutableMapOf<Pair<Long, String>, Long>()
    private val cursors = mutableMapOf<Long, Long>()
    private var reading: Long? = null
    private val groupReadRevisions = mutableMapOf<Long, Long>()
    private val initialized = mutableSetOf<Long>()
    /** Check whether this conversation has been loaded. */
    @Synchronized fun isLoaded(thread: Long) = thread in initialized

    /** Read the position for loading more messages. */
    @Synchronized fun cursor(thread: Long): Long = cursors[thread] ?: 0

    /** Merge a loaded page of chat messages. */
    @Synchronized fun applyPage(thread: Long, page: ChatPage) {
        page.events.forEach { applyEvent(thread, it, notify = thread in initialized) }
        if (!page.hasMore) initialized += thread
        cursors[thread] = maxOf(cursor(thread), page.cursor)
        mutable.update { it.copy(loading = it.loading - thread, problems = it.problems - thread) }
    }

    /** Apply one live chat update. */
    @Synchronized fun applyEvent(thread: Long, event: ChatWireEvent, notify: Boolean = false) {
        if (thread == 0L || event.senderId <= 0 || event.revision <= 0 ||
            !Regex("[a-f0-9-]{36}").matches(event.id) ||
            (thread > 0 && event.senderId !in setOf(userId, thread))) return
        if (event.kind !in setOf("message", "delete") ||
            (event.kind == "message" && (event.text.isBlank() || event.text.length > 2_000))) return
        val key = thread to event.id
        if (event.revision <= (versions[key] ?: 0)) return
        versions[key] = event.revision
        if (reading == thread) markGroupRead(thread, event.revision)
        mutable.update { old ->
            val existing = old.messages[thread].orEmpty()
            val fresh = existing.none { it.id == event.id }
            val messages = existing.filterNot { it.id == event.id } +
                if (event.kind == "delete") emptyList() else listOf(ChatMessage(
                    event.id, event.senderId, event.text, event.createdAt,
                    if (event.senderId == userId) MessageDelivery.SENT else MessageDelivery.DELIVERED))
            val unread = if (thread < 0) {
                val readRevision = groupReadRevision(thread)
                val count = messages.count { it.senderId != userId && (versions[thread to it.id] ?: 0) > readRevision }
                if (count > 0) old.unread + (thread to count) else old.unread - thread
            } else if (notify && fresh && event.kind == "message" && event.senderId != userId && reading != thread) {
                old.unread + (thread to ((old.unread[thread] ?: 0) + 1))
            } else old.unread
            old.copy(messages = old.messages + (thread to messages.sortedWith(compareBy({ it.createdAt }, { it.id }))),
                unread = unread)
        }
    }

    /** Update the conversation's loading state. */
    fun loading(thread: Long) { mutable.update { it.copy(loading = it.loading + thread) } }
    /** Save a problem loading this conversation. */
    fun failed(thread: Long, message: String) {
        mutable.update { it.copy(loading = it.loading - thread, problems = it.problems + (thread to message)) }
    }
    /** Update the conversation's connection state. */
    fun connected(thread: Long, connected: Boolean) {
        mutable.update { old -> old.copy(
            connected = if (connected) old.connected + thread else old.connected - thread,
            online = if (connected || thread < 0) old.online else old.online - thread,
            groupOnline = if (!connected && thread < 0) old.groupOnline - -thread else old.groupOnline)
        }
    }
    /** Update the user's presence in the conversation. */
    fun presence(thread: Long, users: Set<Long>) {
        mutable.update { old -> if (thread > 0) old.copy(
            online = if (thread in users && thread in old.connected) old.online + thread else old.online - thread)
        else old.copy(groupOnline = old.groupOnline + (-thread to if (thread in old.connected) users else emptySet())) }
    }
    /** Update which chat members are online. */
    fun online(friendId: Long, online: Boolean) = presence(friendId, if (online) setOf(friendId) else emptySet())
    private fun groupReadRevision(thread: Long): Long = groupReadRevisions.getOrPut(thread) {
        groupReads?.readRevision(-thread) ?: 0L
    }
    private fun markGroupRead(thread: Long, revision: Long) {
        if (thread < 0 && revision > groupReadRevision(thread)) {
            groupReadRevisions[thread] = revision
            groupReads?.markRead(-thread, revision)
        }
    }
    /** Track the conversation the user is viewing. */
    @Synchronized fun reading(thread: Long?) {
        reading = thread
        if (thread != null) {
            val revision = maxOf(cursor(thread), versions.filterKeys { it.first == thread }.values.maxOrNull() ?: 0L)
            markGroupRead(thread, revision)
            mutable.update { it.copy(unread = it.unread - thread) }
        }
    }
    /** Clear the cached conversation with this friend. */
    @Synchronized fun forgetFriend(thread: Long) {
        mutable.update { it.copy(messages = it.messages - thread, online = it.online - thread,
            connected = it.connected - thread, unread = it.unread - thread, groupOnline = it.groupOnline - -thread,
            loading = it.loading - thread, problems = it.problems - thread) }
        versions.keys.removeAll { it.first == thread }; cursors.remove(thread); initialized.remove(thread)
        if (reading == thread) reading = null
    }
    /** Clear active chat connections and online users. */
    fun disconnect() { mutable.update { it.copy(online = emptySet(), connected = emptySet(), groupOnline = emptyMap()) } }
    /** Clear the cached chat state. */
    @Synchronized fun clear() { mutable.value = LiveChatSnapshot(); versions.clear(); cursors.clear(); initialized.clear(); groupReadRevisions.clear(); reading = null }
}

