package com.nxredux.mobile.ui

import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.settings.MenuOrientation
import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.settings.VerticalListAlignment
import com.nxredux.mobile.ui.nx.LayoutGlyphSide
import com.nxredux.mobile.ui.nx.LayoutGlyphSpec
import com.nxredux.mobile.ui.nx.NxButton
import com.nxredux.mobile.ui.nx.NxColors
import kotlin.test.Test
import com.nxredux.mobile.settings.MenuStyles
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.assertFalse

class GameListLayoutsTest {
    private val L = VerticalListAlignment.LEFT
    private val R = VerticalListAlignment.RIGHT

    @Test fun nineChoicesEachVerticalOncePerAlignmentMinimalLast() {
        assertEquals(
            listOf("List", "Grid", "Carousel", "Carousel, vertical left", "Carousel, vertical right", "Backdrop", "Backdrop, vertical left", "Backdrop, vertical right", "Minimal"),
            GameListLayouts.all.map { it.label },
        )
    }

    @Test fun theChoiceInUseIgnoresWhatItsStyleDoesNotUse() {
        assertEquals(0, GameListLayouts.indexOf(MenuStyle.LIST, MenuOrientation.VERTICAL, R))
        assertEquals(1, GameListLayouts.indexOf(MenuStyle.GRID, MenuOrientation.VERTICAL, R))
        assertEquals(2, GameListLayouts.indexOf(MenuStyle.CAROUSEL, MenuOrientation.HORIZONTAL, R))   // a row has no side
        assertEquals(3, GameListLayouts.indexOf(MenuStyle.CAROUSEL, MenuOrientation.VERTICAL, L))
        assertEquals(4, GameListLayouts.indexOf(MenuStyle.CAROUSEL, MenuOrientation.VERTICAL, R))
        assertEquals(5, GameListLayouts.indexOf(MenuStyle.BACKDROP, MenuOrientation.HORIZONTAL, L))
        assertEquals(7, GameListLayouts.indexOf(MenuStyle.BACKDROP, MenuOrientation.VERTICAL, R))
        assertEquals(8, GameListLayouts.indexOf(MenuStyle.MINIMAL, MenuOrientation.VERTICAL, L))
    }

    @Test fun dual_screen_offers_no_vertical_carousel_or_backdrop() {
        assertEquals(listOf("List", "Grid", "Carousel", "Backdrop", "Minimal"), GameListLayouts.choices(dual = true).map { it.label })
        assertEquals(GameListLayouts.all, GameListLayouts.choices(dual = false))
        // A saved vertical Carousel or Backdrop ticks the horizontal one it is drawn as.
        assertEquals(3, GameListLayouts.indexOf(MenuStyle.BACKDROP, MenuOrientation.VERTICAL, R, dual = true))
        assertEquals(3, GameListLayouts.indexOf(MenuStyle.BACKDROP, MenuOrientation.HORIZONTAL, L, dual = true))
        assertEquals(2, GameListLayouts.indexOf(MenuStyle.CAROUSEL, MenuOrientation.VERTICAL, L, dual = true))
        assertEquals(4, GameListLayouts.indexOf(MenuStyle.MINIMAL, MenuOrientation.HORIZONTAL, L, dual = true))
        assertEquals(5, GameListLayouts.indexOf(MenuStyle.BACKDROP, MenuOrientation.HORIZONTAL, L, dual = false))
    }

    @Test fun main_menu_tabs_offer_their_layouts_and_orientation() {
        assertEquals(listOf("List", "Grid", "Carousel", "Minimal"), MenuTabLayouts.choices(MenuCategory.HOME).map { it.label })
        // Only Consoles turns its Carousel on end; Collections and Tools offer Home's four.
        assertEquals(listOf("List", "Grid", "Carousel", "Carousel, vertical", "Minimal"), MenuTabLayouts.choices(MenuCategory.CONSOLES).map { it.label })
        for (c in listOf(MenuCategory.COLLECTIONS, MenuCategory.TOOLS)) {
            assertEquals(listOf("List", "Grid", "Carousel", "Minimal"), MenuTabLayouts.choices(c).map { it.label }, "$c")
        }
        assertEquals(emptyList(), MenuTabLayouts.choices(MenuCategory.APPS))
        assertEquals(emptyList(), MenuTabLayouts.choices(MenuCategory.GAMES))

        assertEquals(0, MenuTabLayouts.indexOf(MenuCategory.HOME, MenuStyle.LIST, MenuOrientation.VERTICAL))
        assertEquals(2, MenuTabLayouts.indexOf(MenuCategory.HOME, MenuStyle.CAROUSEL, MenuOrientation.VERTICAL))
        assertEquals(3, MenuTabLayouts.indexOf(MenuCategory.HOME, MenuStyle.MINIMAL, MenuOrientation.HORIZONTAL))
        assertEquals(2, MenuTabLayouts.indexOf(MenuCategory.CONSOLES, MenuStyle.CAROUSEL, MenuOrientation.HORIZONTAL))
        assertEquals(3, MenuTabLayouts.indexOf(MenuCategory.CONSOLES, MenuStyle.CAROUSEL, MenuOrientation.VERTICAL))
        assertEquals(3, MenuTabLayouts.indexOf(MenuCategory.TOOLS, MenuStyle.MINIMAL, MenuOrientation.VERTICAL))
        assertEquals(2, MenuTabLayouts.indexOf(MenuCategory.COLLECTIONS, MenuStyle.CAROUSEL, MenuOrientation.VERTICAL))
    }

    // A vertical orientation stored for Collections or Tools (from before) reads as horizontal; Consoles keeps its own.
    @Test fun only_consoles_keeps_a_vertical_carousel() {
        val stored = MenuCategory.entries.associateWith { MenuOrientation.VERTICAL }
        assertEquals(MenuOrientation.VERTICAL, MenuStyles.orientationOf(stored, MenuCategory.CONSOLES))
        for (c in listOf(MenuCategory.COLLECTIONS, MenuCategory.TOOLS, MenuCategory.HOME)) {
            assertEquals(MenuOrientation.HORIZONTAL, MenuStyles.orientationOf(stored, c), "$c")
            assertFalse(MenuStyles.tabTurns(c), "$c")
        }
        assertTrue(MenuStyles.tabTurns(MenuCategory.CONSOLES))
    }
    @Test fun every_tab_s_choices_have_distinct_glyphs() {
        val tabs = listOf(GameListLayouts.choices(dual = false), GameListLayouts.choices(dual = true)) +
            MenuCategory.entries.map(MenuTabLayouts::choices)
        for (choices in tabs) assertEquals(choices.size, choices.map { it.glyph }.toSet().size, choices.map { it.label }.toString())
    }

    @Test fun a_vertical_choice_s_glyph_keeps_its_side() {
        val byLabel = GameListLayouts.all.associateBy { it.label }
        assertEquals(LayoutGlyphSpec(MenuStyle.CAROUSEL, true, LayoutGlyphSide.LEFT), byLabel.getValue("Carousel, vertical left").glyph)
        assertEquals(LayoutGlyphSpec(MenuStyle.BACKDROP, true, LayoutGlyphSide.RIGHT), byLabel.getValue("Backdrop, vertical right").glyph)
        assertEquals(LayoutGlyphSpec(MenuStyle.LIST, false, LayoutGlyphSide.NONE), byLabel.getValue("List").glyph)
        val tab = MenuTabLayouts.choices(MenuCategory.CONSOLES).single { it.label == "Carousel, vertical" }
        assertEquals(LayoutGlyphSpec(MenuStyle.CAROUSEL, true, LayoutGlyphSide.NONE), tab.glyph)
    }

    @Test fun the_menu_is_three_wide_past_five_choices() {
        assertEquals(3, layoutMenuColumns(9))
        assertEquals(4, layoutMenuColumns(4))
        assertEquals(5, layoutMenuColumns(5))
    }

    @Test fun the_pad_moves_in_the_grid_and_stops_at_its_edges() {
        fun move(at: Int, b: NxButton, count: Int = 9) = layoutMenuMove(at, count, layoutMenuColumns(count), b)
        assertEquals(5, move(4, NxButton.RIGHT))
        assertEquals(3, move(4, NxButton.LEFT))
        assertEquals(1, move(4, NxButton.UP))
        assertEquals(7, move(4, NxButton.DOWN))
        assertEquals(3, move(3, NxButton.LEFT))   // the row's first: no wrap to the row above
        assertEquals(5, move(5, NxButton.RIGHT))   // the row's last: no wrap to the row below
        assertEquals(2, move(2, NxButton.UP))
        assertEquals(8, move(8, NxButton.DOWN))
        assertEquals(4, move(4, NxButton.A))
        // One row: UP and DOWN stay; LEFT and RIGHT stop at the ends.
        assertEquals(2, move(2, NxButton.DOWN, count = 5))
        assertEquals(0, move(0, NxButton.LEFT, count = 5))
        assertEquals(4, move(4, NxButton.RIGHT, count = 5))
        assertEquals(3, move(2, NxButton.RIGHT, count = 4))
    }

    @Test fun down_into_a_short_last_row_stays_put() {
        // 7 choices, three wide: the last row holds only index 6.
        assertEquals(6, layoutMenuMove(3, 7, 3, NxButton.DOWN))
        assertEquals(4, layoutMenuMove(4, 7, 3, NxButton.DOWN))
        assertEquals(6, layoutMenuMove(6, 7, 3, NxButton.RIGHT))
    }

    @Test fun theLayoutInUseIsTheBrightGlyph() {
        val c = NxColors()
        assertEquals(c.listText, layoutGlyphInk(c, lit = false, inUse = true))
        assertEquals(c.inkDim, layoutGlyphInk(c, lit = false, inUse = false))
        // The pad's cell is on the accent pill, in use or not.
        assertEquals(c.onAccent, layoutGlyphInk(c, lit = true, inUse = true))
        assertEquals(c.onAccent, layoutGlyphInk(c, lit = true, inUse = false))
    }
}
