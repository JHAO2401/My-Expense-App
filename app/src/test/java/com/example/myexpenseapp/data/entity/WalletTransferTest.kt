package com.example.myexpenseapp.data.entity

import org.junit.Assert.*
import org.junit.Test

class WalletTransferTest {
    private val from=Wallet(1,7,"Cash",balance=100.0)
    private val to=Wallet(2,7,"Travel",balance=20.0)

    @Test fun amountUsesBaseCentsAndConvertsTheDisplayCurrency() {
        assertEquals(1250L,checkWalletTransfer(7,from,to,"12.50").amountCents)
        assertEquals(350L,checkWalletTransfer(7,from,to,"7.00",.5).amountCents)
        assertEquals(10000L,checkWalletTransfer(7,from,to,"100.00").amountCents)
    }
    @Test fun invalidPrecisionNonpositiveAndUnavailableExchangeRatesAreRejected() {
        for(value in listOf("","0","-1","1.001","NaN","Infinity","1e2","1,20"))
            assertEquals(value,WalletTransferIssue.AMOUNT,checkWalletTransfer(7,from,to,value).issue)
        assertEquals(WalletTransferIssue.RATE,checkWalletTransfer(7,from,to,"1",Double.NaN).issue)
        assertEquals(WalletTransferIssue.TOO_SMALL,checkWalletTransfer(7,from,to,"0.01",.1).issue)
    }
    @Test fun cardsMustBeDifferentAndOwnedByTheCurrentAccount() {
        assertEquals(WalletTransferIssue.CARDS,checkWalletTransfer(7,null,to,"1").issue)
        assertEquals(WalletTransferIssue.CARDS,checkWalletTransfer(7,from,to.copy(userId=8),"1").issue)
        assertEquals(WalletTransferIssue.SAME_CARD,checkWalletTransfer(7,from,from,"1").issue)
    }
    @Test fun convertedOpeningBalanceCannotBeRoundedUpToFundATransfer() {
        val converted=from.copy(balance=1.005)
        assertEquals(100L,checkWalletTransfer(7,converted,to,"1.00").amountCents)
        assertEquals(WalletTransferIssue.INSUFFICIENT,checkWalletTransfer(7,converted,to,"1.01").issue)
        assertEquals(WalletTransferIssue.INSUFFICIENT,checkWalletTransfer(7,from.copy(balance=.005),to,"0.01").issue)
    }
    @Test fun savingsCannotBeTransferredAndDebtCanReceiveMoney() {
        assertEquals(WalletTransferIssue.INSUFFICIENT,checkWalletTransfer(7,from.copy(balance=0.0,includeSavingsInBalance=true),to,"1").issue)
        assertEquals(WalletTransferIssue.INSUFFICIENT,checkWalletTransfer(7,from,to,"100.01").issue)
        assertEquals(null,checkWalletTransfer(7,from,to.copy(balance=-20.0),"5").issue)
    }
}
