package com.example.myexpenseapp.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.entity.Wallet
import com.example.myexpenseapp.data.preferences.tr

/** Choose and confirm the split payment wallet. */
@Composable
internal fun SplitPaymentCardPanel(userId: Long,wallets: List<Wallet>,selectedWalletId: Long?,
    onSelected: (Wallet)->Unit,locked: Boolean = false,
    modifier: Modifier = Modifier.padding(horizontal=20.dp),tagPrefix: String = "split-payment") {
    val selected=wallets.firstOrNull {it.id==selectedWalletId}
    PaymentCardDrawer("$tagPrefix:$userId",selected?.name ?: tr("Payment card","付款卡片"),
        "$tagPrefix-card-panel","$tagPrefix-card-toggle",modifier) {
        Column(Modifier.fillMaxWidth().heightIn(max=210.dp).verticalScroll(rememberScrollState()).padding(10.dp)) {
            if(wallets.isEmpty())Text(tr("Add a card to confirm your payment.","请先添加卡片，再确认付款。"),
                style=MaterialTheme.typography.bodySmall)
            else WalletCardCarousel(userId,if(locked)wallets.filter {it.id==selectedWalletId} else wallets,selectedWalletId,
                selected?.balance ?: 0.0,0.0,0.0,{if(!locked)onSelected(it)},{},{},balanceOnly=true,
                modifier=Modifier.testTag("$tagPrefix-cards"))
        }
    }
}
