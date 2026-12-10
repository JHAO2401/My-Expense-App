package com.example.myexpenseapp.ui.components

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize

/** Popup coordinates are relative to its owning native window, including floating dialogs. */
internal fun feedbackPopupOffset(host: IntSize, popup: IntSize, preferredTop: Int, margin: Int): IntOffset {
    val maxX = (host.width - popup.width - margin).coerceAtLeast(0)
    val maxY = (host.height - popup.height - margin).coerceAtLeast(0)
    return IntOffset(
        ((host.width - popup.width) / 2).coerceIn(margin.coerceAtMost(maxX), maxX),
        preferredTop.coerceIn(margin.coerceAtMost(maxY), maxY)
    )
}
