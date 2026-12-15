package com.example.myexpenseapp.ui.screens

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.example.myexpenseapp.data.entity.SavingsGoal
import com.example.myexpenseapp.data.preferences.tr
import com.example.myexpenseapp.ui.components.AppAlertDialog
import com.example.myexpenseapp.ui.components.Button
import com.example.myexpenseapp.ui.components.MooOnActionLabel
import com.example.myexpenseapp.ui.components.MooOnDialogArt
import com.example.myexpenseapp.ui.components.OutlinedButton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Confirm resetting this savings goal's progress. */
@Composable
internal fun ResetSavingsProgressDialog(goal: SavingsGoal, onReset: suspend () -> Unit, onClose: () -> Unit) {
    var busy by remember(goal.id) { mutableStateOf(false) }
    var error by remember(goal.id) { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    AppAlertDialog(
        onDismissRequest = { if (!busy) onClose() },
        art = MooOnDialogArt.SAVINGS,
        title = { Text(tr("Reset savings progress?", "重置储蓄进度？")) },
        text = {
            Text(goal.name)
            Text(tr("This sets the goal's saved progress to zero. Wallet balances and contribution history will stay unchanged.",
                "此操作会将目标的已存进度清零，钱包余额和存入记录会保留。"))
            error?.let { Text(it, Modifier.testTag("savings-reset-error"), color = MaterialTheme.colorScheme.error) }
        },
        confirmButton = {
            Button(enabled = !busy, modifier = Modifier.testTag("savings-reset-confirm"), onClick = {
                if (busy) return@Button
                busy = true; error = null
                scope.launch {
                    try { onReset(); onClose() }
                    catch (cancelled: CancellationException) { throw cancelled }
                    catch (_: Exception) { error = tr("Could not reset savings. Check the current progress and retry.",
                        "储蓄未能重置，请检查当前进度后重试。") }
                    finally { busy = false }
                }
            }) { MooOnActionLabel(if (busy) tr("Saving…", "保存中…") else tr("Reset", "重置")) }
        },
        dismissButton = {
            OutlinedButton(enabled = !busy, onClick = onClose) { Text(tr("Cancel", "取消")) }
        }
    )
}
