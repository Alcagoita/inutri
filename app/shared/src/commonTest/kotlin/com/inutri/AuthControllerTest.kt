package com.inutri

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Made-up accounts only. */
private class FakeAuth : PatientAuth {
    var session = false
    var account = AccountState.Active
    var failNext: AuthFailure? = null
    var startFailure: AuthFailure? = null
    val calls = mutableListOf<String>()

    private fun step(name: String) {
        calls += name
        failNext?.let { failNext = null; throw AuthException(it) }
    }

    override suspend fun hasSession() = session
    override suspend fun signIn(email: String, password: String) { step("signIn $email"); session = true }
    override suspend fun sendRecoveryCode(email: String) = step("recovery $email")
    override suspend fun verifyCode(email: String, code: String, firstAccess: Boolean) {
        step("verify ${if (firstAccess) "invite" else "recovery"} $email $code"); session = true
    }
    override suspend fun setPassword(password: String) = step("setPassword")
    override suspend fun startSession(): AccountState {
        calls += "startSession"
        startFailure?.let { throw AuthException(it) }
        return account
    }
    override suspend fun signOut() { calls += "signOut"; session = false }
}

private class FakeLock(var result: UnlockResult = UnlockResult.Unlocked) : DeviceLock {
    var asked = 0
    override suspend fun unlock(reason: String): UnlockResult { asked++; return result }
}

private class FakeFlags : FlagStore {
    override var passwordPending = false
    override var consentedVersion: String? = null
}

class AuthControllerTest {
    private val auth = FakeAuth()
    private val lock = FakeLock()
    private val flags = FakeFlags()
    private val controller = AuthController(auth, lock, flags)
    private val state get() = controller.state.value

    // --- Opening the app ---------------------------------------------------

    @Test
    fun noSessionOpensLogin() = runTest {
        controller.start()
        assertEquals(Screen.Login, state.screen)
        assertEquals(0, lock.asked)
    }

    @Test
    fun keptSessionAsksForTheDeviceLockThenEnters() = runTest {
        auth.session = true
        controller.start()
        assertEquals(1, lock.asked)
        assertEquals(Screen.Home, state.screen)
        assertTrue("startSession" in auth.calls)
    }

    @Test
    fun cancelledDeviceLockStaysLocked() = runTest {
        auth.session = true
        lock.result = UnlockResult.Failed
        controller.start()
        assertEquals(Screen.Locked, state.screen)
        assertEquals(Texts.UNLOCK_FAILED, state.notice?.text)
        assertFalse("startSession" in auth.calls)

        lock.result = UnlockResult.Unlocked
        controller.unlock()
        assertEquals(Screen.Home, state.screen)
    }

    @Test
    fun offlineOnOpenStillEnters() = runTest {
        auth.session = true
        auth.startFailure = AuthFailure.Network
        controller.start()
        assertEquals(Screen.Home, state.screen)
    }

    @Test
    fun expiredKeptSessionGoesBackToLogin() = runTest {
        auth.session = true
        auth.startFailure = AuthFailure.Rejected
        controller.start()
        assertEquals(Screen.Login, state.screen)
        assertTrue("signOut" in auth.calls)
    }

    @Test
    fun deactivatedOnOpenIsSignedOut() = runTest {
        auth.session = true
        auth.account = AccountState.Deactivated
        controller.start()
        assertEquals(Screen.Login, state.screen)
        assertEquals(Texts.DEACTIVATED, state.notice?.text)
        assertFalse(auth.session)
    }

    @Test
    fun abandonedCodeSessionIsNotKept() = runTest {
        auth.session = true
        flags.passwordPending = true
        controller.start()
        assertEquals(Screen.Login, state.screen)
        assertEquals(0, lock.asked)
        assertFalse(auth.session)
        assertFalse(flags.passwordPending)
    }

    @Test
    fun noServerConfigured() = runTest {
        val offline = AuthController(null, lock, flags)
        offline.start()
        assertEquals(Screen.Login, offline.state.value.screen)
        assertEquals(Texts.NOT_CONFIGURED, offline.state.value.notice?.text)
    }

    // --- Login ---------------------------------------------------------------

    @Test
    fun loginEntersAnActivePatient() = runTest {
        controller.start()
        controller.signIn("  ana.m@exemplo.pt ", "uma-palavra-longa")
        assertEquals(listOf("signIn ana.m@exemplo.pt", "startSession"), auth.calls)
        assertEquals(Screen.Home, state.screen)
        assertFalse(state.busy)
    }

    @Test
    fun wrongPasswordSaysSoWithoutSayingWhetherTheAccountExists() = runTest {
        controller.start()
        auth.failNext = AuthFailure.Rejected
        controller.signIn("ana.m@exemplo.pt", "errada-errada")
        assertEquals(Screen.Login, state.screen)
        assertEquals(Texts.WRONG_LOGIN, state.notice?.text)
        assertTrue(state.notice!!.problem)
    }

    @Test
    fun loginChecksTheFieldsFirst() = runTest {
        controller.start()
        controller.signIn("", "x")
        assertEquals(Texts.EMAIL_EMPTY, state.notice?.text)
        controller.signIn("ana.m@", "x")
        assertEquals(Texts.EMAIL_SHAPE, state.notice?.text)
        controller.signIn("ana.m@exemplo.pt", "")
        assertEquals(Texts.PASSWORD_EMPTY, state.notice?.text)
        assertTrue(auth.calls.isEmpty())
    }

    @Test
    fun deactivatedPatientCannotGetIn() = runTest {
        controller.start()
        auth.account = AccountState.Deactivated
        controller.signIn("carla.s@exemplo.pt", "uma-palavra-longa")
        assertEquals(Screen.Login, state.screen)
        assertEquals(Texts.DEACTIVATED, state.notice?.text)
        assertFalse(auth.session)
    }

    @Test
    fun someoneWhoIsNotAPatientIsToldTheProfessionalCreatesAccounts() = runTest {
        controller.start()
        auth.account = AccountState.None
        controller.signIn("prof.a@exemplo.pt", "uma-palavra-longa")
        assertEquals(Screen.Login, state.screen)
        assertEquals(Texts.NOT_A_PATIENT, state.notice?.text)
        assertFalse(auth.session)
    }

    @Test
    fun networkProblemIsExplained() = runTest {
        controller.start()
        auth.failNext = AuthFailure.Network
        controller.signIn("ana.m@exemplo.pt", "uma-palavra-longa")
        assertEquals(Texts.NETWORK, state.notice?.text)
    }

    // --- First access with the invite code -----------------------------------

    @Test
    fun firstAccessSetsThePasswordInTheAppAndActivates() = runTest {
        controller.start()
        controller.openFirstAccess("ana.m@exemplo.pt")
        assertEquals(Screen.InviteCode, state.screen)
        assertEquals("ana.m@exemplo.pt", state.email)

        controller.verifyInvite("ana.m@exemplo.pt", "123 456")
        assertEquals(Screen.NewPassword(firstAccess = true), state.screen)
        assertTrue(flags.passwordPending)

        controller.setPassword("uma-palavra-longa", "uma-palavra-longa")
        assertEquals(
            listOf("verify invite ana.m@exemplo.pt 123456", "setPassword", "startSession"),
            auth.calls,
        )
        assertEquals(Screen.Home, state.screen)
        assertFalse(flags.passwordPending)
    }

    @Test
    fun wrongOrExpiredInviteCode() = runTest {
        controller.start()
        controller.openFirstAccess()
        auth.failNext = AuthFailure.Rejected
        controller.verifyInvite("ana.m@exemplo.pt", "000000")
        assertEquals(Screen.InviteCode, state.screen)
        assertEquals(Texts.INVITE_CODE_REJECTED, state.notice?.text)
        assertFalse(flags.passwordPending)
    }

    @Test
    fun inviteCodeMustHaveSixDigits() = runTest {
        controller.start()
        controller.openFirstAccess()
        controller.verifyInvite("ana.m@exemplo.pt", "12345")
        assertEquals(Texts.CODE_SHAPE, state.notice?.text)
        controller.verifyInvite("ana.m@exemplo.pt", "12a456")
        assertEquals(Texts.CODE_SHAPE, state.notice?.text)
        assertTrue(auth.calls.isEmpty())
    }

    @Test
    fun newPasswordRules() = runTest {
        controller.start()
        controller.openFirstAccess()
        controller.verifyInvite("ana.m@exemplo.pt", "123456")
        controller.setPassword("curta", "curta")
        assertEquals(Texts.PASSWORD_SHORT, state.notice?.text)
        controller.setPassword("uma-palavra-longa", "uma-palavra-outra")
        assertEquals(Texts.PASSWORD_MISMATCH, state.notice?.text)
        auth.failNext = AuthFailure.WeakPassword
        controller.setPassword("1234567890", "1234567890")
        assertEquals(Texts.WEAK_PASSWORD, state.notice?.text)
        assertEquals(Screen.NewPassword(firstAccess = true), state.screen)
        assertTrue(flags.passwordPending)
    }

    @Test
    fun cancellingTheNewPasswordEndsTheCodeSession() = runTest {
        controller.start()
        controller.openFirstAccess()
        controller.verifyInvite("ana.m@exemplo.pt", "123456")
        controller.cancelNewPassword()
        assertEquals(Screen.Login, state.screen)
        assertFalse(auth.session)
        assertFalse(flags.passwordPending)
    }

    // --- Password recovery ---------------------------------------------------

    @Test
    fun recoverySendsACodeAndSetsANewPasswordInTheApp() = runTest {
        controller.start()
        controller.openRecovery("ana.m@exemplo.pt")
        assertEquals(Screen.RecoveryEmail, state.screen)
        controller.sendRecoveryCode("ana.m@exemplo.pt")
        assertEquals(Screen.RecoveryCode, state.screen)
        assertEquals(Texts.RECOVERY_SENT, state.notice?.text)
        assertFalse(state.notice!!.problem)

        controller.verifyRecovery("654321")
        assertEquals(Screen.NewPassword(firstAccess = false), state.screen)
        controller.setPassword("outra-palavra-longa", "outra-palavra-longa")
        assertEquals(
            listOf("recovery ana.m@exemplo.pt", "verify recovery ana.m@exemplo.pt 654321", "setPassword", "startSession"),
            auth.calls,
        )
        assertEquals(Screen.Home, state.screen)
    }

    @Test
    fun wrongOrExpiredRecoveryCode() = runTest {
        controller.start()
        controller.openRecovery()
        controller.sendRecoveryCode("ana.m@exemplo.pt")
        auth.failNext = AuthFailure.Rejected
        controller.verifyRecovery("111111")
        assertEquals(Screen.RecoveryCode, state.screen)
        assertEquals(Texts.RECOVERY_CODE_REJECTED, state.notice?.text)
    }

    @Test
    fun samePasswordOnRecovery() = runTest {
        controller.start()
        controller.openRecovery()
        controller.sendRecoveryCode("ana.m@exemplo.pt")
        controller.verifyRecovery("111111")
        auth.failNext = AuthFailure.SamePassword
        controller.setPassword("uma-palavra-longa", "uma-palavra-longa")
        assertEquals(Texts.SAME_PASSWORD, state.notice?.text)
    }

    @Test
    fun tooManyRecoveryRequests() = runTest {
        controller.start()
        controller.openRecovery()
        auth.failNext = AuthFailure.TooManyRequests
        controller.sendRecoveryCode("ana.m@exemplo.pt")
        assertEquals(Screen.RecoveryEmail, state.screen)
        assertEquals(Texts.TOO_MANY, state.notice?.text)
    }

    // --- Signing out ---------------------------------------------------------

    @Test
    fun signOutEndsTheSession() = runTest {
        controller.start()
        controller.signIn("ana.m@exemplo.pt", "uma-palavra-longa")
        controller.signOut()
        assertEquals(Screen.Login, state.screen)
        assertFalse(auth.session)
        assertEquals(Texts.SIGNED_OUT, state.notice?.text)
    }

    @Test
    fun goingBackClearsTheMessage() = runTest {
        controller.start()
        controller.openRecovery()
        controller.sendRecoveryCode("")
        assertEquals(Texts.EMAIL_EMPTY, state.notice?.text)
        controller.backToLogin()
        assertNull(state.notice)
    }
}

class AuthRulesTest {
    @Test
    fun accountStateFromTheDatabase() {
        assertEquals(AccountState.Active, accountStateOf("\"active\""))
        assertEquals(AccountState.Deactivated, accountStateOf(" \"deactivated\"\n"))
        assertEquals(AccountState.None, accountStateOf("\"none\""))
        assertEquals(AccountState.None, accountStateOf("null"))
    }

    @Test
    fun supabaseErrorsBecomePlainMessages() {
        assertEquals(AuthFailure.Rejected, failureOf("invalid_credentials", 400))
        assertEquals(AuthFailure.Rejected, failureOf("otp_expired", 403))
        assertEquals(AuthFailure.WeakPassword, failureOf("weak_password", 422))
        assertEquals(AuthFailure.SamePassword, failureOf("same_password", 422))
        assertEquals(AuthFailure.TooManyRequests, failureOf("over_email_send_rate_limit", 429))
        assertEquals(AuthFailure.TooManyRequests, failureOf("over_request_rate_limit", 400))
        assertEquals(AuthFailure.Network, failureOf("unexpected_failure", 500))
    }

    @Test
    fun rejectedMessageDependsOnTheScreen() {
        assertEquals(Texts.WRONG_LOGIN, AuthController.messageFor(AuthFailure.Rejected, Screen.Login))
        assertEquals(Texts.INVITE_CODE_REJECTED, AuthController.messageFor(AuthFailure.Rejected, Screen.InviteCode))
        assertEquals(Texts.RECOVERY_CODE_REJECTED, AuthController.messageFor(AuthFailure.Rejected, Screen.RecoveryCode))
    }

    @Test
    fun fieldChecks() {
        assertNull(emailProblem(" ana.m@exemplo.pt "))
        assertEquals(Texts.EMAIL_SHAPE, emailProblem("ana.m exemplo.pt"))
        assertNull(codeProblem(" 123 456 "))
        assertEquals(Texts.CODE_SHAPE, codeProblem("1234567"))
        assertNull(passwordProblem("0123456789", "0123456789"))
        assertEquals(Texts.PASSWORD_SHORT, passwordProblem("012345678", "012345678"))
    }
}
