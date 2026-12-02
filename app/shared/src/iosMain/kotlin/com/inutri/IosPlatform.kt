package com.inutri

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.Foundation.NSError
import platform.Foundation.NSUserDefaults
import platform.LocalAuthentication.LAContext
import platform.LocalAuthentication.LAPolicyDeviceOwnerAuthentication
import kotlin.coroutines.resume

fun iosPlatform() = PlatformServices(IosDeviceLock(), DefaultsFlagStore())

/** Face ID, Touch ID or the phone code (LAPolicyDeviceOwnerAuthentication). */
@OptIn(ExperimentalForeignApi::class)
class IosDeviceLock : DeviceLock {
    override suspend fun unlock(reason: String): UnlockResult {
        val context = LAContext()
        val available = memScoped {
            val error = alloc<ObjCObjectVar<NSError?>>()
            context.canEvaluatePolicy(LAPolicyDeviceOwnerAuthentication, error.ptr)
        }
        if (!available) return UnlockResult.NotAvailable
        return suspendCancellableCoroutine { continuation ->
            context.evaluatePolicy(LAPolicyDeviceOwnerAuthentication, reason) { success, _ ->
                if (continuation.isActive) continuation.resume(if (success) UnlockResult.Unlocked else UnlockResult.Failed)
            }
            continuation.invokeOnCancellation { context.invalidate() }
        }
    }
}

class DefaultsFlagStore : FlagStore {
    private val defaults = NSUserDefaults.standardUserDefaults

    override var passwordPending: Boolean
        get() = defaults.boolForKey(PASSWORD_PENDING)
        set(value) = defaults.setBool(value, PASSWORD_PENDING)

    private companion object {
        const val PASSWORD_PENDING = "inutri_password_pending"
    }
}
