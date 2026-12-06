package com.glyphdraft.app

/** Where the camera permission stands, and so what the camera screen shows. */
enum class CameraAccess {
    /** Not asked yet in this visit: the system dialog is about to open. */
    Asking,

    /** The user said no, but Android will ask again: explain why the camera is needed, then ask. */
    Rationale,

    /** The user said no and Android will not show the dialog again: only the app settings can grant it. */
    Blocked,

    Granted,
}

/**
 * The state after the system dialog was answered with "no". Android reports `shouldShowRequestPermissionRationale`
 * as true after the first refusal and as false after a refusal that is final ("Don't allow" twice, or "Don't ask
 * again"), so false after a request means that asking again does nothing.
 */
fun accessAfterDenial(shouldShowRationale: Boolean): CameraAccess {
    if (shouldShowRationale) {
        return CameraAccess.Rationale
    }

    return CameraAccess.Blocked
}
