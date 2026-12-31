package com.nxredux.mobile.ui

import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.settings.MenuStyles
import com.nxredux.mobile.ui.layouts.HOME_GROUP_MAX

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
 * Main menu tabs in fixed order (Home, Games, Consoles, Collections, Tools).
 * Home and Tools always appear; empty Games, Consoles, or Collections tabs are omitted.
 */
internal fun buildMenuTabs(
    home: Home, games: List<Listed>, consoles: List<MainRow.System>, collections: List<MainRow.Collection>, tools: List<ToolRow>,
    homeStyle: MenuStyle = MenuStyle.GRID,
    homeRows: List<MainRow> = homeRows(home, homeStyle, cards = false),
): List<MenuTab> = buildList {
    add(MenuTab(MenuCategory.HOME, homeRows))
    if (games.isNotEmpty()) add(MenuTab(MenuCategory.GAMES, emptyList(), games))
    if (consoles.isNotEmpty()) add(MenuTab(MenuCategory.CONSOLES, consoles))
    if (collections.isNotEmpty()) add(MenuTab(MenuCategory.COLLECTIONS, collections))
    add(MenuTab(MenuCategory.TOOLS, tools.map(MainRow::Tool)))
}

/**
 * Home's rows in [style]: the games (Grid and Carousel with the stats cards) and the pinned tools.
 * Grid: Continue, This month, the games played before ([Home.recents]), the pinned games, the suggestions
 * ([Home.tries]), the tools' group ([HOME_GROUP_MAX]) and Browse all games ([MainRow.AllGames]); before a game is played
 * [Home.picks] in Continue's place, then Show others, which [low] rows (a small screen's) have beside the big one.
 * Carousel: All games, the tools' group and This month before Continue, the nearest one LEFT or UP away, then the Grid's
 * games in their order. Neither has shelves or Most played. List and Minimal: Continue, the pinned games, the shelves, every
 * tool as a row, Browse all games. No All games beside Pick a game, whose card has the same count. This month and Most played (a
 * tablet's List and Minimal) need a last game (no stats before the first play) and [cards] (Layouts → Home stats); Most
 * played also needs its time.
 * [tv]: a tablet, whose tools are in the dock's [dockFit] places after the games, its cards chips after them (List and
 * Minimal show them only there).
 */
internal fun homeRows(home: Home, style: MenuStyle, cards: Boolean = true, tv: Boolean = false, dockFit: Int = 0, low: Boolean = false): List<MainRow> {
    val top = home.top.filterNot { it is MainRow.PinnedTool }
    val tools = home.tools + home.top.filterIsInstance<MainRow.PinnedTool>()
    val stats = home.strip?.takeIf { cards && top.firstOrNull() is MainRow.Continue }
    val month = listOfNotNull(MainRow.MonthCard.takeIf { stats != null })
    // Home has no tab names, so every layout has this way to the other games.
    val browse = listOfNotNull(MainRow.AllGames.takeIf { home.picks.isNotEmpty() || top.firstOrNull() != MainRow.PickAGame })
    if (homeSuggests(style)) {
        val others = listOfNotNull(MainRow.ShowOthers.takeIf { home.morePicks })
        val first = when {
            home.picks.isEmpty() -> top
            low -> home.picks.take(1) + others + home.picks.drop(1)
            else -> home.picks + others
        }
        val games = home.recents + home.pins + home.tries
        val carousel = MenuStyles.isCarousel(style)
        return when {
            // The tablet's Carousel has its games either side of the first, so the row opens balanced.
            tv -> (if (carousel) homeBalanced(first + games) else first + games) + homeStripRows(tools, dockFit) + month + browse
            carousel -> browse + homeStripRows(tools, HOME_GROUP_MAX) + month + first + games
            else -> first + month + games + homeStripRows(tools, HOME_GROUP_MAX) + browse
        }
    }
    return if (tv) top + home.pins + home.shelves + homeStripRows(tools, dockFit) + month + browse
    else top + home.pins + home.shelves + tools + browse
}

/** Whether Home in [style] has the games played last and suggestions ([Home.recents], [Home.tries]) in the shelves' place. */
internal fun homeSuggests(style: MenuStyle): Boolean = style == MenuStyle.GRID || MenuStyles.isCarousel(style)

/**
 * [rows] (Continue, or what is in its place, first, then the games in order) with the games either side of the first: the 1st to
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
 * The rows for [tools] in [fit] places (the group's, the tablet dock's): every tool that fits (spare places stay empty); more
 * tools than places: the first fit − 1 and [MainRow.MoreTools] for the rest. No tools, no rows.
 */
internal fun homeStripRows(tools: List<MainRow>, fit: Int): List<MainRow> = when {
    tools.isEmpty() || fit <= 0 -> emptyList()
    tools.size <= fit -> tools
    else -> tools.take(fit - 1) + MainRow.MoreTools(tools.size - fit + 1)
}

/**
 * The Home tab's initial focused row: Continue, or in its place Pick a game or the first suggestion, wherever a Carousel
 * has it. Else the first non-tool row; zero when empty or every row is a tool.
 */
internal fun homeInitialIndex(rows: List<MainRow>): Int =
    rows.indexOfFirst(::homeLead).takeIf { it >= 0 }
        ?: rows.indexOfFirst { it !is MainRow.PinnedTool }.coerceAtLeast(0)

/** Whether [row] is the one Home opens on: Continue, or what is in its place before a game is played. */
internal fun homeLead(row: MainRow?): Boolean =
    row is MainRow.Continue || row == MainRow.PickAGame || (row as? MainRow.Shelf)?.lead == true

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

/** The tab row's words for [categories] on [index]: every tab's but the Widgets page's, which has no top row to name it in. */
internal fun tabBarWords(categories: List<MenuCategory>, index: Int): TabWords {
    val worded = categories.indices.filter { categories[it] != MenuCategory.WIDGETS }
    return TabWords(worded.map { categories[it].label.uppercase() }, worded.indexOf(index), worded)
}

internal val MenuCategory.label: String
    get() = when (this) {
        MenuCategory.HOME -> "Home"
        MenuCategory.GAMES -> "Games"
        MenuCategory.CONSOLES -> "Consoles"
        MenuCategory.COLLECTIONS -> "Collections"
        MenuCategory.TOOLS -> "Apps"
        MenuCategory.APPS -> "Apps"
        MenuCategory.WIDGETS -> "Widgets"
    }
