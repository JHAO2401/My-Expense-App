package com.example.myexpenseapp.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myexpenseapp.data.entity.*
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.preferences.tr
import com.example.myexpenseapp.ui.components.AppAlertDialog
import com.example.myexpenseapp.ui.components.Button
import com.example.myexpenseapp.ui.components.OutlinedButton
import com.example.myexpenseapp.ui.components.IconButton
import com.example.myexpenseapp.ui.components.OutlinedTextField
import com.example.myexpenseapp.ui.components.ExpandableSection
import com.example.myexpenseapp.ui.components.MooOnActionLabel
import com.example.myexpenseapp.ui.components.MooOnCardWaves
import com.example.myexpenseapp.ui.components.MooOnMascot
import com.example.myexpenseapp.ui.components.rememberAppFeedback
import com.example.myexpenseapp.ui.theme.LocalMooOnPalette
import com.example.myexpenseapp.ui.theme.mooOnCardPalette
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.util.UUID

/** Review and submit a transfer between wallets. */
@Composable
internal fun WalletTransferSection(userId: Long,wallets: List<Wallet>,selectedWalletId: Long?,
    initialPending: WalletTransferRequest?=null,onAddCard: ()->Unit,
    onTransfer: suspend (WalletTransferRequest)->Unit) {
    val own=wallets.filter {it.userId==userId}
    var fromId by rememberSaveable(userId) {mutableStateOf(initialPending?.fromId ?: selectedWalletId ?: own.firstOrNull()?.id)}
    var toId by rememberSaveable(userId) {mutableStateOf(initialPending?.toId ?: own.firstOrNull {it.id!=fromId}?.id)}
    var amount by rememberSaveable(userId) {mutableStateOf("")}
    var pending by remember {mutableStateOf(initialPending)}
    var busy by remember {mutableStateOf(false)}
    var attempted by rememberSaveable(userId) {mutableStateOf(false)}
    var choosing by remember {mutableStateOf<String?>(null)}
    var review by remember {mutableStateOf<WalletTransferRequest?>(null)}
    var focused by remember {mutableStateOf(false)}
    if(focused)HideFloatingNavigation()
    val scope=rememberCoroutineScope()
    val feedback=rememberAppFeedback()
    val focus=LocalFocusManager.current
    val from=own.firstOrNull {it.id==fromId}
    val to=own.firstOrNull {it.id==toId}
    val check=checkWalletTransfer(userId,from,to,amount,
        if(AppSettings.hasExchangeRate(AppSettings.currentCurrency.code))AppSettings.convertToBaseCurrency(1.0) else Double.NaN)
    val issue=check.issue.takeIf {attempted || amount.isNotBlank()}
    fun issueText(value: WalletTransferIssue)=when(value) {
        WalletTransferIssue.CARDS->tr("Choose two of your own cards.","请选择你自己的两张卡片。")
        WalletTransferIssue.SAME_CARD->tr("Choose a different destination card.","转入卡片不能与转出卡片相同。")
        WalletTransferIssue.AMOUNT->tr("Enter a positive amount with up to 2 decimal places.","请输入正数金额，最多两位小数。")
        WalletTransferIssue.RATE->tr("Refresh the exchange rate before transferring.","请先刷新汇率，再进行转账。")
        WalletTransferIssue.TOO_SMALL->tr("The converted amount must be at least MYR 0.01.","换算后的金额至少须为 MYR 0.01。")
        WalletTransferIssue.INSUFFICIENT->tr("Not enough money in the source wallet.","转出钱包余额不足。")
    }
    fun submit(request: WalletTransferRequest) {
        if(busy)return
        pending=request
        busy=true
        focus.clearFocus()
        scope.launch {
            try {
                onTransfer(request)
                pending=null;amount="";attempted=false
                feedback.success(tr("Transfer completed","转账成功"))
            } catch(cancelled: CancellationException) {throw cancelled}
            catch(failure: WalletTransferRejected) {
                pending=null
                feedback.error(failure.message ?: tr("Transfer not completed.","转账未完成。"))
            } catch(_: Exception) {
                feedback.error(tr("Connection interrupted. Retry to check this same transfer.","连接中断，请重试以确认同一笔转账的结果。"))
            } finally {busy=false}
        }
    }
    ExpandableSection(tr("Transfer Between Wallets","钱包间转账"),"wallet-transfer",
        leading={ExpenseIcon(ExpenseIcon.Swap,Modifier.size(22.dp))},
        subtitle=tr("Pull down to transfer","向下滑动展开")) {
        if(own.size<2 && pending==null) {
            Text(tr("Add another card to transfer money between wallets.","添加另一张卡片后即可进行钱包间转账。"))
            OutlinedButton(onClick=onAddCard,modifier=Modifier.fillMaxWidth().testTag("transfer-add-card")) {
                MooOnActionLabel(tr("Add card","添加卡片"))
            }
        } else {
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically) {
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                    Text(tr("From","转出"),style=MaterialTheme.typography.labelMedium)
                    TransferWalletChoice(from,"transfer-from",!busy && pending==null) {focus.clearFocus();choosing="from"}
                }
                IconButton(onClick={val old=fromId;fromId=toId;toId=old;attempted=false},
                    enabled=!busy && pending==null,modifier=Modifier.size(36.dp).testTag("transfer-swap")) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowForward,tr("Swap cards","交换卡片"),Modifier.size(22.dp))
                }
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                    Text(tr("To","转入"),style=MaterialTheme.typography.labelMedium)
                    TransferWalletChoice(to,"transfer-to",!busy && pending==null) {focus.clearFocus();choosing="to"}
                }
            }
            if(pending!=null) {
                Text(tr("Pending transfer: ","待确认转账：")+AppSettings.formatAmount(pending!!.amountCents/100.0),
                    Modifier.testTag("transfer-pending"),fontWeight=FontWeight.Bold)
                Text(tr("Retry to confirm this transfer before starting another.","请先重试并确认此笔转账，再发起下一笔。"),
                    style=MaterialTheme.typography.bodySmall)
            } else OutlinedTextField(amount,{amount=it},enabled=!busy,
                modifier=Modifier.fillMaxWidth().testTag("transfer-amount").onFocusChanged {focused=it.isFocused},
                label={Text(tr("Amount","转账金额")+" ("+AppSettings.currentCurrency.code+")")},
                singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),
                isError=issue!=null,
                supportingText={Column {
                    from?.let {Text(tr("Available: ","可用余额：")+AppSettings.formatAmount(it.balance))}
                    issue?.let {Text(issueText(it),Modifier.testTag("transfer-error"),color=MaterialTheme.colorScheme.error)}
                }})
            Button(onClick={
                if(pending!=null)submit(pending!!)
                else {
                    attempted=true
                    if(check.issue==null && from!=null && to!=null) {
                        focus.clearFocus()
                        review=WalletTransferRequest(from.id,to.id,check.amountCents!!,UUID.randomUUID().toString())
                    }
                }
            },enabled=!busy,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp).testTag("transfer-review")) {
                if(busy) {CircularProgressIndicator(Modifier.size(18.dp),color=MaterialTheme.colorScheme.onPrimary,strokeWidth=2.dp);Spacer(Modifier.width(8.dp))}
                MooOnActionLabel(if(busy)tr("Transferring…","转账中…") else if(pending!=null)tr("Retry transfer","重试转账") else tr("Review transfer","确认转账"))
            }
        }
        DisposableEffect(Unit) {onDispose {focused=false}}
    }
    choosing?.let {side->
        val other=if(side=="from")toId else fromId
        AppAlertDialog(onDismissRequest={choosing=null},
            title={Text(tr("Select card","选择卡片"))},
            text={Column(Modifier.fillMaxWidth().heightIn(max=360.dp).verticalScroll(rememberScrollState()),
                verticalArrangement=Arrangement.spacedBy(8.dp)) {
                own.filter {it.id!=other}.forEach {wallet->
                    val selected=wallet.id==if(side=="from")fromId else toId
                    Surface(onClick={
                        if(side=="from")fromId=wallet.id else toId=wallet.id
                        choosing=null;attempted=false
                    },shape=RoundedCornerShape(14.dp),
                        color=if(selected)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor=if(selected)MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        modifier=Modifier.fillMaxWidth().testTag("transfer-choice-"+wallet.id)) {
                        Row(Modifier.padding(14.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                            ExpenseIcon(ExpenseIcon.Wallet,Modifier.size(22.dp))
                            Column(Modifier.weight(1f)) {
                                Text(wallet.name,fontWeight=FontWeight.Bold)
                                Text(AppSettings.formatAmount(wallet.balance),style=MaterialTheme.typography.bodySmall)
                            }
                            if(selected)ExpenseIcon(ExpenseIcon.Check,Modifier.size(20.dp))
                        }
                    }
                }
            }},confirmButton={OutlinedButton(onClick={choosing=null}) {MooOnActionLabel(tr("Done","完成"))}})
    }
    review?.let {request->
        AppAlertDialog(onDismissRequest={review=null},title={Text(tr("Confirm transfer","确认转账"))},
            text={Column(verticalArrangement=Arrangement.spacedBy(10.dp)) {
                Text(own.firstOrNull {it.id==request.fromId}?.name.orEmpty()+" → "+own.firstOrNull {it.id==request.toId}?.name.orEmpty())
                Text(AppSettings.formatAmount(request.amountCents/100.0),fontWeight=FontWeight.Bold,modifier=Modifier.testTag("transfer-confirm-amount"))
                Text(tr("Your total money stays the same.","总金额保持不变。"),style=MaterialTheme.typography.bodySmall)
            }},
            confirmButton={Button(onClick={review=null;submit(request)},modifier=Modifier.testTag("transfer-confirm")) {MooOnActionLabel(tr("Transfer","转账"))}},
            dismissButton={OutlinedButton(onClick={review=null}) {MooOnActionLabel(tr("Cancel","取消"))}})
    }
}

@Composable
private fun TransferWalletChoice(wallet: Wallet?,tag: String,enabled: Boolean,onClick: ()->Unit) {
    val palette=mooOnCardPalette(wallet?.color,LocalMooOnPalette.current)
    Surface(onClick=onClick,enabled=enabled,modifier=Modifier.fillMaxWidth().heightIn(min=148.dp).testTag(tag),
        shape=RoundedCornerShape(16.dp),color=palette.hero,contentColor=palette.heroInk,border=BorderStroke(1.2.dp,palette.line)) {
        Box {
            MooOnCardWaves(Modifier.matchParentSize(),palette)
            Column(Modifier.fillMaxWidth().padding(10.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
                    ExpenseIcon(ExpenseIcon.Wallet,Modifier.size(19.dp),palette.heroInk)
                    MooOnMascot(Modifier.size(36.dp),palette=palette)
                }
                BasicText(wallet?.name ?: tr("Select card","选择卡片"),Modifier.fillMaxWidth(),maxLines=2,
                    overflow=TextOverflow.Ellipsis,autoSize=TextAutoSize.StepBased(minFontSize=10.sp,maxFontSize=13.sp),
                    style=MaterialTheme.typography.labelLarge.copy(color=palette.heroInk,fontWeight=FontWeight.Bold))
                BasicText(wallet?.let {AppSettings.formatAmount(it.balance)} ?: "—",Modifier.fillMaxWidth(),maxLines=1,softWrap=false,
                    autoSize=TextAutoSize.StepBased(minFontSize=9.sp,maxFontSize=16.sp),
                    style=MaterialTheme.typography.titleMedium.copy(color=palette.heroInk,fontWeight=FontWeight.ExtraBold))
            }
        }
    }
}
