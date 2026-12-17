package com.nxredux.mobile.launcher

import com.nxredux.mobile.library.path
import com.nxredux.mobile.runner.SystemRows
import com.nxredux.mobile.storage.Recent
import com.nxredux.mobile.ui.ContextMenus
import com.nxredux.mobile.ui.Listed

/**
 * A game as the phone's launcher shows it: [path] is its library path (GamePath), [art] its box art's file, if any,
 * [wheel] its logo for the cover the menu draws while the game starts ([com.nxredux.mobile.ui.LaunchCover]).
 */
data class PhoneShortcut(val path: String, val name: String, val art: String?, val wheel: String? = null)

/** The phone's own launcher: pinned game shortcuts and the app icon's recent games. */
interface PhoneShortcuts {
    /** The launcher can pin shortcuts and NX Redux is not the home app (where a pin would only come back to itself). */
    fun canPin(): Boolean

    /** Asks the launcher to pin [game] (it confirms with its own dialog); false when the request could not be made. */
    suspend fun pin(game: PhoneShortcut): Boolean

    /** The app icon's long-press list, in order. */
    suspend fun setRecents(games: List<PhoneShortcut>)

    /** The library paths of the shortcuts the user has pinned. */
    suspend fun pinnedPaths(): List<String>

    /** Greys out the pinned shortcuts of [missing] games and turns those of [present] ones back on. */
    suspend fun setMissing(missing: List<String>, present: List<String>)
}

object PhoneShortcutRules {
    const val MAX_RECENTS = 4
    private const val PREFIX = "game:"

    fun idFor(path: String): String = PREFIX + path

    fun pathOf(id: String): String? = id.takeIf { it.startsWith(PREFIX) }?.removePrefix(PREFIX)

    /** A shortcut can start [entry] on its own: a ROM with a core (no Android game, system row or Unassigned file). */
    fun launchable(entry: Listed): Boolean =
        !entry.system.android && !SystemRows.isRow(entry.game.ref.value) && ContextMenus.hasCore(entry)

    /** The menu offers Add home screen icon for [entry]. */
    fun offered(entry: Listed, kidsOn: Boolean, canPin: Boolean): Boolean = canPin && !kidsOn && launchable(entry)

    /** The app icon's games: [recents] in order that still resolve and can launch, each once, at most [max]. */
    fun recentsFor(recents: List<Recent>, resolve: (String) -> Listed?, max: Int): List<Listed> =
        recents.asSequence().mapNotNull { resolve(it.path) }.filter(::launchable).distinctBy { it.game.path }.take(max).toList()

    /** The [pinned] paths whose game the library no longer has. */
    fun missing(pinned: List<String>, resolve: (String) -> Listed?): List<String> = pinned.filter { resolve(it) == null }
}
