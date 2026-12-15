package com.example.myexpenseapp.ui.screens

import com.example.myexpenseapp.ui.components.mooOnBackground

import com.example.myexpenseapp.ui.components.rememberAppFeedback
import com.example.myexpenseapp.ui.components.rememberFeedbackMessage
import com.example.myexpenseapp.ui.components.FeedbackTone

import com.example.myexpenseapp.data.preferences.tr
import android.graphics.Bitmap
import android.net.Uri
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
import androidx.compose.material.icons.outlined.QrCode
import androidx.compose.ui.platform.testTag
import androidx.compose.material.icons.outlined.EmojiEmotions
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import com.example.myexpenseapp.ui.components.AppAlertDialog as AlertDialog
import com.example.myexpenseapp.ui.components.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import com.example.myexpenseapp.ui.components.IconButton
import androidx.compose.material3.MaterialTheme
import com.example.myexpenseapp.ui.components.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.example.myexpenseapp.ui.components.TextButton
import androidx.compose.runtime.Composable
import com.example.myexpenseapp.ui.components.RemoteContent
import com.example.myexpenseapp.ui.components.RemoteCardSkeleton
import com.example.myexpenseapp.ui.components.LocalMediaContentState
import com.example.myexpenseapp.ui.components.RemoteLoadEffect
import com.example.myexpenseapp.ui.components.rememberRemoteContentState
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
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
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myexpenseapp.data.entity.AppUser
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.preferences.ThemeMode
import com.example.myexpenseapp.data.repository.ExpenseRepository
import com.example.myexpenseapp.ui.theme.ExpenseBlue
import com.example.myexpenseapp.ui.theme.ExpenseBlueSoft
import com.example.myexpenseapp.ui.theme.ExpenseGreen
import com.example.myexpenseapp.ui.theme.ExpenseGreenSoft
import com.example.myexpenseapp.ui.theme.ExpensePurple
import com.example.myexpenseapp.ui.theme.ExpensePurpleSoft
import com.example.myexpenseapp.ui.theme.ExpenseRed
import com.example.myexpenseapp.ui.theme.ExpenseRedSoft
import com.example.myexpenseapp.ui.theme.ExpenseTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Show profile details and account settings. */
@Composable
fun ProfileScreen(
    user: AppUser,
    onBack: () -> Unit = {},
    onBottomNavItem: (Int) -> Unit = {},
    onScan: () -> Unit = {},
    onScanQr: () -> Unit = {},
    onReceiptCodeScan: (() -> Unit)? = null,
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
    val appFeedback = rememberAppFeedback()

        var monthlySpending by remember(user.id) { mutableStateOf(0.0) }
        var totalMoney by remember(user.id) { mutableStateOf(0.0) }
        var showTotalMoney by remember(user.id) { mutableStateOf(true) }
        var hideMoney by remember(user.id) { mutableStateOf(false) }
        var showPasswordDialog by remember { mutableStateOf(false) }
        var showDeleteAccount by remember {mutableStateOf(false)}
        if(showDeleteAccount)DeleteAccountDialog(user,onDismiss={showDeleteAccount=false},
            onDeleted={showDeleteAccount=false;onLogout()},onDelete={email->
                com.example.myexpenseapp.data.remote.AccountDeletionRepository.delete(context,user,email)
            })
        var showCurrencyDialog by remember { mutableStateOf(false) }
        var showThemeDialog by remember { mutableStateOf(false) }
        var showLanguageDialog by remember { mutableStateOf(false) }
        var showAvatarDialog by remember { mutableStateOf(false) }
        var showPresetAvatarDialog by remember { mutableStateOf(false) }
        var showRenameDialog by remember { mutableStateOf(false) }
        var showMyQrDialog by remember { mutableStateOf(false) }
        if (showMyQrDialog) MyFriendQrDialog(user, onClose = { showMyQrDialog = false })
        var renameName by remember(user.id) { mutableStateOf(user.name) }
        var renameError by rememberFeedbackMessage(FeedbackTone.ERROR)
        var isSavingName by remember { mutableStateOf(false) }

        var oldPasswordInput by remember { mutableStateOf("") }
        var newPasswordInput by remember { mutableStateOf("") }
        var confirmNewPasswordInput by remember { mutableStateOf("") }
        var passwordError by rememberFeedbackMessage(FeedbackTone.ERROR)
        var passwordSuccess by rememberFeedbackMessage(FeedbackTone.SUCCESS)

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

        var avatarError by rememberFeedbackMessage(FeedbackTone.ERROR)
        var isSavingAvatar by remember { mutableStateOf(false) }
        fun updateAvatar(action: suspend () -> Unit) {
            if (isSavingAvatar) return
            AppSettings.mediaSyncError = null
            isSavingAvatar = true
            showAvatarDialog = false
            showPresetAvatarDialog = false
            scope.launch {
                avatarError = null
                try {
                    action()
                    appFeedback.success(tr("Profile photo updated", "头像已更新"))
                    showAvatarDialog = false
                    showPresetAvatarDialog = false
                } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
                catch (_: Exception) {
                    avatarError = tr("Could not sync your photo. Check your connection and try again.", "头像未能同步，请检查网络后重试。")
                } finally { isSavingAvatar = false }
            }
        }

        // Camera Launcher for Profile Photo
        val cameraLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.TakePicturePreview()
        ) { bitmap: Bitmap? ->
            if (bitmap != null) updateAvatar {
                AppSettings.saveUserAvatarBitmap(context, user.id, bitmap)
                avatarBitmap = bitmap
                avatarPreset = null
            }
        }

        // Gallery Picker Launcher for Profile Photo
        val galleryLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument()
        ) { uri: Uri? ->
            if (uri != null) {
                updateAvatar {
                    runCatching { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                    AppSettings.saveUserAvatarMedia(context, user.id, uri, context.contentResolver.getType(uri))
                    avatarBitmap = AppSettings.loadBitmap(AppSettings.getUserAvatarPath(context, user.id))
                    avatarPreset = null
                }
            }
        }

        val loadState = rememberRemoteContentState(user.id)
        val mediaState = LocalMediaContentState.current
        RemoteLoadEffect(loadState) {
            loadState.load(
                fetch = {
                    withContext(Dispatchers.IO) {
                        coroutineScope {
                            val spending = async { repo.getTotalExpense(user.id, 0L, System.currentTimeMillis()) }
                            val balance = async { repo.getWalletsByUser(user.id).sumOf { it.balance }.coerceAtLeast(0.0) }
                            spending.await() to balance.await()
                        }
                    }
                },
                publish = { (spending, balance) -> monthlySpending = spending; totalMoney = balance }
            )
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
                .mooOnBackground()
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
                contentPadding = PaddingValues(start = 20.dp, top = 16.dp, end = 20.dp, bottom = 110.dp),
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
                            text = tr("Account & Settings", "账户与设置"),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 12.dp)
                        )
                    }
                }

                // Interactive User Profile Card (Changeable Avatar + Name + Email)
                item {
                    RemoteContent(mediaState ?: loadState, compact = true, loading = { RemoteCardSkeleton(156.dp, avatar = true) }) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(20.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            com.example.myexpenseapp.ui.components.MooOnAvatarFrame(onClick={showAvatarDialog=true}) {
                                when {
                                    avatarMediaMime == "image/gif" && avatarMediaPath != null -> {
                                        WalletCardMedia(avatarMediaPath, avatarMediaMime, Modifier.fillMaxSize().clip(CircleShape))
                                    }
                                    avatarBitmap != null -> {
                                        Image(
                                            bitmap = avatarBitmap!!.asImageBitmap(),
                                            contentDescription = tr("Avatar","头像"),
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(CircleShape),
                                            contentScale = ContentScale.Crop
                                        )
                                    }
                                    avatarPreset != null -> {
                                        com.example.myexpenseapp.ui.components.MooOnAvatarPreset(avatarPreset!!)
                                    }
                                    else -> {
                                        Text(
                                            text = user.name.take(1).uppercase().ifBlank { "U" },
                                            style = MaterialTheme.typography.headlineMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.width(16.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(user.name.ifBlank { "User" }, style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.height(3.dp))
                                Text(user.email, style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.height(6.dp))
                                Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                                    Text(tr("✓ Verified Member", "✓ 验证会员"), style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.tertiary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                                }
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                IconButton(onClick = {
                                    renameName = user.name; renameError = null; showRenameDialog = true
                                }, modifier = Modifier.size(40.dp)) {
                                    Icon(Icons.Outlined.Edit, tr("Edit name", "修改姓名"), Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.primary)
                                }
                                IconButton(onClick = { showMyQrDialog = true },
                                    modifier = Modifier.size(40.dp).testTag("profile-my-qr")) {
                                    Icon(Icons.Outlined.QrCode, tr("My QR", "我的二维码"), Modifier.size(20.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }

                }

                

                // Monthly Summary Card (Uses Selected Currency!)
                item {
                    RemoteContent(loadState, compact = true, loading = { RemoteCardSkeleton(profileSummaryHeight()) }) {
                    ProfileMoneySummary(totalMoney, monthlySpending, showTotalMoney, hideMoney,
                        onBalance = { showTotalMoney = it }, onVisibility = { hideMoney = !hideMoney })
                }

                }

                // Settings Group: App Preferences
                item {
                    Text(
                        text = tr("Preferences", "偏好设置"),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        letterSpacing = 0.sp
                    )
                }

                item {
                    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp)).padding(8.dp)) {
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
                            trailingText = if(AppSettings.currentThemeMode==ThemeMode.SYSTEM)tr("Follow system","跟随系统") else AppSettings.currentAppearanceStyle.label,
                            icon = ExpenseIcon.Settings,
                            tint = MaterialTheme.colorScheme.primary,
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
                        text = tr("Security & tools", "安全与工具"),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        letterSpacing = 0.sp
                    )
                }

                item {
                    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp)).padding(8.dp)) {
                        SettingsRowItem(
                            title = tr("Records, categories & goals", "收支、分类与目标管理"),
                            icon = ExpenseIcon.Receipt,
                            tint = MaterialTheme.colorScheme.tertiary,
                            background = ExpenseGreenSoft,
                            onClick = onFinanceManagement
                        )
                        SettingsRowItem(
                            title = tr("Smart Tools", "智能工具"),
                            icon = ExpenseIcon.Sparkles,
                            tint = MaterialTheme.colorScheme.primary,
                            background = ExpensePurpleSoft,
                            onClick = onSmartFeatures
                        )
                        SettingsRowItem(
                            title = tr("Change Password", "修改密码"),
                            icon = ExpenseIcon.Lock,
                            tint = MaterialTheme.colorScheme.primary,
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
                            title = tr("Delete Account","删除账号"),
                            icon=ExpenseIcon.Delete,tint=ExpenseRed,background=ExpenseRedSoft,isDestructive=true,
                            onClick={showDeleteAccount=true}
                        )
                        SettingsRowItem(
                            title = tr("Log Out", "退出登录"),
                            icon = ExpenseIcon.Logout,
                            tint = MaterialTheme.colorScheme.error,
                            background = ExpenseRedSoft,
                            isDestructive = true,
                            onClick = onLogout
                        )
                    }
                }
            }

            if (isSavingAvatar) {
                AlertDialog(
                    onDismissRequest = {},
                    title = { Text(tr("Saving photo…", "正在保存头像…")) },
                    text = {Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        com.example.myexpenseapp.ui.components.MooOnLoadingAnimation(Modifier.fillMaxWidth(.8f))
                        Text(tr("Uploading and syncing your photo.", "正在上传并同步头像。"))
                    }},
                    confirmButton = null,
                    properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth=false,dismissOnBackPress=false,dismissOnClickOutside=false)
                )
            }
            

            // Avatar Options Dialog (Camera, Gallery, Presets, Clear)
            if (showAvatarDialog) {
                AlertDialog(
                    onDismissRequest = { showAvatarDialog = false },
                    title = { Text(tr("Profile Avatar", "个人头像"), fontWeight = FontWeight.Medium) },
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
                            if (avatarMediaPath != null || avatarBitmap != null || avatarPreset != null) {
                                AvatarOptionRow(
                                    icon = Icons.Outlined.Delete,
                                    title = tr("Remove Avatar", "移除头像"),
                                    tint = MaterialTheme.colorScheme.error,
                                    onClick = {
                                        updateAvatar {
                                            AppSettings.clearUserAvatar(context, user.id)
                                            avatarBitmap = null
                                            avatarPreset = null
                                        }
                                    }
                                )
                            }
                        }
                    },
                    confirmButton = {
                        com.example.myexpenseapp.ui.components.Button(onClick = { showAvatarDialog = false }) {
                            Text(tr("Cancel", "取消"))
                        }
                    }
                )
            }

            // Preset Avatars Picker Dialog
            if (showPresetAvatarDialog) {
                AlertDialog(
                    onDismissRequest = { showPresetAvatarDialog = false },
                    title = { Text(tr("Choose a Character", "选择卡通角色"), fontWeight = FontWeight.Medium) },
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
                                            updateAvatar {
                                                AppSettings.setUserAvatarPreset(context, user.id, emoji)
                                                avatarPreset = emoji
                                                avatarBitmap = null
                                            }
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
                        com.example.myexpenseapp.ui.components.Button(onClick = { showPresetAvatarDialog = false }) {
                            Text(tr("Close", "关闭"))
                        }
                    }
                )
            }

            if (showCurrencyDialog) MooOnCurrencyDialog(
                onDismiss={showCurrencyDialog=false},
                onSelected={currency->AppSettings.setCurrency(context,currency.code);showCurrencyDialog=false}
            )

            if (showThemeDialog) MooOnAppearanceDialog {showThemeDialog=false}

            // Language Picker Dialog
            if (showLanguageDialog) {
                AlertDialog(
                    onDismissRequest = { showLanguageDialog = false },
                    title = { Text(tr("Select Language", "选择语言"), fontWeight = FontWeight.Medium) },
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
                                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = com.example.myexpenseapp.data.entity.languageOptionName(lang.code,AppSettings.currentLanguage),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(modifier = Modifier.weight(1f))
                                        if (isSelected) {
                                            Icon(
                                                Icons.Outlined.Check,
                                                contentDescription = tr("Selected","已选择"),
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
                        com.example.myexpenseapp.ui.components.Button(onClick = { showLanguageDialog = false }) {
                            Text(tr("Done", "完成"))
                        }
                    }
                )
            }

            if (showRenameDialog) {
                AlertDialog(
                    onDismissRequest = { if (!isSavingName) showRenameDialog = false },
                    title = { Text(tr("Edit name", "修改姓名"), fontWeight = FontWeight.Medium) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                                            appFeedback.success(tr("Name saved", "姓名已保存"))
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
                        com.example.myexpenseapp.ui.components.OutlinedButton(
                            enabled = !isSavingName,
                            onClick = { showRenameDialog = false }
                        ) { Text(tr("Cancel", "取消")) }
                    }
                )
            }

            // Change Password Dialog (With Strength Check and DB Update!)
            if (showPasswordDialog) {
                val newPasswordCheck = remember(newPasswordInput) { evaluatePassword(newPasswordInput) }
                var currentPasswordVisible by remember { mutableStateOf(false) }
                var newPasswordVisible by remember { mutableStateOf(false) }
                var confirmPasswordVisible by remember { mutableStateOf(false) }
                AlertDialog(
                    onDismissRequest = { showPasswordDialog = false },
                    title = {
                        Text(
                            tr("Change Password", "修改密码"),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Medium
                        )
                    },
                    text = {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 440.dp)
                                ,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedTextField(
                                value = oldPasswordInput,
                                onValueChange = {
                                    oldPasswordInput = it
                                    passwordError = null
                                },
                                label = { Text(tr("Current Password", "当前密码")) },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge,
                                visualTransformation = if (currentPasswordVisible) {
                                    VisualTransformation.None
                                } else {
                                    PasswordVisualTransformation()
                                },
                                trailingIcon = {
                                    IconButton(onClick = { currentPasswordVisible = !currentPasswordVisible }) {
                                        Icon(
                                            imageVector = if (currentPasswordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                            contentDescription = tr("Toggle current password visibility", "切换当前密码可见性")
                                        )
                                    }
                                },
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
                                textStyle = MaterialTheme.typography.bodyLarge,
                                visualTransformation = if (newPasswordVisible) {
                                    VisualTransformation.None
                                } else {
                                    PasswordVisualTransformation()
                                },
                                trailingIcon = {
                                    IconButton(onClick = { newPasswordVisible = !newPasswordVisible }) {
                                        Icon(
                                            imageVector = if (newPasswordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                            contentDescription = tr("Toggle new password visibility", "切换新密码可见性")
                                        )
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            )
                            if (newPasswordInput.isNotEmpty()) {
                                Text(
                                    text = "${tr("Strength:", "密码强度:")} ${tr(newPasswordCheck.level.label, when (newPasswordCheck.level) {
                                        PasswordStrengthLevel.EMPTY -> ""
                                        PasswordStrengthLevel.LOW -> "较弱"
                                        PasswordStrengthLevel.MEDIUM -> "中等"
                                        PasswordStrengthLevel.STRONG -> "强"
                                    })}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                    color = when (newPasswordCheck.level) {
                                        PasswordStrengthLevel.LOW -> MaterialTheme.colorScheme.error
                                        PasswordStrengthLevel.EMPTY, PasswordStrengthLevel.MEDIUM -> MaterialTheme.colorScheme.onSurfaceVariant
                                        PasswordStrengthLevel.STRONG -> MaterialTheme.colorScheme.tertiary
                                    }
                                )
                            }
                            PasswordRequirements(newPasswordCheck)
                            OutlinedTextField(
                                value = confirmNewPasswordInput,
                                onValueChange = {
                                    confirmNewPasswordInput = it
                                    passwordError = null
                                },
                                label = { Text(tr("Confirm New Password", "确认新密码")) },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge,
                                visualTransformation = if (confirmPasswordVisible) {
                                    VisualTransformation.None
                                } else {
                                    PasswordVisualTransformation()
                                },
                                trailingIcon = {
                                    IconButton(onClick = { confirmPasswordVisible = !confirmPasswordVisible }) {
                                        Icon(
                                            imageVector = if (confirmPasswordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                            contentDescription = tr("Toggle confirmation password visibility", "切换确认密码可见性")
                                        )
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            )

                            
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
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Text(tr("Update", "更新"))
                        }
                    },
                    dismissButton = {
                        com.example.myexpenseapp.ui.components.OutlinedButton(onClick = { showPasswordDialog = false }) {
                            Text(tr("Cancel", "取消"))
                        }
                    }
                )
            }

            // About App Dialog
            if (showAboutDialog) {
                AlertDialog(
                    onDismissRequest = { showAboutDialog = false },
                    title = { Text(tr("About Moo On", "关于 Moo On"), fontWeight = FontWeight.Medium) },
                    text = {
                        Text(tr(
                            "Moo On v2.0\nTrack. Split. Save. Together.\n\n• Real camera receipt scanning\n• Dynamic multi-currency engine\n• Dark / Light mode customization\n• Shared Supabase database & secure sign-in",
                            "Moo On v2.0\n记录、分摊、理财，共同成长。\n\n• 支持相机扫描小票\n• 动态多货币引擎\n• 深色 / 浅色主题切换\n• Supabase 云端共享数据与账号安全"
                        ))
                    },
                    confirmButton = {
                        Button(onClick = { showAboutDialog = false }, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)) {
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
                    onQrScanClick = onScanQr,
                    onReceiptCodeScanClick = onReceiptCodeScan,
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
        color = MaterialTheme.colorScheme.surface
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
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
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
            Column(Modifier.weight(1f)) {
                Text(text = title, fontWeight = FontWeight.Medium, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Show one selectable account setting. */
@Composable
internal fun SettingsRowItem(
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
            .clip(RoundedCornerShape(0.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(0.dp),
        color = MaterialTheme.colorScheme.surface,
        border = null
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconBadge(icon = icon,
                background = if(isDestructive)MaterialTheme.colorScheme.errorContainer else background,
                tint = if(isDestructive)MaterialTheme.colorScheme.onErrorContainer else tint,
                size = 40.dp,iconSize = 22.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (trailingText != null) {
                Text(
                    text = trailingText,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    textAlign = TextAlign.End,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.width(8.dp))
            }

            ExpenseIcon(
                icon = ExpenseIcon.ChevronRight,
                modifier = Modifier.size(20.dp),
                tint = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
