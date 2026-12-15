package com.example.myexpenseapp.ui.components

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs

/**
 * Keeps the field's underlying value numeric while displaying large values with K/M suffixes.
 */
object CompactAmountVisualTransformation : VisualTransformation {
    /** Format the amount while the user types. */
    override fun filter(text: AnnotatedString): TransformedText {
        val value = text.text.toDoubleOrNull()
        val display = if (value == null || abs(value) < 1_000.0) {
            text.text
        } else {
            val (scaled, suffix) = when {
                abs(value) >= 1_000_000_000 -> value / 1_000_000_000 to "B"
                abs(value) >= 1_000_000 -> value / 1_000_000 to "M"
                else -> value / 1_000 to "K"
            }
            DecimalFormat("0.##", DecimalFormatSymbols.getInstance(Locale.US)).format(scaled) + suffix
        }

        if (display == text.text) return TransformedText(text, OffsetMapping.Identity)

        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                if (offset <= 0) return 0
                if (offset >= text.length) return display.length
                return (offset.toFloat() / text.length * display.length).toInt().coerceIn(0, display.length)
            }

            override fun transformedToOriginal(offset: Int): Int {
                if (offset <= 0) return 0
                if (offset >= display.length) return text.length
                return (offset.toFloat() / display.length * text.length).toInt().coerceIn(0, text.length)
            }
        }
        return TransformedText(AnnotatedString(display), mapping)
    }
}
