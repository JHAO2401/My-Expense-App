package com.example.myexpenseapp.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.preferences.tr
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/** Show whether the bill is custom or group-based. */
@Composable
internal fun SplitTypeBadge(group: Boolean? = null, modifier: Modifier = Modifier) {
    Surface(modifier, shape = RoundedCornerShape(7.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = .55f))) {
        Text(if (group == null) tr("Split bill", "分账") else if (group) tr("Group", "群组") else "Custom",
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
    }
}

/** Show the record time and split type. */
@Composable
internal fun TransactionTimeWithSplitBadge(time: String,split: Boolean,modifier: Modifier = Modifier) {
    FlowRow(modifier,horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
        Text(time,modifier=Modifier.align(Alignment.CenterVertically).testTag("transaction-time"),
            style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=1)
        if(split)SplitTypeBadge(modifier=Modifier.align(Alignment.CenterVertically).testTag("transaction-split-badge"))
    }
}

/** Update the time used by split countdowns. */
@Composable
internal fun rememberSplitClock(serverNow: Long = 0): State<Long> {
    val clock = remember(serverNow) { mutableLongStateOf(if (serverNow > 0) serverNow else System.currentTimeMillis()) }
    LaunchedEffect(serverNow) {
        val started = android.os.SystemClock.elapsedRealtime()
        val initial = if (serverNow > 0) serverNow else System.currentTimeMillis()
        while (isActive) {
            clock.longValue = initial + android.os.SystemClock.elapsedRealtime() - started
            delay(250)
        }
    }
    return clock
}

/** Format the time left for this split. */
internal fun splitCountdown(until: Long, now: Long): String {
    val seconds = ((until - now).coerceAtLeast(0) + 999) / 1000
    return "%d:%02d".format(java.util.Locale.US, seconds / 60, seconds % 60)
}
