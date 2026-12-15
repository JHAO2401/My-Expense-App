package com.example.myexpenseapp.data.remote

import android.content.Context
import com.example.myexpenseapp.BuildConfig
import com.example.myexpenseapp.data.preferences.AppSettings
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.SessionManager
import io.github.jan.supabase.auth.SettingsSessionManager
import io.github.jan.supabase.auth.exception.NoSessionFoundException
import io.github.jan.supabase.auth.user.UserSession
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.postgrest.PropertyConversionMethod
import io.github.jan.supabase.storage.Storage
import io.github.jan.supabase.realtime.Realtime
import io.ktor.client.engine.okhttp.OkHttp

object SupabaseClientProvider {
    @Volatile private var appContext: Context? = null

    /** Set the application context for the Supabase client. */
    fun initialize(context: Context) {
        appContext = context.applicationContext
    }

    val client: SupabaseClient by lazy {
        val context = checkNotNull(appContext) { "Initialize Supabase with the application context first." }
        val projectUrl = BuildConfig.SUPABASE_URL
        val publishableKey = BuildConfig.SUPABASE_PUBLISHABLE_KEY
        check(projectUrl.isNotBlank() && publishableKey.isNotBlank()) {
            "Supabase configuration is missing. Set SUPABASE_URL and SUPABASE_PUBLISHABLE_KEY in supabase.local.properties."
        }
        createSupabaseClient(supabaseUrl = projectUrl, supabaseKey = publishableKey) {
            httpEngine = OkHttp.create()
            install(Auth) {
                scheme="myexpenseapp"
                host="auth"
                flowType=io.github.jan.supabase.auth.FlowType.PKCE
                autoLoadFromStorage = true
                autoSaveToStorage = true
                sessionManager = KeepLoginSessionManager(
                    SettingsSessionManager(key = "sb-${projectUrl.removeSuffix("/").replace('/', '-').replace('.', '-')}-session"),
                    { AppSettings.isKeepLoggedIn(context) }
                )
            }
            install(Postgrest) {
                propertyConversionMethod = PropertyConversionMethod.SERIAL_NAME
            }
            install(Storage)
            install(Realtime)
        }
    }
}

/** Persists Supabase tokens only while the user has selected Keep me signed in. */
internal class KeepLoginSessionManager(
    private val delegate: SessionManager,
    private val keepLoggedIn: () -> Boolean
) : SessionManager {
    /** Persist the session when the user chooses to stay signed in. */
    override suspend fun saveSession(session: UserSession) {
        if (keepLoggedIn()) delegate.saveSession(session)
        else delegate.deleteSession()
    }

    /** Restore a saved Supabase login session. */
    override suspend fun loadSession(): UserSession {
        if (!keepLoggedIn()) {
            delegate.deleteSession()
            throw NoSessionFoundException()
        }
        return delegate.loadSession()
    }

    /** Delete the saved Supabase login session. */
    override suspend fun deleteSession() = delegate.deleteSession()
}
