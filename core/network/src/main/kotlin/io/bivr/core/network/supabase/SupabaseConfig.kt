package io.bivr.core.network.supabase

import io.bivr.core.network.BuildConfig

/**
 * Compile-time Supabase credentials populated from `local.properties` via the
 * module's `build.gradle.kts`. Anon key is safe to ship in the APK as long as
 * Row Level Security is configured on every table (read-only policies for
 * unauthenticated users, no INSERT/UPDATE/DELETE policies).
 */
object SupabaseConfig {
    val url: String = BuildConfig.SUPABASE_URL
    val anonKey: String = BuildConfig.SUPABASE_ANON_KEY

    val isConfigured: Boolean
        get() = url.isNotBlank() && anonKey.isNotBlank()
}
