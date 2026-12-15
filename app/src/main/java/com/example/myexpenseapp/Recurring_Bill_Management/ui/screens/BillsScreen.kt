package com.example.myexpenseapp.ui.screens

import com.example.myexpenseapp.ui.components.*
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material3.Icon
import androidx.compose.ui.window.DialogProperties

import com.example.myexpenseapp.ui.components.rememberAppFeedback
import com.example.myexpenseapp.ui.components.rememberFeedbackMessage
import com.example.myexpenseapp.ui.components.FeedbackTone

import com.example.myexpenseapp.data.preferences.tr
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import com.example.myexpenseapp.ui.components.AppAlertDialog as AlertDialog
import com.example.myexpenseapp.ui.components.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import com.example.myexpenseapp.ui.components.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.example.myexpenseapp.ui.components.TextButton
import androidx.compose.runtime.Composable
import com.example.myexpenseapp.ui.components.HeaderCreateButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddAlarm
import com.example.myexpenseapp.ui.components.RemoteContent
import com.example.myexpenseapp.ui.components.RemoteContentPhase
import com.example.myexpenseapp.ui.components.RemoteLoadEffect
import com.example.myexpenseapp.ui.components.SkeletonLayout
import com.example.myexpenseapp.ui.components.rememberRemoteContentState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.example.myexpenseapp.data.preferences.AppSettings
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.withStyle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.entity.AppUser
import com.example.myexpenseapp.data.entity.CycleType
import com.example.myexpenseapp.data.entity.BillSchedule
import com.example.myexpenseapp.data.entity.RecurringBill
import com.example.myexpenseapp.data.reminder.BillReminderScheduler
import com.example.myexpenseapp.data.repository.ExpenseRepository
import com.example.myexpenseapp.ui.theme.ExpensePurple
import com.example.myexpenseapp.ui.theme.ExpensePurpleSoft
import com.example.myexpenseapp.ui.theme.ExpenseTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Locale

/** Show recurring bills and reminder controls. */
@Composable
fun BillsScreen(
    user: AppUser,
    onBack: () -> Unit = {},
    onBottomNavItem: (Int) -> Unit = {},
    onScan: () -> Unit = {},
    onScanQr: () -> Unit = {},
    onReceiptCodeScan: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    ExpenseTheme {
        val context = LocalContext.current
        val dialogPickers=com.example.myexpenseapp.ui.components.rememberMooOnPickers()
        val repo = remember(context) { ExpenseRepository.getInstance(context) }
        val scope = rememberCoroutineScope()
    val appFeedback = rememberAppFeedback()

        val lifecycleOwner = LocalLifecycleOwner.current
        var billsList by remember(user.id) { mutableStateOf<List<RecurringBill>>(emptyList()) }
        val loadState = rememberRemoteContentState(user.id)
        var savingBill by remember { mutableStateOf(false) }
        var searchQuery by remember { mutableStateOf("") }
        var searchOpen by remember { mutableStateOf(false) }
        var showAddDialog by remember { mutableStateOf(false) }
        var editingBill by remember { mutableStateOf<RecurringBill?>(null) }
        var newBillName by remember { mutableStateOf("") }
        var newBillAmount by remember { mutableStateOf("") }
        var dialogError by rememberFeedbackMessage(FeedbackTone.ERROR)
        
        var busyBillId by remember { mutableStateOf<Long?>(null) }
        var deleteTarget by remember { mutableStateOf<RecurringBill?>(null) }
        var billDetails by remember { mutableStateOf<RecurringBill?>(null) }
        var selectedDueDateTime by remember(editingBill?.id, showAddDialog) {
            mutableStateOf(editingBill?.nextDueDate ?: defaultReminderTime())
        }
        var selectedDayOfMonth by remember(editingBill?.id, showAddDialog) {
            mutableStateOf(editingBill?.dayOfMonth ?: Calendar.getInstance().apply {
                timeInMillis = selectedDueDateTime
            }.get(Calendar.DAY_OF_MONTH))
        }
        var selectedCycleType by remember(editingBill?.id, showAddDialog) {
            mutableStateOf(editingBill?.cycleType ?: CycleType.MONTHLY)
        }
        var selectedAvatar by remember(editingBill?.id, showAddDialog) {
            mutableStateOf(editingBill?.avatar ?: "🧾")
        }
        var showAvatarChoices by remember(editingBill?.id, showAddDialog) {
            mutableStateOf(false)
        }
        val notificationPermissionLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            if (!granted) dialogError = tr(
                "Notifications are disabled. You can allow them in system settings.",
                "通知已关闭，可在系统设置中允许通知。"
            )
        }

        LaunchedEffect(showAddDialog) {
            if (showAddDialog && Build.VERSION.SDK_INT >= 33 &&
                context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        suspend fun loadBills() {
            loadState.load(
                fetch = {
                    withContext(Dispatchers.IO) {
                        repo.getBillsByUser(user.id).mapNotNull {
                            BillReminderScheduler.refreshSchedule(context, repo, it)
                        }.sortedBy { it.nextDueDate }
                    }
                },
                publish = { billsList = it }
            )
        }
        RemoteLoadEffect(loadState) { loadBills() }

        val nextDueDate = billsList.filter { it.isActive }.minOfOrNull { it.nextDueDate }
        LaunchedEffect(user.id, lifecycleOwner, nextDueDate) {
            if (nextDueDate == null) return@LaunchedEffect
            lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                delay((nextDueDate - System.currentTimeMillis() + 1_000L).coerceAtLeast(1_000L))
                if (loadState.phase == RemoteContentPhase.READY) loadBills()
            }
        }

        val filteredBills = billsList.filter { it.name.contains(searchQuery, ignoreCase = true) }

        val navItems = listOf(
            ExpenseNavItem("Home", ExpenseIcon.Home),
            ExpenseNavItem("Groups", ExpenseIcon.Groups),
            ExpenseNavItem("Bills", ExpenseIcon.Bills),
            ExpenseNavItem("Profile", ExpenseIcon.Profile)
        )

        Box(
            modifier = modifier
                .fillMaxSize()
                .mooOnBackground()
        ) {
            RemoteContent(loadState, SkeletonLayout.BILLS, onBack = onBack) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
                contentPadding = PaddingValues(start = 20.dp, top = 16.dp, end = 20.dp, bottom = 110.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // Top Header Bar
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (searchOpen) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                placeholder = { Text(tr("Search bills", "搜索账单")) },
                                leadingIcon = {
                                    ExpenseIcon(icon = ExpenseIcon.Search, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                },
                                trailingIcon = {
                                    ExpenseIcon(
                                        icon = ExpenseIcon.Close,
                                        modifier = Modifier.clickable {
                                            searchQuery = ""
                                            searchOpen = false
                                        }.size(20.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                shape = RoundedCornerShape(16.dp)
                            )
                        } else {
                            BackButton(onClick = onBack)
                            Text(
                                text = tr("Bills", "账单"),
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Surface(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clickable { searchOpen = true },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surface
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    ExpenseIcon(icon = ExpenseIcon.Search, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurface)
                                }
                            }
                        }
                        CreateActionButton(tr("Add bill", "添加账单"),
                            {
                                editingBill = null
                                newBillName = ""
                                newBillAmount = ""
                                dialogError = null
                                showAddDialog = true
                            }, tag = "add-bill", icon = ExpenseIcon.Bills)
                    }
                }

                // Only show an empty state after a successful load.
                if (filteredBills.isEmpty()) {
                    item {
                        EmptyState(
                            icon = ExpenseIcon.Bills,
                            title = if (searchQuery.isBlank()) tr("No bills set up yet", "暂无经常性账单") else tr("No matching bills", "没有找到匹配的账单"),
                            body = if (searchQuery.isBlank()) tr("Add recurring bills for rent, electricity, or subscriptions.", "添加房租、水电或订阅服务等定期账单。") else tr("Try a different search term.", "试试其他搜索词。")
                        )
                    }
                } else {
                    items(filteredBills, key = { it.id }) { bill ->
                        RecordActions(bill.name, listOf(
                            RecordAction(tr("Edit", "编辑"), ExpenseIcon.Settings) {
                                editingBill = bill
                                newBillName = bill.name
                                newBillAmount = String.format(Locale.US, "%.2f", AppSettings.convertFromBaseCurrency(bill.amount))
                                dialogError = null
                                showAddDialog = true
                            },
                            RecordAction(if (bill.isActive) tr("Stop", "停止") else tr("Start", "开始"), ExpenseIcon.Notification) {
                                        if (busyBillId != bill.id) {
                                            
                                            busyBillId = bill.id
                                            scope.launch {
                                                try {
                                                    val updatedBill = withContext(Dispatchers.IO) {
                                                        repo.setBillActive(bill, !bill.isActive)
                                                    } ?: throw IllegalStateException(tr(
                                                        "This bill changed. Refresh and try again.",
                                                        "账单已更改，请刷新后重试。"
                                                    ))
                                                    billsList = billsList.map { if (it.id == bill.id) updatedBill else it }
                                                    appFeedback.success(if (updatedBill.isActive) tr("Reminder started", "提醒已开启") else tr("Reminder stopped", "提醒已停止"))
                                                    runCatching {
                                                        if (updatedBill.isActive) BillReminderScheduler.schedule(context, updatedBill)
                                                        else BillReminderScheduler.cancel(context, bill.id)
                                                    }
                                                } catch (exception: Exception) {
                                                    appFeedback.error(
                                                        exception.message ?: tr("Could not change this reminder.", "无法更改此提醒。")
                                                    )
                                                } finally {
                                                    busyBillId = null
                                                }
                                            }
                                        }
                            },
                            RecordAction(tr("Delete", "删除"), ExpenseIcon.Delete, destructive = true) { deleteTarget = bill }
                        ), enabled = busyBillId != bill.id, tag = "bill-record-" + bill.id,
                            onOpen = { billDetails = bill }, openLabel = tr("View bill", "查看账单")) { interaction ->
                            ExpenseCard(modifier = interaction.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Surface(
                                        modifier = Modifier.size(44.dp),
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        contentColor = MaterialTheme.colorScheme.onSurface
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            CategoryGlyph(bill.avatar, Modifier.size(24.dp))
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = bill.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = buildAnnotatedString {
                                                append(when (bill.cycleType) {
                                                    CycleType.DAILY -> tr("Daily reminder", "每日提醒")
                                                    CycleType.WEEKLY -> tr("Weekly reminder", "每周提醒")
                                                    CycleType.MONTHLY -> tr("Monthly reminder", "每月提醒")
                                                })
                                                if (!bill.isActive) {
                                                    withStyle(SpanStyle(
                                                        color = MaterialTheme.colorScheme.error,
                                                        fontWeight = FontWeight.SemiBold
                                                    )) { append(" · ${tr("Paused", "已暂停")}") }
                                                }
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2
                                        )
                                        Text(
                                            text = if (bill.isActive) "${tr("Next", "下次")} ${formatReminderDateTime(bill.nextDueDate)}"
                                                else tr("Reminders off", "暂停期间不提醒"),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2
                                        )
                                    }
                                    Text(
                                        text = "${AppSettings.currentCurrency.symbol} ${String.format(Locale.US, "%,.2f", AppSettings.convertFromBaseCurrency(bill.amount))}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                }

                            }
                        }
                    }
                }

                item { RecordGestureHint() }
                // The header remains the single add entry once bills exist.
                if (billsList.isEmpty() && searchQuery.isBlank()) {
                    item {
                        ExpenseCard(
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Row(
                                modifier = Modifier.padding(20.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = tr("Never miss a bill!", "再也不错过账单！"),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = tr("Set reminders for your bills.", "为您的定期账单设置提醒。"),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(14.dp))
                                    Text(tr("Hold Add bill above to create a reminder", "长按上方添加账单来建立提醒"),
                                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }

                                IconBadge(
                                    icon = ExpenseIcon.Notification,
                                    background = ExpensePurple.copy(alpha = 0.15f),
                                    tint = MaterialTheme.colorScheme.primary,
                                    size = 64.dp
                                )
                            }
                        }
                    }
                }
            }

            }

            billDetails?.let { bill ->
        BillReminderDetailsDialog(bill, onMarkDone = {
            val updated = withContext(Dispatchers.IO) { repo.completeBillReminder(bill) }
            if (updated == null) {
                loadBills()
                billDetails = billsList.firstOrNull { it.id == bill.id }
                error(tr("This reminder changed. Check its date and try again.", "提醒已更改，请查看日期后重试。"))
            }
            billsList = billsList.map { if (it.id == bill.id) updated else it }.sortedBy { it.nextDueDate }
            runCatching { BillReminderScheduler.schedule(context, updated) }
            appFeedback.success(tr(
                "Marked as done. Next: " + formatReminderDate(updated.nextDueDate),
                "已完成，下次日期：" + formatReminderDate(updated.nextDueDate)
            ))
        }) { billDetails = null }
    }

            if (showAddDialog) {
                AlertDialog(
                    onDismissRequest = { if (!savingBill) showAddDialog = false },
                    art=MooOnDialogArt.BILL,
                    properties=DialogProperties(dismissOnBackPress=!savingBill,dismissOnClickOutside=!savingBill),
                    title = { Text(if (editingBill == null) tr("Bill reminder", "账单提醒") else tr("Edit reminder", "编辑提醒"), fontWeight = FontWeight.Medium) },
                    text = {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.size(54.dp)) {
                                    Box(contentAlignment = Alignment.Center) {
                                        CategoryGlyph(selectedAvatar, Modifier.size(24.dp))
                                    }
                                }
                                Button(
                                    onClick = { showAvatarChoices = !showAvatarChoices },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                        contentColor = MaterialTheme.colorScheme.onSurface
                                    )
                                ) {
                                    Text(tr("Choose icon", "选择图标"), fontWeight = FontWeight.SemiBold)
                                }
                            }
                            if (showAvatarChoices) {
                                BILL_AVATARS.chunked(4).forEach { rowAvatars ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)
                                    ) {
                                        rowAvatars.forEach { avatar ->
                                            Surface(
                                                modifier = Modifier.size(44.dp).clickable {
                                                    selectedAvatar = avatar
                                                    showAvatarChoices = false
                                                },
                                                shape = CircleShape,
                                                color = if (selectedAvatar == avatar) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                                border = if (selectedAvatar == avatar) androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    CategoryGlyph(avatar, Modifier.size(24.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = newBillName,
                                onValueChange = {
                                    newBillName = it
                                    dialogError = null
                                },
                                label = { Text(tr("Bill name", "账单名称")) },
                                leadingIcon={ExpenseIcon(ExpenseIcon.Bills,Modifier.size(22.dp))},
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            )
                            OutlinedTextField(
                                value = newBillAmount,
                                onValueChange = {
                                    newBillAmount = it.filter { c -> c.isDigit() || c == '.' }
                                    dialogError = null
                                },
                                label = { Text("${tr("Amount", "金额")} (${AppSettings.currentCurrency.symbol})") },
                                leadingIcon={ExpenseIcon(ExpenseIcon.Wallet,Modifier.size(22.dp))},
                                suffix = {
                                    billAmountMagnitudeLabel(newBillAmount.toDoubleOrNull())?.let { magnitude ->
                                        Text(
                                            text = magnitude,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            )
                            Text(tr("Repeat", "重复频率"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            BillReminderFrequencySelector(selectedCycleType) {selectedCycleType=it}
                            Text(tr("Remind me", "提醒时间"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            BillReminderTimeFields(selectedDueDateTime,enabled=!savingBill,onDate={
                                val date=Calendar.getInstance().apply {timeInMillis=selectedDueDateTime}
                                dialogPickers.date(date.get(Calendar.YEAR),date.get(Calendar.MONTH),date.get(Calendar.DAY_OF_MONTH)) {year,month,day->
                                    selectedDayOfMonth=day;dialogError=null
                                    selectedDueDateTime=Calendar.getInstance().apply {
                                        timeInMillis=selectedDueDateTime
                                        set(Calendar.YEAR,year);set(Calendar.MONTH,month);set(Calendar.DAY_OF_MONTH,day)
                                        set(Calendar.SECOND,0);set(Calendar.MILLISECOND,0)
                                    }.timeInMillis
                                }
                            },onTime={
                                val time=Calendar.getInstance().apply {timeInMillis=selectedDueDateTime}
                                dialogPickers.time(time.get(Calendar.HOUR_OF_DAY),time.get(Calendar.MINUTE)) {hour,minute->
                                    dialogError=null
                                    selectedDueDateTime=Calendar.getInstance().apply {
                                        timeInMillis=selectedDueDateTime;set(Calendar.HOUR_OF_DAY,hour);set(Calendar.MINUTE,minute)
                                        set(Calendar.SECOND,0);set(Calendar.MILLISECOND,0)
                                    }.timeInMillis
                                }
                            })
                            if (Build.VERSION.SDK_INT >= 33 &&
                                context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                            ) {
                                Text(
                                    tr("Allow notifications to receive bill reminders.", "允许通知后才能收到账单提醒。"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                val nameTrimmed = newBillName.trim()
                                val amount = newBillAmount.toDoubleOrNull()
                                if (nameTrimmed.isBlank() || amount == null || !amount.isFinite() || amount <= 0.0) {
                                    dialogError = tr("Enter a bill name and a valid amount greater than zero.", "请输入账单名称和大于零的有效金额。")
                                    return@Button
                                }
                                if (savingBill) return@Button
                                reminderTimeError(selectedDueDateTime)?.let {
                                    dialogError=it
                                    return@Button
                                }
                                val currentBill = editingBill
                                val newBill = RecurringBill(
                                    userId = user.id,
                                    name = nameTrimmed,
                                    amount = AppSettings.convertToBaseCurrency(amount),
                                    categoryId = currentBill?.categoryId,
                                    cycleType = selectedCycleType,
                                    dayOfMonth = selectedDayOfMonth,
                                    nextDueDate = selectedDueDateTime,
                                    isActive = currentBill?.isActive ?: true,
                                    avatar = selectedAvatar
                                )
                                savingBill = true
                                dialogError = null
                                scope.launch {
                                    try {
                                        val savedBill = withContext(Dispatchers.IO) {
                                            val current = currentBill
                                            if (current == null) {
                                                val id = repo.insertBill(newBill)
                                                if (id > 0L) newBill.copy(id = id) else null
                                            } else {
                                                val updated = newBill.copy(id = current.id)
                                                if (repo.updateBill(updated)) updated else null
                                            }
                                        }
                                        if (savedBill == null) {
                                            throw IllegalStateException(tr("The bill could not be saved.", "账单保存失败。"))
                                        }
                                        BillReminderScheduler.schedule(context, savedBill)
                                        appFeedback.success(if (currentBill == null) tr("Reminder added", "提醒已添加") else tr("Reminder saved", "提醒已保存"))
                                        editingBill = null
                                        showAddDialog = false
                                        loadBills()
                                    } catch (cancelled: CancellationException) {
                                        throw cancelled
                                    } catch (exception: Exception) {
                                        dialogError = exception.message
                                            ?: tr("Could not save the reminder. Please try again.", "无法保存提醒，请重试。")
                                    } finally {
                                        savingBill = false
                                    }
                                }
                            },
                            enabled = !savingBill,
                            colors = ButtonDefaults.buttonColors(),
                            contentPadding=PaddingValues(horizontal=10.dp,vertical=10.dp)
                        ) {
                            if (savingBill) {
                                CircularProgressIndicator(
                                    Modifier.size(16.dp), strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else MooOnActionLabel(if (editingBill == null) tr("Save reminder", "保存提醒") else tr("Save changes", "保存修改"))
                        }
                    },
                    dismissButton = {
                        com.example.myexpenseapp.ui.components.OutlinedButton(enabled = !savingBill, onClick = { showAddDialog = false }) { Text(tr("Cancel", "取消")) }
                    }
                )
            }

            if (deleteTarget != null) {
                val target = deleteTarget!!
                AlertDialog(
                    onDismissRequest = { deleteTarget = null },
                    title = { Text(tr("Delete reminder?", "删除这条提醒？")) },
                    text = { Text(tr("Delete the reminder for ${target.name}?", "确定删除“${target.name}”的提醒吗？")) },
                    confirmButton = {
                        Button(
                            onClick = {
                                appFeedback.launch(scope, tr("Reminder deleted", "提醒已删除")) {
                                    withContext(Dispatchers.IO) { repo.deleteBill(target.id) }
                                    BillReminderScheduler.cancel(context, target.id)
                                    deleteTarget = null
                                    loadBills()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                        ) { Text(tr("Delete", "删除")) }
                    },
                    dismissButton = {
                        com.example.myexpenseapp.ui.components.OutlinedButton(onClick = { deleteTarget = null }) { Text(tr("Cancel", "取消")) }
                    }
                )
            }

            // Bottom Nav Bar
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
            ) {
                ExpenseBottomBar(
                    items = navItems,
                    selectedIndex = 2,
                    onItemClick = onBottomNavItem,
                    onCenterClick = onScan,
                    onQrScanClick = onScanQr,
                    onReceiptCodeScanClick = onReceiptCodeScan,
                    centerLabel = "Scan"
                )
            }
        }
    }
}

@Composable
private fun BillActionButton(
    label: String,
    color: Color,
    background: Color,
    modifier: Modifier = Modifier,
    loading: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 36.dp),
        enabled = enabled && !loading,
        shape = RoundedCornerShape(11.dp),
        color = background
    ) {
        Box(Modifier.padding(horizontal = 8.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
            if (loading) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = color)
            } else {
                Text(label, color = color, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium)
            }
        }
    }
}

private val BILL_AVATARS = listOf("🧾", "🏠", "⚡", "💧", "📱", "🌐", "🎬", "🚗")

private fun defaultReminderTime(): Long =
    Calendar.getInstance().apply {
        add(Calendar.DAY_OF_YEAR, 1)
        set(Calendar.HOUR_OF_DAY, 9)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

private fun formatReminderDate(timestamp: Long): String =
    AppSettings.formatDateTime(timestamp,"EEE, d MMM")

private fun formatReminderTime(timestamp: Long): String =
    AppSettings.formatDateTime(timestamp,"h:mm a")

private fun formatReminderDateTime(timestamp: Long): String =
    AppSettings.formatDateTime(timestamp,"d MMM, h:mm a")

private fun billAmountMagnitudeLabel(amount: Double?): String? {
    val value = amount ?: return null
    return when {
        kotlin.math.abs(value) >= 1_000_000_000 -> "B"
        kotlin.math.abs(value) >= 1_000_000 -> "M"
        kotlin.math.abs(value) >= 1_000 -> "K"
        else -> null
    }
}

/** Choose how often the bill repeats. */
@Composable
internal fun BillReminderFrequencySelector(selected: CycleType,onSelect: (CycleType)->Unit) {
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        listOf(CycleType.DAILY to tr("Daily","每日"),CycleType.WEEKLY to tr("Weekly","每周"),
            CycleType.MONTHLY to tr("Monthly","每月")).forEach { (cycle,label)->
            val active=selected==cycle
            Surface(Modifier.weight(1f).testTag("bill-cycle-"+cycle.name)
                .selectable(active,role=Role.RadioButton,onClick={onSelect(cycle)}),
                shape=RoundedCornerShape(12.dp),
                color=if(active)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                contentColor=if(active)MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                border=androidx.compose.foundation.BorderStroke(1.dp,
                    if(active)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)) {
                Box(Modifier.padding(horizontal=6.dp,vertical=11.dp),contentAlignment=Alignment.Center) {
                    MooOnActionLabel(label)
                }
            }
        }
    }
}

/** Show the selected bill and reminder details. */
@Composable
internal fun BillReminderDetailsDialog(
    bill: RecurringBill,
    onMarkDone: suspend () -> Unit,
    onClose: () -> Unit
) {
    var busy by remember(bill.id) { mutableStateOf(false) }
    var error by remember(bill.id) { mutableStateOf<String?>(null) }
    val now = if (bill.isActive && bill.completionLockedUntil > 0) rememberSplitClock().value else 0L
    val locked = now < bill.completionLockedUntil && bill.isActive
    val secondsLeft = ((bill.completionLockedUntil - now).coerceAtLeast(0) + 999) / 1000
    val scope = rememberCoroutineScope()
    AlertDialog(onDismissRequest={if(!busy)onClose()},art=MooOnDialogArt.BILL_DETAILS,
        title={Text(com.example.myexpenseapp.data.entity.billReminderTitle(bill.cycleType,AppSettings.currentLanguage))},
        icon={CategoryGlyph(bill.avatar,Modifier.size(24.dp))},
        text={
            Text(bill.name,Modifier.testTag("bill-reminder-name"),
                style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
            MooOnDialogAmount(AppSettings.formatAmount(bill.amount))
            MooOnDialogDetailRow(Icons.Outlined.CalendarMonth,tr("Date","日期"),
                if(bill.isActive)formatReminderDate(bill.nextDueDate) else tr("Reminders off","提醒已关闭"))
            if(bill.isActive)MooOnDialogDetailRow(Icons.Outlined.Schedule,tr("Time","时间"),
                formatReminderTime(bill.nextDueDate),divider=false)
            error?.let { Text(it, Modifier.testTag("bill-completion-error"), color=MaterialTheme.colorScheme.error) }
        },
        confirmButton={
            Button(enabled = !busy && !locked, modifier = Modifier.testTag("bill-mark-done"), onClick = {
                if (!bill.isActive) { onClose(); return@Button }
                if (busy || System.currentTimeMillis() < bill.completionLockedUntil) return@Button
                busy=true;error=null
                scope.launch {
                    try { onMarkDone();onClose() }
                    catch(cancelled:CancellationException) {throw cancelled}
                    catch(_:Exception) {error=tr("Could not complete this reminder. Check its current date and retry.",
                        "提醒未能完成，请检查当前日期后重试。")}
                    finally {busy=false}
                }
            }) {
                MooOnActionLabel(when {
                    busy -> tr("Saving…", "保存中…")
                    locked -> {
                        val clock = "%02d:%02d:%02d".format(java.util.Locale.US,
                            secondsLeft / 3600 % 24, secondsLeft / 60 % 60, secondsLeft % 60)
                        val days = secondsLeft / 86400
                        tr("Next in ", "下次可完成 ") + if (days > 0) "$days" + tr("d ", "天 ") + clock else clock
                    }
                    bill.isActive -> tr("Mark as done", "标记为完成")
                    else -> tr("Close", "关闭")
                })
            }
        })
}
