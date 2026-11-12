package com.example.myexpenseapp.ui.screens

import com.example.myexpenseapp.data.preferences.tr
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EmojiEmotions
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import com.example.myexpenseapp.ui.components.WalletCardMedia
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myexpenseapp.data.entity.AppUser
import com.example.myexpenseapp.data.entity.UserRole
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.preferences.ThemeMode
import com.example.myexpenseapp.data.repository.ExpenseRepository
import com.example.myexpenseapp.ui.theme.ExpenseBlue
import com.example.myexpenseapp.ui.theme.ExpenseBlueSoft
import com.example.myexpenseapp.ui.theme.ExpenseGreen
import com.example.myexpenseapp.ui.theme.ExpenseGreenSoft
import com.example.myexpenseapp.ui.theme.ExpensePurple
import com.example.myexpenseapp.ui.theme.ExpensePurpleDark
import com.example.myexpenseapp.ui.theme.ExpensePurpleSoft
import com.example.myexpenseapp.ui.theme.ExpenseRed
import com.example.myexpenseapp.ui.theme.ExpenseRedSoft
import com.example.myexpenseapp.ui.theme.ExpenseTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ProfileScreen(
    user: AppUser,
    onBack: () -> Unit = {},
    onBottomNavItem: (Int) -> Unit = {},
    onScan: () -> Unit = {},
    onSmartFeatures: () -> Unit = {},
    onFinanceManagement: () -> Unit = {},
    onUserUpdated: (AppUser) -> Unit = {},
    onLogout: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    ExpenseTheme {
        val context = LocalContext.current
        val repo = remember(context) { ExpenseRepository.getInstance(context) }
        val scope = rememberCoroutineScope()

        var monthlySpending by remember(user.id) { mutableStateOf(0.0) }
        var totalMoney by remember(user.id) { mutableStateOf(0.0) }
        var showTotalMoney by remember(user.id) { mutableStateOf(false) }
        var hideMoney by remember(user.id) { mutableStateOf(false) }
        var showPasswordDialog by remember { mutableStateOf(false) }
        var showCurrencyDialog by remember { mutableStateOf(false) }
        var showThemeDialog by remember { mutableStateOf(false) }
        var showLanguageDialog by remember { mutableStateOf(false) }
        var showAvatarDialog by remember { mutableStateOf(false) }
        var showPresetAvatarDialog by remember { mutableStateOf(false) }
        var showRenameDialog by remember { mutableStateOf(false) }
        var renameName by remember(user.id) { mutableStateOf(user.name) }
        var renameError by remember { mutableStateOf<String?>(null) }
        var isSavingName by remember { mutableStateOf(false) }

        var oldPasswordInput by remember { mutableStateOf("") }
        var newPasswordInput by remember { mutableStateOf("") }
        var confirmNewPasswordInput by remember { mutableStateOf("") }
        var passwordError by remember { mutableStateOf<String?>(null) }
        var passwordSuccess by remember { mutableStateOf<String?>(null) }

        var showAboutDialog by remember { mutableStateOf(false) }

        // Local state for user avatar
        val avatarTick = AppSettings.avatarChangeTick
        var avatarBitmap by remember(user.id, avatarTick) {
            val path = AppSettings.getUserAvatarPath(context, user.id)
            mutableStateOf(AppSettings.loadBitmap(path))
        }
        var avatarPreset by remember(user.id, avatarTick) {
            mutableStateOf(AppSettings.getUserAvatarPreset(context, user.id))
        }
        val avatarMediaPath = remember(user.id, avatarTick) { AppSettings.getUserAvatarPath(context, user.id) }
        val avatarMediaMime = remember(user.id, avatarTick) { AppSettings.getUserAvatarMimeType(context, user.id) }

        // Camera Launcher for Profile Photo
        val cameraLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.TakePicturePreview()
        ) { bitmap: Bitmap? ->
            if (bitmap != null) {
                AppSettings.saveUserAvatarBitmap(context, user.id, bitmap)
                avatarBitmap = bitmap
                avatarPreset = null
                showAvatarDialog = false
            }
        }

        // Gallery Picker Launcher for Profile Photo
        val galleryLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument()
        ) { uri: Uri? ->
            if (uri != null) {
                runCatching {
                    runCatching { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                    AppSettings.saveUserAvatarMedia(context, user.id, uri, context.contentResolver.getType(uri))
                    avatarBitmap = null
                    avatarPreset = null
                    showAvatarDialog = false
                }
            }
        }

        LaunchedEffect(user.id) {
            launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        repo.getTotalExpense(user.id, 0L, System.currentTimeMillis())
                    }
                }.onSuccess { monthlySpending = it }
            }
            launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        repo.getWalletsByUser(user.id).sumOf { it.balance }.coerceAtLeast(0.0)
                    }
                }.onSuccess { totalMoney = it }
            }
        }

        val navItems = if (user.role == UserRole.ADMIN) listOf(
            ExpenseNavItem("Dashboard", ExpenseIcon.Dashboard),
            ExpenseNavItem("Users", ExpenseIcon.Users),
            ExpenseNavItem("Reports", ExpenseIcon.Reports),
            ExpenseNavItem("Profile", ExpenseIcon.Profile)
        ) else listOf(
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
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Top Header Row
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BackButton(onClick = onBack)
                        Text(
                            text = tr("Account & Settings", "账户与设置"),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 12.dp)
                        )
                    }
                }

                // Interactive User Profile Card (Changeable Avatar + Name + Email)
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Avatar with interactive camera badge
                            Box(
                                modifier = Modifier
                                    .size(76.dp)
                                    .clickable { showAvatarDialog = true }
                            ) {
                                Surface(
                                    modifier = Modifier.fillMaxSize(),
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    border = androidx.compose.foundation.BorderStroke(2.dp, ExpensePurple)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        when {
                                            avatarMediaMime == "image/gif" && avatarMediaPath != null -> {
                                                WalletCardMedia(avatarMediaPath, avatarMediaMime, Modifier.fillMaxSize().clip(CircleShape))
                                            }
                                            avatarBitmap != null -> {
                                                Image(
                                                    bitmap = avatarBitmap!!.asImageBitmap(),
                                                    contentDescription = "Avatar",
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .clip(CircleShape),
                                                    contentScale = ContentScale.Crop
                                                )
                                            }
                                            avatarPreset != null -> {
                                                Text(
                                                    text = avatarPreset!!,
                                                    fontSize = 34.sp
                                                )
                                            }
                                            else -> {
                                                Text(
                                                    text = user.name.take(1).uppercase().ifBlank { "U" },
                                                    style = MaterialTheme.typography.headlineMedium,
                                                    fontWeight = FontWeight.Black,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    }
                                }

                                // Camera action badge on corner of avatar
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .align(Alignment.BottomEnd)
                                        .background(ExpensePurple, CircleShape)
                                        .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.PhotoCamera,
                                        contentDescription = "Change photo",
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(16.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = user.name.ifBlank { "User" },
                                        modifier = Modifier.weight(1f),
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                    IconButton(
                                        onClick = {
                                            renameName = user.name
                                            renameError = null
                                            showRenameDialog = true
                                        },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Edit,
                                            contentDescription = tr("Edit name", "修改姓名"),
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = user.email,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = ExpenseGreen.copy(alpha = 0.12f)
                                ) {
                                    Text(
                                        text = tr("✓ Verified Member", "✓ 验证会员"),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = ExpenseGreen,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (passwordSuccess != null) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = ExpenseGreenSoft,
                            border = androidx.compose.foundation.BorderStroke(1.dp, ExpenseGreen)
                        ) {
                            Text(
                                text = passwordSuccess.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1B5E20),
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                // Monthly Summary Card (Uses Selected Currency!)
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(Brush.linearGradient(listOf(Color(0xFF5267E8), Color(0xFF1C315F))))
                            .clickable { showTotalMoney = !showTotalMoney }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = tr(if (showTotalMoney) "Total money" else "Total spending", if (showTotalMoney) "总余额" else "总支出"),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color.White.copy(alpha = 0.88f)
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
                                    text = if (hideMoney) "${if (showTotalMoney) "" else "−"}${AppSettings.currentCurrency.symbol} ****" else if (showTotalMoney) AppSettings.formatAmount(totalMoney) else "−${AppSettings.formatAmount(monthlySpending)}",
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (showTotalMoney) Color.White else Color(0xFFFF8A8A)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${if (showTotalMoney) tr("Tap to view spending", "点击查看总支出") else tr("Tap to view total money", "点击查看总余额")} · ${AppSettings.currentCurrency.code}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.76f)
                                )
                            }
                            val spendingBars = listOf(44.dp, 36.dp, 30.dp, 22.dp, 28.dp, 18.dp)
                            val balanceBars = listOf(18.dp, 22.dp, 28.dp, 30.dp, 36.dp, 44.dp)
                            val barColor by animateColorAsState(
                                targetValue = if (showTotalMoney) Color(0xFF72F0B2) else Color(0xFFFF8A8A),
                                animationSpec = tween(450),
                                label = "summaryBarsColor"
                            )
                            Row(
                                modifier = Modifier.height(50.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                (if (showTotalMoney) balanceBars else spendingBars).forEachIndexed { index, barHeight ->
                                    val animatedHeight by animateDpAsState(
                                        targetValue = barHeight,
                                        animationSpec = tween(durationMillis = 550),
                                        label = "summaryBar$index"
                                    )
                                    Box(
                                        modifier = Modifier
                                            .width(7.dp)
                                            .height(animatedHeight)
                                            .background(barColor, RoundedCornerShape(50))
                                    )
                                }
                            }
                        }
                    }
                }

                // Settings Group: App Preferences
                item {
                    Text(
                        text = tr("PREFERENCES", "偏好设置"),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        letterSpacing = 1.sp
                    )
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        // Currency Switcher
                        SettingsRowItem(
                            title = tr("Currency", "货币"),
                            trailingText = "${AppSettings.currentCurrency.flag} ${AppSettings.currentCurrency.code} (${AppSettings.currentCurrency.symbol})",
                            icon = ExpenseIcon.Language,
                            tint = ExpenseBlue,
                            background = ExpenseBlueSoft,
                            onClick = { showCurrencyDialog = true }
                        )

                        // Theme Mode Switcher
                        SettingsRowItem(
                            title = tr("Theme", "主题"),
                            trailingText = when (AppSettings.currentThemeMode) {
                                ThemeMode.SYSTEM -> tr("Follow System", "跟随系统")
                                ThemeMode.LIGHT -> tr("☀️ Light", "☀️ 浅色")
                                ThemeMode.DARK -> tr("🌙 Dark", "🌙 深色")
                            },
                            icon = ExpenseIcon.Settings,
                            tint = ExpensePurple,
                            background = ExpensePurpleSoft,
                            onClick = { showThemeDialog = true }
                        )

                        // Language Switcher
                        SettingsRowItem(
                            title = tr("Language", "语言"),
                            trailingText = AppSettings.getLanguageName(context),
                            icon = ExpenseIcon.Language,
                            tint = ExpenseBlue,
                            background = ExpenseBlueSoft,
                            onClick = { showLanguageDialog = true }
                        )
                    }
                }

                // Settings Group: Security & Features
                item {
                    Text(
                        text = tr("SECURITY & TOOLS", "安全与工具"),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        letterSpacing = 1.sp
                    )
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (user.role != UserRole.ADMIN) {
                            SettingsRowItem(
                                title = tr("Wallets, records & goals", "钱包、收支与目标管理"),
                                icon = ExpenseIcon.Wallet,
                                tint = ExpenseGreen,
                                background = ExpenseGreenSoft,
                                onClick = onFinanceManagement
                            )
                        }
                        SettingsRowItem(
                            title = tr("Smart Tools", "智能工具"),
                            icon = ExpenseIcon.Sparkles,
                            tint = ExpensePurple,
                            background = ExpensePurpleSoft,
                            onClick = onSmartFeatures
                        )
                        SettingsRowItem(
                            title = tr("Change Password", "修改密码"),
                            icon = ExpenseIcon.Lock,
                            tint = ExpensePurple,
                            background = ExpensePurpleSoft,
                            onClick = {
                                oldPasswordInput = ""
                                newPasswordInput = ""
                                confirmNewPasswordInput = ""
                                passwordError = null
                                showPasswordDialog = true
                            }
                        )
                        SettingsRowItem(
                            title = tr("About App", "关于应用"),
                            icon = ExpenseIcon.Info,
                            tint = ExpenseBlue,
                            background = ExpenseBlueSoft,
                            onClick = { showAboutDialog = true }
                        )
                        SettingsRowItem(
                            title = tr("Log Out", "退出登录"),
                            icon = ExpenseIcon.Logout,
                            tint = ExpenseRed,
                            background = ExpenseRedSoft,
                            isDestructive = true,
                            onClick = onLogout
                        )
                    }
                }
            }

            // Avatar Options Dialog (Camera, Gallery, Presets, Clear)
            if (showAvatarDialog) {
                AlertDialog(
                    onDismissRequest = { showAvatarDialog = false },
                    title = { Text(tr("Profile Avatar", "个人头像"), fontWeight = FontWeight.Bold) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            AvatarOptionRow(
                                icon = Icons.Outlined.CameraAlt,
                                title = tr("Take Photo with Camera", "拍照上传"),
                                onClick = {
                                    showAvatarDialog = false
                                    cameraLauncher.launch(null)
                                }
                            )
                            AvatarOptionRow(
                                icon = Icons.Outlined.Image,
                                title = tr("Choose from Gallery", "从相册选择"),
                                onClick = {
                                    showAvatarDialog = false
                                    galleryLauncher.launch(arrayOf("image/*"))
                                }
                            )
                            AvatarOptionRow(
                                icon = Icons.Outlined.EmojiEmotions,
                                title = tr("Select Character Preset", "选择预设卡通头像"),
                                onClick = {
                                    showAvatarDialog = false
                                    showPresetAvatarDialog = true
                                }
                            )
                            if (avatarBitmap != null || avatarPreset != null) {
                                AvatarOptionRow(
                                    icon = Icons.Outlined.Delete,
                                    title = tr("Remove Avatar", "移除头像"),
                                    tint = ExpenseRed,
                                    onClick = {
                                        AppSettings.clearUserAvatar(context, user.id)
                                        avatarBitmap = null
                                        avatarPreset = null
                                        showAvatarDialog = false
                                    }
                                )
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showAvatarDialog = false }) {
                            Text(tr("Cancel", "取消"))
                        }
                    }
                )
            }

            // Preset Avatars Picker Dialog
            if (showPresetAvatarDialog) {
                AlertDialog(
                    onDismissRequest = { showPresetAvatarDialog = false },
                    title = { Text(tr("Choose a Character", "选择卡通角色"), fontWeight = FontWeight.Bold) },
                    text = {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(4),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(AppSettings.PRESET_AVATARS) { emoji ->
                                Surface(
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clickable {
                                            AppSettings.setUserAvatarPreset(context, user.id, emoji)
                                            avatarPreset = emoji
                                            avatarBitmap = null
                                            showPresetAvatarDialog = false
                                        },
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    border = androidx.compose.foundation.BorderStroke(
                                        if (avatarPreset == emoji) 2.dp else 0.dp,
                                        ExpensePurple
                                    )
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(text = emoji, fontSize = 26.sp)
                                    }
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showPresetAvatarDialog = false }) {
                            Text(tr("Close", "关闭"))
                        }
                    }
                )
            }

            // Currency Picker Dialog
            if (showCurrencyDialog) {
                AlertDialog(
                    onDismissRequest = { showCurrencyDialog = false },
                    title = { Text(tr("Select Currency", "选择货币"), fontWeight = FontWeight.Bold) },
                    text = {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(320.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (AppSettings.exchangeRatesDate == null) {
                                Text(
                                    text = tr("Exchange rates loading or unavailable", "汇率加载中或暂不可用"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            } else {
                                Text(
                                    text = tr("Reference rates: ${AppSettings.exchangeRatesDate}", "参考汇率日期：${AppSettings.exchangeRatesDate}"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            AppSettings.SUPPORTED_CURRENCIES.forEach { curr ->
                                val isSelected = AppSettings.currentCurrency.code == curr.code
                                val rateAvailable = AppSettings.hasExchangeRate(curr.code)
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable(enabled = rateAvailable) {
                                            AppSettings.setCurrency(context, curr.code)
                                            showCurrencyDialog = false
                                        },
                                    shape = RoundedCornerShape(12.dp),
                                    color = when {
                                        isSelected -> MaterialTheme.colorScheme.primaryContainer
                                        !rateAvailable -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                        else -> Color.Transparent
                                    }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(curr.flag, fontSize = 22.sp)
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${curr.code} (${curr.symbol})",
                                                fontWeight = FontWeight.Bold,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = if (rateAvailable) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = curr.name,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (isSelected) {
                                            Icon(
                                                Icons.Outlined.Check,
                                                contentDescription = "Selected",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showCurrencyDialog = false }) {
                            Text(tr("Done", "完成"))
                        }
                    }
                )
            }

            // Theme Picker Dialog
            if (showThemeDialog) {
                AlertDialog(
                    onDismissRequest = { showThemeDialog = false },
                    title = { Text(tr("Appearance & Theme", "外观与主题"), fontWeight = FontWeight.Bold) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ThemeOptionRow(
                                title = tr("☀️ Light Mode", "☀️ 浅色模式"),
                                subtitle = tr("Clean, crisp light background", "清爽明亮界面"),
                                selected = AppSettings.currentThemeMode == ThemeMode.LIGHT,
                                onClick = {
                                    AppSettings.setThemeMode(context, ThemeMode.LIGHT)
                                    showThemeDialog = false
                                }
                            )
                            ThemeOptionRow(
                                title = tr("🌙 Dark Mode", "🌙 深色模式"),
                                subtitle = tr("Deep slate obsidian background, easy on the eyes", "护眼暗色界面"),
                                selected = AppSettings.currentThemeMode == ThemeMode.DARK,
                                onClick = {
                                    AppSettings.setThemeMode(context, ThemeMode.DARK)
                                    showThemeDialog = false
                                }
                            )
                            ThemeOptionRow(
                                title = tr("⚙️ Follow System", "⚙️ 跟随系统"),
                                subtitle = tr("Matches your Android device system setting", "自动匹配系统样式"),
                                selected = AppSettings.currentThemeMode == ThemeMode.SYSTEM,
                                onClick = {
                                    AppSettings.setThemeMode(context, ThemeMode.SYSTEM)
                                    showThemeDialog = false
                                }
                            )
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showThemeDialog = false }) {
                            Text(tr("Done", "完成"))
                        }
                    }
                )
            }

            // Language Picker Dialog
            if (showLanguageDialog) {
                AlertDialog(
                    onDismissRequest = { showLanguageDialog = false },
                    title = { Text(tr("Select Language", "选择语言"), fontWeight = FontWeight.Bold) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            AppSettings.SUPPORTED_LANGUAGES.forEach { lang ->
                                val isSelected = AppSettings.currentLanguage == lang.code
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            AppSettings.setLanguage(context, lang.code)
                                            showLanguageDialog = false
                                        },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = lang.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(modifier = Modifier.weight(1f))
                                        if (isSelected) {
                                            Icon(
                                                Icons.Outlined.Check,
                                                contentDescription = "Selected",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showLanguageDialog = false }) {
                            Text(tr("Done", "完成"))
                        }
                    }
                )
            }

            if (showRenameDialog) {
                AlertDialog(
                    onDismissRequest = { if (!isSavingName) showRenameDialog = false },
                    title = { Text(tr("Edit name", "修改姓名"), fontWeight = FontWeight.Bold) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = renameName,
                                onValueChange = {
                                    renameName = it
                                    renameError = null
                                },
                                label = { Text(tr("Full Name", "姓名")) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            )
                            renameError?.let { message ->
                                Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    },
                    confirmButton = {
                        Button(
                            enabled = !isSavingName,
                            onClick = {
                                val updatedName = renameName.trim()
                                if (updatedName.isBlank()) {
                                    renameError = tr("Name cannot be empty.", "姓名不能为空。")
                                } else {
                                    isSavingName = true
                                    scope.launch {
                                        try {
                                            val saved = withContext(Dispatchers.IO) {
                                                repo.updateUserProfile(user.id, updatedName)
                                            }
                                            if (!saved) throw IllegalStateException("Profile update did not take effect")
                                            onUserUpdated(user.copy(name = updatedName))
                                            showRenameDialog = false
                                        } catch (_: Exception) {
                                            renameError = tr("Could not update your name. Check your connection and try again.", "无法更新姓名，请检查网络后重试。")
                                        } finally {
                                            isSavingName = false
                                        }
                                    }
                                }
                            }
                        ) {
                            Text(if (isSavingName) tr("Saving…", "保存中…") else tr("Save", "保存"))
                        }
                    },
                    dismissButton = {
                        TextButton(
                            enabled = !isSavingName,
                            onClick = { showRenameDialog = false }
                        ) { Text(tr("Cancel", "取消")) }
                    }
                )
            }

            // Change Password Dialog (With Strength Check and DB Update!)
            if (showPasswordDialog) {
                val newPasswordCheck = remember(newPasswordInput) { evaluatePassword(newPasswordInput) }
                AlertDialog(
                    onDismissRequest = { showPasswordDialog = false },
                    title = { Text(tr("Change Password", "修改密码"), fontWeight = FontWeight.Bold) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = oldPasswordInput,
                                onValueChange = {
                                    oldPasswordInput = it
                                    passwordError = null
                                },
                                label = { Text(tr("Current Password", "当前密码")) },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            )
                            OutlinedTextField(
                                value = newPasswordInput,
                                onValueChange = {
                                    newPasswordInput = it
                                    passwordError = null
                                },
                                label = { Text(tr("New Password", "新密码")) },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            )
                            if (newPasswordInput.isNotEmpty()) {
                                Text(
                                    text = "${tr("Strength:", "密码强度:")} ${newPasswordCheck.level.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = newPasswordCheck.level.color
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                listOf(
                                    tr("At least 8 characters", "至少 8 个字符") to newPasswordCheck.hasMinLength,
                                    tr("At least 1 uppercase letter (A-Z)", "至少 1 个大写字母 (A-Z)") to newPasswordCheck.hasUppercase,
                                    tr("At least 1 number (0-9)", "至少 1 个数字 (0-9)") to newPasswordCheck.hasDigit,
                                    tr("At least 1 special character (!@#$%^&*)", "至少 1 个特殊字符 (!@#$%^&*)") to newPasswordCheck.hasSpecial
                                ).forEach { (requirement, met) ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(14.dp)
                                                .background(
                                                    if (met) ExpenseGreen else MaterialTheme.colorScheme.outlineVariant,
                                                    CircleShape
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (met) {
                                                Text("✓", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                        Text(requirement, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = confirmNewPasswordInput,
                                onValueChange = {
                                    confirmNewPasswordInput = it
                                    passwordError = null
                                },
                                label = { Text(tr("Confirm New Password", "确认新密码")) },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            )

                            if (passwordError != null) {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(8.dp),
                                    color = ExpenseRedSoft
                                ) {
                                    Text(
                                        text = passwordError.orEmpty(),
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
                                if (newPasswordCheck.level != PasswordStrengthLevel.STRONG) {
                                    passwordError = tr("New password must be at least 8 characters and include uppercase, number, and special character!", "新密码必须至少8位，且包含大写字母、数字和特殊字符！")
                                    return@Button
                                }
                                if (newPasswordInput != confirmNewPasswordInput) {
                                    passwordError = tr("Confirm password does not match new password!", "两次输入的密码不一致！")
                                    return@Button
                                }
                                if (oldPasswordInput.isBlank()) {
                                    passwordError = tr("Enter your current password.", "请输入当前密码。")
                                    return@Button
                                }
                                if (newPasswordInput == oldPasswordInput) {
                                    passwordError = tr(
                                        "New password must be different from your current password.",
                                        "新密码不能与当前密码相同，请输入另一个密码。"
                                    )
                                    return@Button
                                }
                                scope.launch {
                                    try {
                                        withContext(Dispatchers.IO) {
                                            repo.updateUserPassword(user.id, oldPasswordInput, newPasswordInput)
                                        }
                                        passwordSuccess = tr("Password updated successfully.", "密码已成功修改！")
                                        showPasswordDialog = false
                                    } catch (_: Exception) {
                                        passwordError = tr("Current password is incorrect or the update failed.", "当前密码错误或修改失败。")
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ExpensePurple)
                        ) {
                            Text(tr("Update", "更新"))
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showPasswordDialog = false }) {
                            Text(tr("Cancel", "取消"))
                        }
                    }
                )
            }

            // About App Dialog
            if (showAboutDialog) {
                AlertDialog(
                    onDismissRequest = { showAboutDialog = false },
                    title = { Text(tr("About SmartExpense", "关于 SmartExpense"), fontWeight = FontWeight.Bold) },
                    text = {
                        Text(tr(
                            "SmartExpense v2.0\nTrack. Split. Save. Together.\n\n• Real camera receipt scanning\n• Dynamic multi-currency engine\n• Dark / Light mode customization\n• Shared Supabase database & secure sign-in",
                            "SmartExpense v2.0\n记录、分摊、理财，共同成长。\n\n• 支持相机扫描小票\n• 动态多货币引擎\n• 深色 / 浅色主题切换\n• Supabase 云端共享数据与账号安全"
                        ))
                    },
                    confirmButton = {
                        Button(onClick = { showAboutDialog = false }, colors = ButtonDefaults.buttonColors(containerColor = ExpensePurple)) {
                            Text(tr("OK", "确定"))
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
                    selectedIndex = navItems.lastIndex,
                    onItemClick = onBottomNavItem,
                    onCenterClick = onScan,
                    centerLabel = "Scan"
                )
            }
        }
    }
}

@Composable
private fun AvatarOptionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = Color.Transparent
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(14.dp))
            Text(text = title, style = MaterialTheme.typography.bodyMedium, color = tint, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun ThemeOptionRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(
                selected = selected,
                onClick = onClick,
                colors = RadioButtonDefaults.colors(selectedColor = MaterialTheme.colorScheme.primary)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(text = title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun SettingsRowItem(
    title: String,
    icon: ExpenseIcon,
    tint: Color,
    background: Color,
    trailingText: String? = null,
    isDestructive: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(RoundedCornerShape(18.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconBadge(icon = icon, background = background, tint = tint, size = 40.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (isDestructive) ExpenseRed else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (trailingText != null) {
                Text(
                    text = trailingText,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    textAlign = TextAlign.End,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.width(8.dp))
            }

            ExpenseIcon(
                icon = ExpenseIcon.ChevronRight,
                modifier = Modifier.size(20.dp),
                tint = if (isDestructive) ExpenseRed else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
