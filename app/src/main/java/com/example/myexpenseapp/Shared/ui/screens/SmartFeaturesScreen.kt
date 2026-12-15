package com.example.myexpenseapp.ui.screens

import com.example.myexpenseapp.ui.components.mooOnBackground

import com.example.myexpenseapp.ui.components.rememberAppFeedback
import com.example.myexpenseapp.ui.components.rememberFeedbackMessage
import com.example.myexpenseapp.ui.components.FeedbackTone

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import com.example.myexpenseapp.ui.components.AppAlertDialog as AlertDialog
import com.example.myexpenseapp.ui.components.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import com.example.myexpenseapp.ui.components.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import com.example.myexpenseapp.ui.components.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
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
import com.example.myexpenseapp.ui.theme.ExpenseTheme
import com.example.myexpenseapp.ui.theme.ExpenseYellow
import com.example.myexpenseapp.ui.theme.ExpenseYellowSoft

/** Show shortcuts to the app's smart tools. */
@Composable
fun SmartFeaturesScreen(
    userId: Long = 0,
    onBack: () -> Unit = {},
    onExpenseInsightsClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    ExpenseTheme {
        HideFloatingNavigation()
        val appFeedback = rememberAppFeedback()

        var showConverterDialog by remember { mutableStateOf(false) }
        var amountInput by remember { mutableStateOf("") }
        var convertedResult by remember { mutableStateOf<String?>(null) }
        var converterError by rememberFeedbackMessage(FeedbackTone.ERROR)
        var sourceCurrency by remember { mutableStateOf(AppSettings.SUPPORTED_CURRENCIES.first { it.code == "MYR" }) }
        var targetCurrency by remember { mutableStateOf(AppSettings.SUPPORTED_CURRENCIES.first { it.code == "USD" }) }
        var sourceMenuExpanded by remember { mutableStateOf(false) }
        var targetMenuExpanded by remember { mutableStateOf(false) }


        Box(
            modifier = modifier
                .fillMaxSize()
                .mooOnBackground()
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(start = 20.dp, top = 16.dp, end = 20.dp, bottom = 24.dp),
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
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 12.dp)
                        )
                    }
                }

                item {
                    SmartToolsOptions(onExpenseInsightsClick,onConverter={
                        amountInput="";convertedResult=null;converterError=null;showConverterDialog=true
                    })
                }
            }

            // Currency Converter Dialog with Validation
            if (showConverterDialog) {
                AlertDialog(
                    onDismissRequest = { showConverterDialog = false },
                    title = { Text(tr("Currency Converter", "汇率转换器"), fontWeight = FontWeight.Medium) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(modifier = Modifier.weight(1f)) {
                                    Button(onClick = { sourceMenuExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                                        Text("${sourceCurrency.flag} ${sourceCurrency.code}")
                                    }
                                    DropdownMenu(expanded = sourceMenuExpanded, onDismissRequest = { sourceMenuExpanded = false }) {
                                        AppSettings.SUPPORTED_CURRENCIES.filter { AppSettings.hasExchangeRate(it.code) }.forEach { currency ->
                                            DropdownMenuItem(text = { Text("${currency.flag} ${currency.code} – ${currency.displayName}") }, onClick = {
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
                                            DropdownMenuItem(text = { Text("${currency.flag} ${currency.code} – ${currency.displayName}") }, onClick = {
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
                                        Text(suffix, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.primary)
                                    }
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            )



                            if (convertedResult != null) {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(
                                            tr("Converted value", "换算结果"),
                                            fontWeight = FontWeight.Medium,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            convertedResult.orEmpty(),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Medium,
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
                                appFeedback.success(tr("Conversion complete", "换算完成"))
                                converterError = null
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Text(tr("Convert", "换算"))
                        }
                    },
                    dismissButton = {
                        com.example.myexpenseapp.ui.components.OutlinedButton(onClick = { showConverterDialog = false }) {
                            Text(tr("Close", "关闭"))
                        }
                    }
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

/** Show available receipt and sharing tools. */
@Composable
internal fun SmartToolsOptions(onInsights:()->Unit,onConverter:()->Unit) {
    Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
        SmartFeatureCard(tr("Expense Insights","消费分析"),tr("Review spending by category","按分类查看消费"),
            ExpenseIcon.Reports,ExpenseGreen,ExpenseGreenSoft,onInsights,"smart-insights")
        SmartFeatureCard(tr("Currency Converter","汇率转换器"),tr("Calculate an amount in another currency","换算不同货币的金额"),
            ExpenseIcon.Language,ExpenseBlue,ExpenseBlueSoft,onConverter,"smart-converter")
    }
}

@Composable
private fun SmartFeatureCard(title:String,subtitle:String,icon:ExpenseIcon,tint:Color,background:Color,
    onClick:()->Unit,tag:String) {
    val large=LocalDensity.current.fontScale>1.3f
    val titleLines=if(large)2 else 1
    val bodyLines=if(large)3 else 2
    val cardHeight=with(LocalDensity.current) {MaterialTheme.typography.titleMedium.lineHeight.toDp()*titleLines+
        MaterialTheme.typography.bodySmall.lineHeight.toDp()*bodyLines}+36.dp
    ExpenseCard(Modifier.fillMaxWidth().clickable(onClick=onClick).testTag(tag)) {
        Row(Modifier.fillMaxWidth().height(cardHeight.coerceAtLeast(96.dp)).padding(16.dp),
            verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            IconBadge(icon=icon,background=background,tint=tint,size=44.dp)
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                Text(title,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Medium,minLines=titleLines,maxLines=titleLines,overflow=TextOverflow.Ellipsis)
                Text(subtitle,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant,minLines=bodyLines,maxLines=bodyLines,overflow=TextOverflow.Ellipsis)
            }
            ExpenseIcon(ExpenseIcon.ChevronRight,modifier=Modifier.size(20.dp),tint=MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
