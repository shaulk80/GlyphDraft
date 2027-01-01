package com.glyphdraft.engine.recording

import com.sun.jna.Library
import com.sun.jna.Memory
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.platform.win32.Advapi32Util
import com.sun.jna.platform.win32.Win32Exception
import com.sun.jna.platform.win32.WinReg
import com.sun.jna.ptr.IntByReference
import javax.sound.sampled.AudioSystem

/** What the system knows about the microphone and `javax.sound` does not tell. */
interface MicrophoneSettings {
    /** True when the system keeps the microphone from this app. An app may then get silence instead of an error. */
    fun isBlocked(): Boolean

    /** The name of the default microphone, or null when it is not known. */
    fun defaultName(): String?

    companion object {
        fun ofThisSystem(log: (String, Throwable?) -> Unit): MicrophoneSettings {
            if (System.getProperty("os.name").startsWith("Windows", ignoreCase = true)) {
                return WindowsMicrophoneSettings(log)
            }

            return UnknownMicrophoneSettings
        }
    }
}

/** For Linux, where a desktop program is not kept from the microphone and has no simple way to its name. */
internal object UnknownMicrophoneSettings : MicrophoneSettings {
    override fun isBlocked(): Boolean = false

    override fun defaultName(): String? = null
}

/** Reads the privacy settings of Windows from the registry and the name of the default microphone from `winmm`. */
internal class WindowsMicrophoneSettings(private val log: (String, Throwable?) -> Unit) : MicrophoneSettings {
    override fun isBlocked(): Boolean =
        asked(otherwise = false) {
            // For the whole computer, for all apps of the user, and for those that are not from the Store.
            isDenied(WinReg.HKEY_LOCAL_MACHINE, CONSENT) ||
                isDenied(WinReg.HKEY_CURRENT_USER, CONSENT) ||
                isDenied(WinReg.HKEY_CURRENT_USER, "$CONSENT\\NonPackaged")
        }

    override fun defaultName(): String? =
        asked(otherwise = null) {
            val sound = Native.load("winmm", WinMm::class.java)
            val device = IntByReference()
            val capabilities = Memory(CAPABILITIES_SIZE.toLong())
            val found =
                sound.waveInMessage(Pointer.createConstant(WAVE_MAPPER), GET_PREFERRED, device, IntByReference()) == 0 &&
                    device.value >= 0 &&
                    sound.waveInGetDevCapsW(Pointer.createConstant(device.value), capabilities, CAPABILITIES_SIZE) == 0

            if (found) whole(capabilities.getWideString(NAME_AT)) else null
        }

    /** Older versions of Windows do not have these settings, and then nothing is denied. */
    private fun isDenied(root: WinReg.HKEY, key: String): Boolean =
        Advapi32Util.registryValueExists(root, key, VALUE) && Advapi32Util.registryGetStringValue(root, key, VALUE) == DENIED

    /** `winmm` cuts a name off after 31 characters; `javax.sound` has the whole of it, but not which one is the default. */
    private fun whole(name: String): String =
        AudioSystem.getMixerInfo().map { it.name }.firstOrNull { it.startsWith(name) } ?: name

    /** Neither answer is worth failing for: without them the recording works all the same. */
    private fun <T> asked(otherwise: T, question: () -> T): T =
        try {
            question()
        } catch (e: Win32Exception) {
            log("Windows does not tell about the microphone", e)
            otherwise
        } catch (e: LinkageError) {
            log("JNA cannot ask about the microphone", e)
            otherwise
        }

    /** The functions of `winmm.dll` that are needed, with their names there. */
    @Suppress("FunctionName")
    private interface WinMm : Library {
        fun waveInMessage(device: Pointer, message: Int, first: IntByReference, second: IntByReference): Int

        fun waveInGetDevCapsW(device: Pointer, capabilities: Pointer, size: Int): Int
    }

    private companion object {
        const val CONSENT = "SOFTWARE\\Microsoft\\Windows\\CurrentVersion\\CapabilityAccessManager\\ConsentStore\\microphone"
        const val VALUE = "Value"
        const val DENIED = "Deny"

        const val WAVE_MAPPER = -1

        /** `DRVM_MAPPER_PREFERRED_GET`: which device is the default. */
        const val GET_PREFERRED = 0x2015

        /** `WAVEINCAPSW`: two ids and a version, 8 bytes, then the name (32 characters), the formats and the channels. */
        const val CAPABILITIES_SIZE = 80
        const val NAME_AT = 8L
    }
}
