package com.example.myexpenseapp.data.remote

import android.net.Uri
import io.github.jan.supabase.auth.auth

internal const val PASSWORD_RECOVERY_URL="myexpenseapp://auth/reset-password"
/** Check whether the link is a password reset callback. */
internal fun isPasswordRecoveryLink(value: String?): Boolean=runCatching {
    val uri=Uri.parse(value ?: return false)
    uri.scheme=="myexpenseapp" && uri.host=="auth" && uri.path=="/reset-password"
}.getOrDefault(false)

/** Define password reset and verification actions. */
internal interface PasswordRecoveryService {
    /** Send a password reset email. */
    suspend fun send(email: String)
    /** Verify the password reset link. */
    suspend fun verify(link: String)
    /** Verify the token from the password reset email. */
    suspend fun verifyEmailLink(link: String) {error("Email link verification is unavailable.")}
    /** Save the new account password. */
    suspend fun save(password: String)
    /** Clear the password recovery session. */
    suspend fun close()
}
internal object SupabasePasswordRecovery: PasswordRecoveryService {
    private val auth get()=SupabaseClientProvider.client.auth
    /** Send a password reset email. */
    override suspend fun send(email: String) {
        require(android.util.Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()) {"Enter a valid email address."}
        auth.resetPasswordForEmail(email.trim(),redirectUrl=PASSWORD_RECOVERY_URL)
    }
    /** Verify the password reset link. */
    override suspend fun verify(link: String) {
        require(isPasswordRecoveryLink(link)) {"Invalid reset link."}
        val uri=Uri.parse(link)
        require(uri.getQueryParameter("error")==null) {"This reset link has expired. Request a new one."}
        val code=uri.getQueryParameter("code")?.takeIf {it.isNotBlank()}
            ?: error("This reset link is invalid. Request a new one.")
        auth.awaitInitialization()
        auth.exchangeCodeForSession(code)
        check(auth.currentUserOrNull()!=null) {"Request a new reset link."}
    }
    /** Verify the token from the password reset email. */
    override suspend fun verifyEmailLink(link: String) {
        if(isPasswordRecoveryLink(link)) {verify(link);return}
        val token=recoveryEmailToken(link,com.example.myexpenseapp.BuildConfig.SUPABASE_URL)
        auth.awaitInitialization()
        auth.verifyEmailOtp(type=io.github.jan.supabase.auth.OtpType.Email.RECOVERY,tokenHash=token)
        check(auth.currentUserOrNull()!=null) {"Verification failed. Request a new reset email."}
    }
    /** Save the new account password. */
    override suspend fun save(password: String) {
        require(password.length>=8 && password.any {it.isUpperCase()} && password.any {it.isDigit()} && password.any {!it.isLetterOrDigit()}) {
            "Check the password requirements."
        }
        auth.awaitInitialization()
        check(auth.currentUserOrNull()!=null) {"Request a new reset link."}
        auth.updateUser {this.password=password}
    }
    /** Clear the password recovery session. */
    override suspend fun close() {
        try {auth.signOut(io.github.jan.supabase.auth.SignOutScope.LOCAL)}
        finally {auth.clearSession()}
    }
}
