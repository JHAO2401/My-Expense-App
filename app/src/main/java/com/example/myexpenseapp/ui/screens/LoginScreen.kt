package com.example.myexpenseapp.ui.screens

import com.example.myexpenseapp.ui.components.rememberAppFeedback
import com.example.myexpenseapp.ui.components.rememberFeedbackMessage
import com.example.myexpenseapp.ui.components.FeedbackTone

import com.example.myexpenseapp.data.preferences.tr
import com.example.myexpenseapp.data.preferences.AppSettings
import androidx.compose.material3.Checkbox
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.example.myexpenseapp.R
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Settings
import com.example.myexpenseapp.ui.components.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import com.example.myexpenseapp.ui.components.IconButton
import androidx.compose.material3.LinearProgressIndicator
import com.example.myexpenseapp.ui.components.OutlinedButton
import androidx.compose.material3.MaterialTheme
import com.example.myexpenseapp.ui.components.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import com.example.myexpenseapp.ui.components.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myexpenseapp.ui.components.AppDialog as Dialog
import com.example.myexpenseapp.ui.components.MooOnDialogFrame
import com.example.myexpenseapp.data.entity.AppUser
import com.example.myexpenseapp.data.remote.SupabaseAuthRepository
import com.example.myexpenseapp.ui.theme.ExpensePurple
import com.example.myexpenseapp.ui.theme.ExpensePurpleDark
import com.example.myexpenseapp.ui.theme.ExpenseRed
import com.example.myexpenseapp.ui.theme.ExpenseTheme
import com.example.myexpenseapp.ui.theme.MooOnCream
import com.example.myexpenseapp.ui.components.MooOnMascot
import com.example.myexpenseapp.ui.components.MooOnWordmark
import com.example.myexpenseapp.ui.components.MooOnPaw
import com.example.myexpenseapp.ui.components.mooOnBackground
import com.example.myexpenseapp.ui.components.mooOnLift
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.seconds

@Composable
private fun AuthFieldHint(text: String) {
    BasicText(
        text = text,
        style = LocalTextStyle.current.copy(color = LocalContentColor.current),
        maxLines = 1,
        softWrap = false,
        autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 16.sp)
    )
}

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


@Composable
fun LoginScreen(
    onLogin: (AppUser) -> Unit,
    modifier: Modifier = Modifier,
    startInLoginMode: Boolean = true
) {
    ExpenseTheme {
        val scope = rememberCoroutineScope()
    val appFeedback = rememberAppFeedback()
        val context = LocalContext.current

        var isLoginMode by remember { mutableStateOf(startInLoginMode) }
        var showResetPassword by remember {mutableStateOf(false)}
        var showAppearance by remember {mutableStateOf(false)}
        var email by remember { mutableStateOf("") }
        var password by remember { mutableStateOf("") }
        var confirmPassword by remember { mutableStateOf("") }
        var name by remember { mutableStateOf("") }
        var showPassword by remember { mutableStateOf(false) }
        var showConfirmPassword by remember { mutableStateOf(false) }
        var error by rememberFeedbackMessage(FeedbackTone.ERROR)
        var isLoading by remember { mutableStateOf(false) }
        var keepLoggedIn by remember { mutableStateOf(AppSettings.isKeepLoggedIn(context)) }
        var showEmailConfirmationDialog by remember { mutableStateOf(false) }
        var confirmationEmail by remember { mutableStateOf("") }
        var confirmationEmailSent by remember { mutableStateOf(false) }
        var confirmationEmailNotice by rememberFeedbackMessage(FeedbackTone.ERROR)
        var resendCooldownSeconds by remember { mutableIntStateOf(0) }
        var isResendingConfirmation by remember { mutableStateOf(false) }
        var isCompletingVerification by remember { mutableStateOf(false) }

        if(showResetPassword) {
            ResetPasswordScreen(onBack={showResetPassword=false},initialEmail=email)
            return@ExpenseTheme
        }

        val fieldShape = RoundedCornerShape(22.dp)
        val passwordCheck = remember(password) { evaluatePassword(password) }

        LaunchedEffect(showEmailConfirmationDialog, resendCooldownSeconds) {
            if (showEmailConfirmationDialog && resendCooldownSeconds > 0) {
                delay(1.seconds)
                resendCooldownSeconds = (resendCooldownSeconds - 1).coerceAtLeast(0)
            }
        }

        fun resendConfirmationEmail() {
            if (isResendingConfirmation || resendCooldownSeconds > 0) return
            isResendingConfirmation = true
            confirmationEmailNotice = null
            scope.launch {
                try {
                    SupabaseAuthRepository.resendSignupConfirmation(confirmationEmail)
                    confirmationEmailSent = true
                    appFeedback.success(tr(
                        "A new confirmation link was sent. Check your inbox and spam folder.",
                        "已重新发送确认链接，请查看收件箱和垃圾邮件文件夹。"
                    ))
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (exception: Exception) {
                    val resendError = generateSequence<Throwable>(exception) { it.cause }
                        .mapNotNull { it.message }
                        .joinToString(" ")
                        .lowercase()
                    confirmationEmailSent = false
                    confirmationEmailNotice = if (
                        "over_email_send_rate_limit" in resendError ||
                        "email rate limit exceeded" in resendError
                    ) {
                        tr(
                            "Email sending is temporarily limited. Please wait, then try again.",
                            "确认邮件发送暂时受限，请稍后再试。"
                        )
                    } else {
                        tr(
                            "We could not resend the confirmation email. Please try again later.",
                            "无法重新发送确认邮件，请稍后重试。"
                        )
                    }
                } finally {
                    isResendingConfirmation = false
                    resendCooldownSeconds = 30
                }
            }
        }

        fun completeEmailVerification() {
            if (isCompletingVerification || isResendingConfirmation) return
            isCompletingVerification = true
            confirmationEmailNotice = null
            scope.launch {
                try {
                    if (!hasInternetConnection(context)) {
                        confirmationEmailSent = false
                        confirmationEmailNotice = tr(
                            "Connect to the internet, then try again.",
                            "请连接网络后再试。"
                        )
                        return@launch
                    }
                    val user = SupabaseAuthRepository.signIn(confirmationEmail, password)
                    showEmailConfirmationDialog = false
                    appFeedback.success(tr("Signed in successfully", "登录成功"))
                    onLogin(user)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (exception: Exception) {
                    val verificationError = generateSequence<Throwable>(exception) { it.cause }
                        .mapNotNull { it.message }
                        .joinToString(" ")
                        .lowercase()
                    confirmationEmailSent = false
                    confirmationEmailNotice = when {
                        "email not confirmed" in verificationError ||
                            "email_not_confirmed" in verificationError -> tr(
                            "Open the confirmation link in your email, then try again.",
                            "请先打开邮件中的确认链接，再回来继续。"
                        )
                        "invalid login credentials" in verificationError ||
                            "invalid_credentials" in verificationError -> tr(
                            "We could not sign you in. Check your password and try again.",
                            "无法登录，请检查密码后重试。"
                        )
                        else -> tr(
                            "We could not complete verification yet. Please try again.",
                            "暂时无法完成验证，请稍后再试。"
                        )
                    }
                } finally {
                    isCompletingVerification = false
                }
            }
        }

        Box(
            modifier = modifier
                .fillMaxSize()
                .mooOnBackground()
                .testTag("auth-screen")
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

                Box(
                    Modifier.fillMaxWidth().height(128.dp).testTag("auth-logo-slot"),
                    contentAlignment=Alignment.Center
                ) {
                    MooOnMascot(Modifier.requiredSize(144.dp).testTag("moo-on-login-logo"),centered=true)
                }

                MooOnWordmark(Modifier.width(184.dp).testTag("auth-wordmark"))

                Text(
                    text = if (isLoginMode) tr("Sign in to your account", "登录你的账号") else tr("Track, split and grow your savings", "记录、分摊并积累您的储蓄"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(28.dp))

                // Mode Selector Tab (Sign In vs Sign Up)
                Surface(
                    modifier = Modifier.fillMaxWidth().mooOnLift(28f),
                    shape = RoundedCornerShape(28.dp),
                    color = Color.Transparent,
                    border = androidx.compose.foundation.BorderStroke(1.4.dp,MaterialTheme.colorScheme.outline)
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
                                error = null
                            },
                            modifier = Modifier.weight(1f)
                        )
                        TabButton(
                            text = tr("Sign Up", "注册"),
                            selected = !isLoginMode,
                            onClick = {
                                isLoginMode = false
                                error = null
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Main Form Card
                Surface(
                    modifier = Modifier.fillMaxWidth().mooOnLift(24f),
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 0.dp,
                    border = androidx.compose.foundation.BorderStroke(1.6.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        

                        // Full Name for Sign Up
                        if (!isLoginMode) {
                            Column {
                                Text(
                                    text = tr("Full name", "姓名"),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                OutlinedTextField(
                                    value = name,
                                    onValueChange = { name = it; error = null },
                                    modifier = Modifier.fillMaxWidth().clip(fieldShape),
                                    placeholder = { AuthFieldHint(tr("e.g. Alex Tan", "例如：张三")) },
                                    leadingIcon = { ExpenseIcon(ExpenseIcon.Profile, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary) },
                                    singleLine = true,
                                    shape = fieldShape,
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
                                text = tr("Email address", "电子邮箱"),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedTextField(
                                value = email,
                                onValueChange = { email = it; error = null },
                                modifier = Modifier.fillMaxWidth().clip(fieldShape),
                                placeholder = { AuthFieldHint(tr("Email address", "电子邮箱")) },
                                leadingIcon = { ExpenseIcon(ExpenseIcon.Email, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Email,
                                    imeAction = ImeAction.Next
                                ),
                                shape = fieldShape,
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
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedTextField(
                                value = password,
                                onValueChange = { password = it; error = null },
                                modifier = Modifier.fillMaxWidth().clip(fieldShape),
                                placeholder = { AuthFieldHint(tr("Enter password", "输入密码")) },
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
                                shape = fieldShape,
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
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                OutlinedTextField(
                                    value = confirmPassword,
                                    onValueChange = { confirmPassword = it; error = null },
                                    modifier = Modifier.fillMaxWidth().clip(fieldShape),
                                    placeholder = { AuthFieldHint(tr("Confirm password", "确认密码")) },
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
                                    shape = fieldShape,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                                    )
                                )

                                
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        if (isLoginMode) {
                            Row(
                                modifier = Modifier.fillMaxWidth().clickable(enabled = !isLoading) { keepLoggedIn = !keepLoggedIn },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(checked = keepLoggedIn, onCheckedChange = { keepLoggedIn = it }, enabled = !isLoading)
                                Text(tr("Keep me signed in", "保持登录"), style = MaterialTheme.typography.bodyMedium)
                            }
                        }

                        if(isLoginMode)TextButton(onClick={showResetPassword=true},enabled=!isLoading,
                            modifier=Modifier.align(Alignment.End).testTag("forgot-password")) {Text(tr("Forgot password?","忘记密码？"))}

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
                                        if (!hasInternetConnection(context)) {
                                            error = tr(
                                                "No internet connection. Connect to Wi-Fi or mobile data and try again.",
                                                "没有网络连接。请连接 Wi-Fi 或移动数据后重试。"
                                            )
                                            return@launch
                                        }
                                        AppSettings.setKeepLoggedIn(context, keepLoggedIn)
                                        if (isLoginMode) {
                                            val user = SupabaseAuthRepository.signIn(trimmedEmail, trimmedPassword)
                                            appFeedback.success(tr("Signed in successfully", "登录成功"))
                    onLogin(user)
                                        } else {
                                            val newUser = SupabaseAuthRepository.signUp(
                                                email = trimmedEmail,
                                                password = trimmedPassword,
                                                name = name.trim()
                                            )
                                            if (newUser == null) {
                                                confirmationEmail = trimmedEmail
                                                confirmationEmailSent = true
                                                appFeedback.success(tr("Account created. Check your email to confirm it.", "账号已创建，请查看邮箱完成确认。"))
                                                confirmationEmailNotice = null
                                                resendCooldownSeconds = 30
                                                showEmailConfirmationDialog = true
                                            } else {
                                                appFeedback.success(tr("Account created", "账号已创建"))
                                                onLogin(newUser)
                                            }
                                        }
                                    } catch (exception: Exception) {
                                        val backendMessage = generateSequence<Throwable>(exception) { it.cause }
                                            .mapNotNull { it.message }
                                            .joinToString(" ")
                                            .lowercase()
                                        val emailRateLimited = "over_email_send_rate_limit" in backendMessage ||
                                            "email rate limit exceeded" in backendMessage
                                        val emailNeedsConfirmation = "email not confirmed" in backendMessage ||
                                            "email_not_confirmed" in backendMessage
                                        if (emailRateLimited || (isLoginMode && emailNeedsConfirmation)) {
                                            confirmationEmail = trimmedEmail
                                            confirmationEmailSent = false
                                            resendCooldownSeconds = 30
                                            confirmationEmailNotice = if (emailRateLimited) {
                                                tr(
                                                    "The confirmation email could not be sent just now. Wait for the countdown, then try again.",
                                                    "确认邮件暂时未能发送。请等待倒计时结束后再试。"
                                                )
                                            } else {
                                                tr(
                                                    "This account needs email confirmation. You can request one more email below.",
                                                    "这个账号需要先确认邮箱。若未收到邮件，可以在下方再重发一次。"
                                                )
                                            }
                                            showEmailConfirmationDialog = true
                                        } else {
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
                                                "The confirmation email could not be sent just now. Wait a few minutes and check your inbox before trying again.",
                                                "确认邮件暂时未能发送。请稍等几分钟并检查邮箱，再决定是否重试。"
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
                                                "Please confirm your email using the link we sent, then sign in again.",
                                                "请点击邮件中的确认链接，再重新登录。"
                                            )
                                            "row-level security" in backendMessage ||
                                                "permission denied" in backendMessage ||
                                                "42501" in backendMessage -> tr(
                                                "Supabase blocked database access. Check that the combined setup SQL was run and its access policies are enabled.",
                                                "Supabase 拒绝了数据库访问。请确认已运行合并后的 SQL，并启用了对应访问策略。"
                                            )
                                            else -> if (isLoginMode) {
                                                tr(
                                                    "Unable to sign in. Check your email and password, then try again.",
                                                    "登录失败，请检查邮箱和密码后重试。"
                                                )
                                            } else {
                                                tr(
                                                    "Unable to create your account right now. Please try again later.",
                                                    "暂时无法创建账号，请稍后重试。"
                                                )
                                            }
                                            }
                                        }
                                    } finally {
                                        isLoading = false
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp),
                            enabled = !isLoading,
                            shape = RoundedCornerShape(28.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                                    Spacer(Modifier.width(24.dp))
                                    Text(if(isLoginMode)tr("Sign In","登录") else tr("Create Account","创建账号"),
                                        Modifier.weight(1f),fontWeight=FontWeight.ExtraBold,fontSize=18.sp,textAlign=TextAlign.Center)
                                    MooOnPaw(Modifier.size(24.dp),MaterialTheme.colorScheme.onPrimary)
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }

            IconButton(onClick={showAppearance=true},
                modifier=Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top=8.dp,end=12.dp)
                    .testTag("login-theme")) {
                Icon(Icons.Outlined.Settings,tr("Theme","主题"),tint=MaterialTheme.colorScheme.primary)
            }
            if(showAppearance)MooOnAppearanceDialog {showAppearance=false}

            if (showEmailConfirmationDialog) {
                Dialog(
                    onDismissRequest = {
                        if (!isResendingConfirmation && !isCompletingVerification) {
                            showEmailConfirmationDialog = false
                        }
                    }
                ) {
                    MooOnDialogFrame(
                        title={Text(tr("Verify your email address","验证你的邮箱"),fontWeight=FontWeight.ExtraBold)},
                        onClose={if(!isResendingConfirmation && !isCompletingVerification)showEmailConfirmationDialog=false},
                        closeEnabled=!isResendingConfirmation && !isCompletingVerification
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                ExpenseIcon(
                                    icon = ExpenseIcon.Email,
                                    modifier = Modifier.size(28.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }


                            Text(
                                text = if (confirmationEmailSent) {
                                    tr(
                                        "Thank you for signing up. Please verify your email address to continue.",
                                        "感谢注册。请验证邮箱后继续使用。"
                                    )
                                } else {
                                    tr(
                                        "Check your inbox and spam folder. You can request another confirmation email when the timer ends.",
                                        "请查看收件箱和垃圾邮件文件夹。倒计时结束后可以再次请求发送确认邮件。"
                                    )
                                },
                                modifier = Modifier.fillMaxWidth(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )

                            

                            Button(
                                onClick = { completeEmailVerification() },
                                enabled = !isCompletingVerification && !isResendingConfirmation,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 50.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                if (isCompletingVerification) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(tr("Checking...", "正在验证…"))
                                } else {
                                    Text(tr("Complete verification", "完成验证"))
                                }
                            }

                            OutlinedButton(
                                onClick = { resendConfirmationEmail() },
                                enabled = !isResendingConfirmation &&
                                    !isCompletingVerification &&
                                    resendCooldownSeconds == 0,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                if (isResendingConfirmation) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(tr("Sending...", "正在发送…"))
                                } else if (resendCooldownSeconds > 0) {
                                    Text(
                                        tr(
                                            "Resend in ${resendCooldownSeconds}s",
                                            "$resendCooldownSeconds 秒后可重发"
                                        )
                                    )
                                } else {
                                    Text(tr("Resend email", "重新发送"))
                                }
                            }

                            TextButton(
                                enabled = !isResendingConfirmation && !isCompletingVerification,
                                onClick = {
                                    showEmailConfirmationDialog = false
                                    isLoginMode = true
                                    error = null
                                }
                            ) {
                                Text(tr("Back to sign in", "返回登录"))
                            }
                        }
                    }
                }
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
            .clip(RoundedCornerShape(28.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(28.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        shadowElevation = 0.dp
    ) {
        Box(
            modifier = Modifier.padding(vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PasswordStrengthIndicator(passwordCheck: PasswordCheck) {
    PasswordRequirements(passwordCheck)
}

@Composable
private fun RequirementItem(text: String, met: Boolean) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(16.dp)
                .background(
                    if (met) Color(0xFF2E7D32) else MaterialTheme.colorScheme.outlineVariant,
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (met) {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = null,
                    modifier = Modifier.size(12.dp),
                    tint = Color.White
                )
            }
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = if (met) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp
        )
    }
}


