package com.nxredux.mobile.ui

import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.settings.OptionTextSize
import com.nxredux.mobile.ui.nx.FooterMode
import com.nxredux.mobile.ui.nx.HomeFrame
import com.nxredux.mobile.ui.nx.LauncherChrome
import com.nxredux.mobile.ui.nx.MENU_TAB_ROW_HEIGHT
import com.nxredux.mobile.ui.nx.homeHeaderFor
import com.nxredux.mobile.ui.nx.launcherChromeFor
import com.nxredux.mobile.ui.nx.mainMenuBodyChrome
import com.nxredux.mobile.ui.nx.nxTextScale
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The helpers the screens ask what to lay out and what to draw ([gameListBody], [homeHeaderFor]): across every
 * setting (Page title, Button hints, touch, Extra info, Home stats, one or two screens) the rooms they give are the
 * same, and only what is drawn in them changes.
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

    /** A game list body's rooms: its top, the bar's row kept and its room, Minimal's band to the box's bottom, the caption's details room. */
    private data class Rooms(val top: Float, val keepBar: Boolean, val barRoom: Float?, val toBoxBottom: Boolean, val details: Boolean)

    private fun GameListBody.rooms() = Rooms(top, keepBarRoom, barRoom, toBoxBottom, captionDetails)

    // Every style, a console's list and the Games tab: one set of rooms for every setting.
    @Test fun a_game_lists_rooms_never_move_only_their_content_does() {
        for (style in MenuStyle.entries) for (tabbed in flags)
            for (size in OptionTextSize.entries) for (portrait in flags) for (font in listOf(0.85f, 1f, 1.3f, 2f)) {
                val f = frame(size, portrait, font)
                val case = "$style tabbed=$tabbed $size portrait=$portrait font=$font"
                val default = gameListBody(style, f, tabbed, launcherChromeFor(true, true, FooterMode.HINTS))
                for (c in chromes()) for (dual in flags) {
                    val shown = gameListChrome(c, dual)
                    val b = gameListBody(style, f, tabbed, shown)
                    assertEquals(default.rooms(), b.rooms(), "$case $c dual=$dual")
                }
            }
    }

    // What fills those rooms: Page title whether the title's room holds a title (a header in List, Minimal and Grid),
    // Extra info and one screen whether the header shows its line, Button hints and touch whether the bar's hints show.
    @Test fun what_a_game_list_draws_in_its_rooms() {
        val f = frame(OptionTextSize.LARGE, portrait = false, font = 1f)
        fun body(style: MenuStyle = MenuStyle.LIST, chrome: LauncherChrome = LauncherChrome(), tabbed: Boolean = false) = gameListBody(style, f, tabbed, chrome)
        fun drawn(b: GameListBody) = Triple(b.title, b.line, b.hintsHidden)
        assertEquals(Triple(GameListTitle.HEADER, true, false), drawn(body()))
        assertEquals(Triple(GameListTitle.HEADER, true, false), drawn(body(MenuStyle.GRID)))
        assertEquals(Triple(GameListTitle.TITLE, true, false), drawn(body(MenuStyle.CAROUSEL)))
        assertEquals(Triple(GameListTitle.NONE, false, false), drawn(body(chrome = launcherChromeFor(false, true, FooterMode.HINTS))))
        assertEquals(Triple(GameListTitle.HEADER, false, false), drawn(body(chrome = launcherChromeFor(true, true, FooterMode.HINTS, extraInfo = false))))
        assertEquals(Triple(GameListTitle.HEADER, false, false), drawn(body(chrome = gameListChrome(LauncherChrome(), dual = true))))
        assertEquals(Triple(GameListTitle.HEADER, true, true), drawn(body(chrome = launcherChromeFor(true, false, FooterMode.HINTS))))
        assertEquals(Triple(GameListTitle.HEADER, true, true), drawn(body(chrome = launcherChromeFor(true, true, FooterMode.BUTTONS))))
        assertEquals(Triple(GameListTitle.HEADER, true, true), drawn(body(tabbed = true)))   // the Games tab: its tab row, no hint bar
    }

    // The default rooms in landscape at Large text: the header's for Grid, Minimal and List, the title row's for Carousel
    // and Backdrop, both 44 dp at font scale 1; at 1.3 the header's grows and the title row's does not.
    @Test fun the_default_rooms_at_large_text() {
        val f = frame(OptionTextSize.LARGE, portrait = false, font = 1f)
        val c = LauncherChrome()
        for (style in MenuStyle.entries) {
            // The List's bar row in the main menu's bottom row's room, so its rows land on the main menu Lists'.
            val bar = if (style == MenuStyle.LIST) MENU_BOTTOM_ROW_ROOM.value else MENU_TAB_ROW_HEIGHT.value
            assertEquals(Rooms(MENU_TAB_ROW_HEIGHT.value, keepBar = true, barRoom = bar, toBoxBottom = false, details = true), gameListBody(style, f, false, c).rooms(), "$style")
            assertEquals(Rooms(MENU_TAB_ROW_HEIGHT.value, keepBar = false, barRoom = null, toBoxBottom = true, details = true), gameListBody(style, f, true, c).rooms(), "$style")
        }
        val big = frame(OptionTextSize.LARGE, portrait = false, font = 1.3f)
        for (style in listOf(MenuStyle.LIST, MenuStyle.MINIMAL, MenuStyle.GRID)) assertEquals(gameListHeaderHeight(big), gameListBody(style, big, false, c).top)
        for (style in listOf(MenuStyle.CAROUSEL, MenuStyle.BACKDROP)) assertEquals(MENU_TAB_ROW_HEIGHT.value, gameListBody(style, big, false, c).top)
    }

    // Extra info off (or two screens) on a header layout: the title stays in the header, in its type, where default
    // settings put it ([gameListTitleTop] with the line off), never a title row's place or type.
    @Test fun a_title_without_its_line_stays_in_the_header() {
        val f = frame(OptionTextSize.LARGE, portrait = false, font = 1.3f)
        for (style in listOf(MenuStyle.LIST, MenuStyle.MINIMAL, MenuStyle.GRID)) for (dual in flags) {
            val b = gameListBody(style, f, false, gameListChrome(launcherChromeFor(true, true, FooterMode.HINTS, extraInfo = dual), dual))
            assertEquals(GameListTitle.HEADER, b.title, "$style dual=$dual")
            assertEquals(false, b.line, "$style dual=$dual")
        }
    }

    // Every Home layout's header: one room for every setting.
    @Test fun homes_header_room_never_moves_only_its_strip_does() {
        val strips = listOf(null, HomeStrip("1h", false, null, null), HomeStrip("1h", false, "3", HomeStripMost("Zelda", "1h")))
        for (portrait in flags) for (font in listOf(0.85f, 1f, 1.3f)) for (strip in strips) {
            val f = HomeFrame(640f, 436f, portrait, textScale = font, titleHidden = true)
            val rooms = chromes().map { homeHeaderFor(f, strip, mainMenuBodyChrome(it)).room }.toSet()
            assertEquals(1, rooms.size, "portrait=$portrait font=$font strip=$strip")
        }
    }

    // Home's strip is drawn with Home stats and Page title both on (Page title hides what the title row shows), and a
    // strip to draw.
    @Test fun homes_strip_draws_with_home_stats_and_page_title() {
        val f = HomeFrame(640f, 436f, false, titleHidden = true)
        val strip = HomeStrip("1h", false, null, null)
        fun drawn(c: LauncherChrome, s: HomeStrip? = strip) = homeHeaderFor(f, s, mainMenuBodyChrome(c)).drawn
        assertEquals(true, drawn(LauncherChrome()))
        assertEquals(false, drawn(LauncherChrome(homeStats = false)))
        assertEquals(false, drawn(LauncherChrome(listTitle = false)))
        assertEquals(false, drawn(LauncherChrome(), s = null))
    }
}
