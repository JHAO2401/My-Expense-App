package com.example.myexpenseapp.ui.screens

import androidx.compose.ui.geometry.Offset
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

@RunWith(JUnit4::class)
class ReceiptCameraControlsTest {
    private val corners = listOf(Offset(.2f, .1f), Offset(.8f, .1f), Offset(.8f, .9f), Offset(.2f, .9f))

    @Test fun acquiresAndFollowsChangesInPaperSizeAndPosition() {
        val tracker = ReceiptOutlineTracker()
        check(tracker.update(corners) == null)
        check(tracker.update(corners) == corners)
        val smaller = corners.map { (it - Offset(.5f, .5f)) * .72f + Offset(.55f, .53f) }
        val followed = checkNotNull(tracker.update(smaller))
        check(followed.indices.all { (followed[it] - smaller[it]).getDistance() < .02f })
        repeat(3) { tracker.update(smaller) }
        val settled = checkNotNull(tracker.update(smaller))
        check(settled.indices.all { (settled[it] - smaller[it]).getDistance() < .004f })
    }

    @Test fun immediatelyClearsTheFrameWhenThePaperIsLost() {
        val tracker = ReceiptOutlineTracker()
        tracker.update(corners); tracker.update(corners)
        check(tracker.update(null) == null)
        check(tracker.update(corners) == null)
        check(tracker.update(corners) == corners)
    }

    @Test fun doesNotLockOntoAlternatingBackgroundEdges() {
        val tracker = ReceiptOutlineTracker()
        repeat(15) { index ->
            val moved = corners.map { it + Offset(if (index % 2 == 0) -.1f else .1f, 0f) }
            check(tracker.update(moved) == null)
        }
    }

    @Test fun cyclesTheRightButtonThroughOnlyTheRequestedPresets() {
        check(nextReceiptZoomPreset(1f, 1f, 15f) == 2f)
        check(nextReceiptZoomPreset(2f, 1f, 15f) == 5f)
        check(nextReceiptZoomPreset(5f, 1f, 15f) == 15f)
        check(nextReceiptZoomPreset(15f, 1f, 15f) == 1f)
        check(nextReceiptZoomPreset(5f, 1f, 10f) == 1f)
    }

    @Test fun capsZoomAt15AndClampsRestored100TimesState() {
        val state = ReceiptCameraZoomState(100f)
        check(state.requested == 15f)
        state.nativeMaximum = 120f
        check(state.maximum == 15f)
        state.nativeMaximum = 8f
        check(state.maximum == 8f)
        check(receiptZoomLabel(1f) == "1×")
        check(receiptZoomLabel(2.5f) == "2.5×")
    }
}
