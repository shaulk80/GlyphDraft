package com.glyphdraft.engine.online

import com.glyphdraft.core.ApiKeyStore
import com.glyphdraft.core.Outcome
import com.glyphdraft.engine.translation.JsonReader
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO

/** A key store of the tests: it gives [outcome] for every id and records what was asked. */
internal class FixedKeys(private val outcome: Outcome<String?>) : ApiKeyStore {
    val asked = ArrayList<String>()

    override suspend fun load(readerId: String): Outcome<String?> {
        asked.add(readerId)
        return outcome
    }

    override suspend fun save(readerId: String, key: String): Outcome<Unit> = Outcome.Failure("not used")

    override suspend fun remove(readerId: String): Outcome<Unit> = Outcome.Failure("not used")
}

/** The object that [text] holds. */
internal fun jsonOf(text: String): Map<*, *> = (JsonReader.parse(text) as Outcome.Success).value as Map<*, *>

/** A picture of one [color] as a PNG file. */
internal fun pngOf(width: Int, height: Int, color: Color = Color.BLACK): ByteArray {
    val picture = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
    val graphics = picture.createGraphics()
    graphics.color = color
    graphics.fillRect(0, 0, width, height)
    graphics.dispose()

    val bytes = ByteArrayOutputStream()
    ImageIO.write(picture, "png", bytes)
    return bytes.toByteArray()
}
