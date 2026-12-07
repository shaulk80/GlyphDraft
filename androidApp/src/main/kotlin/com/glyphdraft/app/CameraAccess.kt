package com.glyphdraft.app

/** Where the camera permission stands, and so what the camera screen shows. */
enum class CameraAccess {
    /** Not asked yet in this visit: the system dialog is about to open. */
    Asking,

    /** The user said no, but Android will ask again: explain why the camera is needed, then ask. */
    Rationale,

    /** The user said no and Android will not show the dialog again: only the app settings can grant it. */
    Blocked,

    /**
     * No access, and it cannot be told whether Android would ask again: the dialog was closed without an answer, or it
     * did not appear because of an earlier refusal for good. The screen offers both ways.
     */
    Unclear,

    Granted,
}

/**
 * The state after a request that did not grant the camera, from `shouldShowRequestPermissionRationale` before the
 * request ([explainedBefore]) and after it ([explainsNow]). It is true while the user has refused and can still be
 * asked. It is false both before any refusal and after a final one ("Don't allow" twice, or "Don't ask again"), and a
 * dialog that is closed without an answer changes nothing. So only the step from true to false shows a final refusal.
 */
fun accessAfterDenial(explainedBefore: Boolean, explainsNow: Boolean): CameraAccess {
    if (explainsNow) {
        return CameraAccess.Rationale
    }

    if (explainedBefore) {
        return CameraAccess.Blocked
    }

    return CameraAccess.Unclear
}
