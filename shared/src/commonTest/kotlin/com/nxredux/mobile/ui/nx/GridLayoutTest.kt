package com.nxredux.mobile.ui.nx

import com.nxredux.mobile.ui.TOOL_APPS_MIN_TILE
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GridLayoutTest {
    // Still, row-major: 0 1 2 / 3 4 (columns 3, count 5)
    @Test fun stillGridStepsWithinARowAndWrapsRows() {
        assertEquals(1, gridStep(0, 5, 3, NxButton.RIGHT))
        assertNull(gridStep(2, 5, 3, NxButton.RIGHT))         // a row's last column: the caller switches tab
        assertNull(gridStep(3, 5, 3, NxButton.LEFT))          // a row's first column likewise
        assertEquals(3, gridStep(2, 5, 3, NxButton.RIGHT, rowEnds = false))   // the app drawer: on along the row order
        assertNull(gridStep(0, 5, 3, NxButton.LEFT))          // past the first: the caller switches tab
        assertNull(gridStep(4, 5, 3, NxButton.RIGHT))         // past the last
        assertEquals(3, gridStep(0, 5, 3, NxButton.DOWN))
        assertEquals(4, gridStep(2, 5, 3, NxButton.DOWN))     // below is empty: the last tile of the lower row
        assertEquals(1, gridStep(4, 5, 3, NxButton.UP))
        assertEquals(3, gridStep(0, 5, 3, NxButton.UP))       // wraps: top row -> bottom row, same column
        assertEquals(0, gridStep(3, 5, 3, NxButton.DOWN))     // wraps: bottom row -> top row
        assertEquals(4, gridStep(2, 5, 3, NxButton.UP))       // wraps onto an empty spot: the last tile
    }

    @Test fun oneOrTwoItems() {
        assertEquals(0, gridStep(0, 1, 3, NxButton.UP))
        assertEquals(0, gridStep(0, 1, 3, NxButton.DOWN))
        assertNull(gridStep(0, 1, 3, NxButton.LEFT))
        assertNull(gridStep(0, 1, 3, NxButton.RIGHT))
        assertEquals(1, gridStep(0, 2, 3, NxButton.RIGHT))
        assertEquals(1, gridStep(1, 2, 3, NxButton.DOWN))     // one row: stays
        assertEquals(0, gridStep(0, 0, 3, NxButton.DOWN))     // empty: stays
    }

    // The logo as drawn (Fit in its box): its own aspect (height over width) capped at the box; no logo, half the box.
    @Test fun logoDrawnHeightAndTheLineUnderIt() {
        assertEquals(99f, logoDrawnHeight(330f, 130f, 0.3f), 1e-3f)
        assertEquals(130f, logoDrawnHeight(330f, 130f, 1f), 1e-3f)     // capped at the box
        assertEquals(65f, logoDrawnHeight(330f, 130f, null), 1e-3f)    // no logo: the mockup's fallback
        assertEquals(100f + 114.5f + 8f, underLogoTop(100f, 130f, 99f, 8f), 1e-3f)
    }
}

/** The Tools grid's columns: as many rows as fit, the fewest columns that hold every tool, never under a square. */
class ToolsColumnsTest {
    @Test fun sevenToolsOnSixByThreeAreThreeThreeOne() = assertEquals(3, toolsColumns(7, maxColumns = 6, rowsFit = 3))

    @Test fun fewToolsStayInARowOrASquare() {
        assertEquals(2, toolsColumns(2, 6, 3))   // one row of two, not a column
        assertEquals(2, toolsColumns(4, 6, 3))   // 2 x 2
        assertEquals(3, toolsColumns(5, 6, 3))   // 3, 2
        assertEquals(1, toolsColumns(1, 6, 3))
    }

    @Test fun fullerGridsFillTheRows() {
        assertEquals(4, toolsColumns(10, 6, 3))   // 4, 4, 2
        assertEquals(4, toolsColumns(12, 6, 3))   // 4 x 3
        assertEquals(6, toolsColumns(18, 6, 3))   // 6 x 3
    }

    @Test fun moreThanFitKeepsEveryColumnAndScrolls() {
        assertEquals(6, toolsColumns(20, 6, 3))
        assertEquals(2, toolsColumns(9, 2, 1))    // a narrow screen: what fits
    }

    // Tools: one tile size on every screen; only the columns and the rows in view change.
    @Test fun toolsTilesAreOneSizeOnEveryScreen() {
        val small = gridFixedTools(369f, 200f, 20f, 20f)   // the unfolded Fold's bottom glass, upright
        val big = gridFixedTools(933f, 600f, 30f, 30f)     // the unfolded Fold without a skin
        assertEquals(3, small.columns)
        assertTrue(big.columns > small.columns)
        assertTrue(small.tileW in TOOL_APPS_MIN_TILE..(TOOL_APPS_MIN_TILE * 2), "${small.tileW}")
        assertEquals(small.tileW, small.tileH)   // square: the icon alone, its name in the title
        assertTrue(small.rows >= 1)
    }
}
