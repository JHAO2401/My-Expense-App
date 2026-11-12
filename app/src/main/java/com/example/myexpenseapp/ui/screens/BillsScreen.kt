package com.example.myexpenseapp.ui.screens

import com.example.myexpenseapp.data.preferences.tr
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.entity.AppUser
import com.example.myexpenseapp.data.entity.CycleType
import com.example.myexpenseapp.data.entity.RecurringBill
import com.example.myexpenseapp.data.reminder.BillReminderScheduler
import com.example.myexpenseapp.data.repository.ExpenseRepository
import com.example.myexpenseapp.ui.theme.ExpenseLavender
import com.example.myexpenseapp.ui.theme.ExpensePurple
import com.example.myexpenseapp.ui.theme.ExpensePurpleSoft
import com.example.myexpenseapp.ui.theme.ExpenseRedSoft
import com.example.myexpenseapp.ui.theme.ExpenseTeal
import com.example.myexpenseapp.ui.theme.ExpenseTealSoft
import com.example.myexpenseapp.ui.theme.ExpenseTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun BillsScreen(
    user: AppUser,
    onBack: () -> Unit = {},
    onBottomNavItem: (Int) -> Unit = {},
    onScan: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    ExpenseTheme {
        val context = LocalContext.current
        val repo = remember(context) { ExpenseRepository.getInstance(context) }
        val scope = rememberCoroutineScope()

        var billsList by remember { mutableStateOf<List<RecurringBill>>(emptyList()) }
        var searchQuery by remember { mutableStateOf("") }
        var searchOpen by remember { mutableStateOf(false) }
        var showAddDialog by remember { mutableStateOf(false) }
        var editingBill by remember { mutableStateOf<RecurringBill?>(null) }
        var newBillName by remember { mutableStateOf("") }
        var newBillAmount by remember { mutableStateOf("") }
        var dialogError by remember { mutableStateOf<String?>(null) }
        var billActionError by remember { mutableStateOf<Pair<Long, String>?>(null) }
        var busyBillId by remember { mutableStateOf<Long?>(null) }
        var deleteTarget by remember { mutableStateOf<RecurringBill?>(null) }
        var selectedDueDateTime by remember(editingBill?.id, showAddDialog) {
            mutableStateOf(editingBill?.nextDueDate ?: defaultReminderTime())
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

        val loadBills = {
            scope.launch {
                val dbBills = withContext(Dispatchers.IO) {
                    repo.getBillsByUser(user.id)
                }
                billsList = dbBills
                dbBills.filter { it.isActive }.forEach { BillReminderScheduler.schedule(context, it) }
            }
        }

        LaunchedEffect(user.id) {
            loadBills()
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
                .background(MaterialTheme.colorScheme.background)
        ) {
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
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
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
                                fontWeight = FontWeight.Bold,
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
                    }
                }

                // Bill Items List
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
                        ExpenseCard(modifier = Modifier.fillMaxWidth()) {
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        modifier = Modifier.size(44.dp),
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(bill.avatar, style = MaterialTheme.typography.titleMedium)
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
                                            text = when (bill.cycleType) {
                                                CycleType.DAILY -> tr("Daily reminder", "每日提醒")
                                                CycleType.WEEKLY -> tr("Weekly reminder", "每周提醒")
                                                CycleType.MONTHLY -> tr("Monthly reminder", "每月提醒")
                                            } + if (bill.isActive) "" else " · ${tr("Paused", "已暂停")}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFF504D57),
                                            maxLines = 1
                                        )
                                        Text(
                                            text = "${tr("Next", "下次")} ${formatReminderDateTime(bill.nextDueDate)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color(0xFF625F69),
                                            maxLines = 1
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
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    BillActionButton(
                                        label = tr("Edit", "编辑"),
                                        color = Color(0xFF51418F),
                                        background = Color(0xFFE9E2FF),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        billActionError = null
                                        editingBill = bill
                                        newBillName = bill.name
                                        newBillAmount = String.format(Locale.US, "%.2f", AppSettings.convertFromBaseCurrency(bill.amount))
                                        dialogError = null
                                        showAddDialog = true
                                    }
                                    BillActionButton(
                                        label = if (bill.isActive) tr("Stop", "停止") else tr("Start", "开始"),
                                        color = Color(0xFF116149),
                                        background = Color(0xFFD7F4E9),
                                        modifier = Modifier.weight(1f),
                                        loading = busyBillId == bill.id
                                    ) {
                                        if (busyBillId != bill.id) {
                                            billActionError = null
                                            busyBillId = bill.id
                                            scope.launch {
                                                try {
                                                    val updatedBill = bill.copy(isActive = !bill.isActive)
                                                    val updated = withContext(Dispatchers.IO) { repo.updateBill(updatedBill) }
                                                    if (!updated) {
                                                        throw IllegalStateException(tr("Bill status was not updated. Refresh and try again.", "账单状态未更新，请刷新后重试。"))
                                                    }
                                                    billsList = billsList.map { if (it.id == bill.id) updatedBill else it }
                                                    runCatching {
                                                        if (updatedBill.isActive) BillReminderScheduler.schedule(context, updatedBill)
                                                        else BillReminderScheduler.cancel(context, bill.id)
                                                    }
                                                } catch (exception: Exception) {
                                                    billActionError = bill.id to (
                                                        exception.message ?: tr("Could not change this reminder.", "无法更改此提醒。")
                                                    )
                                                } finally {
                                                    busyBillId = null
                                                }
                                            }
                                        }
                                    }
                                    BillActionButton(
                                        label = tr("Delete", "删除"),
                                        color = Color(0xFFB3261E),
                                        background = Color(0xFFFFE3E1),
                                        modifier = Modifier.weight(1f),
                                        onClick = { deleteTarget = bill }
                                    )
                                }
                                if (billActionError?.first == bill.id) {
                                    Text(
                                        text = billActionError?.second.orEmpty(),
                                        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }

                // Promo Reminder Banner Card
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
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = tr("Set reminders for your bills.", "为您的定期账单设置提醒。"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                Button(
                                    onClick = {
                                        editingBill = null
                                        newBillName = ""
                                        newBillAmount = ""
                                        dialogError = null
                                        showAddDialog = true
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = ExpensePurple)
                                ) {
                                    Text(tr("+ Add Bill", "+ 添加账单"), fontWeight = FontWeight.Bold)
                                }
                            }

                            IconBadge(
                                icon = ExpenseIcon.Notification,
                                background = ExpensePurple.copy(alpha = 0.15f),
                                tint = ExpensePurple,
                                size = 64.dp
                            )
                        }
                    }
                }
            }

            if (showAddDialog) {
                AlertDialog(
                    onDismissRequest = { showAddDialog = false },
                    title = { Text(if (editingBill == null) tr("Bill reminder", "账单提醒") else tr("Edit reminder", "编辑提醒"), fontWeight = FontWeight.Bold) },
                    text = {
                        Column(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(shape = CircleShape, color = ExpensePurpleSoft, modifier = Modifier.size(54.dp)) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(selectedAvatar, style = MaterialTheme.typography.headlineSmall)
                                    }
                                }
                                Button(
                                    onClick = { showAvatarChoices = !showAvatarChoices },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ExpensePurpleSoft,
                                        contentColor = ExpensePurple
                                    )
                                ) {
                                    Text(tr("Choose avatar", "选择头像"), fontWeight = FontWeight.SemiBold)
                                }
                            }
                            if (showAvatarChoices) {
                                BILL_AVATARS.chunked(4).forEach { rowAvatars ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
                                    ) {
                                        rowAvatars.forEach { avatar ->
                                            Surface(
                                                modifier = Modifier.size(44.dp).clickable {
                                                    selectedAvatar = avatar
                                                    showAvatarChoices = false
                                                },
                                                shape = CircleShape,
                                                color = if (selectedAvatar == avatar) ExpensePurple.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                                                border = if (selectedAvatar == avatar) androidx.compose.foundation.BorderStroke(2.dp, ExpensePurple) else null
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(avatar, style = MaterialTheme.typography.titleMedium)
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
                                suffix = {
                                    billAmountMagnitudeLabel(newBillAmount.toDoubleOrNull())?.let { magnitude ->
                                        Text(
                                            text = magnitude,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            )
                            Text(tr("Repeat", "重复频率"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(
                                    CycleType.DAILY to tr("Daily", "每日"),
                                    CycleType.WEEKLY to tr("Weekly", "每周"),
                                    CycleType.MONTHLY to tr("Monthly", "每月")
                                ).forEach { (cycle, label) ->
                                    Surface(
                                        modifier = Modifier.weight(1f).clickable { selectedCycleType = cycle },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selectedCycleType == cycle) ExpensePurple.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant
                                    ) {
                                        Box(Modifier.padding(vertical = 11.dp), contentAlignment = Alignment.Center) {
                                            Text(label, fontWeight = FontWeight.SemiBold, color = if (selectedCycleType == cycle) ExpensePurple else MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                            Text(tr("Remind me", "提醒时间"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(
                                    modifier = Modifier.weight(1f).clickable {
                                        val date = Calendar.getInstance().apply { timeInMillis = selectedDueDateTime }
                                        DatePickerDialog(
                                            context,
                                            { _, year, month, day ->
                                                selectedDueDateTime = Calendar.getInstance().apply {
                                                    timeInMillis = selectedDueDateTime
                                                    set(Calendar.YEAR, year)
                                                    set(Calendar.MONTH, month)
                                                    set(Calendar.DAY_OF_MONTH, day)
                                                }.timeInMillis
                                            },
                                            date.get(Calendar.YEAR),
                                            date.get(Calendar.MONTH),
                                            date.get(Calendar.DAY_OF_MONTH)
                                        ).show()
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Column(Modifier.padding(12.dp)) {
                                        Text(tr("Date", "日期"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(formatReminderDate(selectedDueDateTime), fontWeight = FontWeight.SemiBold)
                                    }
                                }
                                Surface(
                                    modifier = Modifier.weight(1f).clickable {
                                        val time = Calendar.getInstance().apply { timeInMillis = selectedDueDateTime }
                                        TimePickerDialog(
                                            context,
                                            { _, hour, minute ->
                                                selectedDueDateTime = Calendar.getInstance().apply {
                                                    timeInMillis = selectedDueDateTime
                                                    set(Calendar.HOUR_OF_DAY, hour)
                                                    set(Calendar.MINUTE, minute)
                                                    set(Calendar.SECOND, 0)
                                                    set(Calendar.MILLISECOND, 0)
                                                }.timeInMillis
                                            },
                                            time.get(Calendar.HOUR_OF_DAY),
                                            time.get(Calendar.MINUTE),
                                            false
                                        ).show()
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Column(Modifier.padding(12.dp)) {
                                        Text(tr("Time", "时间"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(formatReminderTime(selectedDueDateTime), fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                            if (Build.VERSION.SDK_INT >= 33 &&
                                context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                            ) {
                                Text(
                                    tr("Allow notifications to receive bill reminders.", "允许通知后才能收到账单提醒。"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (dialogError != null) {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(8.dp),
                                    color = ExpenseRedSoft
                                ) {
                                    Text(
                                        text = dialogError.orEmpty(),
                                        color = MaterialTheme.colorScheme.error,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                            }
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                val nameTrimmed = newBillName.trim()
                                val amount = newBillAmount.toDoubleOrNull()
                                if (nameTrimmed.isBlank() || amount == null || amount <= 0.0) {
                                    dialogError = tr("Enter a bill name and a valid amount greater than zero.", "请输入账单名称和大于零的有效金额。")
                                    return@Button
                                }
                                if (selectedDueDateTime <= System.currentTimeMillis()) {
                                    dialogError = tr("Choose a reminder time in the future.", "请选择未来的提醒时间。")
                                    return@Button
                                }
                                val dueCalendar = Calendar.getInstance().apply { timeInMillis = selectedDueDateTime }
                                val newBill = RecurringBill(
                                    userId = user.id,
                                    name = nameTrimmed,
                                    amount = AppSettings.convertToBaseCurrency(amount),
                                    cycleType = selectedCycleType,
                                    dayOfMonth = dueCalendar.get(Calendar.DAY_OF_MONTH),
                                    nextDueDate = selectedDueDateTime,
                                    isActive = editingBill?.isActive ?: true,
                                    avatar = selectedAvatar
                                )
                                scope.launch {
                                    try {
                                        val savedBill = withContext(Dispatchers.IO) {
                                            val current = editingBill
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
                                        editingBill = null
                                        showAddDialog = false
                                        loadBills()
                                    } catch (exception: Exception) {
                                        dialogError = exception.message
                                            ?: tr("Could not save the reminder. Please try again.", "无法保存提醒，请重试。")
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ExpensePurple)
                        ) {
                            Text(if (editingBill == null) tr("Save reminder", "保存提醒") else tr("Save changes", "保存修改"))
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showAddDialog = false }) { Text(tr("Cancel", "取消")) }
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
                                scope.launch {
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
                        TextButton(onClick = { deleteTarget = null }) { Text(tr("Cancel", "取消")) }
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
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(36.dp),
        enabled = !loading,
        shape = RoundedCornerShape(11.dp),
        color = background
    ) {
        Box(contentAlignment = Alignment.Center) {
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
    SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(Date(timestamp))

private fun formatReminderTime(timestamp: Long): String =
    SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(timestamp))

private fun formatReminderDateTime(timestamp: Long): String =
    SimpleDateFormat("d MMM, h:mm a", Locale.getDefault()).format(Date(timestamp))

private fun billAmountMagnitudeLabel(amount: Double?): String? {
    val value = amount ?: return null
    return when {
        kotlin.math.abs(value) >= 1_000_000_000 -> "B"
        kotlin.math.abs(value) >= 1_000_000 -> "M"
        kotlin.math.abs(value) >= 1_000 -> "K"
        else -> null
    }
}
