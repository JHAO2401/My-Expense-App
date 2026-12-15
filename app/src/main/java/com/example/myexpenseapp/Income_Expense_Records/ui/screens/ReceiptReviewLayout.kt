package com.example.myexpenseapp.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.unit.sp
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.entity.*
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.preferences.tr

/** Arrange the receipt review for the available space. */
@Composable
internal fun ReceiptReviewLayout(userId: Long,wallets: List<Wallet>,selectedWalletId: Long?,
    onWallet: (Wallet)->Unit,locked: Boolean,splitOnly: Boolean,modifier: Modifier = Modifier,
    content: @Composable ColumnScope.()->Unit) {
    Column(modifier.testTag("receipt-review-layout"),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).testTag("receipt-review-fields"),
            verticalArrangement=Arrangement.spacedBy(12.dp),content=content)
        if(!splitOnly)Box(Modifier.fillMaxWidth().testTag("receipt-fixed-payment-card")) {
            SplitPaymentCardPanel(userId,wallets,selectedWalletId,onWallet,locked,
                modifier=Modifier.fillMaxWidth(),tagPrefix="receipt-payment")
        }
    }
}

/** Explain the receipt amount check result. */
internal fun receiptAmountMessage(issue: ReceiptAmountIssue): String=when(issue) {
    ReceiptAmountIssue.ITEMS->tr("Complete the receipt item names, quantities and amounts.","请补全收据的商品名称、数量和金额。")
    ReceiptAmountIssue.SUBTOTAL->tr("Enter a valid item subtotal.","请输入有效的商品小计。")
    ReceiptAmountIssue.ITEM_MISMATCH->tr("Items and subtotal don’t match.","商品合计与小计不符。")
    ReceiptAmountIssue.ADJUSTMENTS->tr("Check the tax, fees and discount values.","请核对税费、附加费用和折扣。")
    ReceiptAmountIssue.TOTAL->tr("Enter a valid positive receipt total.","请输入大于零的有效收据总额。")
    ReceiptAmountIssue.TOTAL_MISMATCH->tr("Total paid doesn’t match.","支付总额不符。")
}

@Composable
private fun ReceiptAmountFigure(label: String,amount: String,modifier: Modifier) {
    Column(modifier,verticalArrangement=Arrangement.spacedBy(2.dp)) {
        Text(label,style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        BasicText(amount,maxLines=1,softWrap=false,style=MaterialTheme.typography.labelLarge.copy(color=MaterialTheme.colorScheme.onSurface),
            autoSize=TextAutoSize.StepBased(minFontSize=9.sp,maxFontSize=13.sp))
    }
}

/** Show the result of checking receipt totals. */
@Composable
internal fun ReceiptAmountNotice(check: ReceiptAmountCheck,currency: String) {
    val issue=check.issue ?: return
    fun money(value: java.math.BigDecimal?)=value?.let {AppSettings.formatAmountInCurrency(it.toDouble(),currency)} ?: "—"
    Surface(Modifier.fillMaxWidth().testTag("receipt-amount-mismatch"),shape=RoundedCornerShape(12.dp),
        color=MaterialTheme.colorScheme.errorContainer,border=BorderStroke(1.dp,MaterialTheme.colorScheme.error.copy(alpha=.65f))) {
        Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Text(receiptAmountMessage(issue),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.error)
            if(issue==ReceiptAmountIssue.ITEM_MISMATCH || issue==ReceiptAmountIssue.TOTAL_MISMATCH) {
                val expected=if(issue==ReceiptAmountIssue.ITEM_MISMATCH)check.itemsTotal else check.expectedTotal
                val entered=if(issue==ReceiptAmountIssue.ITEM_MISMATCH)check.subtotal else check.total
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                    ReceiptAmountFigure(tr("Expected","应为"),money(expected),Modifier.weight(1f))
                    ReceiptAmountFigure(tr("Entered","已填"),money(entered),Modifier.weight(1f))
                }
                check.difference?.let {difference->Text(
                    tr("Difference","差额")+" "+money(difference.abs()),
                    style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.error)}
            }
        }
    }
}
