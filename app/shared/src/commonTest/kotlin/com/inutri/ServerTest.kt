package com.inutri

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ServerTest {
    private val config = ServerConfig("https://example-ref.supabase.co", "test-publishable-key")

    @Test
    fun configNeedsAddressAndKey() {
        assertNull(serverConfigOf("", "k"))
        assertNull(serverConfigOf(config.url, " "))
    }

    @Test
    fun configTrimsAndDropsTrailingSlash() {
        assertEquals(config, serverConfigOf(" https://example-ref.supabase.co/ ", " test-publishable-key "))
    }

    @Test
    fun configRefusesPlainHttpExceptLocalSupabase() {
        assertNull(serverConfigOf("http://example.com", "k"))
        assertEquals(ServerConfig("http://10.0.2.2:54321", "k"), serverConfigOf("http://10.0.2.2:54321", "k"))
    }

    @Test
    fun notConfiguredMakesNoRequest() = runTest {
        var calls = 0
        val http = HttpClient(MockEngine { calls++; respond("{}") })
        assertEquals(ServerStatus.NotConfigured, checkServer(null, http))
        assertEquals(0, calls)
    }

    @Test
    fun connectedWhenAuthHealthAnswers() = runTest {
        var url = ""
        var key: String? = null
        val http = HttpClient(MockEngine { request ->
            url = request.url.toString()
            key = request.headers["apikey"]
            respond("{}")
        })
        assertEquals(ServerStatus.Connected, checkServer(config, http))
        assertEquals("https://example-ref.supabase.co/auth/v1/health", url)
        assertEquals("test-publishable-key", key)
    }

    @Test
    fun unreachableOnErrorOrNetworkFailure() = runTest {
        assertEquals(ServerStatus.Unreachable, checkServer(config, HttpClient(MockEngine { respondError(HttpStatusCode.ServiceUnavailable) })))
        assertEquals(ServerStatus.Unreachable, checkServer(config, HttpClient(MockEngine { throw RuntimeException("offline") })))
    }

    @Test
    fun appNameComesFromConfig() {
        assertTrue(AppConfig.APP_NAME.isNotBlank())
        assertEquals("Ligado ao servidor", statusText(ServerStatus.Connected))
    }
}
