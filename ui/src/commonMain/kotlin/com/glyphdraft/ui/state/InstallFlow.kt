package com.glyphdraft.ui.state

import com.glyphdraft.core.InstallProgress
import com.glyphdraft.core.Language
import com.glyphdraft.core.ModelCatalog
import com.glyphdraft.core.ModelInstaller
import com.glyphdraft.core.ModelPack
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.Problem
import com.glyphdraft.core.isInstalled
import com.glyphdraft.core.outdatedPacks
import com.glyphdraft.core.packFor
import com.glyphdraft.core.packsForRoute
import com.glyphdraft.core.reading
import com.glyphdraft.core.speechPack
import com.glyphdraft.core.usableLanguages
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/**
 * The first-use download of model packs as it shows in [AppState.installPrompt]: offer, progress, failure with retry.
 * The [AppController] owns the coroutine and the busy flag; this class only moves the prompt through its steps.
 */
internal class InstallFlow(
    private val state: MutableStateFlow<AppState>,
    private val catalog: ModelCatalog,
    private val installer: ModelInstaller,
) {
    /** The packs that have to be installed before [language] can be read (null: auto-detect); empty when none has to. */
    fun packsNeededFor(language: Language?): List<ModelPack> {
        if (language != null) {
            val pack = catalog.packFor(language)
            return listOfNotNull(pack?.takeUnless { catalog.isInstalled(it) })
        }

        // After an update that replaced models, auto-detect would choose among what is left and read the page wrongly.
        val outdated = catalog.outdatedPacks()
        if (outdated.isNotEmpty()) {
            return outdated
        }

        // Translation and speech models do not count: a device with only those still has no way to read.
        if (catalog.usableLanguages().isEmpty()) {
            return listOfNotNull(catalog.packs.reading().firstOrNull())
        }

        return emptyList()
    }

    /**
     * The speech pack that has to be installed before audio in [language] can be heard (null: auto-detect); empty when
     * one that hears it is installed, or when the app has none for it (the recognizer then says what is wrong).
     */
    fun speechPacksNeededFor(language: Language?): List<ModelPack> {
        val pack = catalog.packs.speechPack(catalog.installedPackIds.value, language)
        return listOfNotNull(pack?.takeUnless { catalog.isInstalled(it) })
    }

    /**
     * The translation packs of the route from [from] to [to] that are not installed yet, in order of use (empty when
     * the translation can run now); null when the pair has no route.
     */
    fun packsNeededForTranslation(from: Language, to: Language): List<ModelPack>? =
        catalog.packsForRoute(from, to)?.filterNot { catalog.isInstalled(it) }

    fun offer(packs: List<ModelPack>, then: AfterInstall) {
        val outdated = catalog.outdatedPackIds
        val prompt = InstallPrompt(packs, then, replacesModels = packs.any { it.id in outdated })
        state.update { it.copy(installPrompt = prompt, notice = null) }
    }

    fun dismiss() {
        state.update { it.copy(installPrompt = null) }
    }

    /**
     * Downloads the packs of [prompt] that are not installed yet, one after the other, and returns whether all of them
     * are installed now. Progress counts the bytes of all packs together. A failure stays in the prompt, with its
     * problem, so the dialog can offer a retry (which skips the packs already installed); success and cancellation close it.
     */
    suspend fun run(prompt: InstallPrompt): Boolean {
        state.update { it.copy(installPrompt = prompt.copy(running = true, progress = null, error = null)) }
        var installed = false
        try {
            installed = installAll(prompt.packs.filterNot { catalog.isInstalled(it) })
        } finally {
            finish(installed)
        }

        return installed
    }

    private suspend fun installAll(pending: List<ModelPack>): Boolean {
        val total = pending.sumOf { it.sizeBytes }
        var finishedBytes = 0L
        for (pack in pending) {
            val before = finishedBytes
            val outcome = installer.install(pack) { showProgress(InstallProgress(before + it.bytesDone, total)) }
            if (outcome is Outcome.Failure) {
                showError(outcome.problem)
                return false
            }

            finishedBytes += pack.sizeBytes
        }

        return true
    }

    private fun showProgress(progress: InstallProgress) {
        state.update { it.copy(installPrompt = it.installPrompt?.copy(progress = progress)) }
    }

    private fun showError(problem: Problem) {
        state.update { it.copy(installPrompt = it.installPrompt?.copy(running = false, error = problem)) }
    }

    private fun finish(installed: Boolean) {
        state.update { current ->
            val prompt = if (installed) null else current.installPrompt?.takeIf { it.error != null }
            current.copy(installPrompt = prompt, installedPackIds = catalog.installedPackIds.value)
        }
    }
}
