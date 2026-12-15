package com.example.myexpenseapp.ui.screens

/** Deliver a visible code once; a different code or removing it from view allows another lookup. */
internal class ReceiptCodeDeliveryGate {
    private var held: String? = null
    private var missingSince: Long? = null

    /** Accept a new code and ignore repeated scans. */
    fun accept(code: String?, now: Long): String? {
        if (code == null) {
            val missing = missingSince ?: now.also { missingSince = it }
            if (now - missing >= 800) held = null
            return null
        }
        missingSince = null
        if (code == held) return null
        held = code
        return code
    }
}
