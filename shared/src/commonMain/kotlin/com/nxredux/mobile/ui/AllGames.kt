package com.nxredux.mobile.ui

import com.nxredux.mobile.library.SystemFolder
import com.nxredux.mobile.library.favouritesFirst

/** The Games tab's list: every playable game of every console, and the Android console's games. */
internal object AllGames {
    /**
     * The games of [systems] that can be played (not Unassigned, not without a core) and of [android], flattened and
     * sorted by shown name ignoring case, a name on two consoles keeping both, the console's tag breaking the tie.
     * The favourites come first, in that order too. Each row keeps its own system, so it launches under its own console.
     */
    fun entries(systems: List<SystemFolder>, android: SystemFolder?): List<Listed> =
        (systems + listOfNotNull(android))
            .filter { !it.unassigned && (it.core != null || it.android) }
            .flatMap { s -> s.games.map { Listed(s, it) } }
            .map { it.game.shownName.lowercase() to it }                     // each key lowered once, not per comparison
            .sortedWith(compareBy({ it.first }, { it.second.system.tag }))
            .map { it.second }
            .favouritesFirst { it.game.marks }
}
