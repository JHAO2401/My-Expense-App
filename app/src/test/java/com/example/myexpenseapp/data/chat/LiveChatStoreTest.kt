package com.example.myexpenseapp.data.chat

import org.junit.Assert.*
import org.junit.Test

class LiveChatStoreTest {
    private fun event(id: Int, sender: Long = 2, revision: Long = id.toLong(), kind: String = "message") =
        ChatWireEvent(kind, "11111111-1111-4111-8111-${id.toString().padStart(12,'0')}", sender,
            if (kind == "message") "message $id" else "", id.toLong(), revision)

    @Test fun historyLoadsWithoutPresenceAndOwnSavedMessagesAreSent() {
        val store = LiveChatStore(1)
        store.applyPage(2, ChatPage(listOf(event(1), event(2, sender = 1)), 2, false))
        assertTrue(store.state.value.online.isEmpty())
        assertEquals(2, store.state.value.messages[2]!!.size)
        assertEquals(MessageDelivery.SENT, store.state.value.messages[2]!!.last().delivery)
        assertTrue(store.state.value.unread.isEmpty())
    }
    @Test fun reconnectAndDuplicateDeltasDoNotDuplicateMessages() {
        val store = LiveChatStore(1)
        store.applyPage(2, ChatPage(listOf(event(1)), 1, false))
        store.disconnect()
        store.applyPage(2, ChatPage(listOf(event(1), event(2)), 2, false))
        assertEquals(2, store.state.value.messages[2]!!.size)
        assertEquals(2L, store.cursor(2))
        assertEquals(1, store.state.value.unread[2])
    }
    @Test fun anOldRevisionCannotResurrectADeletedMessage() {
        val store = LiveChatStore(1)
        store.applyEvent(2, event(1))
        store.applyEvent(2, event(1, revision = 3, kind = "delete"))
        store.applyEvent(2, event(1))
        store.applyPage(2, ChatPage(listOf(event(1)), 1, false))
        assertTrue(store.state.value.messages[2].orEmpty().isEmpty())
    }
    @Test fun groupAndFriendWithSameIdHaveIndependentHistoryAndPresence() {
        val store = LiveChatStore(1)
        store.applyPage(2, ChatPage(listOf(event(1)), 1, false))
        store.applyPage(-2, ChatPage(listOf(event(2, sender = 3)), 2, false))
        store.connected(2, true); store.online(2, true)
        store.connected(-2, true); store.presence(-2, setOf(1, 3))
        assertEquals(2L, store.state.value.messages[2]!!.single().senderId)
        assertEquals(3L, store.state.value.messages[-2]!!.single().senderId)
        assertEquals(setOf(1L, 3L), store.state.value.groupOnline[2])
        store.connected(-2, false)
        assertTrue(2L in store.state.value.online)
        assertNull(store.state.value.groupOnline[2])
    }
    @Test fun disconnectClearsStatusButTheServerViewRemainsUntilAccountChanges() {
        val store = LiveChatStore(1)
        store.applyPage(2, ChatPage(listOf(event(1)), 1, false))
        store.connected(2, true); store.online(2, true); store.disconnect()
        assertTrue(store.state.value.connected.isEmpty())
        assertTrue(store.state.value.online.isEmpty())
        assertEquals(1, store.state.value.messages[2]!!.size)
        store.clear()
        assertEquals(LiveChatSnapshot(), store.state.value)
        assertEquals(0L, store.cursor(2))
    }
    @Test fun readingClearsUnreadAndHistoryIsNotSilentlyCutAtTwoHundred() {
        val store = LiveChatStore(1)
        store.applyPage(2, ChatPage((1..205).map { event(it) }, 205, false))
        assertEquals(205, store.state.value.messages[2]!!.size)
        store.applyPage(2, ChatPage(listOf(event(206)), 206, false))
        assertEquals(1, store.state.value.unread[2])
        store.reading(2); store.applyEvent(2, event(207), notify = true)
        assertNull(store.state.value.unread[2])
    }
    @Test fun malformedEventsAndForeignFriendSendersAreIgnored() {
        val store = LiveChatStore(1)
        store.applyEvent(2, event(1, sender = 9))
        store.applyEvent(2, event(1).copy(text = "x".repeat(2001)))
        store.applyEvent(2, event(1).copy(id = "bad/id"))
        assertTrue(store.state.value.messages.isEmpty())
    }
    @Test fun removedFriendLosesHistoryStatusAndUnreadInThisSession() {
        val store = LiveChatStore(1)
        store.applyPage(2, ChatPage(listOf(event(1)), 1, false))
        store.connected(2, true); store.online(2, true)
        store.forgetFriend(2)
        assertTrue(store.state.value.messages.isEmpty())
        assertTrue(store.state.value.online.isEmpty())
        assertEquals(0L, store.cursor(2))
    }
    private class ReadMarkers : GroupChatReadState {
        val revisions = mutableMapOf<Long, Long>()
        override fun readRevision(groupId: Long) = revisions[groupId] ?: 0L
        override fun markRead(groupId: Long, revision: Long) { revisions[groupId] = revision }
    }

    @Test fun offlineGroupHistoryAfterTheReadCursorIsUnreadButOwnMessagesAreNot() {
        val markers = ReadMarkers().apply { revisions[2] = 1L }
        val store = LiveChatStore(1, markers)
        store.applyPage(-2, ChatPage(listOf(event(1, sender = 3), event(2, sender = 1), event(3, sender = 4)), 3, false))
        assertEquals(1, store.state.value.unread[-2])
        store.applyPage(-2, ChatPage(listOf(event(3, sender = 4)), 3, false))
        assertEquals(1, store.state.value.unread[-2])
    }

    @Test fun reopeningTheAppKeepsReadGroupMessagesReadAndFindsOfflineArrivals() {
        val markers = ReadMarkers()
        val first = LiveChatStore(1, markers)
        first.applyPage(-2, ChatPage(listOf(event(1, sender = 3)), 1, false))
        assertEquals(1, first.state.value.unread[-2])
        first.reading(-2)
        assertNull(first.state.value.unread[-2])
        val restarted = LiveChatStore(1, markers)
        restarted.applyPage(-2, ChatPage(listOf(event(1, sender = 3)), 1, false))
        assertNull(restarted.state.value.unread[-2])
        restarted.applyPage(-2, ChatPage(listOf(event(2, sender = 3)), 2, false))
        assertEquals(1, restarted.state.value.unread[-2])
    }

    @Test fun readingOneGroupDoesNotClearAnotherGroupOrTheFriendWithTheSameId() {
        val markers = ReadMarkers()
        val store = LiveChatStore(1, markers)
        store.applyPage(-2, ChatPage(listOf(event(1, sender = 3)), 1, false))
        store.applyPage(-3, ChatPage(listOf(event(2, sender = 4)), 2, false))
        store.applyPage(2, ChatPage(emptyList(), 0, false))
        store.applyPage(2, ChatPage(listOf(event(1)), 1, false))
        store.reading(-2)
        store.applyPage(-2, ChatPage(listOf(event(3, sender = 3)), 3, false))
        assertNull(store.state.value.unread[-2])
        assertEquals(1, store.state.value.unread[-3])
        assertEquals(1, store.state.value.unread[2])
        assertEquals(3L, markers.revisions[2])
        store.reading(null)
        store.applyPage(-2, ChatPage(listOf(event(4, sender = 3)), 4, false))
        assertEquals(1, store.state.value.unread[-2])
    }

    @Test fun deletingAnUnreadGroupMessageRemovesItsDotWithoutMarkingOtherMessagesRead() {
        val store = LiveChatStore(1)
        store.applyPage(-2, ChatPage(listOf(event(1, sender = 3), event(2, sender = 4)), 2, false))
        assertEquals(2, store.state.value.unread[-2])
        store.applyPage(-2, ChatPage(listOf(event(1, sender = 3, revision = 3, kind = "delete")), 3, false))
        assertEquals(1, store.state.value.unread[-2])
        store.applyPage(-2, ChatPage(listOf(event(2, sender = 4, revision = 4, kind = "delete")), 4, false))
        assertNull(store.state.value.unread[-2])
    }

    @Test fun privateTopicsAreCanonicalAndGroupTopicsAreDistinct() {
        assertEquals("chat:1:2", chatTopic(2, 1))
        assertEquals("group-chat:2", chatTopic(1, -2))
        assertThrows(IllegalArgumentException::class.java) { privateChatTopic(1, 1) }
        assertThrows(IllegalArgumentException::class.java) { privateChatTopic(0, 2) }
    }
}
