package com.example.myexpenseapp.ui.components

import androidx.compose.ui.unit.IntSize
import org.junit.Assert.*
import org.junit.Test

class FeedbackPopupPlacementTest {
    @Test fun floatingDialogsUseTheirOwnWidthInsteadOfTheScreenWidth() {
        val position = feedbackPopupOffset(IntSize(280,300),IntSize(248,70),72,16)
        assertEquals(16, position.x)
        assertEquals(72, position.y)
    }
    @Test fun shortKeyboardWindowsClampTheNoticeVertically() {
        val host = IntSize(320,160)
        val popup = IntSize(288,110)
        val result = feedbackPopupOffset(host,popup,100,16)
        assertTrue(result.y >= 0)
        assertTrue(result.y + popup.height <= host.height - 16)
    }
    @Test fun phoneDialogLandscapeAndTabletBoundsRemainSafe() {
        for (host in listOf(IntSize(240,150),IntSize(320,600),IntSize(720,300),IntSize(1200,900))) {
            val popup = IntSize((host.width-32).coerceAtMost(480), minOf(host.height-32,130))
            val point = feedbackPopupOffset(host,popup,200,16)
            assertTrue(point.x >= 16 && point.y >= 16)
            assertTrue(point.x + popup.width <= host.width - 16)
            assertTrue(point.y + popup.height <= host.height - 16)
        }
    }
}
