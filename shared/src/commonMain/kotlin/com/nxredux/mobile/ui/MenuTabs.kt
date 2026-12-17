package com.nxredux.mobile.ui

import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.settings.MenuStyle

/**
 * A main menu tab: its category and its items. The Games tab has no [rows]: its body is a game list of [games]
 * ([AllGames.entries]), shown as a [Screen.Games] carrying the tab row ([TabBar]).
 */
data class MenuTab(val category: MenuCategory, val rows: List<MainRow>, val games: List<Listed> = emptyList())

/**
 * The tab row a main menu tab that is a game list (the Games tab) carries: the shown tabs' [categories], this one at
 * [index]. [pushed]: opened over the menu from MENU as a hidden tab. [hidden]: the tabs Layouts hides that have content
 * (as [Screen.Systems.hidden]).
 */
data class TabBar(val categories: List<MenuCategory>, val index: Int, val pushed: Boolean = false, val hidden: List<MenuCategory> = emptyList())

/**
 * The main menu's tabs in their fixed order (Home, Games, Consoles, Collections, Tools). Home and Tools always show; an
 * empty Games, Consoles or Collections tab is left out. Home lists every pin ([homeTabRows]); Games holds every game
 * ([games]). Every tab with content; Layouts' Show/Hide is applied after ([visibleMenuTabs]).
 */
internal fun buildMenuTabs(
    home: Home, games: List<Listed>, consoles: List<MainRow.System>, collections: List<MainRow.Collection>, tools: List<ToolRow>,
    homeStyle: MenuStyle = MenuStyle.GRID, homeRows: List<MainRow> = homeTabRows(home, homeStyle),
): List<MenuTab> = buildList {
    add(MenuTab(MenuCategory.HOME, homeRows))
    if (games.isNotEmpty()) add(MenuTab(MenuCategory.GAMES, emptyList(), games))
    if (consoles.isNotEmpty()) add(MenuTab(MenuCategory.CONSOLES, consoles))
    if (collections.isNotEmpty()) add(MenuTab(MenuCategory.COLLECTIONS, collections))
    add(MenuTab(MenuCategory.TOOLS, tools.map(MainRow::Tool)))
}

/**
 * The Home tab's rows in [style]. Grid: the top section (Continue or Pick a game, plus any inline pinned games), the
 * remaining row pinned games ([buildHome] already left Continue's game out), the pinned tools band, then the shelves.
 * List and Minimal: Continue (or Pick a game), every pinned game, the shelves, then the pinned tools. Carousel: the
 * pinned tools first (to the left of Continue), then Continue (or Pick a game), every pinned game, and the shelves;
 * initial focus starts on Continue / Pick a game ([homeInitialIndex]).
 */
internal fun homeTabRows(home: Home, style: MenuStyle = MenuStyle.GRID): List<MainRow> {
    val topTools = home.top.drop(1).filter { it is MainRow.PinnedTool }
    val top = home.top.filterNot { it is MainRow.PinnedTool }
    val tools = home.tools + topTools
    return when (style) {
        MenuStyle.GRID -> top + home.pins + tools + home.shelves
        MenuStyle.CAROUSEL, MenuStyle.BACKDROP -> tools + top + home.pins + home.shelves
        MenuStyle.LIST, MenuStyle.MINIMAL -> top + home.pins + home.shelves + tools
    }
}

/**
 * Home's rows in [style]: the games (Grid and Carousel with the stats cards), then the tools strip ([homeStripRows]).
 * Grid: Continue or Pick a game, This month and Most played, the pinned games, the shelves. List and Minimal: the same
 * without the cards. Carousel: All games, Most played and This month to the left of Continue, then the games. The cards
 * need a last game (no stats before the first play) and [cards] (Layouts → Home stats); Most played also needs one.
 * [tv]: a tablet, whose cards are chips in the dock after the tools (List and Minimal show them only there).
 */
internal fun homeRows(home: Home, style: MenuStyle, toolsFit: Int, cards: Boolean = true, tv: Boolean = false): List<MainRow> {
    val top = home.top.filterNot { it is MainRow.PinnedTool }
    val tools = home.tools + home.top.filterIsInstance<MainRow.PinnedTool>()
    val stats = home.strip?.takeIf { cards && top.firstOrNull() is MainRow.Continue }
    val month = listOfNotNull(MainRow.MonthCard.takeIf { stats != null })
    // Most played only once its time is in (pending stats show "…"): the card then only ever comes, never goes.
    val most = listOfNotNull(MainRow.MostPlayedCard.takeIf { stats?.most?.time != null })
    val games = home.pins + home.shelves
    val strip = homeStripRows(tools, toolsFit)
    return when (style) {
        // The tablet: the cards are the dock's chips, after its tools.
        MenuStyle.GRID -> if (tv) top + games + strip + month + most else top + month + most + games + strip
        // The tablet's Carousel sits in the Grid's frame: its games in the row, the cards the dock's chips after its tools.
        // On it the games sit either side of Continue ([homeBalanced]), so the row opens balanced.
        MenuStyle.CAROUSEL, MenuStyle.BACKDROP -> if (tv) homeBalanced(top + games) + strip + month + most else listOf(MainRow.AllGames) + most + month + top + games + strip
        MenuStyle.LIST, MenuStyle.MINIMAL -> if (tv) top + games + strip + month + most else top + games + strip
    }
}

/**
 * [rows] (Continue or Pick a game first, then the games in order) with the games either side of the first: the 1st to
 * its right, the 2nd to its left, the 3rd to its right and so on, so the nearest are the most relevant and a row opened
 * on it is balanced.
 */
internal fun homeBalanced(rows: List<MainRow>): List<MainRow> {
    if (rows.size < 3) return rows
    val rest = rows.drop(1)
    val right = rest.filterIndexed { i, _ -> i % 2 == 0 }
    val left = rest.filterIndexed { i, _ -> i % 2 == 1 }.reversed()
    return left + rows.first() + right
}

/**
 * The tools strip's rows for [tools] in a strip of [fit] places: every tool that fits (spare places stay empty); more
 * tools than places: the first fit − 1 and [MainRow.MoreTools] for the rest. No tools, no strip.
 */
internal fun homeStripRows(tools: List<MainRow>, fit: Int): List<MainRow> = when {
    tools.isEmpty() || fit <= 0 -> emptyList()
    tools.size <= fit -> tools
    else -> tools.take(fit - 1) + MainRow.MoreTools(tools.size - fit + 1)
}

/**
 * The Home tab's initial focused row: the first non-tool row (Continue or Pick a game), so Carousel Home opens on
 * Continue / Pick a game with pinned tools immediately to its left. Zero when empty or every row is a tool.
 */
internal fun homeInitialIndex(rows: List<MainRow>): Int =
    rows.indexOfFirst { it is MainRow.Continue || it == MainRow.PickAGame }.takeIf { it >= 0 }
        ?: rows.indexOfFirst { it !is MainRow.PinnedTool }.coerceAtLeast(0)

/**
 * The tabs the main menu shows: [tabs] ([buildMenuTabs]: Home and Tools always, Consoles and Collections when they have
 * content) whose category Layouts shows ([shown]), in their fixed order. With none left, Home shows anyway. [hideTools]:
 * Kids Mode's play time, when Tools never shows whatever Layouts says.
 */
internal fun visibleMenuTabs(tabs: List<MenuTab>, shown: Set<MenuCategory>, hideTools: Boolean = false): List<MenuTab> {
    val visible = tabs.filter { it.category in shown && !(hideTools && it.category == MenuCategory.TOOLS) }
    // Kids Mode's Apps tab alone doesn't count: Home still shows, so the games stay in reach.
    if (visible.any { it.category != MenuCategory.APPS }) return visible
    return tabs.filter { it.category == MenuCategory.HOME } + visible
}

/**
 * [tabs] with the Widgets page first when it shows ([on]), after [visibleMenuTabs]: it never counts as a tab left, so
 * with every other tab hidden it sits beside Home.
 */
internal fun withWidgetsPage(tabs: List<MenuTab>, on: Boolean): List<MenuTab> =
    if (on) listOf(MenuTab(MenuCategory.WIDGETS, emptyList())) + tabs else tabs

/**
 * [category]'s index in [tabs]; when it is not there (hidden in Settings, its last collection removed) the first tab
 * after it in the fixed order, else the last tab. The start tab is Home's resolve: Home, else the first visible tab.
 * The Widgets page is never a fallback (never the start page); gone itself, it resolves as Home does.
 */
internal fun resolveMenuTab(tabs: List<MenuTab>, category: MenuCategory): Int {
    tabs.indexOfFirst { it.category == category }.takeIf { it >= 0 }?.let { return it }
    if (category == MenuCategory.WIDGETS) return resolveMenuTab(tabs, MenuCategory.HOME)
    tabs.indexOfFirst { it.category != MenuCategory.WIDGETS && it.category.ordinal > category.ordinal }.takeIf { it >= 0 }?.let { return it }
    return tabs.indexOfLast { it.category != MenuCategory.WIDGETS }.takeIf { it >= 0 } ?: tabs.lastIndex.coerceAtLeast(0)
}

/** The tabs with content ([all]) that Layouts hides ([visible] left them out), Home and Widgets never: MENU's hidden-tab items. */
internal fun hiddenMenuTabs(all: List<MenuTab>, visible: List<MenuTab>): List<MenuCategory> =
    all.map { it.category }.filter { c -> c != MenuCategory.HOME && c != MenuCategory.WIDGETS && visible.none { it.category == c } }

/** The tab row's words in capitals ([labels]), the lit one ([selected], −1 for none), and each word's tab index ([worded]). */
data class TabWords(val labels: List<String>, val selected: Int, val worded: List<Int>) {
    fun tabOf(word: Int): Int = worded[word]
}

/** The tab row's words for [categories] on [index]: every tab's but the Widgets page's, which has no word (none lit there). */
internal fun tabBarWords(categories: List<MenuCategory>, index: Int): TabWords {
    val worded = categories.indices.filter { categories[it] != MenuCategory.WIDGETS }
    return TabWords(worded.map { categories[it].label.uppercase() }, worded.indexOf(index), worded)
}

/**
 * [words] for the top row of tab [index], named [name]: as they are, or with Layouts' tab words off on a page with no
 * word (the Widgets page) its [name] alone, as the current tab's name stands on any other page ([topRowWords]).
 */
internal fun pageWords(words: TabWords, name: String, index: Int, tabWords: Boolean): TabWords =
    if (tabWords || words.selected >= 0) words else TabWords(listOf(name), 0, listOf(index))

internal val MenuCategory.label: String
    get() = when (this) {
        MenuCategory.HOME -> "Home"
        MenuCategory.GAMES -> "Games"
        MenuCategory.CONSOLES -> "Consoles"
        MenuCategory.COLLECTIONS -> "Collections"
        MenuCategory.TOOLS -> "Tools"
        MenuCategory.APPS -> "Apps"
        MenuCategory.WIDGETS -> "Widgets"
    }
