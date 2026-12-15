package com.example.myexpenseapp.ui.screens

import com.example.myexpenseapp.ui.components.Button
import com.example.myexpenseapp.ui.components.IconButton
import com.example.myexpenseapp.ui.components.OutlinedTextField

import com.example.myexpenseapp.ui.components.mooOnBackground

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import com.example.myexpenseapp.data.repository.GroupCardMediaRepository
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myexpenseapp.data.entity.*
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.preferences.tr
import com.example.myexpenseapp.ui.components.rememberAppFeedback
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Edit the selected group card settings. */
@Composable
internal fun GroupCardSettingsScreen(user: AppUser,group: Group,member: MemberGroupBudget?,
    onBack: () -> Unit,onSave: suspend (MemberGroupCard,String) -> Unit,onSaved: () -> Unit,
    overview: Boolean = false,overviewCard: MemberGroupCard? = null,overviewBudgetCents: Long = 0,
    overviewExpenseCents: Long = 0,overviewMoneyHidden: Boolean = false,overviewInformationHidden: Boolean = false,
    embedded: Boolean = false) {
    HideFloatingNavigation()
    val existing = if(overview)overviewCard else member?.card
    val context=LocalContext.current
    var mediaPath by rememberSaveable {mutableStateOf(existing?.mediaPath)}
    var mediaMime by rememberSaveable {mutableStateOf(existing?.mediaMimeType)}
    var pendingPath by rememberSaveable {mutableStateOf<String?>(null)}
    var name by rememberSaveable(group.id,user.id) {mutableStateOf(existing?.name ?: (if(overview)group.name else user.name+" · "+group.name).take(60))}
    var color by rememberSaveable(group.id,user.id) {mutableStateOf(existing?.color ?: "#7968F2")}
    var budget by rememberSaveable(group.id,user.id) {mutableStateOf(existing?.let {
        String.format(Locale.US,"%.2f",AppSettings.convertFromBaseCurrency(it.budgetCents/100.0))
    } ?: "")}
    val revision = rememberSaveable(group.id,user.id) {existing?.revision ?: 0L}
    val requestId = rememberSaveable(name,color,budget,mediaPath,mediaMime,pendingPath) {UUID.randomUUID().toString()}
    var busy by remember {mutableStateOf(false)}
    val scope = rememberCoroutineScope()
    val feedback = rememberAppFeedback()
    val gallery=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {uri->
        if(uri!=null)scope.launch {
            busy=true
            try {val draft=GroupCardMediaRepository.stage(context,uri)
                pendingPath?.let {java.io.File(it).delete()};pendingPath=draft.path;mediaMime=draft.mime
            } catch(cancelled: CancellationException) {throw cancelled}
            catch(error: Exception) {feedback.error(error.message ?: tr("Could not open this image.","无法打开这张图片。"))}
            finally {busy=false}
        }
    }
    val previewBudget = if(overview)overviewBudgetCents else runCatching {groupBudgetCents(budget,AppSettings.convertToBaseCurrency(1.0))}.getOrDefault(0)
    BackHandler(enabled = !busy,onBack = onBack)
    Surface(if(embedded)Modifier.fillMaxSize() else Modifier.fillMaxSize().mooOnBackground(),color = if(embedded)MaterialTheme.colorScheme.surface else androidx.compose.ui.graphics.Color.Transparent) {
        Column(Modifier.fillMaxSize().then(if(embedded)Modifier else Modifier.statusBarsPadding()).imePadding()) {
            if(!embedded)Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp,vertical = 8.dp),verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack,enabled = !busy,modifier = Modifier.testTag("group-card-settings-back")) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack,tr("Back","返回"))
                }
                Text(if(existing==null && !overview)tr("Add group card","添加群组卡片") else tr("Card settings","卡片设置"),
                    Modifier.weight(1f).padding(start = 8.dp),style = MaterialTheme.typography.titleLarge,fontWeight = FontWeight.Medium)
            }
            LazyColumn(Modifier.weight(1f).testTag("group-card-settings-list"),
                contentPadding = PaddingValues(16.dp,8.dp,16.dp,16.dp),verticalArrangement = Arrangement.spacedBy(16.dp)) {
                item {GroupBudgetCard(group.id,name.ifBlank {user.name},previewBudget,if(overview)overviewExpenseCents else member?.expenseCents ?: 0,
                    groupWeekChart(member?.weeklyExpenses ?: List(7) {0L}),null,memberId = if(overview)null else user.id,color = color,
                    mediaPath=pendingPath ?: mediaPath,mediaMime=mediaMime,ownerCard=overview || group.createdBy==user.id,
                    moneyHidden=overview && overviewMoneyHidden,informationHidden=overview && overviewInformationHidden)}
                item {
                    Surface(shape = RoundedCornerShape(16.dp),color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp,MaterialTheme.colorScheme.outlineVariant)) {
                        Column(Modifier.padding(16.dp),verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedTextField(name,{if(it.length<=60)name=it},label = {Text(tr("Card name","卡片名称"))},
                                singleLine = true,enabled = !busy,modifier = Modifier.fillMaxWidth().testTag("group-card-name"))
                            if(!overview)OutlinedTextField(budget,{budget=it},label = {Text(tr("Group budget","群组预算")+" ("+AppSettings.currentCurrency.code+")")},
                                singleLine = true,enabled = !busy,keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.fillMaxWidth().testTag("group-card-budget"))
                            CardDesignPicker(color,!busy,{color=it},group=true)
                            CardImageControls(!busy,
                                onPick={gallery.launch(arrayOf("image/*"))},
                                onRemove={
                                    pendingPath?.let {java.io.File(it).delete()}
                                    pendingPath=null;mediaPath=null;mediaMime=null
                                },galleryTag="group-card-gallery",removeTag="remove-group-card-image",
                                showRemove=mediaPath!=null || pendingPath!=null)
                            Text(tr("Images and animated GIFs","支持图片与动态 GIF"),style=MaterialTheme.typography.labelSmall,
                                color=MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(if(overview)tr("This card shows the combined balance of member cards.","这张卡仅展示成员群组卡的余额合计。") else tr("Your budget contributes to this group only. Personal wallet balances stay the same.",
                                "这里设置的预算仅用于此群组，不会改变私人钱包余额。"),style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp)) {
                Button(onClick = {
                    if(name.isBlank()) {feedback.error(tr("Enter a card name.","请输入卡片名称。"));return@Button}
                    if(!overview && !AppSettings.hasExchangeRate(AppSettings.currentCurrency.code)) {
                        feedback.error(tr("Refresh the exchange rate before saving this budget.","请先刷新汇率，再保存预算。"));return@Button
                    }
                    val cents = if(overview)0L else runCatching {groupBudgetCents(budget,AppSettings.convertToBaseCurrency(1.0))}.getOrElse {
                        feedback.error(tr("Enter a valid budget with up to two decimal places.","请输入有效预算，最多两位小数。"));return@Button
                    }
                    scope.launch {
                        busy=true
                        try {
                            onSave((existing ?: MemberGroupCard(user.id,name.trim(),color,cents)).copy(
                                name=name.trim(),color=color,budgetCents=cents,revision=revision,
                                mediaPath=mediaPath,mediaMimeType=mediaMime,pendingMediaPath=pendingPath),requestId)
                            pendingPath?.let {java.io.File(it).delete()}
                            feedback.success(tr("Group card saved","群组卡片已保存"));onSaved()
                        } catch(cancelled: CancellationException) {throw cancelled}
                        catch(error: Exception) {feedback.error(error.message ?: tr("Could not save your group card.","无法保存群组卡片。"))}
                        finally {busy=false}
                    }
                },enabled = !busy,modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("save-group-card"),
                    shape = RoundedCornerShape(14.dp)) {
                    if(busy) {CircularProgressIndicator(Modifier.size(18.dp),strokeWidth = 2.dp);Spacer(Modifier.width(8.dp))}
                    Text(if(busy)tr("Saving…","保存中…") else tr("Save group card","保存群组卡片"))
                }
            }
        }
    }
}
