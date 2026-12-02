package com.inutri

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

fun androidPlatform(activity: FragmentActivity) = PlatformServices(AndroidDeviceLock(activity), PrefsFlagStore(activity))

/** Fingerprint, face or the phone's PIN/pattern/password (BiometricPrompt). */
class AndroidDeviceLock(private val activity: FragmentActivity) : DeviceLock {
    private val allowed = BIOMETRIC_WEAK or DEVICE_CREDENTIAL

    override suspend fun unlock(reason: String): UnlockResult {
        if (BiometricManager.from(activity).canAuthenticate(allowed) != BiometricManager.BIOMETRIC_SUCCESS) {
            return UnlockResult.NotAvailable
        }
        return suspendCancellableCoroutine { continuation ->
            val prompt = BiometricPrompt(
                activity,
                ContextCompat.getMainExecutor(activity),
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        if (continuation.isActive) continuation.resume(UnlockResult.Unlocked)
                    }

                    // onAuthenticationFailed is one wrong try: the prompt stays open for another.
                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                        if (continuation.isActive) continuation.resume(UnlockResult.Failed)
                    }
                },
            )
            val info = BiometricPrompt.PromptInfo.Builder()
                .setTitle(reason)
                .setAllowedAuthenticators(allowed)
                .build()
            prompt.authenticate(info)
            continuation.invokeOnCancellation { prompt.cancelAuthentication() }
        }
    }
}

class PrefsFlagStore(context: Context) : FlagStore {
    private val prefs = context.getSharedPreferences("inutri_auth", Context.MODE_PRIVATE)

    override var passwordPending: Boolean
        get() = prefs.getBoolean(PASSWORD_PENDING, false)
        set(value) = prefs.edit().putBoolean(PASSWORD_PENDING, value).apply()

    private companion object {
        const val PASSWORD_PENDING = "password_pending"
    }
}
