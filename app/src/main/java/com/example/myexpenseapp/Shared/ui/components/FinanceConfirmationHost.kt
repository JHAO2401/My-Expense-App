package com.example.myexpenseapp.ui.components

import androidx.compose.material3.Text
import com.example.myexpenseapp.ui.components.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.example.myexpenseapp.data.entity.FinanceLimitKind
import com.example.myexpenseapp.data.preferences.tr
import com.example.myexpenseapp.data.repository.FinanceConfirmationQueue
import com.example.myexpenseapp.data.repository.FinanceConfirmations

/** Show financial limit confirmations for the current screen. */
@Composable
internal fun FinanceConfirmationHost(queue:FinanceConfirmationQueue=FinanceConfirmations) {
    DisposableEffect(queue) {queue.attach();onDispose {queue.detach()}}
    val request by queue.request.collectAsState()
    request?.let {pending->
        val budget=pending.kind==FinanceLimitKind.BUDGET
        AppAlertDialog(onDismissRequest={pending.respond(false)},
            title={Text(if(budget)tr("Budget reached","已达预算") else tr("Savings target reached","已达储蓄目标"))},
            text={Text(if(budget)tr("This expense goes over your budget. Continue?","这笔支出会超出预算，要继续吗？")
                else tr("This deposit goes over your savings target. Continue?","这笔存入会超出储蓄目标，要继续吗？"))},
            confirmButton={com.example.myexpenseapp.ui.components.Button(onClick={pending.respond(true)},modifier=Modifier.testTag("finance-continue")) {Text(tr("Continue","继续"))}},
            dismissButton={com.example.myexpenseapp.ui.components.OutlinedButton(onClick={pending.respond(false)},modifier=Modifier.testTag("finance-cancel")) {Text(tr("Cancel","取消"))}})
    }
}
