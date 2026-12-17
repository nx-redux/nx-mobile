package com.nxredux.mobile.ui

import com.nxredux.mobile.library.GameEntry
import com.nxredux.mobile.library.SystemFolder
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.storage.ResumeInfo
import kotlin.test.Test
import kotlin.test.assertEquals

class MenuTabsTest {
    private val gba = SystemFolder("Game Boy Advance", "GBA", null, emptyList(), null, null, "Game Boy Advance (GBA)", false)
    private fun listed(name: String) = Listed(gba, GameEntry(ContentRef("r/$name"), "$name.gba", name, folder = ContentRef("f"), sourceId = "home", relativeDir = "Roms/Game Boy Advance (GBA)"))
    private val tools = listOf(ToolRow(ToolKind.SETTINGS, "Settings", null))
    private val consoles = listOf(MainRow.System(gba))
    private val stats = HomeStats(null, null, signedIn = false, top = null, computed = false)
    private val fresh = buildHome(null, emptyList(), emptyList(), stats)

    @Test fun gamesSitsBetweenHomeAndConsoles() {
        assertEquals(listOf("HOME", "GAMES", "CONSOLES", "COLLECTIONS", "TOOLS", "APPS", "WIDGETS"), MenuCategory.entries.map { it.name })
        assertEquals("Games", MenuCategory.GAMES.label)
        assertEquals("Widgets", MenuCategory.WIDGETS.label)
    }

    @Test fun widgets_page_sits_first_only_when_on() {
        val tabs = listOf(MenuTab(MenuCategory.HOME, emptyList()), MenuTab(MenuCategory.TOOLS, emptyList()))
        assertEquals(listOf(MenuCategory.WIDGETS, MenuCategory.HOME, MenuCategory.TOOLS), withWidgetsPage(tabs, true).map { it.category })
        assertEquals(tabs, withWidgetsPage(tabs, false))
    }

    @Test fun widgets_has_no_word_in_the_tab_bar() {
        val c = listOf(MenuCategory.WIDGETS, MenuCategory.HOME, MenuCategory.TOOLS)
        val onHome = tabBarWords(c, 1)
        assertEquals(listOf("HOME", "TOOLS"), onHome.labels); assertEquals(0, onHome.selected); assertEquals(2, onHome.tabOf(1))
        assertEquals(-1, tabBarWords(c, 0).selected)
        assertEquals(onHome, tabBarWords(c, 1))   // equal by value: a remembered row keeps its words
        val plain = tabBarWords(listOf(MenuCategory.HOME, MenuCategory.TOOLS), 1)
        assertEquals(1, plain.selected); assertEquals(1, plain.tabOf(1))
    }

    @Test fun widgets_is_never_a_hidden_tab_or_a_fallback() {
        val all = listOf(MenuTab(MenuCategory.WIDGETS, emptyList()), MenuTab(MenuCategory.HOME, emptyList()), MenuTab(MenuCategory.TOOLS, emptyList()))
        assertEquals(emptyList(), hiddenMenuTabs(all, all.drop(1)))
        assertEquals(0, resolveMenuTab(all.drop(1), MenuCategory.WIDGETS))   // Home
        // A hidden Home: the menu starts on the next tab after it, never on Widgets first in the row.
        assertEquals(1, resolveMenuTab(all.filter { it.category != MenuCategory.HOME }, MenuCategory.HOME))
    }

    @Test fun tabsComeInTheFixedOrderWithHomeFirst() {
        val home = buildHome(MainRow.Continue(listed("Kirby"), ResumeInfo.NONE), listOf(listed("Zelda")), emptyList(), stats)
        val tabs = buildMenuTabs(home, games = emptyList(), consoles = consoles, collections = listOf(MainRow.Collection("Co-op", count = 2)), tools = tools)
        assertEquals(listOf(MenuCategory.HOME, MenuCategory.CONSOLES, MenuCategory.COLLECTIONS, MenuCategory.TOOLS), tabs.map { it.category })
        assertEquals(home.top + MainRow.Pin(listed("Zelda")), tabs[0].rows)
        assertEquals(listOf(MainRow.Collection("Co-op", count = 2)), tabs[2].rows)
        assertEquals(listOf(MainRow.Tool(tools.single())), tabs[3].rows)
    }

    @Test fun gamesTabIsLeftOutWhileEmptyAndSitsAfterHome() {
        val none = buildMenuTabs(fresh, games = emptyList(), consoles = consoles, collections = emptyList(), tools = tools)
        assertEquals(listOf(MenuCategory.HOME, MenuCategory.CONSOLES, MenuCategory.TOOLS), none.map { it.category })
        val games = listOf(listed("Kirby"), listed("Zelda"))
        val tabs = buildMenuTabs(fresh, games = games, consoles = consoles, collections = emptyList(), tools = tools)
        assertEquals(listOf(MenuCategory.HOME, MenuCategory.GAMES, MenuCategory.CONSOLES, MenuCategory.TOOLS), tabs.map { it.category })
        assertEquals(MenuTab(MenuCategory.GAMES, emptyList(), games), tabs[1])   // its games, no rows
        assertEquals(emptyList(), tabs.filter { it.category != MenuCategory.GAMES }.flatMap { it.games })
    }

    // Every pin is on Home: the top section, then every pinned game, then the pinned tools band.
    @Test fun homeListsTheTopThenTheRowGames() {
        val games = listOf("Mega Man X", "Zelda", "Sonic & Knuckles", "Streets of Rage 2", "Sonic II", "Sonic 3D Blast").map(::listed)
        val pinnedTools = listOf(ToolKind.RETRO_ACHIEVEMENTS, ToolKind.SETTINGS, ToolKind.GAME_TIME, ToolKind.ARTWORK, ToolKind.CHEAT_DB).map { ToolRow(it, it.name, null) }
        val home = buildHome(null, games, pinnedTools, stats)
        assertEquals(
            listOf(MainRow.PickAGame) + games.map(MainRow::Pin) + pinnedTools.map(MainRow::PinnedTool),
            homeTabRows(home),
        )
    }

    @Test fun rowsAreTheTopThenThePinsThenTheTools() {
        val zelda = MainRow.Pin(listed("Zelda"))
        val mario = MainRow.Pin(listed("Mario"))
        val tool = MainRow.PinnedTool(tools.single())
        val home = Home(top = listOf(MainRow.PickAGame), pins = listOf(zelda, mario), strip = null, freshInstall = false, tools = listOf(tool))
        assertEquals(listOf(MainRow.PickAGame, zelda, mario, tool), homeTabRows(home))
    }

    @Test fun homeWithoutPinsHasNoPinnedRow() {
        assertEquals(listOf(MainRow.PickAGame), homeTabRows(fresh))
    }

    @Test fun homeAndToolsAreAlwaysThere() {
        val tabs = buildMenuTabs(fresh, games = emptyList(), consoles = emptyList(), collections = emptyList(), tools = tools)
        assertEquals(listOf(MenuCategory.HOME, MenuCategory.TOOLS), tabs.map { it.category })
    }

    private val home = MenuCategory.HOME
    private val cons = MenuCategory.CONSOLES
    private val coll = MenuCategory.COLLECTIONS
    private val tool = MenuCategory.TOOLS
    private fun tabs(vararg c: MenuCategory) = c.map { MenuTab(it, emptyList()) }

    @Test fun visibleTabsKeepTheFixedOrderAndDropHiddenOnes() {
        val all = tabs(home, cons, coll, tool)
        assertEquals(listOf(home, coll, tool), visibleMenuTabs(all, setOf(tool, home, coll)).map { it.category })
        assertEquals(listOf(cons), visibleMenuTabs(all, setOf(cons)).map { it.category })
    }

    @Test fun aShownTabWithoutContentStaysOut() {
        assertEquals(listOf(home, tool), visibleMenuTabs(tabs(home, tool), MenuCategory.entries.toSet()).map { it.category })
    }

    @Test fun noTabLeftShowsHome() {
        assertEquals(listOf(home), visibleMenuTabs(tabs(home, cons, tool), emptySet()).map { it.category })
    }

    @Test fun theStartTabIsHomeElseTheFirstVisible() {
        assertEquals(0, resolveMenuTab(tabs(home, tool), home))
        assertEquals(0, resolveMenuTab(tabs(cons, tool), home))
        assertEquals(0, resolveMenuTab(tabs(tool), home))
    }

    @Test fun aGoneTabResolvesToTheNextVisibleElseTheLast() {
        val t = tabs(home, cons, tool)
        assertEquals(2, resolveMenuTab(t, tool))
        assertEquals(2, resolveMenuTab(t, coll))                       // the next after it, not index 0
        assertEquals(1, resolveMenuTab(tabs(home, cons), tool))        // none after it: the last
        assertEquals(0, resolveMenuTab(emptyList(), cons))
    }

    @Test fun hiddenTabsAreTheOnesWithContentLayoutsHides() {
        val all = tabs(home, cons, tool)
        assertEquals(listOf(cons, tool), hiddenMenuTabs(all, tabs(home)))
        assertEquals(emptyList<MenuCategory>(), hiddenMenuTabs(all, all))
        assertEquals(listOf(cons), hiddenMenuTabs(all, tabs(tool)))    // a hidden Home is never offered
    }

    /** Kids Mode's Apps tab alone is not enough: with every other tab hidden, Home still shows before it. */
    @Test fun appsAloneStillShowsHome() {
        val home = MenuTab(MenuCategory.HOME, emptyList())
        val tools = MenuTab(MenuCategory.TOOLS, emptyList())
        val apps = MenuTab(MenuCategory.APPS, emptyList())
        val shown = setOf(MenuCategory.TOOLS, MenuCategory.APPS)
        assertEquals(listOf(MenuCategory.HOME, MenuCategory.APPS), visibleMenuTabs(listOf(home, apps, tools), shown, hideTools = true).map { it.category })
        assertEquals(listOf(MenuCategory.APPS, MenuCategory.TOOLS), visibleMenuTabs(listOf(home, apps, tools), shown).map { it.category })
    }

    @Test fun labels() {
        assertEquals(listOf("Home", "Games", "Consoles", "Collections", "Tools", "Apps", "Widgets"), MenuCategory.entries.map { it.label })
    }

    // The rows skip the Continue game when it is pinned too ([buildHome] leaves it out); the others keep their order, with tools after pinned games.
    @Test fun thePinnedRowsSkipTheContinueGame() {
        val kirby = listed("Kirby")
        val home = buildHome(MainRow.Continue(kirby, ResumeInfo.NONE), listOf(listed("Mario"), kirby, listed("Zelda")), tools, stats)
        assertEquals(listOf(MainRow.Continue(kirby, ResumeInfo.NONE), MainRow.Pin(listed("Mario")), MainRow.Pin(listed("Zelda")), MainRow.PinnedTool(tools.single())), homeTabRows(home))
    }

    // Continue's game the only pin: nothing left to show, so no row games at all, as with no pins.
    @Test fun theContinueGameAsTheOnlyPinLeavesNoPinnedRow() {
        val kirby = listed("Kirby")
        val home = buildHome(MainRow.Continue(kirby, ResumeInfo.NONE), listOf(kirby), emptyList(), stats)
        assertEquals(listOf<MainRow>(MainRow.Continue(kirby, ResumeInfo.NONE)), homeTabRows(home))
        assertEquals(emptyList(), home.pins)
    }
}
