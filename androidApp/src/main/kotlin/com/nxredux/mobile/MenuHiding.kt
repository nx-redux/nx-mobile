package com.nxredux.mobile

/**
 * How long the menu process waits with none of its activities started before it lets its pictures go by itself: long
 * enough that a rotation, one activity handing over to another or a quick Home and back releases nothing.
 */
internal const val MENU_HIDDEN_RELEASE_MS = 5_000L

/**
 * Whether the menu process's screens are all hidden, from its activities' starts and stops: the second signal to let
 * the pictures go besides the system's UI-hidden trim, which the system may hold back while a foreground service runs
 * in the process (Kids Mode's guard, a scrape, Device Sync, an achievements download). Every window the menu shows
 * belongs to a started activity of the process (the second display's presentation goes when the menu's activity
 * stops), so none started is none shown. One release by [waitMs] per hiding ([releaseDue]) and one collection per
 * hiding whichever signal released ([collectOnce]); a start ends the hiding. Main thread only.
 */
internal class MenuHiding(private val waitMs: Long) {
    private var started = 0
    private var hiddenAt = -1L          // when the last started activity stopped; -1 while one is started (or before any)
    private var released = false        // [releaseDue] said yes this hiding
    private var collected = false       // [collectOnce] said yes this hiding

    fun started() {
        started++
        hiddenAt = -1L
        released = false
        collected = false
    }

    fun stopped(nowMs: Long) {
        started = (started - 1).coerceAtLeast(0)
        if (started == 0) hiddenAt = nowMs
    }

    /** Some activity of the process is started (visible). */
    val shown: Boolean get() = started > 0

    /** At [nowMs]: true once per hiding, when no activity has been started for [waitMs]. */
    fun releaseDue(nowMs: Long): Boolean {
        if (started > 0 || hiddenAt < 0 || nowMs - hiddenAt < waitMs || released) return false
        released = true
        return true
    }

    /** True the first time it is asked after a release this hiding: the dropped pictures want one collection. */
    fun collectOnce(): Boolean {
        if (collected) return false
        collected = true
        return true
    }
}
