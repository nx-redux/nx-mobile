package com.nxredux.mobile.ui

import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.ui.nx.Hint
import com.nxredux.mobile.ui.nx.NxButton
import com.nxredux.mobile.ui.nx.hintsThatFit
import com.nxredux.mobile.ui.nx.launcherTopActions
import com.nxredux.mobile.ui.nx.prioritisedHints
import com.nxredux.mobile.ui.nx.visibleBarHints
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GameListHintsTest {
    private fun hints(
        menuAvailable: Boolean = true, panel: Boolean = true, netplay: Boolean = true, canOpen: Boolean = true,
        resume: Boolean = false, openLabel: String = "Open", jump: Boolean = false,
    ) = gameListHints(menuAvailable, panel, netplay, canOpen, resume, openLabel, jump, panelLabel = panelLabel(dual = false))

    @Test fun aConsoleListsHintsInPadOrder() {
        // A console's list: Options, Details, Netplay, B Back (B leaves the list), then A Open (or Resume), in that order.
        val back = Hint(NxButton.B, "Back")
        assertEquals(
            listOf(Hint(NxButton.MENU, "Options"), Hint(NxButton.X, "Details"), Hint(NxButton.Y, "Netplay"), back, Hint(NxButton.A, "Open")),
            hints(),
        )
        assertEquals(Hint(NxButton.A, "Resume"), hints(resume = true).last())
        assertEquals(listOf(back, Hint(NxButton.A, "Unhide")), hints(menuAvailable = false, panel = false, netplay = false, openLabel = "Unhide"))
        assertEquals(listOf(Hint(NxButton.MENU, "Options"), back), hints(panel = false, netplay = false, canOpen = false))
    }

    // Jump is on R2 (next letter), so a tap on it moves forward even at the top of the list. It heads the list's
    // offer; the Games tab's row picks by priority and draws in pad order, R2 last.
    @Test fun jumpHeadsTheOfferedHints() {
        val tab = hints(jump = true)
        assertEquals(Hint(NxButton.R2, "Jump"), tab.first())
        assertEquals(hints(), tab.drop(1))
        assertEquals(listOf(Hint(NxButton.R2, "Jump"), Hint(NxButton.B, "Back")), hints(menuAvailable = false, panel = false, netplay = false, canOpen = false, jump = true))
    }

    // The Games tab's row beside the tab words: the console list's own hints by priority (Options, Netplay, Details,
    // Jump), at most three, the last of them dropped first when the room is short, drawn in the bar's pad order.
    @Test fun theGamesTabShowsTheConsoleListsHintsByPriority() {
        val options = Hint(NxButton.MENU, "Options"); val netplay = Hint(NxButton.Y, "Netplay")
        val details = Hint(NxButton.X, "Details"); val jump = Hint(NxButton.R2, "Jump")
        // As the row draws them: the candidates ([gamesTabHintCandidates]), the first [fit] of them ([prioritisedHints]).
        fun tab(panel: Boolean = true, netplay: Boolean = true, fit: Int = 3) =
            prioritisedHints(gamesTabHintCandidates(hints(panel = panel, netplay = netplay, jump = true)), fit)
        assertEquals(listOf(options, netplay, details), tab())                       // all four offered: no Jump, no A
        assertEquals(listOf(options, details, jump), tab(netplay = false))           // no netplay: Jump takes the slot
        assertEquals(listOf(options, netplay, jump), tab(panel = false))      // an Android game: no Details
        assertEquals(listOf(options, netplay), tab(fit = 2))                         // room for two: Details goes
        assertEquals(listOf(options), tab(fit = 1))
        assertEquals(emptyList(), tab(fit = 0))                                      // room for none
        assertEquals(listOf(options, netplay, details), tab(fit = 9))                // never more than three
        assertEquals(listOf(jump), prioritisedHints(gamesTabHintCandidates(listOf(jump, Hint(NxButton.A, "Open"))), 3))
    }

    // The Games tab is the main menu, where B does nothing: no B Back, though its list offers one. A hidden tab pushed
    // over the menu goes back on B: B Back last, so the first to go when the room is short.
    @Test fun theGamesTabSaysBackOnlyWhilePushed() {
        val back = Hint(NxButton.B, "Back")
        assertFalse(back in gamesTabHintCandidates(hints()))
        assertEquals(back, gamesTabHintCandidates(hints(), pushed = true).last())
        assertEquals(gamesTabHintCandidates(hints()), gamesTabHintCandidates(hints(), pushed = true).dropLast(1))
    }

    // The main menu's tabs: B does nothing, so no B Back; a pushed hidden tab goes back on B, said last.
    @Test fun theMainMenuSaysBackOnlyOnAPushedTab() {
        val tool = MainRow.Tool(ToolRow(ToolKind.GAME_TIME, "Game Tracker", null))
        assertFalse(mainMenuHints(tool, MenuCategory.TOOLS, tabMenu = false, netplay = false, canSearch = true, hasTopIcons = false).any { it.button == NxButton.B })
        assertEquals(
            listOf(Hint(NxButton.A, "Open"), Hint(NxButton.MENU, "Options"), Hint(NxButton.B, "Back")),
            mainMenuHints(tool, MenuCategory.TOOLS, tabMenu = false, netplay = false, canSearch = true, hasTopIcons = true, pushed = true),
        )
    }

    // A typed prompt open on the page (the main menu's or the Games tab's search, a rename): its bottom row shows no
    // hints, read from the page's own screen; the tab words stay.
    @Test fun theMenuRowsHintsGoWhileThePageTypes() {
        val tab = TabBar(listOf(MenuCategory.HOME, MenuCategory.GAMES), 1)
        val games = Screen.Games(ListSource.AllGames, emptyList(), tabBar = tab)
        val home = Screen.Systems(listOf(MenuTab(MenuCategory.HOME, emptyList()), MenuTab(MenuCategory.TOOLS, emptyList())))
        assertTrue(menuRowHintsShown(buttonHints = true, noBar = false, page = games))
        assertFalse(menuRowHintsShown(buttonHints = true, noBar = false, page = games.copy(search = "")))
        assertTrue(menuRowHintsShown(buttonHints = true, noBar = false, page = home))
        assertFalse(menuRowHintsShown(buttonHints = true, noBar = false, page = home.copy(search = "mario")))
        assertFalse(menuRowHintsShown(buttonHints = false, noBar = false, page = games))
        assertFalse(menuRowHintsShown(buttonHints = true, noBar = true, page = home))
    }

    // The hints beside the tabs follow Button hints alone, Page title never: with buttons they show exactly while
    // Button hints is on and nothing is typed; touch only has no hints to press.
    @Test fun theMenuRowsHintsFollowButtonHintsNotPageTitle() {
        val home = Screen.Systems(listOf(MenuTab(MenuCategory.HOME, emptyList()), MenuTab(MenuCategory.TOOLS, emptyList())))
        for (title in listOf(false, true)) for (hints in listOf(false, true)) for (mode in com.nxredux.mobile.ui.nx.FooterMode.entries) {
            val toggles = com.nxredux.mobile.ui.nx.LayoutToggles(titles = if (title) emptyMap() else com.nxredux.mobile.settings.TitlePage.entries.associateWith { com.nxredux.mobile.ui.nx.TitleShown(name = false, count = false) })
            val c = com.nxredux.mobile.ui.nx.launcherChromeFor(hints, mode, toggles = toggles)
            val buttons = mode == com.nxredux.mobile.ui.nx.FooterMode.HINTS
            assertEquals(hints && buttons, menuRowHintsShown(c.buttonHints, c.noBar, home), "title=$title hints=$hints $mode")
            assertFalse(menuRowHintsShown(c.buttonHints, c.noBar, home.copy(search = "")), "title=$title hints=$hints $mode typing")
        }
    }

    @Test fun hintsFitFromTheFirstUntilOneRunsPastTheRoom() {
        assertEquals(3, hintsThatFit(listOf(40, 50, 30), gap = 10, room = 140))
        assertEquals(2, hintsThatFit(listOf(40, 50, 30), gap = 10, room = 139))
        assertEquals(1, hintsThatFit(listOf(40, 50, 30), gap = 10, room = 40))
        assertEquals(0, hintsThatFit(listOf(40, 50, 30), gap = 10, room = 39))     // not even the first
        assertEquals(0, hintsThatFit(emptyList(), gap = 10, room = 100))
    }

    @Test fun theGamesTabsBottomRowIsTheMenusTitleWhenPushedOrAlone() {
        val tabs = listOf(MenuCategory.HOME, MenuCategory.GAMES, MenuCategory.TOOLS)
        assertNull(tabBarTitle(TabBar(tabs, 1)))                                   // the tab row
        assertEquals("Games", tabBarTitle(TabBar(tabs, 1, pushed = true)))         // a pushed tab: its label
        assertEquals(APP_NAME, tabBarTitle(TabBar(listOf(MenuCategory.GAMES), 0)))  // one tab: the app's name
    }

    // Home on a game with details: X opens its Details panel, after Options and before Netplay; none without details.
    @Test fun homeGameHintsOfferTheDetailsPanel() {
        val game = MainRow.PinnedTool(ToolRow(ToolKind.GAME_TIME, "Game Tracker", null))
        assertEquals(
            listOf(Hint(NxButton.MENU, "Options"), Hint(NxButton.X, "Details"), Hint(NxButton.Y, "Netplay")),
            mainMenuHints(game, MenuCategory.HOME, tabMenu = false, netplay = true, canSearch = true, hasTopIcons = true, details = "Details"),
        )
        assertEquals(
            listOf(Hint(NxButton.MENU, "Options"), Hint(NxButton.Y, "Netplay")),
            mainMenuHints(game, MenuCategory.HOME, tabMenu = false, netplay = true, canSearch = true, hasTopIcons = true),
        )
    }

    @Test fun mainMenuHintsAreContextualWhenTopIconsShow() {
        val tool = MainRow.Tool(ToolRow(ToolKind.GAME_TIME, "Game Tracker", null))
        val collection = MainRow.Collection("Favorites", 3)
        // Home with a game/menu item and top icons: Options + Netplay (no redundant Recent/Search).
        assertEquals(
            listOf(Hint(NxButton.MENU, "Options"), Hint(NxButton.Y, "Netplay")),
            mainMenuHints(MainRow.PinnedTool(tool.row), MenuCategory.HOME, tabMenu = false, netplay = true, canSearch = true, hasTopIcons = true),
        )
        // Collections & Tools with top icons: Open, then Options.
        assertEquals(listOf(Hint(NxButton.A, "Open"), Hint(NxButton.MENU, "Options")), mainMenuHints(collection, MenuCategory.COLLECTIONS, tabMenu = false, netplay = false, canSearch = true, hasTopIcons = true))
        assertEquals(listOf(Hint(NxButton.A, "Open"), Hint(NxButton.MENU, "Options")), mainMenuHints(tool, MenuCategory.TOOLS, tabMenu = false, netplay = false, canSearch = true, hasTopIcons = true))
        // Pick a game (no menu, no hidden tabs) with top icons: clean empty right side.
        assertEquals(emptyList(), mainMenuHints(MainRow.PickAGame, MenuCategory.HOME, tabMenu = false, netplay = false, canSearch = true, hasTopIcons = true))
        // Without touchscreen top icons: falls back to Recent and Search.
        assertEquals(
            listOf(Hint(NxButton.SELECT, "Recent"), Hint(NxButton.START, "Search")),
            mainMenuHints(MainRow.PickAGame, MenuCategory.HOME, tabMenu = false, netplay = false, canSearch = true, hasTopIcons = false),
        )
    }

    @Test fun theKidsParentIconAloneWithoutATouchscreenKeepsRecentAndSearch() {
        val parentOnly = launcherTopActions(onHint = {}, canSearch = false, recent = false, onKidsLock = {})
        assertEquals(1, parentOnly.size)
        assertFalse(topIconsCoverHints(touchscreen = false, topIcons = parentOnly))
        assertEquals(
            listOf(Hint(NxButton.SELECT, "Recent"), Hint(NxButton.START, "Search")),
            mainMenuHints(MainRow.PickAGame, MenuCategory.HOME, tabMenu = false, netplay = false, canSearch = true,
                hasTopIcons = topIconsCoverHints(touchscreen = false, topIcons = parentOnly)),
        )
        assertTrue(topIconsCoverHints(touchscreen = true, topIcons = launcherTopActions(onHint = {}, canSearch = true)))
        // A small screen keeps the Layout icon alone: Recent and Search stay hints.
        assertFalse(topIconsCoverHints(touchscreen = true, topIcons = launcherTopActions(onHint = {}, canSearch = true, onLayout = {}, layoutOnly = true)))
        assertFalse(topIconsCoverHints(touchscreen = true, topIcons = emptyList()))
    }

    // A small screen's main menu keeps the Layout icon (and Kids Mode's Parent) alone, as its game lists do: the pad's
    // SELECT and START are Recent and Search there.
    @Test fun aSmallScreensMainMenuKeepsOnlyTheLayoutAndParentIcons() {
        val icons = launcherTopActions(onHint = {}, canSearch = true, onKidsLock = {}, onLayout = {}, layoutOnly = true)
        assertEquals(listOf("Layout", "Parent"), icons.map { it.description })
        assertEquals(listOf("Recent", "Search", "Layout"), launcherTopActions(onHint = {}, canSearch = true, onLayout = {}).map { it.description })
    }

    @Test fun visibleBarHintsKeepEveryHintInPadOrder() {
        // B Back shows as any other B action (Cancel, Resume) does, in pad order.
        assertEquals(
            listOf(Hint(NxButton.MENU, "Options"), Hint(NxButton.B, "Back"), Hint(NxButton.A, "Open")),
            visibleBarHints(listOf(Hint(NxButton.A, "Open"), Hint(NxButton.B, "Back"), Hint(NxButton.MENU, "Options"))),
        )
        assertEquals(
            listOf(Hint(NxButton.B, "Cancel"), Hint(NxButton.A, "OK")),
            visibleBarHints(listOf(Hint(NxButton.A, "OK"), Hint(NxButton.B, "Cancel"))),
        )
        assertEquals(
            listOf(Hint(NxButton.B, "Resume"), Hint(NxButton.A, "Quit")),
            visibleBarHints(listOf(Hint(NxButton.A, "Quit"), Hint(NxButton.B, "Resume"))),
        )
    }
}
