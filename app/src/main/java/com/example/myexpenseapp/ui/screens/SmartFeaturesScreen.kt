package com.example.myexpenseapp.ui.screens

import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.preferences.tr
import com.example.myexpenseapp.data.repository.ExpenseRepository
import com.example.myexpenseapp.data.reminder.BillReminderScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.ui.theme.ExpenseBlue
import com.example.myexpenseapp.ui.theme.ExpenseBlueSoft
import com.example.myexpenseapp.ui.theme.ExpenseGreen
import com.example.myexpenseapp.ui.theme.ExpenseGreenSoft
import com.example.myexpenseapp.ui.theme.ExpenseLavender
import com.example.myexpenseapp.ui.theme.ExpensePurple
import com.example.myexpenseapp.ui.theme.ExpensePurpleSoft
import com.example.myexpenseapp.ui.theme.ExpenseRedSoft
import com.example.myexpenseapp.ui.theme.ExpenseTheme
import com.example.myexpenseapp.ui.theme.ExpenseYellow
import com.example.myexpenseapp.ui.theme.ExpenseYellowSoft

@Composable
fun SmartFeaturesScreen(
    userId: Long = 0,
    onBack: () -> Unit = {},
    onBottomNavItem: (Int) -> Unit = {},
    onScan: () -> Unit = {},
    onExpenseInsightsClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    ExpenseTheme {
        val context = LocalContext.current
        val repo = remember(context) { ExpenseRepository.getInstance(context) }
        val scope = rememberCoroutineScope()
        var autoSplitEnabled by remember(userId) {
            mutableStateOf(AppSettings.isAutoSplitEnabled(context, userId))
        }
        var billReminderEnabled by remember(userId) {
            mutableStateOf(AppSettings.isBillReminderEnabled(context, userId))
        }

        var showConverterDialog by remember { mutableStateOf(false) }
        var amountInput by remember { mutableStateOf("") }
        var convertedResult by remember { mutableStateOf<String?>(null) }
        var converterError by remember { mutableStateOf<String?>(null) }
        var sourceCurrency by remember { mutableStateOf(AppSettings.SUPPORTED_CURRENCIES.first { it.code == "MYR" }) }
        var targetCurrency by remember { mutableStateOf(AppSettings.SUPPORTED_CURRENCIES.first { it.code == "USD" }) }
        var sourceMenuExpanded by remember { mutableStateOf(false) }
        var targetMenuExpanded by remember { mutableStateOf(false) }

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
                // Top Header Row with Sparkles icon
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BackButton(onClick = onBack)
                        Text(
                            text = tr("Smart Features", "智能功能"),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 12.dp)
                        )
                    }
                }

                // 2-Column Grid of Feature Cards
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            // Auto Split Card
                            SmartFeatureCard(
                                title = tr("Auto Split", "自动AA分账"),
                                subtitle = tr("Automatically split expenses with your group.", "自动与群组成员分摊费用。"),
                                icon = ExpenseIcon.Groups,
                                tint = ExpensePurple,
                                background = ExpensePurpleSoft,
                                hasSwitch = true,
                                switchValue = autoSplitEnabled,
                                onSwitchToggle = {
                                    autoSplitEnabled = it
                                    AppSettings.setAutoSplitEnabled(context, userId, it)
                                },
                                modifier = Modifier.weight(1f)
                            )

                            // Bill Reminder Card
                            SmartFeatureCard(
                                title = tr("Bill Reminder", "账单提醒"),
                                subtitle = tr("Get notified before due dates.", "到期前接收提醒。"),
                                icon = ExpenseIcon.Notification,
                                tint = ExpenseYellow,
                                background = ExpenseYellowSoft,
                                hasSwitch = true,
                                switchValue = billReminderEnabled,
                                onSwitchToggle = { enabled ->
                                    billReminderEnabled = enabled
                                    AppSettings.setBillReminderEnabled(context, userId, enabled)
                                    scope.launch {
                                        withContext(Dispatchers.IO) {
                                            repo.getBillsByUser(userId).forEach { bill ->
                                                if (enabled && bill.isActive) BillReminderScheduler.schedule(context, bill)
                                                else BillReminderScheduler.cancel(context, bill.id)
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        // Expense Insights Card
                        SmartFeatureCard(
                            title = tr("Expense Insights", "消费分析"),
                            subtitle = tr("Get smart tips to save more.", "获取智能理财建议。"),
                            icon = ExpenseIcon.Reports,
                            tint = ExpenseGreen,
                            background = ExpenseGreenSoft,
                            onClick = onExpenseInsightsClick,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // More Features Section
                item {
                    SectionHeader(title = tr("More Features", "更多功能"))
                }

                item {
                    ExpenseCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                amountInput = ""
                                convertedResult = null
                                converterError = null
                                showConverterDialog = true
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconBadge(
                                icon = ExpenseIcon.Language,
                                background = ExpenseBlueSoft,
                                tint = ExpenseBlue,
                                size = 44.dp
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tr("Currency Converter", "汇率转换器"),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = tr("Convert expenses to any currency.", "快捷换算多种国际货币。"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            ExpenseIcon(
                                icon = ExpenseIcon.ChevronRight,
                                modifier = Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Currency Converter Dialog with Validation
            if (showConverterDialog) {
                AlertDialog(
                    onDismissRequest = { showConverterDialog = false },
                    title = { Text(tr("Currency Converter", "汇率转换器"), fontWeight = FontWeight.Bold) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(modifier = Modifier.weight(1f)) {
                                    Button(onClick = { sourceMenuExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                                        Text("${sourceCurrency.flag} ${sourceCurrency.code}")
                                    }
                                    DropdownMenu(expanded = sourceMenuExpanded, onDismissRequest = { sourceMenuExpanded = false }) {
                                        AppSettings.SUPPORTED_CURRENCIES.filter { AppSettings.hasExchangeRate(it.code) }.forEach { currency ->
                                            DropdownMenuItem(text = { Text("${currency.flag} ${currency.code} – ${currency.name}") }, onClick = {
                                                sourceCurrency = currency
                                                sourceMenuExpanded = false
                                                convertedResult = null
                                            })
                                        }
                                    }
                                }
                                Text("→", modifier = Modifier.align(Alignment.CenterVertically), style = MaterialTheme.typography.titleMedium)
                                Box(modifier = Modifier.weight(1f)) {
                                    Button(onClick = { targetMenuExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                                        Text("${targetCurrency.flag} ${targetCurrency.code}")
                                    }
                                    DropdownMenu(expanded = targetMenuExpanded, onDismissRequest = { targetMenuExpanded = false }) {
                                        AppSettings.SUPPORTED_CURRENCIES.filter { AppSettings.hasExchangeRate(it.code) }.forEach { currency ->
                                            DropdownMenuItem(text = { Text("${currency.flag} ${currency.code} – ${currency.name}") }, onClick = {
                                                targetCurrency = currency
                                                targetMenuExpanded = false
                                                convertedResult = null
                                            })
                                        }
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = amountInput,
                                onValueChange = {
                                    amountInput = it.filter { c -> c.isDigit() || c == '.' }
                                    converterError = null
                                    convertedResult = null
                                },
                                label = { Text(tr("Amount", "金额") + " (${sourceCurrency.code})") },
                                suffix = {
                                    amountInput.toDoubleOrNull()?.let(::compactMagnitudeLabel)?.let { suffix ->
                                        Text(suffix, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    }
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            )

                            if (converterError != null) {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(8.dp),
                                    color = ExpenseRedSoft
                                ) {
                                    Text(
                                        text = converterError.orEmpty(),
                                        color = MaterialTheme.colorScheme.error,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                            }

                            if (convertedResult != null) {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(
                                            tr("Converted value", "换算结果"),
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            convertedResult.orEmpty(),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                val amount = amountInput.toDoubleOrNull()
                                if (amount == null || amount <= 0.0) {
                                    converterError = tr("Enter a valid amount greater than zero.", "请输入大于零的有效金额。")
                                    return@Button
                                }
                                val amountInMyr = AppSettings.convertToBaseCurrency(amount, sourceCurrency.code)
                                val convertedAmount = AppSettings.convertFromBaseCurrency(amountInMyr, targetCurrency.code)
                                convertedResult = "${formatCompactCurrencyAmount(amount, sourceCurrency.code)} → ${formatCompactCurrencyAmount(convertedAmount, targetCurrency.code)}"
                                converterError = null
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ExpensePurple)
                        ) {
                            Text(tr("Convert", "换算"))
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showConverterDialog = false }) {
                            Text(tr("Close", "关闭"))
                        }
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
                    selectedIndex = 3,
                    onItemClick = onBottomNavItem,
                    onCenterClick = onScan,
                    centerLabel = "Scan"
                )
            }
        }
    }
}

private fun compactMagnitudeLabel(amount: Double): String? = when {
    kotlin.math.abs(amount) >= 1_000_000_000_000 -> "T"
    kotlin.math.abs(amount) >= 1_000_000_000 -> "B"
    kotlin.math.abs(amount) >= 1_000_000 -> "M"
    kotlin.math.abs(amount) >= 1_000 -> "K"
    else -> null
}

private fun formatCompactCurrencyAmount(amount: Double, currencyCode: String): String {
    val currency = AppSettings.SUPPORTED_CURRENCIES.firstOrNull { it.code == currencyCode }
        ?: AppSettings.currentCurrency
    val magnitude = kotlin.math.abs(amount)
    val divisorAndSuffix = when {
        magnitude >= 1_000_000_000_000 -> 1_000_000_000_000.0 to "T"
        magnitude >= 1_000_000_000 -> 1_000_000_000.0 to "B"
        magnitude >= 1_000_000 -> 1_000_000.0 to "M"
        magnitude >= 1_000 -> 1_000.0 to "K"
        else -> 1.0 to ""
    }
    val compactValue = java.text.DecimalFormat(
        "#,##0.##",
        java.text.DecimalFormatSymbols.getInstance(java.util.Locale.US)
    ).format(amount / divisorAndSuffix.first)
    return "${currency.symbol} $compactValue${divisorAndSuffix.second}"
}

@Composable
private fun SmartFeatureCard(
    title: String,
    subtitle: String,
    icon: ExpenseIcon,
    tint: Color,
    background: Color,
    hasSwitch: Boolean = false,
    switchValue: Boolean = false,
    onSwitchToggle: ((Boolean) -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    ExpenseCard(
        modifier = modifier.then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            IconBadge(icon = icon, background = background, tint = tint, size = 44.dp)
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
                modifier = Modifier.height(36.dp)
            )

            if (hasSwitch) {
                Spacer(modifier = Modifier.height(10.dp))
                Switch(
                    checked = switchValue,
                    onCheckedChange = { onSwitchToggle?.invoke(it) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = ExpensePurple
                    )
                )
            }
        }
    }
}
