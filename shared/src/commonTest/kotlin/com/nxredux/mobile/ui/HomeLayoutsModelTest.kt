package com.nxredux.mobile.ui

import com.nxredux.mobile.gametime.GameTotal
import com.nxredux.mobile.library.GameEntry
import com.nxredux.mobile.library.SystemFolder
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.storage.ResumeInfo
import com.nxredux.mobile.ui.nx.HomeShelf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class HomeLayoutsModelTest {
    private val gba = SystemFolder("Game Boy Advance", "GBA", null, emptyList(), null, null, "Game Boy Advance (GBA)", false)
    private fun listed(name: String) = Listed(gba, GameEntry(ContentRef("r/$name"), "$name.gba", name, folder = ContentRef("f"), sourceId = "home", relativeDir = "Roms/Game Boy Advance (GBA)"))
    private val zelda = GameTotal(1, "Zelda", "GBA", "Roms/Game Boy Advance (GBA)/Zelda.gba", totalMs = 5_400_000, plays = 3, lastPlayedAt = 10)

    private val cont = MainRow.Continue(listed("Kirby"), ResumeInfo(9, "file:///shot.png"))
    private val a = listed("A"); private val b = listed("B"); private val c = listed("C")
    private val t1 = ToolRow(ToolKind.SETTINGS, "Settings", null)
    private val t2 = ToolRow(ToolKind.CHEAT_DB, "Cheats & Patches", null)
    private val t3 = ToolRow(ToolKind.GAME_TIME, "Game Tracker", null)
    private val stats = HomeStats(playedMs = 7_200_000, unlocks = 4, signedIn = true, top = zelda, computed = true)

    @Test fun list_and_carousel_order_continue_pins_shelves_then_tools() {
        val home = buildHome(cont, listOf(a, b), listOf(t1, t2), stats, shelves = listOf(HomeShelf.NEW to listOf(c)))
        val rows = homeTabRows(home, MenuStyle.LIST)
        assertIs<MainRow.Continue>(rows[0])
        assertEquals(listOf(a, b), rows.subList(1, 3).map { (it as MainRow.Pin).entry })
        assertEquals(c, (rows[3] as MainRow.Shelf).entry)
        assertEquals(listOf(t1, t2), rows.drop(4).map { (it as MainRow.PinnedTool).row })
    }
    @Test fun grid_order_places_tools_after_pins_and_before_shelves() {
        val home = buildHome(cont, listOf(a), listOf(t1), stats, shelves = listOf(HomeShelf.NEW to listOf(c)))
        assertEquals(home.top + home.pins + home.tools + home.shelves, homeTabRows(home, MenuStyle.GRID))
        assertEquals(homeTabRows(home), homeTabRows(home, MenuStyle.GRID))
    }
    @Test fun carousel_places_pinned_tools_left_of_continue_and_starts_on_continue() {
        val home = buildHome(cont, listOf(a, b), listOf(t1, t2, t3), stats, shelves = listOf(HomeShelf.NEW to listOf(c)))
        val rows = homeTabRows(home, MenuStyle.CAROUSEL)
        assertEquals(listOf(t1, t2, t3), rows.take(3).map { (it as MainRow.PinnedTool).row })
        assertIs<MainRow.Continue>(rows[3])
        assertEquals(listOf(a, b), rows.subList(4, 6).map { (it as MainRow.Pin).entry })
        assertEquals(c, (rows[6] as MainRow.Shelf).entry)
        assertEquals(3, homeInitialIndex(rows))
    }
    @Test fun fresh_install_with_tools_places_tools_left_of_pick_a_game_and_starts_on_pick_a_game() {
        val home = buildHome(null, emptyList(), listOf(t1), stats)
        val rows = homeTabRows(home, MenuStyle.CAROUSEL)
        assertEquals(t1, (rows[0] as MainRow.PinnedTool).row)
        assertEquals(MainRow.PickAGame, rows[1])
        assertEquals(1, homeInitialIndex(rows))
    }
}
