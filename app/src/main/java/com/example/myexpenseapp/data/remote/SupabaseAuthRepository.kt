package com.example.myexpenseapp.data.remote

import com.example.myexpenseapp.data.entity.AppUser
import com.example.myexpenseapp.data.entity.UserRole
import com.example.myexpenseapp.data.entity.Wallet
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.postgrest.from
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

object SupabaseAuthRepository {
    private val client get() = SupabaseClientProvider.client

    suspend fun signIn(email: String, password: String): AppUser {
        client.auth.signInWith(Email) {
            this.email = email
            this.password = password
        }
        return loadCurrentAppUser()
    }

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

    suspend fun currentAppUser(): AppUser? {
        if (client.auth.currentUserOrNull() == null) return null
        return loadCurrentAppUser()
    }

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

    suspend fun signOut() {
        client.auth.signOut()
    }

    private suspend fun loadCurrentAppUser(): AppUser {
        val authUser = client.auth.currentUserOrNull()
            ?: error("Your Supabase session has expired. Please sign in again.")

        val profile = client.from("app_user")
            .select {
                filter { eq("authUserId", authUser.id) }
            }
            .decodeSingle<CloudAppUser>()

        if (!profile.isActive) {
            client.auth.signOut()
            error("This account is locked. Contact an admin to unlock it.")
        }

        ensureDefaultWallet(profile.id)
        return AppUser(
            id = profile.id,
            email = profile.email,
            password = "",
            name = profile.name,
            role = if (profile.role.equals("ADMIN", ignoreCase = true)) UserRole.ADMIN else UserRole.USER,
            isActive = profile.isActive,
            createdAt = profile.createdAt,
            failedLoginAttempts = profile.failedLoginAttempts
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
        val role: String,
        @SerialName("is_active") val isActive: Boolean,
        @SerialName("created_at") val createdAt: Long,
        @SerialName("failed_login_attempts") val failedLoginAttempts: Int
    )
}
