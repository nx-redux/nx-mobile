package com.nxredux.mobile.ui

import com.nxredux.mobile.library.Names
import com.nxredux.mobile.library.SystemFolder
import com.nxredux.mobile.netplay.NetplayCores
import com.nxredux.mobile.runner.CoreRegistry
import com.nxredux.mobile.runner.SystemRows
import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.storage.GamePath
import com.nxredux.mobile.ui.pad.NxButton

/** How an options-menu row is grouped: a row added later takes its place by its group. */
enum class ContextGroup { PLAY, ORGANISE, SET_UP, SOURCE }

enum class ContextKind { PIN, UNPIN, FAVOURITE, UNFAVOURITE, FINISH, UNFINISH, HIDE, RENAME, ADD_TO_COLLECTION, GAME_SETTINGS, REMOVE_FROM_COLLECTION, REMOVE_RECENT, EMULATOR, CONSOLE, FETCH_ART, CHANGE_ART, PIN_TOOL, UNPIN_TOOL, ADD_TO_TOOLS, REMOVE_FROM_TOOLS, HIDE_APP, UNHIDE_APP, RENAME_COLLECTION, DELETE_COLLECTION, NETPLAY, PLAY_FROM_START, RESUME, OPEN_GAMES, OPEN_CONSOLES, OPEN_COLLECTIONS, OPEN_TOOLS, ACHIEVEMENTS, SWAP_SCREENS, MOVE_TOP_APP_DOWN, MOVE_BOTTOM_APP_UP, CLOSE_TOP_APP, ADD_TO_PHONE, ADD_TO_ANDROID_GAMES, REMOVE_FROM_ANDROID_GAMES, APP_INFO, UNINSTALL_APP }

/** Whether picking [this] opens a submenu, prompt, sheet, or page rather than acting in place. */
val ContextKind.opensView: Boolean
    get() = when (this) {
        ContextKind.NETPLAY, ContextKind.ADD_TO_COLLECTION, ContextKind.RENAME, ContextKind.GAME_SETTINGS,
        ContextKind.FETCH_ART, ContextKind.CHANGE_ART, ContextKind.EMULATOR, ContextKind.CONSOLE,
        ContextKind.RENAME_COLLECTION, ContextKind.OPEN_GAMES, ContextKind.OPEN_CONSOLES,
        ContextKind.OPEN_COLLECTIONS, ContextKind.OPEN_TOOLS, ContextKind.ACHIEVEMENTS -> true
        else -> false
    }

/** The group [this] row belongs to. */
val ContextKind.group: ContextGroup
    get() = when (this) {
        ContextKind.PLAY_FROM_START, ContextKind.RESUME, ContextKind.NETPLAY -> ContextGroup.PLAY
        ContextKind.PIN, ContextKind.UNPIN, ContextKind.FAVOURITE, ContextKind.UNFAVOURITE, ContextKind.FINISH, ContextKind.UNFINISH,
        ContextKind.ADD_TO_COLLECTION, ContextKind.HIDE, ContextKind.RENAME,
        ContextKind.PIN_TOOL, ContextKind.UNPIN_TOOL, ContextKind.ADD_TO_TOOLS, ContextKind.REMOVE_FROM_TOOLS,
        ContextKind.HIDE_APP, ContextKind.UNHIDE_APP, ContextKind.RENAME_COLLECTION, ContextKind.DELETE_COLLECTION, ContextKind.ADD_TO_PHONE,
        ContextKind.ADD_TO_ANDROID_GAMES -> ContextGroup.ORGANISE
        ContextKind.REMOVE_RECENT, ContextKind.REMOVE_FROM_COLLECTION, ContextKind.REMOVE_FROM_ANDROID_GAMES -> ContextGroup.SOURCE
        else -> ContextGroup.SET_UP
    }

data class ContextItem(val kind: ContextKind, val label: String)

/** A list of choices under an item. [values] are tags (Emulator) or console ids (Console); [current] marks the one in effect. */
data class SubMenu(val title: String, val labels: List<String>, val values: List<String>, val index: Int, val current: Int? = null)

sealed interface MenuPrompt {
    /** Rename: [initial] is the current shown name; [draft] the text as typed. */
    data class Rename(val initial: String, val draft: String = initial) : MenuPrompt
    data class NewCollection(val draft: String = "") : MenuPrompt
    /** Rename on a Collections-tab row: [initial] is the collection's name; [draft] the text as typed. */
    data class RenameCollection(val initial: String, val draft: String = initial) : MenuPrompt
    /** Delete on a Collections-tab row: the confirm for [name]. */
    data class DeleteCollection(val name: String) : MenuPrompt
    /** Hide on a drawer app that is in Tools ([inTools]) or on Home ([pinned]); [dontAsk]: its Don't show this again, ticked. */
    data class HideApp(val id: String, val label: String, val inTools: Boolean, val pinned: Boolean, val dontAsk: Boolean = false) : MenuPrompt
}

/** The Hide confirm's text: where else the app leaves, and how to see it again. */
fun hideAppText(inTools: Boolean, pinned: Boolean): String {
    val where = when {
        inTools && pinned -> "the Apps tab and Home"
        inTools -> "the Apps tab"
        else -> "Home"
    }
    return "It also leaves $where.\nPress X in the drawer to see hidden apps."
}

/** The notice after a hide: what else the app left. */
fun hiddenNotice(inTools: Boolean, pinned: Boolean): String = when {
    inTools && pinned -> "Hidden, and taken out of Apps and Home"
    inTools -> "Hidden, and taken out of Apps"
    pinned -> "Hidden, and taken out of Home"
    else -> "Hidden"
}

/**
 * A text prompt's pad focus after [button] from [focus] (-1 the field, 0 the confirm, 1 the cancel, as its buttons
 * sit): DOWN from the field to the confirm, UP back, LEFT and RIGHT between the buttons; null for any other button.
 */
fun promptFocusStep(focus: Int, button: NxButton): Int? = when (button) {
    NxButton.DOWN -> if (focus < 0) 0 else focus
    NxButton.UP -> -1
    NxButton.LEFT -> if (focus < 0) focus else 0
    NxButton.RIGHT -> if (focus < 0) focus else 1
    else -> null
}

/** The prompt is a text field (a rename or a new collection's draft), so the keyboard is in use. */
val MenuPrompt?.isTextEntry: Boolean
    get() = this is MenuPrompt.Rename || this is MenuPrompt.NewCollection || this is MenuPrompt.RenameCollection

/**
 * nx-redux's context menu, opened with MENU (or a long press) over [entry] in a game list, on Home's Continue card, a
 * pinned game or a shelf game, over [tool] on a tool or pinned tool row, or over the [collection] (its name) on a Collections-tab row.
 * One target is set: with [tool] or [collection], [entry] is null and only that target's items are offered.
 * [busy]: a choice is being applied; every input is swallowed until the screen is rebuilt. [promptFocus]: where the pad
 * is in a text [prompt] ([promptFocusStep]): -1 its field, 0 its confirm, 1 its cancel.
 */
data class ContextMenu(
    val entry: Listed?,
    val items: List<ContextItem>,
    val index: Int = contextMenuStartIndex(items),
    val sub: SubMenu? = null,
    val prompt: MenuPrompt? = null,
    val busy: Boolean = false,
    val tool: ToolRow? = null,
    val collection: String? = null,
    /** The caption of a menu with no target: the hidden-tab items alone. */
    val title: String? = null,
    val promptFocus: Int = -1,
) {
    /** The modal's caption: the game's shown name, the tool's label, the collection's name, or [title]. */
    val caption: String get() = entry?.shown ?: tool?.label ?: collection ?: title.orEmpty()
}

/** One tab of a tabbed context menu drawer: its [label] and the indices into [ContextMenu.items] it displays. */
data class ContextTab(val label: String, val indices: List<Int>)

private const val QUICK_TAB_LIMIT = 4

/**
 * Splits a context menu of 5+ items into Quick (everyday actions: Play/Resume, Netplay, Pin, the marks, Game Settings, Art) and
 * More (everything else). Short menus (<= 4 items) or single-bucket menus return emptyList (plain list without tabs).
 */
internal fun contextMenuTabs(items: List<ContextItem>): List<ContextTab> {
    if (items.size <= QUICK_TAB_LIMIT) return emptyList()
    fun firstOf(vararg kinds: ContextKind): Int? = items.indexOfFirst { it.kind in kinds }.takeIf { it >= 0 }
    val quick = mutableListOf<Int>()
    firstOf(ContextKind.PLAY_FROM_START, ContextKind.RESUME)?.let(quick::add)
    firstOf(ContextKind.NETPLAY)?.let(quick::add)
    firstOf(ContextKind.PIN, ContextKind.UNPIN)?.let(quick::add)
    val collection = firstOf(ContextKind.ADD_TO_COLLECTION)
    firstOf(ContextKind.GAME_SETTINGS)?.let(quick::add)
    firstOf(ContextKind.CHANGE_ART, ContextKind.FETCH_ART)?.let(quick::add)
    if (quick.size < QUICK_TAB_LIMIT && collection != null && collection !in quick) {
        val afterPin = quick.indexOfFirst { items[it].kind == ContextKind.PIN || items[it].kind == ContextKind.UNPIN }
        quick.add(if (afterPin >= 0) afterPin + 1 else quick.size, collection)
    }
    // Beside the pin, over the count: a mark is made as often as a pin. Never ahead of the ways to play: the menu opens on its first row.
    val marks = listOfNotNull(firstOf(ContextKind.FAVOURITE, ContextKind.UNFAVOURITE), firstOf(ContextKind.FINISH, ContextKind.UNFINISH))
    val leads = setOf(ContextKind.PLAY_FROM_START, ContextKind.RESUME, ContextKind.NETPLAY, ContextKind.PIN, ContextKind.UNPIN)
    quick.addAll(quick.indexOfLast { items[it].kind in leads } + 1, marks)
    val quickSet = quick.toSet()
    val more = items.indices.filter { it !in quickSet }
    if (quick.isEmpty() || more.isEmpty()) return emptyList()
    return listOf(ContextTab("Quick", quick), ContextTab("More", more))
}

internal fun contextMenuStartIndex(items: List<ContextItem>): Int =
    contextMenuTabs(items).firstOrNull()?.indices?.firstOrNull() ?: 0

internal fun contextMenuStep(items: List<ContextItem>, index: Int, button: NxButton): Int {
    if (items.isEmpty()) return index
    val tabs = contextMenuTabs(items)
    if (tabs.isEmpty()) {
        return when (button) {
            NxButton.UP -> (index - 1).mod(items.size)
            NxButton.DOWN -> (index + 1).mod(items.size)
            else -> index
        }
    }
    val tabIdx = tabs.indexOfFirst { index in it.indices }.coerceAtLeast(0)
    val tab = tabs[tabIdx]
    return when (button) {
        NxButton.UP -> {
            val at = tab.indices.indexOf(index).coerceAtLeast(0)
            tab.indices[(at - 1).mod(tab.indices.size)]
        }
        NxButton.DOWN -> {
            val at = tab.indices.indexOf(index).coerceAtLeast(0)
            tab.indices[(at + 1).mod(tab.indices.size)]
        }
        NxButton.LEFT, NxButton.L1 -> tabs[(tabIdx - 1).mod(tabs.size)].indices.first()
        NxButton.RIGHT, NxButton.R1 -> tabs[(tabIdx + 1).mod(tabs.size)].indices.first()
        else -> index
    }
}

object ContextMenus {
    /** [consoleMenu]'s value for no choice: the game's folder and contents place it. */
    const val AUTO_CONSOLE = ""

    /** Files a console's emulator opens that [Console.extensions] leaves to another console, which mostly has them. */
    private val sharedExtensions = mapOf(
        "ps" to setOf("pbp"), "ps2" to setOf("cso", "bin", "m3u"),
        "gc" to setOf("iso", "rvz", "wia", "m3u"), "wii" to setOf("iso", "gcz", "ciso", "m3u"),
    )

    private val pin = ContextItem(ContextKind.PIN, "Pin to Home")
    private val unpin = ContextItem(ContextKind.UNPIN, "Unpin from Home")

    private val phone = ContextItem(ContextKind.ADD_TO_PHONE, "Add home screen icon")

    /** [items] with Add home screen icon right after the pin row, or after the lead (play) items when there is none. */
    fun withPhoneShortcut(items: List<ContextItem>): List<ContextItem> {
        val pinAt = items.indexOfFirst { it.kind == ContextKind.PIN || it.kind == ContextKind.UNPIN }
        val at = if (pinAt >= 0) pinAt + 1 else items.indexOfFirst { it.kind.group != ContextGroup.PLAY }.takeIf { it >= 0 } ?: items.size
        return items.take(at) + phone + items.drop(at)
    }

    /** [items] without the pin rows: with the Home tab hidden there is no Home to pin to, or to see a pin on. */
    fun withoutPins(items: List<ContextItem>): List<ContextItem> = items.filter { it.kind != ContextKind.PIN && it.kind != ContextKind.UNPIN }

    /** The game's two marks, each offering what it is not yet. */
    private fun markItems(entry: Listed): List<ContextItem> = entry.game.marks.let { m ->
        listOf(
            if (m.favourite) ContextItem(ContextKind.UNFAVOURITE, "Remove from favourites") else ContextItem(ContextKind.FAVOURITE, "Add to favourites"),
            if (m.finished) ContextItem(ContextKind.UNFINISH, "Mark as not finished") else ContextItem(ContextKind.FINISH, "Mark as finished"),
        )
    }

    private val hide = ContextItem(ContextKind.HIDE, "Hide game")
    private val rename = ContextItem(ContextKind.RENAME, "Rename")
    private val addToCollection = ContextItem(ContextKind.ADD_TO_COLLECTION, "Add to collection")
    private val gameSettings = ContextItem(ContextKind.GAME_SETTINGS, "Game Settings")
    private val fetchArt = ContextItem(ContextKind.FETCH_ART, "Fetch art")
    private val changeArt = ContextItem(ContextKind.CHANGE_ART, "Change art")
    private val netplayItem = ContextItem(ContextKind.NETPLAY, "Netplay")
    private val fromStartItem = ContextItem(ContextKind.PLAY_FROM_START, "Play from start")
    private val resumeItem = ContextItem(ContextKind.RESUME, "Resume")
    private val emulatorItem = ContextItem(ContextKind.EMULATOR, "Emulator")
    private val consoleItem = ContextItem(ContextKind.CONSOLE, "Console")

    /**
     * [items] with the Details panel's row, named [label] ([panelLabel]), among the set-up rows: before the list's own
     * source row, which stays last.
     */
    fun withPanel(items: List<ContextItem>, label: String): List<ContextItem> {
        val source = items.indexOfFirst { it.kind.group == ContextGroup.SOURCE }.takeIf { it >= 0 } ?: items.size
        return items.take(source) + ContextItem(ContextKind.ACHIEVEMENTS, label) + items.drop(source)
    }

    /** A game with a save state leads its menu with what A does not: Play from start, or Resume while A starts fresh. */
    private fun saveItem(aResumes: Boolean) = if (aResumes) fromStartItem else resumeItem

    /**
     * The handheld's table. Console lists: Pin/Unpin (launchable games only), the marks ([markItems]), Add to collection, Hide, Rename, Game
     * Settings (a game with a core), then Emulator (multi-emulator consoles) and Console (a game of an extra folder that
     * another console could run too). Unassigned: Hide, Rename and Console only, since the game cannot launch. Recently
     * Played: Remove only, after the lead items. A collection:
     * the console items plus Remove from collection. A search list: a collection's items without Remove from collection.
     * Hidden: none (A unhides). The Android games console: Pin or Unpin, the marks, Rename, the art item, then Remove from Android
     * games ([pinned]: in the Android pins).
     * [netplay]: the platform has Wi-Fi netplay, so Netplay follows the lead items for a game whose tag has it.
     * [art]: an enabled art source knows the game, so Fetch art (no art yet) or Change art (it has art) follows Game Settings
     * (console, collection and search lists).
     * The lead items: [canResume] (the game has a save state, which A resumes) leads with Play from start;
     * [netplayLeads] (the Netplay hint hidden, alone or with the bar) puts Netplay next, and not again below. Hidden and
     * Android lists and Unassigned games have neither.
     */
    fun itemsFor(
        source: ListSource, entry: Listed, pinned: Boolean, art: ArtMenuItem = ArtMenuItem.NONE, netplay: Boolean = false,
        canResume: Boolean = false, netplayLeads: Boolean = false, aResumes: Boolean = true,
    ): List<ContextItem> {
        // The DS menu is no file to pin, hide, rename, collect or re-art, nor a game to play over netplay.
        if (SystemRows.isRow(entry.game.ref.value)) return if (hasCore(entry)) listOf(gameSettings) else emptyList()
        val lead = leadItems(entry, canResume, netplay && netplayLeads, aResumes)
        val below = netplay && !netplayLeads && hasNetplay(entry)
        return when (source) {
        is ListSource.Console -> when {
            source.system.android -> androidItems(entry, pinned, art)
            source.system.unassigned -> listOf(hide, rename, consoleItem)
            else -> libraryItems(lead, entry, pinned, below, art)
        }
        ListSource.Recent -> lead + ContextItem(ContextKind.REMOVE_RECENT, "Remove from recents")
        is ListSource.Collection ->
            libraryItems(lead, entry, pinned, below, art) + ContextItem(ContextKind.REMOVE_FROM_COLLECTION, "Remove from collection")
        is ListSource.Search -> libraryItems(lead, entry, pinned, below, art)
        is ListSource.Filtered -> itemsFor(source.parent, entry, pinned, art, netplay, canResume, netplayLeads, aResumes)   // its list's own
        // Every console's games: a ROM's items are a search's, an Android game's those of the Android console's list.
        ListSource.AllGames ->
            if (entry.system.android) androidItems(entry, pinned, art)
            else itemsFor(ListSource.Search(""), entry, pinned, art, netplay, canResume, netplayLeads, aResumes)
        ListSource.Hidden -> emptyList()   // A unhides directly
        }
    }

    /** An Android game's items, in its console's list or any list of every game. */
    private fun androidItems(entry: Listed, pinned: Boolean, art: ArtMenuItem): List<ContextItem> =
        listOf(if (pinned) unpin else pin) + markItems(entry) + listOfNotNull(rename, artItem(art), ContextItem(ContextKind.REMOVE_FROM_ANDROID_GAMES, "Remove from Android games"))

    /** A launchable game's items in a console, collection or search list, before what only that list adds. */
    private fun libraryItems(
        lead: List<ContextItem>, entry: Listed, pinned: Boolean, below: Boolean, art: ArtMenuItem,
    ): List<ContextItem> = buildList {
        addAll(lead)
        if (below) add(netplayItem)
        add(if (pinned) unpin else pin); addAll(markItems(entry)); add(addToCollection); add(hide); add(rename)
        if (hasCore(entry)) add(gameSettings)
        artItem(art)?.let(::add)
        if (hasEmulators(entry)) add(emulatorItem)
        if (canChangeConsole(entry)) add(consoleItem)
    }

    /** An extra folder's game only: a home game's folder is its console, so its file and saves would have to move. */
    private fun canChangeConsole(entry: Listed): Boolean {
        if (entry.game.sourceId == GamePath.HOME || entry.system.unassigned || entry.system.android) return false
        val own = CoreRegistry.consoleOf(entry.system.tag)?.id
        return consoleMenu(entry.game.fileName)?.values?.any { it != own } == true
    }

    /** The game's own tag (a merged console or a mixed list holds several) belongs to a console with more than one emulator. */
    private fun hasEmulators(entry: Listed): Boolean =
        !entry.system.unassigned && !entry.system.android && (CoreRegistry.consoleOf(entry.system.tag)?.tags?.size ?: 0) > 1

    /**
     * What a kid may pick while Kids Mode limits the menu to play (a play window or a timed unlock): starting a game,
     * pins and recents, achievements and the hidden tabs. Hide, Rename, art, collection edits, Game Settings and the
     * Emulator / Console switch change the library or the games' setup, which is a parent's.
     */
    private val kidsPlayKinds: Set<ContextKind> = setOf(
        ContextKind.PLAY_FROM_START, ContextKind.RESUME, ContextKind.NETPLAY, ContextKind.PIN, ContextKind.UNPIN, ContextKind.REMOVE_RECENT,
        ContextKind.ACHIEVEMENTS, ContextKind.OPEN_GAMES, ContextKind.OPEN_CONSOLES, ContextKind.OPEN_COLLECTIONS,
        ContextKind.SWAP_SCREENS, ContextKind.MOVE_TOP_APP_DOWN, ContextKind.MOVE_BOTTOM_APP_UP, ContextKind.CLOSE_TOP_APP,
    )

    /** [items] as a kid may see them ([kidsPlayKinds]). */
    fun kidsPlayItems(items: List<ContextItem>): List<ContextItem> = items.filter { it.kind in kidsPlayKinds }

    /** [kind] is one a kid may pick ([kidsPlayKinds]). */
    fun kidsMayPick(kind: ContextKind): Boolean = kind in kidsPlayKinds

    /** [art]'s menu item: Fetch art, Change art, or none. */
    private fun artItem(art: ArtMenuItem): ContextItem? = when (art) {
        ArtMenuItem.NONE -> null
        ArtMenuItem.FETCH -> fetchArt
        ArtMenuItem.CHANGE -> changeArt
    }

    /**
     * MENU on the main menu: an item for each of [hidden] (the tabs Layouts hides that have content; Home never), in the
     * tabs' fixed order, after the item's own items. Picking one opens that tab over the current one.
     */
    fun hiddenTabItems(hidden: List<MenuCategory>): List<ContextItem> = hidden.sortedBy { it.ordinal }.mapNotNull { c ->
        when (c) {
            MenuCategory.GAMES -> ContextItem(ContextKind.OPEN_GAMES, "Games")
            MenuCategory.CONSOLES -> ContextItem(ContextKind.OPEN_CONSOLES, "Consoles")
            MenuCategory.COLLECTIONS -> ContextItem(ContextKind.OPEN_COLLECTIONS, "Collections")
            MenuCategory.TOOLS -> ContextItem(ContextKind.OPEN_TOOLS, "Apps")
            MenuCategory.HOME, MenuCategory.APPS, MenuCategory.WIDGETS -> null
        }
    }

    /** The tab a hidden-tab item opens; null for every other item. */
    fun tabOf(kind: ContextKind): MenuCategory? = when (kind) {
        ContextKind.OPEN_GAMES -> MenuCategory.GAMES
        ContextKind.OPEN_CONSOLES -> MenuCategory.CONSOLES
        ContextKind.OPEN_COLLECTIONS -> MenuCategory.COLLECTIONS
        ContextKind.OPEN_TOOLS -> MenuCategory.TOOLS
        else -> null
    }

    /** A game menu's first items: Play from start ([canResume]: A resumes instead), then Netplay when [netplay] leads. */
    private fun leadItems(entry: Listed, canResume: Boolean, netplay: Boolean, aResumes: Boolean): List<ContextItem> = buildList {
        if (canResume) add(saveItem(aResumes))
        if (netplay && hasNetplay(entry)) add(netplayItem)
    }

    /** Game Settings needs the core whose options it edits. */
    internal fun hasCore(entry: Listed) = !entry.system.unassigned && (entry.system.core ?: CoreRegistry.forTag(entry.system.tag)) != null

    /** Netplay (the context menu item, Y on a game list): the game's own tag has netplay cores and the game can launch. */
    fun hasNetplay(entry: Listed): Boolean =
        hasCore(entry) && !entry.system.android && !SystemRows.isRow(entry.game.ref.value) && NetplayCores.supported(entry.system.tag)

    /**
     * MENU on a tool row: Pin to Home, or Unpin from Home when [pinned] (tool pins live in the app-private
     * `tool-pins.txt`), neither when [pin] is false; an app's
     * ([app]) also Remove from Apps (it stays in the app drawer).
     */
    fun toolItems(pinned: Boolean, app: Boolean = false, pin: Boolean = true): List<ContextItem> =
        listOfNotNull((if (pinned) ContextItem(ContextKind.UNPIN_TOOL, "Unpin from Home") else ContextItem(ContextKind.PIN_TOOL, "Pin to Home")).takeIf { pin }) +
            listOfNotNull(ContextItem(ContextKind.REMOVE_FROM_TOOLS, "Remove from Apps").takeIf { app })

    /**
     * MENU on an app in the drawer: in or out of Tools ([inTools]), then on or off Home ([pinned]; not while Kids Mode is
     * on or the Home tab is hidden, [pin] false), Add to Android games, Hide app, then App info and Uninstall (only an
     * app the user installed, [uninstall]). A [hidden] app offers Unhide app in place of the organising items: it is in none.
     */
    fun drawerItems(inTools: Boolean, pinned: Boolean, pin: Boolean = true, hidden: Boolean = false, uninstall: Boolean = false): List<ContextItem> {
        val own = if (hidden) listOf(ContextItem(ContextKind.UNHIDE_APP, "Unhide app"))
        else listOfNotNull(
            if (inTools) ContextItem(ContextKind.REMOVE_FROM_TOOLS, "Remove from Apps") else ContextItem(ContextKind.ADD_TO_TOOLS, "Add to Apps"),
            (if (pinned) ContextItem(ContextKind.UNPIN_TOOL, "Unpin from Home") else ContextItem(ContextKind.PIN_TOOL, "Pin to Home")).takeIf { pin },
            ContextItem(ContextKind.ADD_TO_ANDROID_GAMES, "Add to Android games"),
            ContextItem(ContextKind.HIDE_APP, "Hide app"),
        )
        return own + listOfNotNull(ContextItem(ContextKind.APP_INFO, "App info"), ContextItem(ContextKind.UNINSTALL_APP, "Uninstall").takeIf { uninstall })
    }

    /** MENU on a Collections-tab row: Rename (the name prompt) and Delete (a confirm; the games are never touched). */
    fun collectionItems(): List<ContextItem> =
        listOf(ContextItem(ContextKind.RENAME_COLLECTION, "Rename"), ContextItem(ContextKind.DELETE_COLLECTION, "Delete"))

    /** The Add to collection picker: the existing names, then "New collection…" whose value is "". */
    fun collectionMenu(names: List<String>): SubMenu = SubMenu("Add to collection", names + "New collection…", names + "", 0)

    /**
     * The console's tags, "TAG (core id)" with the handheld's tag (GPGX_SMS shows as GPGX, [CoreRegistry.handheldTag]),
     * [system]'s (the game's own) tag highlighted. Null for single-emulator consoles.
     */
    fun emulatorMenu(system: SystemFolder): SubMenu? {
        val console = CoreRegistry.consoleOf(system.tag)?.takeIf { it.tags.size > 1 } ?: return null
        val current = console.tags.indexOf(system.tag).coerceAtLeast(0)
        val labels = console.tags.map { "${CoreRegistry.handheldTag(it)} (${CoreRegistry.forTag(it)?.id ?: "?"})" }
        return SubMenu("Emulator", labels, console.tags, current, current)
    }

    /**
     * The consoles that can take [fileName]: a member tag's core runs its lowercase extension, and the console owns that
     * extension (or the console owns none, as SGB) or shares it ([sharedExtensions]). An archive is unpacked at
     * launch, so every console with a core is offered. Null when none can, since assigning it would leave the file
     * unassigned.
     */
    fun consoleMenu(fileName: String): SubMenu? {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        val fits = if (ext in Names.ARCHIVE_EXTENSIONS) {
            CoreRegistry.consoles.filter { c -> c.tags.any { CoreRegistry.forTag(it) != null } }
        } else {
            CoreRegistry.consoles.filter { c ->
                c.tags.any { ext in (CoreRegistry.forTag(it)?.extensions ?: emptySet()) } && (c.extensions.isEmpty() || ext in c.extensions || ext in sharedExtensions[c.id].orEmpty())
            }
        }
        if (fits.isEmpty()) return null
        return SubMenu("Console", fits.map { it.displayName }, fits.map { it.id }, 0)
    }

    /**
     * [consoleMenu] for a game placed on [system], which is offered too: Auto first, and marked unless the player chose
     * the console ([picked]).
     */
    fun consoleMenu(fileName: String, system: SystemFolder, picked: Boolean): SubMenu? {
        val fits = consoleMenu(fileName)?.values ?: return null
        val own = CoreRegistry.consoleOf(system.tag)
        val consoles = CoreRegistry.consoles.filter { it.id in fits || it == own }
        val current = if (picked) consoles.indexOf(own) + 1 else 0
        return SubMenu("Console", listOf("Auto") + consoles.map { it.displayName }, listOf(AUTO_CONSOLE) + consoles.map { it.id }, current, current)
    }
}

/** What the main menu can do with the apps on the two screens; the platform runs it. */
enum class TopScreenAction { SWAP, TOP_TO_BOTTOM, BOTTOM_TO_TOP, CLOSE }

/**
 * The actions on the app on the top screen ([top]) and the app on the bottom screen ([bottom]), by label. With the top
 * free, only the bottom app's move up.
 */
internal fun topScreenItems(top: String?, bottom: String?): List<ContextItem> = listOfNotNull(
    ContextItem(ContextKind.SWAP_SCREENS, "Swap screens").takeIf { top != null && bottom != null },
    top?.let { ContextItem(ContextKind.MOVE_TOP_APP_DOWN, "Move $it to bottom screen") },
    bottom?.let { ContextItem(ContextKind.MOVE_BOTTOM_APP_UP, "Move $it to top screen") },
    top?.let { ContextItem(ContextKind.CLOSE_TOP_APP, "Close $it") },
)
