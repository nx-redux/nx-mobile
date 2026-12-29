package com.nxredux.mobile.runner

import androidx.compose.ui.graphics.ImageBitmap
import com.nxredux.mobile.options.PxRect
import kotlinx.coroutines.flow.StateFlow

/**
 * A game asks for the Game Switcher with itself as the first card. [alive]: it stays paused behind the menu (launcher
 * mode); false: it is closing. [place]: where its picture sits in its window.
 */
data class SwitcherRequest(val id: Long, val gamePath: String, val frame: ImageBitmap?, val alive: Boolean, val place: PicturePlace? = null)

/** The menu's end of a running game's way into the Game Switcher. */
interface SwitcherHandOver {
    /** The last game's request; null: none. */
    val requests: StateFlow<SwitcherRequest?>
    /** The switcher is up for [id] (or the request was dropped): the caller in the game's process stops waiting. */
    fun taken(id: Long)
    /** The game at [gamePath] is still alive behind the menu and not closing. */
    fun gameAlive(gamePath: String): Boolean
    /** The menu's content area in window px, as last laid out: the game shrinks to the card of this area. */
    fun menuArea(area: PxRect, windowW: Int, windowH: Int)
}

/** The game the switcher was opened from. [reload]: it closed at the combo, so going back is a resume launch. */
data class SwitcherLive(val gamePath: String, val frame: ImageBitmap?, val reload: Boolean, val place: PicturePlace? = null)
