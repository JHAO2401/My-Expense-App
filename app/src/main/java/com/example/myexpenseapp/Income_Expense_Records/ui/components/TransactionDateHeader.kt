package com.example.myexpenseapp.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableLongState
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.myexpenseapp.data.entity.Transaction
import com.example.myexpenseapp.data.entity.TransactionTimeline
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.entity.TransactionDay
import com.example.myexpenseapp.data.preferences.AppSettings
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

/** Ticks only while visible, including the next exact seven-day expiry. */
@Composable
fun rememberTransactionClock(records: List<Transaction>): MutableLongState {
    val owner = LocalLifecycleOwner.current
    val clock = remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(owner, records) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (isActive) {
                val now = System.currentTimeMillis()
                clock.longValue = now
                val nextExpiry = records.asSequence()
                    .map { it.date + TransactionTimeline.WINDOW_MILLIS }
                    .filter { it > now }
                    .minOrNull()
                delay(nextExpiry?.let { (it - now).coerceIn(1L, 60_000L) } ?: 60_000L)
            }
        }
    }
    return clock
}

/** Show the date heading above transaction records. */
@Composable
fun TransactionDateHeader(day: TransactionDay, modifier: Modifier = Modifier) {
    val locale = if (AppSettings.currentLanguage == "zh") Locale.SIMPLIFIED_CHINESE else Locale.ENGLISH
    val pattern = if (AppSettings.currentLanguage == "zh") "yyyy年M月d日 · EEEE" else "dd MMM yyyy · EEEE"
    val amount = if (abs(day.netAmount) < 0.005) 0.0 else day.netAmount
    val sign = when {
        amount < 0 -> "−"
        amount > 0 -> "+"
        else -> ""
    }
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            day.date.format(DateTimeFormatter.ofPattern(pattern, locale)),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            sign + AppSettings.formatAmount(abs(amount)),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = when {
                amount < 0 -> com.example.myexpenseapp.ui.theme.LocalMooOnPalette.current.negative
                amount > 0 -> com.example.myexpenseapp.ui.theme.LocalMooOnPalette.current.positive
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 1
        )
    }
}

/** Format the transaction time for display. */
fun transactionTime(timestamp: Long): String =
    DateTimeFormatter.ofPattern("HH:mm")
        .withZone(ZoneId.systemDefault())
        .format(Instant.ofEpochMilli(timestamp))
