package com.inutri

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume

fun androidPlatform(activity: FragmentActivity) =
    PlatformServices(AndroidDeviceLock(activity), PrefsFlagStore(activity), AndroidDocumentViewer(activity), AndroidReminders(activity))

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

    override var consentedVersion: String?
        get() = prefs.getString(CONSENTED_VERSION, null)
        set(value) = prefs.edit().putString(CONSENTED_VERSION, value).apply()

    private companion object {
        const val PASSWORD_PENDING = "password_pending"
        const val CONSENTED_VERSION = "consented_version"
    }
}

/**
 * Opens a document with the phone's viewer. The file is written to the app's private cache, handed over through
 * the FileProvider declared in androidApp (authority "<package>.documents"), and wiped on sign out.
 */
class AndroidDocumentViewer(private val activity: FragmentActivity) : DocumentViewer {
    private val folder get() = File(activity.cacheDir, "documents")

    override suspend fun open(fileName: String, mimeType: String, bytes: ByteArray): Boolean {
        val file = withContext(Dispatchers.IO) {
            folder.deleteRecursively()
            folder.mkdirs()
            File(folder, fileName).apply { writeBytes(bytes) }
        }
        val uri = FileProvider.getUriForFile(activity, "${activity.packageName}.documents", file)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, mimeType)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return try {
            activity.startActivity(intent)
            true
        } catch (e: ActivityNotFoundException) {
            false
        }
    }

    override fun clear() {
        folder.deleteRecursively()
    }
}
