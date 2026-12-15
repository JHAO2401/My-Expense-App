package com.example.myexpenseapp.data.entity

import java.math.BigDecimal
import java.math.RoundingMode

/** Check the wallets, amount, and available balance. */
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
