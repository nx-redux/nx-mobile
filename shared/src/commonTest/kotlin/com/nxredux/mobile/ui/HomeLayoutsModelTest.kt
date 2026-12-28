package com.nxredux.mobile.ui

import com.nxredux.mobile.gametime.GameTotal
import com.nxredux.mobile.library.GameEntry
import com.nxredux.mobile.library.SystemFolder
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.storage.ResumeInfo
import com.nxredux.mobile.ui.layouts.HomeShelf
import kotlin.test.Test
import kotlin.test.assertEquals

class HomeLayoutsModelTest {
    private val gba = SystemFolder("Game Boy Advance", "GBA", null, emptyList(), null, null, "Game Boy Advance (GBA)", false)
    private fun listed(name: String) = Listed(gba, GameEntry(ContentRef("r/$name"), "$name.gba", name, folder = ContentRef("f"), sourceId = "home", relativeDir = "Roms/Game Boy Advance (GBA)"))
    private val zelda = GameTotal(1, "Zelda", "GBA", "Roms/Game Boy Advance (GBA)/Zelda.gba", totalMs = 5_400_000, plays = 3, lastPlayedAt = 10)

    private val cont = MainRow.Continue(listed("Kirby"), ResumeInfo(9, "file:///shot.png"))
    private val a = listed("A"); private val b = listed("B"); private val c = listed("C")
    private val t1 = ToolRow(ToolKind.SETTINGS, "Settings", null)
    private val stats = HomeStats(playedMs = 7_200_000, unlocks = 4, signedIn = true, top = zelda, computed = true)

    private fun tools(n: Int) = (1..n).map { ToolRow(ToolKind.APP, "App $it", "app.$it") }

    @Test fun gridRowsAreTheCardsTheToolsThenTheGames() {
        val home = buildHome(cont, listOf(a, b), tools(3), stats, shelves = listOf(HomeShelf.NEW to listOf(c)))
        val rows = homeRows(home, MenuStyle.GRID)
        assertEquals(listOf(cont, MainRow.MonthCard, MainRow.MostPlayedCard), rows.take(3))
        assertEquals(tools(3).map { MainRow.PinnedTool(it) }, rows.subList(3, 6))
        assertEquals(listOf<MainRow>(MainRow.Pin(a), MainRow.Pin(b), MainRow.Shelf(c, HomeShelf.NEW)), rows.drop(6))
    }
    // The group holds four: a fifth tool goes behind "+N" in its last place.
    @Test fun moreToolsThanTheGroupHoldsGoBehindMore() {
        for (style in listOf(MenuStyle.GRID, MenuStyle.CAROUSEL, MenuStyle.BACKDROP)) {
            val rows = homeRows(buildHome(cont, listOf(a), tools(5), stats), style)
            assertEquals(tools(3).map { MainRow.PinnedTool(it) } + MainRow.MoreTools(2), rows.filter(::homeStripRow), "$style")
            val exact = homeRows(buildHome(cont, listOf(a), tools(4), stats), style)
            assertEquals(tools(4).map { MainRow.PinnedTool(it) }, exact.filter(::homeStripRow), "$style")
        }
    }
    @Test fun aTabletsDockHoldsAsManyToolsAsItsPlaces() {
        val rows = homeRows(buildHome(cont, emptyList(), tools(13), stats), MenuStyle.GRID, tv = true, dockFit = 8)
        assertEquals(7, rows.count { it is MainRow.PinnedTool })
        assertEquals(MainRow.MoreTools(6), rows.last(::homeStripRow))
        val exact = homeRows(buildHome(cont, emptyList(), tools(8), stats), MenuStyle.GRID, tv = true, dockFit = 8)
        assertEquals(8, exact.count { it is MainRow.PinnedTool })
        assertEquals(false, exact.any { it is MainRow.MoreTools })
    }
    @Test fun noToolsNoGroup() {
        val rows = homeRows(buildHome(cont, listOf(a), emptyList(), stats), MenuStyle.GRID)
        assertEquals(false, rows.any { it is MainRow.MoreTools || it is MainRow.PinnedTool })
    }
    @Test fun carouselRowOrder() {
        val home = buildHome(cont, listOf(a), listOf(t1), stats, shelves = listOf(HomeShelf.NEW to listOf(c)))
        val rows = homeRows(home, MenuStyle.CAROUSEL)
        assertEquals(listOf(MainRow.AllGames, MainRow.MostPlayedCard, MainRow.MonthCard, MainRow.PinnedTool(t1), cont), rows.take(5))
        assertEquals(listOf<MainRow>(MainRow.Pin(a), MainRow.Shelf(c, HomeShelf.NEW)), rows.drop(5))
        assertEquals(4, homeInitialIndex(rows))
    }
    // List and Minimal: no cards, and every tool a row between the pinned games and the shelves.
    @Test fun minimalAndListPutEveryToolAfterThePinnedGames() {
        val home = buildHome(cont, listOf(a), tools(6), stats, shelves = listOf(HomeShelf.NEW to listOf(c)))
        for (style in listOf(MenuStyle.MINIMAL, MenuStyle.LIST))
            assertEquals(listOf(cont, MainRow.Pin(a)) + tools(6).map { MainRow.PinnedTool(it) } + MainRow.Shelf(c, HomeShelf.NEW), homeRows(home, style))
    }
    @Test fun freshInstallHasNoCards() {
        val home = buildHome(null, emptyList(), emptyList(), stats, shelves = listOf(HomeShelf.NEW to listOf(c)))
        assertEquals(listOf(MainRow.PickAGame, MainRow.Shelf(c, HomeShelf.NEW)), homeRows(home, MenuStyle.GRID))
        val carousel = homeRows(home, MenuStyle.CAROUSEL)
        assertEquals(listOf(MainRow.PickAGame, MainRow.Shelf(c, HomeShelf.NEW)), carousel)
    }
    @Test fun statsOffHasNoCards() {
        val rows = homeRows(buildHome(cont, emptyList(), emptyList(), stats), MenuStyle.GRID, cards = false)
        assertEquals(listOf<MainRow>(cont), rows)
    }
    @Test fun nothingPlayedThisMonthKeepsMonthCardOnly() {
        val idle = stats.copy(playedMs = 0, top = null)
        val rows = homeRows(buildHome(cont, emptyList(), emptyList(), idle), MenuStyle.GRID)
        assertEquals(listOf(cont, MainRow.MonthCard), rows)
    }
    // Stats still computing: This month waits with "…"; Most played comes only with a game, so no card is taken away.
    @Test fun pendingStatsHaveNoMostPlayedCard() {
        val pending = stats.copy(computed = false)
        assertEquals(listOf(cont, MainRow.MonthCard), homeRows(buildHome(cont, emptyList(), emptyList(), pending), MenuStyle.GRID))
    }
    // The tablet: the stats cards leave the grid for the dock, after the tools.
    @Test fun tvRowsPutCardsInTheDock() {
        val rows = homeRows(buildHome(cont, listOf(a), listOf(t1), stats), MenuStyle.GRID, tv = true, dockFit = 9)
        assertEquals(listOf<MainRow>(cont, MainRow.Pin(a), MainRow.PinnedTool(t1), MainRow.MonthCard, MainRow.MostPlayedCard), rows)
        assertEquals(2, homeGridEnd(rows, tv = true))
    }
    @Test fun tvWithoutToolsStartsTheDockOnTheCards() {
        val rows = homeRows(buildHome(cont, listOf(a), emptyList(), stats), MenuStyle.GRID, tv = true, dockFit = 9)
        assertEquals(listOf<MainRow>(cont, MainRow.Pin(a), MainRow.MonthCard, MainRow.MostPlayedCard), rows)
        assertEquals(2, homeGridEnd(rows, tv = true))
        assertEquals(4, homeGridEnd(rows, tv = false))   // handheld: the cards are grid items
    }
    // Minimal and List on a tablet: the stats are the dock's chips after the tools.
    @Test fun tvMinimalAndListPutTheChipsInTheDock() {
        val home = buildHome(cont, listOf(a), listOf(t1), stats)
        for (style in listOf(MenuStyle.MINIMAL, MenuStyle.LIST))
            assertEquals(listOf<MainRow>(cont, MainRow.Pin(a), MainRow.PinnedTool(t1), MainRow.MonthCard, MainRow.MostPlayedCard),
                homeRows(home, style, tv = true, dockFit = 9))
    }
    // The Carousel on a tablet sits in the Grid's frame: its games in the row, the cards the dock's chips after the tools.
    @Test fun tvCarouselRowsAsTheGrids() {
        val home = buildHome(cont, listOf(a), listOf(t1), stats)
        for (style in listOf(MenuStyle.CAROUSEL, MenuStyle.BACKDROP))
            assertEquals(homeRows(home, MenuStyle.GRID, tv = true, dockFit = 9), homeRows(home, style, tv = true, dockFit = 9))   // one game: nothing to balance
        assertEquals(MainRow.AllGames, homeRows(home, MenuStyle.CAROUSEL).first())   // a handheld keeps All games first
    }
    // The games either side of the first row: 1st right, 2nd left, 3rd right, ...
    @Test fun balancedRowsAlternateSides() {
        val g = listOf("1", "2", "3", "4", "5").map { MainRow.Pin(listed(it)) }
        assertEquals(listOf<MainRow>(g[3], g[1], cont, g[0], g[2], g[4]), homeBalanced(listOf<MainRow>(cont) + g))
        assertEquals(listOf<MainRow>(g[1], cont, g[0]), homeBalanced(listOf<MainRow>(cont) + g.take(2)))
        assertEquals(listOf<MainRow>(cont, g[0]), homeBalanced(listOf(cont, g[0])))
    }
}
