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

    private fun tools(n: Int) = (1..n).map { ToolRow(ToolKind.APP, "App $it", "app.$it") }

    @Test fun gridRowsOrderCardsAfterContinue() {
        val home = buildHome(cont, listOf(a, b), tools(6), stats)
        val rows = homeRows(home, MenuStyle.GRID, toolsFit = 8)
        assertEquals(listOf(cont, MainRow.MonthCard, MainRow.MostPlayedCard), rows.take(3))
        assertEquals(listOf(a, b), rows.subList(3, 5).map { (it as MainRow.Pin).entry })
        assertEquals(6, rows.subList(5, 11).count { it is MainRow.PinnedTool })
        assertIs<MainRow.PinnedTool>(rows.last())   // room left over stays empty: no add square
        assertEquals(11, rows.size)
    }
    @Test fun stripOverflowBecomesMoreTools() {
        val rows = homeRows(buildHome(cont, emptyList(), tools(13), stats), MenuStyle.GRID, toolsFit = 8)
        assertEquals(7, rows.count { it is MainRow.PinnedTool })
        assertEquals(MainRow.MoreTools(6), rows.last())
        val exact = homeRows(buildHome(cont, emptyList(), tools(8), stats), MenuStyle.GRID, toolsFit = 8)
        assertEquals(8, exact.count { it is MainRow.PinnedTool })
        assertEquals(false, exact.any { it is MainRow.MoreTools })
    }
    @Test fun noToolsNoStrip() {
        val rows = homeRows(buildHome(cont, listOf(a), emptyList(), stats), MenuStyle.GRID, toolsFit = 8)
        assertEquals(false, rows.any { it is MainRow.MoreTools || it is MainRow.PinnedTool })
    }
    @Test fun carouselRowOrder() {
        val home = buildHome(cont, listOf(a), listOf(t1), stats, shelves = listOf(HomeShelf.NEW to listOf(c)))
        val rows = homeRows(home, MenuStyle.CAROUSEL, toolsFit = 8)
        assertEquals(listOf(MainRow.AllGames, MainRow.MostPlayedCard, MainRow.MonthCard, cont), rows.take(4))
        assertEquals(a, (rows[4] as MainRow.Pin).entry)
        assertEquals(c, (rows[5] as MainRow.Shelf).entry)
        assertEquals(listOf<MainRow>(MainRow.PinnedTool(t1)), rows.drop(6))
        assertEquals(3, homeInitialIndex(rows))
    }
    @Test fun minimalAndListHaveNoCards() {
        val home = buildHome(cont, listOf(a), listOf(t1), stats)
        for (style in listOf(MenuStyle.MINIMAL, MenuStyle.LIST)) {
            val rows = homeRows(home, style, toolsFit = 8)
            assertEquals(listOf<MainRow>(cont, MainRow.Pin(a), MainRow.PinnedTool(t1)), rows)
        }
    }
    @Test fun freshInstallHasNoCards() {
        val home = buildHome(null, emptyList(), emptyList(), stats, shelves = listOf(HomeShelf.NEW to listOf(c)))
        assertEquals(listOf(MainRow.PickAGame, MainRow.Shelf(c, HomeShelf.NEW)), homeRows(home, MenuStyle.GRID, toolsFit = 8))
        val carousel = homeRows(home, MenuStyle.CAROUSEL, toolsFit = 8)
        assertEquals(listOf(MainRow.AllGames, MainRow.PickAGame), carousel.take(2))
    }
    @Test fun statsOffHasNoCards() {
        val rows = homeRows(buildHome(cont, emptyList(), emptyList(), stats), MenuStyle.GRID, toolsFit = 8, cards = false)
        assertEquals(listOf<MainRow>(cont), rows)
    }
    @Test fun nothingPlayedThisMonthKeepsMonthCardOnly() {
        val idle = stats.copy(playedMs = 0, top = null)
        val rows = homeRows(buildHome(cont, emptyList(), emptyList(), idle), MenuStyle.GRID, toolsFit = 8)
        assertEquals(listOf(cont, MainRow.MonthCard), rows)
    }
    // Stats still computing: This month waits with "…"; Most played comes only with a game, so no card is taken away.
    @Test fun pendingStatsHaveNoMostPlayedCard() {
        val pending = stats.copy(computed = false)
        assertEquals(listOf(cont, MainRow.MonthCard), homeRows(buildHome(cont, emptyList(), emptyList(), pending), MenuStyle.GRID, toolsFit = 8))
    }
    // The tablet: the stats cards leave the grid for the dock, after the tools.
    @Test fun tvRowsPutCardsInTheDock() {
        val rows = homeRows(buildHome(cont, listOf(a), listOf(t1), stats), MenuStyle.GRID, toolsFit = 9, tv = true)
        assertEquals(listOf<MainRow>(cont, MainRow.Pin(a), MainRow.PinnedTool(t1), MainRow.MonthCard, MainRow.MostPlayedCard), rows)
        assertEquals(2, homeGridEnd(rows, tv = true))
    }
    @Test fun tvWithoutToolsStartsTheDockOnTheCards() {
        val rows = homeRows(buildHome(cont, listOf(a), emptyList(), stats), MenuStyle.GRID, toolsFit = 9, tv = true)
        assertEquals(listOf<MainRow>(cont, MainRow.Pin(a), MainRow.MonthCard, MainRow.MostPlayedCard), rows)
        assertEquals(2, homeGridEnd(rows, tv = true))
        assertEquals(4, homeGridEnd(rows, tv = false))   // handheld: the cards are grid items
    }
    // Minimal and List on a tablet: the stats are the dock's chips after the tools.
    @Test fun tvMinimalAndListPutTheChipsInTheDock() {
        val home = buildHome(cont, listOf(a), listOf(t1), stats)
        for (style in listOf(MenuStyle.MINIMAL, MenuStyle.LIST))
            assertEquals(listOf<MainRow>(cont, MainRow.Pin(a), MainRow.PinnedTool(t1), MainRow.MonthCard, MainRow.MostPlayedCard),
                homeRows(home, style, toolsFit = 9, tv = true))
    }
    // The Carousel on a tablet sits in the Grid's frame: its games in the row, the cards the dock's chips after the tools.
    @Test fun tvCarouselRowsAsTheGrids() {
        val home = buildHome(cont, listOf(a), listOf(t1), stats)
        for (style in listOf(MenuStyle.CAROUSEL, MenuStyle.BACKDROP))
            assertEquals(homeRows(home, MenuStyle.GRID, toolsFit = 9, tv = true), homeRows(home, style, toolsFit = 9, tv = true))   // one game: nothing to balance
        assertEquals(MainRow.AllGames, homeRows(home, MenuStyle.CAROUSEL, toolsFit = 9).first())   // a handheld keeps All games first
    }
    // The games either side of the first row: 1st right, 2nd left, 3rd right, ...
    @Test fun balancedRowsAlternateSides() {
        val g = listOf("1", "2", "3", "4", "5").map { MainRow.Pin(listed(it)) }
        assertEquals(listOf<MainRow>(g[3], g[1], cont, g[0], g[2], g[4]), homeBalanced(listOf<MainRow>(cont) + g))
        assertEquals(listOf<MainRow>(g[1], cont, g[0]), homeBalanced(listOf<MainRow>(cont) + g.take(2)))
        assertEquals(listOf<MainRow>(cont, g[0]), homeBalanced(listOf(cont, g[0])))
    }
    // The tablet's games: 2 units, six across; Art type Landscape makes them 4, three across.
    @Test fun tvLandscapeGamesTakeFourUnits() {
        assertEquals(2, homeItemUnits(MainRow.Pin(a), tv = true))
        assertEquals(4, homeItemUnits(MainRow.Pin(a), tv = true, landscape = true))
        assertEquals(4, homeItemUnits(cont, tv = true, landscape = true))
    }
}
