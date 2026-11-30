package com.nxredux.mobile.launcher

import com.nxredux.mobile.ui.TopScreenAction

/**
 * The two apps dual mode keeps track of: the one on the top screen and the one last opened on the bottom (the menu's own
 * display). An app is in one place at a time, so moving the bottom app to the top leaves the bottom empty. The bottom
 * app outlives a freed top, so it can still be moved up; it goes when another app takes the bottom or the top screen is
 * let go of entirely ([letGo]).
 */
internal class HeldApps {
    var top: String? = null
        private set
    var bottom: String? = null
        private set

    fun topOpened(id: String) {
        top = id
        if (bottom == id) bottom = null
    }

    fun bottomOpened(id: String) { bottom = id }

    /** The top screen's app left it, or the menu took it back. */
    fun topFreed() { top = null }

    /** The top screen itself is gone (its display, or Second screen off): nothing is on either screen as dual mode knows it. */
    fun letGo() {
        top = null
        bottom = null
    }
}

/** What a menu action does to the two held apps: [close] clears the top first, then [toTop] opens on the top screen and [toBottom] on the bottom. */
internal data class ActionPlan(val toTop: String?, val toBottom: String?, val close: Boolean) {
    /** The top app is closed rather than moved down: its sound stops with it. */
    val quiets: Boolean get() = close && toBottom == null
}

/**
 * [action]'s plan for the held [top] and [bottom] apps; null when an app it needs is not held (a menu left open while
 * the top freed itself).
 */
internal fun actionPlan(action: TopScreenAction, top: String?, bottom: String?): ActionPlan? = when (action) {
    TopScreenAction.SWAP -> if (top != null && bottom != null) ActionPlan(toTop = bottom, toBottom = top, close = false) else null
    TopScreenAction.TOP_TO_BOTTOM -> top?.let { ActionPlan(toTop = null, toBottom = it, close = true) }
    TopScreenAction.BOTTOM_TO_TOP -> bottom?.let { ActionPlan(toTop = it, toBottom = null, close = false) }
    TopScreenAction.CLOSE -> top?.let { ActionPlan(toTop = null, toBottom = null, close = true) }
}

/**
 * Where a menu action opens an app on top: the display held while [active], else the top screen [top] unless there is
 * none or it is the menu's [own] display (an app opened there would take the menu's place).
 */
internal fun actionDisplay(active: Boolean, held: Int, top: Int?, own: Int): Int? = when {
    active -> held
    top == null || top == own -> null
    else -> top
}

/**
 * One held app's label, read through [read] (a package manager lookup) only when the app changes: the menu asks for it
 * on every screen change while an app holds the top screen. A missing label is looked up again on the next ask, since a
 * lookup fails while the app is being updated.
 */
internal class LastLabel(private val read: (String) -> String?) {
    private var id: String? = null
    private var label: String? = null

    fun of(id: String): String? {
        if (id != this.id || label == null) { this.id = id; label = read(id) }
        return label
    }
}
