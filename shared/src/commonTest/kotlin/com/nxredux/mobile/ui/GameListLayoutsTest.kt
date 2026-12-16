package com.nxredux.mobile.ui

import com.nxredux.mobile.settings.CarouselArt
import com.nxredux.mobile.settings.GameListArt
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

    private fun look(style: MenuStyle, orientation: MenuOrientation = MenuOrientation.HORIZONTAL, alignment: VerticalListAlignment = L, art: CarouselArt = CarouselArt.BOX3D, grid: GridArt = GridArt.SQUARE, backdrop: Boolean = true) =
        GameListLook(style, orientation, alignment, art, grid, backdrop)







    @Test fun theRowsListTheirValues() {
        val c = MenuStyle.CAROUSEL
        assertEquals(listOf("Carousel", "Grid", "List", "Minimal"), GameListLayouts.all.map { it.label })   // by name
        assertEquals(listOf("Horizontal", "Vertical left", "Vertical right"), GameListLayouts.values(LayoutSection.ORIENTATION, look(c)))
        assertEquals(
            listOf("3D box art", "2D box art", "Wheel", "Mix", "Square art", "Landscape art", "Portrait art"),
            GameListLayouts.values(LayoutSection.ART, look(c)),
        )
        // An art type not fetched is not offered: only the look's own list.
        assertEquals(listOf("3D box art", "Mix"), GameListLayouts.values(LayoutSection.ART, look(c).copy(arts = listOf(CarouselArt.BOX3D, CarouselArt.MIX))))
        assertEquals(listOf("Square art", "Landscape art"), GameListLayouts.values(LayoutSection.ART, look(MenuStyle.GRID)))   // the Grid's own
        assertEquals(listOf("On", "Off"), GameListLayouts.values(LayoutSection.BACKDROP, look(c)))
        assertEquals(listOf("Layout", "Orientation", "Art type", "Backdrop"), LayoutSection.entries.map { it.label })
    }

    // A Carousel's rows: Orientation (not on two screens), Art type, Backdrop; the Grid's Art type; none for the rest.
    @Test fun eachStyleShowsItsRowsAndTwoScreensNoOrientation() {
        for (dual in listOf(false, true)) assertEquals(listOf(LayoutSection.LAYOUT), GameListLayouts.sections(MenuStyle.MINIMAL, dual), "minimal $dual")
        for (style in listOf(MenuStyle.GRID, MenuStyle.LIST)) {
            for (dual in listOf(false, true)) assertEquals(listOf(LayoutSection.LAYOUT, LayoutSection.ART), GameListLayouts.sections(style, dual), "$style $dual")
        }
        assertEquals(GameListArt.entries.map { it.label }, GameListLayouts.values(LayoutSection.ART, look(MenuStyle.LIST)))
        assertEquals(GameListArt.MIX.ordinal, GameListLayouts.inUse(LayoutSection.ART, look(MenuStyle.LIST).copy(listArt = GameListArt.MIX)))
        assertEquals(LayoutSection.entries, GameListLayouts.sections(MenuStyle.CAROUSEL, dual = false))
        assertEquals(listOf(LayoutSection.LAYOUT, LayoutSection.ART, LayoutSection.BACKDROP), GameListLayouts.sections(MenuStyle.CAROUSEL, dual = true))
        assertTrue(GameListLayouts.shows(item(LayoutSection.BACKDROP, 0), MenuStyle.CAROUSEL, dual = true))
        assertFalse(GameListLayouts.shows(item(LayoutSection.BACKDROP, 0), MenuStyle.GRID, dual = false))
        assertFalse(GameListLayouts.shows(item(LayoutSection.ORIENTATION, 0), MenuStyle.CAROUSEL, dual = true))
        assertFalse(GameListLayouts.shows(item(LayoutSection.LAYOUT, 4), MenuStyle.LIST, dual = false))
    }

    @Test fun theValueInUseIgnoresWhatItsStyleDoesNotUse() {
        assertEquals(2, GameListLayouts.styleIndex(MenuStyle.LIST))
        assertEquals(0, GameListLayouts.styleIndex(MenuStyle.CAROUSEL))
        assertEquals(3, GameListLayouts.styleIndex(MenuStyle.MINIMAL))
        assertEquals(0, GameListLayouts.orientationIndex(MenuOrientation.HORIZONTAL, R))   // a row has no side
        assertEquals(1, GameListLayouts.orientationIndex(MenuOrientation.VERTICAL, L))
        assertEquals(2, GameListLayouts.orientationIndex(MenuOrientation.VERTICAL, R))
        assertEquals(4, GameListLayouts.artIndex(CarouselArt.SQUARE))
        val c = look(MenuStyle.CAROUSEL, MenuOrientation.VERTICAL, R, CarouselArt.WHEEL, GridArt.LANDSCAPE)
        assertEquals(0, GameListLayouts.inUse(LayoutSection.LAYOUT, c))
        assertEquals(2, GameListLayouts.inUse(LayoutSection.ORIENTATION, c))
        assertEquals(2, GameListLayouts.inUse(LayoutSection.ART, c))   // the Carousel's
        assertEquals(1, GameListLayouts.inUse(LayoutSection.ART, c.copy(style = MenuStyle.GRID)))   // the Grid's
        assertEquals(0, GameListLayouts.inUse(LayoutSection.BACKDROP, c))   // On
        assertEquals(1, GameListLayouts.inUse(LayoutSection.BACKDROP, c.copy(backdrop = false)))
    }

    // LEFT and RIGHT step a value, wrapping at the ends.
    @Test fun aValueStepsAndWraps() {
        val c = look(MenuStyle.CAROUSEL, art = CarouselArt.PORTRAIT)
        assertEquals(0, GameListLayouts.stepped(LayoutSection.ART, c, 1))
        assertEquals(5, GameListLayouts.stepped(LayoutSection.ART, c, -1))
        assertEquals(1, GameListLayouts.stepped(LayoutSection.BACKDROP, c, 1))
        assertEquals(1, GameListLayouts.stepped(LayoutSection.BACKDROP, c, -1))
        assertEquals(0, GameListLayouts.stepped(LayoutSection.ART, look(MenuStyle.GRID, grid = GridArt.LANDSCAPE), 1))   // the Grid's two
        assertEquals(2, GameListLayouts.stepped(LayoutSection.ORIENTATION, c, -1))
    }

    // The pad: LEFT and RIGHT along the style cells, UP and DOWN between the cells and the rows,
    // back up onto the style in use.
    @Test fun thePadMovesBetweenTheCellsAndTheRows() {
        val sections = GameListLayouts.sections(MenuStyle.CAROUSEL, dual = false)
        fun move(at: LayoutPanelItem, b: NxButton) = layoutPanelMove(sections, at, b, styleCell = 2)
        val cells = { i: Int -> item(LayoutSection.LAYOUT, i) }
        val orientation = LayoutPanelItem(LayoutSection.ORIENTATION)
        val backdrop = LayoutPanelItem(LayoutSection.BACKDROP)
        assertEquals(cells(3), move(cells(2), NxButton.RIGHT))
        assertEquals(cells(3), move(cells(3), NxButton.RIGHT))   // the line's end: no wrap
        assertEquals(cells(0), move(cells(0), NxButton.LEFT))
        assertEquals(cells(1), move(cells(1), NxButton.UP))   // the top: stays
        assertEquals(orientation, move(cells(1), NxButton.DOWN))
        assertEquals(cells(2), move(orientation, NxButton.UP))   // onto the style in use
        assertEquals(LayoutPanelItem(LayoutSection.ART), move(orientation, NxButton.DOWN))
        assertEquals(orientation, move(orientation, NxButton.LEFT))   // a value row's LEFT and RIGHT step its value, not the pad
        assertEquals(orientation, move(orientation, NxButton.RIGHT))
        assertEquals(backdrop, move(backdrop, NxButton.DOWN))   // the bottom: stays
        assertEquals(cells(1), layoutPanelMove(GameListLayouts.sections(MenuStyle.MINIMAL, false), cells(1), NxButton.DOWN, 0))   // no rows: stays
        assertEquals(cells(1), layoutPanelMove(GameListLayouts.sections(MenuStyle.GRID, false), backdrop, NxButton.UP, 1))   // gone: the style in use
        assertEquals(orientation, move(orientation, NxButton.A))
    }

    // The Carousel's cell draws the Orientation row's value (across on two screens); the other cells keep theirs.
    @Test fun theCarouselCellFollowsTheOrientation() {
        fun glyph(o: MenuOrientation, a: VerticalListAlignment, dual: Boolean = false) = GameListLayouts.cell(0, look(MenuStyle.LIST, o, a), dual).glyph
        assertEquals(LayoutGlyphSpec(MenuStyle.CAROUSEL, false, LayoutGlyphSide.NONE), glyph(MenuOrientation.HORIZONTAL, R))
        assertEquals(LayoutGlyphSpec(MenuStyle.CAROUSEL, true, LayoutGlyphSide.LEFT), glyph(MenuOrientation.VERTICAL, L))
        assertEquals(LayoutGlyphSpec(MenuStyle.CAROUSEL, true, LayoutGlyphSide.RIGHT), glyph(MenuOrientation.VERTICAL, R))
        assertEquals(LayoutGlyphSpec(MenuStyle.CAROUSEL, false, LayoutGlyphSide.NONE), glyph(MenuOrientation.VERTICAL, R, dual = true))
        for (i in listOf(1, 2, 3)) assertEquals(GameListLayouts.all[i], GameListLayouts.cell(i, look(MenuStyle.CAROUSEL, MenuOrientation.VERTICAL, L), dual = false))
    }

    @Test fun aValueRowIsBrightOnlyWhileFocused() {
        val c = NxColors()
        assertEquals(c.main, layoutValueInk(c, focused = true))
        assertEquals(c.hint, layoutValueInk(c, focused = false))
        assertEquals(c.main, layoutArrowInk(c, focused = true))
        assertEquals(c.inkIdle, layoutArrowInk(c, focused = false))
        assertEquals(c.accent.copy(alpha = 0.14f), layoutRowPlate(c, focused = true))
        assertEquals(androidx.compose.ui.graphics.Color.Transparent, layoutRowPlate(c, focused = false))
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
        // Consoles turns its Carousel on end, Home on either side; Collections and Tools offer the four across.
        assertEquals(listOf("Carousel", "Carousel, vertical", "Grid", "List", "Minimal"), MenuTabLayouts.choices(MenuCategory.CONSOLES).map { it.label })
        assertEquals(
            listOf("Carousel", "Carousel, vertical left", "Carousel, vertical right", "Grid", "List", "Minimal"),
            MenuTabLayouts.choices(MenuCategory.HOME).map { it.label },
        )
        for (c in listOf(MenuCategory.COLLECTIONS, MenuCategory.TOOLS)) {
            assertEquals(listOf("Carousel", "Grid", "List", "Minimal"), MenuTabLayouts.choices(c).map { it.label }, "$c")
        }
        assertEquals(emptyList(), MenuTabLayouts.choices(MenuCategory.APPS))
        assertEquals(emptyList(), MenuTabLayouts.choices(MenuCategory.GAMES))

        assertEquals(4, MenuTabLayouts.indexOf(MenuCategory.HOME, MenuStyle.LIST, MenuOrientation.VERTICAL))
        assertEquals(1, MenuTabLayouts.indexOf(MenuCategory.HOME, MenuStyle.CAROUSEL, MenuOrientation.VERTICAL, VerticalListAlignment.LEFT))
        assertEquals(2, MenuTabLayouts.indexOf(MenuCategory.HOME, MenuStyle.CAROUSEL, MenuOrientation.VERTICAL, VerticalListAlignment.RIGHT))
        assertEquals(5, MenuTabLayouts.indexOf(MenuCategory.HOME, MenuStyle.MINIMAL, MenuOrientation.HORIZONTAL))
        assertEquals(0, MenuTabLayouts.indexOf(MenuCategory.CONSOLES, MenuStyle.CAROUSEL, MenuOrientation.HORIZONTAL))
        assertEquals(1, MenuTabLayouts.indexOf(MenuCategory.CONSOLES, MenuStyle.CAROUSEL, MenuOrientation.VERTICAL))
        assertEquals(3, MenuTabLayouts.indexOf(MenuCategory.TOOLS, MenuStyle.MINIMAL, MenuOrientation.VERTICAL))
        assertEquals(0, MenuTabLayouts.indexOf(MenuCategory.COLLECTIONS, MenuStyle.CAROUSEL, MenuOrientation.VERTICAL))
    }

    // A main menu tab's Layout panel: the four styles everywhere, Consoles' Carousel cell drawn in its orientation and
    // its Orientation row under the Carousel only.
    @Test fun main_menu_panels_show_four_styles_and_consoles_orientation() {
        for (c in listOf(MenuCategory.HOME, MenuCategory.CONSOLES, MenuCategory.COLLECTIONS, MenuCategory.TOOLS)) {
            assertEquals(listOf("Carousel", "Grid", "List", "Minimal"), MenuTabLayouts.cells(c, MenuOrientation.HORIZONTAL).map { it.label }, "$c")
            // Home's Grid and List have Home's own Art type; the other tabs' Grid none.
            val art = if (c == MenuCategory.HOME) listOf(LayoutSection.LAYOUT, LayoutSection.ART) else listOf(LayoutSection.LAYOUT)
            assertEquals(art, MenuTabLayouts.sections(c, MenuStyle.GRID), "$c")
        }
        assertEquals(listOf(LayoutSection.LAYOUT, LayoutSection.ART), MenuTabLayouts.sections(MenuCategory.HOME, MenuStyle.LIST))
        assertEquals(MenuOrientation.VERTICAL, MenuTabLayouts.cells(MenuCategory.CONSOLES, MenuOrientation.VERTICAL)[0].orientation)
        assertEquals(MenuOrientation.VERTICAL, MenuTabLayouts.cells(MenuCategory.HOME, MenuOrientation.VERTICAL)[0].orientation)
        assertEquals(MenuOrientation.HORIZONTAL, MenuTabLayouts.cells(MenuCategory.TOOLS, MenuOrientation.VERTICAL)[0].orientation)
        assertEquals(listOf(LayoutSection.LAYOUT, LayoutSection.ORIENTATION), MenuTabLayouts.sections(MenuCategory.CONSOLES, MenuStyle.CAROUSEL))
        assertEquals(listOf(LayoutSection.LAYOUT, LayoutSection.ORIENTATION, LayoutSection.ART, LayoutSection.BACKDROP), MenuTabLayouts.sections(MenuCategory.HOME, MenuStyle.CAROUSEL))
        assertEquals(listOf("Horizontal", "Vertical"), MenuTabLayouts.orientations.map { it.label })
        assertEquals(0, MenuTabLayouts.styleIndex(MenuStyle.CAROUSEL))
    }

    // A vertical orientation stored for Collections or Tools (from before) reads as horizontal; Consoles and Home keep theirs.
    // Home turns to either side as the game lists do; Consoles only stands on end. Its Carousel cell shows the side.
    @Test fun home_orientation_offers_vertical_left_and_right() {
        assertEquals(listOf("Horizontal", "Vertical left", "Vertical right"), MenuTabLayouts.orientationsOf(MenuCategory.HOME).map { it.label })
        assertEquals(listOf("Horizontal", "Vertical"), MenuTabLayouts.orientationsOf(MenuCategory.CONSOLES).map { it.label })
        assertEquals(2, MenuTabLayouts.orientationIndex(MenuCategory.HOME, MenuOrientation.VERTICAL, VerticalListAlignment.RIGHT))
        assertEquals(0, MenuTabLayouts.orientationIndex(MenuCategory.HOME, MenuOrientation.HORIZONTAL, VerticalListAlignment.RIGHT))
        assertEquals(1, MenuTabLayouts.orientationIndex(MenuCategory.CONSOLES, MenuOrientation.VERTICAL, VerticalListAlignment.RIGHT))
        val home = MenuTabLayouts.cells(MenuCategory.HOME, MenuOrientation.VERTICAL, VerticalListAlignment.RIGHT).first { it.style == MenuStyle.CAROUSEL }
        assertEquals(VerticalListAlignment.RIGHT, home.alignment)
        val consoles = MenuTabLayouts.cells(MenuCategory.CONSOLES, MenuOrientation.VERTICAL, VerticalListAlignment.RIGHT).first { it.style == MenuStyle.CAROUSEL }
        assertEquals(null, consoles.alignment)
    }

    @Test fun only_consoles_and_home_keep_a_vertical_carousel() {
        val stored = MenuCategory.entries.associateWith { MenuOrientation.VERTICAL }
        for (c in listOf(MenuCategory.CONSOLES, MenuCategory.HOME)) {
            assertEquals(MenuOrientation.VERTICAL, MenuStyles.orientationOf(stored, c), "$c")
            assertTrue(MenuStyles.tabTurns(c), "$c")
        }
        for (c in listOf(MenuCategory.COLLECTIONS, MenuCategory.TOOLS)) {
            assertEquals(MenuOrientation.HORIZONTAL, MenuStyles.orientationOf(stored, c), "$c")
            assertFalse(MenuStyles.tabTurns(c), "$c")
        }
    }
    // SELECT + Left / Right on a game list: the Carousel across and on end on either side, then the other styles; where
    // only a row is drawn (two screens) none on end.
    @Test fun the_game_lists_steps_turn_the_carousel_both_sides() {
        assertEquals(
            listOf("Carousel", "Carousel, vertical left", "Carousel, vertical right", "Grid", "List", "Minimal"),
            GameListLayouts.steps.map { it.label },
        )
        assertEquals(2, GameListLayouts.stepIndex(MenuStyle.CAROUSEL, MenuOrientation.VERTICAL, VerticalListAlignment.RIGHT))
        assertEquals(3, GameListLayouts.stepIndex(MenuStyle.GRID, MenuOrientation.VERTICAL, VerticalListAlignment.RIGHT))
        assertEquals(GameListLayouts.all, stepChoices(GameListLayouts.steps, across = true))
    }

    @Test fun every_tab_s_choices_have_distinct_glyphs() {
        val tabs = listOf(GameListLayouts.all, GameListLayouts.steps) +
            MenuCategory.entries.map(MenuTabLayouts::choices)
        for (choices in tabs) assertEquals(choices.size, choices.map { it.glyph }.toSet().size, choices.map { it.label }.toString())
    }


    @Test fun the_panel_scrolls_the_least_to_show_the_highlighted_item() {
        assertEquals(0, scrollToShow(scroll = 0, viewport = 100, top = 40, bottom = 80))   // in view: untouched
        assertEquals(60, scrollToShow(scroll = 0, viewport = 100, top = 120, bottom = 160))   // below: its bottom at the window's
        assertEquals(30, scrollToShow(scroll = 90, viewport = 100, top = 30, bottom = 70))   // above: its top at the window's
        assertEquals(0, scrollToShow(scroll = 0, viewport = 200, top = 0, bottom = 200))   // exactly fitting
    }

    @Test fun theLayoutInUseIsTheBrightGlyph() {
        val c = NxColors()
        assertEquals(c.main, layoutGlyphInk(c, lit = false, inUse = true))
        assertEquals(c.inkIdle, layoutGlyphInk(c, lit = false, inUse = false))
        // The pad's cell is on the accent, in use or not.
        assertEquals(c.onAccent, layoutGlyphInk(c, lit = true, inUse = true))
        assertEquals(c.onAccent, layoutGlyphInk(c, lit = true, inUse = false))
    }

    @Test fun theWordInUseIsInkTheRestHintGrey() {
        val c = NxColors()
        assertEquals(c.main, layoutWordInk(c, lit = false, inUse = true))
        assertEquals(c.hint, layoutWordInk(c, lit = false, inUse = false))
        assertEquals(c.onAccent, layoutWordInk(c, lit = true, inUse = false))
    }
}
