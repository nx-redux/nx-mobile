package com.nxredux.mobile.ui

import com.nxredux.mobile.library.SystemFolder
import com.nxredux.mobile.library.path
import com.nxredux.mobile.ui.components.ListSelection
import com.nxredux.mobile.ui.pad.NxButton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/** What the searches need of the state that hosts them ([AppState]). */
internal interface SearchHost {
    /** The playable cache's consoles. */
    fun systems(): List<SystemFolder>
    fun rememberMenuSelection()
    fun intendNav(motion: NavMotion)
    fun showList(source: ListSource, entries: List<Listed>, select: Int = 0)
    suspend fun entriesFor(source: ListSource): List<Listed>
    /** Where B from a list lands. */
    fun leaveList(source: ListSource)
    /** [source], a console's with its systems as they are now. */
    fun freshSource(source: ListSource): ListSource
}

/** START's search over every game (the main menu's prompt) and a game list's search of its own games. */
internal class SearchController(
    private val scope: CoroutineScope,
    private val _screen: MutableStateFlow<Screen>,
    private val _selection: MutableStateFlow<ListSelection>,
    private val host: SearchHost,
) {
    private val systemsCache: List<SystemFolder> get() = host.systems()

    /** The last search confirmed this run (START's prompt opens on it); not saved. */
    internal var lastSearch: String = ""
        private set

    /** What START searches: the playable consoles' games (no Unassigned, nothing without a core; Android apps are not in the cache). */
    fun searchCorpus(): List<SystemFolder> = systemsCache.filter { !it.unassigned && it.core != null }

    /**
     * START's search confirmed on the main menu: [query]'s matches as a game list, even none ("No results"), B landing
     * back on the tab and row it was typed on. Blank, or off the main menu: nothing.
     */
    fun showSearch(query: String) {
        val q = query.trim()
        if (q.isEmpty() || !_screen.value.isMainMenu) return
        host.rememberMenuSelection()
        host.intendNav(NavMotion.FORWARD)
        showResults(q)
    }

    private fun showResults(query: String) {
        lastSearch = query
        host.showList(ListSource.Search(query), GameSearch.search(searchCorpus(), query))
    }

    /**
     * The main menu has something for START to search (its hint shows only then). [systemsCache] is not Compose state:
     * the hint reads this on the recomposition a Screen change drives (a scan lands as a new Screen).
     */
    val canSearch: Boolean get() = systemsCache.any { !it.unassigned && it.core != null && it.games.isNotEmpty() }

    /**
     * START on the main menu (content or tab row): the search prompt, on the last search. Not over a menu. On the Games
     * tab it is the list's [Screen.Games.search] field, which there is this prompt (the tab has no list search of its own).
     */
    fun openSearch() {
        when (val s = _screen.value) {
            is Screen.Systems -> if (s.menu == null && s.search == null && s.layoutMenu == null && canSearch) _screen.value = s.copy(search = lastSearch)
            is Screen.Games -> if (s.isTab && s.menu == null && s.search == null && s.layoutMenu == null && canSearch) _screen.value = s.copy(search = lastSearch)
            else -> Unit
        }
    }

    /** The search prompt's live text (the composable reports every change), so A can confirm with it. */
    fun searchDraft(text: String) {
        when (val s = _screen.value) {
            is Screen.Systems -> if (s.search != null) _screen.value = s.copy(search = text)
            is Screen.Games -> if (s.search != null) _screen.value = s.copy(search = text)   // a game list's own search
            else -> Unit
        }
    }

    /**
     * The search prompt has the buttons: A searches (blank: stays open), B closes, and START too (it toggles the prompt,
     * as NX Redux's KB_START_CANCELS); the rest are the text field's.
     */
    fun onSearchButton(s: Screen, draft: String, button: NxButton) {
        val closed = when (s) { is Screen.Systems -> s.copy(search = null); is Screen.Games -> s.copy(search = null); else -> return }
        when (button) {
            NxButton.A -> if (draft.isNotBlank()) { _screen.value = closed; showSearch(draft) }
            NxButton.B, NxButton.START -> _screen.value = closed
            else -> Unit
        }
    }

    /** The row of the list a search was opened on: B from its results lands there when their game is not in it. */
    private var listSearchFrom = 0

    /** START (or the Search icon) on a game list: its search prompt, on the query of the results shown (else empty). */
    fun openListSearch() {
        val s = _screen.value as? Screen.Games ?: return
        if (s.menu != null || s.search != null || s.layoutMenu != null || !s.source.searchable) return
        _screen.value = s.copy(search = (s.source as? ListSource.Filtered)?.query ?: (s.source as? ListSource.Search)?.query.orEmpty())
    }

    /** The list's search prompt has the buttons: A searches (blank: stays open), B and START close it; the rest are the field's. */
    fun onListSearchButton(s: Screen.Games, draft: String, button: NxButton) {
        when (button) {
            NxButton.A -> if (draft.isNotBlank()) {
                if (s.source is ListSource.Search) showResults(draft.trim()) else showListSearch(s, draft.trim())
            }
            NxButton.B, NxButton.START -> _screen.value = s.copy(search = null)
            else -> Unit
        }
    }

    /**
     * [query]'s matches among the list's games ([GameSearch.filter]) as a list of their own, even none ("No results").
     * From the results, a new query searches the same list again, in place.
     */
    private fun showListSearch(s: Screen.Games, query: String) {
        val parent = s.source.base
        val again = s.source is ListSource.Filtered
        if (!again) { listSearchFrom = _selection.value.index; host.intendNav(NavMotion.FORWARD) }
        scope.launch {
            val all = if (again) host.entriesFor(parent) else s.entries
            if (_screen.value !== s) return@launch   // the user moved on meanwhile
            host.showList(ListSource.Filtered(parent, query), GameSearch.filter(all, query))
        }
    }

    /** B from a list's search results: the list again, on the game highlighted in the results (else the row it was opened on). */
    fun leaveListSearch(source: ListSource.Filtered) {
        val here = _screen.value
        val picked = (here as? Screen.Games)?.entries?.getOrNull(_selection.value.index)?.game?.path
        scope.launch {
            val entries = host.entriesFor(source.parent)
            if (_screen.value !== here) return@launch
            if (entries.isEmpty()) { host.leaveList(source.parent); return@launch }
            val at = entries.indexOfPath(picked) ?: listSearchFrom
            host.showList(host.freshSource(source.parent), entries, at)
        }
    }
}
