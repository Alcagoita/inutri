package com.inutri

import kotlinx.coroutines.test.runTest
import kotlinx.datetime.TimeZone
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

/** Made-up patient only. Consent and data requests as she sees them through row-level security (INU-22). */
private class FakePrivacy : PrivacyRepository {
    val consents = mutableListOf<String>()
    val requests = mutableListOf<DataRequest>()
    var offline = false
    var clock = Instant.parse("2026-12-05T10:00:00Z")
    val calls = mutableListOf<String>()

    private fun net() { if (offline) throw PrivacyException() }

    override suspend fun hasAppConsent(version: String): Boolean { net(); return version in consents }
    override suspend fun giveAppConsent(version: String) { net(); calls += "consent $version"; consents += version }
    override suspend fun dataRequests(): List<DataRequest> { net(); return requests.toList() }
    override suspend fun requestData(kind: DataRequestKind) { net(); calls += "request ${kind.db}"; requests += DataRequest(kind, clock, null) }
}

private class ActiveAuth : PatientAuth {
    var session = false
    override suspend fun hasSession() = session
    override suspend fun signIn(email: String, password: String) { session = true }
    override suspend fun sendRecoveryCode(email: String) {}
    override suspend fun verifyCode(email: String, code: String, firstAccess: Boolean) { session = true }
    override suspend fun setPassword(password: String) {}
    override suspend fun startSession() = AccountState.Active
    override suspend fun signOut() { session = false }
}

private class Flags : FlagStore {
    override var passwordPending = false
    override var consentedVersion: String? = null
}

private object OpenLock : DeviceLock {
    override suspend fun unlock(reason: String) = UnlockResult.Unlocked
}

class ConsentGateTest {
    private val auth = ActiveAuth()
    private val privacy = FakePrivacy()
    private val flags = Flags()
    private val controller = AuthController(auth, OpenLock, flags, privacy)
    private val state get() = controller.state.value

    @Test
    fun firstSignInAsksForConsentBeforeAnythingElse() = runTest {
        controller.start()
        controller.signIn("ana.m@exemplo.pt", "uma-palavra-longa")
        assertEquals(Screen.Consent, state.screen)
    }

    @Test
    fun continuingWithoutTickingStaysOnTheConsentScreen() = runTest {
        controller.start()
        controller.signIn("ana.m@exemplo.pt", "uma-palavra-longa")
        controller.giveConsent(agreed = false)
        assertEquals(Screen.Consent, state.screen)
        assertEquals(PrivacyTexts.MUST_AGREE, state.notice?.text)
        assertTrue(privacy.consents.isEmpty())
    }

    @Test
    fun consentIsRecordedInTheAppWithTheTextVersion() = runTest {
        controller.start()
        controller.signIn("ana.m@exemplo.pt", "uma-palavra-longa")
        controller.giveConsent(agreed = true)
        assertEquals(listOf("consent $CONSENT_VERSION"), privacy.calls)
        assertEquals(Screen.Home, state.screen)
        assertEquals(CONSENT_VERSION, flags.consentedVersion)
    }

    @Test
    fun consentFailingOfflineStaysOnTheScreenWithAMessage() = runTest {
        controller.start()
        controller.signIn("ana.m@exemplo.pt", "uma-palavra-longa")
        privacy.offline = true
        controller.giveConsent(agreed = true)
        assertEquals(Screen.Consent, state.screen)
        assertEquals(PrivacyTexts.CONSENT_FAILED, state.notice?.text)
        assertNull(flags.consentedVersion)
    }

    @Test
    fun aPatientWhoAlreadyConsentedGoesStraightIn() = runTest {
        privacy.consents += CONSENT_VERSION
        controller.start()
        controller.signIn("ana.m@exemplo.pt", "uma-palavra-longa")
        assertEquals(Screen.Home, state.screen)
    }

    @Test
    fun aNewTextVersionAsksAgain() = runTest {
        privacy.consents += "versao-antiga"
        controller.start()
        controller.signIn("ana.m@exemplo.pt", "uma-palavra-longa")
        assertEquals(Screen.Consent, state.screen)
    }

    @Test
    fun offlineOpenUsesTheVersionRememberedOnThePhone() = runTest {
        auth.session = true
        flags.consentedVersion = CONSENT_VERSION
        privacy.offline = true
        controller.start()
        assertEquals(Screen.Home, state.screen)
    }

    @Test
    fun offlineOpenWithoutConsentStillAsksForIt() = runTest {
        auth.session = true
        privacy.offline = true
        controller.start()
        assertEquals(Screen.Consent, state.screen)
    }

    @Test
    fun signingOutForgetsTheRememberedConsent() = runTest {
        privacy.consents += CONSENT_VERSION
        controller.start()
        controller.signIn("ana.m@exemplo.pt", "uma-palavra-longa")
        controller.signOut()
        assertNull(flags.consentedVersion)
    }

    @Test
    fun noServerMeansNoConsentScreen() = runTest {
        val noPrivacy = AuthController(auth, OpenLock, flags)
        noPrivacy.start()
        noPrivacy.signIn("ana.m@exemplo.pt", "uma-palavra-longa")
        assertEquals(Screen.Home, noPrivacy.state.value.screen)
    }
}

class PrivacyControllerTest {
    private val repository = FakePrivacy()
    private val controller = PrivacyController(repository)
    private val state get() = controller.state.value

    @Test
    fun loadsHerRequests() = runTest {
        repository.requests += DataRequest(DataRequestKind.Export, Instant.parse("2026-11-30T09:00:00Z"), null)
        controller.load()
        assertEquals(1, state.requests.size)
        assertFalse(state.loading)
    }

    @Test
    fun askingForACopySendsAtOnce() = runTest {
        controller.load()
        controller.ask(DataRequestKind.Export)
        assertEquals(listOf("request export"), repository.calls)
        assertEquals(PrivacyTexts.sent(DataRequestKind.Export), state.notice?.text)
        assertFalse(state.notice!!.problem)
        assertEquals(1, state.requests.size)
    }

    @Test
    fun deletingTheAccountAsksFirst() = runTest {
        controller.load()
        controller.ask(DataRequestKind.Delete)
        assertEquals(DataRequestKind.Delete, state.confirming)
        assertTrue(repository.calls.isEmpty())
        controller.cancel()
        assertNull(state.confirming)
        assertTrue(repository.calls.isEmpty())

        controller.ask(DataRequestKind.Delete)
        controller.confirm()
        assertEquals(listOf("request delete"), repository.calls)
        assertNull(state.confirming)
    }

    @Test
    fun anOpenRequestIsNeverSentTwice() = runTest {
        repository.requests += DataRequest(DataRequestKind.Export, Instant.parse("2026-11-30T09:00:00Z"), null)
        controller.load()
        controller.ask(DataRequestKind.Export)
        assertTrue(repository.calls.isEmpty())
        assertEquals(PrivacyTexts.ALREADY_ASKED, state.notice?.text)
    }

    @Test
    fun aHandledRequestCanBeMadeAgain() = runTest {
        repository.requests += DataRequest(
            DataRequestKind.Export, Instant.parse("2026-10-01T09:00:00Z"), Instant.parse("2026-10-03T09:00:00Z"),
        )
        controller.load()
        controller.ask(DataRequestKind.Export)
        assertEquals(listOf("request export"), repository.calls)
    }

    @Test
    fun sendingOfflineSaysSo() = runTest {
        controller.load()
        repository.offline = true
        controller.ask(DataRequestKind.Export)
        assertEquals(PrivacyTexts.SEND_FAILED, state.notice?.text)
        assertTrue(state.notice!!.problem)
        assertFalse(state.busy)
    }

    @Test
    fun loadingOfflineSaysSo() = runTest {
        repository.offline = true
        controller.load()
        assertEquals(PrivacyTexts.LOAD_FAILED, state.notice?.text)
    }

    @Test
    fun noServer() = runTest {
        val none = PrivacyController(null)
        none.load()
        assertEquals(Texts.NOT_CONFIGURED, none.state.value.notice?.text)
    }
}

class DataRequestRulesTest {
    private val export1 = DataRequest(DataRequestKind.Export, Instant.parse("2026-10-01T09:00:00Z"), Instant.parse("2026-10-03T09:00:00Z"))
    private val export2 = DataRequest(DataRequestKind.Export, Instant.parse("2026-12-05T09:00:00Z"), null)
    private val delete1 = DataRequest(DataRequestKind.Delete, Instant.parse("2026-12-04T09:00:00Z"), null)

    @Test
    fun openRequestIsTheUnhandledOneOfThatKind() {
        assertEquals(export2, openRequest(listOf(export1, export2, delete1), DataRequestKind.Export))
        assertEquals(delete1, openRequest(listOf(export1, export2, delete1), DataRequestKind.Delete))
        assertNull(openRequest(listOf(export1), DataRequestKind.Export))
    }

    @Test
    fun statusLine() {
        val utc = TimeZone.UTC
        assertEquals(PrivacyTexts.sentOn("5 dez"), requestStatus(listOf(export1, export2), DataRequestKind.Export, utc))
        assertEquals(PrivacyTexts.handledOn("3 out"), requestStatus(listOf(export1), DataRequestKind.Export, utc))
        assertNull(requestStatus(listOf(export1), DataRequestKind.Delete, utc))
    }

    @Test
    fun readsRowsFromTheServer() {
        val row = Json.parseToJsonElement("""{"kind":"delete","created_at":"2026-12-04T09:00:00+00:00","handled_at":null}""").jsonObject
        assertEquals(delete1, dataRequestOf(row))
        val unknown = Json.parseToJsonElement("""{"kind":"outro","created_at":"2026-12-04T09:00:00+00:00"}""").jsonObject
        assertNull(dataRequestOf(unknown))
    }

    @Test
    fun theRightsPointSaysWhereToAskForDeletion() {
        assertEquals(
            "Podes pedir uma cópia dos teus dados ou pedir para apagar a conta em «Privacidade e os teus dados», quando quiseres.",
            PrivacyTexts.CONSENT_POINTS.toMap().getValue("Os teus direitos"),
        )
    }
}
