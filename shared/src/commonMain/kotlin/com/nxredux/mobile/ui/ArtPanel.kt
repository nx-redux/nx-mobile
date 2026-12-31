package com.nxredux.mobile.ui

import kotlinx.coroutines.flow.SharedFlow
import com.nxredux.mobile.ui.components.ScrollPresses
import com.nxredux.mobile.library.GameEntry
import com.nxredux.mobile.library.path
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.scraper.ArtOption
import com.nxredux.mobile.scraper.ArtOptionStore
import com.nxredux.mobile.scraper.ArtOptionsPort
import com.nxredux.mobile.scraper.ArtSlot
import com.nxredux.mobile.scraper.GameChoice
import com.nxredux.mobile.scraper.ItemStatus
import com.nxredux.mobile.scraper.MixCompositor
import com.nxredux.mobile.scraper.OptionImage
import com.nxredux.mobile.scraper.QuietMatch
import com.nxredux.mobile.scraper.ScraperSystems
import com.nxredux.mobile.scraper.SourceId
import com.nxredux.mobile.scraper.fileSlot
import com.nxredux.mobile.settings.AppSettings
import com.nxredux.mobile.settings.BackdropArt
import com.nxredux.mobile.settings.CarouselArt
import com.nxredux.mobile.settings.GameListArt
import com.nxredux.mobile.settings.GridArt
import com.nxredux.mobile.settings.VerticalListAlignment
import com.nxredux.mobile.tryOrAny
import com.nxredux.mobile.ui.pad.NxButton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/** The game menu's art item: none (no source knows the game), Fetch art (no art yet) or Change art. */
enum class ArtMenuItem { NONE, FETCH, CHANGE }

/** The art panel's step: the game's art being fetched (Fetch art), its options being read or searched, or the options. */
enum class ArtPanelPhase {
    FETCHING, LOADING, READY;

    /** The options are still coming: the panel's line is a wait, with the spinner. */
    val waits: Boolean get() = this == FETCHING || this == LOADING
}

/** One option in the panel: its [label] (source and note), its preview once loaded, [failed] when it could not be. */
data class ArtTile(val option: ArtOption, val label: String, val image: ContentRef?, val failed: Boolean)

/**
 * One art kind's tab: its file [slot] (SCREENSHOT, BOX_3D, BOX_2D, WHEEL, MIX, SQUARE, LANDSCAPE, PORTRAIT or HERO), its
 * [title], the file [inUse] (null: none, or deleted), and its choices ([tiles]), each shaped to the art ([aspect]).
 */
data class ArtTab(val slot: ArtSlot, val title: String, val inUse: ContentRef?, val tiles: List<ArtTile>) {
    /**
     * A tile's picture box, width over height: a screenshot's 4:3, a box's 3:4, a wheel's 2:1, a mix's, a square, a
     * landscape's 920:430, a portrait's 2:3, a hero's 1920:620.
     */
    val aspect: Float get() = when (slot) {
        ArtSlot.SCREENSHOT -> 4f / 3f
        ArtSlot.WHEEL -> 2f
        ArtSlot.MIX -> MixCompositor.W.toFloat() / MixCompositor.H
        ArtSlot.SQUARE -> 1f
        ArtSlot.LANDSCAPE -> 920f / 430f
        ArtSlot.PORTRAIT -> 2f / 3f
        ArtSlot.HERO -> 1920f / 620f
        else -> 3f / 4f
    }
}

/** A tab's title. */
internal fun artTabTitle(slot: ArtSlot): String = when (slot) {
    ArtSlot.SCREENSHOT -> "Screenshot"
    ArtSlot.BOX_3D -> "3D box"
    ArtSlot.BOX_2D -> "2D box"
    ArtSlot.WHEEL -> "Wheel"
    ArtSlot.MIX -> "Mix"
    ArtSlot.SQUARE -> "Square"
    ArtSlot.LANDSCAPE -> "Landscape"
    ArtSlot.PORTRAIT -> "Portrait"
    ArtSlot.HERO -> "Hero"
    else -> slot.name
}

/** A tab's choices per row: hero art 2, landscape art 3, the other wide kinds 4, the boxes, squares and portraits 5. */
internal fun artTabColumns(slot: ArtSlot): Int = when (slot) {
    ArtSlot.HERO -> 2
    ArtSlot.LANDSCAPE -> 3
    ArtSlot.BOX_3D, ArtSlot.BOX_2D, ArtSlot.SQUARE, ArtSlot.PORTRAIT -> 5
    else -> 4
}

/** The game's file in use for [slot]. */
private fun inUseOf(g: GameEntry, slot: ArtSlot): ContentRef? = when (slot) {
    ArtSlot.SCREENSHOT -> g.screenshotRef
    ArtSlot.BOX_3D -> g.boxartRef
    ArtSlot.BOX_2D -> g.box2dRef
    ArtSlot.WHEEL -> g.wheelRef
    ArtSlot.MIX -> g.mixRef
    ArtSlot.SQUARE -> g.squareRef
    ArtSlot.LANDSCAPE -> g.landscapeRef
    ArtSlot.PORTRAIT -> g.portraitRef
    ArtSlot.HERO -> g.heroRef
    else -> null
}

/**
 * "Which game is this?" over the tabs for one [source] of [sources] (L1 / R1): its [choices], the game's [current] id
 * there, [focus] over the choices then "Search another name…" (at the choices' count), [loading] while asked,
 * [offline] when the source could not be. ScreenScraper's: [system] the console searched; [consoles] the focus in
 * "Which console?" ([ScraperSystems.searchConsoles]) while a typed name waits for its console (null: not open).
 */
data class GamePick(
    val source: String,
    val sources: List<String>,
    val choices: List<GameChoice>,
    val current: String?,
    val focus: Int,
    val loading: Boolean,
    val offline: Boolean,
    val system: Int? = null,
    val consoles: Int? = null,
)

/**
 * Layouts' art settings together, as the screens draw them ([AppState.artLayout]): the box kind the panel header, the
 * Game Switcher and the top screen show ([backdrop], [AppSettings.boxKind]), List art, the game lists' Art type
 * ([carousel]), the Grid's Art type ([grid]) and their Backdrop switch ([picture]).
 */
data class ArtLayout(
    val backdrop: BackdropArt, val list: GameListArt, val carousel: CarouselArt, val picture: Boolean, val grid: GridArt,
    val homeList: GameListArt = GameListArt.DEFAULT,   // List Home's own List art ([AppSettings.homeListArt])
    val homeListBadges: Boolean = false,   // List Home's word after each name ([AppSettings.homeListBadges])
    val homeGrid: GridArt = GridArt.DEFAULT,   // Home Grid's own Art type ([AppSettings.homeGridArt])
    val homeCarousel: CarouselArt = CarouselArt.DEFAULT,   // Carousel Home's own Art type ([AppSettings.homeCarouselArt])
    val homeBackdrop: Boolean = true,   // Carousel Home's own Backdrop ([AppSettings.homeCarouselBackdrop])
    val homeAlignment: VerticalListAlignment = VerticalListAlignment.DEFAULT,   // Carousel Home's vertical side ([AppSettings.homeCarouselAlignment])
)

/**
 * The d-pad over [tab]'s choices in rows of [columns] from [focus]: LEFT / RIGHT within a row, DOWN to the tile below
 * (the next row's last when it is shorter), UP to the one above.
 */
internal fun artTabMove(tab: ArtTab, columns: Int, focus: Int, button: NxButton): Int {
    val n = tab.tiles.size
    if (n == 0) return focus
    val col = focus % columns
    return when (button) {
        NxButton.LEFT -> if (col > 0) focus - 1 else focus
        NxButton.RIGHT -> if (col < columns - 1 && focus + 1 < n) focus + 1 else focus
        NxButton.DOWN -> if ((focus / columns + 1) * columns < n) minOf(focus + columns, n - 1) else focus
        NxButton.UP -> if (focus >= columns) focus - columns else focus
        else -> focus
    }
}

/**
 * The game has some art on file: a 3D box, a 2D box, a screenshot, a wheel, a mix, or square, landscape, portrait or hero art
 * (Change art, else Fetch art).
 */
internal fun hasAnyArt(g: GameEntry): Boolean =
    g.boxartRef != null || g.box2dRef != null || g.screenshotRef != null || g.wheelRef != null || g.mixRef != null ||
        g.squareRef != null || g.landscapeRef != null || g.portraitRef != null || g.heroRef != null

/**
 * The art panel over a game list: the game ([gamePath], [title], its [console]'s name), one tab per art kind ([tabs], [tab] the one shown),
 * [focus] over the shown tab's choices, [currentKeys] the option in use per file slot ([ArtOptionStore.CLEARED] for a
 * deleted one), [message] when there is something to say. [searching]: the tiles are the ones found so far, the fetch
 * still runs behind them. [gamePick]: "Which game is this?" over the tabs; [confirmDelete]: the kind whose art in use
 * Delete asks about. [canPickGame]: the game has a source to pick it on (Y opens "Which game is this?").
 */
data class ArtPanel(
    val gamePath: String,
    val title: String,
    val phase: ArtPanelPhase,
    val tabs: List<ArtTab>,
    val tab: Int,
    val focus: Int,
    val currentKeys: Map<ArtSlot, String>,
    val message: String?,
    val searching: Boolean = false,
    val gamePick: GamePick? = null,
    val confirmDelete: ArtSlot? = null,
    val console: String = "",
    val canPickGame: Boolean = false,
) {
    /** The tab shown; null before the kinds are read. */
    val current: ArtTab? get() = tabs.getOrNull(tab)
    /** The shown tab's choices: the order [focus] counts in. */
    val tiles: List<ArtTile> get() = current?.tiles.orEmpty()
    /** [t] is the picture in use in its tab. */
    fun isCurrent(t: ArtTile): Boolean = currentKeys[t.option.slot.fileSlot] == t.option.key
}

/**
 * The line [p] says beside the game's name: its message once the shown tab has its list. None while that tab is still
 * looked for, and never [ArtPanelController.STILL_LOOKING], which the spinner tile after the found ones says.
 */
internal fun artPanelNote(p: ArtPanel): String? {
    val tab = p.current ?: return null
    val ready = p.phase == ArtPanelPhase.READY
    val looking = tab.tiles.isEmpty() && (!ready || p.searching)
    return p.message?.takeIf { ready && !looking && it != ArtPanelController.STILL_LOOKING }
}

/**
 * Where a tile's picture starts its fade: whole when the tile is first drawn with it ([hasPicture]: a saved list, a
 * tile scrolled back), clear when the tile waits for it, so only a picture that arrives under the eye fades in.
 */
internal fun artPictureFadeStart(hasPicture: Boolean): Float = if (hasPicture) 1f else 0f

/** A source's name as the panel shows it. */
internal fun artSourceName(source: String): String = when (source) {
    SourceId.SS -> "ScreenScraper"
    SourceId.LIBRETRO -> "libretro"
    SourceId.SGDB -> "SteamGridDB"
    else -> source
}

/** ScreenScraper's region codes in words; any other code is shown in capitals. */
private val REGION_WORDS = mapOf("us" to "USA", "wor" to "World", "eu" to "Europe", "jp" to "Japan")

/**
 * A tile's label: the slot for SteamGridDB, ScreenScraper's region or another source's note, then the source's name
 * ("World · ScreenScraper"). What tells two tiles apart comes first: a narrow tile cuts the end.
 */
internal fun artTileLabel(o: ArtOption): String {
    val name = artSourceName(o.source)
    val extra = when {
        o.source == SourceId.SGDB && o.slot == ArtSlot.GRID -> "Grid"
        o.source == SourceId.SGDB && o.slot == ArtSlot.LANDSCAPE -> "Landscape"
        o.source == SourceId.SGDB && o.slot == ArtSlot.HERO -> "Hero"
        o.source == SourceId.SGDB && o.slot == ArtSlot.SQUARE -> "Square"
        o.source == SourceId.SGDB && o.slot == ArtSlot.PORTRAIT -> "Portrait"
        else -> o.note?.takeIf { it.isNotBlank() }?.let { if (o.source == SourceId.SS) REGION_WORDS[it] ?: it.uppercase() else it }
    }
    return if (extra == null) name else "$extra · $name"
}

/**
 * The game menu's Fetch art and Change art panel: [open] reads the game's kinds ([ArtOptionsPort.kindsOn]) as tabs,
 * then fetches first (Fetch art) or matches the game quietly on SteamGridDB and reads the saved options (Change art);
 * the previews load [PREVIEWS] at once (a dead link's tile leaves the panel). While a fetch or search runs, each
 * source's options join the tabs as it answers, [STILL_LOOKING] showing until the saved list replaces them. When Change
 * art's quiet match finds nothing, the panel opens on "Which game is this?" ([GamePick]); when SteamGridDB can't be
 * asked, on the tabs as stored with [NO_CONNECTION].
 *
 * In the tabs: L1 / R1 switch tabs, A (or a tap) uses a choice ([onPicked] with the game's path after one went through),
 * X searches every source again, Y opens "Which game is this?", MENU asks to delete the art in use, B closes. In the
 * game list: L1 / R1 switch source, A picks a game (the tabs then read again) or asks for a name on the search row, Y
 * asks for a name ([onAskName] with the name to start from; the answer comes back through [searchName]), B goes back.
 * On ScreenScraper a typed name then asks "Which console?" to search it on: UP / DOWN, A searches, B goes back.
 */
class ArtPanelController(
    private val scope: CoroutineScope,
    private val port: ArtOptionsPort,
    private val settings: AppSettings,
    private val onPicked: (String) -> Unit,
    /** Opens a text prompt starting from the given name; its answer goes to [searchName]. */
    private val onAskName: (String) -> Unit = {},
    /** The game as the library shows it now: the art in use after a pick or a game pick. */
    private val resolve: (String) -> Listed? = { null },
    /** Brings art just written into what [resolve] reads. */
    private val refresh: suspend () -> Unit = {},
    /** A game pick went through for the game at this path (its stored info may be another game's now). */
    private val onGamePicked: (String) -> Unit = {},
) {
    companion object {
        /** Previews loaded at once, at most. */
        private const val PREVIEWS = 3
        /** The message while tiles show and the fetch still runs behind them. */
        const val STILL_LOOKING = "Still looking…"
        /** The message when SteamGridDB could not be asked on open. */
        const val NO_CONNECTION = "No connection"
    }

    private val _panel = MutableStateFlow<ArtPanel?>(null)
    /** The open panel; null while closed. */
    val panel: StateFlow<ArtPanel?> = _panel.asStateFlow()
    private val scroll = ScrollPresses()
    /** UP and DOWN on a tab without tiles, which scroll it. */
    val scrollSteps: SharedFlow<Int> get() = scroll.steps
    /** The kinds, the match, the fetch, the list and its previews; cancelled on close, Search again and a game pick. */
    private var load: Job? = null
    /** A pick or a delete being written; one at a time. */
    private var picking: Job? = null
    /** The game list's choices being asked for. */
    private var choosing: Job? = null
    /** The shown list's note from the sources (why some are missing), kept under a pick's message. */
    private var note: String? = null
    /** The picks (and deletes) made over the current load's tiles: they keep their mark over its final list, whenever that was read. */
    private var picksHere: Map<ArtSlot, String> = emptyMap()
    /** The open game's "Which game is this?" sources ([ArtOptionsPort.gameSources]); empty until read. */
    private var sources: List<String> = emptyList()
    /** The name the game list last searched for; null: the game's own. */
    private var askedName: String? = null
    /** The console ScreenScraper last searched on; null: the game's own. */
    private var askedSystem: Int? = null
    /** A name typed on ScreenScraper's list, searched once its console is chosen. */
    private var typedName: String? = null

    /** Opens the panel for [entry]; [fetchFirst]: Fetch art (the game's art is fetched before the list shows). */
    fun open(entry: Listed, fetchFirst: Boolean) {
        load?.cancel(); choosing?.cancel()
        sources = emptyList(); askedName = null; askedSystem = null; picksHere = emptyMap()
        val path = entry.game.path
        _panel.value = ArtPanel(
            path, entry.shown, if (fetchFirst) ArtPanelPhase.FETCHING else ArtPanelPhase.LOADING,
            tabs = emptyList(), tab = 0, focus = 0, currentKeys = emptyMap(), message = null, console = entry.system.displayName,
        )
        load = scope.launch {
            val kinds = tryOrAny({ emptyList() }) { port.kindsOn(path) }
            _panel.update { it?.takeIf { p -> p.gamePath == path }?.copy(tabs = kinds.map { k -> ArtTab(k, artTabTitle(k), inUseOf(entry.game, k), emptyList()) }) ?: it }
            sources = tryOrAny({ emptyList() }) { port.gameSources(path) }
            _panel.update { it?.takeIf { p -> p.gamePath == path }?.copy(canPickGame = sources.isNotEmpty()) ?: it }
            val match = if (!fetchFirst && port.sgdbOn) tryOrAny({ QuietMatch.OFFLINE }) { port.quietMatch(path) } else QuietMatch.NOT_NEEDED
            if (match == QuietMatch.OFFLINE) return@launch list(path, fetchFirst, searchAgain = false, autoSearch = false, offline = true)
            if (match == QuietMatch.NOT_FOUND) _panel.value?.takeIf { it.gamePath == path }?.let { openGamePick(it, SourceId.SGDB) }
            list(path, fetchFirst, searchAgain = false, autoSearch = !fetchFirst)
        }
    }

    /** Closes the panel; its load stops (a pick already going through still finishes). */
    fun close() {
        load?.cancel(); load = null
        choosing?.cancel(); choosing = null
        _panel.value = null
    }

    /** A pad press while the panel is open: the delete confirm's, the game list's, else the tabs' (see the class). */
    fun onButton(b: NxButton) {
        val p = _panel.value ?: return
        p.confirmDelete?.let { slot ->
            when (b) {
                NxButton.A -> delete(p, slot)
                NxButton.B -> _panel.value = p.copy(confirmDelete = null)
                else -> {}
            }
            return
        }
        p.gamePick?.let { return onGamePickButton(p, it, b) }
        if (b == NxButton.B) return close()
        if (p.tiles.isEmpty() && scroll.press(b)) return
        // The tabs show, and take a tap, while the pictures are still coming.
        if (b == NxButton.L1 || b == NxButton.R1) return selectTab(p.tab + if (b == NxButton.R1) 1 else -1)
        if (p.phase != ArtPanelPhase.READY) return
        val tab = p.current ?: return
        when (b) {
            NxButton.A -> p.tiles.getOrNull(p.focus)?.let { pick(p, it) }
            NxButton.X -> searchAgain(p)
            NxButton.Y -> sources.firstOrNull()?.let { openGamePick(p, it) }
            NxButton.MENU -> if (tab.inUse != null) _panel.value = p.copy(confirmDelete = tab.slot)
            else -> {
                val to = artTabMove(tab, artTabColumns(tab.slot), p.focus, b)
                if (to != p.focus) _panel.value = p.copy(focus = to)
            }
        }
    }

    private fun onGamePickButton(p: ArtPanel, g: GamePick, b: NxButton) {
        g.consoles?.let { at ->
            when (b) {
                NxButton.B -> _panel.value = p.copy(gamePick = g.copy(consoles = null))
                NxButton.UP -> if (at > 0) _panel.value = p.copy(gamePick = g.copy(consoles = at - 1))
                NxButton.DOWN -> if (at < ScraperSystems.searchConsoles.size - 1) _panel.value = p.copy(gamePick = g.copy(consoles = at + 1))
                NxButton.A -> searchOn(p, g, at)
                else -> {}
            }
            return
        }
        when (b) {
            NxButton.B -> { choosing?.cancel(); _panel.value = p.copy(gamePick = null) }
            NxButton.L1, NxButton.R1 -> {
                val at = (g.sources.indexOf(g.source) + if (b == NxButton.R1) 1 else -1).coerceIn(0, g.sources.size - 1)
                if (g.sources[at] != g.source) loadChoices(p, g.sources[at])
            }
            NxButton.UP -> if (g.focus > 0) _panel.value = p.copy(gamePick = g.copy(focus = g.focus - 1))
            NxButton.DOWN -> if (g.focus < g.choices.size) _panel.value = p.copy(gamePick = g.copy(focus = g.focus + 1))
            NxButton.A -> if (!g.loading) g.choices.getOrNull(g.focus)?.let { pickGame(p, it) } ?: askName(p)
            NxButton.Y -> askName(p)
            else -> {}
        }
    }

    /** Shows tab [index] (clamped), its first choice focused. */
    fun selectTab(index: Int) {
        val p = _panel.value ?: return
        if (p.gamePick != null || p.confirmDelete != null || p.tabs.isEmpty()) return
        val to = index.coerceIn(0, p.tabs.size - 1)
        if (to != p.tab) _panel.value = p.copy(tab = to, focus = 0)
    }

    /**
     * A tap on [index]: in the game list a choice (or the search row at the choices' count), else the shown tab's tile;
     * it focuses and acts as A. Nothing while Delete asks.
     */
    fun tap(index: Int) {
        val p = _panel.value ?: return
        if (p.confirmDelete != null) return
        p.gamePick?.let { g ->
            if (g.consoles != null) {
                if (index in ScraperSystems.searchConsoles.indices) searchOn(p, g, index)
                return
            }
            if (g.loading || index !in 0..g.choices.size) return
            _panel.value = p.copy(gamePick = g.copy(focus = index))
            return onButton(NxButton.A)
        }
        if (p.phase != ArtPanelPhase.READY || index !in p.tiles.indices) return
        val now = p.copy(focus = index)
        _panel.value = now
        pick(now, now.tiles[index])
    }

    /**
     * The name typed for the game list ([onAskName]'s answer): SteamGridDB searched for it, ScreenScraper once
     * "Which console?" is answered (its focus on the console searched last).
     */
    fun searchName(name: String) {
        val p = _panel.value ?: return
        val g = p.gamePick ?: return
        val typed = name.trim().ifEmpty { null }
        if (g.source != SourceId.SS) {
            askedName = typed
            return loadChoices(p, g.source)
        }
        typedName = typed
        val at = ScraperSystems.searchConsoles.indexOfFirst { it.id == g.system }.coerceAtLeast(0)
        _panel.value = p.copy(gamePick = g.copy(consoles = at))
    }

    /** The typed name searched on ScreenScraper on console [at] of [ScraperSystems.searchConsoles]. */
    private fun searchOn(p: ArtPanel, g: GamePick, at: Int) {
        askedName = typedName
        askedSystem = ScraperSystems.searchConsoles[at].id
        loadChoices(p.copy(gamePick = g.copy(consoles = null)), SourceId.SS)
    }

    private fun askName(p: ArtPanel) { onAskName(askedName ?: p.title) }

    private fun openGamePick(p: ArtPanel, source: String) {
        askedName = null; askedSystem = null
        loadChoices(p.copy(gamePick = GamePick(source, sources, emptyList(), null, 0, loading = true, offline = false)), source)
    }

    /** [p] with the game list on [source], its choices asked for (for [askedName] when one was typed). */
    private fun loadChoices(p: ArtPanel, source: String) {
        val g = p.gamePick ?: return
        val path = p.gamePath
        choosing?.cancel()
        _panel.value = p.copy(gamePick = g.copy(source = source, choices = emptyList(), current = null, focus = 0, loading = true, offline = false))
        val name = askedName
        val system = askedSystem.takeIf { source == SourceId.SS }
        choosing = scope.launch {
            val r = tryOrAny({ null }) { port.gameChoices(path, source, name, system) }
            _panel.update { now ->
                val at = now?.gamePick?.takeIf { now.gamePath == path && it.source == source } ?: return@update now
                val choices = r?.choices.orEmpty()
                now.copy(gamePick = at.copy(
                    choices = choices, current = r?.current, loading = false, offline = r == null || r.offline, system = r?.system ?: system,
                    focus = choices.indexOfFirst { it.id == r?.current }.coerceAtLeast(0),
                ))
            }
        }
    }

    /** Saves [choice] as the game's match; the tabs then read again, their art in use refilled by [ArtOptionsPort.pickGame]. */
    private fun pickGame(p: ArtPanel, choice: GameChoice) {
        val path = p.gamePath
        load?.cancel(); choosing?.cancel()
        picksHere = emptyMap()
        _panel.value = p.copy(
            phase = ArtPanelPhase.LOADING, gamePick = null, tabs = p.tabs.map { it.copy(tiles = emptyList()) }, focus = 0,
            message = null, searching = false,
        )
        // Its own job: a close stops the tabs' reload, never the refill half-way.
        val saving = scope.async { tryOrAny({ false }) { port.pickGame(path, choice) }.also { if (it) { onPicked(path); onGamePicked(path) } } }
        load = scope.launch {
            val ok = saving.await()
            if (ok) {
                resolve(path)?.game?.let { g -> _panel.update { now -> now?.takeIf { it.gamePath == path }?.let { withInUse(it, g) } ?: now } }
            }
            list(path, fetchFirst = false, searchAgain = false, autoSearch = false, failed = if (ok) null else "Couldn't use that game")
        }
    }

    private fun searchAgain(p: ArtPanel) {
        load?.cancel()
        _panel.value = p.copy(phase = ArtPanelPhase.LOADING, tabs = p.tabs.map { it.copy(tiles = emptyList()) }, focus = 0, message = null, searching = false)
        picksHere = emptyMap()
        val path = p.gamePath
        load = scope.launch { list(path, fetchFirst = false, searchAgain = true, autoSearch = true) }
    }

    /** [tile] becomes the art in use; the one in use is pickable too, as a pick protects it from later fetches. */
    private fun pick(p: ArtPanel, tile: ArtTile) {
        if (picking?.isActive == true) return
        val path = p.gamePath
        val shown = load   // the list the tile is from: a pick finishing after Search again or a reopen marks nothing
        picking = scope.launch {
            val ok = tryOrAny({ false }) { port.pickOption(path, tile.option) }
            if (ok) onPicked(path)
            val slot = tile.option.slot.fileSlot
            // The same load still running (tiles shown while the fetch goes on) marks it too.
            if (ok && load === shown && _panel.value?.gamePath == path) picksHere = picksHere + (slot to tile.option.key)
            val game = if (ok) resolve(path)?.game else null
            _panel.update { now ->
                when {
                    now?.gamePath != path || load !== shown || now.phase != ArtPanelPhase.READY -> now
                    // Without the library's file, the picked preview stands in for it.
                    ok -> now.copy(
                        currentKeys = now.currentKeys + (slot to tile.option.key), message = listMessage(now),
                        tabs = now.tabs.map { t -> if (t.slot != slot) t else t.copy(inUse = game?.let { inUseOf(it, slot) } ?: t.inUse ?: tile.image) },
                    )
                    else -> now.copy(message = "Couldn't use that picture")
                }
            }
        }
    }

    /** Deletes the art in use in [slot]; it stays deleted ([ArtOptionStore.CLEARED]) until a pick. */
    private fun delete(p: ArtPanel, slot: ArtSlot) {
        _panel.value = p.copy(confirmDelete = null)
        if (picking?.isActive == true) return
        val path = p.gamePath
        val shown = load
        picking = scope.launch {
            val ok = tryOrAny({ false }) { port.deleteArt(path, slot) }
            if (ok) onPicked(path)
            if (ok && load === shown && _panel.value?.gamePath == path) picksHere = picksHere + (slot to ArtOptionStore.CLEARED)
            _panel.update { now ->
                when {
                    now?.gamePath != path -> now
                    ok -> now.copy(
                        currentKeys = now.currentKeys + (slot to ArtOptionStore.CLEARED), message = null,
                        tabs = now.tabs.map { if (it.slot == slot) it.copy(inUse = null) else it },
                    )
                    else -> now.copy(message = "Couldn't delete that picture")
                }
            }
        }
    }

    /** [p]'s tabs with [g]'s files in use, a deleted kind's left empty. */
    private fun withInUse(p: ArtPanel, g: GameEntry): ArtPanel =
        p.copy(tabs = p.tabs.map { t -> t.copy(inUse = if (p.currentKeys[t.slot] == ArtOptionStore.CLEARED) null else inUseOf(g, t.slot)) })

    /**
     * The fetch (when [fetchFirst]), then the list, then each preview, in the load's own coroutine. The options a fetch
     * or search finds on the way show as they come ([withTiles], [ArtPanel.searching]); the final list then replaces
     * them, a dead link's tile not coming back and a pick made meanwhile keeping its mark. [offline]: the list as stored,
     * under [NO_CONNECTION]; [failed]: a message to show over it.
     */
    private suspend fun CoroutineScope.list(
        path: String, fetchFirst: Boolean, searchAgain: Boolean, autoSearch: Boolean, offline: Boolean = false, failed: String? = null,
    ) {
        val loading = this
        val gate = Semaphore(PREVIEWS)
        /** The options whose preview has been asked for (each once per load). */
        val previewing = HashSet<String>()
        /** The dead links dropped from this load's tiles: a list read later must not show them again. */
        val dropped = MutableStateFlow(emptySet<String>())
        fun preview(o: ArtOption) {
            // A kind that is off has no tab and so no tile ([withTiles]): its picture would be downloaded and never drawn.
            if (_panel.value?.takeIf { it.gamePath == path }?.tabs?.none { it.slot == o.slot.fileSlot } == true) return
            if (!previewing.add(o.key)) return
            loading.launch {
                val got = gate.withPermit {
                    tryOrAny({ OptionImage(null) }) { port.optionImage(path, o) }
                }
                if (got.dropped) dropped.update { it + o.key }
                _panel.update { now ->
                    when {
                        now?.gamePath != path -> now
                        got.dropped -> without(now, o.key)   // a dead link: its tile goes
                        else -> now.copy(tabs = now.tabs.map { t ->
                            t.copy(tiles = t.tiles.map { if (it.option.key == o.key) it.copy(image = got.ref, failed = got.ref == null) else it })
                        })
                    }
                }
            }
        }
        val found: suspend (List<ArtOption>) -> Unit = { options ->
            val shown = options.distinctBy { it.key }.filter { it.key !in dropped.value }
            if (shown.isNotEmpty()) {
                _panel.update { now ->
                    now?.takeIf { it.gamePath == path }?.let { withTiles(it, shown).copy(phase = ArtPanelPhase.READY, searching = true, message = STILL_LOOKING) } ?: now
                }
                shown.forEach(::preview)
            }
        }
        val replace = settings.artReplaceExisting
        val result = tryOrAny({
            _panel.update { it?.takeIf { p -> p.gamePath == path }?.copy(phase = ArtPanelPhase.READY, message = "Couldn't read the pictures", searching = false) ?: it }
            return
        }) {
            var fetchNote: String? = null
            if (fetchFirst) {
                val r = port.fetchGame(path, replace, wide = true, found)
                if (r.status == ItemStatus.ERROR) fetchNote = fetchResultText(r)
                _panel.update { it?.takeIf { p -> p.gamePath == path && p.phase == ArtPanelPhase.FETCHING }?.copy(phase = ArtPanelPhase.LOADING) ?: it }
            }
            // After its own Fetch art, the list as that fetch left it: a wide pass cut short is not run again here.
            port.artOptions(path, replace, searchAgain, autoSearch, found).let { if (it.note == null && fetchNote != null) it.copy(note = fetchNote) else it }
        }
        note = listOfNotNull(NO_CONNECTION.takeIf { offline }, failed, result.note).joinToString(" · ").ifEmpty { null }
        // What was fetched before the list was read is in the library by now: the art in use follows it.
        tryOrAny({}) { refresh() }
        val game = resolve(path)?.game
        // One tile per key: the grid's item keys and the preview updates go by it.
        val options = result.options.distinctBy { it.key }.filter { it.key !in dropped.value }
        _panel.update {
            it?.takeIf { p -> p.gamePath == path }?.let { p ->
                val early = p.phase == ArtPanelPhase.READY && p.searching
                val q = withTiles(p, options)
                val currentKeys = result.currentKeys + picksHere
                // The picture in use in the shown tab has the focus; tiles shown early keep it where it is.
                val current = q.tiles.indexOfFirst { t -> currentKeys[t.option.slot.fileSlot] == t.option.key }
                q.copy(
                    phase = ArtPanelPhase.READY, searching = false, currentKeys = currentKeys,
                    tabs = q.tabs.map { t -> t.copy(inUse = if (currentKeys[t.slot] == ArtOptionStore.CLEARED) null else game?.let { inUseOf(it, t.slot) } ?: t.inUse) },
                    focus = if (early) q.focus else if (current >= 0) current else 0, message = note,
                )
            } ?: it
        }
        options.forEach(::preview)
    }

    /**
     * [p] with the tiles for [options] in their order (one already shown keeps its preview, one not listed goes), each
     * in its kind's tab (an option of a kind that is off left out). A shown panel's focus stays on the same tile (or the
     * nearest place when its tile went); one not shown yet starts on the first.
     */
    private fun withTiles(p: ArtPanel, options: List<ArtOption>): ArtPanel {
        val have = p.tabs.flatMap { it.tiles }.associateBy { it.option.key }
        val tiles = options.map { have[it.key] ?: ArtTile(it, artTileLabel(it), image = null, failed = false) }
        val tabs = p.tabs.map { t -> t.copy(tiles = tiles.filter { it.option.slot.fileSlot == t.slot }) }
        val now = tabs.getOrNull(p.tab)?.tiles.orEmpty()
        val focus = if (p.phase != ArtPanelPhase.READY) 0 else {
            p.tiles.getOrNull(p.focus)?.let { f -> now.indexOfFirst { it.option.key == f.option.key }.takeIf { it >= 0 } }
                ?: minOf(p.focus, (now.size - 1).coerceAtLeast(0))
        }
        return p.copy(tabs = tabs, focus = focus)
    }

    /** [p] without the tile for [key]: the focus stays on the same tile of the shown tab. */
    private fun without(p: ArtPanel, key: String): ArtPanel {
        val at = p.tabs.indexOfFirst { t -> t.tiles.any { it.option.key == key } }
        if (at < 0) return p
        val i = p.tabs[at].tiles.indexOfFirst { it.option.key == key }
        val tabs = p.tabs.mapIndexed { n, t -> if (n == at) t.copy(tiles = t.tiles.filter { it.option.key != key }) else t }
        if (at != p.tab) return p.copy(tabs = tabs)
        val count = tabs[at].tiles.size
        val focus = when {
            p.focus > i -> p.focus - 1
            p.focus == i && i == count && i > 0 -> i - 1   // it was the last tile: the one before it
            else -> p.focus
        }
        return p.copy(tabs = tabs, focus = focus)
    }

    /** [p]'s message: [STILL_LOOKING] while it is [ArtPanel.searching], else the sources' note. */
    private fun listMessage(p: ArtPanel): String? = if (p.searching) STILL_LOOKING else note
}
