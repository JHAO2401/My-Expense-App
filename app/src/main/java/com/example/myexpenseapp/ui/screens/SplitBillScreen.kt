package com.example.myexpenseapp.ui.screens

import com.example.myexpenseapp.data.preferences.tr
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.myexpenseapp.data.entity.ExpenseShare
import com.example.myexpenseapp.data.entity.GroupExpense
import com.example.myexpenseapp.data.entity.SplitType
import com.example.myexpenseapp.data.entity.Transaction
import com.example.myexpenseapp.data.entity.TransactionType
import com.example.myexpenseapp.data.repository.ExpenseRepository
import com.example.myexpenseapp.ui.theme.ExpenseBorder
import com.example.myexpenseapp.ui.theme.ExpenseInk
import com.example.myexpenseapp.ui.theme.ExpenseLavender
import com.example.myexpenseapp.ui.theme.ExpensePurple
import com.example.myexpenseapp.ui.theme.ExpensePurpleSoft
import com.example.myexpenseapp.ui.theme.ExpenseRedSoft
import com.example.myexpenseapp.ui.theme.ExpenseTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SplitBillScreen(
    user: AppUser,
    onBack: () -> Unit = {},
    onCreateBillSuccess: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    ExpenseTheme {
        val context = LocalContext.current
        val repo = remember(context) { ExpenseRepository.getInstance(context) }
        val scope = rememberCoroutineScope()

        var billTitle by remember { mutableStateOf("") }
        var billAmountInput by remember { mutableStateOf("") }
        val billAmountValue = billAmountInput.toDoubleOrNull() ?: 0.0
        val billAmountUnit = when {
            kotlin.math.abs(billAmountValue) >= 1_000_000_000.0 -> "B"
            kotlin.math.abs(billAmountValue) >= 1_000_000.0 -> "M"
            kotlin.math.abs(billAmountValue) >= 1_000.0 -> "K"
            else -> ""
        }
        var sstInput by remember { mutableStateOf("") }
        var discountInput by remember { mutableStateOf("") }
        var discountPercent by remember { mutableStateOf(false) }
        val autoSplitEnabled = remember(user.id) { AppSettings.isAutoSplitEnabled(context, user.id) }
        var isEqualSplit by remember(user.id, autoSplitEnabled) { mutableStateOf(autoSplitEnabled) }
        var errorMessage by remember { mutableStateOf<String?>(null) }
        var isSaving by remember { mutableStateOf(false) }

        var members by remember(user.id) {
            mutableStateOf(listOf(SplitMember(user.id, user.name, 0.0, "", isSelected = true)))
        }

        fun finalBillTotal(
            subtotalInput: String = billAmountInput,
            sstRateInput: String = sstInput,
            discountValueInput: String = discountInput,
            discountIsPercent: Boolean = discountPercent
        ): Double {
            val subtotal = subtotalInput.toDoubleOrNull() ?: 0.0
            val sstRate = sstRateInput.toDoubleOrNull() ?: 0.0
            val sst = subtotal * sstRate / 100.0
            val discountValue = discountValueInput.toDoubleOrNull() ?: 0.0
            val discount = if (discountIsPercent) subtotal * discountValue.coerceAtMost(100.0) / 100.0 else discountValue
            return (subtotal + sst - discount).coerceAtLeast(0.0)
        }

        fun recalculateEqualShares(total: Double = finalBillTotal()) {
            if (!isEqualSplit) return
            val selectedCount = members.count { it.isSelected }.coerceAtLeast(1)
            members = members.map { member ->
                val share = if (member.isSelected) total / selectedCount else 0.0
                member.copy(
                    amount = share,
                    amountInput = if (member.isSelected && total > 0) String.format(java.util.Locale.US, "%.2f", share) else ""
                )
            }
        }

        LaunchedEffect(user.id) {
            members = withContext(Dispatchers.IO) {
                repo.getAllUsers()
                    .filter { it.isActive }
                    .map { account ->
                        SplitMember(
                            userId = account.id,
                            name = account.name,
                            amount = 0.0,
                            amountInput = "",
                            isSelected = account.id == user.id
                        )
                    }
            }
        }

        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
                contentPadding = PaddingValues(start = 20.dp, top = 16.dp, end = 20.dp, bottom = 100.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Top Header Row
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BackButton(onClick = onBack)
                        Text(
                            text = tr("Split Bill", "AA分账"),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 12.dp)
                        )
                    }
                }

                if (errorMessage != null) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = ExpenseRedSoft
                        ) {
                            Text(
                                text = errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                // Bill Title and Amount Inputs
                item {
                    ExpenseCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedTextField(
                                value = billTitle,
                                onValueChange = {
                                    billTitle = it
                                    errorMessage = null
                                },
                                label = { Text(tr("Receipt Description", "账单描述（例如：聚餐/小票）")) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            )

                            OutlinedTextField(
                                value = billAmountInput,
                                onValueChange = {
                                    val updatedAmount = it.filter { c -> c.isDigit() || c == '.' }
                                    billAmountInput = updatedAmount
                                    errorMessage = null
                                    recalculateEqualShares(finalBillTotal(subtotalInput = updatedAmount))
                                },
                                label = { Text("Amount (${AppSettings.currentCurrency.symbol})") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                trailingIcon = {
                                    if (billAmountUnit.isNotEmpty()) {
                                        Surface(
                                            shape = RoundedCornerShape(7.dp),
                                            color = ExpensePurpleSoft
                                        ) {
                                            Text(
                                                billAmountUnit,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                color = ExpensePurple,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            )

                            OutlinedTextField(
                                value = sstInput,
                                onValueChange = {
                                    val updatedSst = it.filter { c -> c.isDigit() || c == '.' }
                                    sstInput = updatedSst
                                    recalculateEqualShares(finalBillTotal(sstRateInput = updatedSst))
                                },
                                label = { Text("SST (%)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                trailingIcon = { Text("%", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(end = 12.dp)) },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(tr("Discount", "折扣"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                                OutlinedTextField(
                                    value = discountInput,
                                    onValueChange = {
                                        val updatedDiscount = it.filter { c -> c.isDigit() || c == '.' }
                                        discountInput = updatedDiscount
                                        recalculateEqualShares(finalBillTotal(discountValueInput = updatedDiscount))
                                    },
                                    label = { Text(tr("Discount", "折扣")) },
                                    leadingIcon = if (!discountPercent) {
                                        {
                                            Text(AppSettings.currentCurrency.symbol, fontWeight = FontWeight.Bold, color = ExpensePurple, modifier = Modifier.padding(start = 12.dp))
                                        }
                                    } else null,
                                    trailingIcon = {
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(end = 8.dp)) {
                                            listOf(false to "−", true to "%").forEach { (isPercent, label) ->
                                                val selected = discountPercent == isPercent
                                                Surface(
                                                    modifier = Modifier.clickable {
                                                        discountPercent = isPercent
                                                        recalculateEqualShares(finalBillTotal(discountIsPercent = isPercent))
                                                    },
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = if (selected) ExpensePurple else MaterialTheme.colorScheme.surfaceVariant
                                                ) {
                                                    Text(
                                                        label,
                                                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                                    )
                                                }
                                            }
                                        }
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp)
                                )
                            }
                            val enteredDiscountPercent = discountInput.toDoubleOrNull() ?: 0.0
                            if (discountPercent && enteredDiscountPercent > 100.0) {
                                Text(
                                    tr("Discount percentage cannot exceed 100%.", "折扣百分比不能超过 100%。"),
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(tr("Final total", "最终总额"), color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(AppSettings.formatAmount(finalBillTotal()), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                }

                // Split Method Section
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeader(title = tr("Split Method", "分摊方式"))
                        if (autoSplitEnabled) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Button(
                                    onClick = {
                                        isEqualSplit = true
                                        val total = finalBillTotal()
                                        val selectedCount = members.count { it.isSelected }.coerceAtLeast(1)
                                        members = members.map {
                                            val share = if (it.isSelected) total / selectedCount else 0.0
                                            it.copy(amount = share, amountInput = if (it.isSelected && total > 0) String.format(java.util.Locale.US, "%.2f", share) else "")
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isEqualSplit) ExpensePurple else Color.White,
                                        contentColor = if (isEqualSplit) Color.White else ExpenseInk
                                    )
                                ) {
                                    Text(tr("Equal", "均摊"), fontWeight = FontWeight.Bold)
                                }

                                Button(
                                    onClick = {
                                        isEqualSplit = false
                                        members = members.map {
                                            val total = finalBillTotal()
                                            val count = members.count { member -> member.isSelected }.coerceAtLeast(1)
                                            val share = if (it.isSelected) total / count else 0.0
                                            it.copy(amount = share, amountInput = if (it.isSelected && total > 0) String.format(java.util.Locale.US, "%.2f", share) else "")
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (!isEqualSplit) ExpensePurple else Color.White,
                                        contentColor = if (!isEqualSplit) Color.White else ExpenseInk
                                    )
                                ) {
                                    Text(tr("Custom", "按比例/自定义"), fontWeight = FontWeight.Bold)
                                }
                            }
                        } else {
                            Text(
                                tr(
                                    "Auto Split is off. Enter each selected member's share manually.",
                                    "自动分账已关闭，请手动填写每位成员的分摊金额。"
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Members List Section
                item {
                    SectionHeader(title = tr("Members", "成员"))
                }

                items(members.size) { idx ->
                    val member = members[idx]
                    val displayName = if (member.userId == user.id) tr("You", "你") else member.name
                    ExpenseCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (member.userId != user.id) {
                                    val nextMembers = members.mapIndexed { index, item ->
                                        if (index == idx) item.copy(isSelected = !item.isSelected) else item
                                    }
                                    val total = finalBillTotal()
                                    val selectedCount = nextMembers.count { it.isSelected }.coerceAtLeast(1)
                                    members = nextMembers.map {
                                        val share = if (it.isSelected && isEqualSplit) total / selectedCount else if (it.isSelected) it.amount else 0.0
                                        it.copy(
                                            amount = share,
                                            amountInput = if (it.isSelected && (isEqualSplit || share > 0)) String.format(java.util.Locale.US, "%.2f", share) else ""
                                        )
                                    }
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconBadge(
                                icon = ExpenseIcon.Profile,
                                background = ExpensePurpleSoft,
                                tint = ExpensePurple,
                                size = 44.dp
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Text(
                                text = displayName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = ExpenseInk,
                                modifier = Modifier.weight(1f)
                            )
                            if (!isEqualSplit && member.isSelected) {
                                OutlinedTextField(
                                    value = member.amountInput,
                                    onValueChange = { value ->
                                        val sanitized = value.filter { it.isDigit() || it == '.' }
                                        members = members.mapIndexed { index, item ->
                                            if (index == idx) item.copy(amountInput = sanitized, amount = sanitized.toDoubleOrNull() ?: 0.0) else item
                                        }
                                    },
                                    modifier = Modifier.width(110.dp),
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    label = { Text(AppSettings.currentCurrency.symbol) }
                                )
                            } else {
                                Text(
                                    text = AppSettings.formatAmountInCurrency(member.amount),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))

                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .background(
                                        color = if (member.isSelected) ExpensePurple else Color.Transparent,
                                        shape = CircleShape
                                    )
                                    .border(
                                        width = 2.dp,
                                        color = if (member.isSelected) ExpensePurple else ExpenseBorder,
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (member.isSelected) {
                                    ExpenseIcon(
                                        icon = ExpenseIcon.Check,
                                        modifier = Modifier.size(16.dp),
                                        tint = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Fixed Bottom Button
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                Button(
                    onClick = {
                        val titleTrimmed = billTitle.trim()
                        val totalAmt = finalBillTotal()
                        val selectedMembers = members.filter { it.isSelected }
                        if (titleTrimmed.isBlank() || totalAmt <= 0.0) {
                            errorMessage = tr("Enter a description and a valid total amount.", "请输入账单描述和有效总金额。")
                            return@Button
                        }
                        if (selectedMembers.size < 2) {
                            errorMessage = tr("Select at least one other member to split this bill.", "请至少选择一位其他成员一起分摊。")
                            return@Button
                        }
                        val selectedTotal = selectedMembers.sumOf { it.amount }
                        if (!isEqualSplit && kotlin.math.abs(selectedTotal - totalAmt) > 0.01) {
                            errorMessage = tr("Custom shares must add up to the total amount.", "自定义分摊金额总和必须等于账单总额。")
                            return@Button
                        }
                        scope.launch {
                            isSaving = true
                            errorMessage = null
                            try {
                                withContext(Dispatchers.IO) {
                                    val wallet = repo.getDefaultWallet(user.id)
                                        ?: repo.getWalletsByUser(user.id).firstOrNull()
                                        ?: throw IllegalStateException(tr("No wallet is available for your account.", "您的账户还没有可用钱包。"))
                                    val selectedIds = selectedMembers.map { it.userId }
                                    val group = repo.getGroupsByUser(user.id).firstOrNull { it.name == "Shared Expenses" }
                                    val groupId = if (group != null) {
                                        repo.addGroupMembers(group.id, selectedIds)
                                        group.id
                                    } else {
                                        repo.insertGroup("Shared Expenses", user.id, selectedIds.filter { it != user.id })
                                    }
                                    val baseTotal = AppSettings.convertToBaseCurrency(totalAmt)
                                    val baseShares = selectedMembers.map { member ->
                                        ExpenseShare(
                                            groupExpenseId = 0L,
                                            userId = member.userId,
                                            amountOwed = AppSettings.convertToBaseCurrency(member.amount)
                                        )
                                    }
                                    repo.insertGroupExpense(
                                        GroupExpense(
                                            groupId = groupId,
                                            paidBy = user.id,
                                            amount = baseTotal,
                                            description = titleTrimmed,
                                            splitType = if (isEqualSplit) SplitType.EQUAL else SplitType.EXACT
                                        ),
                                        baseShares
                                    )
                                    val myShare = selectedMembers.first { it.userId == user.id }.amount
                                    repo.insertTransaction(
                                        Transaction(
                                            walletId = wallet.id,
                                            userId = user.id,
                                            amount = AppSettings.convertToBaseCurrency(myShare),
                                            type = TransactionType.EXPENSE,
                                            note = "Split Bill: $titleTrimmed",
                                            date = System.currentTimeMillis()
                                        )
                                    )
                                }
                                onCreateBillSuccess()
                            } catch (e: Exception) {
                                errorMessage = e.message ?: tr("Failed to save bill.", "保存账单失败。")
                            } finally {
                                isSaving = false
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    enabled = !isSaving,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ExpensePurple)
                ) {
                    Text(
                        text = if (isSaving) tr("Saving...", "保存中...") else tr("Create Bill", "生成账单"),
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
        }
    }
}

private data class SplitMember(
    val userId: Long,
    val name: String,
    val amount: Double,
    val amountInput: String,
    val isSelected: Boolean
)
