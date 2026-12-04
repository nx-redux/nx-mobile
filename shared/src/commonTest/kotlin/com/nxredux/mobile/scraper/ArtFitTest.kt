package com.nxredux.mobile.scraper

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Per-slot caps, never upscaled, PNG where alpha or lossless pixels matter, JPEG otherwise. */
class ArtFitTest {
    private val shot = ArtCaps.of(ArtSlot.SCREENSHOT)
    private val hero = ArtCaps.of(ArtSlot.HERO)
    private val grid = ArtCaps.of(ArtSlot.GRID)
    private val box3d = ArtCaps.of(ArtSlot.BOX_3D)
    private val box2d = ArtCaps.of(ArtSlot.BOX_2D)

    @Test fun capsPerSlot() {
        assertEquals(ArtCap(768, 768, ArtEncoding.PNG), box3d)
        assertEquals(ArtCap(480, 576, ArtEncoding.PNG), box2d)   // NX Redux's 2D box and wheel: full-colour PNG within 480x576
        assertEquals(ArtCap(480, 576, ArtEncoding.PNG), ArtCaps.of(ArtSlot.WHEEL))
        assertEquals(ArtCap(384, 288, ArtEncoding.PNG), ArtCaps.of(ArtSlot.MIX))
        assertEquals(ArtCap(1280, 960), shot)
        assertEquals(ArtCap(512, 768, ArtEncoding.JPEG, 85), grid)
        assertEquals(ArtCap(1440, 480, ArtEncoding.JPEG, 85), hero)
    }

    @Test fun neverUpscales() {
        assertEquals(256 to 224, ArtFit.size(256, 224, shot))
        assertEquals(1280 to 960, ArtFit.size(1280, 960, shot))
        assertEquals(1 to 1, ArtFit.size(1, 1, hero))
    }

    @Test fun fitsHeroCap() {
        assertEquals(1440 to 465, ArtFit.size(3840, 1240, hero))
        assertEquals(1440 to 465, ArtFit.size(1920, 620, hero))   // SteamGridDB's own hero size is past the cap
    }

    @Test fun fitsGridCap() {
        assertEquals(494 to 768, ArtFit.size(920, 1430, grid))
        assertEquals(512 to 768, ArtFit.size(600, 900, grid))     // SteamGridDB's own grid size is past the cap
    }

    @Test fun box3dFitsWithinItsCap() {
        assertEquals(576 to 768, ArtFit.size(1200, 1600, box3d))
        assertEquals(768 to 768, ArtFit.size(900, 900, box3d))
        assertEquals(600 to 700, ArtFit.size(600, 700, box3d))   // never grown
    }

    @Test fun screenshotKeepsA1280By960ScreenWhole() {
        assertEquals(1280 to 960, ArtFit.size(1280, 960, shot))
        assertEquals(1280 to 720, ArtFit.size(1920, 1080, shot))
        assertEquals(1280 to 720, ArtFit.size(1280, 720, shot))
    }

    @Test fun fitKeepsAspectAndAtLeastOnePixel() {
        assertEquals(768 to 384, ArtFit.size(2000, 1000, box3d))
        assertEquals(384 to 768, ArtFit.size(1000, 2000, box3d))
        assertEquals(1440 to 1, ArtFit.size(100_000, 10, hero))
        assertEquals(1 to 480, ArtFit.size(10, 100_000, hero))
    }

    @Test fun box3dAlwaysPng() {
        assertEquals(ArtEncoding.PNG, ArtFit.encoding(ImageType.JPEG, hasAlpha = false, box3d))
        assertEquals(ArtEncoding.PNG, ArtFit.encoding(ImageType.PNG, hasAlpha = true, box3d))
    }

    @Test fun box2dAndWheelAlwaysPngAndShrinkOnly() {
        assertEquals(ArtEncoding.PNG, ArtFit.encoding(ImageType.JPEG, hasAlpha = false, box2d))
        assertEquals(ArtEncoding.PNG, ArtFit.encoding(ImageType.JPEG, hasAlpha = false, ArtCaps.of(ArtSlot.WHEEL)))
        assertEquals(480 to 360, ArtFit.size(1600, 1200, box2d))
        assertEquals(400 to 576, ArtFit.size(1000, 1440, box2d))
        assertEquals(200 to 100, ArtFit.size(200, 100, ArtCaps.of(ArtSlot.WHEEL)))   // never grown
    }

    @Test fun jpegSourceStaysJpeg() {
        assertEquals(ArtEncoding.JPEG, ArtFit.encoding(ImageType.JPEG, hasAlpha = false, shot))
    }

    @Test fun pngWithAlphaStaysPng() {
        assertEquals(ArtEncoding.PNG, ArtFit.encoding(ImageType.PNG, hasAlpha = false, shot))   // pixel art stays lossless
        assertEquals(ArtEncoding.PNG, ArtFit.encoding(ImageType.WEBP, hasAlpha = false, shot))
    }

    @Test fun heroForcedJpeg() {
        assertEquals(ArtEncoding.JPEG, ArtFit.encoding(ImageType.PNG, hasAlpha = true, hero))
        assertEquals(ArtEncoding.JPEG, ArtFit.encoding(ImageType.PNG, hasAlpha = false, grid))
    }

    @Test fun passThroughOnlyWhenWithinCapAndSameEncoding() {
        assertTrue(ArtFit.passThrough(ImageType.PNG, 256, 224, hasAlpha = false, shot))
        assertTrue(ArtFit.passThrough(ImageType.JPEG, 1440, 465, hasAlpha = false, hero))
        assertTrue(ArtFit.passThrough(ImageType.PNG, 768, 768, hasAlpha = true, box3d))
        assertTrue(ArtFit.passThrough(ImageType.JPEG, 512, 768, hasAlpha = false, grid))
        assertTrue(ArtFit.passThrough(ImageType.PNG, 1280, 720, hasAlpha = false, shot))
        assertFalse(ArtFit.passThrough(ImageType.JPEG, 1920, 620, hasAlpha = false, hero))   // past the cap: scaled down
        assertFalse(ArtFit.passThrough(ImageType.PNG, 900, 900, hasAlpha = true, box3d))
        assertFalse(ArtFit.passThrough(ImageType.JPEG, 600, 900, hasAlpha = false, grid))
        assertFalse(ArtFit.passThrough(ImageType.PNG, 3840, 1240, hasAlpha = false, shot))   // too large
        assertFalse(ArtFit.passThrough(ImageType.PNG, 1920, 620, hasAlpha = false, hero))    // needs JPEG
        assertFalse(ArtFit.passThrough(ImageType.JPEG, 600, 600, hasAlpha = false, box3d))   // needs PNG
        assertFalse(ArtFit.passThrough(ImageType.WEBP, 100, 100, hasAlpha = false, shot))    // re-encoded as PNG
        assertFalse(ArtFit.passThrough(ImageType.UNKNOWN, 100, 100, hasAlpha = false, shot))
    }

    @Test fun imageTypeFromMagicBytes() {
        fun b(vararg x: Int) = ByteArray(x.size) { x[it].toByte() }
        assertEquals(ImageType.PNG, imageTypeOf(b(0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)))
        assertEquals(ImageType.JPEG, imageTypeOf(b(0xFF, 0xD8, 0xFF, 0xE0, 0, 0x10)))
        assertEquals(ImageType.WEBP, imageTypeOf("RIFF\u0000\u0000\u0000\u0000WEBPVP8 ".encodeToByteArray()))
        assertEquals(ImageType.GIF, imageTypeOf("GIF89a".encodeToByteArray()))
        assertEquals(ImageType.UNKNOWN, imageTypeOf("RIFF\u0000\u0000\u0000\u0000WAVE".encodeToByteArray()))
        assertEquals(ImageType.UNKNOWN, imageTypeOf("<html>".encodeToByteArray()))
        assertEquals(ImageType.UNKNOWN, imageTypeOf(b(0x89, 0x50)))
        assertEquals(ImageType.UNKNOWN, imageTypeOf(ByteArray(0)))
    }

    @Test fun steamGridDbKindsAreLossyWebpWithinTheirCaps() {
        assertEquals(ArtCap(512, 512, ArtEncoding.WEBP, 80), ArtCaps.of(ArtSlot.SQUARE))
        assertEquals(ArtCap(400, 600, ArtEncoding.WEBP, 80), ArtCaps.of(ArtSlot.PORTRAIT))
        assertEquals(ArtCap(920, 430, ArtEncoding.WEBP, 80), ArtCaps.of(ArtSlot.LANDSCAPE))
        assertEquals("webp", ArtEncoding.WEBP.ext)
        assertEquals(460 to 215, ArtFit.size(460, 215, ArtCaps.of(ArtSlot.LANDSCAPE)))   // never grown
        assertEquals(920 to 430, ArtFit.size(1840, 860, ArtCaps.of(ArtSlot.LANDSCAPE)))
        assertEquals(400 to 600, ArtFit.size(600, 900, ArtCaps.of(ArtSlot.PORTRAIT)))
        assertEquals(512 to 512, ArtFit.size(1024, 1024, ArtCaps.of(ArtSlot.SQUARE)))
        for (slot in listOf(ArtSlot.SQUARE, ArtSlot.PORTRAIT, ArtSlot.LANDSCAPE)) {
            assertEquals(ArtEncoding.WEBP, ArtFit.encoding(ImageType.PNG, hasAlpha = true, ArtCaps.of(slot)))   // WebP keeps alpha
            assertEquals(ArtEncoding.WEBP, ArtFit.encoding(ImageType.JPEG, hasAlpha = false, ArtCaps.of(slot)))
        }
    }

    @Test fun onlyAWebpSourceWithinTheCapPassesThroughAsWebp() {
        val square = ArtCaps.of(ArtSlot.SQUARE)
        assertTrue(ArtFit.passThrough(ImageType.WEBP, 512, 512, hasAlpha = true, square))
        assertFalse(ArtFit.passThrough(ImageType.WEBP, 1024, 1024, hasAlpha = true, square))
        assertFalse(ArtFit.passThrough(ImageType.PNG, 256, 256, hasAlpha = true, square))
        assertFalse(ArtFit.passThrough(ImageType.JPEG, 256, 256, hasAlpha = false, square))
    }

    @Test fun otherKindsKeepTheirEncodings() {
        assertEquals(null, ArtCaps.of(ArtSlot.SCREENSHOT).force)
        assertEquals(ArtEncoding.PNG, ArtCaps.of(ArtSlot.BOX_3D).force)
        assertEquals(ArtEncoding.PNG, ArtCaps.of(ArtSlot.BOX_2D).force)
        assertEquals(ArtEncoding.PNG, ArtCaps.of(ArtSlot.WHEEL).force)
        assertEquals(ArtEncoding.PNG, ArtCaps.of(ArtSlot.MIX).force)
        assertEquals(ArtEncoding.JPEG, ArtCaps.of(ArtSlot.GRID).force)
        assertEquals(ArtEncoding.JPEG, ArtCaps.of(ArtSlot.HERO).force)
    }
}
