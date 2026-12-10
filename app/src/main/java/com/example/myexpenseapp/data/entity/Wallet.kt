package com.example.myexpenseapp.data.entity

import kotlinx.serialization.Serializable

@Serializable
data class Wallet(
    val id: Long = 0,
    val userId: Long,
    val name: String,
    val balance: Double = 0.0,
    val currency: String = "MYR",
    val color: String = "#7968F2",
    val isDefault: Boolean = false,
    val includeSavingsInBalance: Boolean = false
)

/** Card names are unique within one account; editing a card excludes its own saved name. */
internal fun walletNameExists(wallets: List<Wallet>,userId: Long,name: String,exceptId: Long? = null): Boolean {
    val key=name.trim().lowercase(java.util.Locale.ROOT)
    return key.isNotEmpty() && wallets.any {
        it.userId==userId && it.id!=exceptId && it.name.trim().lowercase(java.util.Locale.ROOT)==key
    }
}

/** Both positive balances and debt must be settled before deleting a card. */
fun Wallet.canDeleteCard(savingsTotal: Double = 0.0): Boolean =
    balance.isFinite() && balance == 0.0 &&
        (!includeSavingsInBalance || (savingsTotal.isFinite() && savingsTotal == 0.0))
