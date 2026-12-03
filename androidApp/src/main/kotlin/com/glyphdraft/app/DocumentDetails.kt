package com.glyphdraft.app

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns

/** File name and size of a picked document as its provider reports them; either may be missing there. */
class DocumentDetails(val name: String, val size: Long?)

/** Asks the provider of [uri]; without a name there the last part of the address stands in, else [fallbackName]. */
fun ContentResolver.detailsOf(uri: Uri, fallbackName: String): DocumentDetails {
    var name: String? = null
    var size: Long? = null
    query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            name = cursor.getString(0)
            size = if (cursor.isNull(1)) null else cursor.getLong(1)
        }
    }
    return DocumentDetails(name ?: uri.lastPathSegment ?: fallbackName, size)
}
