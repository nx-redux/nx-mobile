package com.nxredux.mobile.ui.nx

import com.nxredux.mobile.ui.InfoKind
import com.nxredux.mobile.ui.InfoLine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NxTileGridTest {

    @Test fun degenerateLayoutsNeitherDrawNorReport() {
        fun g(w: Float, h: Float, columns: Int = 3) = GridGeometry(w, h, 12f, 16f, columns)
        assertTrue(gridDrawable(900f, 300f, g(200f, 100f)))
        assertFalse(gridDrawable(0f, 300f, g(200f, 100f)))
        assertFalse(gridDrawable(900f, 0f, g(200f, 100f)))
        assertFalse(gridDrawable(900f, 300f, g(200f, GRID_TILE_MIN_DP - 1)))   // tiles under the minimum
        assertTrue(gridDrawable(900f, 300f, g(200f, GRID_TILE_MIN_DP)))
        assertFalse(gridDrawable(900f, 300f, g(0f, 100f)))
        assertFalse(gridDrawable(900f, 300f, g(200f, 100f, columns = 0)))
    }

    @Test fun infoTextJoinsTheSegmentsWithTheTrophyBeforeTheAchievements() {
        val text = infoAnnotatedString(listOf(InfoLine(InfoKind.ACHIEVEMENTS, "3 of 20"), InfoLine(InfoKind.TIME, "1m")))
        assertEquals("[trophy]3 of 20 · [clock]1m", text.text)
        val (trophy, clock) = text.getStringAnnotations(0, text.length)
        assertEquals(0, trophy.start)                 // the trophy leads the achievement segment
        assertEquals(TROPHY, trophy.item)
        assertEquals(CLOCK, clock.item)                // the clock leads the play time
        assertEquals("", infoAnnotatedString(emptyList()).text)
    }
}
