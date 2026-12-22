package com.glyphdraft.ui.state

/** The parts of Home that a phone shows one at a time, each under a tab. A computer shows all of them and has no tabs. */
enum class WorkTab { Source, Text, Translation }

/**
 * The same with a step of the work running. On a phone its progress shows in the tab that it fills, and unfolded options
 * would push that down.
 */
internal fun AppState.working(step: Activity): AppState =
    copy(
        activity = step,
        tab = if (step == Activity.Translating) WorkTab.Translation else WorkTab.Text,
        optionsOpen = false,
    )

/** True when Back has somewhere to go on Home of a phone, before it leaves the app. */
internal val AppState.canGoBackOnHome: Boolean
    get() = screen == Screen.Home && (optionsOpen || tab != WorkTab.Source)

/** Folds the options, else goes to the first tab. */
internal fun AppState.goingBackOnHome(): AppState =
    if (optionsOpen) copy(optionsOpen = false) else copy(tab = WorkTab.Source, notice = null)
