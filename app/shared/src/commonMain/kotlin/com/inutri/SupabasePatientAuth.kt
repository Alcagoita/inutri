package com.inutri

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.OtpType
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

/** [PatientAuth] on Supabase Auth and the start_patient_session() database function. */
class SupabasePatientAuth(private val client: SupabaseClient) : PatientAuth {

    override suspend fun hasSession(): Boolean {
        val status = client.auth.sessionStatus.first { it !is SessionStatus.Initializing }
        return status !is SessionStatus.NotAuthenticated
    }

    override suspend fun signIn(email: String, password: String) = call {
        client.auth.signInWith(Email) {
            this.email = email
            this.password = password
        }
        Unit
    }

    override suspend fun sendRecoveryCode(email: String) = call {
        client.auth.resetPasswordForEmail(email)
        Unit
    }

    override suspend fun verifyCode(email: String, code: String, firstAccess: Boolean) = call {
        val type = if (firstAccess) OtpType.Email.INVITE else OtpType.Email.RECOVERY
        client.auth.verifyEmailOtp(type = type, email = email, token = code)
        Unit
    }

    override suspend fun setPassword(password: String) = call {
        client.auth.updateUser { this.password = password }
        Unit
    }

    override suspend fun startSession(): AccountState = call {
        accountStateOf(client.postgrest.rpc("start_patient_session").data)
    }

    override suspend fun signOut() {
        try {
            client.auth.signOut()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            client.auth.clearSession() // offline: forget the session on the phone anyway
        }
    }

    private suspend fun <T> call(block: suspend () -> T): T = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: RestException) {
        throw AuthException(failureOf(e.error, e.statusCode), e)
    } catch (e: Exception) {
        throw AuthException(AuthFailure.Network, e)
    }
}

/** The JSON text start_patient_session() returns, e.g. "active". */
fun accountStateOf(json: String): AccountState = when (json.trim().trim('"')) {
    "active" -> AccountState.Active
    "deactivated" -> AccountState.Deactivated
    else -> AccountState.None
}

/** Supabase Auth error codes → what the app tells the patient. Never reveals whether an account exists. */
fun failureOf(errorCode: String, statusCode: Int): AuthFailure = when {
    errorCode == "weak_password" -> AuthFailure.WeakPassword
    errorCode == "same_password" -> AuthFailure.SamePassword
    statusCode == 429 || errorCode.startsWith("over_") -> AuthFailure.TooManyRequests
    statusCode >= 500 -> AuthFailure.Network
    else -> AuthFailure.Rejected
}
