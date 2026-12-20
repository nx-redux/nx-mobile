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

    /**
     * Up to [radius] games after and [radius] games before [index] on [screen] matching [include], ordered
     * nearest-first (+1, -1, +2, -2, ...), for background prefetching queued after the selected game.
     */
    fun browseNeighbors(
        screen: Screen, index: Int, radius: Int = 2, mostPlayed: Listed? = null, include: (Listed) -> Boolean = { true },
    ): List<Listed> {
        if (radius <= 0 || isKidsScreen(screen)) return emptyList()
        fun gameAt(i: Int): Listed? = when (screen) {
            is Screen.Games -> screen.entries.getOrNull(i)
            is Screen.Systems -> when (val row = screen.rows.getOrNull(i)) {
                is MainRow.Pin, is MainRow.Shelf, is MainRow.Continue -> row.listed()
                MainRow.MostPlayedCard -> mostPlayed
                else -> null
            }
            is Screen.Switcher -> screen.entries.getOrNull(i)?.let { Listed(it.system, it.game) }
            else -> null
        }
        val count = when (screen) {
            is Screen.Games -> screen.entries.size
            is Screen.Systems -> screen.rows.size
            is Screen.Switcher -> screen.entries.size
            else -> 0
        }
        val center = if (screen is Screen.Switcher) screen.index else index
        if (center !in 0 until count) return emptyList()
        val after = ArrayList<Listed>(radius)
        var i = center + 1
        while (i < count && after.size < radius) {
            gameAt(i)?.takeIf(include)?.let { after += it }
            i++
        }
        val before = ArrayList<Listed>(radius)
        i = center - 1
        while (i >= 0 && before.size < radius) {
            gameAt(i)?.takeIf(include)?.let { before += it }
            i--
        }
        val out = ArrayList<Listed>(after.size + before.size)
        for (k in 0 until maxOf(after.size, before.size)) {
            after.getOrNull(k)?.let { out += it }
            before.getOrNull(k)?.let { out += it }
        }
        return out
    }
}

/**
 * Whether a text prompt is drawn on the second display: only when the menu ([App]) is there. Android's keyboard won't
 * open on that display, so NX's types the prompt ([AppState.nxKeyboard]).
 */
fun promptOnSecondWindow(menuOnSecond: Boolean, textEntryOpen: Boolean): Boolean = menuOnSecond && textEntryOpen
