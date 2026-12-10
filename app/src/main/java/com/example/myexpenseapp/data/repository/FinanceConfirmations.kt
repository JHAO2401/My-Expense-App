package com.example.myexpenseapp.data.repository

import com.example.myexpenseapp.data.entity.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.atomic.AtomicInteger

internal class FinanceConfirmationRequest(val kind:FinanceLimitKind) {
    private val answer=CompletableDeferred<Boolean>()
    fun respond(continueAction:Boolean) {answer.complete(continueAction)}
    suspend fun await():Boolean=answer.await()
}

/** One pending confirmation, scoped to the suspended save. No permanent "allow" preference. */
internal class FinanceConfirmationQueue {
    private val gate=Mutex()
    private val hosts=AtomicInteger()
    private val pending=MutableStateFlow<FinanceConfirmationRequest?>(null)
    val request=pending.asStateFlow()
    fun attach() {hosts.incrementAndGet()}
    fun detach() {if(hosts.decrementAndGet()<=0)pending.value?.respond(false)}
    suspend fun confirm(kind:FinanceLimitKind):Boolean=gate.withLock {
        if(hosts.get()<=0)throw FinanceConfirmationRequired(kind)
        val request=FinanceConfirmationRequest(kind)
        pending.value=request
        try {request.await()} finally {pending.value=null}
    }
    suspend fun <T> run(action:suspend(FinanceConsent)->T):T {
        var consent=FinanceConsent()
        while(true) {
            try {return action(consent)}
            catch(cancelled:CancellationException) {throw cancelled}
            catch(error:Exception) {
                val kind=financeLimitKind(error) ?: throw error
                if(if(kind==FinanceLimitKind.BUDGET)consent.budget else consent.savings)throw error
                if(!confirm(kind))throw CancellationException("Financial action cancelled")
                consent=if(kind==FinanceLimitKind.BUDGET)consent.copy(budget=true) else consent.copy(savings=true)
            }
        }
    }
}
internal val FinanceConfirmations=FinanceConfirmationQueue()
