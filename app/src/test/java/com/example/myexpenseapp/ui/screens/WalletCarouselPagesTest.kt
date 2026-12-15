package com.example.myexpenseapp.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WalletCarouselPagesTest {
    @Test fun swipingBeyondLastWalletReturnsToFirst() {
        val start = WalletCarouselPages.initialPage(2, 3)
        assertEquals(2, WalletCarouselPages.walletIndex(start, 3))
        assertEquals(0, WalletCarouselPages.walletIndex(start + 1, 3))
        assertEquals(1, WalletCarouselPages.walletIndex(start + 2, 3))
    }

    @Test fun swipingBackBeforeFirstWalletReturnsToLast() {
        val start = WalletCarouselPages.initialPage(0, 3)
        assertEquals(2, WalletCarouselPages.walletIndex(start - 1, 3))
        assertEquals(1, WalletCarouselPages.walletIndex(start - 2, 3))
    }

    @Test fun startingPageRestoresEverySelectedWalletAwayFromEdges() {
        for (count in 2..12) {
            for (selected in 0 until count) {
                val page = WalletCarouselPages.initialPage(selected, count)
                assertEquals(selected, WalletCarouselPages.walletIndex(page, count))
                assertTrue(page > 100)
                assertTrue(page < WalletCarouselPages.pageCount(count) - 100)
            }
        }
    }

    @Test fun longSwipeSequenceKeepsWalletOrderAcrossManyCycles() {
        val start = WalletCarouselPages.initialPage(1, 5)
        val indices = (-50..50).map { WalletCarouselPages.walletIndex(start + it, 5) }
        assertEquals(listOf(1, 2, 3, 4, 0), indices.take(5))
        indices.zipWithNext().forEach { (before, after) -> assertEquals((before + 1) % 5, after) }
    }

    @Test fun recenteringEitherEdgeKeepsTheSameVisibleWallet() {
        for (edge in listOf(0, WalletCarouselPages.LOOP_PAGE_COUNT - 1)) {
            assertTrue(WalletCarouselPages.shouldRecenter(edge, 7))
            val selected = WalletCarouselPages.walletIndex(edge, 7)
            val centered = WalletCarouselPages.initialPage(selected, 7)
            assertEquals(selected, WalletCarouselPages.walletIndex(centered, 7))
            assertFalse(WalletCarouselPages.shouldRecenter(centered, 7))
        }
    }

    @Test fun emptyAndSingleWalletDoNotCreateDuplicatePages() {
        for (count in 0..1) {
            assertEquals(1, WalletCarouselPages.pageCount(count))
            assertEquals(0, WalletCarouselPages.initialPage(0, count))
            assertEquals(0, WalletCarouselPages.walletIndex(0, count))
            assertFalse(WalletCarouselPages.shouldRecenter(0, count))
        }
    }
}
