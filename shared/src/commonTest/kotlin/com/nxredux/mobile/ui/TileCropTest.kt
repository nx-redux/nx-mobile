package com.nxredux.mobile.ui

import kotlin.test.Test
import kotlin.test.assertEquals

class TileCropTest {

    @Test fun aLargeScreenshotScalesToCoverTheTileAndKeepsItsCentre() {
        // 4:3 into 5:3: scaled to the tile's width, the rows above and below the tile's shape left out.
        assertEquals(TileCrop(360, 270, 0, 27, 360, 216), tileCrop(1280, 960, 360, 216, TileCropAnchor.CENTRE))
        assertEquals(TileCrop(360, 270, 0, 27, 360, 216), tileCrop(640, 480, 360, 216, TileCropAnchor.CENTRE))
    }

    @Test fun aSourceWiderThanTheTileKeepsItsMiddleColumns() {
        assertEquals(TileCrop(384, 216, 12, 0, 360, 216), tileCrop(1920, 1080, 360, 216, TileCropAnchor.CENTRE))
    }

    @Test fun aSmallSourceIsNeverEnlargedOnlyCutToTheTilesShape() {
        // 256 x 224 drawn up into 360 x 216: its own pixels, the tile's 5:3 of them.
        assertEquals(TileCrop(256, 224, 0, 35, 256, 154), tileCrop(256, 224, 360, 216, TileCropAnchor.CENTRE))
        // A wide phone tile shows a band of a 4:3 source.
        assertEquals(TileCrop(640, 480, 0, 143, 640, 193), tileCrop(640, 480, 993, 300, TileCropAnchor.CENTRE))
    }

    @Test fun aSourceOfTheTilesShapeIsKeptWhole() {
        assertEquals(TileCrop(360, 216, 0, 0, 360, 216), tileCrop(720, 432, 360, 216, TileCropAnchor.CENTRE))
        assertEquals(TileCrop(300, 180, 0, 0, 300, 180), tileCrop(300, 180, 360, 216, TileCropAnchor.CENTRE))
    }

    @Test fun aHeroIsScaledToTheTilesHeightAndKeepsItsRightEnd() {
        // 1920 x 620 at 216 px tall is 669 wide; the tile shows its right 360.
        assertEquals(TileCrop(669, 216, 309, 0, 360, 216), tileCrop(1920, 620, 360, 216, TileCropAnchor.END_HEIGHT))
    }

    @Test fun aHeroNarrowerThanTheTileIsKeptWholeAtTheTilesHeight() {
        // Drawn at the tile's height it leaves room at the left, as it always did; nothing is cut from it.
        assertEquals(TileCrop(929, 300, 0, 0, 929, 300), tileCrop(1920, 620, 993, 300, TileCropAnchor.END_HEIGHT))
    }

    @Test fun aSmallHeroIsNeverEnlarged() {
        assertEquals(TileCrop(400, 150, 111, 0, 289, 150), tileCrop(400, 150, 360, 187, TileCropAnchor.END_HEIGHT))
    }

    @Test fun unknownSizesKeepTheWholeSource() {
        assertEquals(TileCrop(640, 480, 0, 0, 640, 480), tileCrop(640, 480, 0, 216, TileCropAnchor.CENTRE))
    }
}
