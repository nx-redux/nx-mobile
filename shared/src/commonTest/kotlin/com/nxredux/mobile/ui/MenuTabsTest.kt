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
    private val stats = HomeStats(null, null, signedIn = false, computed = false)
    private val fresh = buildHome(null, emptyList(), emptyList(), stats)

    @Test fun widgets_page_sits_first_only_when_on() {
        val tabs = listOf(MenuTab(MenuCategory.HOME, emptyList()), MenuTab(MenuCategory.TOOLS, emptyList()))
        assertEquals(listOf(MenuCategory.WIDGETS, MenuCategory.HOME, MenuCategory.TOOLS), withWidgetsPage(tabs, true).map { it.category })
        assertEquals(tabs, withWidgetsPage(tabs, false))
    }

    @Test fun widgets_has_no_word_in_the_tab_bar() {
        val c = listOf(MenuCategory.WIDGETS, MenuCategory.HOME, MenuCategory.TOOLS)
        val onHome = tabBarWords(c, 1)
        assertEquals(listOf("HOME", "APPS"), onHome.labels); assertEquals(0, onHome.selected); assertEquals(2, onHome.tabOf(1))
        assertEquals(-1, tabBarWords(c, 0).selected)
        assertEquals(onHome, tabBarWords(c, 1))   // equal by value: a remembered row keeps its words
        assertEquals(listOf("APPS"), tabBarWords(c, 2).labels); assertEquals(2, tabBarWords(c, 2).tabOf(0))   // Home names itself on its own page alone
        val plain = tabBarWords(listOf(MenuCategory.HOME, MenuCategory.TOOLS), 1)
        assertEquals(0, plain.selected); assertEquals(1, plain.tabOf(0))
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
        assertEquals(home.top + MainRow.Pin(listed("Zelda")) + MainRow.AllGames, tabs[0].rows)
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
}
