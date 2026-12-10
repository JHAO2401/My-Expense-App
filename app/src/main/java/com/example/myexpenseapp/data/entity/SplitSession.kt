package com.example.myexpenseapp.data.entity

import kotlinx.serialization.Serializable

@Serializable
internal data class SplitSessionKey(val ownerId: Long, val billId: String)

@Serializable
internal data class SplitCardApproval(val walletId: Long?,val baseCents: Long,val confirmed: Boolean = true,
    val groupId: Long? = null,val cardName: String? = null)

@Serializable
internal data class SplitSession(
    val ownerId: Long, val billId: String, val revision: Long, val document: SplitBillDocument,
    val status: String = "open", val joined: Boolean = false,
    val groupExpenseId: Long? = null, val transactionId: Long? = null,
    val ownPayment: SplitCardApproval? = null,
    val rejoinUntil: Long? = null, val serverNow: Long = 0,
    val callWindows: Map<String, Long> = emptyMap(),
    val activePeople: List<Long> = emptyList()
) {
    val key get() = SplitSessionKey(ownerId, billId)
}

@Serializable
internal data class SplitSessionListing(
    val ownerId: Long, val billId: String, val title: String, val ownerName: String,
    val joined: Boolean, val groupId: Long? = null, val updatedAt: Long = 0,
    val status: String = "open", val ownConfirmed: Boolean = false, val allConfirmed: Boolean = false,
    val canJoin: Boolean = true, val rejoinUntil: Long? = null, val serverNow: Long = 0,
    val unread: Boolean = false, val inside: Boolean = false
) {
    val key get() = SplitSessionKey(ownerId, billId)
}
