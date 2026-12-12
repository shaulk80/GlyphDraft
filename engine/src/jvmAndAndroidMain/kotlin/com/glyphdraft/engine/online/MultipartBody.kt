package com.glyphdraft.engine.online

import java.io.ByteArrayOutputStream
import java.util.UUID

/**
 * A `multipart/form-data` request body: named text [fields], a name may come more than once, and one file. The names,
 * the values and the file name are the app's own, never the user's, so nothing in them has to be escaped.
 */
internal class MultipartBody(
    fields: List<Pair<String, String>>,
    fileField: String,
    fileName: String,
    fileType: String,
    file: ByteArray,
) {
    private val boundary = "glyphdraft-${UUID.randomUUID()}"

    val contentType: String = "multipart/form-data; boundary=$boundary"

    val bytes: ByteArray =
        ByteArrayOutputStream()
            .apply {
                fields.forEach { (name, value) ->
                    text("--$boundary\r\nContent-Disposition: form-data; name=\"$name\"\r\n\r\n$value\r\n")
                }
                text("--$boundary\r\nContent-Disposition: form-data; name=\"$fileField\"; filename=\"$fileName\"\r\n")
                text("Content-Type: $fileType\r\n\r\n")
                write(file)
                text("\r\n--$boundary--\r\n")
            }.toByteArray()

    private fun ByteArrayOutputStream.text(text: String) {
        write(text.toByteArray(Charsets.UTF_8))
    }
}
