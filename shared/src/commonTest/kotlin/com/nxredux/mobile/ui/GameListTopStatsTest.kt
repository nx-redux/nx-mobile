package com.nxredux.mobile.ui

import com.nxredux.mobile.achievements.RaProgress
import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.ui.nx.HomeFrame
import com.nxredux.mobile.ui.nx.LauncherChrome
import com.nxredux.mobile.ui.nx.homeStripLineH
import kotlin.test.assertEquals
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Where a game list shows the selected game's info: on a line under its title in List, Minimal and Grid. */
class GameListTopStatsTest {
    @Test fun list_minimal_and_grid_have_the_header() {
        assertTrue(gameListTopStats(MenuStyle.LIST))
        assertTrue(gameListTopStats(MenuStyle.MINIMAL))
        assertTrue(gameListTopStats(MenuStyle.GRID))
        assertFalse(gameListTopStats(MenuStyle.CAROUSEL))
        assertFalse(gameListTopStats(MenuStyle.BACKDROP))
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

    private val time = InfoLine(InfoKind.TIME, "17m 43s")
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

    // Achievements picked with none for the game (no set, signed out): the details. Details picked with none stored: the
    // stand-in genre tag, never the achievements. A game's line is never empty.
    @Test fun a_kind_with_nothing_gives_way_to_the_details_then_the_game_tag() {
        assertEquals(listOf(genre, release), gameListHeaderLine(listOf(genre, release), achievements = true))
        assertEquals(listOf(InfoLine(InfoKind.GENRE, NO_GENRE)), gameListHeaderLine(listOf(count, goal), achievements = false))
        for (achievements in listOf(true, false))
            assertEquals(listOf(InfoLine(InfoKind.GENRE, NO_GENRE)), gameListHeaderLine(emptyList(), achievements))
    }

    // The header's height at text scale 1: the icons' row, as tall as the tab row.
    @Test fun the_header_is_the_icons_row_at_text_scale_1() {
        assertEquals(44f, gameListHeaderHeight(HomeFrame(0f, 0f, false)))
        assertEquals(44f, gameListHeaderHeight(HomeFrame(0f, 0f, true)))
    }

    // The title over the selected game's line: the block centred in the header, a game's line never empty; alone (no
    // game selected: an empty list, a search with no match), on the icons' centre line.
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

    // The Games tab: the title and its line centred on the top icons' centre (38 dp), as Home's top block; alone, the
    // title's box on it; a block too tall for that starts at the header's top.
    @Test fun the_games_tabs_header_centres_on_the_icons() {
        fun top(facts: List<InfoLine>, block: Float = 35.5f, lineH: Float = 18f) =
            gameListTitleTop(facts, true, height = 66f, block = block, lineH = lineH, centre = 38f)
        assertEquals(20.25f, top(listOf(time)))
        assertEquals(29f, top(emptyList()))
        assertEquals(0f, top(listOf(time), block = 142f, lineH = 54f))
        assertEquals(20.25f, gameListTitleTop(emptyList(), false, height = 66f, block = 35.5f, lineH = 18f, centre = 38f))
    }

    // The line turned off by a setting (Extra info off, two screens): the title stays where default settings put it,
    // the block's top, game selected or not.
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
