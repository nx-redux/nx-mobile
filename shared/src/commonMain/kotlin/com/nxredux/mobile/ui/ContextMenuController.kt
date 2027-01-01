package com.nxredux.mobile.ui

import com.nxredux.mobile.library.CollectionRename
import com.nxredux.mobile.library.CollectionWrite
import com.nxredux.mobile.library.Collections
import com.nxredux.mobile.library.GameEntry
import com.nxredux.mobile.library.GameMarks
import com.nxredux.mobile.library.Names
import com.nxredux.mobile.library.Sidecars
import com.nxredux.mobile.library.SystemFolder
import com.nxredux.mobile.library.lines
import com.nxredux.mobile.library.path
import com.nxredux.mobile.runner.CoreRegistry
import com.nxredux.mobile.settings.AndroidNames
import com.nxredux.mobile.settings.AppSettings
import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.storage.GamePath
import com.nxredux.mobile.storage.Recents
import com.nxredux.mobile.storage.Shortcut
import com.nxredux.mobile.storage.Shortcuts
import com.nxredux.mobile.storage.ToolPins
import com.nxredux.mobile.storage.UserDataStore
import com.nxredux.mobile.tryOr
import com.nxredux.mobile.tryOrAny
import com.nxredux.mobile.ui.components.ListSelection
import com.nxredux.mobile.ui.pad.NxButton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** The context menu a screen hosts: a game list's, the main menu's over a game or tool row, or the app drawer's; null elsewhere. */
internal val Screen.contextMenu: ContextMenu?
    get() = when (this) { is Screen.Games -> menu; is Screen.Systems -> menu; is Screen.ToolApps -> menu; else -> null }

/**
 * What [ContextMenuController] needs from [AppState] that is AppState's own state or behaviour. Nothing here is a
 * copy: pins, the main-menu rows, the index, the playable cache and the collections flag stay single-sourced there.
 */
internal interface ContextMenuHost {
    /** shortcuts.txt as last read (read only; a pin change is written, then [rebuildMainRows] re-reads it). */
    val pins: List<Shortcut>

    /** tool-pins.txt as last read or written (app-private; never shortcuts.txt). */
    val toolPins: List<String>

    /** Kids Mode is on: nothing is pinned on Home (its pinned tools are hidden), so no menu offers Pin. */
    val kidsOn: Boolean get() = false

    /** The menu offers Add home screen icon for [entry] (the launcher can pin, Kids Mode is off, the game can launch). */
    fun phoneShortcutOffered(entry: Listed): Boolean = false

    /** Asks the phone's launcher to pin [entry]. */
    fun pinToPhone(entry: Listed) {}

    /** Layouts shows the Home tab: with it hidden a pin has nowhere to show, so no menu offers Pin to Home or Unpin from Home. */
    val homeShown: Boolean get() = true

    /** Kids Mode limits the menu to play (a play window or a timed unlock): game menus offer only [ContextMenus.kidsPlayItems]. */
    val kidsRestricted: Boolean get() = false

    /** Writes [keys] ([pinKey]s) as the tool pins off the main thread, then keeps them in memory; false (nothing changed) when the write fails. */
    suspend fun writeToolPins(keys: List<String>): Boolean

    /** Moves the list highlight to [index] (a long press on a row that was not highlighted). */
    fun select(index: Int)

    /** Shows [text] as the one-line notice (clears itself after a few seconds). */
    fun showNotice(text: String)

    /** Rebuilds the main menu's tabs (re-reading pins, recents and the collection names). */
    suspend fun rebuildMainRows()

    /** [name]'s file was just written: its count on the Collections tab is counted again (after the next rebuild). */
    fun collectionChanged(name: String)

    /** On the main menu (rebuilt): the highlight goes to the collection [name]'s row, wherever the rebuild sorted it. */
    fun selectCollection(name: String)

    /** The main menu's context menu closed: the tabs it held back ([AppState]'s swap waits while one is open) show now. */
    fun menuClosed()

    /** Rebuilds the open list or main menu after an action; [select]: put the row on that game path. */
    suspend fun refreshOpenList(select: String? = null)

    /** A full scan (a stale list after a rename). */
    fun rescan()

    /** A full scan, then the list of the console it placed the game [path] on. */
    fun rescanTo(path: String)

    /** The launcher label of the Android app [id]; null when it is not installed. */
    fun androidLabel(id: String): String? = null

    /** Rebuilds the Android games console (and the rows showing it) after its apps' names changed. */
    suspend fun rebuildAndroidConsole() {}

    /** Adds the app [id] to the Apps tab (last) or removes it ([on] false); the drawer's marks and the tabs follow. */
    suspend fun setInTools(id: String, on: Boolean) {}

    /** Hides the app [id] from the drawer (and takes it out of Tools) or unhides it; an open drawer is listed again. */
    fun setAppHidden(id: String, hidden: Boolean) {}

    /** Puts the app [id] in the Android games console: it leaves the drawer and Tools, its Home pin becomes the game's. */
    suspend fun addToAndroidGames(id: String) {}

    /** Takes the app [id] out of the Android games console: it is an app in the drawer again. */
    suspend fun removeFromAndroidGames(id: String) {}

    /** [id] is an app the user installed: the drawer offers Uninstall. */
    fun canUninstall(id: String): Boolean = false

    /** Asks Android to uninstall [id]; false when it cannot be asked. */
    fun uninstallApp(id: String): Boolean = false

    /** Opens Android's App info page for [id]; false when it cannot be opened. */
    fun openAppInfo(id: String): Boolean = false

    /** Saves [entry]'s [marks] and has the lists' games carry them (nothing is redrawn yet); false when they could not be saved. */
    suspend fun setMarks(entry: Listed, marks: GameMarks): Boolean

    /** Hides or unhides [entry]'s game (shared with the hidden list's direct unhide). */
    suspend fun applyHidden(entry: Listed, hidden: Boolean, closeMenu: Boolean)

    /**
     * Renames [game] to [name] in the index in memory and on disk and refreshes the playable cache. False when there
     * is no index in memory or the rename changed nothing (a stale list): the caller rescans.
     */
    suspend fun renameInIndex(game: GameEntry, name: String): Boolean

    /** Game Settings: the settings page for [entry]'s own tag, writing its `<rom>.cfg`; B comes back to this list. */
    fun openGameSettings(entry: Listed)

    /** After a tag switch's sidecar write (and copy prompt): moves the game in the index and opens the new tag's list. */
    fun finishSwitch(game: GameEntry, from: SystemFolder, tag: String)

    /** After a tag switch's sidecar write: moves the game in the index and rebuilds the menu's rows; false on a stale list. */
    suspend fun moveInIndex(game: GameEntry, from: SystemFolder, toTag: String): Boolean

    /** The art item [entry]'s menu offers: none, Fetch art (no art yet) or Change art. */
    fun artMenu(entry: Listed): ArtMenuItem = ArtMenuItem.NONE

    /** Opens the art panel for [entry]; [fetchFirst]: Fetch art (its art is fetched first), else Change art. */
    fun openArtPanel(entry: Listed, fetchFirst: Boolean) {}

    /** [entry] can be played over netplay here (the platform has netplay, and the game's tag has it now). */
    fun netplayOffered(entry: Listed): Boolean = false

    /** Netplay: opens the Netplay sheet over the list for [entry]. */
    fun openNetplay(entry: Listed) {}

    /** Y Netplay is not in the hint bar (hidden alone or with the bar): a game's menu leads with Netplay. */
    val netplayInMenu: Boolean get() = false

    /** Layouts hides the game lists' Details panel icon and hint, and the panel opens on [entry]: its menu offers it. */
    fun achievementsInMenu(entry: Listed): Boolean = false

    /** The panel's name on its menu row ([panelLabel]). */
    val panelName: String get() = gameInfoLabel(true)

    /** Opens the Details panel on the game list's highlighted game. */
    fun openAchievements() {}

    /** [entry] has a save state to resume (what A does on it); read off the main thread. */
    suspend fun canResume(entry: Listed): Boolean = false

    /** The menu's Play from start: launches [entry] without its save state. */
    fun playFromStart(entry: Listed) {}

    /**
     * A resumes a game's save state (Settings → Emulation → A resumes); off, a game's menu offers Resume instead of
     * Play from start.
     */
    val aResumes: Boolean get() = true

    /** The menu's Resume: continues [entry] from its save state. */
    fun resumeGame(entry: Listed) {}

    /** The tabs Layouts hides that have content, for MENU's hidden-tab items; empty while a hidden tab is pushed. */
    fun hiddenTabs(): List<MenuCategory> = emptyList()

    /** The label of the app on the top screen, if any: the main menu's menus end with the actions on it and [bottomApp] ([topScreenItems]). */
    val topApp: String? get() = null

    /** The label of the app last opened on the bottom screen, if any; kept while the top is free. */
    val bottomApp: String? get() = null

    /** Runs [action] on the apps, telling the player of an app that could not be opened. */
    fun runTopScreenAction(action: TopScreenAction) {}

    /** Opens [category], a hidden tab, over the main menu. */
    fun openHiddenTab(category: MenuCategory) {}
}

/**
 * The context menu, hosted by a game list or the main menu (a game or tool row): its navigation, prompts and actions
 * (pin, hide, rename, collections, Game Settings, the Emulator / Console switch). The menu itself lives in the host screen
 * ([Screen.Games.menu], [Screen.Systems.menu]) of [AppState]'s screen flow; this class keeps no state of its own.
 */
internal class ContextMenuController(
    private val scope: CoroutineScope,
    private val _screen: MutableStateFlow<Screen>,
    private val _selection: StateFlow<ListSelection>,
    private val _error: MutableStateFlow<String?>,
    private val userData: UserDataStore,
    private val settings: AppSettings,
    private val sidecars: Sidecars,
    private val collections: Collections,
    private val recentsLock: Mutex,
    private val host: ContextMenuHost,
) {
    private fun setMenu(m: ContextMenu?) {
        val s = _screen.value
        _screen.value = when (s) {
            is Screen.Games -> s.copy(menu = m)
            is Screen.Systems -> s.copy(menu = m)
            is Screen.ToolApps -> s.copy(menu = m)
            else -> s
        }
        if (m == null && s.isMainMenu && s.contextMenu != null) host.menuClosed()   // the Games tab too
    }

    /** The menu's game; every game item is offered only on a menu with an entry ([act] closes a tool menu otherwise). */
    private val ContextMenu.game: Listed get() = checkNotNull(entry) { "a game action on a tool menu" }

    /** The open screen is a console's own game list (or a search inside one): a tag switch there follows the game to its new console. */
    private fun inConsoleList(): Boolean = (_screen.value as? Screen.Games)?.source?.base is ListSource.Console

    /**
     * MENU or a long press on row [index] (null = the highlighted row): a game list's menu; on the main menu, the row's
     * own items ([rowMenu]), then the hidden tabs ([openTabMenu]'s items).
     */
    fun openContextMenu(index: Int? = null) {
        when (val s = _screen.value) {
            is Screen.Games -> {
                if (s.menu?.busy == true) return
                val i = index ?: _selection.value.index
                val e = s.entries.getOrNull(i) ?: return
                if (s.source == ListSource.Hidden) return
                if (index != null) host.select(i)
                if (!e.system.unassigned && !e.system.android) {
                    if (s.menu != null) return
                    // The save is read off the main thread, so the menu opens when it is known (neither the list nor the highlight may have moved on).
                    scope.launch {
                        val resume = host.canResume(e)
                        if (_screen.value !== s || _selection.value.index != i) return@launch
                        gameMenu(s, e, canResume = resume)
                    }
                } else {
                    gameMenu(s, e, canResume = false)
                }
            }
            is Screen.Systems -> {
                if (s.menu?.busy == true || s.layoutMenu != null) return
                val i = index ?: _selection.value.index
                val row = s.rows.getOrNull(i)
                // The hidden tabs after the item's own items; a row without a menu (a console, Pick a game, an empty
                // tab) gets one holding just these. A pushed tab never offers them again.
                val tabs = mainMenuItems(s.pushed)
                fun show(fromStart: Boolean) {
                    val own = rowMenu(row, fromStart, s.category)?.let(::forKids)
                    val menu = when {
                        own != null -> own.copy(items = own.items + tabs)
                        tabs.isNotEmpty() -> ContextMenu(null, tabs, title = APP_NAME)
                        else -> return
                    }
                    if (index != null && row != null) host.select(i)
                    _screen.value = s.copy(menu = menu)
                }
                // A Home game's save state is read off the main thread, as a game list's: Play from start leads when it has one.
                val game = row.listed()?.takeIf { !it.system.unassigned && !it.system.android }
                val at = _selection.value.index
                if (game == null) show(fromStart = false)
                else scope.launch {
                    val resume = host.canResume(game)
                    // The main menu moved on (or a menu opened), or the highlight left the row, meanwhile.
                    if (_screen.value !== s || _selection.value.index != at) return@launch
                    show(resume)
                }
            }
            // The app drawer: the app's Tools, Home and Android games items.
            is Screen.ToolApps -> {
                if (s.menu?.busy == true) return
                val i = index ?: _selection.value.index
                val app = s.apps.getOrNull(i) ?: return
                if (index != null) host.select(i)
                val tool = ToolRow(ToolKind.APP, app.label, null, appId = app.id)
                _screen.value = s.copy(menu = ContextMenu(null, ContextMenus.drawerItems(inTools = app.shown, pinned = tool.pinKey in host.toolPins, pin = !host.kidsOn && host.homeShown, hidden = app.hidden, uninstall = host.canUninstall(app.id)), tool = tool))
            }
            else -> Unit
        }
    }

    /**
     * A long press on the tab row or the single-tab title (a [Screen.Systems] tab or the Games tab): the hidden-tab items
     * alone (nothing when none is hidden, or over a pushed tab). True when the menu opened.
     */
    fun openTabMenu(): Boolean {
        val s = _screen.value
        if (s.contextMenu != null || s.menuPushed) return false
        when (s) {
            is Screen.Systems -> if (s.search != null || s.layoutMenu != null) return false
            is Screen.Games -> if (!s.isTab || s.search != null || s.layoutMenu != null) return false
            else -> return false
        }
        val items = hiddenTabItems()
        if (items.isEmpty()) return false
        setMenu(ContextMenu(null, items, title = APP_NAME))
        return true
    }

    /**
     * Opens the actions on the apps alone, as the floating top-screen button does, over a pushed tab too; false with none,
     * a menu already open, or search or the Layout dropdown open.
     */
    fun openTopScreenMenu(): Boolean {
        val s = _screen.value
        if (s.contextMenu != null) return false
        when (s) {
            is Screen.Systems -> if (s.search != null || s.layoutMenu != null) return false
            is Screen.Games -> if (s.search != null || s.layoutMenu != null) return false
            else -> Unit
        }
        val items = topScreenItems(host.topApp, host.bottomApp)
        if (items.isEmpty()) return false
        setMenu(ContextMenu(null, items, title = "Top screen"))
        return true
    }

    /** What every main menu menu ends with: the hidden tabs (none over a pushed tab), then the actions on the apps holding the screens. */
    private fun mainMenuItems(pushed: Boolean): List<ContextItem> = (if (pushed) emptyList() else hiddenTabItems()) +
        topScreenItems(host.topApp, host.bottomApp)

    /** The hidden-tab items, only a kid's ([ContextMenus.kidsPlayItems]) while Kids Mode limits the menu. */
    private fun hiddenTabItems(): List<ContextItem> =
        ContextMenus.hiddenTabItems(host.hiddenTabs()).let { if (host.kidsRestricted) ContextMenus.kidsPlayItems(it) else it }

    /**
     * Kids Mode began limiting the menu: a submenu (Emulator, Console, Add to collection) or text prompt a parent left open
     * closes, since none of them is a kid's. A top-level menu stays; [act] refuses its library items.
     */
    fun onKidsRestricted() {
        val m = _screen.value.contextMenu ?: return
        if (host.kidsRestricted && (m.sub != null || m.prompt != null)) closeContextMenu()
    }

    /** Opens [s]'s menu on [e]; [canResume]: it has a save state, so Play from start leads. */
    private fun gameMenu(s: Screen.Games, e: Listed, canResume: Boolean) {
        val own = gameItems(s.source, e, canResume)
            .let { if (host.kidsRestricted) ContextMenus.kidsPlayItems(it) else it }
        // The Games tab is the main menu: the hidden tabs after the game's items, as a main menu row's ([mainMenuItems]).
        val all = if (s.isTab) own + mainMenuItems(pushed = s.tabBar?.pushed == true) else own
        if (all.isEmpty()) return
        _screen.value = s.copy(menu = ContextMenu(e, all))
    }

    private fun gameItems(source: ListSource, e: Listed, canResume: Boolean): List<ContextItem> {
        val items = ContextMenus.itemsFor(
            source, e, pinned = pinned(e), art = host.artMenu(e), netplay = host.netplayOffered(e),
            canResume = canResume, netplayLeads = host.netplayInMenu, aResumes = host.aResumes,
        ).let { if (host.homeShown) it else ContextMenus.withoutPins(it) }
            .let { phoneItem(e, it) }
        // The Details panel while Layouts hides its icon and hint.
        return if (host.achievementsInMenu(e)) ContextMenus.withPanel(items, host.panelName) else items
    }

    /** [items] with Add home screen icon when it is offered for [e]. */
    private fun phoneItem(e: Listed, items: List<ContextItem>): List<ContextItem> =
        if (host.phoneShortcutOffered(e)) ContextMenus.withPhoneShortcut(items) else items

    /** [e] is pinned: an Android game in [AppSettings.androidPins], any other in shortcuts.txt. */
    private fun pinned(e: Listed): Boolean =
        if (e.system.android) e.game.fileName in settings.androidPins else host.pins.any { it.path in e.game.lines }

    /** [m] with only a kid's items while Kids Mode limits the menu ([ContextMenuHost.kidsRestricted]); null when none is left. */
    private fun forKids(m: ContextMenu): ContextMenu? =
        if (!host.kidsRestricted) m else ContextMenus.kidsPlayItems(m.items).takeIf { it.isNotEmpty() }?.let { m.copy(items = it) }

    /** A main-menu row's menu on [category]'s tab; null for a row without one (a console, Pick a game, Kids Mode's Apps). */
    private fun rowMenu(row: MainRow?, fromStart: Boolean, category: MenuCategory?): ContextMenu? = when (row) {
        is MainRow.Collection -> ContextMenu(null, ContextMenus.collectionItems(), collection = row.name)
        is MainRow.Pin, is MainRow.Shelf, is MainRow.Continue -> row.listed()?.let { e ->
            gameItems(ListSource.AllGames, e, canResume = fromStart).takeIf { it.isNotEmpty() }?.let { ContextMenu(e, it) }
        }
        is MainRow.Tool -> if (row.row.kind == ToolKind.KIDS_LOCK || category == MenuCategory.APPS) null   // Kids Mode's Lock and Apps: no menu
            else ContextMenus.toolItems(pinned = row.row.pinKey in host.toolPins, app = row.row.kind == ToolKind.APP, pin = !host.kidsOn && host.homeShown)
                .takeIf { it.isNotEmpty() }?.let { ContextMenu(null, it, tool = row.row) }
        is MainRow.PinnedTool -> ContextMenu(null, ContextMenus.toolItems(pinned = true), tool = row.row)
        else -> null
    }

    fun closeContextMenu() = setMenu(null)

    /** Tap on a menu row: highlight it (a second tap on the highlighted row is [menuOpen]). */
    fun menuSelect(i: Int) {
        val m = _screen.value.contextMenu?.takeIf { !it.busy } ?: return
        setMenu(if (m.sub != null) m.copy(sub = m.sub.copy(index = i)) else m.copy(index = i))
    }

    fun menuOpen() { _screen.value.contextMenu?.let { onMenuButton(it, NxButton.A) } }

    fun onMenuButton(m: ContextMenu, button: NxButton) {
        if (m.busy) return   // a choice is being applied; rebuilding the screen ends this
        // A submenu or prompt that opened as Parent mode ended (an async collection picker) is no kid's either.
        if (host.kidsRestricted && (m.sub != null || m.prompt != null)) { closeContextMenu(); return }
        m.prompt?.let { p -> onPromptButton(m, p, button); return }
        m.sub?.let { sub ->
            when (button) {
                NxButton.UP, NxButton.DOWN ->
                    setMenu(m.copy(sub = sub.copy(index = menuStep(sub.index, sub.values.size, button))))
                NxButton.A -> chooseSub(m, sub)
                NxButton.B -> setMenu(m.copy(sub = null))
                NxButton.MENU -> closeContextMenu()
                else -> Unit
            }
            return
        }
        when (button) {
            NxButton.UP, NxButton.DOWN, NxButton.LEFT, NxButton.RIGHT, NxButton.L1, NxButton.R1 ->
                setMenu(m.copy(index = contextMenuStep(m.items, m.index, button)))
            NxButton.A -> act(m, m.items[m.index].kind)
            NxButton.B, NxButton.MENU -> closeContextMenu()
            else -> Unit
        }
    }

    /** The text prompt's live text (the composable reports every change), so A can confirm with it. */
    fun menuDraft(text: String) {
        val m = _screen.value.contextMenu?.takeIf { !it.busy && !host.kidsRestricted } ?: return
        when (val p = m.prompt) {
            is MenuPrompt.Rename -> setMenu(m.copy(prompt = p.copy(draft = text)))
            is MenuPrompt.NewCollection -> setMenu(m.copy(prompt = p.copy(draft = text)))
            is MenuPrompt.RenameCollection -> setMenu(m.copy(prompt = p.copy(draft = text)))
            else -> Unit
        }
    }

    private fun onPromptButton(m: ContextMenu, p: MenuPrompt, button: NxButton) {
        // A text prompt: the d-pad moves between the field and the buttons ([promptFocusStep]); A on Cancel cancels. A
        // confirm (Delete) is lit by the host's dialog focus ([DialogFocus]) instead.
        if (p.isTextEntry) {
            promptFocusStep(m.promptFocus, button)?.let { setMenu(m.copy(promptFocus = it)); return }
            if (button == NxButton.A && m.promptFocus == 1) { closeContextMenu(); return }
        }
        if (p is MenuPrompt.HideApp && button == NxButton.X) { setMenu(m.copy(prompt = p.copy(dontAsk = !p.dontAsk))); return }
        when (button) {
            NxButton.A -> when (p) {
                is MenuPrompt.Rename -> confirmRename(m, p.draft)
                is MenuPrompt.NewCollection -> confirmNewCollection(m, p.draft)
                is MenuPrompt.RenameCollection -> confirmRenameCollection(m, p)
                is MenuPrompt.DeleteCollection -> deleteCollection(m, p.name)
                is MenuPrompt.HideApp -> hideApp(m.copy(prompt = null), p.id, p.inTools, p.pinned, dontAskAgain = p.dontAsk)
            }
            NxButton.B, NxButton.MENU -> closeContextMenu()
            else -> Unit
        }
    }

    /** A on a menu item. Emulator, Console and Add to collection open their submenus; Rename opens the text prompt. */
    private fun act(m: ContextMenu, kind: ContextKind) {
        // A menu a parent opened stays up when Parent mode ends under it: its library items no longer act.
        if (host.kidsRestricted && !ContextMenus.kidsMayPick(kind)) { closeContextMenu(); return }
        when (kind) {
            ContextKind.PIN_TOOL -> { m.tool?.let { setToolPinned(m, it.pinKey, true) } ?: closeContextMenu(); return }
            ContextKind.UNPIN_TOOL -> { m.tool?.let { setToolPinned(m, it.pinKey, false) } ?: closeContextMenu(); return }
            ContextKind.ADD_TO_TOOLS, ContextKind.REMOVE_FROM_TOOLS -> { m.tool?.appId?.let { setInTools(m, it, kind == ContextKind.ADD_TO_TOOLS) } ?: closeContextMenu(); return }
            ContextKind.HIDE_APP -> { m.tool?.let { askHideApp(m, it) } ?: closeContextMenu(); return }
            ContextKind.UNHIDE_APP -> { m.tool?.appId?.let { id -> menuAction(m) { host.setAppHidden(id, false); done("Unhidden") } } ?: closeContextMenu(); return }
            ContextKind.ADD_TO_ANDROID_GAMES -> { m.tool?.appId?.let { id -> menuAction(m) { host.addToAndroidGames(id); closeContextMenu(); host.showNotice("Added to Android games") } } ?: closeContextMenu(); return }
            ContextKind.APP_INFO, ContextKind.UNINSTALL_APP -> {
                closeContextMenu()
                val tool = m.tool ?: return
                val id = tool.appId ?: return
                // The platform's package receiver relists the drawer once the app is gone.
                val asked = if (kind == ContextKind.APP_INFO) host.openAppInfo(id) else host.uninstallApp(id)
                if (!asked) host.showNotice(if (kind == ContextKind.APP_INFO) "Could not open App info" else "Could not uninstall ${tool.label}")
                return
            }
            ContextKind.RENAME_COLLECTION -> { m.collection?.let { setMenu(m.copy(prompt = MenuPrompt.RenameCollection(it), promptFocus = -1)) } ?: closeContextMenu(); return }
            // A confirm has no field: its focus starts on Delete.
            ContextKind.DELETE_COLLECTION -> { m.collection?.let { setMenu(m.copy(prompt = MenuPrompt.DeleteCollection(it), promptFocus = -1)) } ?: closeContextMenu(); return }
            ContextKind.OPEN_GAMES, ContextKind.OPEN_CONSOLES, ContextKind.OPEN_COLLECTIONS, ContextKind.OPEN_TOOLS -> {
                closeContextMenu()
                ContextMenus.tabOf(kind)?.let(host::openHiddenTab)
                return
            }
            ContextKind.ACHIEVEMENTS -> { closeContextMenu(); host.openAchievements(); return }
            ContextKind.SWAP_SCREENS, ContextKind.MOVE_TOP_APP_DOWN, ContextKind.MOVE_BOTTOM_APP_UP, ContextKind.CLOSE_TOP_APP -> {
                closeContextMenu()
                host.runTopScreenAction(when (kind) {
                    ContextKind.SWAP_SCREENS -> TopScreenAction.SWAP
                    ContextKind.MOVE_TOP_APP_DOWN -> TopScreenAction.TOP_TO_BOTTOM
                    ContextKind.MOVE_BOTTOM_APP_UP -> TopScreenAction.BOTTOM_TO_TOP
                    else -> TopScreenAction.CLOSE
                })
                return
            }
            else -> if (m.entry == null) { closeContextMenu(); return }
        }
        when (kind) {
            ContextKind.PIN_TOOL, ContextKind.UNPIN_TOOL, ContextKind.ADD_TO_TOOLS, ContextKind.REMOVE_FROM_TOOLS, ContextKind.HIDE_APP, ContextKind.UNHIDE_APP,
            ContextKind.ADD_TO_ANDROID_GAMES, ContextKind.APP_INFO, ContextKind.UNINSTALL_APP,
            ContextKind.RENAME_COLLECTION, ContextKind.DELETE_COLLECTION, ContextKind.OPEN_GAMES, ContextKind.OPEN_CONSOLES, ContextKind.OPEN_COLLECTIONS, ContextKind.OPEN_TOOLS, ContextKind.ACHIEVEMENTS,
            ContextKind.SWAP_SCREENS, ContextKind.MOVE_TOP_APP_DOWN, ContextKind.MOVE_BOTTOM_APP_UP, ContextKind.CLOSE_TOP_APP -> Unit   // handled above
            ContextKind.EMULATOR -> ContextMenus.emulatorMenu(m.game.system)?.let { setMenu(m.copy(sub = it)) } ?: closeContextMenu()
            ContextKind.CONSOLE -> if (!m.game.system.unassigned) openConsolePicker(m) else ContextMenus.consoleMenu(m.game.game.fileName)?.let { setMenu(m.copy(sub = it)) } ?: run {
                closeContextMenu()
                _error.value = "No bundled emulator runs .${m.game.game.fileName.substringAfterLast('.', "").lowercase()} files"
            }
            ContextKind.PIN -> pin(m)
            ContextKind.UNPIN -> unpin(m)
            ContextKind.FAVOURITE -> favourite(m, true)
            ContextKind.UNFAVOURITE -> favourite(m, false)
            ContextKind.FINISH -> finish(m)
            ContextKind.UNFINISH -> menuAction(m) { if (setMarks(m, m.game.game.marks.copy(finished = false))) done("Marked as not finished", select = m.game.game.path) }
            ContextKind.HIDE -> hide(m)
            ContextKind.REMOVE_RECENT -> removeRecent(m)
            ContextKind.REMOVE_FROM_ANDROID_GAMES -> menuAction(m) { host.removeFromAndroidGames(m.game.game.fileName); done("Removed from Android games") }
            ContextKind.REMOVE_FROM_COLLECTION -> ((_screen.value as? Screen.Games)?.source?.base as? ListSource.Collection)?.let { removeFromCollection(m, it.name) } ?: closeContextMenu()
            ContextKind.RENAME -> setMenu(m.copy(prompt = MenuPrompt.Rename(m.game.game.shownName), promptFocus = -1))
            ContextKind.ADD_TO_COLLECTION -> openCollectionPicker(m)
            ContextKind.GAME_SETTINGS -> { closeContextMenu(); host.openGameSettings(m.game) }
            ContextKind.FETCH_ART -> { closeContextMenu(); host.openArtPanel(m.game, fetchFirst = true) }
            ContextKind.CHANGE_ART -> { closeContextMenu(); host.openArtPanel(m.game, fetchFirst = false) }
            ContextKind.NETPLAY -> { closeContextMenu(); host.openNetplay(m.game) }
            ContextKind.ADD_TO_PHONE -> { closeContextMenu(); host.pinToPhone(m.game) }
            ContextKind.PLAY_FROM_START -> { closeContextMenu(); host.playFromStart(m.game) }
            ContextKind.RESUME -> { closeContextMenu(); host.resumeGame(m.game) }
        }
    }

    /** Runs a menu choice with the menu marked busy; a provider throw becomes the error dialog (the scope has no handler). */
    private fun menuAction(m: ContextMenu, block: suspend () -> Unit) {
        setMenu(m.copy(busy = true))
        scope.launch {
            tryOrAny({ e ->
                closeContextMenu()
                _error.value = "Something went wrong: ${e.message ?: e::class.simpleName}"
            }) { block() }
        }
    }

    /** A change that could not be made: the menu closes and [text] shows as the error. */
    private fun fail(text: String) {
        closeContextMenu()
        _error.value = text
    }

    /** A change made: the main menu is rebuilt, the menu closes, the open list follows (on [select]), and [notice] says so. */
    private suspend fun done(notice: String? = null, select: String? = null) {
        host.rebuildMainRows()
        closeContextMenu()
        host.refreshOpenList(select)
        notice?.let(host::showNotice)
    }

    /**
     * Pins [m]'s game: an Android game's app id in [AppSettings.androidPins], any other game in shortcuts.txt. The Home
     * cap ([Shortcuts.MAX]) counts both lists.
     */
    private fun pin(m: ContextMenu) = menuAction(m) {
        val game = m.game.game
        val android = m.game.system.android
        val known = pinned(m.game)
        if (!known && host.pins.size + settings.androidPins.size >= Shortcuts.MAX) {
            closeContextMenu(); host.showNotice("Pins are full (${Shortcuts.MAX}). Unpin one first."); return@menuAction
        }
        if (android) {
            if (!known) settings.androidPins = settings.androidPins + game.fileName
        } else {
            val added = Shortcuts.add(host.pins, Shortcut(game.path, game.shownName))
            if (added == null) { closeContextMenu(); host.showNotice("Pins are full (${Shortcuts.MAX}). Unpin one first."); return@menuAction }
            if (!userData.writePins(added)) { fail("Could not save the pin"); return@menuAction }
        }
        done("Pinned")
    }

    /** Unpins [m]'s game from its list ([AppSettings.androidPins] for an Android game, else shortcuts.txt). */
    private fun unpin(m: ContextMenu) = menuAction(m) {
        if (!dropPin(m.game)) { fail("Could not save the pin"); return@menuAction }
        done("Unpinned")
    }

    private suspend fun dropPin(e: Listed): Boolean {
        if (e.system.android) {
            settings.androidPins = settings.androidPins - e.game.fileName
            return true
        }
        // Every line for the game: a pin written for a copy the scan hides behind it is this game's pin too.
        return userData.writePins(e.game.lines.fold(host.pins) { pins, line -> Shortcuts.remove(pins, line) })
    }

    /** Pins or unpins the tool [key] (its [pinKey]) in the app-private tool-pins.txt (shortcuts.txt is never touched), then rebuilds the main menu. */
    private fun setToolPinned(m: ContextMenu, key: String, pinned: Boolean) = menuAction(m) {
        val next = if (pinned) ToolPins.add(host.toolPins, key) else ToolPins.remove(host.toolPins, key)
        if (!host.writeToolPins(next)) { fail("Could not save the pin"); return@menuAction }
        done(if (pinned) "Pinned" else "Unpinned")
    }

    /** Adds the app [id] to Tools or removes it ([on]), then says so. */
    private fun setInTools(m: ContextMenu, id: String, on: Boolean) = menuAction(m) {
        host.setInTools(id, on)
        closeContextMenu()
        host.refreshOpenList()
        host.showNotice(if (on) "Added to Apps" else "Removed from Apps")
    }

    /**
     * Hide app on [tool]: an app in Tools or on Home asks first (unless its Don't show this again was ticked), since
     * hiding takes it out of both; an app in neither hides at once.
     */
    private fun askHideApp(m: ContextMenu, tool: ToolRow) {
        val id = tool.appId ?: return closeContextMenu()
        val inTools = id in settings.toolApps
        val pinned = tool.pinKey in host.toolPins
        if ((inTools || pinned) && !settings.hideAppConfirmOff) setMenu(m.copy(prompt = MenuPrompt.HideApp(id, tool.label, inTools, pinned), promptFocus = -1))
        else hideApp(m, id, inTools, pinned)
    }

    private fun hideApp(m: ContextMenu, id: String, inTools: Boolean, pinned: Boolean, dontAskAgain: Boolean = false) = menuAction(m) {
        if (pinned && !host.writeToolPins(ToolPins.remove(host.toolPins, ToolRow(ToolKind.APP, "", null, appId = id).pinKey))) { fail("Could not save the pin"); return@menuAction }
        if (dontAskAgain) settings.hideAppConfirmOff = true
        host.setAppHidden(id, true)
        done(hiddenNotice(inTools, pinned))
    }

    /** Hides [m]'s game: hidden.txt, then the playable cache, the main menu and the open list are rebuilt. */
    private fun hide(m: ContextMenu) = menuAction(m) { host.applyHidden(m.game, true, closeMenu = true) }

    private fun removeRecent(m: ContextMenu) = menuAction(m) {
        dropRecent(m.game.game)
        done()
    }

    /** Takes [game] out of recent.txt; false when it was not in it. */
    private suspend fun dropRecent(game: GameEntry): Boolean = recentsLock.withLock {
        val recents = userData.readRecents()
        val left = game.lines.fold(recents) { r, line -> Recents.remove(r, line) }
        if (left.size != recents.size) userData.writeRecents(left)
        left.size != recents.size
    }

    /** Saves [m]'s game's [marks]; false (the error shown) when they could not be. */
    private suspend fun setMarks(m: ContextMenu, marks: GameMarks): Boolean =
        host.setMarks(m.game, marks).also { if (!it) fail("Could not save the mark") }

    private fun favourite(m: ContextMenu, on: Boolean) = menuAction(m) {
        if (setMarks(m, m.game.game.marks.copy(favourite = on))) done(if (on) "Added to favourites" else "Removed from favourites", select = m.game.game.path)
    }

    /**
     * Marks [m]'s game finished and takes it off Home: its recents line and its pin go, so playing it again is what
     * brings it back to Continue.
     */
    private fun finish(m: ContextMenu) = menuAction(m) {
        if (!setMarks(m, m.game.game.marks.copy(finished = true))) return@menuAction
        val wasPinned = pinned(m.game)
        val wasRecent = dropRecent(m.game.game)
        // The mark is saved, so the lists are redrawn even so: an old row's menu would write the mark away.
        if (wasPinned && !dropPin(m.game)) { done(select = m.game.game.path); fail("Could not save the pin"); return@menuAction }
        done(if (host.homeShown && (wasPinned || wasRecent)) "Finished, and taken off Home" else "Marked as finished", select = m.game.game.path)
    }

    private fun removeFromCollection(m: ContextMenu, name: String) = menuAction(m) {
        if (!m.game.game.lines.all { collections.remove(name, it) }) { fail("Could not save the collection"); return@menuAction }
        host.collectionChanged(name)   // the collection's count on the Collections tab
        done("Removed from $name")
    }

    /** Rename: a blank, invalid or unchanged name closes the menu with no write. */
    private fun confirmRename(m: ContextMenu, draft: String) {
        if (m.game.system.android) { confirmRenameApp(m, draft); return }
        val g = m.game.game
        val name = Names.validAlias(draft)
        if (name == null || name == g.shownName) { closeContextMenu(); return }
        menuAction(m.copy(prompt = null)) {
            val key = if (g.lookupDir != g.relativeDir) g.relativeDir.substringAfterLast('/') else g.fileName   // a disc folder is keyed by its folder name
            val ok = tryOr({ false }) { sidecars.setName(g.sourceId, g.lookupDir, key, name) }
            if (!ok) { fail("Could not save the name"); return@menuAction }
            if (!host.renameInIndex(g, name)) { closeContextMenu(); host.rescan(); return@menuAction }   // stale list: the alias is saved, the scan shows it
            val path = g.path
            recentsLock.withLock {
                val recents = userData.readRecents()
                if (recents.any { it.path == path }) userData.writeRecents(Recents.updateAlias(recents, path, name))
            }
            if (host.pins.any { it.path == path }) userData.writePins(Shortcuts.rename(host.pins, path, name))
            done("Renamed", select = path)
        }
    }

    /** Add to collection: loads the names, then shows the picker. */
    private fun openCollectionPicker(m: ContextMenu) = menuAction(m) {
        setMenu(m.copy(busy = false, sub = ContextMenus.collectionMenu(collections.names())))
    }

    private fun openConsolePicker(m: ContextMenu) = menuAction(m) {
        val g = m.game.game
        val picked = sidecars.read(g.sourceId, g.folder, g.relativeDir)[g.fileName]
            ?.let { CoreRegistry.consoleTag(CoreRegistry.chosenTag(it) ?: it) == CoreRegistry.consoleTag(m.game.system.tag) } == true
        ContextMenus.consoleMenu(g.fileName, m.game.system, picked)?.let { setMenu(m.copy(busy = false, sub = it)) } ?: closeContextMenu()
    }

    private fun chooseConsole(m: ContextMenu, sub: SubMenu, value: String) {
        if (sub.index == sub.current) { closeContextMenu(); return }
        if (value == ContextMenus.AUTO_CONSOLE) { clearConsole(m); return }
        val console = CoreRegistry.consoles.firstOrNull { it.id == value } ?: return
        val system = m.game.system
        // The console it is on already: its emulator stays.
        applyTag(m, if (system.tag in console.tags) system.tag else console.defaultTagFor(settings.defaultTags[console.id]))
    }

    /** Console's Auto: the choice is dropped, and a scan places the game, since only it reads the file and its folder. */
    private fun clearConsole(m: ContextMenu) = menuAction(m.copy(sub = null)) {
        val g = m.game.game
        if (!sidecars.clear(g.sourceId, g.relativeDir, g.fileName)) { fail("Could not save the console choice"); return@menuAction }
        closeContextMenu()
        host.rescanTo(g.path)
    }

    private fun addToCollection(m: ContextMenu, name: String) = menuAction(m.copy(sub = null, prompt = null)) {
        when (collections.add(name, m.game.game.path)) {
            CollectionWrite.ADDED -> host.showNotice("Added to $name")
            CollectionWrite.ALREADY -> host.showNotice("Already in $name")
            CollectionWrite.FAILED -> _error.value = "Could not save the collection"
        }
        host.collectionChanged(name)
        host.rebuildMainRows()
        closeContextMenu()
    }

    private fun confirmNewCollection(m: ContextMenu, draft: String) {
        val name = Names.validCollectionName(draft)
        if (name == null) { fail(INVALID_NAME); return }
        addToCollection(m, name)
    }

    private fun chooseSub(m: ContextMenu, sub: SubMenu) {
        val value = sub.values.getOrNull(sub.index) ?: return
        when (m.items[m.index].kind) {
            ContextKind.EMULATOR -> if (value == m.game.system.tag) closeContextMenu() else applyTag(m, value)
            ContextKind.CONSOLE -> chooseConsole(m, sub, value)
            ContextKind.ADD_TO_COLLECTION -> if (value.isEmpty()) setMenu(m.copy(sub = null, prompt = MenuPrompt.NewCollection(), promptFocus = -1)) else addToCollection(m, value)
            ContextKind.PIN, ContextKind.UNPIN, ContextKind.FAVOURITE, ContextKind.UNFAVOURITE, ContextKind.FINISH, ContextKind.UNFINISH, ContextKind.HIDE, ContextKind.RENAME,
            ContextKind.REMOVE_FROM_COLLECTION, ContextKind.REMOVE_RECENT, ContextKind.GAME_SETTINGS, ContextKind.FETCH_ART, ContextKind.CHANGE_ART,
            ContextKind.PIN_TOOL, ContextKind.UNPIN_TOOL, ContextKind.ADD_TO_TOOLS, ContextKind.REMOVE_FROM_TOOLS, ContextKind.HIDE_APP, ContextKind.UNHIDE_APP,
            ContextKind.ADD_TO_ANDROID_GAMES, ContextKind.REMOVE_FROM_ANDROID_GAMES, ContextKind.APP_INFO, ContextKind.UNINSTALL_APP,
            ContextKind.RENAME_COLLECTION, ContextKind.DELETE_COLLECTION, ContextKind.NETPLAY, ContextKind.PLAY_FROM_START, ContextKind.RESUME,
            ContextKind.OPEN_GAMES, ContextKind.OPEN_CONSOLES, ContextKind.OPEN_COLLECTIONS, ContextKind.OPEN_TOOLS, ContextKind.ACHIEVEMENTS,
            ContextKind.SWAP_SCREENS, ContextKind.MOVE_TOP_APP_DOWN, ContextKind.MOVE_BOTTOM_APP_UP, ContextKind.CLOSE_TOP_APP, ContextKind.ADD_TO_PHONE -> closeContextMenu()
        }
    }

    /**
     * Renames an Android game: the name is kept in the settings by app id (no sidecar, no index). Blank, or the app's own
     * label, removes it; a name that changes nothing closes the menu with no write.
     */
    private fun confirmRenameApp(m: ContextMenu, draft: String) {
        val id = m.game.game.fileName
        val name = AndroidNames.clean(draft)
        if (name == m.game.game.shownName && name.isNotEmpty()) { closeContextMenu(); return }
        menuAction(m.copy(prompt = null)) {
            val names = settings.androidNames
            val next = if (name.isEmpty() || name == host.androidLabel(id)) names - id else names + (id to name)
            if (next == names) { closeContextMenu(); return@menuAction }
            settings.androidNames = next
            host.rebuildAndroidConsole()
            done("Renamed", select = m.game.game.path)
        }
    }

    /**
     * A collection's Rename: the trimmed name must be a valid collection name ([Names.validCollectionName]) and not
     * another collection's in any case (the file system may ignore case). The same name is a no-op; a case-only change
     * renames. The file (and its app-private copy) is renamed with its lines; the main menu is rebuilt on the new name.
     */
    private fun confirmRenameCollection(m: ContextMenu, p: MenuPrompt.RenameCollection) {
        val name = Names.validCollectionName(p.draft)
        if (name == null) { fail(INVALID_NAME); return }
        val old = p.initial
        if (name == old) { closeContextMenu(); return }
        menuAction(m.copy(prompt = null)) {
            when (collections.rename(old, name)) {
                CollectionRename.EXISTS -> { fail("There is already a collection named $name"); return@menuAction }
                CollectionRename.FAILED -> { fail("Could not rename the collection"); return@menuAction }
                CollectionRename.RENAMED -> Unit
            }
            host.collectionChanged(old)
            host.collectionChanged(name)
            host.rebuildMainRows()
            closeContextMenu()
            host.refreshOpenList()
            host.selectCollection(name)
            host.showNotice("Renamed")
        }
    }

    /** A collection's Delete, confirmed: only its file goes (never a game); the highlight lands on the row now in its place. */
    private fun deleteCollection(m: ContextMenu, name: String) = menuAction(m.copy(prompt = null)) {
        if (!collections.delete(name)) { fail("Could not delete the collection"); return@menuAction }
        host.collectionChanged(name)
        done("Deleted $name")   // the last one gone drops the tab
    }

    /**
     * Writes the game's sidecar entry, then moves the game in the index when its tag changed. In a console's own
     * list the game follows its tag to the new console's list; a list of many consoles (the Games tab, a search, a
     * collection) still holds it, so that list is rebuilt on it.
     */
    private fun applyTag(m: ContextMenu, tag: String) {
        val from = m.game.system
        val game = m.game.game
        val follow = inConsoleList()
        setMenu(m.copy(busy = true))
        scope.launch {
            // A provider can throw here (a revoked grant on a non-external-storage provider); the scope has no handler.
            val line = if (game.sourceId == GamePath.HOME) tag else CoreRegistry.choiceLine(tag)
            val ok = tryOr({ false }) { sidecars.set(game.sourceId, game.folder, game.relativeDir, game.fileName, line) }
            if (!ok) { _error.value = "Could not save the emulator choice"; closeContextMenu(); return@launch }
            if (tag == from.tag) { closeContextMenu(); return@launch }
            if (follow) { host.finishSwitch(game, from, tag); return@launch }
            // A stale list (the move changed nothing): the scan shows the game under the tag its sidecar now names.
            if (!host.moveInIndex(game, from, tag)) { closeContextMenu(); host.rescan(); return@launch }
            closeContextMenu()
            host.refreshOpenList(select = game.path)
        }
    }

    private companion object {
        const val INVALID_NAME = "Names cannot be empty, start with a dot or contain / \\ : * ? \" < > |"
    }
}

/** [menu] over the rebuilt [entries], on its game's fresh entry; dropped when that game left the list. */
internal fun keptMenu(menu: ContextMenu?, entries: List<Listed>): ContextMenu? {
    val entry = menu?.entry ?: return menu
    val fresh = entries.firstOrNull { it.game.path == entry.game.path } ?: return null
    return menu.copy(entry = fresh)
}
