package com.example.myexpenseapp.ui.screens

import com.example.myexpenseapp.ui.components.OutlinedButton

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import java.util.Locale
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.entity.*
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.preferences.tr
import java.text.DateFormat
import java.util.Date

/** Show a summary of a shared bill. */
@Composable
internal fun SharedBillRow(
    expense: GroupExpense,
    shares: List<ExpenseShare>,
    onOpen: () -> Unit,
    onRemove: (() -> Unit)? = null,
    debtStatus:SplitDebtBillStatus?=null,settlementChecking:Boolean=false
) {
    val paid = shares.count { it.isSettled }
    val unsettled=debtStatus?.pending==true
    RecordActions(expense.description, actions = if (onRemove != null) listOf(
        RecordAction(tr("Delete", "删除"), ExpenseIcon.Delete, destructive = true,
            confirmation = tr("Remove this bill from your list? Other members keep their copies.",
                "从你的列表移除这笔账单？其他成员仍会保留。"), onSelect = onRemove)
    ) else emptyList(), tag = "view-group-bill-" + expense.id,
        onOpen = onOpen, openLabel = tr("View bill details", "查看账单详情"), onSwipeDelete = onRemove) { interaction ->
        val touch = if (onRemove == null) interaction.pointerInput(Unit) {
            detectHorizontalDragGestures { change, _ -> change.consume() }
        } else interaction
        Surface(touch.fillMaxWidth(), shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = when {
                unsettled->BorderStroke(2.dp,MaterialTheme.colorScheme.primary)
                debtStatus?.hasLoans==true->null
                else->BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .6f))
            }) {
            Column(Modifier.padding(14.dp).then(if(unsettled)Modifier.testTag("unsettled-bill-"+expense.id) else Modifier), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(expense.description, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(AppSettings.formatAmount(expense.amount), style = MaterialTheme.typography.titleSmall)
                    ExpenseIcon(ExpenseIcon.ChevronRight, Modifier.size(16.dp), MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(Modifier.heightIn(min = 28.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("${shares.size} members", "${shares.size} 位成员"), Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if(unsettled)SharedSettlementBadge(false)
                    else if(settlementChecking)Text(tr("Checking settlement…","核对结算中…"),style=MaterialTheme.typography.labelSmall)
                    else if(debtStatus?.hasLoans==true)SharedSettlementBadge(true)
                    else if (shares.isNotEmpty() && paid == shares.size) SharedPaymentBadge(true)
                    else Text(tr("$paid/${shares.size} paid", "$paid/${shares.size} 已付"),
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** Show the shared bill and each member's share. */
@Composable
internal fun SharedBillDetailsDialog(
    expense: GroupExpense,
    shares: List<ExpenseShare>,
    members: List<AppUser>,
    userId: Long,
    onClose: () -> Unit,
    onSettle: (ExpenseShare) -> Unit,
    onViewFullBill: (() -> Unit)? = null,
    debtStatus:SplitDebtBillStatus?=null
) {
    RecordDialogFrame(tr("Bill details", "账单详情"), "shared-bill-details-" + expense.id, onClose) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(expense.description, style = MaterialTheme.typography.titleSmall)
            Text(AppSettings.formatAmount(expense.amount), style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface)
            val payer = members.firstOrNull { it.id == expense.paidBy }?.name ?: tr("Member", "成员")
            Text(tr("Paid by $payer", "垫付人：$payer"), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT,
                if (AppSettings.currentLanguage == "zh") Locale.SIMPLIFIED_CHINESE else Locale.ENGLISH).format(Date(expense.date)),
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if(debtStatus?.hasLoans==true)SharedSettlementBadge(!debtStatus.pending)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Text(tr("Members & payments", "成员与付款"), style = MaterialTheme.typography.labelLarge)
        if (shares.isEmpty()) Text(tr("No payment shares", "暂无分摊记录"), style = MaterialTheme.typography.bodySmall)
        else LazyColumn(Modifier.fillMaxWidth().heightIn(max = 300.dp).testTag("shared-bill-payments")) {
            items(shares, key = { it.userId }) { share ->
                val name = members.firstOrNull { it.id == share.userId }?.name ?: tr("Member", "成员")
                Row(Modifier.fillMaxWidth().padding(vertical = 10.dp).testTag("shared-bill-person-" + share.userId),
                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(AppSettings.formatAmount(share.amountOwed), style = MaterialTheme.typography.bodySmall)
                    // Existing manual shares are editable only by that person. Receipt-split confirmations keep their own flow.
                    SharedPaymentBadge(share.isSettled,
                        onClick = if (share.userId == userId && expense.splitBill == null) ({ onSettle(share) }) else null,
                        tag = "shared-bill-status-" + share.userId)
                }
            }
        }
        onViewFullBill?.let { open ->
            OutlinedButton(onClick = open, Modifier.fillMaxWidth().testTag("shared-bill-full-view"),
                shape = RoundedCornerShape(10.dp)) {
                ExpenseIcon(ExpenseIcon.Receipt, Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text(tr("View full bill", "查看完整账单"), style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

/** Show whether the shared bill is settled. */
@Composable
internal fun SharedSettlementBadge(settled:Boolean){
    val tint=if(settled)SocialOnline else MaterialTheme.colorScheme.primary
    Surface(shape=RoundedCornerShape(7.dp),color=tint.copy(alpha=.12f),border=BorderStroke(1.dp,tint.copy(alpha=.6f)),
        modifier=Modifier.testTag(if(settled)"bill-settled" else "bill-not-settled")){
        Text(if(settled)tr("Settled","已结清") else tr("Not settled","未结清"),Modifier.padding(horizontal=8.dp,vertical=5.dp),
            style=MaterialTheme.typography.labelSmall,color=tint)
    }
}

/** Show the participant's payment status. */
@Composable
internal fun SharedPaymentBadge(paid: Boolean, onClick: (() -> Unit)? = null, tag: String = "shared-paid") {
    val tint = if (paid) MaterialTheme.colorScheme.tertiary
        else if (onClick != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(Modifier.testTag(tag).then(if (onClick != null) Modifier.heightIn(min = 44.dp)
        .clickable(role = Role.Button, onClick = onClick) else Modifier),
        shape = RoundedCornerShape(7.dp), color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, tint.copy(alpha = .5f))) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically) {
            if (paid) ExpenseIcon(ExpenseIcon.Check, Modifier.size(12.dp), tint)
            Text(if (paid) tr("Paid", "已付") else if (onClick != null) tr("Mark paid", "标记已付") else tr("Unpaid", "未付"),
                style = MaterialTheme.typography.labelSmall, color = tint)
        }
    }
}
