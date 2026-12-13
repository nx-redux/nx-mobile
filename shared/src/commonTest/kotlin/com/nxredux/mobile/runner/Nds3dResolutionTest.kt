package com.nxredux.mobile.runner

import com.nxredux.mobile.layout.ScreenClass
import com.nxredux.mobile.options.NdsLayoutChoice
import com.nxredux.mobile.options.NdsOptions
import com.nxredux.mobile.options.NdsScreen
import com.nxredux.mobile.options.NdsSettings
import com.nxredux.mobile.options.PxRect
import com.nxredux.mobile.options.resolutionRows
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class Nds3dResolutionTest {
    private fun region(width: Float, inset: Boolean = false) = NdsRegion(
        NdsScreen.TOP, NdsLayout.TOP_SRC, PxRect(0f, 0f, width, width * 0.75f), shaded = true, touch = false, inset = inset,
    )

    @Test
    fun currentScaleTakesTheBiggerScreen() {
        assertEquals(6, Nds3dResolution.currentScale(listOf(region(1536f), region(768f))))
    }

    @Test
    fun pipInsetIsIgnored() {
        assertEquals(6, Nds3dResolution.currentScale(listOf(region(1536f), region(512f, inset = true))))
        assertNull(Nds3dResolution.currentScale(listOf(region(512f, inset = true))))
    }

    @Test
    fun nonWholeRoundsUp() {
        assertEquals(2, Nds3dResolution.currentScale(listOf(region(499f))))
    }

    @Test
    fun swappedSingleScreenFollowsTheShownScreen() {
        val space = PxRect(0f, 0f, 2448f, 1848f)
        val top = NdsLayout.regions(space, NdsLayoutChoice.SINGLE, false, ScreenClass.NEAR_SQUARE_TABLET, NdsSettings(big = NdsScreen.TOP), 0f)
        val bottom = NdsLayout.regions(space, NdsLayoutChoice.SINGLE, false, ScreenClass.NEAR_SQUARE_TABLET, NdsSettings(big = NdsScreen.BOTTOM), 0f)
        assertEquals(9, Nds3dResolution.currentScale(top))
        assertEquals(Nds3dResolution.currentScale(top), Nds3dResolution.currentScale(bottom))
    }

    @Test
    fun displayMaxPerDisplay() {
        assertEquals(9, Nds3dResolution.displayMax(1848f, 2448f, ScreenClass.NEAR_SQUARE_TABLET))
        assertEquals(5, Nds3dResolution.displayMax(1080f, 2400f, ScreenClass.REGULAR_PHONE))
        assertEquals(5, Nds3dResolution.displayMax(1920f, 1080f, ScreenClass.REGULAR_PHONE))
        assertEquals(7, Nds3dResolution.displayMax(2560f, 1600f, ScreenClass.WIDE_TABLET))
    }

    @Test
    fun performanceCeilingRoundsUp() {
        assertEquals(2, Nds3dResolution.performanceCeiling(3))
        assertEquals(3, Nds3dResolution.performanceCeiling(5))
        assertEquals(4, Nds3dResolution.performanceCeiling(7))
        assertEquals(5, Nds3dResolution.performanceCeiling(9))
        assertEquals(1, Nds3dResolution.performanceCeiling(1))
    }

    @Test
    fun modes() {
        assertEquals(4, Nds3dResolution.value(Nds3dMode.AUTO, 4, 2, 6, 9))
        assertEquals(3, Nds3dResolution.value(Nds3dMode.AUTO, 4, 2, 3, 9))
        assertEquals(6, Nds3dResolution.value(Nds3dMode.QUALITY, 4, 2, 6, 9))
        assertEquals(8, Nds3dResolution.value(Nds3dMode.QUALITY, 4, 2, 9, 9))
        assertEquals(2, Nds3dResolution.value(Nds3dMode.PERFORMANCE, 4, 2, 6, 9))
    }

    @Test
    fun noRegionsUsesTheFallback() {
        assertEquals(4, Nds3dResolution.value(Nds3dMode.AUTO, 4, 2, null, 9))
        assertEquals(5, Nds3dResolution.value(Nds3dMode.QUALITY, 4, 2, null, 5))
    }

    @Test
    fun storedValuesAboveTheMaximumAreClamped() {
        assertEquals(2, Nds3dResolution.value(Nds3dMode.PERFORMANCE, 4, 4, 3, 3))
        assertEquals(5, Nds3dResolution.value(Nds3dMode.AUTO, 8, 2, 5, 5))
    }

    @Test
    fun parseFallsBackToAuto() {
        assertEquals(Nds3dMode.AUTO, Nds3dMode.parse(null))
        assertEquals(Nds3dMode.AUTO, Nds3dMode.parse("nonsense"))
        assertEquals(Nds3dMode.QUALITY, Nds3dMode.parse("quality"))
    }

    @Test
    fun onlyOnChange() {
        val s = Nds3dSender()
        assertEquals(4, s.offer(4, false, 0))
        assertNull(s.offer(4, false, 10))
        assertEquals(6, s.offer(6, false, 20))
    }

    @Test
    fun sizeChangesSettleOtherChangesDoNot() {
        val s = Nds3dSender()
        assertNull(s.offer(5, true, 0))
        assertNull(s.offer(6, true, 100))
        assertNull(s.tick(350))
        assertEquals(6, s.tick(401))
        assertNull(s.tick(500))
        assertEquals(3, s.offer(3, false, 600))
    }

    @Test
    fun aSettlingValueIsPendingUntilSentOrOvertaken() {
        val s = Nds3dSender()
        assertFalse(s.pending)
        s.offer(5, true, 0)
        assertTrue(s.pending)
        s.tick(400)
        assertFalse(s.pending)
        s.offer(6, true, 500)
        s.offer(7, false, 510)   // a rotation meanwhile goes at once and drops the held size
        assertFalse(s.pending)
    }

    @Test
    fun valueForReadsTheStoredRows() {
        val auto = mapOf(NdsOptions.MODE_3D to "auto", NdsOptions.MAX_SCALE_3D to "3")
        assertEquals(3, Nds3dResolution.valueFor(auto, current = 6, displayMax = 7))
        val perf = mapOf(NdsOptions.MODE_3D to "performance", NdsOptions.SCALE_3D to "1")
        assertEquals(1, Nds3dResolution.valueFor(perf, current = 6, displayMax = 7))
        assertEquals(6, Nds3dResolution.valueFor(mapOf(NdsOptions.MODE_3D to "quality"), current = 6, displayMax = 7))
    }

    @Test
    fun valueForUnsetRowsUsesTheRowDefaults() {
        assertEquals(Res3dConsole.DS.defaultCap, Nds3dResolution.valueFor(emptyMap(), current = 6, displayMax = 7))
        assertEquals(2, Nds3dResolution.valueFor(mapOf(NdsOptions.MODE_3D to "performance"), current = 6, displayMax = 7))
        assertEquals(Res3dConsole.DS.defaultCap, Nds3dResolution.valueFor(mapOf(NdsOptions.MAX_SCALE_3D to "junk"), current = 6, displayMax = 7))
    }

    @Test
    fun displayMaxOfAWindowNeedsItsSizeAndClass() {
        assertEquals(5, Nds3dResolution.displayMaxOf(1080 to 2400, ScreenClass.REGULAR_PHONE))
        assertNull(Nds3dResolution.displayMaxOf(null, ScreenClass.REGULAR_PHONE))
        assertNull(Nds3dResolution.displayMaxOf(1080 to 2400, null))
        assertNull(Nds3dResolution.displayMaxOf(0 to 2400, ScreenClass.REGULAR_PHONE))
    }

    @Test
    fun onlyAResizeInPlaceIsASizeChange() {
        val a = Nds3dArea(1080f, 2000f, ScreenClass.REGULAR_PHONE, 0, landscape = false, halfFolded = false, dual = DualMode.OFF)
        assertFalse(a.isSizeChangeFrom(null))                                  // the first layout
        assertFalse(a.isSizeChangeFrom(a))                                     // nothing changed (the hotkey, SWAP)
        assertTrue(a.copy(width = 900f).isSizeChangeFrom(a))                   // a DeX window dragged
        assertFalse(Nds3dArea(2000f, 1080f, ScreenClass.REGULAR_PHONE, 0, true, false, DualMode.OFF).isSizeChangeFrom(a))   // a rotation
        assertFalse(a.copy(height = 1000f, halfFolded = true).isSizeChangeFrom(a))            // half-folding
        assertFalse(a.copy(width = 1812f, screen = ScreenClass.NEAR_SQUARE_TABLET).isSizeChangeFrom(a))   // unfolding
        assertFalse(a.copy(width = 900f, displayId = 2).isSizeChangeFrom(a))                  // another display
        assertFalse(a.copy(width = 900f, dual = DualMode.SPLIT).isSizeChangeFrom(a))          // Dual screen on
    }

    @Test
    fun threeDsUsesItsOwnCoreRangeAndCeiling() {
        assertEquals(9, Nds3dResolution.value(Nds3dMode.QUALITY, 3, 2, 9, 9, Res3dConsole.N3DS))
        assertEquals(3, Nds3dResolution.value(Nds3dMode.AUTO, 3, 2, 6, 6, Res3dConsole.N3DS))
        assertEquals(3, Nds3dResolution.performanceCeiling(6, Res3dConsole.N3DS))
        assertEquals(10, Nds3dResolution.performanceCeiling(20, Res3dConsole.N3DS))
        assertEquals(8, Nds3dResolution.value(Nds3dMode.QUALITY, 4, 2, 9, 9))
    }

    @Test
    fun valueForReadsTheConsolesKeys() {
        val values = mapOf("nx_3ds_3d_resolution" to "performance", "nx_3ds_3d_scale" to "3", NdsOptions.MODE_3D to "quality")
        assertEquals(3, Nds3dResolution.valueFor(values, 4, 8, Res3dConsole.N3DS))
        assertEquals(4, Nds3dResolution.valueFor(values, 4, 8))
    }

    @Test
    fun forTagMapsConsoles() {
        assertEquals(Res3dConsole.N3DS, Res3dConsole.forTag("3DS"))
        assertEquals(Res3dConsole.DS, Res3dConsole.forTag("NDS"))
        assertEquals(Res3dConsole.N3DS, Res3dConsole.forTag(" 3ds "))
        assertEquals(Res3dConsole.DS, Res3dConsole.forTag("nds"))
        assertNull(Res3dConsole.forTag("GBA"))
        assertEquals(setOf("nx_3ds_3d_resolution", "nx_3ds_3d_max_scale", "nx_3ds_3d_scale"), Res3dConsole.N3DS.keys)
    }

    @Test
    fun consolesKnowTheirCore() {
        assertEquals("melondsds", Res3dConsole.DS.coreId)
        assertEquals("azahar", Res3dConsole.N3DS.coreId)
    }

    @Test
    fun displayMaxOfUsesTheConsolesMaths() {
        val fold = 1848 to 2448
        val screen = ScreenClass.NEAR_SQUARE_TABLET
        assertEquals(Nds3dResolution.displayMaxOf(fold, screen), Res3dConsole.DS.displayMaxOf(fold, screen))
        assertEquals(6, Res3dConsole.N3DS.displayMaxOf(fold, screen))
        assertNull(Res3dConsole.N3DS.displayMaxOf(null, screen))
        assertNull(Res3dConsole.DS.displayMaxOf(fold, null))
    }

    @Test fun ps2AutoCapsAtTwoByDefault() {
        assertEquals(2, Nds3dResolution.valueFor(emptyMap(), null, displayMax = 4, Res3dConsole.PS2))
    }

    @Test fun ps2QualityStopsAtFour() {
        assertEquals(4, Nds3dResolution.valueFor(mapOf("nx_ps2_3d_resolution" to "quality"), null, displayMax = 6, Res3dConsole.PS2))
    }

    @Test fun ps2PerformanceIsNative() {
        assertEquals(1, Nds3dResolution.valueFor(mapOf("nx_ps2_3d_resolution" to "performance", "nx_ps2_3d_scale" to "3"), null, displayMax = 4, Res3dConsole.PS2))
    }

    @Test fun ps2DisplayMaxFold() = assertEquals(3, Ps2Resolution.displayMax(2176, 1812))

    @Test fun ps2DisplayMaxPortraitMatchesLandscape() = assertEquals(Ps2Resolution.displayMax(2400, 1080), Ps2Resolution.displayMax(1080, 2400))

    @Test fun ps2DisplayMaxPhone() = assertEquals(1, Ps2Resolution.displayMax(1080, 720))

    @Test fun ps2CurrentScaleRoundsToTheNearestWhole() {
        assertEquals(1, Ps2Resolution.currentScale(300))
        assertEquals(2, Ps2Resolution.currentScale(1000))
        assertEquals(4, Ps2Resolution.currentScale(5000))
    }

    @Test fun ps2CoreValueHasX() {
        assertEquals("2x", Res3dConsole.PS2.coreValue(2))
        assertEquals("2", Res3dConsole.DS.coreValue(2))
        assertEquals(Res3dConsole.PS2, Res3dConsole.forTag("PS2"))
    }

    @Test fun ps2PictureOnASecond1080pDisplayReachesTwo() {
        assertEquals(2 to 2, Ps2Resolution.shownScales(mainHeightPx = null, secondHeightPx = 1080))
    }

    @Test fun ps2PictureOnMainOnlyHasNoSecondReach() {
        assertEquals(2 to 1, Ps2Resolution.shownScales(mainHeightPx = 960, secondHeightPx = null))
    }

    @Test fun ps2PictureOnBothTakesTheBiggerShown() {
        assertEquals(3 to 3, Ps2Resolution.shownScales(mainHeightPx = 720, secondHeightPx = 1440))
    }

    @Test fun autoDrawsAtOneUnderAShaderTheOtherModesKeepTheirPick() {
        // a preset is drawn from the native picture: drawing bigger only costs
        assertEquals(1, Nds3dResolution.value(Nds3dMode.AUTO, 4, 2, 3, 9, shaded = true))
        assertEquals(6, Nds3dResolution.value(Nds3dMode.QUALITY, 4, 2, 6, 9, shaded = true))
        assertEquals(2, Nds3dResolution.value(Nds3dMode.PERFORMANCE, 4, 2, 6, 9, shaded = true))
        assertEquals(1, Nds3dResolution.valueFor(emptyMap(), 3, 9, Res3dConsole.N3DS, shaded = true))
    }

    @Test fun wiiUDrawsTheWholePictureOnCemuAtItsNamedScales() {
        val cemu = Res3dConsole.CEMU
        assertEquals(cemu, Res3dConsole.forTag("WIIU"))
        assertEquals("cemu", cemu.coreId)
        assertEquals("cemu_internal_resolution", cemu.coreKey)
        assertEquals(listOf("native", "2x", "3x"), (1..3).map { cemu.coreValue(it) })
        assertTrue(cemu.wholePicture)
        // the Stacked frame is two 1280 x 720 screens: 1x needs 1280 x 1440 px, so a phone reaches 1x at most
        assertEquals(1, cemu.displayMaxOf(1080 to 2400, null))
        assertEquals(2, cemu.displayMaxOf(2560 to 2880, null))
        assertTrue("cemu_internal_resolution" in CoreRegistry.forTag("WIIU")!!.lockedOptions)
        assertEquals("native", CoreRegistry.forTag("WIIU")!!.defaultOptions["cemu_internal_resolution"])
    }

    @Test fun wiiUAutoDrawsAtNativeOnEveryDisplayAboveItSomeGamesBreak() {
        val cemu = Res3dConsole.CEMU
        // a phone, the Fold's inner screen, a 1080p second display, a 1440p one and a 4K TV
        for (window in listOf(1080 to 2400, 2176 to 1812, 1920 to 1080, 2560 to 1440, 2560 to 2880, 3840 to 2160)) {
            val max = cemu.displayMaxOf(window, null)!!
            assertEquals(1, Nds3dResolution.valueFor(emptyMap(), null, max, cemu), "launch at $window")
            assertEquals(1, Nds3dResolution.valueFor(emptyMap(), max, max, cemu), "shown at $window")
            assertEquals(1, Nds3dResolution.valueFor(mapOf(cemu.maxScaleKey to "3"), 3, 3, cemu), "a stored Max Scale at $window")
        }
        // the picked modes still go above it where the display reaches
        assertEquals(2, Nds3dResolution.valueFor(mapOf(cemu.modeKey to Nds3dMode.QUALITY.value), 2, 2, cemu))
        assertEquals(3, Nds3dResolution.valueFor(mapOf(cemu.modeKey to Nds3dMode.QUALITY.value), 3, 3, cemu))
        assertEquals(2, Nds3dResolution.valueFor(mapOf(cemu.modeKey to Nds3dMode.PERFORMANCE.value, cemu.scaleKey to "2"), 3, 3, cemu))
    }

    @Test fun autoOnTheOtherConsolesStillFollowsTheDisplay() {
        assertEquals(3, Nds3dResolution.valueFor(emptyMap(), 3, 3, Res3dConsole.DOLPHIN))
        assertEquals(3, Nds3dResolution.valueFor(emptyMap(), 3, 3, Res3dConsole.DC))
        assertEquals(2, Nds3dResolution.valueFor(emptyMap(), 2, 2, Res3dConsole.PSP))
    }

    @Test fun wiiURowsHaveNoMaxScaleAndSayAboveNativeCanBreakGraphics() {
        val cemu = Res3dConsole.CEMU
        val rows = resolutionRows(cemu, displayMax = 3)
        assertEquals(listOf(cemu.modeKey, cemu.scaleKey), rows.map { it.key })
        assertTrue("Auto draws at Native" in rows[0].info, rows[0].info)
        assertTrue("Quality and Performance can draw above it, which breaks some games' graphics" in rows[0].info, rows[0].info)
        assertEquals(
            listOf(Res3dConsole.DOLPHIN.modeKey, Res3dConsole.DOLPHIN.maxScaleKey, Res3dConsole.DOLPHIN.scaleKey),
            resolutionRows(Res3dConsole.DOLPHIN, displayMax = 3).map { it.key },
        )
    }

    @Test fun wiiUKeepsItsLaunchScaleThroughEverySizeChangeTheOthersFollowLive() {
        val cemu = Res3dConsole.CEMU
        val quality = mapOf(cemu.modeKey to Nds3dMode.QUALITY.value)
        // launched at 1x on the phone; a 1440p second display plugged in, the Fold unfolded, a layout change
        for ((current, max) in listOf(1 to 1, 2 to 2, 3 to 3, null to 2)) {
            assertEquals(1, Nds3dResolution.liveValue(1, quality, current, max, cemu), "shown $current of $max")
        }
        assertEquals(2, Nds3dResolution.liveValue(2, quality, 1, 1, cemu))
        // a row changed in the menu waits for the next launch too
        assertEquals(1, Nds3dResolution.liveValue(1, mapOf(cemu.modeKey to Nds3dMode.PERFORMANCE.value, cemu.scaleKey to "3"), 3, 3, cemu))
        // nothing sent at launch yet: the first value goes
        assertEquals(2, Nds3dResolution.liveValue(null, quality, 2, 2, cemu))
        assertTrue(cemu.launchOnly)
        for (other in Res3dConsole.entries - cemu) assertTrue(!other.launchOnly, other.name)
        // a launch with no window size sent nothing: the core's native default holds, as if sent
        assertEquals(1, cemu.unsizedLaunchValue)
        assertEquals("native", cemu.coreValue(1))
        assertEquals(1, Nds3dResolution.liveValue(cemu.unsizedLaunchValue, quality, 2, 2, cemu))
        for (other in Res3dConsole.entries - cemu) assertEquals(null, other.unsizedLaunchValue, other.name)
        assertEquals(3, Nds3dResolution.liveValue(1, mapOf(Res3dConsole.DOLPHIN.modeKey to Nds3dMode.QUALITY.value), 3, 3, Res3dConsole.DOLPHIN))
        assertEquals(2, Nds3dResolution.liveValue(1, emptyMap(), 2, 2, Res3dConsole.PSP))
    }

    @Test fun wiiURowSaysAChangeAppliesAtTheNextLaunch() {
        val info = resolutionRows(Res3dConsole.CEMU, displayMax = 3)[0].info
        assertTrue("next time the game starts" in info, info)
        assertTrue("next time the game starts" !in resolutionRows(Res3dConsole.DOLPHIN, displayMax = 3)[0].info)
    }

    @Test fun wiiUPerformanceOffersEveryScaleTheDisplayReachesFromNative() {
        val cemu = Res3dConsole.CEMU
        fun perf(displayMax: Int) = resolutionRows(cemu, displayMax).first { it.key == cemu.scaleKey }.values
        assertEquals(listOf("1", "2"), perf(cemu.displayMaxOf(2448 to 1848, null)!!))      // the Fold's inner screen
        assertEquals(listOf("1"), perf(cemu.displayMaxOf(1080 to 2400, null)!!))           // a phone
        assertEquals(listOf("1"), perf(cemu.displayMaxOf(1280 to 960, null)!!))            // the Nova
        assertEquals(listOf("1", "2"), perf(cemu.secondDisplayMaxOf(1920 to 1080, null)!!)) // a 1080p second display, the TV on it
        assertEquals(listOf("1", "2", "3"), perf(cemu.secondDisplayMaxOf(3840 to 2160, null)!!))
        // Native unless picked; the pick holds up to the display's reach
        assertEquals("1", resolutionRows(cemu, 2).first { it.key == cemu.scaleKey }.default)
        val performance = mapOf(cemu.modeKey to Nds3dMode.PERFORMANCE.value)
        assertEquals(1, Nds3dResolution.valueFor(performance, 2, 2, cemu))
        assertEquals(2, Nds3dResolution.valueFor(performance + (cemu.scaleKey to "2"), 1, 2, cemu))
        assertEquals(2, Nds3dResolution.valueFor(performance + (cemu.scaleKey to "3"), 1, 2, cemu))
    }

    @Test fun theOtherConsolesPerformanceCeilingsAndSecondDisplaysAreUnchanged() {
        assertEquals(2, Nds3dResolution.performanceCeiling(4, Res3dConsole.DOLPHIN))
        assertEquals(2, Nds3dResolution.performanceCeiling(3, Res3dConsole.PSP))
        assertEquals(1, Nds3dResolution.performanceCeiling(4, Res3dConsole.PS2))
        assertEquals(2, Nds3dResolution.performanceCeiling(2, Res3dConsole.CEMU))
        for (c in Res3dConsole.entries - Res3dConsole.CEMU) {
            assertEquals(c.displayMaxOf(1920 to 1080, ScreenClass.REGULAR_PHONE), c.secondDisplayMaxOf(1920 to 1080, ScreenClass.REGULAR_PHONE), c.name)
            assertEquals(Nds3dResolution.DEFAULT_PERFORMANCE_SCALE, c.defaultScale, c.name)
        }
    }

    @Test
    fun a_native_shader_shrinks_the_picture_by_the_scale_the_core_hands_over() {
        assertEquals(3, Res3dConsole.PS1.handedScale(3, renderer = "Auto", downsample = "Disabled"))
        assertEquals(3, Res3dConsole.PS1.handedScale(3, renderer = null, downsample = "Adaptive"))
        assertEquals(1, Res3dConsole.PS1.handedScale(3, renderer = "Software", downsample = null))
        assertEquals(1, Res3dConsole.PS1.handedScale(3, renderer = "OpenGL", downsample = "Box"))
        assertEquals(2, Res3dConsole.PS2.handedScale(2, renderer = null, downsample = null))
        assertEquals(4, Res3dConsole.SATURN.handedScale(4, renderer = null, downsample = null))
        assertNull(Res3dConsole.PSP.handedScale(3, renderer = null, downsample = null))
        assertNull(Res3dConsole.PCSX.handedScale(2, renderer = null, downsample = null))
    }
}
