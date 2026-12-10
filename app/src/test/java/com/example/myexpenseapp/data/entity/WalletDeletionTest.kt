package com.example.myexpenseapp.data.entity

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WalletDeletionTest {
    private val empty = Wallet(userId = 1, name = "Card")

    @Test fun onlyFiniteZeroBalancesCanBeDeleted() {
        assertTrue(empty.canDeleteCard())
        listOf(500.0, -1.0, 0.01, -0.01, 0.000001, Double.NaN, Double.POSITIVE_INFINITY)
            .forEach { balance -> assertFalse("Must preserve balance $balance", empty.copy(balance = balance).canDeleteCard()) }
    }

    @Test fun includedSavingsPreventDeletingACardThatDisplaysMoney() {
        val savingsCard = empty.copy(includeSavingsInBalance = true)
        assertFalse(savingsCard.canDeleteCard(savingsTotal = 100.0))
        assertTrue(savingsCard.canDeleteCard(savingsTotal = 0.0))
        assertTrue(empty.canDeleteCard(savingsTotal = 100.0))
    }
}
