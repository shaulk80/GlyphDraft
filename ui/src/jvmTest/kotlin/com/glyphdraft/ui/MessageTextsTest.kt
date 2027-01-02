package com.glyphdraft.ui

import com.glyphdraft.core.AnswerEnd
import com.glyphdraft.core.ApiKeyProblem
import com.glyphdraft.core.AudioProblem
import com.glyphdraft.core.CameraProblem
import com.glyphdraft.core.DownloadProblem
import com.glyphdraft.core.FileProblem
import com.glyphdraft.core.ImageProblem
import com.glyphdraft.core.Language
import com.glyphdraft.core.ModelProblem
import com.glyphdraft.core.OnlineProblem
import com.glyphdraft.core.OnlineStep
import com.glyphdraft.core.PlaybackProblem
import com.glyphdraft.core.Problem
import com.glyphdraft.core.RecordingProblem
import com.glyphdraft.core.TranslationProblem
import com.glyphdraft.ui.state.Message
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds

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
                FileProblem.FolderNotWritable("D:/Texts") to
                    "Cannot save into the folder D:/Texts. It is missing, or this app is not allowed to write to it.",
                FileProblem.UnknownKind("notes.pdf", listOf("png", "jpg"), listOf("wav")) to
                    "Cannot open notes.pdf. GlyphDraft takes images (png, jpg) and audio (wav).",
                CameraProblem.NoPhoto to "The photo could not be taken. Try again.",
                TranslationProblem.NoRoute(Language.English, Language.Japanese) to "There is no translation from English to Japanese.",
                Problem.SettingsNotSaved("disk full") to "Cannot save the settings: disk full",
            )

        for ((problem, text) in cases) {
            assertEquals(text, english(wordingOf(problem)), "$problem")
            assertEquals(text, english(wordingOf(Message.Failed(problem))), "$problem")
        }
    }

    @Test
    fun problemsOfTheDeviceAreWordedWithTheirValues() =
        checkWords(
            ImageProblem.UnknownKind(listOf("PNG", "JPEG")) to "The file is not an image this app can read (it reads PNG, JPEG).",
            ImageProblem.TooManyPixels(64) to "The image is too large (more than 64 megapixels).",
            ImageProblem.Unreadable(detail = null) to "The image could not be read.",
            ImageProblem.Unreadable("bad header") to "The image could not be read: bad header",
            ImageProblem.NotPrepared(detail = null) to "The image could not be prepared for sending.",
            ImageProblem.NotPrepared("no writer") to "The image could not be prepared for sending: no writer",
            AudioProblem.UnknownKind("notes.txt", listOf("WAV", "MP3")) to
                "\"notes.txt\" is damaged or is not an audio file this app can read. It reads these formats on this device: WAV, MP3.",
            AudioProblem.OtherKind("a.flac", "FLAC", listOf("WAV", "MP3")) to
                "\"a.flac\" is an audio file of the format FLAC, which this app cannot read on this device. " +
                "Convert it to one of these first: WAV, MP3.",
            AudioProblem.Mp3RateTooLow("low.mp3", 22_050, 32_000) to
                "\"low.mp3\" is an MP3 file at 22050 Hz. On a computer this app reads MP3 files at 32000 Hz and above only: " +
                "convert the file to WAV first.",
            AudioProblem.SampleEncoding("a.ogg", 21) to "\"a.ogg\" decodes to a kind of sound this app cannot read (21).",
            AudioProblem.StrangeSound(channels = 99, sampleRate = 5) to
                "The audio cannot be read: it says it has 99 channels at 5 Hz.",
            AudioProblem.NoSpeech("talk.wav") to "No speech was heard in talk.wav.",
            PlaybackProblem.NotPlayable("a.ogg") to "\"a.ogg\" cannot be played on this device.",
            RecordingProblem.NoMicrophone to "No microphone was found. Connect one and press Record again.",
            RecordingProblem.DiskFull to "The disk is full, so the recording has stopped. What was recorded until then is kept.",
            RecordingProblem.NotWritten("device error") to "The recording could not be written to the disk: device error",
            ModelProblem.NotInstalled(Language.German) to "The models for German are not installed.",
            ModelProblem.DirectionNotInstalled(Language.English, Language.French) to
                "The model for English to French is not installed.",
            ModelProblem.Unusable("vocab.json is not an object") to
                "A model on this device cannot be used: vocab.json is not an object",
            ModelProblem.LibraryNotLoaded("Tesseract", "not found") to
                "Tesseract, a part of this app, could not be loaded: not found",
            DownloadProblem.Refused("latin/model.onnx", 404) to "The download server answered HTTP 404 for latin/model.onnx.",
            DownloadProblem.Failed("latin/model.onnx", "disk full") to "Downloading latin/model.onnx failed: disk full",
            DownloadProblem.TooLong("model.onnx", 10) to "model.onnx is larger than expected (10 bytes); it was discarded.",
            DownloadProblem.Incomplete("model.onnx", 5, 10) to
                "model.onnx is incomplete (got 5 of 10 bytes); it was discarded.",
        )

    @Test
    fun problemsOfTheOnlineServicesAreWordedWithTheirValues() {
        val refused = OnlineProblem.KeyRefused("Beta")

        checkWords(
            ApiKeyProblem.Missing("Beta", OnlineStep.Reading) to "Enter your Beta API key to read online.",
            ApiKeyProblem.Missing("Beta", OnlineStep.Speech) to "Enter your Beta API key to write down speech online.",
            ApiKeyProblem.Missing("Beta", OnlineStep.Translation) to "Enter your Beta API key to translate online.",
            OnlineProblem.NoAnswer(OnlineStep.Reading) to
                "The online reader did not answer. Check the network connection and try again.",
            OnlineProblem.NoAnswer(OnlineStep.Speech) to
                "The online speech service did not answer. Check the network connection and try again.",
            OnlineProblem.NoAnswer(OnlineStep.Translation) to
                "The online translator did not answer. Check the network connection and try again.",
            OnlineProblem.RequestFailed(OnlineStep.Reading, "reset") to "The request to the online reader failed: reset",
            OnlineProblem.RequestFailed(OnlineStep.Speech, "reset") to "The request to the online speech service failed: reset",
            OnlineProblem.RequestFailed(OnlineStep.Translation, "reset") to "The request to the online translator failed: reset",
            OnlineProblem.Billing("Beta", said = null) to "Beta reports a billing problem with your account.",
            OnlineProblem.Billing("Beta", "no card") to "Beta reports a billing problem with your account: no card",
            OnlineProblem.TooManyRequests("Beta", said = null) to
                "Beta is limiting the requests of your account. Try again later.",
            OnlineProblem.TooManyRequests("Beta", "10 a day") to
                "Beta is limiting the requests of your account. Try again later: 10 a day",
            OnlineProblem.Busy("Beta", 529) to "Beta is busy or has a problem (HTTP 529). Try again later.",
            OnlineProblem.Rejected("Beta", 404, said = null) to "Beta rejected the request (HTTP 404).",
            OnlineProblem.Rejected("Beta", 400, "bad request") to "Beta rejected the request (HTTP 400): bad request",
            OnlineProblem.ImageNotRead("Beta", AnswerEnd.Declined) to "Beta declined to read this image.",
            OnlineProblem.ImageNotRead("Beta", AnswerEnd.TooLong) to
                "The page holds more text than the online reader returns at once.",
            OnlineProblem.ImageNotRead("Beta", AnswerEnd.Recited) to
                "Beta stopped reading this image because its text is close to a published work.",
            OnlineProblem.ImageNotRead("Beta", AnswerEnd.Other(null)) to "Beta did not finish reading the image.",
            OnlineProblem.ImageNotRead("Beta", AnswerEnd.Other("OTHER")) to
                "Beta did not finish reading the image (stop reason: OTHER).",
            OnlineProblem.TextNotTranslated("Beta", AnswerEnd.Declined) to "Beta declined to translate this text.",
            OnlineProblem.TextNotTranslated("Beta", AnswerEnd.TooLong) to
                "The text is longer than the online translator returns at once.",
            OnlineProblem.TextNotTranslated("Beta", AnswerEnd.Recited) to
                "Beta stopped translating this text because it is close to a published work.",
            OnlineProblem.TextNotTranslated("Beta", AnswerEnd.Other(null)) to "Beta did not finish translating the text.",
            OnlineProblem.TextNotTranslated("Beta", AnswerEnd.Other("OTHER")) to
                "Beta did not finish translating the text (stop reason: OTHER).",
            OnlineProblem.PieceRefused("Beta", "SAFETY") to "Beta refused to write down a piece of the audio (SAFETY).",
            OnlineProblem.PieceNotFinished("Beta", reason = null) to "Beta did not finish writing down a piece of the audio.",
            OnlineProblem.PieceNotFinished("Beta", "OTHER") to
                "Beta did not finish writing down a piece of the audio (OTHER).",
            OnlineProblem.InPart(refused, part = 2, parts = 5) to
                "Beta did not accept the API key. Check the key. (part 2 of 5)",
            OnlineProblem.StoppedAfter(refused, 200.seconds) to
                "Beta did not accept the API key. Check the key. (stopped after 3:20 of the audio)",
            OnlineProblem.StoppedAfter(refused, 3605.seconds) to
                "Beta did not accept the API key. Check the key. (stopped after 60:05 of the audio)",
        )
    }

    private fun checkWords(vararg cases: Pair<Problem, String>) {
        for ((problem, text) in cases) {
            assertEquals(text, english(wordingOf(problem)), "$problem")
        }
    }

    @Test
    fun noticesAreWordedWithTheirValues() {
        val cases =
            listOf(
                Message.AlreadyIn(Language.German) to "The text is already in German.",
                Message.NoSpeechIn("talk.wav") to "No speech was heard in talk.wav.",
                Message.KeyNeeded("Beta") to "Reading online needs your own key for Beta. Enter it below, then go back and read again.",
                Message.KeyNeededForBatch("Beta") to
                    "This run needs your own key for Beta. Enter it below, then go back and start again.",
                Message.KeyNeededToRecord("Beta") to
                    "This needs your own key for Beta. Enter it below, then go back and record again.",
                Message.SpokenLanguageChanged(Language.Hebrew) to
                    "The last words are written down again in Hebrew; those before them after Stop.",
                Message.FilesLeftOut(listOf("a.xls", "b.doc", "c", "d", "e", "f")) to
                    "Left out, because they are neither images nor audio files: a.xls, b.doc, c, d, e, ...",
                Message.KeyToEnterAgain("Beta") to "The stored key of Beta cannot be read. Enter it again, then go back and read again.",
                Message.FileToChooseAgain("scan.png") to
                    "The system closed the app in the background. Choose scan.png again to work on with it.",
            )

        for ((message, text) in cases) {
            assertEquals(text, english(wordingOf(message)), "$message")
        }
    }
}
