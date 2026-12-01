package com.nxredux.mobile.ui

import com.nxredux.mobile.achievements.RaProgress
import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.ui.nx.LauncherChrome
import kotlin.test.assertEquals
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Where a game list shows the selected game's info: on a line under its title in List, Minimal and Grid. */
class GameListTopStatsTest {
    @Test fun list_minimal_and_grid_show_it_under_the_title() {
        assertTrue(gameListTopStats(MenuStyle.LIST, titleShown = true, extraInfo = true))   // hints shown or hidden
        assertFalse(gameListTopStats(MenuStyle.LIST, titleShown = false, extraInfo = true))   // no title: the bar's row
        assertTrue(gameListTopStats(MenuStyle.MINIMAL, titleShown = true, extraInfo = true))
        assertTrue(gameListTopStats(MenuStyle.GRID, titleShown = true, extraInfo = true))
        assertFalse(gameListTopStats(MenuStyle.CAROUSEL, titleShown = true, extraInfo = true))
        assertFalse(gameListTopStats(MenuStyle.BACKDROP, titleShown = true, extraInfo = true))
        assertFalse(gameListTopStats(MenuStyle.GRID, titleShown = false, extraInfo = true))   // no title: the tile keeps it
        assertFalse(gameListTopStats(MenuStyle.MINIMAL, titleShown = true, extraInfo = false))
    }

    // Two screens: the top screen shows the game's stats, so the list's title keeps its name alone, as Extra info off.
    @Test fun the_dual_game_list_drops_the_games_stats_only() {
        val chrome = LauncherChrome(listTitle = true, extraInfo = true, buttonHints = false)
        assertEquals(chrome.copy(extraInfo = false), gameListChrome(chrome, dual = true))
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

    // The header's third row is the list's: whatever game is highlighted (details or none, an Android game), the
    // header keeps one height, so the list under it never moves.
    @Test fun the_headers_third_row_is_decided_for_the_whole_list() {
        assertTrue(gameListHeaderNext(signedIn = true, panelShown = true))
        assertFalse(gameListHeaderNext(signedIn = false, panelShown = true))   // signed out: only some games have a panel
        assertFalse(gameListHeaderNext(signedIn = true, panelShown = false))
    }

    @Test fun the_next_goal_follows_its_count_and_the_play_time_goes_under() {
        val time = InfoLine(InfoKind.TIME, "Today, 18s total")
        val count = InfoLine(InfoKind.ACHIEVEMENTS, "0 of 27")
        val goal = InfoLine(InfoKind.NEXT, "Next: Midway")
        val genre = InfoLine(InfoKind.GENRE, "Shooter")
        val release = InfoLine(InfoKind.RELEASE, "1984 · Capcom")
        assertEquals(listOf(count, goal) to listOf(time), gameListHeaderRows(listOf(count, goal, time), next = true))
        assertEquals(listOf(count) to listOf(time), gameListHeaderRows(listOf(count, time), next = true))   // every achievement unlocked
        assertEquals(listOf(count, goal) to emptyList(), gameListHeaderRows(listOf(count, goal), next = true))   // never played
        // Without achievements to show: the facts, the release line under them.
        assertEquals(listOf(time, genre) to listOf(release), gameListHeaderRows(listOf(time, genre, release), next = true))
        // One row only: everything on it, in order.
        assertEquals(listOf(count, goal, time) to emptyList(), gameListHeaderRows(listOf(count, goal, time), next = false))
        assertEquals(emptyList<InfoLine>() to emptyList(), gameListHeaderRows(emptyList(), next = true))
    }

    // The title over the selected game's lines: its block centred in the header; alone (no lines to draw), on the
    // icons' centre line, the header's height (so the list) the same either way.
    @Test fun a_title_alone_sits_on_the_icons_centre() {
        val time = InfoLine(InfoKind.TIME, "2h")
        val ownRow = listOf(InfoLine(InfoKind.NEXT, "Win"), InfoLine(InfoKind.RELEASE, "1998"))
        // Text scale 1 without achievements: a 44 dp header, a 35 dp block (the title and one line) of 18 dp boxes.
        fun one(facts: List<InfoLine>) = gameListTitleTop(facts, next = false, height = 44f, block = 35f, lineH = 18f, pitch = 17.5f, iconsH = 44f)
        assertEquals(4.5f, one(listOf(time)))   // a first-row line
        assertEquals(13f, one(emptyList()))   // no lines: the 18 dp box centred on the 44 dp icons
        assertEquals(4.5f, one(ownRow))   // next off: the own-row kinds are drawn on the first row
        // With achievements: a 61 dp header, the next goal's row kept under the first.
        fun two(facts: List<InfoLine>, pitch: Float = 17.5f) = gameListTitleTop(facts, next = true, height = 61f, block = 53f, lineH = 18f, pitch = pitch, iconsH = 44f)
        assertEquals(4f, two(listOf(time)))   // a first-row line
        assertEquals(4f, two(listOf(time) + ownRow))
        assertEquals(13f, two(emptyList()))   // no lines
        assertEquals(13f, two(ownRow))   // only own-row lines: the first row is empty, the title alone (box 13–31, the row below from 39)
        assertEquals(4f, two(ownRow, pitch = 8f))   // were the row below (from 20) to meet the lone title: a first-row line's top
        // A huge font: a box taller than the icons never goes above the block's top.
        assertEquals(4f, gameListTitleTop(emptyList(), next = false, height = 150f, block = 142f, lineH = 54f, pitch = 50f, iconsH = 44f))
    }
}
