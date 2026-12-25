package com.glyphdraft.engine.keys

import com.glyphdraft.engine.log.FileLog

/** The [KeyProtection] of this computer: DPAPI on Windows; elsewhere the permissions of the file only (decision 0069). */
fun desktopKeyProtection(log: FileLog, osName: String = System.getProperty("os.name")): KeyProtection {
    val files = OwnerOnlyKeyProtection(log)
    if (osName.startsWith("Windows", ignoreCase = true)) {
        return DpapiKeyProtection(files)
    }

    return files
}
