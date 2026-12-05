package com.inutri

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * The patient's sign-in (INU-15): login, first access with the invite code, password recovery with a code,
 * the kept session behind Face ID / fingerprint / phone code, and the account state check.
 * [auth] is null when this build has no server configured.
 */
class AuthController(
    private val auth: PatientAuth?,
    private val lock: DeviceLock,
    private val flags: FlagStore,
    /** Consent on first access (INU-22); null when this build has no server. */
    private val privacy: PrivacyRepository? = null,
) {
    private val _state = MutableStateFlow(AuthUiState())
    val state: StateFlow<AuthUiState> = _state.asStateFlow()

    /** On app open. */
    suspend fun start() {
        if (auth == null) return show(Screen.Login, Notice(Texts.NOT_CONFIGURED, problem = true))
        if (!auth.hasSession()) return show(Screen.Login)
        if (flags.passwordPending) {
            // A code was accepted but no password was chosen: don't keep that session.
            endSession()
            return show(Screen.Login)
        }
        show(Screen.Locked)
        unlock()
    }

    suspend fun unlock() {
        val auth = auth ?: return
        when (lock.unlock(Texts.UNLOCK_REASON)) {
            UnlockResult.Failed -> show(Screen.Locked, Notice(Texts.UNLOCK_FAILED, problem = true))
            // A phone with no lock set up can't ask; the account check still runs.
            UnlockResult.Unlocked, UnlockResult.NotAvailable -> busy {
                val account = try {
                    auth.startSession()
                } catch (e: AuthException) {
                    when (e.failure) {
                        // Offline on open: she was active when she signed in; row-level security still guards the data.
                        AuthFailure.Network -> AccountState.Active
                        // The kept session is no longer valid: sign in again.
                        AuthFailure.Rejected -> {
                            endSession()
                            return@busy show(Screen.Login)
                        }
                        else -> throw e
                    }
                }
                enter(account)
            }
        }
    }

    suspend fun signIn(email: String, password: String) {
        val auth = auth ?: return
        emailProblem(email)?.let { return problem(it, email) }
        if (password.isEmpty()) return problem(Texts.PASSWORD_EMPTY, email)
        busy(email) {
            auth.signIn(cleanEmail(email), password)
            flags.passwordPending = false
            enter(auth.startSession())
        }
    }

    fun openFirstAccess(email: String = _state.value.email) = show(Screen.InviteCode, email = email)

    fun openRecovery(email: String = _state.value.email) = show(Screen.RecoveryEmail, email = email)

    fun backToLogin() = show(Screen.Login)

    suspend fun verifyInvite(email: String, code: String) {
        val auth = auth ?: return
        emailProblem(email)?.let { return problem(it, email) }
        codeProblem(code)?.let { return problem(it, email) }
        busy(email) {
            verifyKeepingFlag { auth.verifyCode(cleanEmail(email), cleanCode(code), firstAccess = true) }
            show(Screen.NewPassword(firstAccess = true))
        }
    }

    suspend fun sendRecoveryCode(email: String) {
        val auth = auth ?: return
        emailProblem(email)?.let { return problem(it, email) }
        busy(email) {
            auth.sendRecoveryCode(cleanEmail(email))
            show(Screen.RecoveryCode, Notice(Texts.RECOVERY_SENT, problem = false), cleanEmail(email))
        }
    }

    suspend fun verifyRecovery(code: String) {
        val auth = auth ?: return
        codeProblem(code)?.let { return problem(it) }
        busy {
            verifyKeepingFlag { auth.verifyCode(_state.value.email, cleanCode(code), firstAccess = false) }
            show(Screen.NewPassword(firstAccess = false))
        }
    }

    suspend fun setPassword(password: String, confirmation: String) {
        val auth = auth ?: return
        passwordProblem(password, confirmation)?.let { return problem(it) }
        busy {
            auth.setPassword(password)
            flags.passwordPending = false
            enter(auth.startSession())
        }
    }

    /** Leaves the new-password screen without choosing one: the code's session is not kept. */
    suspend fun cancelNewPassword() {
        endSession()
        show(Screen.Login)
    }

    /** "Continuar" on the consent screen: records her consent in the app, then opens the app. */
    suspend fun giveConsent(agreed: Boolean) {
        val privacy = privacy ?: return show(Screen.Home)
        if (!agreed) return problem(PrivacyTexts.MUST_AGREE)
        busy {
            try {
                privacy.giveAppConsent(CONSENT_VERSION)
            } catch (e: PrivacyException) {
                return@busy problem(PrivacyTexts.CONSENT_FAILED)
            }
            flags.consentedVersion = CONSENT_VERSION
            show(Screen.Home)
        }
    }

    suspend fun signOut() {
        endSession()
        show(Screen.Login, Notice(Texts.SIGNED_OUT, problem = false))
    }

    /** Lets in only an active patient; anyone else is signed out with a message. */
    private suspend fun enter(account: AccountState) {
        when (account) {
            AccountState.Active -> show(if (needsConsent()) Screen.Consent else Screen.Home)
            AccountState.Deactivated -> {
                endSession()
                show(Screen.Login, Notice(Texts.DEACTIVATED, problem = true))
            }
            AccountState.None -> {
                endSession()
                show(Screen.Login, Notice(Texts.NOT_A_PATIENT, problem = true))
            }
        }
    }

    /**
     * No app use without her consent in the app to the current text (docs/modelo-de-dados.md, consents).
     * Offline, the phone remembers the version she accepted, so she can still open the app.
     */
    private suspend fun needsConsent(): Boolean {
        val privacy = privacy ?: return false
        return try {
            val given = privacy.hasAppConsent(CONSENT_VERSION)
            flags.consentedVersion = if (given) CONSENT_VERSION else null
            !given
        } catch (e: PrivacyException) {
            flags.consentedVersion != CONSENT_VERSION
        }
    }

    /** Marks the password as pending before the code is checked, so a session from it never outlives an abandoned flow. */
    private suspend fun verifyKeepingFlag(verify: suspend () -> Unit) {
        flags.passwordPending = true
        try {
            verify()
        } catch (e: Exception) {
            flags.passwordPending = false
            throw e
        }
    }

    private suspend fun endSession() {
        flags.passwordPending = false
        flags.consentedVersion = null
        try {
            auth?.signOut()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // signOut already clears the phone's copy; nothing else to do.
        }
    }

    /** Runs [block] with the busy flag on; a failure stays on the same screen with its message. */
    private suspend fun busy(email: String = _state.value.email, block: suspend () -> Unit) {
        _state.update { it.copy(busy = true, notice = null, email = cleanEmail(email)) }
        try {
            block()
        } catch (e: AuthException) {
            problem(messageFor(e.failure, _state.value.screen))
        } finally {
            _state.update { it.copy(busy = false) }
        }
    }

    private fun show(screen: Screen, notice: Notice? = null, email: String = _state.value.email) {
        _state.update { it.copy(screen = screen, notice = notice, email = cleanEmail(email)) }
    }

    private fun problem(text: String, email: String = _state.value.email) {
        _state.update { it.copy(notice = Notice(text, problem = true), email = cleanEmail(email)) }
    }

    companion object {
        fun messageFor(failure: AuthFailure, screen: Screen): String = when (failure) {
            AuthFailure.Network -> Texts.NETWORK
            AuthFailure.TooManyRequests -> Texts.TOO_MANY
            AuthFailure.WeakPassword -> Texts.WEAK_PASSWORD
            AuthFailure.SamePassword -> Texts.SAME_PASSWORD
            AuthFailure.Rejected -> when (screen) {
                Screen.InviteCode -> Texts.INVITE_CODE_REJECTED
                Screen.RecoveryCode -> Texts.RECOVERY_CODE_REJECTED
                else -> Texts.WRONG_LOGIN
            }
        }
    }
}
