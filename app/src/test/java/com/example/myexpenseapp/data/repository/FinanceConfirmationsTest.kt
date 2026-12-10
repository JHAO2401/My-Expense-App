package com.example.myexpenseapp.data.repository

import com.example.myexpenseapp.data.entity.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class FinanceConfirmationsTest {
    @Test fun continueAppliesToOneActionAndTheNextActionAsksAgain()=runBlocking {
        val queue=FinanceConfirmationQueue();queue.attach()
        var writes=0
        suspend fun save()=queue.run {consent->
            if(!consent.budget)throw FinanceConfirmationRequired(FinanceLimitKind.BUDGET)
            writes++
        }
        val first=launch {save()};yield()
        assertEquals(0,writes);queue.request.value!!.respond(true);first.join()
        assertEquals(1,writes);assertNull(queue.request.value)
        val second=launch {save()};yield()
        assertEquals(1,writes);assertNotNull(queue.request.value)
        queue.request.value!!.respond(false);second.join()
        assertEquals(1,writes);assertTrue(second.isCancelled);queue.detach()
    }
    @Test fun cancelAndLeavingTheScreenNeverRunTheSave()=runBlocking {
        val queue=FinanceConfirmationQueue();queue.attach();var writes=0
        val work=launch {queue.run {consent->
            if(!consent.savings)throw FinanceConfirmationRequired(FinanceLimitKind.SAVINGS)
            writes++
        }}
        yield();queue.detach();work.join()
        assertTrue(work.isCancelled);assertEquals(0,writes);assertNull(queue.request.value)
    }
    @Test fun backgroundWorkCannotSilentlyConfirmAndOrdinaryFailuresAreNotRetried()=runBlocking {
        val queue=FinanceConfirmationQueue();var attempts=0
        try {queue.run {attempts++;throw FinanceConfirmationRequired(FinanceLimitKind.BUDGET)};fail()}
        catch(_:FinanceConfirmationRequired) {}
        assertEquals(1,attempts)
        try {queue.run {error("offline")};fail()}catch(e:IllegalStateException) {assertEquals("offline",e.message)}
    }
}
