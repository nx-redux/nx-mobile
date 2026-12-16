package com.nxredux.mobile.ui.nx

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HomeUnitsTest {
    private fun frame(w: Float, h: Float, inset: Float, portrait: Boolean = false, inSkin: Boolean = false) =
        HomeFrame(w, h, portrait, insetStart = inset, insetEnd = inset, inSkin = inSkin)

    @Test fun novaIs8Units() {
        val u = homeUnits(frame(640f, 436f, 38f))
        assertEquals(HomeFace.HANDHELD, u.face); assertEquals(8, u.cols)
        assertEquals(60f, u.unit, 0.01f); assertEquals(132f, u.span(2), 0.01f)
    }
    @Test fun phoneIs10Units() {
        val u = homeUnits(frame(844f, 346f, 38f))
        assertEquals(HomeFace.HANDHELD, u.face); assertEquals(10, u.cols)
        assertEquals(66f, u.unit, 0.01f); assertEquals(144f, u.span(2), 0.01f)
    }
    @Test fun pocketIs6Units() {
        val u = homeUnits(frame(480f, 316f, 30f))
        assertEquals(6, u.cols); assertEquals(60f, u.unit, 0.01f)
    }
    @Test fun brickIs6Units() = assertEquals(6, homeUnits(frame(512f, 340f, 30f)).cols)
    @Test fun skinPortraitIs4Units() = assertEquals(4, homeUnits(frame(354f, 466f, 28f, portrait = true, inSkin = true)).cols)
    @Test fun unfoldedFoldIsTv() = assertEquals(HomeFace.TV, homeUnits(frame(933f, 700f, 38f)).face)
    @Test fun unfoldedFoldInSkinIsHandheld() {
        val u = homeUnits(frame(933f, 700f, 38f, inSkin = true))
        assertEquals(HomeFace.HANDHELD, u.face); assertEquals(12, u.cols)
    }
    // A short body (a landscape skin's glass): under the one-line details a whole row fits at four columns.
    @Test fun shortSkinLandscapeKeepsItsColumns() = assertEquals(4, homeUnits(frame(427f, 340f, 28f, inSkin = true)).cols)
    @Test fun tabletIsTv() {
        val u = homeUnits(frame(1316f, 779f, 38f))
        assertEquals(HomeFace.TV, u.face); assertEquals(12, u.cols); assertEquals(196.67f, u.span(2), 0.01f)
    }
    @Test fun xStepsByUnitAndGap() = assertEquals(38f + 6 * 72f, homeUnits(frame(640f, 436f, 38f)).x(6), 0.01f)

    @Test fun packNova() = assertEquals(
        listOf(HomeCell(0, 0, 0, 4), HomeCell(1, 4, 0, 2), HomeCell(2, 6, 0, 2), HomeCell(3, 0, 1, 2), HomeCell(4, 2, 1, 2), HomeCell(5, 4, 1, 2), HomeCell(6, 6, 1, 2)),
        homePack(listOf(4, 2, 2, 2, 2, 2, 2), 8),
    )
    @Test fun packPocket() = assertEquals(
        listOf(0 to 0, 4 to 0, 0 to 1, 2 to 1, 4 to 1), homePack(listOf(4, 2, 2, 2, 2), 6).map { it.col to it.row },
    )
    @Test fun packSkin() = assertEquals(listOf(0 to 0, 0 to 1, 2 to 1), homePack(listOf(4, 2, 2), 4).map { it.col to it.row })

    // The tools' 32 dp squares centred in the 44 dp bottom row (436 − 22 − 16); the content area ends on the row's top
    // (436 − 44) with the tools or the hints alone; with neither the row is dropped, 12 above the bottom.
    @Test fun stripTopNova() {
        val u = homeUnits(frame(640f, 436f, 38f))
        assertEquals(398f, homeStripTop(u, hasTools = true), 0.01f); assertEquals(436f, homeStripTop(u, hasTools = false), 0.01f)
        assertEquals(392f, homeViewBottom(u, hasTools = true), 0.01f); assertEquals(392f, homeViewBottom(u, hasTools = false), 0.01f)
        assertEquals(424f, homeViewBottom(u.copy(hints = false), hasTools = false), 0.01f)
    }
    // As many 32 dp squares, 8 apart, as fit beside the hints' room: the same however wide the hints draw.
    @Test fun toolsFitBesideTheHints() = assertEquals(9, homeToolsFit(homeUnits(frame(640f, 436f, 38f))))
    @Test fun barSquaresStepFromTheInset() {
        val u = homeUnits(frame(640f, 436f, 38f))
        assertEquals(32f, homeBarSquare(u)); assertEquals(38f + 2 * 40f, homeBarX(u, 2), 0.01f)
    }
    @Test fun aSmallScreensSquaresAreSmaller() = assertEquals(32f, homeBarSquare(homeUnits(frame(427f, 240f, 38f))))
    @Test fun dockFitTablet() {
        val u = homeUnits(frame(1316f, 779f, 38f))
        assertEquals(9, homeDockFit(u, chips = true)); assertEquals(18, homeDockFit(u, chips = false))
    }
    // An upright tablet too narrow for a square beside both chips still keeps one place: its tools behind "+N", reachable.
    @Test fun dockFitKeepsOnePlace() {
        val u = homeUnits(frame(640f, 1100f, 62f))
        assertEquals(1, homeDockFit(u, chips = true))
    }
}

class PinnedSheetColsTest {
    @Test fun phoneTakesFive() = assertEquals(5, pinnedSheetCols(844f))
    @Test fun novaTakesFour() = assertEquals(4, pinnedSheetCols(640f))
    @Test fun narrowTakesOne() = assertEquals(1, pinnedSheetCols(100f))

    // With nothing in the top row it is dropped, as an empty bottom row is: the page's body starts at the top and the
    // content HOME_EMPTY_ROW_EDGE under the screen's edge, so every layout gets the row's room.
    @Test fun a_dropped_top_row_gives_its_room_to_the_content() {
        val shown = homeUnits(HomeFrame(400f, 800f, true, edge = 12f))
        val dropped = homeUnits(HomeFrame(400f, 800f, true, edge = 12f, topRow = false))
        assertEquals(12f + MENU_TAB_ROW_HEIGHT.value, homeUntitledTop(shown))
        assertEquals(HOME_EMPTY_ROW_EDGE, homeUntitledTop(dropped))
        assertEquals(MENU_TAB_ROW_HEIGHT.value, homeTopRowRoom(shown))
        assertEquals(0f, homeTopRowRoom(dropped))
        assertEquals(12f, homeDetailsTop(shown))
        assertEquals(HOME_EMPTY_ROW_EDGE, homeDetailsTop(dropped))
        assertEquals(0f, homeGridClipTop(dropped))
        assertEquals(-MENU_TAB_ROW_HEIGHT.value, homeGridClipTop(shown))
        assertTrue(homeGridTop(dropped) + homeTopRowRoom(dropped) < homeGridTop(shown) + homeTopRowRoom(shown))   // the grid starts higher on the page
    }

    // A lower bottom row: the pinned squares shrink so their selection ring stays inside it.
    @Test fun a_lower_rows_squares_keep_their_ring_inside() {
        val framed = homeUnits(HomeFrame(400f, 800f, true, edge = 5f, row = MENU_FRAMED_ROW_HEIGHT.value))
        assertEquals(24f, homeBarSquare(framed))
        assertTrue(homeBarSquare(framed) / 2 + HOME_RING_OUT < framed.row / 2)
    }

    // With a controller or the pad skin the rows are lower: the body starts that much higher and the bottom row takes less.
    @Test fun lower_rows_give_the_content_their_room() {
        val touch = homeUnits(HomeFrame(400f, 800f, true, edge = 5f))
        val framed = homeUnits(HomeFrame(400f, 800f, true, edge = 5f, row = MENU_FRAMED_ROW_HEIGHT.value))
        assertEquals(5f + MENU_FRAMED_ROW_HEIGHT.value, homeUntitledTop(framed))
        assertEquals(MENU_FRAMED_ROW_HEIGHT.value, homeTopRowRoom(framed))
        assertEquals(homeDetailsTop(touch), homeDetailsTop(framed))   // still right under the row
        assertTrue(homeGridTop(framed) + homeTopRowRoom(framed) < homeGridTop(touch) + homeTopRowRoom(touch))
    }

    // The top fade's ground starts on the top row's foot; with the row dropped, at the body's top, so nothing shows
    // unfaded between the screen's edge and the fade.
    @Test fun a_dropped_top_row_starts_the_top_fade_at_the_top() {
        val shown = homeUnits(HomeFrame(400f, 800f, true, edge = 12f))
        val dropped = homeUnits(HomeFrame(400f, 800f, true, edge = 12f, topRow = false))
        assertEquals(homeDetailsTop(shown), homeTopFadeTop(shown))
        assertEquals(0f, homeTopFadeTop(dropped))
    }
}
