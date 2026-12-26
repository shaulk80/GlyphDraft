package com.glyphdraft.engine.online

import com.glyphdraft.core.ImageInput
import java.awt.Color
import java.awt.Graphics2D
import kotlin.random.Random

/** Pictures without text that are not of one colour, so that they are sent to an online reader (decision 0053). */
internal object TextlessPictures {
    private const val WIDTH = 600
    private const val HEIGHT = 400
    private const val GRAIN = 4
    private const val RULE_GAP = 40
    private val PAPER = Color(222, 214, 198)
    private val SMUDGE = Color(120, 110, 100, 60)

    fun all(): List<ImageInput> = listOf(ruledPaper(), texturedPaper())

    private fun ruledPaper(): ImageInput =
        ImageInput(
            "ruled.png",
            pngOf(WIDTH, HEIGHT, Color.WHITE) {
                color = Color.GRAY
                for (y in RULE_GAP until HEIGHT step RULE_GAP) {
                    drawLine(0, y, WIDTH, y)
                }
            },
        )

    /** Like the photo of issue 154: paper with a grain, and a few faint smudges near the bottom. */
    private fun texturedPaper(): ImageInput =
        ImageInput(
            "textured.png",
            pngOf(WIDTH, HEIGHT, PAPER) {
                drawGrain()
                color = SMUDGE
                for (x in listOf(180, 265, 390)) {
                    fillOval(x, HEIGHT - 60, 50, 12)
                }
            },
        )

    private fun Graphics2D.drawGrain() {
        val random = Random(154)
        for (y in 0 until HEIGHT step GRAIN) {
            for (x in 0 until WIDTH step GRAIN) {
                val shade = random.nextInt(-14, 15)
                color = Color(PAPER.red + shade, PAPER.green + shade, PAPER.blue + shade)
                fillRect(x, y, GRAIN, GRAIN)
            }
        }
    }
}
