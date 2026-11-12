package com.example.myexpenseapp.ui.screens

import com.example.myexpenseapp.data.preferences.tr
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myexpenseapp.data.entity.AppUser
import com.example.myexpenseapp.data.entity.Transaction
import com.example.myexpenseapp.data.entity.UserNotification
import com.example.myexpenseapp.ui.components.WalletCardMedia
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.repository.ExpenseRepository
import com.example.myexpenseapp.ui.theme.ExpenseBlue
import com.example.myexpenseapp.ui.theme.ExpenseBlueSoft
import com.example.myexpenseapp.ui.theme.ExpenseCyan
import com.example.myexpenseapp.ui.theme.ExpenseCyanSoft
import com.example.myexpenseapp.ui.theme.ExpenseGreen
import com.example.myexpenseapp.ui.theme.ExpenseGreenSoft
import com.example.myexpenseapp.ui.theme.ExpenseOrange
import com.example.myexpenseapp.ui.theme.ExpenseOrangeSoft
import com.example.myexpenseapp.ui.theme.ExpensePurple
import com.example.myexpenseapp.ui.theme.ExpensePurpleDark
import com.example.myexpenseapp.ui.theme.ExpensePurpleSoft
import com.example.myexpenseapp.ui.theme.ExpenseRed
import com.example.myexpenseapp.ui.theme.ExpenseTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun HomeScreen(
    user: AppUser,
    onAddTransaction: () -> Unit = {},
    onSplitBill: () -> Unit = {},
    onBottomNavItem: (Int) -> Unit = {},
    onScan: () -> Unit = {},
    onReports: () -> Unit = {},
    onMyExpenses: () -> Unit = {},
    onGroups: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    ExpenseTheme {
        val context = LocalContext.current
        val repo = remember(context) { ExpenseRepository.getInstance(context) }
        val notificationScope = rememberCoroutineScope()
        var totalSpent by remember(user.id) { mutableStateOf(0.0) }
        var totalMoney by remember(user.id) { mutableStateOf(0.0) }
        var savingsTotal by remember(user.id) { mutableStateOf(0.0) }
        var walletChoices by remember(user.id) { mutableStateOf<List<com.example.myexpenseapp.data.entity.Wallet>>(emptyList()) }
        var selectedWalletId by remember(user.id) { mutableStateOf(AppSettings.getSelectedWalletId(context, user.id)) }
        val walletImageTick = AppSettings.walletCardImageChangeTick
        val activeWalletForCard = walletChoices.firstOrNull { it.id == selectedWalletId }
            ?: walletChoices.firstOrNull { it.isDefault }
            ?: walletChoices.firstOrNull()
        val walletCardColor = activeWalletForCard?.color ?: AppSettings.getSelectedWalletColor(context, user.id)
        val walletCardName = activeWalletForCard?.name ?: AppSettings.getSelectedWalletName(context, user.id) ?: tr("Wallet", "钱包")
        val walletCardMedia = remember(selectedWalletId, walletImageTick) {
            selectedWalletId?.let { id ->
                AppSettings.getWalletCardImagePath(context, id) to AppSettings.getWalletCardMimeType(context, id)
            }
        }
        val walletCardMotion = androidx.compose.animation.core.rememberInfiniteTransition(label = "wallet-card-motion")
        val walletMotionAlpha by walletCardMotion.animateFloat(initialValue = 0.62f, targetValue = 0.98f, animationSpec = androidx.compose.animation.core.infiniteRepeatable(animation = tween(1500), repeatMode = androidx.compose.animation.core.RepeatMode.Reverse), label = "wallet-card-glow")
        var showTotalMoney by remember(user.id) { mutableStateOf(false) }
        var hideMoney by remember(user.id) { mutableStateOf(false) }
        var recentTransactions by remember(user.id) { mutableStateOf<List<Transaction>>(emptyList()) }
        var recentTransactionCategories by remember(user.id) { mutableStateOf<Map<Long, String>>(emptyMap()) }
        var userNotifications by remember(user.id) { mutableStateOf<List<UserNotification>>(emptyList()) }
        var showNotifications by remember { mutableStateOf(false) }
        var walletMenuExpanded by remember { mutableStateOf(false) }

        LaunchedEffect(showNotifications, user.id) {
            if (showNotifications) {
                val latest = withContext(Dispatchers.IO) { repo.getUserNotifications(user.id) }
                userNotifications = latest
                withContext(Dispatchers.IO) { repo.markUserNotificationsRead(user.id) }
                userNotifications = latest.map { it.copy(isRead = true) }
            }
        }

        val avatarTick = AppSettings.avatarChangeTick
        val avatarBitmap = remember(user.id, avatarTick) {
            val path = AppSettings.getUserAvatarPath(context, user.id)
            AppSettings.loadBitmap(path)
        }
        val avatarPreset = remember(user.id, avatarTick) {
            AppSettings.getUserAvatarPreset(context, user.id)
        }
        val profileAvatarPath = remember(user.id, avatarTick) { AppSettings.getUserAvatarPath(context, user.id) }
        val profileAvatarMime = remember(user.id, avatarTick) { AppSettings.getUserAvatarMimeType(context, user.id) }

        LaunchedEffect(user.id) {
            coroutineScope {
                launch {
                    runCatching {
                        withContext(Dispatchers.IO) {
                            val loadedTransactions = async { repo.getRecentTransactionsByUser(user.id) }
                            val categoryNames = async { repo.getCategoriesForUser(user.id).associate { it.id to it.name } }
                            loadedTransactions.await() to categoryNames.await()
                        }
                    }.onSuccess { (transactions, categoryNames) ->
                        recentTransactions = transactions
                        recentTransactionCategories = transactions.mapNotNull { transaction ->
                            transaction.categoryId?.let { categoryId ->
                                categoryNames[categoryId]?.let { categoryId to it }
                            }
                        }.toMap()
                    }
                }

                launch {
                    runCatching { withContext(Dispatchers.IO) { repo.getUserNotifications(user.id) } }
                        .onSuccess { userNotifications = it }
                }

                launch {
                    runCatching { withContext(Dispatchers.IO) { repo.getWalletsByUser(user.id) } }
                        .onSuccess { loadedWallets ->
                            walletChoices = loadedWallets
                            val savedSelection = loadedWallets.firstOrNull { it.id == selectedWalletId }
                            val resolvedWallet = savedSelection
                                ?: loadedWallets.firstOrNull { it.isDefault }
                                ?: loadedWallets.firstOrNull()
                            if (resolvedWallet != null) {
                                selectedWalletId = resolvedWallet.id
                                AppSettings.setSelectedWallet(context, user.id, resolvedWallet.id, resolvedWallet.name, resolvedWallet.color)
                            }
                            val includedSavings = if (loadedWallets.any { it.includeSavingsInBalance }) savingsTotal else 0.0
                            totalMoney = (loadedWallets.sumOf { it.balance } + includedSavings).coerceAtLeast(0.0)
                        }
                }

                launch {
                    runCatching {
                        withContext(Dispatchers.IO) {
                            repo.getSavingsGoalsByUser(user.id).sumOf { it.currentAmount }
                        }
                    }.onSuccess { saved ->
                        savingsTotal = saved
                        val includedSavings = if (walletChoices.any { it.includeSavingsInBalance }) saved else 0.0
                        totalMoney = (walletChoices.sumOf { it.balance } + includedSavings).coerceAtLeast(0.0)
                    }
                }

                launch {
                    runCatching {
                        withContext(Dispatchers.IO) {
                            repo.getTotalExpense(user.id, 0L, System.currentTimeMillis())
                        }
                    }.onSuccess { totalSpent = it }
                }
            }
        }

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
                    .widthIn(max = 960.dp)
                    .fillMaxSize()
                    .align(Alignment.TopCenter)
                    .statusBarsPadding(),
                contentPadding = PaddingValues(start = 20.dp, top = 16.dp, end = 20.dp, bottom = 110.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Modern Fintech Header: User Avatar + Greeting + Date + Notification
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // User Avatar with online dot (clickable -> opens profile)
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clickable { onBottomNavItem(3) }
                        ) {
                            Surface(
                                modifier = Modifier.fillMaxSize(),
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                border = androidx.compose.foundation.BorderStroke(1.5.dp, ExpensePurple)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    when {
                                        profileAvatarMime == "image/gif" && profileAvatarPath != null -> {
                                            WalletCardMedia(profileAvatarPath, profileAvatarMime, Modifier.fillMaxSize().clip(CircleShape))
                                        }
                                        avatarBitmap != null -> {
                                            Image(
                                                bitmap = avatarBitmap.asImageBitmap(),
                                                contentDescription = "Avatar",
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .clip(CircleShape),
                                                contentScale = ContentScale.Crop
                                            )
                                        }
                                        avatarPreset != null -> {
                                            Text(text = avatarPreset, fontSize = 22.sp)
                                        }
                                        else -> {
                                            Text(
                                                text = user.name.take(1).uppercase().ifBlank { "U" },
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }

                            // Green status dot
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .align(Alignment.BottomEnd)
                                    .background(ExpenseGreen, CircleShape)
                                    .border(2.dp, MaterialTheme.colorScheme.background, CircleShape)
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${tr("Hello", "你好")}, ${user.name.split(" ").firstOrNull() ?: ""} 👋",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = getFormattedDate(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        // Currency indicator pill & Notification
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .clickable { onBottomNavItem(3) },
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(AppSettings.currentCurrency.flag, fontSize = 14.sp)
                                    Text(
                                        text = AppSettings.currentCurrency.code,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }

                            Surface(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clickable { showNotifications = true },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.Notifications,
                                        contentDescription = "Notifications",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    if (userNotifications.any { !it.isRead }) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(top = 5.dp, end = 5.dp)
                                                .size(9.dp)
                                                .background(ExpenseRed, CircleShape)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Premium Fintech Card (Chip, Contactless wave, Balance with Currency, Quick Actions)
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(26.dp),
                        color = Color.Transparent,
                        shadowElevation = 8.dp
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(210.dp)
                                .clip(RoundedCornerShape(26.dp))
                                .background(
                                    Brush.linearGradient(
                                        colors = runCatching {
                                            val colorHex = walletCardColor ?: return@runCatching listOf(Color(0xFF494650), Color(0xFF302E37))
                                            val displayColorHex = if (colorHex == "#7048E8") "#7968F2" else colorHex
                                            val base = Color(android.graphics.Color.parseColor(displayColorHex))
                                            val deeper = when (colorHex) {
                                                "#168AAD" -> Color(0xFF123B69)
                                                "#B63D52" -> Color(0xFF5F173A)
                                                "#2E9D72" -> Color(0xFF124C43)
                                                "#7968F2", "#7048E8" -> Color(0xFF30285F)
                                                else -> Color(0xFF302E37)
                                            }
                                            listOf(base, base.copy(alpha = 0.88f), deeper)
                                        }.getOrDefault(listOf(Color(0xFF494650), Color(0xFF302E37)))
                                    )
                                )
                                .clickable { showTotalMoney = !showTotalMoney }
                        ) {
                            walletCardMedia?.let { (mediaPath, mediaMime) ->
                                WalletCardMedia(
                                    path = mediaPath,
                                    mimeType = mediaMime,
                                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(26.dp)).alpha(0.34f)
                                )
                                Box(
                                    Modifier.fillMaxSize().clip(RoundedCornerShape(26.dp)).background(
                                        Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.30f), Color.Black.copy(alpha = 0.06f), Color.Black.copy(alpha = 0.36f)))
                                    )
                                )
                            }
                            val cardDecoration = when (walletCardColor) {
                                "#168AAD" -> "〰"
                                "#B63D52" -> "☼"
                                "#2E9D72" -> "❋"
                                "#7968F2", "#7048E8" -> "✦"
                                else -> ""
                            }
                            Column(Modifier.fillMaxSize().padding(16.dp)) {
                                val activeWallet = walletChoices.firstOrNull { it.id == selectedWalletId }
                                    ?: walletChoices.firstOrNull { it.isDefault }
                                    ?: walletChoices.firstOrNull()
                                // Card Top Row: Chip icon & Contactless wave icon
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        // Golden Chip Illustration
                                        Surface(
                                            modifier = Modifier.size(width = 34.dp, height = 26.dp),
                                            shape = RoundedCornerShape(6.dp),
                                            color = Color(0xFFFFD54F)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .border(1.dp, Color(0xFFC69200), RoundedCornerShape(6.dp))
                                            )
                                        }
                                        Icon(
                                            imageVector = Icons.Outlined.Sensors,
                                            contentDescription = "Contactless",
                                            tint = Color.White.copy(alpha = 0.8f),
                                            modifier = Modifier.size(20.dp)
                                        )
                                        if (cardDecoration.isNotEmpty()) Text(cardDecoration, color = Color.White.copy(alpha = walletMotionAlpha), fontSize = 23.sp)
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Column(horizontalAlignment = Alignment.End, modifier = Modifier.widthIn(max = 120.dp)) {
                                            Text(activeWallet?.name ?: walletCardName, color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(tr("WALLET CARD", "钱包卡"), color = Color.White.copy(alpha = 0.68f), style = MaterialTheme.typography.labelSmall)
                                        }
                                        Box {
                                            IconButton(onClick = { walletMenuExpanded = true }, modifier = Modifier.size(32.dp)) {
                                                Icon(Icons.Outlined.Menu, contentDescription = tr("Choose wallet", "选择钱包"), tint = Color.White, modifier = Modifier.size(21.dp))
                                            }
                                            DropdownMenu(expanded = walletMenuExpanded, onDismissRequest = { walletMenuExpanded = false }) {
                                                walletChoices.forEach { wallet ->
                                                    DropdownMenuItem(
                                                        text = { Text(wallet.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                                        trailingIcon = if (wallet.id == selectedWalletId) ({ Text("✓", color = MaterialTheme.colorScheme.primary) }) else null,
                                                        onClick = {
                                                            walletMenuExpanded = false
                                                            selectedWalletId = wallet.id
                                                            AppSettings.setSelectedWallet(context, user.id, wallet.id, wallet.name, wallet.color)
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))
                                val rawWalletBalance = activeWallet?.let { it.balance + if (it.includeSavingsInBalance) savingsTotal else 0.0 } ?: totalMoney
                                val activeWalletBalance = if (kotlin.math.abs(rawWalletBalance) < 0.005) 0.0 else rawWalletBalance
                                val spendingAmount = kotlin.math.abs(totalSpent).let { if (it < 0.005) 0.0 else it }
                                val spendingDisplay = "−${AppSettings.formatAmount(spendingAmount)}"
                                val balanceDisplay = if (hideMoney) "${if (showTotalMoney) "" else "−"}${AppSettings.currentCurrency.symbol} ****" else if (showTotalMoney) AppSettings.formatAmount(activeWalletBalance) else spendingDisplay

                                // Balance Row
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Bottom
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = "${tr(if (showTotalMoney) "Total money" else "Total spending", if (showTotalMoney) "总余额" else "总支出")} (${AppSettings.currentCurrency.code})",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = Color.White.copy(alpha = 0.8f)
                                            )
                                            IconButton(onClick = { hideMoney = !hideMoney }, modifier = Modifier.size(30.dp)) {
                                                Icon(
                                                    imageVector = if (hideMoney) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                                    contentDescription = if (hideMoney) "Show amounts" else "Hide amounts",
                                                    tint = Color.White.copy(alpha = 0.9f),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = balanceDisplay,
                                            maxLines = 1,
                                            softWrap = false,
                                            style = MaterialTheme.typography.headlineLarge.copy(
                                                fontSize = when {
                                                    balanceDisplay.length > 18 -> 12.sp
                                                    balanceDisplay.length > 14 -> 16.sp
                                                    balanceDisplay.length > 11 -> 20.sp
                                                    balanceDisplay.length > 9 -> 25.sp
                                                    else -> MaterialTheme.typography.headlineLarge.fontSize
                                                }
                                            ),
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (showTotalMoney || activeWallet?.color == "#B63D52") Color.White else Color(0xFFFF8A8A)
                                        )
                                    }

                                    val chartColor by animateColorAsState(
                                        targetValue = if (showTotalMoney) Color(0xFF72F0B2) else Color(0xFFFF8A8A),
                                        animationSpec = tween(450),
                                        label = "balanceChartColor"
                                    )
                                    SmoothLineChart(
                                        points = if (showTotalMoney) {
                                            listOf(10f, 18f, 14f, 28f, 22f, 38f, 42f)
                                        } else {
                                            listOf(42f, 38f, 22f, 28f, 14f, 18f, 10f)
                                        },
                                        modifier = Modifier
                                            .width(95.dp)
                                            .height(55.dp),
                                        lineColor = chartColor
                                    )
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                // Action Buttons Row inside Card
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Button(
                                        onClick = onAddTransaction,
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color.White,
                                            contentColor = ExpensePurpleDark
                                        )
                                    ) {
                                        ExpenseIcon(ExpenseIcon.Add, modifier = Modifier.size(16.dp), tint = ExpensePurpleDark)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = tr("Add Expense", "添加支出"),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }

                                    Button(
                                        onClick = onReports,
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color.White.copy(alpha = 0.22f),
                                            contentColor = Color.White
                                        )
                                    ) {
                                        ExpenseIcon(ExpenseIcon.Reports, modifier = Modifier.size(16.dp), tint = Color.White)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(tr("Report", "报表"), fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1, softWrap = false)
                                    }
                                }
                            }
                        }
                    }
                }

                // Quick Access Section (Fintech Tiles)
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        SectionHeader(title = tr("Quick Access", "快捷功能"))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            QuickAccessItem(
                                label = tr("Records", "收支记录"),
                                icon = ExpenseIcon.Receipt,
                                background = ExpenseBlueSoft,
                                tint = ExpenseBlue,
                                onClick = onMyExpenses,
                                modifier = Modifier.weight(1f)
                            )
                            QuickAccessItem(
                                label = tr("Groups", "群组"),
                                icon = ExpenseIcon.Groups,
                                background = ExpensePurpleSoft,
                                tint = ExpensePurple,
                                onClick = onGroups,
                                modifier = Modifier.weight(1f)
                            )
                            QuickAccessItem(
                                label = tr("Reports", "报表"),
                                icon = ExpenseIcon.Reports,
                                background = ExpenseGreenSoft,
                                tint = ExpenseGreen,
                                onClick = onReports,
                                modifier = Modifier.weight(1f)
                            )
                            QuickAccessItem(
                                label = tr("Split Bill", "AA分账"),
                                icon = ExpenseIcon.Groups,
                                background = ExpenseCyanSoft,
                                tint = ExpenseCyan,
                                onClick = onSplitBill,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Recent Activity Section
                item {
                    SectionHeader(
                        title = tr("Recent Activity", "近期动态"),
                        action = if (recentTransactions.isNotEmpty()) tr("See All >", "查看全部 >") else null,
                        onAction = onMyExpenses
                    )
                }

                if (recentTransactions.isEmpty()) {
                    item {
                        EmptyState(
                            icon = ExpenseIcon.Receipt,
                            title = tr("No transactions yet", "暂无交易记录"),
                            body = tr("Your spending records will appear here as you add expenses or scan receipts.", "添加支出或扫描小票后，您的消费记录将显示在这里。")
                        )
                    }
                } else {
                    items(recentTransactions.take(5), key = { it.id }) { tx ->
                        RecentActivityRow(
                            title = recentTransactionCategories[tx.categoryId]?.let { name ->
              when (name.trim().lowercase()) {
                  "food & dining" -> tr("Food & Dining", "餐饮")
                  "bills" -> tr("Bills", "账单")
                  "shopping" -> tr("Shopping", "购物")
                  "transport" -> tr("Transport", "交通")
                  "lifestyle" -> tr("Lifestyle", "生活")
                  else -> name
              }
          } ?: tx.note?.takeIf { it.isNotBlank() }
              ?: if (tx.type == com.example.myexpenseapp.data.entity.TransactionType.INCOME) tr("Income", "收入") else tr("Expense", "支出"),
                            subtitle = formatDate(tx.date),
                            amount = "${if (tx.type == com.example.myexpenseapp.data.entity.TransactionType.EXPENSE) "-" else "+"} ${AppSettings.formatAmount(tx.amount)}",
                            icon = if (tx.type == com.example.myexpenseapp.data.entity.TransactionType.EXPENSE) ExpenseIcon.Restaurant else ExpenseIcon.ArrowUp,
                            tint = if (tx.type == com.example.myexpenseapp.data.entity.TransactionType.EXPENSE) ExpenseOrange else ExpenseGreen,
                            background = if (tx.type == com.example.myexpenseapp.data.entity.TransactionType.EXPENSE) ExpenseOrangeSoft else ExpenseGreenSoft
                        )
                    }
                }
            }

            // Bottom Navigation Bar
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
            ) {
                ExpenseBottomBar(
                    items = navItems,
                    selectedIndex = 0,
                    onItemClick = onBottomNavItem,
                    onCenterClick = onScan,
                    centerLabel = "Scan"
                )
            }

            if (showNotifications) {
                AlertDialog(
                    onDismissRequest = { showNotifications = false },
                    title = { Text(tr("Notifications", "通知")) },
                    text = {
                        if (userNotifications.isEmpty()) {
                            Text(tr("You’re all caught up. New updates will appear here.", "目前没有新通知，有更新时会显示在这里。"))
                        } else {
                            LazyColumn(
                                modifier = Modifier.heightIn(max = 380.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(userNotifications, key = { it.id }) { notification ->
                                    val title: String
                                    val message: String
                                    when (notification.type) {
                                        "TRANSACTION_REPORTED" -> {
                                            title = tr("Transaction reported", "交易已被举报")
                                            message = tr(
                                                "One of your transactions was reported for review (${notification.reportCount}/3).",
                                                "你的一笔交易被举报并提交审核（${notification.reportCount}/3）。"
                                            )
                                        }
                                        "ACCOUNT_BLOCKED" -> {
                                            title = tr("Account locked", "账号已锁定")
                                            message = tr(
                                                "Your account was locked after 3 different transactions were reported.",
                                                "你有 3 笔不同交易被举报，账号已锁定。"
                                            )
                                        }
                                        else -> {
                                            title = notification.title.ifBlank { tr("Account update", "账号通知") }
                                            message = notification.message.ifBlank {
                                                tr("There is an update to your account.", "你的账号有新通知。")
                                            }
                                        }
                                    }
                                    SwipeToDeleteItem(
                                        itemKey = notification.id,
                                        onDelete = {
                                            userNotifications = userNotifications.filterNot { it.id == notification.id }
                                            notificationScope.launch {
                                                withContext(Dispatchers.IO) {
                                                    repo.deleteUserNotification(notification.id, user.id)
                                                }
                                            }
                                        }
                                    ) { cardModifier ->
                                        Surface(
                                            modifier = cardModifier,
                                            shape = RoundedCornerShape(14.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(12.dp),
                                                verticalAlignment = Alignment.Top
                                            ) {
                                                NotificationIconBadge(notification.type)
                                                Spacer(Modifier.width(12.dp))
                                                Column(
                                                    modifier = Modifier.weight(1f),
                                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                                ) {
                                                    Text(
                                                        title,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 2
                                                    )
                                                    Text(
                                                        message,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    Text(
                                                        java.text.SimpleDateFormat("dd MMM yyyy, HH:mm", java.util.Locale.getDefault())
                                                            .format(java.util.Date(notification.createdAt)),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showNotifications = false }) {
                            Text(tr("OK", "确定"))
                        }
                    }
                )
            }
        }
    }
}

private fun getFormattedDate(): String {
    return java.text.SimpleDateFormat("EEEE, dd MMM", java.util.Locale.US).format(java.util.Date())
}

private fun formatDate(timestamp: Long): String {
    return java.text.SimpleDateFormat("MMM dd, yyyy", java.util.Locale.US).format(java.util.Date(timestamp))
}

@Composable
private fun QuickAccessItem(
    label: String,
    icon: ExpenseIcon,
    background: Color,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .padding(horizontal = 4.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconBadge(icon = icon, background = background, tint = tint, size = 46.dp)
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}

@Composable
private fun RecentActivityRow(
    title: String,
    subtitle: String,
    amount: String,
    icon: ExpenseIcon,
    tint: Color,
    background: Color
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconBadge(icon = icon, background = background, tint = tint, size = 44.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = amount,
                modifier = Modifier.width(116.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.End,
                maxLines = 1,
                softWrap = false,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = when {
                        amount.length > 18 -> 9.sp
                        amount.length > 15 -> 10.sp
                        amount.length > 13 -> 11.sp
                        amount.length > 10 -> 13.sp
                        else -> MaterialTheme.typography.titleMedium.fontSize
                    }
                ),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
