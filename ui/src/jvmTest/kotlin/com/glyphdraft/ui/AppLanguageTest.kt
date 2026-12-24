package com.glyphdraft.ui

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.v2.runComposeUiTest
import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.Settings
import com.glyphdraft.core.stub.InMemorySettingsStore
import com.glyphdraft.core.stub.StubModelCatalog
import com.glyphdraft.core.stub.StubModelInstaller
import com.glyphdraft.core.stub.StubOcrEngine
import com.glyphdraft.core.stub.StubTranslator
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppLayout
import com.glyphdraft.ui.state.FakePicker
import com.glyphdraft.ui.state.FakeSaver
import com.glyphdraft.ui.state.SettingsPage
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking

private data class Spoken(val code: String, val ownName: String, val general: String, val theme: String, val textLanguage: String)

private val english = Spoken("en", "English", "General", "Theme", "Language of the text")

private val others =
    listOf(
        Spoken("ru", "Русский", "Общие", "Тема", "Язык текста"),
        Spoken("he", "עברית", "כללי", "ערכת נושא", "שפת הטקסט"),
    )

/** The app's own language: chosen in Settings, applied at once, and English until then. */
@OptIn(ExperimentalTestApi::class)
class AppLanguageTest {
    private val systemLocale = Locale.getDefault()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private val catalog = StubModelCatalog()

    @AfterTest
    fun restore() {
        scope.cancel()
        Locale.setDefault(systemLocale)
    }

    private fun controller(settings: InMemorySettingsStore, layout: AppLayout) =
        AppController(
            scope,
            StubOcrEngine(latencyMillis = 0),
            StubTranslator(latencyMillis = 0),
            FakePicker(Outcome.Success(ImageInput("scan.png", byteArrayOf(1)))),
            FakeSaver(),
            catalog,
            StubModelInstaller(catalog, steps = 1, stepMillis = 0),
            settings,
            layout = layout,
        )

    private fun ComposeUiTest.show(app: AppController) {
        setContent { App(app, "test") }
    }

    private fun ComposeUiTest.openGeneral(app: AppController) {
        app.openSettings(SettingsPage.General)
        waitForIdle()
    }

    @Test
    fun anotherLanguageShowsAtOnceAndIsKept() {
        for (layout in AppLayout.entries) {
            for (language in others) {
                runComposeUiTest {
                    val settings = InMemorySettingsStore()
                    val app = controller(settings, layout)
                    show(app)
                    openGeneral(app)

                    click(language.ownName)
                    waitForText(language.theme)
                    assertShows(language.general)
                    assertEquals(language.code, runBlocking { settings.load() }.appLanguage, "$layout")

                    click(english.ownName)
                    waitForText(english.theme)
                    assertShows(english.general)
                }
            }
        }
    }

    @Test
    fun theStoredLanguageShowsFromTheStartWhateverTheSystemSpeaks() {
        val cases = others.map { it.code to it } + ("en" to english) + ("xx" to english)
        for ((stored, shown) in cases) {
            Locale.setDefault(Locale.forLanguageTag("ru"))
            runComposeUiTest {
                val app = controller(InMemorySettingsStore(Settings(appLanguage = stored)), AppLayout.Pc)
                show(app)
                openGeneral(app)

                waitForText(shown.theme)
                assertShows(shown.general)
            }
        }
    }

    @Test
    fun theMainScreenShowsInTheStoredLanguage() {
        for (layout in AppLayout.entries) {
            for (language in others + english) {
                runComposeUiTest {
                    val app = controller(InMemorySettingsStore(Settings(appLanguage = language.code)), layout)
                    show(app)
                    app.showOptions(true)

                    waitForText(language.textLanguage)
                }
            }
        }
    }

    /** The title of the page and its tab may both say it. */
    private fun ComposeUiTest.assertShows(text: String) {
        assertEquals(true, onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty(), text)
    }
}
