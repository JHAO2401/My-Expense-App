package com.example.myexpenseapp.data.repository

import com.example.myexpenseapp.data.entity.*

internal interface SplitSessionService {
    suspend fun sessions(): List<SplitSessionListing>
    suspend fun paymentWallets(userId: Long): List<Wallet>? = null
    suspend fun prepare(document: SplitBillDocument, photos: List<String>, originals: List<String?>): SplitBillDocument
    suspend fun publish(document: SplitBillDocument, revision: Long?): SplitSession
    suspend fun read(key: SplitSessionKey): SplitSession
    suspend fun join(key: SplitSessionKey): SplitSession
    suspend fun assign(key: SplitSessionKey, item: Int, person: String, undo: Boolean, requestId: String): SplitSession
    suspend fun setPercentage(key: SplitSessionKey, person: String, basisPoints: Int, requestId: String): SplitSession {
        error("Percentage splitting is unavailable.")
    }
    suspend fun coverShare(session: SplitSession, personId: String): SplitSession {
        error("Covering a share is unavailable.")
    }
    suspend fun saveSession(session: SplitSession, walletId: Long?): SplitSession
    suspend fun leave(key: SplitSessionKey) {}
    suspend fun presence(key: SplitSessionKey, clientId: String, active: Boolean) {}
    suspend fun confirmCard(session: SplitSession, walletId: Long?, confirmed: Boolean): SplitSession {
        error("Card confirmation is unavailable.")
    }
    suspend fun hideSession(key: SplitSessionKey) { error("Recent split removal is unavailable.") }
    suspend fun closeSession(billId: String)
}
