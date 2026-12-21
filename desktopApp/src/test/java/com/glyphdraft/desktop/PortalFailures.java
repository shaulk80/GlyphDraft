package com.glyphdraft.desktop;

import io.github.vinceglb.filekit.dialogs.platform.xdg.XdgPortalResponseException;

/** In Java because the class is internal to FileKit in Kotlin. When FileKit renames it, this no longer compiles. */
final class PortalFailures {
    private PortalFailures() {
    }

    static RuntimeException response(int code) {
        return new XdgPortalResponseException(code);
    }
}
