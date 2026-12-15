package com.example.myexpenseapp.ui.screens

import com.example.myexpenseapp.ui.components.Button
import com.example.myexpenseapp.ui.components.TextButton
import com.example.myexpenseapp.ui.components.OutlinedTextField

import com.example.myexpenseapp.ui.components.mooOnBackground

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import com.example.myexpenseapp.data.preferences.tr
import com.example.myexpenseapp.data.remote.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay

/** Request a reset email or save a verified password. */
@Composable
internal fun ResetPasswordScreen(onBack: ()->Unit,onFinished: ()->Unit=onBack,initialEmail: String="",
    recoveryLink: String?=null,service: PasswordRecoveryService=SupabasePasswordRecovery) {
    var email by rememberSaveable {mutableStateOf(initialEmail)}
    var sent by rememberSaveable {mutableStateOf(false)}
    var resendSeconds by rememberSaveable {mutableIntStateOf(0)}
    var verified by rememberSaveable(recoveryLink) {mutableStateOf(false)}
    var busy by remember {mutableStateOf(recoveryLink!=null && !verified)}
    var error by remember {mutableStateOf<String?>(null)}
    var password by remember {mutableStateOf("")}
    var confirm by remember {mutableStateOf("")}
    var visible by remember {mutableStateOf(false)}
    var done by rememberSaveable {mutableStateOf(false)}
    val check=remember(password) {evaluatePassword(password)}
    val scope=rememberCoroutineScope()
    LaunchedEffect(resendSeconds) {
        if(resendSeconds>0) {delay(1000);resendSeconds--}
    }
    fun sendResetEmail() {
        if(busy || resendSeconds>0)return
        if(!android.util.Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()) {
            error=tr("Enter a valid email address.","请输入有效邮箱。");return
        }
        busy=true;error=null
        scope.launch {
            try {service.send(email.trim());sent=true;resendSeconds=60}
            catch(cancelled:CancellationException) {throw cancelled}
            catch(_:Exception) {error=tr("Couldn’t send the email. Try again later.","邮件发送失败，请稍后重试。")}
            finally {busy=false}
        }
    }
    LaunchedEffect(recoveryLink) {
        if(recoveryLink!=null && !verified) {
            try {service.verify(recoveryLink);verified=true}
            catch(cancelled: CancellationException) {throw cancelled}
            catch(_:Exception) {error=tr("Link unavailable. Request a new reset email below.","链接无法使用，请在下方重新获取重设邮件。")}
            finally {busy=false}
        }
    }
    fun leave() {
        if(busy)return
        scope.launch {
            if(verified && !done)try {service.close()} catch(cancelled:CancellationException) {throw cancelled} catch(_:Exception) {}
            onBack()
        }
    }
    BackHandler {leave()}
    Surface(Modifier.fillMaxSize().mooOnBackground(),color=androidx.compose.ui.graphics.Color.Transparent,
        contentColor=MaterialTheme.colorScheme.onBackground) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()
            .verticalScroll(rememberScrollState()).padding(20.dp).testTag("reset-password-screen"),
            verticalArrangement=Arrangement.spacedBy(16.dp)) {
            TextButton(onClick = ::leave, enabled = !busy, modifier = Modifier.testTag("reset-password-back"),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null,
                    modifier = Modifier.size(18.dp).testTag("reset-password-back-arrow"))
                Spacer(Modifier.width(8.dp))
                Text(tr("Back", "返回"))
            }
            Text(tr("Reset password","重设密码"),style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Medium,
                modifier=Modifier.testTag("reset-password-heading"))
            when {
                done->{
                    Text(tr("Password reset. Sign in with your new password.","密码已重设，请用新密码登录。"))
                    Button(onClick=onFinished,modifier=Modifier.fillMaxWidth()) {Text(tr("Back to sign in","返回登录"))}
                }
                verified->{
                    Text(tr("Enter your new password.","请输入新密码。"))
                    OutlinedTextField(password,{password=it;error=null},label={Text(tr("New password","新密码"))},
                        singleLine=true,enabled=!busy,visualTransformation=if(visible)VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password),
                        modifier=Modifier.fillMaxWidth().testTag("reset-new-password"))
                    PasswordRequirements(check)
                    OutlinedTextField(confirm,{confirm=it;error=null},label={Text(tr("Confirm password","确认密码"))},
                        singleLine=true,enabled=!busy,visualTransformation=if(visible)VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password),
                        modifier=Modifier.fillMaxWidth().testTag("reset-confirm-password"))
                    Row {Checkbox(visible,{visible=it},enabled=!busy);Text(tr("Show passwords","显示密码"),Modifier.padding(top=12.dp))}
                    Button(enabled=!busy,modifier=Modifier.fillMaxWidth().testTag("reset-password-save"),onClick={
                        if(check.level!=PasswordStrengthLevel.STRONG) {error=tr("Check the password requirements.","请满足密码要求。");return@Button}
                        if(password!=confirm) {error=tr("Passwords don’t match.","两次密码不一致。");return@Button}
                        busy=true
                        scope.launch {
                            try {
                                service.save(password);password="";confirm="";done=true
                                try {service.close()} catch(cancelled:CancellationException) {throw cancelled} catch(_:Exception) {}
                            } catch(cancelled:CancellationException) {throw cancelled}
                            catch(_:Exception) {error=tr("Couldn’t reset password. Try again.","密码重设失败，请重试。")}
                            finally {busy=false}
                        }
                    }) {Text(tr("Reset password","重设密码"))}
                }
                else->{
                    Text(if(sent)tr("Open the reset email on the phone with Moo On installed.",
                        "在安装了 Moo On 的手机上打开重设邮件。")
                        else tr("We’ll send a link to verify your account.","发送邮件链接以验证账号。"))
                    OutlinedTextField(email,{email=it;sent=false;error=null},label={Text(tr("Email address","电子邮箱"))},
                        singleLine=true,enabled=!busy,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Email),
                        modifier=Modifier.fillMaxWidth().testTag("reset-email"))
                    if(!sent)Button(enabled=!busy && resendSeconds==0,modifier=Modifier.fillMaxWidth().testTag("reset-password-send"),
                        onClick=::sendResetEmail) {Text(tr("Send reset email","发送重设邮件"))}
                    if(sent) {
                        Text(tr("Email sent","邮件已发送"),style=MaterialTheme.typography.labelMedium,color=MaterialTheme.colorScheme.primary)
                    }
                    if(sent || resendSeconds>0)TextButton(onClick=::sendResetEmail,enabled=!busy && resendSeconds==0,
                        modifier=Modifier.testTag("reset-code-resend")) {
                        Text(if(resendSeconds>0)tr("Resend in ${resendSeconds}s","${resendSeconds} 秒后可重发") else tr("Resend email","重新发送邮件"))
                    }
                }
            }
            if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
            error?.let {Text(it,color=MaterialTheme.colorScheme.error,modifier=Modifier.testTag("reset-password-error"))}
        }
    }
}
