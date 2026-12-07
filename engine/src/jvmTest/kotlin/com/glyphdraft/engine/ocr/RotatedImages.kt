package com.glyphdraft.engine.ocr

import java.awt.Color
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** [image] turned by [degrees] (positive = clockwise on screen) on a white canvas that holds all of it. */
internal fun turned(image: PixelImage, degrees: Double): PixelImage {
    val radians = Math.toRadians(degrees)
    val width = (image.width * abs(cos(radians)) + image.height * abs(sin(radians))).roundToInt()
    val height = (image.width * abs(sin(radians)) + image.height * abs(cos(radians))).roundToInt()
    val source = BufferedImage(image.width, image.height, BufferedImage.TYPE_INT_RGB)
    source.setRGB(0, 0, image.width, image.height, image.pixels, 0, image.width)

    val canvas = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
    val graphics = canvas.createGraphics()
    graphics.color = Color.WHITE
    graphics.fillRect(0, 0, width, height)
    graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
    graphics.translate(width / 2.0, height / 2.0)
    graphics.rotate(radians)
    graphics.drawImage(source, -image.width / 2, -image.height / 2, null)
    graphics.dispose()

    val pixels = canvas.getRGB(0, 0, width, height, null, 0, width)
    return PixelImage(width, height, IntArray(pixels.size) { pixels[it] and PixelImage.WHITE })
}
