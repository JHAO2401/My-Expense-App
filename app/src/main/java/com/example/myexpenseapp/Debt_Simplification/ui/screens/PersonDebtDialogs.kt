package com.example.myexpenseapp.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Handshake
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.myexpenseapp.data.entity.*
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.preferences.tr
import com.example.myexpenseapp.data.repository.PersonDebtRepository
import com.example.myexpenseapp.data.repository.PersonDebtService
import com.example.myexpenseapp.data.repository.PersonDebtUnavailable
import com.example.myexpenseapp.ui.components.MooOnDialogArt
import com.example.myexpenseapp.ui.components.OutlinedButton
import com.example.myexpenseapp.ui.components.OutlinedTextField
import com.example.myexpenseapp.ui.components.TextButton
import com.example.myexpenseapp.ui.components.rememberAppFeedback
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.math.BigDecimal

/** Format debt in the selected display currency. */
internal fun debtBaseDisplay(cents: Long): String {
    val code = AppSettings.currentCurrency.code
    if (!AppSettings.hasExchangeRate(code)) return splitDisplay(cents, "MYR")
    val amount = BigDecimal.valueOf(cents, 2)
        .multiply(BigDecimal.valueOf(AppSettings.convertFromBaseCurrency(1.0)))
    return AppSettings.currentCurrency.symbol + " " + String.format(java.util.Locale.US, "%,.2f", amount)
}

private fun debtEntryCurrency(): String =
    AppSettings.currentCurrency.code.takeIf { AppSettings.hasExchangeRate(it) } ?: "MYR"

private fun debtBaseCents(input: String, currency: String): Long? {
    val cents = debtInputCents(input) ?: return null
    return runCatching {
        BigDecimal.valueOf(AppSettings.convertToBaseMoney(cents / 100.0, currency))
            .movePointRight(2).longValueExact()
    }.getOrNull()?.takeIf { it in 1..100_000_000_000_000L }
}

/** Review and confirm a debt repayment. */
@Composable
internal fun DebtSettlementDialog(
    userId: Long,
    person: SplitPerson,
    owedToYou: Boolean,
    outstandingCents: Long,
    api: PersonDebtService,
    onClose: () -> Unit,
    onSaved: (PersonDebtResult) -> Unit,
    key: SplitSessionKey? = null
) {
    val scope = rememberCoroutineScope()
    val feedback = rememberAppFeedback()
    val reviewed = rememberSaveable(person.id, key) { if (owedToYou) outstandingCents else -outstandingCents }
    val changed = reviewed != if (owedToYou) outstandingCents else -outstandingCents
    var partial by rememberSaveable(person.id, key) { mutableStateOf(false) }
    var amount by rememberSaveable(person.id, key) { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf(api.pending(userId)) }
    val currency = debtEntryCurrency()
    val cents = (if (partial) debtBaseCents(amount, currency) else outstandingCents)
        ?.takeIf { it in 1..outstandingCents }

    SocialActionDialog(
        title = if (pending == null) tr("Settle debt?", "结清欠款？") else tr("Retry previous request", "重试上一笔请求"),
        subtitle = "",
        icon = Icons.Outlined.Handshake,
        confirmLabel = when {
            pending != null -> tr("Retry", "重试")
            partial -> tr("Record repayment", "记录还款")
            else -> tr("Settle", "结清")
        },
        onConfirm = {
            val request = pending ?: cents?.takeUnless { changed }?.let {
                PersonDebtRequest(
                    if (owedToYou) "RECEIVE" else "REPAY", userId, person, 0,
                    it, outstandingCents, !partial, settlementKey = key, recordOnly = true
                )
            }
            if (!busy && request != null) {
                busy = true
                scope.launch {
                    try {
                        onSaved(api.execute(request))
                        pending = null
                        onClose()
                        feedback.success(tr("Repayment recorded", "还款已记录"))
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        pending = api.pending(userId)
                        feedback.error(error.message ?: tr("Could not settle the debt. Retry.", "未能结清欠款，请重试。"))
                    } finally {
                        busy = false
                    }
                }
            }
        },
        onDismiss = onClose,
        busy = busy,
        confirmEnabled = pending != null || !changed && cents != null,
        confirmTag = if (key == null) "confirm-debt-settlement" else "confirm-split-debt-settle",
        art = MooOnDialogArt.RECORD
    ) {
        val previous = pending
        if (previous != null) {
            Text(previous.person.name)
            Text(previous.quote?.let { splitDisplay(previous.amountCents, it.currency) }
                ?: debtBaseDisplay(previous.amountCents))
        } else {
            Text(personDebtLabel(person, owedToYou))
            Text(debtBaseDisplay(outstandingCents), Modifier.testTag("debt-outstanding"),
                style = MaterialTheme.typography.headlineSmall)
            if (changed) {
                Text(tr("The amount changed. Open Settle again to review it.", "金额已更新，请重新打开结清并核对。"),
                    modifier = Modifier.testTag("debt-changed"), color = MaterialTheme.colorScheme.error)
            } else if (key == null) {
                if (partial) {
                    OutlinedTextField(amount, { amount = it }, enabled = !busy, singleLine = true,
                        label = { Text(tr("Repayment amount", "还款金额") + " (" + currency + ")") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth().testTag("debt-settle-amount"))
                }
                TextButton(onClick = { partial = !partial }, enabled = !busy, modifier = Modifier.testTag("debt-settle-partial")) {
                    Text(if (partial) tr("Pay in full", "全额结清") else tr("Partial repayment", "部分还款"))
                }
            }
        }
    }
}

@Composable
private fun personDebtLabel(person: SplitPerson, owedToYou: Boolean): String =
    if (owedToYou) person.name + tr(" owes you", " 欠你") else tr("You owe ", "你欠 ") + person.name

/** Show loans, remaining debts, and repayment actions. */
@Composable
internal fun PersonDebtRecords(
    userId: Long,
    wallets: List<Wallet>,
    onChanged: () -> Unit = {},
    service: PersonDebtService? = null,
    initialLoans: List<PersonDebtLoan>? = null,
    onWalletsChanged: (List<Wallet>) -> Unit = {}
) {
    val context = LocalContext.current
    val api = service ?: remember(context) { PersonDebtRepository(context) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()
    val feedback = rememberAppFeedback()
    var loans by remember(userId, initialLoans) { mutableStateOf(initialLoans.orEmpty()) }
    var failed by remember { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    var selected by rememberSaveable(userId) { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf<PersonDebtLoan?>(null) }
    var retryPending by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val pending = api.pending(userId)

    fun publish(result: PersonDebtResult) {
        loans = result.loans
        onWalletsChanged(result.wallets)
        onChanged()
    }

    LaunchedEffect(userId, retry, lifecycle, initialLoans) {
        if (initialLoans != null) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (isActive) {
                try {
                    val snapshot = api.snapshot()
                    loans = snapshot?.loans ?: api.loans()
                    if (snapshot != null && snapshot.wallets != wallets) onWalletsChanged(snapshot.wallets)
                    failed = false
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: PersonDebtUnavailable) {
                    break
                } catch (_: Exception) {
                    failed = true
                }
                delay(5_000)
            }
        }
    }

    val accounts = loans.debtAccounts(userId).filter { it.outstandingCents > 0 }
    if (accounts.isNotEmpty() || failed || pending != null) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (pending != null) {
                TextButton(onClick = { retryPending = true }, modifier = Modifier.testTag("retry-pending-debt")) {
                    Text(tr("Retry previous request", "重试上一笔请求"))
                }
            }
            if (failed) {
                TextButton(onClick = { retry++ }) { Text(tr("Could not load debts. Retry", "无法加载欠款，重试")) }
            }
            accounts.forEach { account ->
                val removable = account.loans.firstOrNull { it.canRemove(userId) }
                val open = { if (pending != null) retryPending = true else selected = account.person.id }
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth().testTag("owed-record-" + account.person.id)
                        .combinedClickable(onClick = open, onLongClick = removable?.let { { deleting = it } },
                            onLongClickLabel = tr("Delete recorded loan", "删除借款记录"))
                ) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SplitPersonAvatar(account.person, Modifier.testTag("owed-avatar-" + account.person.id), size = 36.dp)
                        Column(Modifier.weight(1f)) {
                            Text(personDebtLabel(account.person, account.owedToYou), style = MaterialTheme.typography.bodyMedium)
                            Text(debtBaseDisplay(account.outstandingCents), fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.testTag("owed-amount-" + account.person.id))
                        }
                        OutlinedButton(onClick = open, modifier = Modifier.testTag("owed-settle-" + account.person.id)) {
                            Text(tr("Settle", "结清"))
                        }
                    }
                }
            }
        }
    }

    accounts.firstOrNull { it.person.id == selected }?.let { account ->
        DebtSettlementDialog(userId, account.person, account.owedToYou, account.outstandingCents, api,
            onClose = { selected = null }, onSaved = ::publish)
    }

    deleting?.let { loan ->
        SocialActionDialog(
            tr("Delete loan?", "删除借款？"), "", Icons.Outlined.DeleteOutline, tr("Delete", "删除"),
            busy = busy, destructive = true, confirmTag = "delete-recorded-loan", onDismiss = { deleting = null },
            onConfirm = {
                if (!busy) {
                    busy = true
                    scope.launch {
                        try {
                            publish(api.remove(loan.id))
                            deleting = null
                            feedback.success(tr("Loan deleted", "借款已删除"))
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (error: Exception) {
                            feedback.error(error.message ?: tr("Could not delete the loan. Retry.", "未能删除借款，请重试。"))
                        } finally {
                            busy = false
                        }
                    }
                }
            }
        ) {
            Text(loan.borrower.name + tr(" owes ", " 欠 ") + loan.lender.name)
            Text(debtBaseDisplay(loan.remainingCents), style = MaterialTheme.typography.headlineSmall)
        }
    }

    if (retryPending && pending != null) {
        SocialActionDialog(
            tr("Retry previous request", "重试上一笔请求"), pending.person.name,
            Icons.Outlined.Payments, tr("Retry", "重试"), busy = busy, art = MooOnDialogArt.RECORD,
            confirmTag = "retry-person-debt", onDismiss = { retryPending = false },
            onConfirm = {
                if (!busy) {
                    busy = true
                    scope.launch {
                        try {
                            publish(api.execute(pending))
                            retryPending = false
                            retry++
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (error: Exception) {
                            feedback.error(error.message ?: tr("Could not check this request. Retry.", "无法核对这笔请求，请重试。"))
                        } finally {
                            busy = false
                        }
                    }
                }
            }
        )
    }
}
