package com.nxredux.mobile.ui

import com.nxredux.mobile.library.GameEntry
import com.nxredux.mobile.runner.ContentRef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PanelBannerTest {
    private val all = DetailsArt(screenshot = "shot", box3d = "3d", box2d = "2d", wheel = "wheel")

    @Test
    fun theOverlayIsTheFirstOfTheBoxesThenTheWheel() {
        assertEquals(DetailsBanner("shot", BannerOverlay.Box("3d")), detailsBanner(all))
        assertEquals(DetailsBanner("shot", BannerOverlay.Box("2d")), detailsBanner(all.copy(box3d = null)))
        assertEquals(DetailsBanner("shot", BannerOverlay.Wheel("wheel")), detailsBanner(all.copy(box3d = null, box2d = null)))
        assertEquals(DetailsBanner("shot", BannerOverlay.None), detailsBanner(DetailsArt("shot", null, null, null)))
    }

    // The game's stored refs, each to its own field; the mix is left out.
    @Test
    fun aGamesArtMapsEachRefToItsField() {
        val bare = GameEntry(ContentRef("r/a.gba"), "a.gba", "A", folder = ContentRef("r"), sourceId = "home", relativeDir = "Roms/GBA")
        val art = bare.copy(
            screenshotRef = ContentRef("s.png"), boxartRef = ContentRef("3d.png"), box2dRef = ContentRef("2d.png"),
            wheelRef = ContentRef("w.png"), mixRef = ContentRef("m.png"),
        )
        assertEquals(DetailsArt(screenshot = "s.png", box3d = "3d.png", box2d = "2d.png", wheel = "w.png"), detailsArt(art))
        assertEquals(DetailsArt(null, null, null, null), detailsArt(bare))
    }

    // Without a real screenshot the banner shows the landscape art; a real screenshot always wins over it, and an old
    // SteamGridDB hero saved as the screenshot still shows when there is no landscape art.
    @Test
    fun landscapeArtIsTheBannerWithoutARealScreenshot() {
        val bare = GameEntry(ContentRef("r/a.gba"), "a.gba", "A", folder = ContentRef("r"), sourceId = "home", relativeDir = "Roms/GBA")
        assertEquals("l.png", detailsArt(bare.copy(landscapeRef = ContentRef("l.png"))).screenshot)
        assertEquals("s.png", detailsArt(bare.copy(screenshotRef = ContentRef("s.png"), landscapeRef = ContentRef("l.png"))).screenshot)
        assertEquals("l.png", detailsArt(bare.copy(screenshotRef = ContentRef("h.png"), heroShot = true, landscapeRef = ContentRef("l.png"))).screenshot)
        assertEquals("h.png", detailsArt(bare.copy(screenshotRef = ContentRef("h.png"), heroShot = true)).screenshot)
    }

    @Test
    fun noScreenshotMeansNoBannerWhateverElseIsStored() {
        assertNull(detailsBanner(all.copy(screenshot = null)))
        assertNull(detailsBanner(null))
    }

    @Test
    fun aPictureThatFailedCountsAsNotStored() {
        assertEquals(DetailsBanner("shot", BannerOverlay.Box("2d")), detailsBanner(all, failed = setOf("3d")))
        assertEquals(DetailsBanner("shot", BannerOverlay.Wheel("wheel")), detailsBanner(all, failed = setOf("3d", "2d")))
        assertEquals(DetailsBanner("shot", BannerOverlay.None), detailsBanner(all, failed = setOf("3d", "2d", "wheel")))
        assertNull(detailsBanner(all, failed = setOf("shot")))
    }

    @Test
    fun theBannerIs354By150() {
        assertEquals(150f, bannerHeight(354f), 0.001f)
        assertEquals(100f, bannerHeight(236f), 0.001f)
    }

    @Test
    fun aBoxIs72PercentOfTheBannerTallAtItsOwnAspect() {
        // 300 x 127.1: the box is 91.5 tall; a 3:4 box is 68.6 wide, under the 90 cap.
        val (w, h) = bannerBoxSize(300f, 127.1f, 300f, 400f)
        assertEquals(127.1f * 0.72f, h, 0.001f)
        assertEquals(h * 0.75f, w, 0.001f)
    }

    @Test
    fun aWideBoxStopsAt30PercentOfTheBannerAndShrinks() {
        // A 2:1 box at full height would be 183 wide: held to 90, so 45 tall.
        val (w, h) = bannerBoxSize(300f, 127.1f, 400f, 200f)
        assertEquals(90f, w, 0.001f)
        assertEquals(45f, h, 0.001f)
    }

    @Test
    fun aTallBoxKeepsTheFullHeight() {
        val (w, h) = bannerBoxSize(300f, 127.1f, 100f, 1000f)
        assertEquals(127.1f * 0.72f, h, 0.001f)
        assertEquals(h / 10f, w, 0.001f)
    }

    @Test
    fun aWheelFitsWithin42By35PercentOfTheBanner() {
        // The room is 126 x 35: a 4:1 wheel is width-bound, a 1:1 one height-bound.
        val (ww, wh) = bannerWheelSize(300f, 100f, 400f, 100f)
        assertEquals(126f, ww, 0.001f)
        assertEquals(31.5f, wh, 0.001f)
        val (sw, sh) = bannerWheelSize(300f, 100f, 50f, 50f)
        assertEquals(35f, sw, 0.001f)
        assertEquals(35f, sh, 0.001f)
    }

    // The box or wheel is decoded no larger than the room it is fitted in, so a large picture is never decoded whole.
    @Test
    fun theOverlayIsRequestedAtItsRoom() {
        val (bw, bh) = bannerOverlayRoom(BannerOverlay.Box("b"), 300f, 127.1f)!!
        assertEquals(90f, bw, 0.001f)
        assertEquals(127.1f * 0.72f, bh, 0.001f)
        val (ww, wh) = bannerOverlayRoom(BannerOverlay.Wheel("w"), 300f, 100f)!!
        assertEquals(126f, ww, 0.001f)
        assertEquals(35f, wh, 0.001f)
        assertNull(bannerOverlayRoom(BannerOverlay.None, 300f, 100f))
    }

    // A picture decoded to fit its room keeps its aspect, so the box and the wheel come out the size the full one gives.
    @Test
    fun aPictureDecodedToItsRoomKeepsItsSize() {
        val (rw, rh) = bannerOverlayRoom(BannerOverlay.Box("b"), 300f, 127.1f)!!
        assertEquals(90f, rw, 0.01f); assertEquals(91.51f, rh, 0.01f)   // 30% of the width, 72% of the height
        val tall = bannerBoxSize(300f, 127.1f, 3000f, 4000f)
        assertEquals(68.63f, tall.first, 0.01f); assertEquals(91.51f, tall.second, 0.01f)   // a 3:4 box: the room's height
        for ((iw, ih) in listOf(3000f to 4000f, 4000f to 2000f, 100f to 1000f)) {
            val s = minOf(rw / iw, rh / ih)
            val full = bannerBoxSize(300f, 127.1f, iw, ih)
            val decoded = bannerBoxSize(300f, 127.1f, iw * s, ih * s)
            assertEquals(full.first, decoded.first, 0.01f)
            assertEquals(full.second, decoded.second, 0.01f)
        }
    }

    @Test
    fun aBoxHangs30UnderTheBannerWithTheFactsBesideIt() {
        val p = detailsPlacement(bannerH = 100f, box = 50f to 72f, factsH = 20f, synopsisH = 200f)
        assertEquals(12f, p.boxX, 0.001f)
        assertEquals(100f + 30f - 72f, p.boxY, 0.001f)
        assertEquals(12f + 50f + 12f, p.factsX, 0.001f)
        assertEquals(108f, p.factsY, 0.001f)
        assertEquals(130f + 14f, p.synopsisY, 0.001f)   // under the box: it ends lower than the facts
        assertEquals(144f + 200f, p.bottom, 0.001f)
    }

    @Test
    fun factsThatWrapLowerThanTheBoxPushTheSynopsis() {
        val p = detailsPlacement(bannerH = 100f, box = 50f to 72f, factsH = 40f, synopsisH = 10f)
        assertEquals(108f + 40f + 14f, p.synopsisY, 0.001f)
    }

    @Test
    fun aBoxWithoutFactsHasTheSynopsisUnderTheBox() {
        val p = detailsPlacement(bannerH = 100f, box = 50f to 72f, factsH = null, synopsisH = 10f)
        assertEquals(144f, p.synopsisY, 0.001f)
    }

    @Test
    fun aBoxWithoutSynopsisEndsAtItsLowerPiece() {
        assertEquals(130f, detailsPlacement(100f, 50f to 72f, factsH = 10f, synopsisH = null).bottom, 0.001f)
        assertEquals(148f, detailsPlacement(100f, 50f to 72f, factsH = 40f, synopsisH = null).bottom, 0.001f)
    }

    @Test
    fun withoutABoxTheFactsRunFullWidthUnderTheBanner() {
        // The wheel sits inside the banner and the screenshot alone has nothing under it: both place the text so.
        val p = detailsPlacement(bannerH = 100f, box = null, factsH = 20f, synopsisH = 50f)
        assertEquals(0f, p.factsX, 0.001f)
        assertEquals(112f, p.factsY, 0.001f)
        assertEquals(112f + 20f + 14f, p.synopsisY, 0.001f)
        assertEquals(146f + 50f, p.bottom, 0.001f)
    }

    @Test
    fun withoutABoxOrFactsTheSynopsisIs12UnderTheBanner() {
        val p = detailsPlacement(bannerH = 100f, box = null, factsH = null, synopsisH = 50f)
        assertEquals(112f, p.synopsisY, 0.001f)
        assertEquals(100f, detailsPlacement(100f, null, null, null).bottom, 0.001f)
    }
}
