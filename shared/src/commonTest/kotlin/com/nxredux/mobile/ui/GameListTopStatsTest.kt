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
}
