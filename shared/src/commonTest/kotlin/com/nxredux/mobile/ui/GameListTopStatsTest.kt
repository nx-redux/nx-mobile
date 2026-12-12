package com.nxredux.mobile.ui

import com.nxredux.mobile.achievements.RaProgress
import com.nxredux.mobile.ui.nx.LauncherChrome
import kotlin.test.assertEquals
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GameListTopStatsTest {
    // Two screens: the top screen shows the game's stats, so the list's title keeps its name alone, as Extra info off.
    @Test fun the_dual_game_list_drops_the_games_stats_only() {
        val chrome = LauncherChrome(buttonHints = false)
        assertEquals(chrome.copy(toggles = chrome.toggles.copy(games = com.nxredux.mobile.ui.nx.InfoShown.NONE)), gameListChrome(chrome, dual = true))
        assertEquals(chrome, gameListChrome(chrome, dual = false))
    }

    // The panel's icon on two screens (a trophy: the panel holds the achievements alone) only for a highlighted game
    // with a set; one screen keeps its rule.
    @Test fun the_dual_trophy_needs_a_set_on_the_highlighted_game() {
        val set = GameInfo(null, null, RaProgress(1, 5, "Next"))
        val none = GameInfo(null, null, RaProgress(0, 0, null))
        assertTrue(gameListPanelIcon(available = true, dual = true, set))
        assertFalse(gameListPanelIcon(available = true, dual = true, none))
        assertFalse(gameListPanelIcon(available = true, dual = true, null))
        assertFalse(gameListPanelIcon(available = false, dual = true, set))
        assertTrue(gameListPanelIcon(available = true, dual = false, null))
        assertFalse(gameListPanelIcon(available = false, dual = false, set))
    }

    private val time = InfoLine(InfoKind.TIME, "17m 43s")
    private val count = InfoLine(InfoKind.ACHIEVEMENTS, "0 of 47")
    private val goal = InfoLine(InfoKind.NEXT, "Next: Mechanical Missiles")
    private val genre = InfoLine(InfoKind.GENRE, "Shooter")
    private val release = InfoLine(InfoKind.RELEASE, "1984 · Capcom")

    // The one line under the title: the first element on that the game has, in the order Play time, Details,
    // Achievements; nothing on (or nothing known), no line, its room kept.
    @Test fun the_name_line_takes_the_first_element_on() {
        assertEquals(listOf(time), gameListHeaderLine(listOf(genre, release, count, goal, time)))
        assertEquals(listOf(genre, release), gameListHeaderLine(listOf(genre, release, count, goal)))
        assertEquals(listOf(count, goal), gameListHeaderLine(listOf(count, goal)))
        assertEquals(listOf(genre), gameListHeaderLine(listOf(genre, count)))
        assertEquals(emptyList(), gameListHeaderLine(emptyList()))
    }

    // The Grid's header goes with everything in it hidden (the settings decide, never the game, so the grid never
    // jumps): the game's name, on the Games tab its place and console, and the facts line's Info elements.
    @Test fun the_grid_header_goes_with_everything_in_it_hidden() {
        val none = com.nxredux.mobile.ui.nx.TitleShown(name = false, count = false, console = false)
        val off = com.nxredux.mobile.ui.nx.InfoShown.NONE
        assertFalse(gamesHeaderShown(tab = true, title = none, info = off))
        assertTrue(gamesHeaderShown(tab = true, title = none.copy(name = true), info = off))
        assertTrue(gamesHeaderShown(tab = true, title = none.copy(count = true), info = off))
        assertTrue(gamesHeaderShown(tab = true, title = none.copy(console = true), info = off))
        assertFalse(gamesHeaderShown(tab = false, title = none.copy(count = true, console = true), info = off))   // a list's place is in its top row
        assertTrue(gamesHeaderShown(tab = false, title = none, info = off.copy(playTime = true)))
        assertFalse(gamesHeaderShown(tab = true, title = none, info = off.copy(description = true)))   // the synopsis is not in the header
    }

    // A Carousel's caption is empty when the settings leave nothing in it (never the game, so the card never jumps):
    // the game's name, on the Games tab its console, and the Info elements a caption draws, the description included.
    @Test fun the_caption_is_empty_with_everything_in_it_hidden() {
        val none = com.nxredux.mobile.ui.nx.TitleShown(name = false, count = true, console = false)
        val off = com.nxredux.mobile.ui.nx.InfoShown.NONE
        assertTrue(gameCaptionEmpty(tab = true, title = none, info = off))   // Count is not in the caption
        assertFalse(gameCaptionEmpty(tab = true, title = none.copy(name = true), info = off))
        assertFalse(gameCaptionEmpty(tab = true, title = none.copy(console = true), info = off))
        assertTrue(gameCaptionEmpty(tab = false, title = none.copy(console = true), info = off))   // no console line off the tab
        assertFalse(gameCaptionEmpty(tab = true, title = none, info = off.copy(description = true)))
        assertFalse(gameCaptionEmpty(tab = true, title = none, info = off.copy(playTime = true)))
    }

    // A Consoles, Collections or Tools Grid's name line goes with its Name and Count both hidden.
    @Test fun a_tab_grid_name_line_goes_with_its_name_and_count_hidden() {
        val none = com.nxredux.mobile.ui.nx.TitleShown(name = false, count = false)
        assertFalse(com.nxredux.mobile.ui.nx.tabGridNameLineShown(none))
        assertTrue(com.nxredux.mobile.ui.nx.tabGridNameLineShown(none.copy(name = true)))
        assertTrue(com.nxredux.mobile.ui.nx.tabGridNameLineShown(none.copy(count = true)))
    }
}
