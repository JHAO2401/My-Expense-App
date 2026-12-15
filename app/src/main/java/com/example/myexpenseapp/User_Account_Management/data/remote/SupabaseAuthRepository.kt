package com.example.myexpenseapp.data.remote

import android.content.Context
import java.io.IOException
import kotlinx.coroutines.CancellationException
import com.example.myexpenseapp.data.preferences.AppSettings
import com.example.myexpenseapp.data.entity.AppUser
import com.example.myexpenseapp.data.entity.Wallet
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.OtpType
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.postgrest.from
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

object SupabaseAuthRepository {
    private val client get() = SupabaseClientProvider.client

    /** Sign in with the entered email and password. */
    suspend fun signIn(email: String, password: String): AppUser {
        client.auth.signInWith(Email) {
            this.email = email
            this.password = password
        }
        return loadCurrentAppUser()
    }

    /** Create an account with the entered profile details. */
    suspend fun signUp(email: String, password: String, name: String): AppUser? {
        client.auth.signUpWith(Email) {
            this.email = email
            this.password = password
            data = buildJsonObject { put("name", name) }
        }

        // Supabase returns no active session when email confirmation is required.
        if (client.auth.currentUserOrNull() == null) return null
        return loadCurrentAppUser()
    }

    /** Send the account confirmation email again. */
    suspend fun resendSignupConfirmation(email: String) {
        client.auth.resendEmail(OtpType.Email.SIGNUP, email)
    }

    /** Load the profile for the signed-in account. */
    suspend fun currentAppUser(): AppUser? {
        client.auth.awaitInitialization()
        if (client.auth.currentUserOrNull() == null) return null
        return loadCurrentAppUser()
    }

    /** Restore the saved sign-in session and profile. */
    suspend fun restoreAppUser(context: Context): AppUser? {
        client.auth.awaitInitialization()
        val authUser = client.auth.currentUserOrNull() ?: return null
        return try {
            loadCurrentAppUser().also { AppSettings.cacheAuthenticatedUser(context, authUser.id, it) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (exception: Exception) {
            // A temporary connection failure must not discard a valid saved session.
            val networkFailure = generateSequence<Throwable>(exception) { it.cause }.any {
                it is IOException || it is java.util.concurrent.TimeoutException ||
                    it::class.simpleName?.contains("Timeout") == true
            }
            if (!networkFailure || client.auth.currentUserOrNull()?.id != authUser.id) throw exception
            AppSettings.cachedAuthenticatedUser(context, authUser.id) ?: throw exception
        }
    }

    /** Cache the profile for the signed-in account. */
    fun rememberUser(context: Context, user: AppUser) {
        client.auth.currentUserOrNull()?.id?.let { AppSettings.cacheAuthenticatedUser(context, it, user) }
    }

    /** Verify the current password and save the new password. */
    suspend fun updatePassword(currentPassword: String, newPassword: String) {
        val currentUser = client.auth.currentUserOrNull()
            ?: error("Your Supabase session has expired. Please sign in again.")
        val email = currentUser.email ?: error("This account does not have an email address.")
        client.auth.signInWith(Email) {
            this.email = email
            password = currentPassword
        }
        client.auth.updateUser {
            password = newPassword
        }
    }

    /** Sign out and clear the local session. */
    suspend fun signOut() {
        try { client.auth.signOut(io.github.jan.supabase.auth.SignOutScope.LOCAL) }
        finally { client.auth.clearSession() }
    }

    private suspend fun loadCurrentAppUser(): AppUser {
        val authUser = client.auth.currentUserOrNull()
            ?: error("Your Supabase session has expired. Please sign in again.")

        val profile = client.from("app_user")
            .select {
                filter { eq("authUserId", authUser.id) }
            }
            .decodeSingle<CloudAppUser>()

        ensureDefaultWallet(profile.id)
        return AppUser(
            id = profile.id,
            email = profile.email,
            password = "",
            name = profile.name,
            createdAt = profile.createdAt
        )
    }

    private suspend fun ensureDefaultWallet(userId: Long) {
        val wallets = client.from("wallet").select {
            filter { eq("userId", userId) }
        }.decodeList<Wallet>()
        if (wallets.isEmpty()) {
            client.from("wallet").insert(
                DefaultWallet(
                    userId = userId,
                    name = "Main Wallet",
                    balance = 0.0,
                    currency = "MYR",
                    color = "#6200EE",
                    isDefault = true
                )
            )
        }
    }

    @Serializable
    private data class DefaultWallet(
        @SerialName("userId") val userId: Long,
        val name: String,
        val balance: Double,
        val currency: String,
        val color: String,
        @SerialName("isDefault") val isDefault: Boolean
    )

    @Serializable
    private data class CloudAppUser(
        val id: Long,
        @SerialName("authUserId") val authUserId: String,
        val email: String,
        val name: String,
        @SerialName("created_at") val createdAt: Long
    )
}
