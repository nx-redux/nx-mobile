package com.nxredux.mobile.ui.nx

import com.nxredux.mobile.skin.SkinChoice
import com.nxredux.mobile.skin.SkinPackManifest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Which of a pack's boards the menu may draw on a device, so only those are decoded ahead of a rotation or a fold. */
class MenuSkinBoardsTest {
    private val carbon = assertNotNull(SkinPackManifest.parse(File("../androidApp/src/main/assets/skins/nx-carbon/skin.json").readText()))

    @Test
    fun aDeviceWithNoHingeHasOneScreenWhateverItReports() {
        assertEquals(MenuSkinDevice.ONE_SCREEN, menuSkinDevice(canHalfFold = false, foldInWindow = null, tabletWindow = false, 1080, 2400))
        assertEquals(MenuSkinDevice.ONE_SCREEN, menuSkinDevice(canHalfFold = false, foldInWindow = true, tabletWindow = true, 1856, 2160))
    }

    @Test
    fun aFoldableWaitsForItsWindowsFold() {
        assertNull(menuSkinDevice(canHalfFold = true, foldInWindow = null, tabletWindow = false, 1080, 2520))
    }

    @Test
    fun aFoldInAPhoneWindowIsAFlipAndInATabletWindowABook() {
        assertEquals(MenuSkinDevice.FLIP, menuSkinDevice(canHalfFold = true, foldInWindow = true, tabletWindow = false, 1080, 2640))
        assertEquals(MenuSkinDevice.BOOK, menuSkinDevice(canHalfFold = true, foldInWindow = true, tabletWindow = true, 1856, 2160))
    }

    @Test
    fun aPhoneTallWindowWithNoFoldIsABooksCover() {
        assertEquals(MenuSkinDevice.BOOK, menuSkinDevice(canHalfFold = true, foldInWindow = false, tabletWindow = false, 1080, 2520))
        assertEquals(MenuSkinDevice.BOOK, menuSkinDevice(canHalfFold = true, foldInWindow = false, tabletWindow = false, 2092, 1080))   // a 17.4:9 cover, sideways
    }

    @Test
    fun aShorterWindowWithNoFoldIsAFlipsCoverOrHalf() {
        assertEquals(MenuSkinDevice.FLIP, menuSkinDevice(canHalfFold = true, foldInWindow = false, tabletWindow = false, 948, 1048))   // the cover screen
        assertEquals(MenuSkinDevice.FLIP, menuSkinDevice(canHalfFold = true, foldInWindow = false, tabletWindow = false, 1080, 1290))  // split screen above the hinge
    }

    // The line between the two is the stubby-phone ratio (1.8): a window as long as that, or longer, is a book's cover.
    @Test
    fun aWindowWithNoFoldTurnsFromFlipToBookAtTheStubbyRatio() {
        assertEquals(MenuSkinDevice.FLIP, menuSkinDevice(canHalfFold = true, foldInWindow = false, tabletWindow = false, 1000, 1799))
        assertEquals(MenuSkinDevice.BOOK, menuSkinDevice(canHalfFold = true, foldInWindow = false, tabletWindow = false, 1000, 1800))
        assertEquals(MenuSkinDevice.BOOK, menuSkinDevice(canHalfFold = true, foldInWindow = false, tabletWindow = false, 1801, 1000))
    }

    @Test
    fun aTabletWindowWithNoFoldIsABook() {
        assertEquals(MenuSkinDevice.BOOK, menuSkinDevice(canHalfFold = true, foldInWindow = false, tabletWindow = true, 1856, 1000))
    }

    @Test
    fun aShellThatKnowsItsDeviceLoadsWhileThePadShowsAndStopsWhileNot() {
        assertEquals(MenuSkinPrefetch.LOAD, menuSkinPrefetch(shown = true, device = MenuSkinDevice.ONE_SCREEN))
        assertEquals(MenuSkinPrefetch.STOP, menuSkinPrefetch(shown = false, device = MenuSkinDevice.BOOK))
    }

    @Test
    fun aShellThatDoesNotKnowItsDeviceLeavesTheQueueAlone() {
        assertEquals(MenuSkinPrefetch.LEAVE, menuSkinPrefetch(shown = true, device = null))
        assertEquals(MenuSkinPrefetch.LEAVE, menuSkinPrefetch(shown = false, device = null))
    }

    @Test
    fun aPhoneLoadsItsPortraitAndLandscapeBoards() {
        val boards = boards(MenuSkinDevice.ONE_SCREEN, 1080, 2400, 420)
        assertEquals(setOf("portrait_bg.webp", "landscape_bg.webp", "parts.webp"), boards)
        assertEquals(boards, boards(MenuSkinDevice.ONE_SCREEN, 2400, 1080, 420))
    }

    @Test
    fun aTabletLoadsItsOwnTwoBoards() {
        assertEquals(setOf("portrait_bg_fold.webp", "landscape_bg_tall.webp", "parts.webp"), boards(MenuSkinDevice.ONE_SCREEN, 1440, 2304, 240, tablet = true))
    }

    @Test
    fun aFlipAddsItsHalfFoldedBoard() {
        assertEquals(setOf("portrait_bg.webp", "landscape_bg.webp", "portrait_bg_flex.webp", "parts.webp"), boards(MenuSkinDevice.FLIP, 1080, 2640, 420))
    }

    @Test
    fun aBookLoadsBothScreensBoardsButNotAFlipsHalfFoldedOne() {
        val boards = boards(MenuSkinDevice.BOOK, 1080, 2520, 420)
        assertEquals(setOf("portrait_bg.webp", "landscape_bg.webp", "portrait_bg_fold.webp", "landscape_bg_tall.webp", "parts.webp"), boards)
        assertEquals(boards, boards(MenuSkinDevice.BOOK, 1856, 2160, 420, tablet = true))
    }

    @Test
    fun everyBoardABookDrawsIsInItsSet() {
        val set = boards(MenuSkinDevice.BOOK, 1080, 2520, 420)
        // cover upright and sideways, the inner screen upright, sideways, and half-folded either way (the cover has no hinge)
        val windows = listOf(
            Window(1080, 2520, false), Window(2520, 1080, false), Window(968, 2376, false), Window(2376, 968, false),
            Window(1856, 2160, true), Window(2160, 1856, true), Window(1812, 2176, true), Window(2176, 1812, true),
        )
        for (w in windows) for (hinge in if (w.tablet) listOf(null, w.h / 2f) else listOf(null)) {
            val drawn = drawn(w, 420, foldable = true, hingeY = hinge)
            assertTrue(drawn.all { it in set }, "$w hinge $hinge draws $drawn")
        }
    }

    @Test
    fun aPhonesRotatedWindowDrawsWhatItsSetHolds() {
        for ((w, h, dpi) in listOf(Triple(1080, 2400, 420), Triple(1440, 3120, 560), Triple(1080, 2340, 480), Triple(720, 1600, 320))) {
            val set = boards(MenuSkinDevice.ONE_SCREEN, w, h, dpi)
            // the window turned, its camera strip moved to the side
            val drawn = drawn(Window(h - 80, w, false), dpi, foldable = false, hingeY = null)
            assertTrue(drawn.all { it in set }, "${w}x$h at $dpi draws $drawn sideways, set $set")
        }
    }

    @Test
    fun aFlipsHalfFoldedWindowDrawsWhatItsSetHolds() {
        val set = boards(MenuSkinDevice.FLIP, 1080, 2640, 420)
        assertTrue(drawn(Window(1080, 2640, false), 420, foldable = true, hingeY = 1320f).all { it in set })
    }

    private data class Window(val w: Int, val h: Int, val tablet: Boolean)

    private fun boards(device: MenuSkinDevice, w: Int, h: Int, dpi: Int, tablet: Boolean = false) =
        menuSkinBoards(carbon, device, w, h, dpi, tablet = tablet, twoScreens = true)

    private fun drawn(w: Window, dpi: Int, foldable: Boolean, hingeY: Float?): Set<String> {
        val portrait = w.h > w.w
        val canTwo = w.tablet && (portrait || hingeY != null)
        val p = SkinChoice.placeMenu(carbon, w.w, w.h, dpi, foldable = foldable, tablet = w.tablet, hingeY = hingeY, twoScreens = canTwo) ?: return emptySet()
        return setOfNotNull(p.spec.image, p.spec.parts)
    }
}
