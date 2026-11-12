package com.example.myexpenseapp.ui.screens

import com.example.myexpenseapp.data.preferences.tr
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.ui.platform.LocalContext
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myexpenseapp.data.entity.AppUser
import com.example.myexpenseapp.data.remote.SupabaseAuthRepository
import com.example.myexpenseapp.ui.theme.ExpensePurple
import com.example.myexpenseapp.ui.theme.ExpensePurpleDark
import com.example.myexpenseapp.ui.theme.ExpenseRed
import com.example.myexpenseapp.ui.theme.ExpenseRedSoft
import com.example.myexpenseapp.ui.theme.ExpenseTheme
import kotlinx.coroutines.launch

enum class PasswordStrengthLevel(val label: String, val score: Int, val color: Color) {
    EMPTY("", 0, Color.Transparent),
    LOW("Weak password", 1, Color(0xFFE53935)),
    MEDIUM("Medium password", 2, Color(0xFFFB8C00)),
    STRONG("Strong password", 3, Color(0xFF2E7D32))
}

data class PasswordCheck(
    val hasMinLength: Boolean,
    val hasUppercase: Boolean,
    val hasDigit: Boolean,
    val hasSpecial: Boolean
) {
    val level: PasswordStrengthLevel
        get() {
            val passedCount = listOf(hasMinLength, hasUppercase, hasDigit, hasSpecial).count { it }
            return when {
                passedCount == 0 -> PasswordStrengthLevel.EMPTY
                passedCount in 1..2 || !hasMinLength -> PasswordStrengthLevel.LOW
                passedCount == 3 -> PasswordStrengthLevel.MEDIUM
                else -> PasswordStrengthLevel.STRONG
            }
        }
}

fun evaluatePassword(password: String): PasswordCheck {
    if (password.isEmpty()) {
        return PasswordCheck(hasMinLength = false, hasUppercase = false, hasDigit = false, hasSpecial = false)
    }
    val hasMinLength = password.length >= 8
    val hasUppercase = password.any { it.isUpperCase() }
    val hasDigit = password.any { it.isDigit() }
    val hasSpecial = password.any { !it.isLetterOrDigit() }
    return PasswordCheck(hasMinLength, hasUppercase, hasDigit, hasSpecial)
}
private fun hasInternetConnection(context: Context): Boolean {
    val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val network = connectivityManager.activeNetwork ?: return false
    val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
    return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
}

private fun safeBackendError(exception: Throwable): String {
    val rawMessage = generateSequence(exception) { it.cause }
        .mapNotNull { it.message }
        .joinToString(" ")
    return rawMessage
        .replace(Regex("(?is)\\s*(URL|Headers|HTTP Method|Accept|X-Client-Info):.*$"), "")
        .replace(Regex("(?i)Bearer\\s+[^\\s,}]+"), "Bearer [redacted]")
        .replace(Regex("(?i)sb_(publishable|secret)_[A-Za-z0-9_-]+"), "[redacted key]")
        .replace(Regex("eyJ[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+"), "[redacted token]")
        .replace(Regex("\\s+"), " ")
        .trim()
        .take(220)
}

@Composable
fun LoginScreen(
    onLogin: (AppUser) -> Unit,
    modifier: Modifier = Modifier
) {
    ExpenseTheme {
        val scope = rememberCoroutineScope()
        val context = LocalContext.current

        var isLoginMode by remember { mutableStateOf(true) }
        var adminSetupAvailable by remember { mutableStateOf(false) }
        var adminSetupMode by remember { mutableStateOf(false) }
        var email by remember { mutableStateOf("") }
        var password by remember { mutableStateOf("") }
        var confirmPassword by remember { mutableStateOf("") }
        var name by remember { mutableStateOf("") }
        var showPassword by remember { mutableStateOf(false) }
        var showConfirmPassword by remember { mutableStateOf(false) }
        var error by remember { mutableStateOf<String?>(null) }
        var isLoading by remember { mutableStateOf(false) }

        val passwordCheck = remember(password) { evaluatePassword(password) }

        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .statusBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(16.dp))

                // Brand Emblem Header
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .background(
                            brush = Brush.linearGradient(
                                colors = listOf(ExpensePurple, ExpensePurpleDark)
                            ),
                            shape = RoundedCornerShape(22.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    ExpenseIcon(
                        icon = ExpenseIcon.Wallet,
                        modifier = Modifier.size(36.dp),
                        tint = Color.White
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "SmartExpense",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onBackground
                )

                Text(
                    text = if (isLoginMode) tr("Welcome back to your financial space", "欢迎回到您的财务空间") else tr("Track, split and grow your savings", "记录、分摊并积累您的储蓄"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(28.dp))

                // Mode Selector Tab (Sign In vs Sign Up)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(
                        modifier = Modifier.padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        TabButton(
                            text = tr("Sign In", "登录"),
                            selected = isLoginMode,
                            onClick = {
                                isLoginMode = true
                                adminSetupMode = false
                                error = null
                            },
                            modifier = Modifier.weight(1f)
                        )
                        TabButton(
                            text = tr("Sign Up", "注册"),
                            selected = !isLoginMode,
                            onClick = {
                                isLoginMode = false
                                adminSetupMode = false
                                error = null
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (isLoginMode && adminSetupAvailable) {
                    TextButton(
                        onClick = {
                            isLoginMode = false
                            adminSetupMode = true
                            error = null
                        }
                    ) {
                        Text(tr("Set up the first admin account on this device", "在此设备创建第一个管理员账号"))
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Main Form Card
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 3.dp,
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (adminSetupMode) {
                            Text(
                                tr("Create this device's first admin account. It will be saved on this device.", "创建此设备上的第一个管理员账号。账号会保存在此设备中。"),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (error != null) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                color = ExpenseRedSoft
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ExpenseIcon(ExpenseIcon.Info, modifier = Modifier.size(18.dp), tint = ExpenseRed)
                                    Text(
                                        text = error.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }

                        // Full Name for Sign Up
                        if (!isLoginMode) {
                            Column {
                                Text(
                                    text = tr("Full Name", "姓名"),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                OutlinedTextField(
                                    value = name,
                                    onValueChange = { name = it; error = null },
                                    modifier = Modifier.fillMaxWidth(),
                                    placeholder = { Text(tr("e.g. Alex Tan", "例如：张三"), maxLines = 1) },
                                    leadingIcon = { ExpenseIcon(ExpenseIcon.Profile, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                                    )
                                )
                            }
                        }

                        // Email
                        Column {
                            Text(
                                text = tr("Email Address", "电子邮箱"),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedTextField(
                                value = email,
                                onValueChange = { email = it; error = null },
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = { Text(tr("Email address", "电子邮箱"), maxLines = 1) },
                                leadingIcon = { ExpenseIcon(ExpenseIcon.Email, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Email,
                                    imeAction = ImeAction.Next
                                ),
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                                )
                            )
                        }

                        // Password
                        Column {
                            Text(
                                text = tr("Password", "密码"),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedTextField(
                                value = password,
                                onValueChange = { password = it; error = null },
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = { Text(tr("Enter password", "输入密码"), maxLines = 1) },
                                leadingIcon = { ExpenseIcon(ExpenseIcon.Lock, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary) },
                                trailingIcon = {
                                    IconButton(onClick = { showPassword = !showPassword }) {
                                        ExpenseIcon(
                                            icon = if (showPassword) ExpenseIcon.VisibilityOff else ExpenseIcon.Visibility,
                                            modifier = Modifier.size(20.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                },
                                singleLine = true,
                                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = if (isLoginMode) ImeAction.Done else ImeAction.Next
                                ),
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                                )
                            )

                            // Password Strength Bar & Indicators (only enforced during sign-up)
                            if (!isLoginMode && password.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                PasswordStrengthIndicator(passwordCheck = passwordCheck)
                            }
                        }

                        // Confirm Password (in Sign Up mode)
                        if (!isLoginMode) {
                            Column {
                                Text(
                                    text = tr("Confirm Password", "确认密码"),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                OutlinedTextField(
                                    value = confirmPassword,
                                    onValueChange = { confirmPassword = it; error = null },
                                    modifier = Modifier.fillMaxWidth(),
                                    placeholder = { Text(tr("Confirm password", "确认密码"), maxLines = 1) },
                                    leadingIcon = { ExpenseIcon(ExpenseIcon.Lock, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary) },
                                    trailingIcon = {
                                        IconButton(onClick = { showConfirmPassword = !showConfirmPassword }) {
                                            ExpenseIcon(
                                                icon = if (showConfirmPassword) ExpenseIcon.VisibilityOff else ExpenseIcon.Visibility,
                                                modifier = Modifier.size(20.dp),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    },
                                    singleLine = true,
                                    visualTransformation = if (showConfirmPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Password,
                                        imeAction = ImeAction.Done
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                                    )
                                )

                                if (confirmPassword.isNotEmpty() && confirmPassword != password) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = tr("Passwords do not match yet", "两次输入的密码不一致"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        // Submit Button
                        Button(
                            onClick = {
                                val trimmedEmail = email.trim()
                                val trimmedPassword = password
                                if (trimmedEmail.isBlank() || trimmedPassword.isBlank()) {
                                    error = tr("Please enter your email and password.", "请输入您的电子邮箱和密码。")
                                    return@Button
                                }
                                if (!isLoginMode) {
                                    if (name.trim().isBlank()) {
                                        error = tr("Please enter your full name.", "请输入您的姓名。")
                                        return@Button
                                    }
                                    if (trimmedPassword != confirmPassword) {
                                        error = tr("Passwords do not match. Please verify your password.", "密码不一致，请核对后重试。")
                                        return@Button
                                    }
                                    if (passwordCheck.level != PasswordStrengthLevel.STRONG) {
                                        error = tr("Password is too weak. Please include at least 8 characters, an uppercase letter, a number, and a unique special character.", "密码强度不足。必须至少包含8个字符、一个大写字母、一个数字和一个特殊字符。")
                                        return@Button
                                    }
                                }

                                scope.launch {
                                    isLoading = true
                                    error = null
                                    try {
                                        if (!adminSetupMode && !hasInternetConnection(context)) {
                                            error = tr(
                                                "No internet connection. Connect to Wi-Fi or mobile data and try again.",
                                                "没有网络连接。请连接 Wi-Fi 或移动数据后重试。"
                                            )
                                            return@launch
                                        }
                                        if (isLoginMode) {
                                            val user = SupabaseAuthRepository.signIn(trimmedEmail, trimmedPassword)
                                            onLogin(user)
                                        } else {
                                            val newUser = SupabaseAuthRepository.signUp(
                                                email = trimmedEmail,
                                                password = trimmedPassword,
                                                name = name.trim()
                                            )
                                            if (newUser == null) {
                                                error = tr(
                                                    "Account created. Check your email to confirm it, then sign in.",
                                                    "账号已创建。请先查看邮箱并完成验证，再回来登录。"
                                                )
                                            } else {
                                                onLogin(newUser)
                                            }
                                        }
                                    } catch (exception: Exception) {
                                        val backendMessage = generateSequence<Throwable>(exception) { it.cause }
                                            .mapNotNull { it.message }
                                            .joinToString(" ")
                                            .lowercase()
                                        val details = safeBackendError(exception)
                                        error = when {
                                            "unable to resolve host" in backendMessage ||
                                                "no address associated with hostname" in backendMessage ||
                                                "failed to connect" in backendMessage ||
                                                "timeout" in backendMessage ||
                                                "network is unreachable" in backendMessage ||
                                                "socketexception" in backendMessage -> tr(
                                                "Network connection failed. Connect to Wi-Fi or mobile data and try again.",
                                                "网络连接失败。请连接 Wi-Fi 或移动数据后重试。"
                                            )
                                            "over_email_send_rate_limit" in backendMessage ||
                                                "email rate limit exceeded" in backendMessage -> tr(
                                                "Supabase has temporarily limited signup emails. Wait before retrying, or configure custom SMTP in the Supabase Dashboard.",
                                                "Supabase 暂时限制了注册邮件发送。请稍后再试，或在 Supabase Dashboard 配置自定义 SMTP。"
                                            )
                                            "validation_failed" in backendMessage ||
                                                "invalid format" in backendMessage ||
                                                "unable to validate email address" in backendMessage ||
                                                "invalid email" in backendMessage -> tr(
                                                "Enter a valid email address, such as name@example.com.",
                                                "请输入有效的电子邮箱，例如 name@example.com。"
                                            )
                                            "user already registered" in backendMessage -> tr(
                                                "This email is already registered. Sign in instead.",
                                                "这个邮箱已经注册，请切换到登录。"
                                            )
                                            "invalid login credentials" in backendMessage ||
                                                "invalid_credentials" in backendMessage -> tr(
                                                "Email or password is incorrect.",
                                                "邮箱或密码不正确。"
                                            )
                                            "email not confirmed" in backendMessage ||
                                                "email_not_confirmed" in backendMessage -> tr(
                                                "Please confirm this account from the email Supabase sent, then sign in again.",
                                                "请先点击 Supabase 发来的验证邮件，再重新登录。"
                                            )
                                            "row-level security" in backendMessage ||
                                                "permission denied" in backendMessage ||
                                                "42501" in backendMessage -> tr(
                                                "Supabase blocked database access. Check that the combined setup SQL was run and its access policies are enabled.",
                                                "Supabase 拒绝了数据库访问。请确认已运行合并后的 SQL，并启用了对应访问策略。"
                                            )
                                            else -> if (details.isNotBlank()) {
                                                tr("Request failed: $details", "请求失败：$details")
                                            } else {
                                                tr(
                                                    "Request failed (${exception::class.simpleName ?: "unknown error"}). Check the network and Supabase settings.",
                                                    "请求失败（${exception::class.simpleName ?: "未知错误"}）。请检查网络和 Supabase 设置。"
                                                )
                                            }
                                        }
                                    } finally {
                                        isLoading = false
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                            enabled = !isLoading,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White
                                )
                            } else {
                                Text(
                                    text = if (isLoginMode) tr("Sign In", "登录") else tr("Create Account", "创建账号"),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun TabButton(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
        shadowElevation = if (selected) 2.dp else 0.dp
    ) {
        Box(
            modifier = Modifier.padding(vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PasswordStrengthIndicator(passwordCheck: PasswordCheck) {
    val level = passwordCheck.level
    val animatedProgress by animateFloatAsState(
        targetValue = when (level) {
            PasswordStrengthLevel.EMPTY -> 0.05f
            PasswordStrengthLevel.LOW -> 0.33f
            PasswordStrengthLevel.MEDIUM -> 0.66f
            PasswordStrengthLevel.STRONG -> 1.0f
        },
        label = "pwdProgress"
    )

    val animatedColor by animateColorAsState(
        targetValue = level.color,
        label = "pwdColor"
    )

    Column(modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
        // Continuous Progress bar (matching user reference screenshot)
        LinearProgressIndicator(
            progress = { animatedProgress },
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp)),
            color = animatedColor,
            trackColor = MaterialTheme.colorScheme.outlineVariant
        )

        Spacer(modifier = Modifier.height(6.dp))

        // Strength label
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = level.label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = animatedColor
            )
            Text(
                text = if (level == PasswordStrengthLevel.STRONG) "Security: Optimal" else "Security: Incomplete",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Requirements Checklist (Uppercase, Number, Unique/Special, 8+ characters)
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            RequirementItem(
                text = "At least 8 characters",
                met = passwordCheck.hasMinLength
            )
            RequirementItem(
                text = "At least 1 uppercase letter (A-Z)",
                met = passwordCheck.hasUppercase
            )
            RequirementItem(
                text = "At least 1 number (0-9)",
                met = passwordCheck.hasDigit
            )
            RequirementItem(
                text = "At least 1 unique special character (!@#$%^&*)",
                met = passwordCheck.hasSpecial
            )
        }
    }
}

@Composable
private fun RequirementItem(text: String, met: Boolean) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(14.dp)
                .background(
                    if (met) Color(0xFF2E7D32) else MaterialTheme.colorScheme.outlineVariant,
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (met) {
                Text("✓", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = if (met) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 11.sp
        )
    }
}
