package com.glyphdraft.ui

import com.glyphdraft.core.CameraProblem
import com.glyphdraft.core.FileProblem
import com.glyphdraft.core.Language
import com.glyphdraft.core.Problem
import com.glyphdraft.core.TranslationProblem
import com.glyphdraft.ui.state.Message
import kotlin.test.Test
import kotlin.test.assertEquals

/** The words of the messages that carry values, and of a pair that is told apart by one of them. */
class MessageTextsTest {
    @Test
    fun problemsAreWordedWithTheirValues() {
        val cases =
            listOf(
                Problem.Other("50 % of $1 {x}") to "50 % of $1 {x}",
                Problem.UnknownService("old") to "The online service \"old\" is not part of this version.",
                FileProblem.TooLarge("scan.png", 73L * 1024 * 1024) to "The file scan.png is too large (73 MB; the limit is 50 MB).",
                FileProblem.Missing("talk.wav") to "Cannot read talk.wav: there is no such file.",
                FileProblem.Unreadable("scan.png", "access denied") to "Cannot read scan.png: access denied",
                FileProblem.Unreadable(name = null, "access denied") to "Cannot read the chosen file: access denied",
                FileProblem.NotAllowed("talk.wav") to "This app is not allowed to open talk.wav.",
                FileProblem.NotAllowed(name = null) to "This app is not allowed to read the chosen file.",
                FileProblem.NotSaved("out.txt", "disk full") to "Cannot save out.txt: disk full",
                FileProblem.NotSaved(name = null, "disk full") to "Cannot save the file: disk full",
                FileProblem.UnknownKind("notes.pdf", listOf("png", "jpg"), listOf("wav")) to
                    "Cannot open notes.pdf. GlyphDraft takes images (png, jpg) and audio (wav).",
                CameraProblem.NoPhoto to "The photo could not be taken. Try again.",
                TranslationProblem.NoRoute(Language.English, Language.Japanese) to "There is no translation from English to Japanese.",
            )

        for ((problem, text) in cases) {
            assertEquals(text, english(wordingOf(problem)), "$problem")
            assertEquals(text, english(wordingOf(Message.Failed(problem))), "$problem")
        }
    }

    @Test
    fun noticesAreWordedWithTheirValues() {
        val cases =
            listOf(
                Message.AlreadyIn(Language.German) to "The text is already in German.",
                Message.NoSpeechIn("talk.wav") to "No speech was heard in talk.wav.",
                Message.KeyNeeded("Beta") to "Reading online needs your own key for Beta. Enter it below, then go back and read again.",
                Message.KeyToEnterAgain("Beta") to "The stored key of Beta cannot be read. Enter it again, then go back and read again.",
                Message.FileToChooseAgain("scan.png") to
                    "The system closed the app in the background. Choose scan.png again to work on with it.",
            )

        for ((message, text) in cases) {
            assertEquals(text, english(wordingOf(message)), "$message")
        }
    }
}
