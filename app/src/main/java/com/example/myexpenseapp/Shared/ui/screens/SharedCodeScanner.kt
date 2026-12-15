package com.example.myexpenseapp.ui.screens

import com.example.myexpenseapp.ui.components.rememberAppFeedback
import com.example.myexpenseapp.ui.components.FeedbackTone

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import com.example.myexpenseapp.ui.components.AppAlertDialog as AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.example.myexpenseapp.ui.components.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.entity.AppUser
import com.example.myexpenseapp.data.preferences.tr
import com.example.myexpenseapp.data.repository.ExpenseRepository
import com.example.myexpenseapp.data.repository.SocialRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Identify the destination of a scanned code. */
internal sealed interface ScannedCodeTarget {
    /** Store the friend account found by a QR code. */
    data class Friend(val email: String) : ScannedCodeTarget
    /** Store the receipt target found by a scanned code. */
    data class Receipt(val value: String) : ScannedCodeTarget
}

/** Only MyExpense's friend payloads go to friend lookup. Receipt links and IDs stay unchanged. */
internal fun resolveScannedCode(value: String): ScannedCodeTarget =
    parseFriendQrEmail(value)?.let(ScannedCodeTarget::Friend) ?: ScannedCodeTarget.Receipt(value)

/** Extract receipt codes from the scanned text. */
internal fun receiptLookupCodes(values: List<String>): List<String> =
    values.mapNotNull(::receiptCode).filter { resolveScannedCode(it) is ScannedCodeTarget.Receipt }.distinct()

/** Show the account found by the scanned code. */
@Composable
internal fun ScannedFriendResultDialog(email: String, user: AppUser?, onClose: () -> Unit) {
    val context = LocalContext.current
    val repository = remember(context) { ExpenseRepository.getInstance(context) }
    var attempt by remember(email, user?.id) { mutableStateOf(0) }
    var loading by remember(email, user?.id) { mutableStateOf(true) }
    var failed by remember(email, user?.id) { mutableStateOf(false) }
    val appFeedback = rememberAppFeedback()
    LaunchedEffect(email, user?.id, attempt) {
        loading = true
        failed = false
        try {
            var added = false
            val result = if (user == null) tr("Sign in to add this friend.", "请登录后添加好友。") to false
            else withContext(Dispatchers.IO) {
                val friend = repository.getUserByEmail(email)
                when {
                    friend == null -> tr("No account was found for this friend code.", "找不到这个好友码对应的账号。") to false
                    friend.id == user.id -> tr("This is your own QR code.", "这是你自己的二维码。") to false
                    repository.getFriendsByUser(user.id).any { it.id == friend.id } -> tr("You are already friends.", "你们已经是好友。") to false
                    else -> {
                        SocialRepository().requestFriend(friend.id)
                        added = true
                        tr("Friend request sent to ${friend.name}.", "已向 ${friend.name} 发送好友申请。") to false
                    }
                }
            }
            appFeedback.show(result.first, if (added) FeedbackTone.SUCCESS else FeedbackTone.ERROR)
            failed = result.second
            if (!failed) onClose()
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) {
            failed = true
            appFeedback.error(tr("Could not add this friend. Check your connection and retry.", "未能添加好友，请检查网络后重试。"))
        } finally { loading = false }
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(tr("Friend QR", "好友二维码")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(email, style = MaterialTheme.typography.bodyMedium)
                if (loading) CircularProgressIndicator(Modifier.size(24.dp))
                
            }
        },
        confirmButton = {
            com.example.myexpenseapp.ui.components.Button(onClick = onClose) { Text(tr("Done", "完成")) }
        },
        dismissButton = if(failed) ({
            com.example.myexpenseapp.ui.components.OutlinedButton(onClick={attempt++},enabled=!loading) {Text(tr("Retry","重试"))}
        }) else null
    )
}
