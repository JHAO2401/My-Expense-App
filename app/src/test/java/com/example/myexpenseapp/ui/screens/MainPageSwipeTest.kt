package com.example.myexpenseapp.ui.screens

import org.junit.Assert.*
import org.junit.Test

class MainPageSwipeTest {
    @Test fun pagesAdvanceOneAtATimeAndNeverWrap() {
        assertEquals(1,navigationSwipeTarget(0,-500f,60f))
        assertEquals(3,navigationSwipeTarget(2,-2000f,60f))
        assertNull(navigationSwipeTarget(3,-500f,60f))
        assertNull(navigationSwipeTarget(0,500f,60f))
        assertEquals(2,navigationSwipeTarget(3,500f,60f))
        assertEquals(0,navigationSwipeTarget(1,500f,60f))
    }
    @Test fun innerTabsRespectTheirOwnPageCount() {
        assertEquals(1,navigationSwipeTarget(0,-200f,60f,2))
        assertNull(navigationSwipeTarget(1,-200f,60f,2))
        assertEquals(0,navigationSwipeTarget(1,200f,60f,2))
        assertNull(navigationSwipeTarget(0,200f,60f,2))
        assertNull(navigationSwipeTarget(2,200f,60f,2))
        assertNull(navigationSwipeTarget(0,-200f,60f,0))
    }
    @Test fun smallMovementsAndInvalidPagesDoNotNavigate() {
        assertNull(navigationSwipeTarget(1,20f,60f))
        assertNull(navigationSwipeTarget(1,-20f,60f))
        assertNull(navigationSwipeTarget(-1,-100f,60f))
        assertNull(navigationSwipeTarget(4,100f,60f))
    }
}
