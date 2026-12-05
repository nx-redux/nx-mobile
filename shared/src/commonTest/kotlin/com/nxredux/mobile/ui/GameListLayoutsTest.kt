package com.nxredux.mobile.ui

import com.nxredux.mobile.settings.CarouselArt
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

    @Test fun fourStylesCarouselThenAsksOrientationAndArt() {
        assertEquals(listOf("List", "Grid", "Carousel", "Minimal"), GameListLayouts.all.map { it.label })
        assertEquals(listOf("Horizontal", "Vertical left", "Vertical right"), GameListLayouts.orientations(dual = false).map { it.label })
        assertEquals(listOf("Horizontal"), GameListLayouts.orientations(dual = true).map { it.label })   // two screens: no vertical
        assertEquals(CarouselArt.entries, GameListLayouts.arts)
        assertEquals(
            listOf("3D box art", "2D box art", "Wheel", "Mix", "Square art", "Landscape art", "Portrait art"),
            GameListLayouts.choices(LayoutMenuStep.ART, dual = false).map { it.label },
        )
    }

    @Test fun carouselIsTheOnlyStyleThatAsksMore() {
        val byLabel = GameListLayouts.all.associateBy { it.label }
        assertEquals(LayoutMenuStep.ORIENTATION, GameListLayouts.stepAfterStyle(byLabel.getValue("Carousel"), dual = false))
        assertEquals(LayoutMenuStep.ART, GameListLayouts.stepAfterStyle(byLabel.getValue("Carousel"), dual = true))
        for (l in listOf("List", "Grid", "Minimal")) assertEquals(null, GameListLayouts.stepAfterStyle(byLabel.getValue(l), dual = false), l)
    }

    @Test fun theChoiceInUseIgnoresWhatItsStyleDoesNotUse() {
        assertEquals(0, GameListLayouts.styleIndex(MenuStyle.LIST))
        assertEquals(2, GameListLayouts.styleIndex(MenuStyle.CAROUSEL))
        assertEquals(3, GameListLayouts.styleIndex(MenuStyle.MINIMAL))
        assertEquals(0, GameListLayouts.orientationIndex(MenuOrientation.HORIZONTAL, R, dual = false))   // a row has no side
        assertEquals(1, GameListLayouts.orientationIndex(MenuOrientation.VERTICAL, L, dual = false))
        assertEquals(2, GameListLayouts.orientationIndex(MenuOrientation.VERTICAL, R, dual = false))
        assertEquals(0, GameListLayouts.orientationIndex(MenuOrientation.VERTICAL, R, dual = true))
        assertEquals(4, GameListLayouts.artIndex(CarouselArt.SQUARE))
    }

    @Test fun theIconDrawsTheStyleAsItsArtDrawsIt() {
        val box = GameListLayouts.inUse(MenuStyle.CAROUSEL, CarouselArt.BOX3D, MenuOrientation.VERTICAL, R, dual = false)
        assertEquals(LayoutGlyphSpec(MenuStyle.BACKDROP, true, LayoutGlyphSide.RIGHT), box.glyph)
        val card = GameListLayouts.inUse(MenuStyle.CAROUSEL, CarouselArt.SQUARE, MenuOrientation.VERTICAL, L, dual = false)
        assertEquals(LayoutGlyphSpec(MenuStyle.CAROUSEL, true, LayoutGlyphSide.LEFT), card.glyph)
        // Two screens run it across; List ignores the orientation.
        assertEquals(LayoutGlyphSpec(MenuStyle.CAROUSEL, false, LayoutGlyphSide.NONE), GameListLayouts.inUse(MenuStyle.CAROUSEL, CarouselArt.SQUARE, MenuOrientation.VERTICAL, L, dual = true).glyph)
        assertEquals(LayoutGlyphSpec(MenuStyle.LIST, false, LayoutGlyphSide.NONE), GameListLayouts.inUse(MenuStyle.LIST, CarouselArt.SQUARE, MenuOrientation.VERTICAL, L, dual = false).glyph)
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
        val tabs = listOf(GameListLayouts.all, GameListLayouts.orientations(dual = false)) +
            MenuCategory.entries.map(MenuTabLayouts::choices)
        for (choices in tabs) assertEquals(choices.size, choices.map { it.glyph }.toSet().size, choices.map { it.label }.toString())
    }

    @Test fun a_vertical_choice_s_glyph_keeps_its_side() {
        val byLabel = GameListLayouts.orientations(dual = false).associateBy { it.label }
        assertEquals(LayoutGlyphSpec(MenuStyle.CAROUSEL, true, LayoutGlyphSide.LEFT), byLabel.getValue("Vertical left").glyph)
        assertEquals(LayoutGlyphSpec(MenuStyle.CAROUSEL, true, LayoutGlyphSide.RIGHT), byLabel.getValue("Vertical right").glyph)
        assertEquals(LayoutGlyphSpec(MenuStyle.LIST, false, LayoutGlyphSide.NONE), GameListLayouts.all.first { it.label == "List" }.glyph)
        val tab = MenuTabLayouts.choices(MenuCategory.CONSOLES).single { it.label == "Carousel, vertical" }
        assertEquals(LayoutGlyphSpec(MenuStyle.CAROUSEL, true, LayoutGlyphSide.NONE), tab.glyph)
    }

    @Test fun the_menu_is_three_wide_past_five_choices() {
        assertEquals(3, layoutMenuColumns(9))
        assertEquals(1, GameListLayouts.columns(LayoutMenuStep.ART, 7))   // the art types are rows
        assertEquals(4, GameListLayouts.columns(LayoutMenuStep.STYLE, 4))
        assertEquals(4, layoutMenuColumns(4))
        assertEquals(5, layoutMenuColumns(5))
    }

    @Test fun the_art_rows_scroll_the_least_to_show_the_highlighted_one() {
        assertEquals(0, scrollToShow(scroll = 0, viewport = 100, top = 40, bottom = 80))   // in view: untouched
        assertEquals(60, scrollToShow(scroll = 0, viewport = 100, top = 120, bottom = 160))   // below: its bottom at the window's
        assertEquals(30, scrollToShow(scroll = 90, viewport = 100, top = 30, bottom = 70))   // above: its top at the window's
        assertEquals(0, scrollToShow(scroll = 0, viewport = 200, top = 0, bottom = 200))   // exactly fitting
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
