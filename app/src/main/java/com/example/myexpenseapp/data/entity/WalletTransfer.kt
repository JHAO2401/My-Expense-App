package com.example.myexpenseapp.data.entity

import java.math.BigDecimal
import java.math.RoundingMode
import kotlinx.serialization.Serializable

internal enum class WalletTransferIssue { CARDS, SAME_CARD, AMOUNT, RATE, TOO_SMALL, INSUFFICIENT }
@Serializable
internal data class WalletTransferRequest(val fromId: Long,val toId: Long,val amountCents: Long,val requestId: String)
@Serializable
internal data class WalletTransferResult(val wallets: List<Wallet>,val notice: UserNotification)
internal data class WalletTransferCheck(val amountCents: Long?=null,val issue: WalletTransferIssue?=null)
internal class WalletTransferRejected(message: String): IllegalStateException(message)

internal fun checkWalletTransfer(userId: Long,from: Wallet?,to: Wallet?,input: String,basePerUnit: Double=1.0): WalletTransferCheck {
    if(from==null || to==null || from.userId!=userId || to.userId!=userId)return WalletTransferCheck(issue=WalletTransferIssue.CARDS)
    if(from.id==to.id)return WalletTransferCheck(issue=WalletTransferIssue.SAME_CARD)
    if(!Regex("^[0-9]+(\\.[0-9]{1,2})?$").matches(input.trim()))return WalletTransferCheck(issue=WalletTransferIssue.AMOUNT)
    val amount=input.trim().toBigDecimalOrNull()
    if(amount==null || amount<=BigDecimal.ZERO)return WalletTransferCheck(issue=WalletTransferIssue.AMOUNT)
    if(!basePerUnit.isFinite() || basePerUnit<=0)return WalletTransferCheck(issue=WalletTransferIssue.RATE)
    val cents=runCatching {amount.multiply(BigDecimal.valueOf(basePerUnit)).movePointRight(2)
        .setScale(0,RoundingMode.HALF_UP).longValueExact()}.getOrNull()
    if(cents==null || cents>100_000_000_000_000L)return WalletTransferCheck(issue=WalletTransferIssue.AMOUNT)
    if(cents<=0)return WalletTransferCheck(issue=WalletTransferIssue.TOO_SMALL)
    val available=runCatching {BigDecimal.valueOf(from.balance)}.getOrNull()
    if(available==null || BigDecimal.valueOf(cents,2)>available)return WalletTransferCheck(issue=WalletTransferIssue.INSUFFICIENT)
    return WalletTransferCheck(amountCents=cents)
}
