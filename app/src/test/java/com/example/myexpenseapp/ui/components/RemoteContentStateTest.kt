package com.example.myexpenseapp.ui.components

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.*
import org.junit.Test

class RemoteContentStateTest {
    @Test fun aNewScreenStartsWithAPlaceholder() {
        assertEquals(RemoteContentPhase.LOADING, RemoteContentState().phase)
    }

    @Test fun publishHappensOnlyAfterEveryRequiredResultArrives() = runBlocking {
        val state = RemoteContentState()
        val response = CompletableDeferred<List<Int>>()
        var visible: List<Int>? = null
        val job = launch { state.load(fetch = { response.await() }, publish = { visible = it }) }
        yield()
        assertEquals(RemoteContentPhase.LOADING, state.phase)
        assertNull(visible)
        response.complete(listOf(10, 20))
        job.join()
        assertEquals(listOf(10, 20), visible)
        assertEquals(RemoteContentPhase.READY, state.phase)
    }

    @Test fun anOlderSlowResponseCannotOverwriteANewerRefresh() = runBlocking {
        val state = RemoteContentState()
        val oldResponse = CompletableDeferred<String>()
        var visible = ""
        val old = launch { state.load(fetch = { oldResponse.await() }, publish = { visible = it }) }
        yield()
        state.load(fetch = { "latest" }, publish = { visible = it })
        oldResponse.complete("old")
        old.join()
        assertEquals("latest", visible)
        assertEquals(RemoteContentPhase.READY, state.phase)
    }

    @Test fun backgroundingHidesOldContentAndDiscardsThePendingSnapshot() = runBlocking {
        val state = RemoteContentState()
        val response = CompletableDeferred<String>()
        var visible = ""
        val old = launch { state.load(fetch = { response.await() }, publish = { visible = it }) }
        yield()
        state.invalidate()
        response.complete("outdated")
        old.join()
        assertEquals("", visible)
        assertEquals(RemoteContentPhase.LOADING, state.phase)
    }

    @Test fun failureShowsRetryInsteadOfAnEmptyOrStaleSuccess() = runBlocking {
        val state = RemoteContentState()
        var published = false
        state.load(fetch = { throw IllegalStateException("offline") }, publish = { _: Nothing -> published = true })
        assertFalse(published)
        assertEquals(RemoteContentPhase.ERROR, state.phase)
        assertNotNull(state.failure)
        state.retry()
        assertEquals(1, state.retryKey)
        assertEquals(RemoteContentPhase.LOADING, state.phase)
        state.load(fetch = { emptyList<Int>() }, publish = { published = true })
        assertTrue(published)
        assertNull(state.failure)
        assertEquals(RemoteContentPhase.READY, state.phase)
    }

    @Test fun cancellingALoadDoesNotRevealCachedContent() = runBlocking {
        val state = RemoteContentState()
        try {
            state.load(fetch = { throw CancellationException("left screen") }, publish = { _: Nothing -> fail("Must not publish") })
            fail("Cancellation should propagate")
        } catch (_: CancellationException) {
            assertEquals(RemoteContentPhase.LOADING, state.phase)
            assertNull(state.failure)
        }
    }
}
