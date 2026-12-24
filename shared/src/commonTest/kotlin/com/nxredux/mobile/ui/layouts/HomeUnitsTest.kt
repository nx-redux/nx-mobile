package com.nxredux.mobile.ui.layouts

import com.nxredux.mobile.ui.components.HOME_RING_OUT
import com.nxredux.mobile.ui.components.MENU_FRAMED_ROW_HEIGHT
import com.nxredux.mobile.ui.components.MENU_TAB_ROW_HEIGHT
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
    @Test fun dockFitTablet() {
        val u = homeUnits(frame(1316f, 779f, 38f))
        assertEquals(9, homeDockFit(u, chips = true)); assertEquals(18, homeDockFit(u, chips = false))
    }
    @Test fun dockFitKeepsOnePlace() {
        val u = homeUnits(frame(640f, 1100f, 62f))
        assertEquals(1, homeDockFit(u, chips = true))
    }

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
        assertTrue(homeGridTop(dropped) + homeTopRowRoom(dropped) < homeGridTop(shown) + homeTopRowRoom(shown))
    }

    @Test fun a_lower_rows_squares_keep_their_ring_inside() {
        val framed = homeUnits(HomeFrame(400f, 800f, true, edge = 5f, row = MENU_FRAMED_ROW_HEIGHT.value))
        assertEquals(24f, homeBarSquare(framed))
        assertTrue(homeBarSquare(framed) / 2 + HOME_RING_OUT < framed.row / 2)
    }

    @Test fun lower_rows_give_the_content_their_room() {
        val touch = homeUnits(HomeFrame(400f, 800f, true, edge = 5f))
        val framed = homeUnits(HomeFrame(400f, 800f, true, edge = 5f, row = MENU_FRAMED_ROW_HEIGHT.value))
        assertEquals(5f + MENU_FRAMED_ROW_HEIGHT.value, homeUntitledTop(framed))
        assertEquals(MENU_FRAMED_ROW_HEIGHT.value, homeTopRowRoom(framed))
        assertEquals(homeDetailsTop(touch), homeDetailsTop(framed))
        assertTrue(homeGridTop(framed) + homeTopRowRoom(framed) < homeGridTop(touch) + homeTopRowRoom(touch))
    }

    @Test fun a_dropped_top_row_starts_the_top_fade_at_the_top() {
        val shown = homeUnits(HomeFrame(400f, 800f, true, edge = 12f))
        val dropped = homeUnits(HomeFrame(400f, 800f, true, edge = 12f, topRow = false))
        assertEquals(homeDetailsTop(shown), homeTopFadeTop(shown))
        assertEquals(0f, homeTopFadeTop(dropped))
    }

    // The name line's band: 24 for the name alone; a two-line block adds its facts line's room, 20 for a 13 sp line or
    // on a small screen 16 for a 12 sp line, and the grid starts that much lower.
    @Test fun a_two_line_block_adds_its_facts_lines_row() {
        val phone = HomeFrame(400f, 800f, true, edge = 12f)
        val oneLine = homeUnits(phone)
        val twoLines = homeUnits(phone.copy(twoLineName = true))
        val small = homeUnits(phone.copy(twoLineName = true, smallFacts = true))
        assertEquals(24f, homeDetailsHeight(oneLine))
        assertEquals(44f, homeDetailsHeight(twoLines))
        assertEquals(40f, homeDetailsHeight(small))
        assertEquals(20f, homeGridTop(twoLines) - homeGridTop(oneLine))
        assertEquals(16f, homeGridTop(small) - homeGridTop(oneLine))
    }

    // The room for the text itself: a 16 sp name row's 21.7 and a facts line's 17.2, or 15.9 on a small screen, at any
    // font size; a smaller font than the default moves nothing.
    @Test fun a_two_line_block_holds_both_lines_at_every_font_size() {
        for (small in listOf(false, true)) {
            val lines = 21.7f + if (small) 15.9f else 17.2f
            val frame = HomeFrame(427f, 320f, false, twoLineName = true, smallFacts = small)
            for (scale in listOf(0.85f, 1f, 1.15f, 1.3f)) {
                val u = homeUnits(frame.copy(fontScale = scale))
                assertTrue(homeDetailsHeight(u) - homeNamePad(u) >= lines * scale, "small $small, font $scale")
            }
            assertEquals(homeUnits(frame), homeUnits(frame.copy(fontScale = 0.85f)).copy(fontScale = 1f))
            assertEquals(homeDetailsHeight(homeUnits(frame)), homeDetailsHeight(homeUnits(frame.copy(fontScale = 0.85f))))
        }
    }

    // The small step is the block's alone: a one-line name line on a small screen is the 24 of any screen.
    @Test fun a_small_screens_one_line_name_line_is_no_shorter() {
        val small = homeUnits(HomeFrame(427f, 320f, false, smallFacts = true))
        assertEquals(24f, homeDetailsHeight(small))
    }

    @Test fun landscape_games_keep_the_blocks_band() {
        val small = homeUnits(HomeFrame(427f, 320f, false, landscape = true, twoLineName = true, smallFacts = true))
        assertTrue(small.landscape)
        assertEquals(40f, homeDetailsHeight(small))
    }
}

class PinnedSheetColsTest {
    @Test fun phoneTakesFive() = assertEquals(5, pinnedSheetCols(844f))
    @Test fun novaTakesFour() = assertEquals(4, pinnedSheetCols(640f))
    @Test fun narrowTakesOne() = assertEquals(1, pinnedSheetCols(100f))
}
