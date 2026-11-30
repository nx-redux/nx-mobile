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
internal data class ActionPlan(val toTop: String?, val toBottom: String?, val close: Boolean)

/**
 * [action]'s plan for the held [top] and [bottom] apps; null when an app it needs is not held (a menu left open while
 * the top freed itself). With the top free only the bottom app moves up.
 */
internal fun actionPlan(action: TopScreenAction, top: String?, bottom: String?): ActionPlan? {
    if (top == null) return if (action == TopScreenAction.BOTTOM_TO_TOP) bottom?.let { ActionPlan(toTop = it, toBottom = null, close = false) } else null
    return when (action) {
        TopScreenAction.SWAP -> bottom?.let { ActionPlan(toTop = it, toBottom = top, close = false) }
        TopScreenAction.TOP_TO_BOTTOM -> ActionPlan(toTop = null, toBottom = top, close = true)
        TopScreenAction.BOTTOM_TO_TOP -> bottom?.let { ActionPlan(toTop = it, toBottom = null, close = false) }
        TopScreenAction.CLOSE -> ActionPlan(toTop = null, toBottom = null, close = true)
    }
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
