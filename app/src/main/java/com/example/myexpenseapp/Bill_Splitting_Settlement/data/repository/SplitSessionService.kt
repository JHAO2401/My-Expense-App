package com.example.myexpenseapp.data.repository

import com.example.myexpenseapp.data.entity.*

/** Define shared split session operations. */
internal interface SplitSessionService {
    /** Load the user's shared split sessions. */
    suspend fun sessions(): List<SplitSessionListing>
    /** Load wallets available for split payments. */
    suspend fun paymentWallets(userId: Long): List<Wallet>? = null
    /** Prepare the receipt and people for sharing. */
    suspend fun prepare(document: SplitBillDocument, photos: List<String>, originals: List<String?>): SplitBillDocument
    /** Publish the split for other people to join. */
    suspend fun publish(document: SplitBillDocument, revision: Long?): SplitSession
    /** Load the latest shared split session. */
    suspend fun read(key: SplitSessionKey): SplitSession
    /** Join the selected split session. */
    suspend fun join(key: SplitSessionKey): SplitSession
    /** Update an item assignment in the shared split. */
    suspend fun assign(key: SplitSessionKey, item: Int, person: String, undo: Boolean, requestId: String): SplitSession
    /** Update one person's share percentage. */
    suspend fun setPercentage(key: SplitSessionKey, person: String, basisPoints: Int, requestId: String): SplitSession {
        error("Percentage splitting is unavailable.")
    }
    /** Choose who will pay another person's share. */
    suspend fun coverShare(session: SplitSession, personId: String): SplitSession {
        error("Covering a share is unavailable.")
    }
    /** Save the confirmed shared split. */
    suspend fun saveSession(session: SplitSession, walletId: Long?): SplitSession
    /** Leave the current split session. */
    suspend fun leave(key: SplitSessionKey) {}
    /** Update the user's presence in the conversation. */
    suspend fun presence(key: SplitSessionKey, clientId: String, active: Boolean) {}
    /** Confirm the wallet used for this split. */
    suspend fun confirmCard(session: SplitSession, walletId: Long?, confirmed: Boolean): SplitSession {
        error("Card confirmation is unavailable.")
    }
    /** Hide this split from the user's recent list. */
    suspend fun hideSession(key: SplitSessionKey) { error("Recent split removal is unavailable.") }
    /** End the current split session. */
    suspend fun closeSession(billId: String)
}
