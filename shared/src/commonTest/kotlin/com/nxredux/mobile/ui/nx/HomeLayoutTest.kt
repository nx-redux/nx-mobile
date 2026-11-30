package com.nxredux.mobile.ui.nx

import com.nxredux.mobile.shared.res.Res
import com.nxredux.mobile.shared.res.nx_mark
import com.nxredux.mobile.ui.InfoKind
import com.nxredux.mobile.ui.InfoLine
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HomeLayoutTest {
    /** The mockup's landscape body (WIDE, the strip on one line): 11 games, the first 2 inline, 9 in 3 rows of 3. */
    private val land = homeBoard(HomeFrame(960f, 344f, false, 960f / 432f), stripLines = 1, tools = 3, games = 11)
    /** The Fold cover (COLUMN, two strip lines): Continue and a row of 3 tools, then 10 games in 5 rows of 2, all below the first screen. */
    private val port = homeBoard(HomeFrame(475f, 291f, true), stripLines = 2, tools = 3, games = 10)

    /** The scroll for each move through [rows] (a row's first game; -1 the top section). */
    private fun walk(b: HomeBoard, h: Float, rows: List<Int>): List<Float> =
        rows.map { r -> homeScrollTo(if (r < 0) null else homeBoardPin(b, r * b.perRow), b.pageH, h) }

    private fun assertScrolls(expected: List<Float>, actual: List<Float>, what: String) {
        assertEquals(expected.size, actual.size, what)
        expected.zip(actual).forEachIndexed { i, (e, a) -> assertEquals(e, a, 0.05f, "$what, move $i") }
    }

    /** The scroll that puts [r]'s middle on the middle of a body [h] tall, held to 0 and the page's end. */
    private fun centred(b: HomeBoard, r: HomeRect, h: Float) = (r.y + r.h / 2f - h / 2f).coerceIn(0f, b.pageH - h)

    // The selected game's row sits in the middle of the body, the scroll held to the page's ends; the top section
    // scrolls to the top (DOWN through the rows, then UP).
    // Landscape (the wide face: tilesY = 350, pinH 186.6, rows 200.6 apart; then 3 tools in 1 row below them):
    // row 0 350 + 93.3 - 172 = 271.3, row 1 471.9, row 2 672.5 unless the page ends sooner.
    // Fold cover (topH = 235, tilesY = 295, pinH = 159.890625, rows 171.890625 apart; then 3 tools in 2 rows below).
    @Test fun theSelectedRowSitsInTheMiddle() {
        assertEquals(3, land.rowGames / land.perRow)
        val ends = land.pageH - 344f
        assertScrolls(listOf(271.3f, 471.9f, minOf(672.5f, ends), 471.9f, 271.3f, 0f), walk(land, 344f, listOf(0, 1, 2, 1, 0, -1)), "landscape")
        val pins = (0 until port.rowGames / port.perRow).map { homeBoardPin(port, it * port.perRow) }
        assertScrolls(pins.map { centred(port, it, 291f) } + 0f, walk(port, 291f, pins.indices.toList() + -1), "portrait")
        // The middle rows exactly centred, nothing held.
        val mid = homeBoardPin(port, 2 * port.perRow)
        assertEquals(291f / 2f, mid.y + mid.h / 2f - homeScrollTo(mid, port.pageH, 291f), 0.01f)
        // Every selected pin and tool fully in the 291 dp body with its ring room 5 dp clear.
        for (k in 0 until port.rowGames + port.toolTiles.size) {
            val p = homeBoardTile(port, k)
            val y = homeScrollTo(p, port.pageH, 291f)
            assertTrue(p.y - (NX_TILE_RING + 5f) >= y - 0.01f && p.y + p.h + NX_TILE_RING + 5f <= y + 291f + 0.01f, "tile $k in view")
        }
    }

    // LEFT and RIGHT along a row leave the scroll where it is: every tile of a row has the same target.
    @Test fun aRowsTilesShareTheirScroll() {
        val row1 = (3 until 6).map { homeScrollTo(homeBoardPin(land, it), land.pageH, 344f) }
        assertEquals(1, row1.distinct().size, "$row1")
    }

    // Held to the page's ends: a row near the top rests at 0, one near the end at the end.
    @Test fun theScrollIsHeldToThePagesEnds() {
        assertEquals(0f, homeScrollTo(HomeRect(0f, 40f, 100f, 100f), 1000f, 344f))
        assertEquals(656f, homeScrollTo(HomeRect(0f, 880f, 100f, 100f), 1000f, 344f))
        assertEquals(0f, homeScrollTo(HomeRect(0f, 120f, 100f, 100f), 300f, 344f))   // a page that fits: no scroll
    }

    // One row game (3 pinned, 2 inline, the tools under it) at 350: centred, 271.3.
    @Test fun aSingleRowOfGamesIsCentred() {
        val one = homeBoard(HomeFrame(960f, 344f, false, 960f / 432f), stripLines = 1, tools = 3, games = 3)
        assertEquals(271.3f, homeScrollTo(homeBoardPin(one, 0), one.pageH, 344f), 0.02f)
    }

    // A body at least the tile's height centres it, however little room is left; a shorter one (a phone on its side)
    // puts the tile's top at its top.
    @Test fun aShortBodyPutsTheRowsTopAtItsTop() {
        val tile = HomeRect(0f, 500f, 100f, 150f)
        assertEquals(500f, homeScrollTo(tile, 2000f, 100f), 0.01f)         // shorter than the tile
        assertEquals(500f, homeScrollTo(tile, 2000f, 150f), 0.01f)         // just the tile's height
        assertEquals(497.5f, homeScrollTo(tile, 2000f, 155f), 0.01f)       // under its ring room: still centred, whole
        assertEquals(475f, homeScrollTo(tile, 2000f, 200f), 0.01f)
    }

    // A selected top tile that shows whole on the first screen leaves the page at the top: Continue and the inline
    // games end at 28 + 308 = 336, their ring room and 5 dp (8) just inside the 344 dp body. The pinned tools band
    // follows the row games and scrolls into view cleanly as a row tile.
    @Test fun aSelectedToolScrollsIntoView() {
        val top = land.top
        for (t in top) assertEquals(null, homeTopScrollRect(t.rect, 344f), "${t.kind}: on the first screen")
        val tool = land.toolTiles.first()
        val y = homeScrollTo(tool, land.pageH, 344f)
        assertTrue(tool.y - (NX_TILE_RING + 5f) >= y - 0.01f && tool.y + tool.h + NX_TILE_RING + 5f <= y + 344f + 0.01f, "the tool in view")
        assertEquals(0f, homeScrollTo(homeTopScrollRect(top[0].rect, 344f), land.pageH, 344f), "back on Continue: the top")
        val under = homeBoard(HomeFrame(360f, 423f, false), 2, tools = 5, games = 4)
        under.top.forEach { assertEquals(null, homeTopScrollRect(it.rect, 423f), "UNDER ${it.kind}") }
    }

    // The scroll across recompositions: a new board snaps (to show the selection), a new selection eases to it from
    // wherever the page is (a drag's left offset included), and anything else (a rows swap on the same board: stats,
    // recents) keeps the offset, a drag's included, only clamped into a page that got shorter.
    // Row 1 at 471.9, as in theSelectedRowSitsInTheMiddle.
    @Test fun aRowsSwapKeepsTheScrollAndOnlyASelectionOrBoardChangeMovesIt() {
        val pageH = land.pageH
        val row1 = homeBoardPin(land, 3)
        val row2 = homeBoardPin(land, 6)
        assertEquals(HomeScrollStep(HomeScrollMove.SNAP, 471.9f), homeScrollStep(0f, null, land, null, row1, pageH, 344f).round())   // first layout
        assertEquals(HomeScrollStep(HomeScrollMove.KEEP, 200f), homeScrollStep(200f, land, land, null, null, pageH, 344f))   // Continue selected, rows swapped
        assertEquals(HomeScrollStep(HomeScrollMove.KEEP, 150f), homeScrollStep(150f, land, land, row1, row1, pageH, 344f))   // the same game: a drag kept
        assertEquals(HomeScrollStep(HomeScrollMove.KEEP, 138.4f), homeScrollStep(200f, land, land, row1, row1, 482.4f, 344f).round())   // a shorter page: clamped
        assertEquals(HomeScrollStep(HomeScrollMove.EASE, homeScrollTo(row2, pageH, 344f)), homeScrollStep(20f, land, land, row1, row2, pageH, 344f))   // a new selection
        assertEquals(HomeScrollStep(HomeScrollMove.EASE, 0f), homeScrollStep(150f, land, land, row1, null, pageH, 344f))             // to the top section
        assertEquals(HomeScrollMove.SNAP, homeScrollStep(150f, land, port, row1, row1, pageH, 291f).move)                       // a rotation
        val morePins = homeBoard(HomeFrame(960f, 344f, false, 960f / 432f), stripLines = 1, tools = 3, games = 10)
        assertEquals(HomeScrollMove.SNAP, homeScrollStep(150f, land, morePins, row1, row1, morePins.pageH, 344f).move)        // the pins changed
    }

    // A new selection centres its row whatever made it, a tap or the pad: row 1 (550.6 … 737.2) shows whole with the
    // page at 400, and still eases to the middle, 471.9, so a tile tapped anywhere slides to the centre.
    @Test fun aNewSelectionIsCentredWhateverMadeIt() {
        val row1 = homeBoardPin(land, 3)
        assertEquals(HomeScrollStep(HomeScrollMove.EASE, 471.9f), homeScrollStep(400f, land, land, homeBoardPin(land, 6), row1, land.pageH, 344f).round())
    }

    private fun HomeScrollStep.round() = copy(to = kotlin.math.round(to * 100f) / 100f)

    // A Home badge's pill over a picture is solid: its translucent black laid on the ground it shows on the plain ground,
    // so it looks the same there and hides the art under it; its word in the ink reads at least 4.5:1 on it.
    @Test fun theBadgeFillIsTheTranslucentPillOnTheGround() {
        val colors = NxColors()
        val fill = homeBadgeFill(colors.background)
        assertEquals(1f, fill.alpha)
        assertEquals(Color.Black.copy(alpha = 0.62f).compositeOver(colors.background), fill)
        val grey = Color(0xFF808080)
        assertEquals(1f, homeBadgeFill(grey).alpha)
        assertEquals(Color.Black.copy(alpha = 0.62f).compositeOver(grey), homeBadgeFill(grey))
        val (hi, lo) = listOf(colors.listText.luminance(), fill.luminance()).sortedDescending()
        assertTrue((hi + 0.05f) / (lo + 0.05f) >= 4.5f, "contrast ${(hi + 0.05f) / (lo + 0.05f)}")
    }

    @Test fun signedOutDropsAchievementData() {
        val lines = listOf(InfoLine(InfoKind.TIME, "Today 1m 31s"), InfoLine(InfoKind.ACHIEVEMENTS, "0 of 35"), InfoLine(InfoKind.NEXT, "Next: That Was Easy"))
        assertEquals(lines, homeInfo(lines, signedIn = true))
        assertEquals(listOf(InfoLine(InfoKind.TIME, "Today 1m 31s")), homeInfo(lines, signedIn = false))
    }

    // Home's captions (Continue, the pinned games) keep only the TIME segment, in place, whatever else there is.
    @Test fun captionsKeepOnlyTheTime() {
        val time = InfoLine(InfoKind.TIME, "Yesterday 1h 12m")
        val lines = listOf(time, InfoLine(InfoKind.ACHIEVEMENTS, "3 of 35"), InfoLine(InfoKind.NEXT, "Next: That Was Easy"))
        assertEquals(listOf(time), timeOnly(lines))
        assertEquals(emptyList(), timeOnly(listOf(InfoLine(InfoKind.ACHIEVEMENTS, "0 of 35"))))   // no time: no caption line
        assertEquals(emptyList(), timeOnly(emptyList()))
    }

    // Wide when w / menu h ≥ 2.15; every other screen split.
    @Test fun theShapeRulesAtEachMockupScreen() {
        assertEquals(listOf(HomeArrangement.SPLIT, HomeArrangement.WIDE), HomeArrangement.entries)
        assertEquals(HomeArrangement.WIDE, homeArrangement(960f, 344f))        // the mockup's landscape, 2.22: wide
        assertEquals(HomeArrangement.SPLIT, homeArrangement(475f, 291f))        // Fold cover
        assertEquals(HomeArrangement.SPLIT, homeArrangement(933f, 616f))       // large
        assertEquals(HomeArrangement.SPLIT, homeArrangement(704f, 845f))       // large portrait
        assertEquals(HomeArrangement.SPLIT, homeArrangement(360f, 423f))        // the Flip's tall portrait
        assertEquals(HomeArrangement.WIDE, homeArrangement(840f, 248f))        // the Flip's landscape 2.50
    }

    // Pick a game's NX mark: the drawn mark (not its 108 viewBox) is 60% of the card's height.
    @Test fun theMarkIsSixtyPercentOfTheCard() {
        for ((h, drawn) in listOf(328f to 196.8f, 275f to 165f, 600f to 360f, 813f to 487.8f, 395f to 237f, 232f to 139.2f)) {
            assertEquals(drawn, homeMarkBox(h) * 44.13f / 108f, 0.01f)
        }
    }

    // The mark is the app's own nx_mark, at 10%.
    @Test fun theMarkIsFaint() {
        assertEquals(com.nxredux.mobile.shared.res.Res.drawable.nx_mark, homePickMark)
        assertEquals(0.10f, HOME_MARK_ALPHA)
    }

    // The real Flip in landscape (dumpsys): a 2520 × 1080 window at 480 dpi, less the 36 dp cutout on the left and the
    // 30 dp status bar: an app area (menu area) of 804 × 330, 2.44:1. Its bars leave Home a body 804 × ~261 (the capture:
    // Continue 245 tall), taller than body + 88 = 330 assumes, so the body alone (804 / 349 = 2.30) read as split.
    // The wide rule goes by the app area itself.
    @Test fun theRealFlipLandscapeIsWide() {
        val flip = 804f / 330f
        assertEquals(HomeArrangement.SPLIT, homeArrangement(804f, 261f, menuRatio = 1.9f))   // the app area decides, not the body
        assertEquals(HomeArrangement.WIDE, homeArrangement(804f, 261f, menuRatio = flip))
        assertTrue(homeIsWide(HomeFrame(804f, 261f, portrait = false, menuRatio = flip)))
        // The wide cutoff is 2.15 on the app area: every 20:9 phone in landscape is wide, 16:9 and the unfolded Fold split.
        for ((what, ratio) in listOf("s23 (880 × 406)" to 880f / 406f, "pixel7, small (914 × 411, 800 × 360)" to 914f / 411f,
            "pixel8pro (997 × 448)" to 997f / 448f, "tall 21:9 (840 × 360)" to 840f / 360f, "the Flip" to 2.44f, "the mockup (960 × 432)" to 960f / 432f)) {
            assertEquals(HomeArrangement.WIDE, homeArrangement(800f, 300f, menuRatio = ratio), what)
        }
        for ((what, ratio) in listOf("old 16:9 (731 × 411 less the bars)" to 1.9f, "the unfolded Fold" to 1.33f, "just under" to 2.14f)) {
            assertEquals(HomeArrangement.SPLIT, homeArrangement(800f, 300f, menuRatio = ratio), what)
        }
        assertEquals(HomeArrangement.WIDE, homeArrangement(700f, 215f))    // 700 / 303 = 2.31
        assertEquals(HomeArrangement.SPLIT, homeArrangement(600f, 200f))   // 600 / 288 = 2.08
    }
}
