package com.example.myexpenseapp.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.entity.SplitDebtPair
import com.example.myexpenseapp.data.entity.SplitPerson
import com.example.myexpenseapp.data.preferences.tr
import com.example.myexpenseapp.ui.components.OutlinedButton

/** Show the participant's loans and remaining debt. */
@Composable
internal fun SplitPersonLoanDetails(
    person: SplitPerson,
    pairs: List<SplitDebtPair>,
    currentUserId: Long,
    busy: Boolean,
    onSettle: (SplitDebtPair) -> Unit
) {
    Column(Modifier.fillMaxWidth().testTag("split-loans-" + person.id), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        pairs.forEach { pair ->
            val key = person.id + "-" + pair.key
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth().testTag("split-debt-" + key)
            ) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(pair.borrower.name + tr(" owes ", " 欠 ") + pair.lender.name,
                            style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.testTag("split-debt-party-" + key))
                        Text(debtBaseDisplay(pair.remainingCents), fontWeight = FontWeight.Bold,
                            modifier = Modifier.testTag("split-debt-amount-" + key))
                    }
                    if (pair.involves(currentUserId)) {
                        OutlinedButton(onClick = { onSettle(pair) }, enabled = !busy,
                            modifier = Modifier.heightIn(min = 44.dp).testTag("split-debt-settle-" + key)) {
                            Text(tr("Settle", "结清"))
                        }
                    }
                }
            }
        }
    }
}
