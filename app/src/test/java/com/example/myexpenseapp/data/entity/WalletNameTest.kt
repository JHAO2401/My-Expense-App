package com.example.myexpenseapp.data.entity

import org.junit.Assert.*
import org.junit.Test

class WalletNameTest {
    private val cards=listOf(Wallet(11,1,"Main Wallet"),Wallet(12,1,"Travel"),Wallet(21,2,"Holiday"))

    @Test fun duplicateNamesIgnoreCaseAndOuterWhitespace() {
        for(name in listOf("Travel","travel"," TRAVEL ","\tTravel\n"))
            assertTrue(walletNameExists(cards,1,name))
        assertFalse(walletNameExists(cards,1,"New card"))
        assertFalse(walletNameExists(cards,1,"   "))
    }

    @Test fun anotherAccountCanUseTheSameNameAndOwnCardIsExcludedWhenEditing() {
        assertFalse(walletNameExists(cards,1,"Holiday"))
        assertFalse(walletNameExists(cards,1,"travel",exceptId=12))
        assertTrue(walletNameExists(cards,1,"Main Wallet",exceptId=12))
        assertTrue(walletNameExists(cards,2,"Holiday",exceptId=12))
    }

    @Test fun savedNamesWithOuterSpacesAndChineseNamesAreAlsoCompared() {
        val legacy=cards+Wallet(13,1," Food ")+Wallet(14,1,"日常")
        assertTrue(walletNameExists(legacy,1,"food"))
        assertTrue(walletNameExists(legacy,1," 日常 "))
        assertFalse(walletNameExists(legacy,1,"旅行"))
    }
}
