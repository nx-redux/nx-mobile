package com.nxredux.mobile.ui

import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.settings.OptionTextSize
import com.nxredux.mobile.ui.nx.FooterMode
import com.nxredux.mobile.ui.nx.HomeFrame
import com.nxredux.mobile.ui.nx.LauncherChrome
import com.nxredux.mobile.ui.nx.MENU_TAB_ROW_HEIGHT
import com.nxredux.mobile.ui.nx.homeFrameFor
import com.nxredux.mobile.ui.nx.launcherChromeFor
import com.nxredux.mobile.ui.nx.mainMenuBodyChrome
import com.nxredux.mobile.ui.nx.nxTextScale
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Every layout's body sits where the default settings put it whatever Page title, Button hints, touch, Extra info,
 * Home stats or two screens say: a room whose content is off stays reserved and empty. A game list's body comes from
 * the frame and its style alone ([gameListBody], no setting among its inputs); Home's frame from the chrome, which must
 * not move it. Each is the helper its screen calls.
 */
class LayoutsFixedTest {
    private val flags = listOf(false, true)

    /** Every chrome the settings make: Page title, Button hints, touch, Extra info, Home stats. */
    private fun chromes(): List<LauncherChrome> = buildList {
        for (title in flags) for (hints in flags) for (touch in flags) for (extra in flags) for (stats in flags)
            add(launcherChromeFor(title, hints, if (touch) FooterMode.BUTTONS else FooterMode.HINTS, extra, homeStats = stats))
    }

    private fun frame(size: OptionTextSize, portrait: Boolean, font: Float) =
        HomeFrame(0f, 0f, portrait, textScale = font, stripScale = nxTextScale(size.ofListLabel))

    /** A game list body's rooms as laid out: its top, the bar's row kept, Minimal's band to the box's bottom, the caption's details room. */
    private data class Rooms(val top: Float, val keepBar: Boolean, val toBoxBottom: Boolean, val details: Boolean)

    private fun rooms(style: MenuStyle, f: HomeFrame, tabbed: Boolean): Rooms {
        val b = gameListBody(style, f, tabbed)
        return Rooms(b.top, b.keepBarRoom, b.toBoxBottom, b.captionDetails)
    }

    // The default rooms: the header's for Grid and Minimal (the game list header's height), the title row's for
    // Carousel and Backdrop; the bar's row always kept on a console's list (the Games tab has its tab row instead).
    @Test fun the_default_rooms_on_the_handheld() {
        val f = frame(OptionTextSize.LARGE, portrait = false, font = 1f)
        for (style in listOf(MenuStyle.GRID, MenuStyle.CAROUSEL, MenuStyle.BACKDROP, MenuStyle.MINIMAL)) {
            val console = rooms(style, f, tabbed = false)
            assertEquals(Rooms(MENU_TAB_ROW_HEIGHT.value, keepBar = true, toBoxBottom = false, details = true), console, "$style")
            val tab = rooms(style, f, tabbed = true)
            assertEquals(Rooms(MENU_TAB_ROW_HEIGHT.value, keepBar = false, toBoxBottom = true, details = true), tab, "$style")
        }
        // A larger font: Grid and Minimal keep the header's taller room, Carousel and Backdrop the title row's.
        val big = frame(OptionTextSize.LARGE, portrait = false, font = 1.3f)
        assertEquals(gameListHeaderHeight(big), gameListBody(MenuStyle.GRID, big, tabbed = false).top)
        assertEquals(gameListHeaderHeight(big), gameListBody(MenuStyle.MINIMAL, big, tabbed = false).top)
        assertEquals(MENU_TAB_ROW_HEIGHT.value, gameListBody(MenuStyle.CAROUSEL, big, tabbed = false).top)
        assertEquals(gameListHeaderHeight(big), gameListBody(MenuStyle.LIST, big, tabbed = false).top)
    }

    // Home's frame (its board, header and strip room) is the same whatever Page title, Home stats, Extra info or the hints say.
    @Test fun homes_frame_never_moves_with_the_settings() {
        for (portrait in flags) for (font in listOf(0.85f, 1f, 1.3f)) {
            val all = chromes().map { c ->
                homeFrameFor(640f, 436f, portrait, if (portrait) null else 4f / 3f, font, 1f, 24f, 24f, mainMenuBodyChrome(c))
            }.toSet()
            assertEquals(1, all.size, "portrait=$portrait font=$font: $all")
            assertEquals(false, all.single().statsHidden)
        }
    }
}
