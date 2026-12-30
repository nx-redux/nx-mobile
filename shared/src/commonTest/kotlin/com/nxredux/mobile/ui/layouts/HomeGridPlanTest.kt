package com.nxredux.mobile.ui.layouts

import com.nxredux.mobile.library.GameEntry
import com.nxredux.mobile.library.SystemFolder
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.storage.ResumeInfo
import com.nxredux.mobile.ui.Listed
import com.nxredux.mobile.ui.MainRow
import com.nxredux.mobile.ui.ToolKind
import com.nxredux.mobile.ui.ToolRow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HomeGridPlanTest {
    private fun framed(w: Float, h: Float, small: Boolean = false, hints: Boolean = true, landscape: Boolean = false) = homeUnits(
        HomeFrame(w, h, h > w, insetStart = 20f, insetEnd = 20f, edge = 5f, row = 35f, hints = hints, landscape = landscape,
            twoLineName = true, smallFacts = small, topRow = false, homeGrid = true),
    )
    private fun touch(w: Float, h: Float) = homeUnits(
        HomeFrame(w, h, h > w, insetStart = 27f, insetEnd = 27f, edge = 12f, row = 44f, hints = false, twoLineName = true, topRow = false, homeGrid = true),
    )
    private val small = framed(427f, 320f, small = true)
    private val nova = framed(640f, 480f)
    private val wide = framed(854f, 480f)
    private val phone = touch(411f, 890f)
    private val fold = touch(832f, 696f)
    private val tablet = touch(1152f, 720f)
    private val tabletUp = touch(720f, 1152f)

    private val gba = SystemFolder("Game Boy Advance", "GBA", null, emptyList(), null, null, "Game Boy Advance (GBA)", false)
    private fun game(i: Int) = Listed(gba, GameEntry(ContentRef("r/$i"), "$i.gba", "$i", folder = ContentRef("f"), sourceId = "home", relativeDir = "Roms"))
    private fun home(pins: Int, tools: Int = 4): List<MainRow> = listOf(MainRow.Continue(game(0), ResumeInfo.NONE), MainRow.MonthCard) +
        (1..pins).map { MainRow.Pin(game(it)) } + (1..tools).map { MainRow.PinnedTool(ToolRow(ToolKind.APP, "T$it", null, "t$it")) } + MainRow.AllGames
    /** A tablet has the month, the tools and Browse all games in its dock, after the games. */
    private fun plan(u: HomeUnits, pins: Int, tools: Int = 4): HomeGridPlan {
        val rows = home(pins, tools)
        return homeGridPlan(if (u.face == HomeFace.TV) rows.filterNot(::homeDockChip) + MainRow.MonthCard + MainRow.AllGames else rows, u)
    }

    private fun assertBlock(across: Int, tile: Float, hero: Float, u: HomeUnits) {
        assertEquals(across, u.cols / 2)
        assertEquals(tile, u.span(2), 0.5f)
        assertEquals(hero, u.span(4), 0.5f)
    }

    @Test fun theAgreedSizes() {
        assertBlock(3, 122.3f, 254.7f, small)
        assertBlock(4, 141f, 294f, nova)
        assertBlock(5, 153.2f, 318.4f, wide)
        assertBlock(3, 111f, 234f, phone)
        assertBlock(5, 146f, 304f, fold)
        assertBlock(7, 146.6f, 305.1f, tablet)
        assertBlock(4, 157.5f, 327f, tabletUp)
        assertEquals(10f, small.gap); assertEquals(12f, nova.gap)
        assertEquals(HomeFace.TV, fold.face); assertEquals(HomeFace.TV, tabletUp.face)
    }

    @Test fun theBlockSitsInTheMiddleOfItsRoom() {
        for ((u, top) in listOf(nova to 100f, wide to 92f, phone to 156f)) assertEquals(top, plan(u, 12).top, 6f)
        val tv = { u: HomeUnits -> plan(u, 20) }
        assertEquals(282f, tv(fold).top, 2f); assertEquals(291f, tv(tablet).top, 3f); assertEquals(338f, tv(tabletUp).top, 2f)
        assertEquals(listOf(2, 2, 4), listOf(fold, tablet, tabletUp).map { tv(it).page })
        assertEquals(listOf(1, 2, 2, 5), listOf(small, nova, wide, phone).map { plan(it, 12).page })
    }

    // Button hints only moves the block: its tiles and its rows in view stay.
    @Test fun hidingTheHintsResizesNothing() {
        for ((w, h, s) in listOf(Triple(427f, 320f, true), Triple(640f, 480f, false), Triple(854f, 480f, false), Triple(890f, 411f, false))) {
            val on = framed(w, h, s); val off = framed(w, h, s, hints = false)
            assertEquals(on, off.copy(hints = true))
            assertEquals(plan(on, 9).page, plan(off, 9).page)
        }
    }

    // Two rows are always whole, clear of the name and the hints, on any screen shape.
    @Test fun aPageAlwaysFits() {
        for (w in 340..1300 step 40) for (h in 320..1300 step 35) for (landscape in listOf(false, true)) {
            val u = framed(w.toFloat(), h.toFloat(), small = h < 360, landscape = landscape)
            if (u.cols / homeTileUnits(u) < 2 || h < w / 3) continue
            val p = plan(u, 20)
            assertTrue(p.top > homeGridFoot(u), "$w x $h $landscape")
            assertTrue(p.blockEnd < homeGridBottom(u) + 1f, "$w x $h $landscape: ${p.blockEnd} past ${homeGridBottom(u)}")
        }
    }

    @Test fun itemsPackRoundTheBigTile() {
        val cells = plan(nova, 6).cells
        assertEquals(HomeCell(0, 0, 0, 4, 2), cells[0])
        assertEquals(listOf(4 to 0, 6 to 0, 4 to 1, 6 to 1, 0 to 2, 2 to 2, 4 to 2), cells.subList(1, 8).map { it.col to it.row })
    }

    // Beside the big tile a plain tile; further down the rest of its row; with none left a row of its own, a bar.
    @Test fun browseAllGamesFillsWhatIsLeft() {
        fun browse(u: HomeUnits, pins: Int) = plan(u, pins).let { p -> p.cells.last().let { Triple(it.row, it.units, p.height(it)) } }
        assertEquals(Triple(1, 2, nova.span(2)), browse(nova, 1))
        assertEquals(Triple(3, 8, 56f), browse(nova, 6))
        assertEquals(Triple(2, 4, nova.span(2)), browse(nova, 4))
        assertEquals(Triple(3, 4, small.span(2)), browse(small, 6))
        assertEquals(Triple(5, 6, 96f), browse(phone, 9))
    }

    @Test fun itScrollsByWholeRowsAndNeverCutsTheBigTile() {
        val p = plan(nova, 14)   // rows 0..4, the bar on 5
        fun cell(row: Int) = p.cells.first { it.row == row }
        assertEquals(0, p.topRow(cell(1), 0))
        assertEquals(2, p.topRow(cell(2), 0))
        assertEquals(2, p.topRow(cell(3), 2))
        assertEquals(3, p.topRow(cell(4), 2))
        assertEquals(3, p.topRow(cell(3), 3))
        assertEquals(0, p.topRow(cell(1), 2))
        assertEquals(p.rows - 2, p.lastTop)
        assertEquals(listOf(0, 0, 2, 2, 3), listOf(0f, 0.9f, 1.1f, 2.3f, 2.7f).map { p.nearestTop(it * p.pitch) })
        assertEquals(0, plan(nova, 1).lastTop)
        assertEquals(2, plan(phone, 9).lastTop)
    }

    // Square tiles leave a small screen room for one row: the next shows under it, and the last ends whole over the hints.
    @Test fun aSmallScreenShowsTheNextRowUnderTheFirst() {
        val p = plan(small, 6)
        assertTrue(p.blockEnd + small.gap + 60f < p.bottom)
        assertEquals(0, p.topRow(p.cells[1], 0))
        assertEquals(1, p.topRow(p.cells[2], 0))
        val last = p.cells.last()
        assertEquals(p.bottom - HOME_STRIP_MARGIN, p.y(last) + p.height(last) - p.offset(p.topRow(last, 0)), 0.01f)
        for (c in p.cells) p.offset(p.topRow(c, 0)).let { s ->
            assertTrue(p.y(c) - s >= p.top - 0.01f && p.y(c) + p.height(c) - s <= p.bottom, "$c")
        }
        assertEquals(p.lastTop, p.nearestTop(p.scrollEnd))
        assertTrue(homeGridPlan(home(1), small).scrollEnd < p.pitch)
    }

    @Test fun theFadesStartClearOfTheRingAndOnlyDarken() {
        for (u in listOf(small, nova, wide, phone, fold, tabletUp)) {
            val p = plan(u, 20)
            assertTrue(p.bottomFade(0f).first().first >= p.blockEnd + 5f, "$u")
            assertTrue(p.topFade(0f).last().first <= p.top - 5f)
            for (stops in listOf(homeFadeCurve(p.bottomFade(0f)), homeFadeCurve(p.topFade(0f)).reversed().map { -it.first to it.second }))
                stops.zipWithNext { a, b -> assertTrue(b.first >= a.first && b.second >= a.second - 0.001f, "$u: $a $b") }
        }
    }

    @Test fun aTileDimsEvenlyAsItLeavesThePage() {
        val p = plan(nova, 20)
        val hero = p.cells.first(); val next = p.cells.first { it.row == p.page }
        assertEquals(0f, p.dim(hero, 0f)); assertEquals(0.62f, p.dim(next, 0f), 0.001f)
        assertEquals(0.62f, p.dim(hero, 2 * p.pitch), 0.001f); assertEquals(0f, p.dim(next, p.pitch), 0.001f)
        val going = (0..20).map { p.dim(hero, 2 * p.pitch * it / 20) }
        going.zipWithNext { a, b -> assertTrue(b > a && b - a < 0.04f, "$a $b") }
    }

    @Test fun theFadesStayInOrderWhileTheGridMoves() {
        val sideways = touch(890f, 411f); val landscapeArt = framed(427f, 320f, small = true, landscape = true).copy(fontScale = 1.7f)
        for (u in listOf(small, nova, wide, phone, sideways, fold, tablet, tabletUp, landscapeArt)) {
            val p = plan(u, 20)
            for (i in -4..24) for (stops in p.shown(p.scrollEnd * i / 20).let { listOf(p.topFade(it), p.bottomFade(it)) }) {
                val curve = homeFadeCurve(stops)
                curve.zipWithNext { a, b -> assertTrue(b.first >= a.first, "$u: $stops") }
                assertEquals(stops.last().first, curve.last().first, "$u: drawn to the last stop")
            }
        }
        val p = plan(sideways, 20)
        assertTrue(sideways.h - p.bottomFade(p.pitch / 2).first().first >= 35.9f && p.bottomFade(0f).first().first > p.blockEnd)
    }

    @Test fun aPullNeverSwingsPastTheOtherEnd() {
        assertEquals(800f, homePullVelocity(-40f, 0f, 2000f)); assertEquals(-800f, homePullVelocity(40f, 0f, -2000f))
        assertEquals(300f, homePullVelocity(-40f, 0f, 300f))
        assertEquals(-2000f, homePullVelocity(-1f, 0f, -2000f))   // on its way out: the flick's own
    }

    // With little room of its own a fade reaches into the page, but never over a row at rest.
    @Test fun aTightFadeReachesInWhileTheGridMoves() {
        for (u in listOf(small, fold)) {
            val p = plan(u, 20); val rest = p.topFade(0f).last().first; val moving = p.topFade(p.pitch / 2).last().first
            assertTrue(rest <= p.top - 5f && moving - p.foot >= 35.9f, "$rest $moving")
            assertEquals(rest, p.topFade(p.scrollEnd).last().first)
        }
    }

    // Only a small screen's lies over the rows, so only it goes with the last one.
    @Test fun theBottomFadeStaysButOnASmallScreen() {
        val p = plan(nova, 20); assertEquals(1f, p.bottomShown(0f)); assertEquals(1f, p.bottomShown(p.scrollEnd))
        val s = plan(small, 20); assertEquals(1f, s.bottomShown(0f)); assertEquals(0f, s.bottomShown(s.scrollEnd))
    }

    @Test fun aPullGivesLessAndLessPastEitherEnd() {
        for (p in listOf(plan(nova, 20), plan(nova, 0))) {
            assertEquals(p.scrollEnd, p.shown(p.scrollEnd)); assertEquals(0f, p.shown(0f))
            val little = -p.shown(-50f); val far = -p.shown(-500f)
            assertTrue(little in 1f..50f && far > little && far < 64f, "$little $far")
            assertEquals(far, p.shown(p.scrollEnd + 500f) - p.scrollEnd, 0.01f)
        }
    }

    @Test fun aFadeNeverGoesBack() {
        val curve = homeFadeCurve(listOf(0f to 0f, 14f to 0.6f, 10f to 0.9f, 30f to 1f))
        curve.zipWithNext { a, b -> assertTrue(b.first >= a.first && b.second >= a.second - 0.001f, "$a $b") }
        assertEquals(30f to 1f, curve.last())
    }

    // A first run fills its rows exactly, with Show others and (off a tablet) Browse all games among them.
    @Test fun aFirstRunFillsItsPage() {
        assertEquals(listOf(3, 3, 5, 4, 6, 10, 8), listOf(small, nova, wide, phone, fold, tablet, tabletUp).map(::homePickCount))
        for (u in listOf(small, nova, wide, phone, fold, tablet, tabletUp)) {
            val picks = (1..homePickCount(u)).map { MainRow.Shelf(game(it), HomeShelf.TRY) }
            val p = homeGridPlan(picks + MainRow.ShowOthers + listOfNotNull(MainRow.AllGames.takeIf { u.face != HomeFace.TV }), u)
            assertEquals(u.cols, p.cells.last().let { it.col + it.units })
            if (u != small) assertEquals(0, p.lastTop)
        }
    }

    // Beside tools a chip keeps its place at the end, with or without the other.
    @Test fun theDocksChips() {
        val tool = MainRow.PinnedTool(ToolRow(ToolKind.APP, "T", null, "t"))
        val end = tablet.w - 27f - HOME_DOCK_CHIP_W
        assertEquals(end, homeDockLefts(listOf(tool, MainRow.MonthCard, MainRow.AllGames), tablet).last(), 0.01f)
        assertEquals(end, homeDockLefts(listOf(tool, MainRow.AllGames), tablet).last(), 0.01f)
        assertEquals(27f, homeDockLefts(listOf(MainRow.AllGames), tablet).last(), 0.01f)
        assertEquals(1, homeDockFit(tabletUp, chips = true))
    }
}
