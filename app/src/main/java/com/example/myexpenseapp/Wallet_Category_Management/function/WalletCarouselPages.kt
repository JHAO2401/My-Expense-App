package com.example.myexpenseapp.ui.screens

/** A finite virtual window, recentered while idle, makes both swipe directions continuous. */
internal object WalletCarouselPages {
    const val LOOP_PAGE_COUNT = 1_000_000

    /** Count the pages used by the wallet carousel. */
    fun pageCount(walletCount: Int): Int = if (walletCount > 1) LOOP_PAGE_COUNT else 1

    /** Find the wallet shown on this carousel page. */
    fun walletIndex(page: Int, walletCount: Int): Int =
        if (walletCount > 0) Math.floorMod(page, walletCount) else 0

    /** Choose the starting page for the selected wallet. */
    fun initialPage(walletIndex: Int, walletCount: Int): Int {
        if (walletCount <= 1) return 0
        val middle = LOOP_PAGE_COUNT / 2
        return middle - middle % walletCount + walletIndex.coerceIn(0, walletCount - 1)
    }

    /** Check whether the carousel needs to move back to its centre. */
    fun shouldRecenter(page: Int, walletCount: Int): Boolean =
        walletCount > 1 && (page < 100 || page >= LOOP_PAGE_COUNT - 100)
}
