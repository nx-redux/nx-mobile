package com.nxredux.mobile.ui

import com.nxredux.mobile.gametime.GameTotal
import com.nxredux.mobile.library.GameEntry
import com.nxredux.mobile.library.SystemFolder
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.storage.ResumeInfo
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HomeModelTest {
    private val gba = SystemFolder("Game Boy Advance", "GBA", null, emptyList(), null, null, "Game Boy Advance (GBA)", false)
    private fun listed(name: String) = Listed(gba, GameEntry(ContentRef("r/$name"), "$name.gba", name, folder = ContentRef("f"), sourceId = "home", relativeDir = "Roms/Game Boy Advance (GBA)"))
    private val zelda = GameTotal(1, "Zelda", "GBA", "Roms/Game Boy Advance (GBA)/Zelda.gba", totalMs = 5_400_000, plays = 3, lastPlayedAt = 10)
    private val cont = MainRow.Continue(listed("Kirby"), ResumeInfo(9, "file:///shot.png"))
    private val stats = HomeStats(playedMs = 7_200_000, unlocks = 4, signedIn = true, top = zelda, computed = true)

    private val g1 = listed("G1"); private val g2 = listed("G2"); private val g3 = listed("G3")
    private val t1 = ToolRow(ToolKind.SETTINGS, "Settings", null)
    private val t2 = ToolRow(ToolKind.CHEAT_DB, "Cheats & Patches", null)
    private val t3 = ToolRow(ToolKind.GAME_TIME, "Game Tracker", null)
    private val t4 = ToolRow(ToolKind.RETRO_ACHIEVEMENTS, "RetroAchievements", null)
    private val t5 = ToolRow(ToolKind.ARTWORK, "Artwork", null)
    private fun contOf(g: Listed) = MainRow.Continue(g, ResumeInfo.NONE)

    @Test fun buildHomePreservesTopPinsToolsOrderAndStrip() {
        val h = buildHome(cont, listOf(g3, g1, g2), listOf(t2, t1, t3, t4, t5), stats)
        assertFalse(h.freshInstall)
        assertEquals(listOf<MainRow>(cont), h.top)
        assertEquals(listOf(MainRow.Pin(g3), MainRow.Pin(g1), MainRow.Pin(g2)), h.pins)
        assertEquals(listOf(t2, t1, t3, t4, t5).map { MainRow.PinnedTool(it) }, h.tools)
        assertEquals(homeStrip(stats), h.strip)
    }

    @Test fun continueGameIsNotARowGame() {
        val h = buildHome(contOf(g1), listOf(g1, g2), emptyList(), stats)
        assertEquals(listOf<MainRow>(contOf(g1)), h.top)
        assertEquals(listOf(MainRow.Pin(g2)), h.pins)
    }

    @Test fun freshInstallShowsPickAGameWithoutStripOrStats() {
        for (s in listOf(
            stats,
            HomeStats(playedMs = 0, unlocks = 0, signedIn = true, top = null, computed = true),
            HomeStats(null, null, signedIn = false, top = null, computed = false),
        )) {
            val h = buildHome(null, emptyList(), emptyList(), s)
            assertTrue(h.freshInstall)
            assertEquals(listOf<MainRow>(MainRow.PickAGame), h.top)
            assertNull(h.strip)
            assertEquals(emptyList(), h.pins)
        }
    }

    @Test fun viewCounts() {
        val h = buildHome(cont, listOf(g1, g2, g3), listOf(t1, t2, t3, t4, t5), stats)
        assertEquals(HomeView(homeStrip(stats), tools = 5, games = 3), homeView(h, homeRows(h, MenuStyle.GRID, toolsFit = 5, cards = false)))
    }

    @Test fun lastGameWithoutResumeStateIsStillContinue() {
        val noResume = MainRow.Continue(listed("Kirby"), ResumeInfo.NONE)
        val home = buildHome(noResume, emptyList(), emptyList(), stats)
        assertEquals(noResume, home.top.first())
        assertFalse(home.freshInstall)
    }

    @Test fun pinsWithOnlyToolsAreNotAFreshInstall() {
        val home = buildHome(null, emptyList(), listOf(t2, t1), HomeStats(playedMs = 0, unlocks = 0, signedIn = true, top = null, computed = true))
        assertFalse(home.freshInstall)
        assertEquals(listOf<MainRow>(MainRow.PickAGame), home.top)
        assertEquals(listOf(MainRow.PinnedTool(t2), MainRow.PinnedTool(t1)), home.tools)
        assertEquals(emptyList(), home.pins)
    }

    @Test fun pinnedGamesAloneAreNotAFreshInstall() {
        val home = buildHome(null, listOf(listed("Zelda")), emptyList(), stats)
        assertFalse(home.freshInstall)
        assertEquals(MainRow.PickAGame, home.top.first())
        assertEquals(listOf(MainRow.Pin(listed("Zelda"))), home.pins)
    }

    @Test fun unavailableToolIsSkipped() {
        val available = listOf(t2, t1)
        val rows = pinnedToolRows(listOf("GAME_TIME", "SETTINGS", "RETRO_ACHIEVEMENTS", "CHEAT_DB"), available)
        assertEquals(listOf(t1, t2), rows)
    }

    @Test fun onlyUnavailableToolPinnedIsAFreshInstall() {
        val rows = pinnedToolRows(listOf("ARTWORK"), listOf(t1))
        val home = buildHome(null, emptyList(), rows, HomeStats(0, 0, signedIn = true, top = null, computed = true))
        assertTrue(home.freshInstall)
    }
}
