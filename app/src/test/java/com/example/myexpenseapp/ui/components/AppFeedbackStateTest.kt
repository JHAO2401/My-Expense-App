package com.example.myexpenseapp.ui.components

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.*
import org.junit.Test

class AppFeedbackStateTest {
    @Test fun repeatedIdenticalErrorsGetANewExpiryAndOldDismissalsCannotRemoveThem() {
        val state = AppFeedbackState()
        state.error("Enter a name")
        val first = state.notice!!
        state.error("Enter a name")
        val latest = state.notice!!
        assertTrue(latest.id > first.id)
        state.dismiss(first.id)
        assertEquals(latest, state.notice)
        state.dismiss(latest.id)
        assertNull(state.notice)
    }

    @Test fun aSuccessReplacesAnErrorAndBlankMessagesDoNotEraseIt() {
        val state = AppFeedbackState()
        state.error("Invalid amount")
        state.success("Saved")
        val saved = state.notice!!
        state.error("  ")
        assertEquals(saved, state.notice)
        assertEquals(FeedbackTone.SUCCESS, saved.tone)
    }

    @Test fun onlyTheFrontmostDialogHostsTheNoticeAndClosingItReturnsToThePreviousWindow() {
        val state = AppFeedbackState()
        val first = state.nextWindowId()
        val second = state.nextWindowId()
        state.registerWindow(first)
        state.registerWindow(second)
        assertEquals(second, state.activeWindow)
        state.unregisterWindow(first)
        assertEquals(second, state.activeWindow)
        state.unregisterWindow(second)
        assertEquals(0L, state.activeWindow)
    }

    @Test fun aNestedWindowStaysInFrontEvenIfItsParentRegistersLater() {
        val state = AppFeedbackState()
        val parent = state.nextWindowId()
        val nested = state.nextWindowId()
        state.registerWindow(nested, depth = 2)
        state.registerWindow(parent, depth = 1)
        assertEquals(nested, state.activeWindow)
        state.unregisterWindow(nested)
        assertEquals(parent, state.activeWindow)
    }

    @Test fun actionResultsReportFailuresAndSuccessOnlyAfterCompletion() = runBlocking {
        val state = AppFeedbackState()
        state.launch(this, "Saved") { throw IllegalArgumentException("Invalid amount") }.join()
        assertEquals(FeedbackTone.ERROR, state.notice?.tone)
        assertEquals("Invalid amount", state.notice?.message)
        val gate = CompletableDeferred<Unit>()
        val saving = state.launch(this, "Saved") { gate.await() }
        yield()
        assertEquals(FeedbackTone.ERROR, state.notice?.tone)
        gate.complete(Unit)
        saving.join()
        assertEquals(FeedbackTone.SUCCESS, state.notice?.tone)
        assertEquals("Saved", state.notice?.message)
    }

    @Test fun cancelledActionsDoNotReportASuccessOrAnError() = runBlocking {
        val state = AppFeedbackState()
        val saving = state.launch(this, "Saved") { throw CancellationException("left screen") }
        saving.join()
        assertNull(state.notice)
        val pending = state.launch(this, "Saved") { CompletableDeferred<Unit>().await() }
        yield()
        pending.cancelAndJoin()
        assertNull(state.notice)
    }
}
