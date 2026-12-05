package com.inutri

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSData
import platform.Foundation.NSError
import platform.Foundation.NSFileManager
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.NSUserDefaults
import platform.Foundation.create
import platform.Foundation.writeToURL
import platform.UIKit.UIApplication
import platform.UIKit.UIDocumentInteractionController
import platform.UIKit.UIDocumentInteractionControllerDelegateProtocol
import platform.UIKit.UIViewController
import platform.darwin.NSObject
import platform.LocalAuthentication.LAContext
import platform.LocalAuthentication.LAPolicyDeviceOwnerAuthentication
import kotlin.coroutines.resume

fun iosPlatform() = PlatformServices(IosDeviceLock(), DefaultsFlagStore(), IosDocumentViewer(), IosReminders())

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

    override var consentedVersion: String?
        get() = defaults.stringForKey(CONSENTED_VERSION)
        set(value) = if (value == null) defaults.removeObjectForKey(CONSENTED_VERSION) else defaults.setObject(value, CONSENTED_VERSION)

    private companion object {
        const val PASSWORD_PENDING = "inutri_password_pending"
        const val CONSENTED_VERSION = "inutri_consented_version"
    }
}

/**
 * Opens a document in the system preview (Quick Look, inside the app). The file is written to the app's
 * temporary folder and wiped on sign out.
 */
@OptIn(ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)
class IosDocumentViewer : DocumentViewer {
    private val folder = NSTemporaryDirectory() + "documents/"

    // Kept while the preview is on screen: UIKit holds the delegate weakly.
    private var controller: UIDocumentInteractionController? = null
    private var delegate: PreviewDelegate? = null

    override suspend fun open(fileName: String, mimeType: String, bytes: ByteArray): Boolean {
        clear()
        if (bytes.isEmpty()) return false
        NSFileManager.defaultManager.createDirectoryAtPath(folder, withIntermediateDirectories = true, attributes = null, error = null)
        val url = NSURL.fileURLWithPath(folder + fileName)
        val data = bytes.usePinned { pinned -> NSData.create(bytes = pinned.addressOf(0), length = bytes.size.toULong()) }
        if (!data.writeToURL(url, atomically = true)) return false
        val root = UIApplication.sharedApplication.keyWindow?.rootViewController ?: return false
        val top = generateSequence(root) { it.presentedViewController }.last()
        val preview = UIDocumentInteractionController.interactionControllerWithURL(url)
        val previewDelegate = PreviewDelegate(top)
        preview.delegate = previewDelegate
        controller = preview
        delegate = previewDelegate
        return preview.presentPreviewAnimated(true)
    }

    override fun clear() {
        NSFileManager.defaultManager.removeItemAtPath(folder, error = null)
    }
}

private class PreviewDelegate(private val host: UIViewController) : NSObject(), UIDocumentInteractionControllerDelegateProtocol {
    override fun documentInteractionControllerViewControllerForPreview(controller: UIDocumentInteractionController): UIViewController = host
}
