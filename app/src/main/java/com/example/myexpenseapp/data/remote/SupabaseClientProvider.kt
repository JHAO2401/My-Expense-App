package com.example.myexpenseapp.data.remote

import com.example.myexpenseapp.BuildConfig
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.postgrest.PropertyConversionMethod

object SupabaseClientProvider {
    val client: SupabaseClient by lazy {
        val projectUrl = BuildConfig.SUPABASE_URL
        val publishableKey = BuildConfig.SUPABASE_PUBLISHABLE_KEY
        check(projectUrl.isNotBlank() && publishableKey.isNotBlank()) {
            "Supabase configuration is missing. Set SUPABASE_URL and SUPABASE_PUBLISHABLE_KEY in supabase.local.properties."
        }

        createSupabaseClient(
            supabaseUrl = projectUrl,
            supabaseKey = publishableKey
        ) {
            install(Auth)
            install(Postgrest) {
                propertyConversionMethod = PropertyConversionMethod.SERIAL_NAME
            }
        }
    }
}
