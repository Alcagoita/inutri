package com.inutri

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.storage.Storage
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.http.isSuccess

data class ServerConfig(val url: String, val publishableKey: String)

enum class ServerStatus { NotConfigured, Checking, Connected, Unreachable }

private val httpsAddress = Regex("^https://[^/]+$")
private val localAddress = Regex("^http://(127\\.0\\.0\\.1|localhost|10\\.0\\.2\\.2)(:\\d+)?$")

/** The Supabase address and publishable key, or null when either is missing or the address is not https. */
fun serverConfigOf(url: String, publishableKey: String): ServerConfig? {
    val cleanUrl = url.trim().trimEnd('/')
    val cleanKey = publishableKey.trim()
    if (cleanUrl.isEmpty() || cleanKey.isEmpty()) return null
    if (!httpsAddress.matches(cleanUrl) && !localAddress.matches(cleanUrl)) return null
    return ServerConfig(cleanUrl, cleanKey)
}

/** The configuration this build was made with (app/local.properties or environment variables). */
val buildServerConfig: ServerConfig? = serverConfigOf(AppConfig.SUPABASE_URL, AppConfig.SUPABASE_PUBLISHABLE_KEY)

/** The app's Supabase client (official Kotlin client). Auth keeps the session on the phone. */
fun supabaseClient(config: ServerConfig): SupabaseClient =
    createSupabaseClient(config.url, config.publishableKey) {
        install(Auth)
        install(Postgrest)
        install(Storage)
    }

/** Asks Supabase Auth whether it is up. Sends no personal data. */
suspend fun checkServer(config: ServerConfig?, http: HttpClient): ServerStatus {
    if (config == null) return ServerStatus.NotConfigured
    return try {
        val response = http.get("${config.url}/auth/v1/health") {
            header("apikey", config.publishableKey)
        }
        if (response.status.isSuccess()) ServerStatus.Connected else ServerStatus.Unreachable
    } catch (e: Exception) {
        if (e is kotlinx.coroutines.CancellationException) throw e
        ServerStatus.Unreachable
    }
}
