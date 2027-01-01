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
    private val stats = HomeStats(playedMs = 7_200_000, unlocks = 4, signedIn = true, computed = true)

    private val new = MainRow.Shelf(c, HomeShelf.NEW)
    private fun tools(n: Int) = (1..n).map { ToolRow(ToolKind.APP, "App $it", "app.$it") }

    // The last game, the month, the pins, the tools, then the way to every other game.
    @Test fun gridRowsEndWithBrowseAllGames() {
        val home = buildHome(cont, listOf(a, b), tools(3), stats).copy(news = listOf(new))
        assertEquals(
            listOf(cont, MainRow.MonthCard, MainRow.Pin(a), MainRow.Pin(b), new) + tools(3).map { MainRow.PinnedTool(it) } + MainRow.AllGames,
            homeRows(home, MenuStyle.GRID),
        )
    }
    // Recent games come before the pins, a pinned one shown among them alone; the suggestions after them, then the tools.
    @Test fun gridShowsEachGameOnce() {
        val built = buildHome(cont, listOf(a, b, cont.entry), listOf(t1), stats, recents = listOf(cont.entry, b)).copy(tries = listOf(MainRow.Shelf(c, HomeShelf.TRY)))
        val recent = MainRow.Shelf(b, HomeShelf.RECENT)
        val tool = MainRow.PinnedTool(t1)
        assertEquals(listOf(cont, MainRow.MonthCard, recent, MainRow.Pin(a), built.tries[0], tool, MainRow.AllGames), homeRows(built, MenuStyle.GRID))
        assertEquals(listOf(cont, recent, MainRow.Pin(a), built.tries[0], tool, MainRow.MonthCard, MainRow.AllGames), homeRows(built, MenuStyle.GRID, tv = true, dockFit = 9))
    }
    @Test fun aFirstRunSuggestsGames() {
        val picks = listOf(a, b, c).map { MainRow.Shelf(it, HomeShelf.TRY) }
        val home = buildHome(null, emptyList(), emptyList(), stats).copy(picks = picks, morePicks = true)
        assertEquals(picks + MainRow.ShowOthers + MainRow.AllGames, homeRows(home, MenuStyle.GRID))
        for (style in listOf(MenuStyle.LIST, MenuStyle.MINIMAL)) assertEquals(picks + MainRow.ShowOthers + MainRow.AllGames, homeRows(home, style), "$style")
        // A small screen has Show others beside the big one.
        assertEquals(listOf(picks[0], MainRow.ShowOthers, picks[1], picks[2], MainRow.AllGames), homeRows(home, MenuStyle.GRID, low = true))
        assertEquals(picks + MainRow.AllGames, homeRows(home.copy(morePicks = false), MenuStyle.GRID, tv = true, dockFit = 3))
        assertEquals(3, homeGridEnd(homeRows(home.copy(morePicks = false), MenuStyle.GRID, tv = true, dockFit = 3), tv = true))
        assertEquals(0, homeInitialIndex(homeRows(home, MenuStyle.GRID)))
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
    // The library, the tools and the month before Continue, the month nearest; the Grid's games after it, the new ones last.
    @Test fun carouselRowOrder() {
        val home = buildHome(cont, listOf(a), listOf(t1), stats, recents = listOf(b))
            .copy(tries = listOf(MainRow.Shelf(c, HomeShelf.TRY)), news = listOf(new))
        val rows = homeRows(home, MenuStyle.CAROUSEL)
        assertEquals(listOf(MainRow.AllGames, MainRow.PinnedTool(t1), MainRow.MonthCard, cont), rows.take(4))
        assertEquals(listOf(MainRow.Shelf(b, HomeShelf.RECENT), MainRow.Pin(a), home.tries[0], new), rows.drop(4))
        assertEquals(3, homeInitialIndex(rows))
    }
    // Before a game is played the Carousel opens on the first suggestion, wherever its row has it.
    @Test fun aFirstRunsCarouselOpensOnTheFirstSuggestion() {
        val picks = listOf(a, b, c).map { MainRow.Shelf(it, HomeShelf.TRY) }.leading()
        val home = buildHome(null, emptyList(), listOf(t1), stats).copy(picks = picks, morePicks = true)
        val rows = homeRows(home, MenuStyle.CAROUSEL)
        assertEquals(listOf(MainRow.AllGames, MainRow.PinnedTool(t1)) + picks + MainRow.ShowOthers, rows)
        assertEquals(2, homeInitialIndex(rows))
        val tablet = homeRows(home, MenuStyle.CAROUSEL, tv = true, dockFit = 9)
        assertEquals(listOf(picks[2], picks[0], picks[1], MainRow.ShowOthers, MainRow.PinnedTool(t1), MainRow.AllGames), tablet)
        assertEquals(1, homeInitialIndex(tablet))
    }
    // List and Minimal: no cards, and every tool a row after the games, before Browse all games.
    @Test fun minimalAndListPutEveryToolBeforeBrowseAllGames() {
        val home = buildHome(cont, listOf(a), tools(6), stats).copy(tries = listOf(MainRow.Shelf(b, HomeShelf.TRY)), news = listOf(new))
        for (style in listOf(MenuStyle.MINIMAL, MenuStyle.LIST))
            assertEquals(listOf(cont, MainRow.Pin(a), home.tries[0], new) + tools(6).map { MainRow.PinnedTool(it) } + MainRow.AllGames, homeRows(home, style))
    }
    @Test fun freshInstallHasNoCards() {
        val home = buildHome(null, emptyList(), emptyList(), stats)
        assertEquals(listOf<MainRow>(MainRow.PickAGame), homeRows(home, MenuStyle.GRID))
        val carousel = homeRows(home, MenuStyle.CAROUSEL)
        assertEquals(listOf<MainRow>(MainRow.PickAGame), carousel)
    }
    @Test fun statsOffHasNoCards() {
        val rows = homeRows(buildHome(cont, emptyList(), emptyList(), stats), MenuStyle.GRID, cards = false)
        assertEquals(listOf(cont, MainRow.AllGames), rows)
    }
    @Test fun nothingPlayedThisMonthKeepsMonthCardOnly() {
        val idle = stats.copy(playedMs = 0)
        val rows = homeRows(buildHome(cont, emptyList(), emptyList(), idle), MenuStyle.CAROUSEL)
        assertEquals(listOf(MainRow.AllGames, MainRow.MonthCard, cont), rows)
    }
    // Stats still computing: This month waits with "…" in its place, so nothing moves when they arrive.
    @Test fun pendingStatsKeepTheMonthCard() {
        val pending = stats.copy(computed = false)
        assertEquals(listOf(MainRow.AllGames, MainRow.MonthCard, cont), homeRows(buildHome(cont, emptyList(), emptyList(), pending), MenuStyle.CAROUSEL))
    }
    // The tablet: the stats cards leave the grid for the dock, after the tools.
    @Test fun tvRowsPutCardsInTheDock() {
        val rows = homeRows(buildHome(cont, listOf(a), listOf(t1), stats), MenuStyle.GRID, tv = true, dockFit = 9)
        assertEquals(listOf<MainRow>(cont, MainRow.Pin(a), MainRow.PinnedTool(t1), MainRow.MonthCard, MainRow.AllGames), rows)
        assertEquals(2, homeGridEnd(rows, tv = true))
    }
    @Test fun tvWithoutToolsStartsTheDockOnTheCards() {
        val rows = homeRows(buildHome(cont, listOf(a), emptyList(), stats), MenuStyle.GRID, tv = true, dockFit = 9)
        assertEquals(listOf<MainRow>(cont, MainRow.Pin(a), MainRow.MonthCard, MainRow.AllGames), rows)
        assertEquals(2, homeGridEnd(rows, tv = true))
        assertEquals(4, homeGridEnd(rows, tv = false))   // handheld: the cards are grid items
    }
    // Minimal and List on a tablet: the stats are the dock's chips after the tools.
    @Test fun tvMinimalAndListPutTheChipsInTheDock() {
        val home = buildHome(cont, listOf(a), listOf(t1), stats)
        for (style in listOf(MenuStyle.MINIMAL, MenuStyle.LIST))
            assertEquals(listOf<MainRow>(cont, MainRow.Pin(a), MainRow.PinnedTool(t1), MainRow.MonthCard, MainRow.AllGames),
                homeRows(home, style, tv = true, dockFit = 9))
    }
    // The Carousel on a tablet: its games in the row, the cards the dock's chips after the tools.
    @Test fun tvCarouselHasTheCardsInTheDock() {
        val home = buildHome(cont, listOf(a), listOf(t1), stats)
        for (style in listOf(MenuStyle.CAROUSEL, MenuStyle.BACKDROP))
            assertEquals(listOf<MainRow>(cont, MainRow.Pin(a), MainRow.PinnedTool(t1), MainRow.MonthCard, MainRow.AllGames), homeRows(home, style, tv = true, dockFit = 9))   // one game: nothing to balance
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
