package com.nxredux.mobile.ui

import com.nxredux.mobile.settings.CarouselArt
import com.nxredux.mobile.settings.GridArt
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

    private fun item(section: LayoutSection, i: Int) = LayoutPanelItem(section, i)

    private fun look(style: MenuStyle, orientation: MenuOrientation = MenuOrientation.HORIZONTAL, alignment: VerticalListAlignment = L, art: CarouselArt = CarouselArt.BOX3D, grid: GridArt = GridArt.SQUARE) =
        GameListLook(style, orientation, alignment, art, grid)

    @Test fun theSectionsListTheStylesOrientationsAndArtTypes() {
        val c = MenuStyle.CAROUSEL
        assertEquals(listOf("List", "Grid", "Carousel", "Minimal"), GameListLayouts.choices(LayoutSection.LAYOUT, c).map { it.label })
        assertEquals(listOf("Horizontal", "Vertical left", "Vertical right"), GameListLayouts.choices(LayoutSection.ORIENTATION, c).map { it.label })
        assertEquals(CarouselArt.entries, GameListLayouts.arts)
        assertEquals(
            listOf("3D box art", "2D box art", "Wheel", "Mix", "Square art", "Landscape art", "Portrait art"),
            GameListLayouts.choices(LayoutSection.ART, c).map { it.label },
        )
        assertEquals(listOf("Square art", "Landscape art"), GameListLayouts.choices(LayoutSection.ART, MenuStyle.GRID).map { it.label })   // the Grid's own
        assertEquals(listOf("Layout", "Orientation", "Art type"), LayoutSection.entries.map { it.label })
    }

    @Test fun aCarouselAndTheGridShowMoreSectionsAndTwoScreensNoOrientation() {
        for (style in listOf(MenuStyle.LIST, MenuStyle.MINIMAL)) {
            for (dual in listOf(false, true)) assertEquals(listOf(LayoutSection.LAYOUT), GameListLayouts.sections(style, dual), "$style $dual")
        }
        for (dual in listOf(false, true)) assertEquals(listOf(LayoutSection.LAYOUT, LayoutSection.ART), GameListLayouts.sections(MenuStyle.GRID, dual))
        assertEquals(LayoutSection.entries, GameListLayouts.sections(MenuStyle.CAROUSEL, dual = false))
        assertEquals(listOf(LayoutSection.LAYOUT, LayoutSection.ART), GameListLayouts.sections(MenuStyle.CAROUSEL, dual = true))
        assertEquals(4 + 3 + 7, GameListLayouts.items(MenuStyle.CAROUSEL, dual = false).size)
        assertEquals(4 + 2, GameListLayouts.items(MenuStyle.GRID, dual = false).size)
        assertEquals(4, GameListLayouts.items(MenuStyle.LIST, dual = false).size)
    }

    @Test fun theChoiceInUseIgnoresWhatItsStyleDoesNotUse() {
        assertEquals(0, GameListLayouts.styleIndex(MenuStyle.LIST))
        assertEquals(2, GameListLayouts.styleIndex(MenuStyle.CAROUSEL))
        assertEquals(3, GameListLayouts.styleIndex(MenuStyle.MINIMAL))
        assertEquals(0, GameListLayouts.orientationIndex(MenuOrientation.HORIZONTAL, R))   // a row has no side
        assertEquals(1, GameListLayouts.orientationIndex(MenuOrientation.VERTICAL, L))
        assertEquals(2, GameListLayouts.orientationIndex(MenuOrientation.VERTICAL, R))
        assertEquals(4, GameListLayouts.artIndex(CarouselArt.SQUARE))
        val c = look(MenuStyle.CAROUSEL, MenuOrientation.VERTICAL, R, CarouselArt.WHEEL, GridArt.LANDSCAPE)
        assertEquals(item(LayoutSection.LAYOUT, 2), GameListLayouts.inUse(LayoutSection.LAYOUT, c))
        assertEquals(item(LayoutSection.ORIENTATION, 2), GameListLayouts.inUse(LayoutSection.ORIENTATION, c))
        assertEquals(item(LayoutSection.ART, 2), GameListLayouts.inUse(LayoutSection.ART, c))   // the Carousel's
        assertEquals(item(LayoutSection.ART, 1), GameListLayouts.inUse(LayoutSection.ART, c.copy(style = MenuStyle.GRID)))   // the Grid's
    }

    @Test fun theSummaryNamesWhatIsInUse() {
        assertEquals("Carousel · Horizontal · 3D box art", GameListLayouts.summary(look(MenuStyle.CAROUSEL), dual = false))
        assertEquals("Carousel · Vertical right · Square art", GameListLayouts.summary(look(MenuStyle.CAROUSEL, MenuOrientation.VERTICAL, R, CarouselArt.SQUARE), dual = false))
        assertEquals("Carousel · Square art", GameListLayouts.summary(look(MenuStyle.CAROUSEL, MenuOrientation.VERTICAL, R, CarouselArt.SQUARE), dual = true))
        assertEquals("Grid · Square art", GameListLayouts.summary(look(MenuStyle.GRID, MenuOrientation.VERTICAL, R, CarouselArt.WHEEL), dual = false))
        assertEquals("Grid · Landscape art", GameListLayouts.summary(look(MenuStyle.GRID, grid = GridArt.LANDSCAPE), dual = true))
        assertEquals("Minimal", GameListLayouts.summary(look(MenuStyle.MINIMAL), dual = true))
    }

    @Test fun beforeLayoutTheArtPillsWrapThreeToALine() {
        val rows = GameListLayouts.defaultRows(MenuStyle.CAROUSEL, dual = false)
        assertEquals(listOf(4, 3, 3, 3, 1), rows.map { it.items.size })
        assertEquals(listOf(0.25f, 0.5f, 0.75f), rows[1].centres)
        assertEquals(listOf(LayoutSection.LAYOUT, LayoutSection.ART, LayoutSection.ART, LayoutSection.ART), GameListLayouts.defaultRows(MenuStyle.CAROUSEL, dual = true).map { it.items.first().section })
        assertEquals(listOf(4, 2), GameListLayouts.defaultRows(MenuStyle.GRID, dual = false).map { it.items.size })
    }

    @Test fun theLaidOutLinesCountOnlyWhileTheyHoldWhatShows() {
        val laidOut = GameListLayouts.defaultRows(MenuStyle.CAROUSEL, dual = false).map { it.copy(centres = it.centres.map { c -> c * 100 }) }
        assertEquals(laidOut, GameListLayouts.rows(laidOut, MenuStyle.CAROUSEL, dual = false))
        assertEquals(GameListLayouts.defaultRows(MenuStyle.GRID, dual = false), GameListLayouts.rows(laidOut, MenuStyle.GRID, dual = false))   // Carousel's lines, Grid showing
        assertEquals(GameListLayouts.defaultRows(MenuStyle.CAROUSEL, dual = true), GameListLayouts.rows(laidOut, MenuStyle.CAROUSEL, dual = true))
        assertEquals(GameListLayouts.defaultRows(MenuStyle.LIST, dual = false), GameListLayouts.rows(null, MenuStyle.LIST, dual = false))
    }

    @Test fun thePadMovesAlongALineAndToTheNearestItemAcross() {
        val art = { i: Int -> item(LayoutSection.ART, i) }
        val rows = listOf(
            LayoutPanelRow((0..3).map { item(LayoutSection.LAYOUT, it) }, listOf(30f, 80f, 130f, 180f)),
            LayoutPanelRow((0..2).map { item(LayoutSection.ORIENTATION, it) }, listOf(40f, 105f, 170f)),
            LayoutPanelRow(listOf(art(0), art(1), art(2)), listOf(40f, 110f, 175f)),   // wrapped pills: each line a row
            LayoutPanelRow(listOf(art(3), art(4)), listOf(30f, 100f)),
            LayoutPanelRow(listOf(art(5), art(6)), listOf(50f, 150f)),
        )
        fun move(at: LayoutPanelItem, b: NxButton) = layoutPanelMove(rows, at, b)
        assertEquals(item(LayoutSection.LAYOUT, 3), move(item(LayoutSection.LAYOUT, 2), NxButton.RIGHT))
        assertEquals(item(LayoutSection.LAYOUT, 3), move(item(LayoutSection.LAYOUT, 3), NxButton.RIGHT))   // the line's end: no wrap
        assertEquals(item(LayoutSection.LAYOUT, 0), move(item(LayoutSection.LAYOUT, 0), NxButton.LEFT))
        assertEquals(item(LayoutSection.LAYOUT, 0), move(item(LayoutSection.LAYOUT, 0), NxButton.UP))   // the first line: stays
        assertEquals(item(LayoutSection.ORIENTATION, 1), move(item(LayoutSection.LAYOUT, 2), NxButton.DOWN))   // 130: 105 is nearest
        assertEquals(item(LayoutSection.LAYOUT, 3), move(item(LayoutSection.ORIENTATION, 2), NxButton.UP))
        assertEquals(art(2), move(item(LayoutSection.ORIENTATION, 2), NxButton.DOWN))
        assertEquals(art(4), move(art(2), NxButton.DOWN))   // into the pills' next line
        assertEquals(art(5), move(art(3), NxButton.DOWN))
        assertEquals(art(6), move(art(6), NxButton.DOWN))   // the last line: stays
        assertEquals(art(1), move(art(4), NxButton.UP))
        assertEquals(art(1), move(art(1), NxButton.A))
        // Two as near: the left one.
        val tie = listOf(LayoutPanelRow(listOf(art(0)), listOf(50f)), LayoutPanelRow(listOf(art(1), art(2)), listOf(25f, 75f)))
        assertEquals(art(1), layoutPanelMove(tie, art(0), NxButton.DOWN))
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
        val tabs = listOf(GameListLayouts.all, GameListLayouts.orientations) +
            MenuCategory.entries.map(MenuTabLayouts::choices)
        for (choices in tabs) assertEquals(choices.size, choices.map { it.glyph }.toSet().size, choices.map { it.label }.toString())
    }

    @Test fun a_vertical_choice_s_glyph_keeps_its_side() {
        val byLabel = GameListLayouts.orientations.associateBy { it.label }
        assertEquals(LayoutGlyphSpec(MenuStyle.CAROUSEL, true, LayoutGlyphSide.LEFT), byLabel.getValue("Vertical left").glyph)
        assertEquals(LayoutGlyphSpec(MenuStyle.CAROUSEL, true, LayoutGlyphSide.RIGHT), byLabel.getValue("Vertical right").glyph)
        assertEquals(LayoutGlyphSpec(MenuStyle.LIST, false, LayoutGlyphSide.NONE), GameListLayouts.all.first { it.label == "List" }.glyph)
        val tab = MenuTabLayouts.choices(MenuCategory.CONSOLES).single { it.label == "Carousel, vertical" }
        assertEquals(LayoutGlyphSpec(MenuStyle.CAROUSEL, true, LayoutGlyphSide.NONE), tab.glyph)
    }

    @Test fun the_menu_is_three_wide_past_five_choices() {
        assertEquals(3, layoutMenuColumns(9))
        assertEquals(4, layoutMenuColumns(4))
        assertEquals(5, layoutMenuColumns(5))
    }

    @Test fun the_panel_scrolls_the_least_to_show_the_highlighted_item() {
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
