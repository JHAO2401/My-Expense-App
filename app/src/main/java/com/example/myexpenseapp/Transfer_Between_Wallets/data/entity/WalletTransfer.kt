package com.example.myexpenseapp.data.entity

import kotlinx.serialization.Serializable

/** List problems that can prevent a wallet transfer. */
internal enum class WalletTransferIssue { CARDS, SAME_CARD, AMOUNT, RATE, TOO_SMALL, INSUFFICIENT }
/** Store the confirmed wallets and transfer amount. */
@Serializable
internal data class WalletTransferRequest(val fromId: Long,val toId: Long,val amountCents: Long,val requestId: String)
/** Store updated wallets and the transfer notice. */
@Serializable
internal data class WalletTransferResult(val wallets: List<Wallet>,val notice: UserNotification)
/** Store the result of checking a wallet transfer. */
internal data class WalletTransferCheck(val amountCents: Long?=null,val issue: WalletTransferIssue?=null)
/** Report a transfer rejected by the server. */
internal class WalletTransferRejected(message: String): IllegalStateException(message)

