package com.glyphdraft.engine.ocr.photos

import com.glyphdraft.core.Outcome
import com.glyphdraft.engine.ocr.AwtImageDecoder
import com.glyphdraft.engine.ocr.TestModels
import com.glyphdraft.engine.ocr.handwriting.JpegMetadata
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The rules every photo fixture keeps (README next to them); no models needed. The images are public, so the one that
 * matters most is that none carries metadata (a phone records where and when a photo was taken). An empty manifest is
 * allowed: the photos arrive from the owner's phone.
 */
class PhotoFixturesTest {
    private val cases = PhotoPages.load()

    @Test
    fun theManifestAndTheFolderListTheSamePhotos() {
        assertEquals(cases.map { it.name }.distinct(), cases.map { it.name }, "a photo is listed twice")

        val listed = cases.map { it.photo.name } + PhotoPages.MANIFEST + "README.md"
        assertEquals(listed.sorted(), PhotoPages.folder.list().orEmpty().sorted())
    }

    @Test
    fun everyPhotoHasTheTextAndTheScanItIsComparedWith() {
        val problems =
            cases.mapNotNull { case ->
                when {
                    !case.expected.isFile -> "${case.name}: no text ${case.expected.relativeTo(TestModels.fixtures)}"
                    !case.scan.isFile -> "${case.name}: no scan of ${case.source}"
                    else -> null
                }
            }

        assertTrue(problems.isEmpty(), problems.joinToString("\n"))
    }

    @Test
    fun everyPhotoIsASmallJpegWithoutMetadata() {
        val problems = cases.flatMap { case -> problemsOf(case).map { "${case.name}: $it" } }

        assertTrue(problems.isEmpty(), problems.joinToString("\n"))
    }

    private fun problemsOf(case: PhotoCase): List<String> {
        val problems = ArrayList<String>()
        val bytes = case.photo.readBytes()
        if (bytes.size > MAX_BYTES) {
            problems.add("the image has ${bytes.size} bytes, more than $MAX_BYTES")
        }

        if (!JpegMetadata.isOneJpegWithoutMetadata(bytes)) {
            problems.add("the image is not a JPEG without metadata (use scripts/fixtures/PrepareHandwriting.java)")
        }

        when (val decoded = AwtImageDecoder().decode(bytes)) {
            is Outcome.Failure -> problems.add(decoded.message)
            is Outcome.Success -> {
                val longSide = maxOf(decoded.value.width, decoded.value.height)
                if (longSide > MAX_LONG_SIDE) {
                    problems.add("the long side is $longSide pixels, more than $MAX_LONG_SIDE")
                }
            }
        }

        return problems
    }

    private companion object {
        const val MAX_BYTES = 1024 * 1024
        const val MAX_LONG_SIDE = 2048
    }
}
