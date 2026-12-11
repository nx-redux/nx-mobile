package com.nxredux.mobile.ui

import com.nxredux.mobile.library.SystemFolder

/**
 * What the top screen shows while the main menu is on a dual-screen setup: information about what the bottom screen
 * highlights, never focused UI. A game's [GameDetails], a console's [ConsoleStats], a collection's [CollectionStats], or
 * the [Backdrop].
 */
sealed interface TopContent {
    data object Backdrop : TopContent
    data class GameDetails(val entry: Listed) : TopContent
    data class ConsoleStats(val systems: List<SystemFolder>) : TopContent
    data class CollectionStats(val name: String) : TopContent
}

/** The main menu on the second display: which content the top screen shows, from the screen and the bottom's highlight. */
object DualMenu {
    /**
     * [index]: the bottom screen's highlighted index ([AppState.selection]). [mostPlayed]: Home's Most played card's game
     * ([HomeView.top]): the card shows its details, as a game row does.
     */
    fun top(screen: Screen, index: Int, mostPlayed: Listed? = null): TopContent = when {
        isKidsScreen(screen) -> TopContent.Backdrop   // Kids Mode's tiles and PIN: nothing game-related up there
        screen is Screen.Games -> screen.entries.getOrNull(index)?.let(TopContent::GameDetails) ?: TopContent.Backdrop
        screen is Screen.Systems -> when (val row = screen.rows.getOrNull(index)) {
            is MainRow.Pin, is MainRow.Shelf, is MainRow.Continue -> row.listed()?.let(TopContent::GameDetails) ?: TopContent.Backdrop
            MainRow.MostPlayedCard -> mostPlayed?.let(TopContent::GameDetails) ?: TopContent.Backdrop
            is MainRow.System -> TopContent.ConsoleStats(row.systems)
            is MainRow.Collection -> TopContent.CollectionStats(row.name)
            else -> TopContent.Backdrop
        }
        // The switcher owns its highlight (the shared selection index is not its row).
        screen is Screen.Switcher -> screen.entries.getOrNull(screen.index)?.let { TopContent.GameDetails(Listed(it.system, it.game)) } ?: TopContent.Backdrop
        else -> TopContent.Backdrop
    }
}

/**
 * Whether a text prompt is drawn on the second display: only when the menu ([App]) is there. Android's keyboard won't
 * open on that display, so NX's types the prompt ([AppState.nxKeyboard]).
 */
fun promptOnSecondWindow(menuOnSecond: Boolean, textEntryOpen: Boolean): Boolean = menuOnSecond && textEntryOpen
