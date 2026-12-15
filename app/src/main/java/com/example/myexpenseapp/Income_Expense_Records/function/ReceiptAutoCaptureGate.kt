package com.example.myexpenseapp.ui.screens

import kotlin.math.abs
import kotlin.math.hypot

/** Wait for a readable, stationary page, then require its removal before another automatic capture. */
internal class ReceiptAutoCaptureGate {
    private var reference: FloatArray? = null
    private var stableSince = 0L
    private var missingSince: Long? = null
    var awaitingNewPage = false
        private set

    /** Mark the automatic capture as completed. */
    fun captured() { awaitingNewPage = true; reference = null; missingSince = null }

    /** Check whether the receipt is steady enough to capture. */
    fun update(corners: FloatArray?, readable: Boolean, now: Long): Boolean {
        if (corners == null || corners.size != 8 || corners.any { !it.isFinite() }) {
            reference = null
            val missing = missingSince ?: now.also { missingSince = it }
            if (now - missing >= 800) awaitingNewPage = false
            return false
        }
        missingSince = null
        if (awaitingNewPage) return false
        val area = abs((0..3).sumOf { i ->
            val a = i * 2; val b = ((i + 1) % 4) * 2
            (corners[a] * corners[b + 1] - corners[b] * corners[a + 1]).toDouble()
        }) / 2
        if (!readable || area !in .08.. .94 || corners.any { it !in .01f.. .99f }) {
            reference = null
            return false
        }
        val previous = reference
        val moved = previous == null || (0..3).any {
            hypot(corners[it * 2] - previous[it * 2], corners[it * 2 + 1] - previous[it * 2 + 1]) > .018f
        }
        if (moved) {
            reference = corners.copyOf()
            stableSince = now
            return false
        }
        if (now - stableSince < 1200) return false
        captured()
        return true
    }
}
