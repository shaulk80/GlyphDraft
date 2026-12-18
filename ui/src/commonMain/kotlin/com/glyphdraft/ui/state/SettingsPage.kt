package com.glyphdraft.ui.state

import com.glyphdraft.core.speech

/** Which screens the app shows: those of a computer, or those of a phone, also when the phone is turned sideways. */
enum class AppLayout { Pc, Phone }

/** The pages of Settings. [Overview] is the phone's list of the others; a computer has them as tabs and needs no list. */
enum class SettingsPage { Overview, General, Reading, Speech, Translation, ApiKeys, About }

/** The pages that have something to set in this app, in the order they show, without the [SettingsPage.Overview]. */
val AppState.offeredSettingsPages: List<SettingsPage>
    get() =
        SettingsPage.entries.filter { page ->
            when (page) {
                SettingsPage.Overview -> false
                SettingsPage.Speech -> offersAudio || packs.speech().isNotEmpty()
                SettingsPage.Translation -> targets.isNotEmpty() || onlineTranslators.isNotEmpty()
                SettingsPage.ApiKeys -> onlineServices.isNotEmpty()
                SettingsPage.General, SettingsPage.Reading, SettingsPage.About -> true
            }
        }

/** Opens Settings at [page], from where Back leaves them; without one at the first tab, or at the phone's list. Goes to [page] when they are open. */
internal fun AppState.openingSettings(page: SettingsPage? = null): AppState {
    if (screen == Screen.Settings) {
        return if (page == null) this else showingSettingsPage(page)
    }

    val first = if (layout == AppLayout.Pc) SettingsPage.General else SettingsPage.Overview
    return opening(Screen.Settings).copy(settingsPages = listOf(page ?: first), notice = null)
}

/** Goes to [page] within Settings. On a phone Back then leads to the page before; the tabs of a computer have no such way. */
internal fun AppState.showingSettingsPage(page: SettingsPage): AppState {
    if (screen != Screen.Settings || settingsPage == page) {
        return this
    }

    val pages = if (layout == AppLayout.Pc) listOf(page) else settingsPages + page
    return copy(settingsPages = pages, notice = null)
}
