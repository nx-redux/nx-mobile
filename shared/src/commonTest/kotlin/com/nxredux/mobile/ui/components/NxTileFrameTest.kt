package com.nxredux.mobile.ui.components

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.nxredux.mobile.ui.theme.NxColors
import kotlin.test.Test
import kotlin.test.assertEquals

/** The one tile frame's numbers and which mark a tile wears ([nxTileMark]). */
class NxTileFrameTest {
    @Test fun oneCornerForEveryTile() = assertEquals(8.dp, NX_TILE_RADIUS)

    @Test fun theHairlineIsOneDpOfTheInkAtFourteenPercent() {
        assertEquals(1.dp, NX_TILE_HAIRLINE)
        assertEquals(0.14f, NX_TILE_HAIRLINE_ALPHA)
    }

    @Test fun theRingIsThreeOfGroundThenTwoOfAccentAndItsReachIsTheirSum() {
        assertEquals(3f, NX_TILE_RING_GAP)
        assertEquals(2f, NX_TILE_RING_WIDTH)
        assertEquals(NX_TILE_RING_GAP + NX_TILE_RING_WIDTH, HOME_RING_OUT)
        assertEquals(5f, HOME_RING_OUT)
    }

    @Test fun aSelectedTileWearsTheRingAndDropsItsHairline() {
        assertEquals(NxTileMark.RING, nxTileMark(selected = true, ringing = true, bare = false))
        assertEquals(NxTileMark.RING, nxTileMark(selected = true, ringing = true, bare = true))
    }

    @Test fun anUnlitTileWearsTheHairlineUnlessBare() {
        assertEquals(NxTileMark.HAIRLINE, nxTileMark(selected = false, ringing = true, bare = false))
        assertEquals(NxTileMark.NONE, nxTileMark(selected = false, ringing = true, bare = true))
    }

    // Carousel Home: the centre card is the selection, so a selected card keeps its hairline and takes no ring.
    @Test fun whereTilesDoNotRingTheSelectedOneKeepsItsHairline() {
        assertEquals(NxTileMark.HAIRLINE, nxTileMark(selected = true, ringing = false, bare = false))
        assertEquals(NxTileMark.NONE, nxTileMark(selected = true, ringing = false, bare = true))
    }

    // A scroll clips and fades at its edge: the selected tile asks for its ring's and the fade's room above and below.
    @Test fun aSelectedTileAsksItsScrollForItsRingAndTheFade() {
        assertEquals(Rect(0f, -25f, 120f, 105f), nxTileKeepRect(120, 80, ringPx = 5f, fadePx = 20f))
    }

    @Test fun theGroundIsThePanelStepOffBlack() {
        val colors = NxColors()
        assertEquals(Color(0xFF121212), nxTileGroundColor(colors))
        assertEquals(colors.modalPanel, nxTileGroundColor(colors))
    }
}
