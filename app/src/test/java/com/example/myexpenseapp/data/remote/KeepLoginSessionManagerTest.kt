package com.example.myexpenseapp.data.remote

import io.github.jan.supabase.auth.SessionManager
import io.github.jan.supabase.auth.exception.NoSessionFoundException
import io.github.jan.supabase.auth.user.UserSession
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class KeepLoginSessionManagerTest {
    private class SavedSession : SessionManager {
        var value: UserSession? = null
        override suspend fun saveSession(session: UserSession) { value = session }
        override suspend fun loadSession(): UserSession = value ?: throw NoSessionFoundException()
        override suspend fun deleteSession() { value = null }
    }

    private fun session(token: String = "test-access") = UserSession(
        accessToken = token, refreshToken = "test-refresh", expiresIn = 3600, tokenType = "bearer"
    )

    @Test fun rememberedSessionSurvivesManagerRecreation() = runBlocking {
        val disk = SavedSession()
        val first = KeepLoginSessionManager(disk) { true }
        val saved = session()
        first.saveSession(saved)
        val restarted = KeepLoginSessionManager(disk) { true }
        assertEquals(saved, restarted.loadSession())
    }

    @Test fun uncheckedKeepLoginDoesNotPersistTokens() = runBlocking {
        val disk = SavedSession()
        KeepLoginSessionManager(disk) { false }.saveSession(session())
        assertNull(disk.value)
    }

    @Test fun turningOffKeepLoginRemovesAPreviouslySavedSession() = runBlocking {
        val disk = SavedSession()
        disk.saveSession(session())
        try {
            KeepLoginSessionManager(disk) { false }.loadSession()
            fail("An unchecked session must not be restored")
        } catch (_: NoSessionFoundException) { assertNull(disk.value) }
    }

    @Test fun refreshedTokensFollowTheCurrentPreference() = runBlocking {
        val disk = SavedSession()
        var keep = true
        val manager = KeepLoginSessionManager(disk) { keep }
        manager.saveSession(session())
        keep = false
        manager.saveSession(session("refreshed-access"))
        assertNull(disk.value)
    }

    @Test fun logoutDeletesTheSavedSession() = runBlocking {
        val disk = SavedSession()
        val manager = KeepLoginSessionManager(disk) { true }
        manager.saveSession(session())
        manager.deleteSession()
        assertNull(disk.value)
    }
}
