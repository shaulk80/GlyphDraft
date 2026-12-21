package com.glyphdraft.core

/**
 * An image handed to an engine: platform-neutral, just the file name and its encoded bytes (PNG, JPEG, ...), and how
 * the user turned it: [quarterTurns] of 90 degrees clockwise (0 to 3), after the orientation that the file itself gives.
 */
class ImageInput(val name: String, val bytes: ByteArray, val quarterTurns: Int = 0) {
    /** The same file, turned by 90 degrees clockwise. */
    fun turned(): ImageInput = ImageInput(name, bytes, (quarterTurns + 1) % FULL_TURN)

    /** True when [other] is the same file, turned or not. */
    fun isSameFileAs(other: ImageInput): Boolean = bytes === other.bytes

    override fun toString(): String = "ImageInput(name=$name, size=${bytes.size}, quarterTurns=$quarterTurns)"

    companion object {
        private const val FULL_TURN = 4
        private const val BYTES_PER_MB = 1024L * 1024L

        /** Largest image the app reads into memory. */
        const val MAX_BYTES = 50L * BYTES_PER_MB

        fun tooLargeMessage(name: String, size: Long): String =
            "The file $name is too large (${size / BYTES_PER_MB} MB; the limit is ${MAX_BYTES / BYTES_PER_MB} MB)."
    }
}
