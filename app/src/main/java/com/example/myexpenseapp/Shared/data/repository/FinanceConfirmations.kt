package com.example.myexpenseapp.data.repository

import com.example.myexpenseapp.data.entity.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.atomic.AtomicInteger

/** Store a pending financial limit confirmation. */
internal class FinanceConfirmationRequest(val kind:FinanceLimitKind) {
    private val answer=CompletableDeferred<Boolean>()
    /** Record the user's choice for this confirmation. */
    fun respond(continueAction:Boolean) {answer.complete(continueAction)}
    /** Wait for the user's financial confirmation. */
    suspend fun await():Boolean=answer.await()
}

/** One pending confirmation, scoped to the suspended save. No permanent "allow" preference. */
internal class FinanceConfirmationQueue {
    private val gate=Mutex()
    private val hosts=AtomicInteger()
    private val pending=MutableStateFlow<FinanceConfirmationRequest?>(null)
    val request=pending.asStateFlow()
    /** Register the current finance confirmation screen. */
    fun attach() {hosts.incrementAndGet()}
    /** Remove the closed finance confirmation screen. */
    fun detach() {if(hosts.decrementAndGet()<=0)pending.value?.respond(false)}
    /** Ask the user to confirm this financial limit. */
    suspend fun confirm(kind:FinanceLimitKind):Boolean=gate.withLock {
        if(hosts.get()<=0)throw FinanceConfirmationRequired(kind)
        val request=FinanceConfirmationRequest(kind)
        pending.value=request
        try {request.await()} finally {pending.value=null}
    }
    /** Run the action with any required financial confirmations. */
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
