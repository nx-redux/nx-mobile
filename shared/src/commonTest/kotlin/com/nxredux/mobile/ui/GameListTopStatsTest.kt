package com.nxredux.mobile.ui

import com.nxredux.mobile.achievements.RaProgress
import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.ui.nx.HOME_GRID_HEADER_PAD
import com.nxredux.mobile.ui.nx.HomeFrame
import com.nxredux.mobile.ui.nx.LauncherChrome
import com.nxredux.mobile.ui.nx.MENU_TAB_ROW_HEIGHT
import com.nxredux.mobile.ui.nx.homeStripLineH
import com.nxredux.mobile.ui.nx.homeStripPitch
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

    private val time = InfoLine(InfoKind.TIME, "4 days ago, 17m 43s total")
    private val count = InfoLine(InfoKind.ACHIEVEMENTS, "0 of 47")
    private val goal = InfoLine(InfoKind.NEXT, "Next: Mechanical Missiles")
    private val genre = InfoLine(InfoKind.GENRE, "Shooter")
    private val release = InfoLine(InfoKind.RELEASE, "1984 · Capcom")

    // A played game: its play time alone, whatever Layouts → Game info says and whatever else it has.
    @Test fun a_played_game_shows_its_play_time() {
        for (achievements in listOf(true, false)) {
            assertEquals(listOf(time), gameListHeaderLine(listOf(count, goal, time, genre, release), achievements))
            assertEquals(listOf(time), gameListHeaderLine(listOf(time, genre, release), achievements))
            assertEquals(listOf(time), gameListHeaderLine(listOf(count, time), achievements))
            assertEquals(listOf(time), gameListHeaderLine(listOf(time), achievements))
        }
    }

    // Never played: Game info picks the line, the count with its next goal or the genre with the release.
    @Test fun an_unplayed_game_shows_what_game_info_picks() {
        val all = listOf(count, goal, genre, release)
        assertEquals(listOf(count, goal), gameListHeaderLine(all, achievements = true))
        assertEquals(listOf(genre, release), gameListHeaderLine(all, achievements = false))
        assertEquals(listOf(count), gameListHeaderLine(listOf(count, genre), achievements = true))   // every achievement unlocked
        assertEquals(listOf(genre), gameListHeaderLine(listOf(count, genre), achievements = false))   // a genre, no release
    }

    // The kind picked has nothing for the game (no set, signed out, no stored details): the other kind, else the
    // stand-in genre tag, so a game's line is never empty and the title never moves.
    @Test fun a_kind_with_nothing_gives_way_to_the_other_then_the_game_tag() {
        assertEquals(listOf(genre, release), gameListHeaderLine(listOf(genre, release), achievements = true))
        assertEquals(listOf(count, goal), gameListHeaderLine(listOf(count, goal), achievements = false))
        for (achievements in listOf(true, false))
            assertEquals(listOf(InfoLine(InfoKind.GENRE, NO_GENRE)), gameListHeaderLine(emptyList(), achievements))
    }

    // One line under the title for every list, signed in or not: the header's height never follows the game.
    @Test fun the_header_is_the_title_and_one_line() {
        for (portrait in listOf(false, true)) for (font in listOf(0.85f, 1f, 1.3f, 2f)) {
            val f = HomeFrame(0f, 0f, portrait, textScale = font)
            val block = homeStripPitch(f) + homeStripLineH(f)
            assertEquals(block, gameListHeaderBlock(f), "portrait=$portrait font=$font")
            assertEquals(maxOf(MENU_TAB_ROW_HEIGHT.value, block + 2 * HOME_GRID_HEADER_PAD), gameListHeaderHeight(f), "portrait=$portrait font=$font")
        }
        // Text scale 1: the icons' row, as tall as the tab row.
        assertEquals(44f, gameListHeaderHeight(HomeFrame(0f, 0f, false)))
        assertEquals(44f, gameListHeaderHeight(HomeFrame(0f, 0f, true)))
    }

    // The title over the selected game's line: the block centred in the header, a game's line never empty; alone (no
    // game selected: an empty list, a search with no match), on the icons' centre line, the header's height (so the
    // list) the same either way.
    @Test fun a_title_alone_sits_on_the_icons_centre() {
        // Text scale 1: a 44 dp header, a 35.5 dp block (the title and one line) of 18 dp boxes.
        fun top(facts: List<InfoLine>, line: Boolean = true) = gameListTitleTop(facts, line, height = 44f, block = 35.5f, lineH = 18f, iconsH = 44f)
        assertEquals(4.25f, top(listOf(time)))
        assertEquals(4.25f, top(listOf(genre, release)))
        assertEquals(4.25f, top(gameListHeaderLine(emptyList(), achievements = true)))   // an unscraped game: its tag
        assertEquals(13f, top(emptyList()))   // no game: the 18 dp box centred on the 44 dp icons
        // A huge font: a box taller than the icons never goes above the block's top.
        assertEquals(4f, gameListTitleTop(emptyList(), true, height = 150f, block = 142f, lineH = 54f, iconsH = 44f))
    }

    // The line turned off by a setting (Extra info off, two screens): the title stays where default settings put it,
    // the block's top, game selected or not, at every font scale.
    @Test fun a_title_whose_line_is_off_stays_where_the_default_puts_it() {
        for (font in listOf(0.85f, 1f, 1.3f, 2f)) {
            val f = com.nxredux.mobile.ui.nx.HomeFrame(0f, 0f, false, textScale = font)
            val h = gameListHeaderHeight(f); val b = gameListHeaderBlock(f); val lh = homeStripLineH(f)
            val default = gameListTitleTop(listOf(time), true, h, b, lh)
            assertEquals(default, gameListTitleTop(listOf(time), false, h, b, lh), "font=$font")
            assertEquals(default, gameListTitleTop(emptyList(), false, h, b, lh), "font=$font")
        }
        assertEquals(4.25f, gameListTitleTop(emptyList(), false, height = 44f, block = 35.5f, lineH = 18f, iconsH = 44f))
    }
}
