package com.glyphdraft.ui.state

import com.glyphdraft.core.InstallProgress
import com.glyphdraft.core.ModelCatalog
import com.glyphdraft.core.ModelInstaller
import com.glyphdraft.core.ModelPack
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.Problem
import com.glyphdraft.core.isInstalled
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
