package com.nxredux.mobile.ui

import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.settings.MenuOrientation
import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.ui.components.ListSelection
import com.nxredux.mobile.ui.layouts.gridStep
import com.nxredux.mobile.ui.layouts.rowStep
import com.nxredux.mobile.ui.layouts.stackStep
import com.nxredux.mobile.ui.pad.NxButton
import kotlinx.coroutines.flow.MutableStateFlow

/** What the lists' pad moves need of the state that hosts them ([AppState]). */
internal interface ListNavigatorHost {
    /** Re-reads the highlighted game's resume marker. */
    fun refreshResume()
    /** L1 / R1 on the main menu: the previous / next tab. */
    fun switchTab(step: Int)
    fun currentStyle(): MenuStyle
    fun orientationOf(screen: Screen): MenuOrientation
}

/**
 * The pad's moves over the main menu's rows and the game lists: a Grid by tiles, a Carousel or Backdrop row or stack,
 * a page of rows, a jump by letter. The layouts report their columns and rows here.
 */
internal class ListNavigator(
    private val _screen: MutableStateFlow<Screen>,
    private val _selection: MutableStateFlow<ListSelection>,
    private val host: ListNavigatorHost,
) {
    var gridColumns = 0   // the Grid body's column count for the screen showing now; 0 until it lays out
    var pageRows = 0      // a game list's rows (or stack items) on one screen ([onPageRows]); 0 until it lays out: a page is one row

    /** The Grid body reports its column count (it knows the screen size); the d-pad then steps by tiles, a row at a time. */
    fun onGridLayout(columns: Int) {
        gridColumns = columns.coerceAtLeast(0)
    }

    /** A game list's List, Minimal or vertical stack reports the items one screen shows: LEFT / RIGHT page by them ([pageMove]). */
    fun onPageRows(rows: Int) {
        pageRows = rows.coerceAtLeast(0)
    }

    /**
     * LEFT / RIGHT on a game list whose d-pad runs up and down (List, Minimal, a vertical Carousel or Backdrop): a page of
     * [pageRows] up or down, held at the ends, a held key's repeat paging on (NX Redux's game lists).
     */
    fun pageMove(button: NxButton) {
        val sel = _selection.value
        val next = ListJumps.page(sel.count, pageRows, sel.index, if (button == NxButton.RIGHT) 1 else -1)
        if (next != sel.index) { _selection.value = sel.copy(index = next); host.refreshResume() }
    }

    /**
     * L1 / R1 on a console's game list, L2 / R2 on the Games tab, every layout: the previous ([step] -1) / next (1)
     * letter's first game ([ListJumps.letter]), a held key's repeat jumping on. Only a console's list and the Games tab
     * are in name order: Recently Played, a collection, Hidden and a search's results are not, so there they do nothing.
     */
    fun letterJump(s: Screen.Games, step: Int) {
        if (s.source !is ListSource.Console && !s.isTab) return
        val sel = _selection.value
        val next = ListJumps.letter(s.entries.map { it.shown }, sel.index, step)
        if (next != sel.index) { _selection.value = sel.copy(index = next); host.refreshResume() }
    }

    /** L2 / R2 on the Consoles, Collections or Tools tab: the first row of the next or previous letter of its names ([ListJumps.letter]). */
    fun tabLetterJump(s: Screen.Systems, step: Int) {
        if (!tabJumpsByLetter(s)) return
        val sel = _selection.value
        val next = ListJumps.letter(s.rows.map(::mainRowName), sel.index, step)
        if (next != sel.index) { _selection.value = sel.copy(index = next); host.refreshResume() }
    }

    fun tabJumpsByLetter(s: Screen.Systems): Boolean =
        (s.category == MenuCategory.CONSOLES || s.category == MenuCategory.COLLECTIONS || s.category == MenuCategory.TOOLS) &&
            s.menu == null && s.search == null && s.layoutMenu == null

    /**
     * The d-pad on a laid-out Grid (main menu tab or game list) steps by tiles. Past the first / last tile the main menu
     * (the Games tab too) switches tab (a fresh press only, never a key [repeat]: a held key stops at the edge); any other
     * game list stops. False when the screen is not a laid-out Grid (the caller does the List step).
     */
    fun gridMove(button: NxButton, repeat: Boolean = false): Boolean {
        if (gridColumns <= 0 || host.currentStyle() != MenuStyle.GRID) return false
        val s = _screen.value
        if (s !is Screen.Systems && s !is Screen.Games) return false
        val sel = _selection.value
        val next = gridStep(sel.index, sel.count, gridColumns, button)
        if (next == null) {
            // A pushed tab has no tab to switch to: its Grid wraps LEFT / RIGHT at its ends instead (a fresh press only).
            if (s.menuPushed) {
                if (!repeat) { _selection.value = sel.copy(index = if (button == NxButton.RIGHT) 0 else sel.count - 1); host.refreshResume() }
                return true
            }
            if (s.isMainMenu && !repeat) host.switchTab(if (button == NxButton.RIGHT) 1 else -1)   // the Games tab too
            return true
        }
        if (repeat && wrapped(button, sel.index, next)) return true   // a held key stops at the edge; a fresh press wraps
        _selection.value = sel.copy(index = next)
        host.refreshResume()
        return true
    }

    /**
     * The d-pad on a Carousel row (main menu tab or game list) or a game list's Backdrop row: LEFT / RIGHT step one
     * item, UP / DOWN do nothing (on the main menu UP reaches the tab row while it shows: the row is its top). A row needs
     * no layout report, so it works from the first frame. Past the first / last item the main menu (the Games tab too)
     * switches tab (a fresh press only, never a key [repeat]); any other game list stops. A Vertical one is a stack ([stackMove]). False when the screen is not a row.
     */
    fun rowMove(button: NxButton, repeat: Boolean): Boolean {
        val style = host.currentStyle()
        if (style != MenuStyle.CAROUSEL && style != MenuStyle.BACKDROP) return false
        val s = _screen.value
        if (s !is Screen.Systems && s !is Screen.Games) return false
        if (host.orientationOf(s) == MenuOrientation.VERTICAL) return stackMove(s, button, repeat)
        if (button == NxButton.UP || button == NxButton.DOWN) return true
        val sel = _selection.value
        val next = rowStep(sel.index, sel.count, button)
        if (next == null) { if (s.isMainMenu && !repeat) host.switchTab(if (button == NxButton.RIGHT) 1 else -1); return true }
        _selection.value = sel.copy(index = next)
        host.refreshResume()
        return true
    }

    /**
     * The d-pad on a Vertical Carousel stack (main menu tab or game list) or a game list's Backdrop stack ([stackStep]):
     * UP / DOWN step one item; past an end a fresh press wraps (UP on the first to the last, DOWN on the last to the
     * first), a held key's [repeat] stops there, as the List. UP reaches the tab row only from an empty main menu stack. LEFT / RIGHT: on the main menu
     * (the Games tab too) a fresh press switches tab (never a key [repeat]); any other game list pages ([pageMove]). False for any other button.
     */
    private fun stackMove(s: Screen, button: NxButton, repeat: Boolean): Boolean {
        when (button) {
            NxButton.LEFT, NxButton.RIGHT -> {
                when {
                    s.isMainMenu -> if (!repeat) host.switchTab(if (button == NxButton.RIGHT) 1 else -1)   // the Games tab too
                    s is Screen.Games -> pageMove(button)   // a game list's stack pages, as its List
                    else -> Unit
                }
                return true
            }
            NxButton.UP, NxButton.DOWN -> {
                val sel = _selection.value
                val next = stackStep(sel.index, sel.count, button, fresh = !repeat)   // only an empty stack's UP is null: it stays
                if (next == null) return true
                if (next != sel.index) {
                    _selection.value = sel.copy(index = next)
                    host.refreshResume()
                }
                return true
            }
            else -> return false
        }
    }
}
