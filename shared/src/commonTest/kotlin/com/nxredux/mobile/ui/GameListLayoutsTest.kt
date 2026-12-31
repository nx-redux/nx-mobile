package com.nxredux.mobile.ui

import com.nxredux.mobile.settings.CarouselArt
import com.nxredux.mobile.settings.GameListArt
import com.nxredux.mobile.settings.GridArt
import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.settings.MenuOrientation
import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.settings.MenuStyles
import com.nxredux.mobile.settings.VerticalListAlignment
import com.nxredux.mobile.ui.layouts.LayoutGlyphSide
import com.nxredux.mobile.ui.layouts.LayoutGlyphSpec
import com.nxredux.mobile.ui.pad.NxButton
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GameListLayoutsTest {
    private val L = VerticalListAlignment.LEFT
    private val R = VerticalListAlignment.RIGHT

    private fun item(section: LayoutSection, i: Int) = LayoutPanelItem(section, i)

    private fun look(
        style: MenuStyle,
        orientation: MenuOrientation = MenuOrientation.HORIZONTAL,
        alignment: VerticalListAlignment = L,
        art: CarouselArt = CarouselArt.BOX3D,
        grid: GridArt = GridArt.SQUARE,
        backdrop: Boolean = true,
    ) = GameListLook(style, orientation, alignment, art, grid, backdrop)

    @Test fun page_layout_specs_map_each_category() {
        assertEquals(PageLayoutSpec.HOME, PageLayoutSpec.of(MenuCategory.HOME))
        assertEquals(PageLayoutSpec.GAME_LIST, PageLayoutSpec.of(MenuCategory.GAMES))
        assertEquals(PageLayoutSpec.CONSOLES, PageLayoutSpec.of(MenuCategory.CONSOLES))
        assertEquals(PageLayoutSpec.PLAIN, PageLayoutSpec.of(MenuCategory.COLLECTIONS))
        assertEquals(PageLayoutSpec.PLAIN, PageLayoutSpec.of(MenuCategory.TOOLS))
    }

    @Test fun spec_sections_and_shows_follow_style_capabilities_and_dual() {
        val game = PageLayoutSpec.GAME_LIST
        for (dual in listOf(false, true)) {
            assertEquals(listOf(LayoutSection.LAYOUT), game.sections(MenuStyle.MINIMAL, dual), "minimal $dual")
            for (style in listOf(MenuStyle.GRID, MenuStyle.LIST)) {
                assertEquals(listOf(LayoutSection.LAYOUT, LayoutSection.ART), game.sections(style, dual), "$style $dual")
            }
        }
        assertEquals(LayoutSection.entries - LayoutSection.BADGES, game.sections(MenuStyle.CAROUSEL, dual = false))
        // Home's List and Minimal alone have the badge switch.
        for (style in MenuStyle.entries) assertEquals(style == MenuStyle.LIST || style == MenuStyle.MINIMAL, LayoutSection.BADGES in PageLayoutSpec.HOME.sections(style), "$style")
        assertEquals(listOf(LayoutSection.LAYOUT, LayoutSection.ART, LayoutSection.BACKDROP), game.sections(MenuStyle.CAROUSEL, dual = true))
        assertTrue(game.shows(item(LayoutSection.BACKDROP, 0), MenuStyle.CAROUSEL, dual = true))
        assertFalse(game.shows(item(LayoutSection.BACKDROP, 0), MenuStyle.GRID, dual = false))
        assertFalse(game.shows(item(LayoutSection.ORIENTATION, 0), MenuStyle.CAROUSEL, dual = true))
        assertFalse(game.shows(item(LayoutSection.LAYOUT, 4), MenuStyle.LIST, dual = false))

        assertEquals(listOf(LayoutSection.LAYOUT, LayoutSection.ORIENTATION), PageLayoutSpec.CONSOLES.sections(MenuStyle.CAROUSEL, dual = false))
        assertEquals(listOf(LayoutSection.LAYOUT), PageLayoutSpec.CONSOLES.sections(MenuStyle.CAROUSEL, dual = true))
        assertEquals(listOf(LayoutSection.LAYOUT), PageLayoutSpec.CONSOLES.sections(MenuStyle.GRID, dual = false))
        assertEquals(listOf(LayoutSection.LAYOUT), PageLayoutSpec.PLAIN.sections(MenuStyle.CAROUSEL, dual = false))
    }

    @Test fun spec_values_inUse_and_stepping() {
        val spec = PageLayoutSpec.GAME_LIST
        val c = look(MenuStyle.CAROUSEL, MenuOrientation.VERTICAL, R, CarouselArt.WHEEL, GridArt.LANDSCAPE)
        assertEquals(listOf("Horizontal", "Vertical left", "Vertical right"), spec.values(LayoutSection.ORIENTATION, c))
        assertEquals(listOf("Horizontal", "Vertical"), PageLayoutSpec.CONSOLES.values(LayoutSection.ORIENTATION, c))
        assertEquals(
            listOf("3D box art", "2D box art", "Wheel", "Mix", "Square art", "Landscape art", "Portrait art"),
            spec.values(LayoutSection.ART, c),
        )
        assertEquals(listOf("3D box art", "Mix"), spec.values(LayoutSection.ART, c.copy(arts = listOf(CarouselArt.BOX3D, CarouselArt.MIX))))
        assertEquals(listOf("Square art", "Landscape art"), spec.values(LayoutSection.ART, look(MenuStyle.GRID)))
        assertEquals(GameListArt.entries.map { it.label }, spec.values(LayoutSection.ART, look(MenuStyle.LIST)))
        assertEquals(listOf("On", "Off"), spec.values(LayoutSection.BACKDROP, c))

        assertEquals(0, spec.inUse(LayoutSection.LAYOUT, c))
        assertEquals(2, spec.inUse(LayoutSection.ORIENTATION, c))
        assertEquals(0, spec.orientationIndex(MenuOrientation.HORIZONTAL, R))
        assertEquals(1, PageLayoutSpec.CONSOLES.orientationIndex(MenuOrientation.VERTICAL, R))
        assertEquals(2, spec.inUse(LayoutSection.ART, c))
        assertEquals(1, spec.inUse(LayoutSection.ART, c.copy(style = MenuStyle.GRID)))
        assertEquals(GameListArt.MIX.ordinal, spec.inUse(LayoutSection.ART, look(MenuStyle.LIST).copy(listArt = GameListArt.MIX)))
        assertEquals(0, spec.inUse(LayoutSection.BACKDROP, c))
        assertEquals(1, spec.inUse(LayoutSection.BACKDROP, c.copy(backdrop = false)))

        val end = look(MenuStyle.CAROUSEL, art = CarouselArt.PORTRAIT)
        assertEquals(0, spec.stepped(LayoutSection.ART, end, 1))
        assertEquals(5, spec.stepped(LayoutSection.ART, end, -1))
        assertEquals(1, spec.stepped(LayoutSection.BACKDROP, end, 1))
        assertEquals(1, spec.stepped(LayoutSection.BACKDROP, end, -1))
        assertEquals(0, spec.stepped(LayoutSection.ART, look(MenuStyle.GRID, grid = GridArt.LANDSCAPE), 1))
        assertEquals(2, spec.stepped(LayoutSection.ORIENTATION, end, -1))
    }

    @Test fun thePadMovesBetweenTheCellsAndTheRows() {
        val spec = PageLayoutSpec.GAME_LIST
        val sections = spec.sections(MenuStyle.CAROUSEL, dual = false)
        fun move(at: LayoutPanelItem, b: NxButton) = layoutPanelMove(sections, at, b, styleCell = 2)
        val cells = { i: Int -> item(LayoutSection.LAYOUT, i) }
        val orientation = LayoutPanelItem(LayoutSection.ORIENTATION)
        val backdrop = LayoutPanelItem(LayoutSection.BACKDROP)
        assertEquals(cells(3), move(cells(2), NxButton.RIGHT))
        assertEquals(cells(3), move(cells(3), NxButton.RIGHT))
        assertEquals(cells(0), move(cells(0), NxButton.LEFT))
        assertEquals(cells(1), move(cells(1), NxButton.UP))
        assertEquals(orientation, move(cells(1), NxButton.DOWN))
        assertEquals(cells(2), move(orientation, NxButton.UP))
        assertEquals(LayoutPanelItem(LayoutSection.ART), move(orientation, NxButton.DOWN))
        assertEquals(orientation, move(orientation, NxButton.LEFT))
        assertEquals(orientation, move(orientation, NxButton.RIGHT))
        assertEquals(backdrop, move(backdrop, NxButton.DOWN))
        assertEquals(cells(1), layoutPanelMove(spec.sections(MenuStyle.MINIMAL, false), cells(1), NxButton.DOWN, 0))
        assertEquals(cells(1), layoutPanelMove(spec.sections(MenuStyle.GRID, false), backdrop, NxButton.UP, 1))
        assertEquals(orientation, move(orientation, NxButton.A))
    }

    @Test fun theCarouselCellFollowsTheOrientationAndCapabilities() {
        fun glyph(spec: PageLayoutSpec, o: MenuOrientation, a: VerticalListAlignment, dual: Boolean = false) =
            spec.cells(look(MenuStyle.LIST, o, a), dual)[0].glyph
        assertEquals(LayoutGlyphSpec(MenuStyle.CAROUSEL, false, LayoutGlyphSide.NONE), glyph(PageLayoutSpec.GAME_LIST, MenuOrientation.HORIZONTAL, R))
        assertEquals(LayoutGlyphSpec(MenuStyle.CAROUSEL, true, LayoutGlyphSide.LEFT), glyph(PageLayoutSpec.GAME_LIST, MenuOrientation.VERTICAL, L))
        assertEquals(LayoutGlyphSpec(MenuStyle.CAROUSEL, true, LayoutGlyphSide.RIGHT), glyph(PageLayoutSpec.GAME_LIST, MenuOrientation.VERTICAL, R))
        assertEquals(LayoutGlyphSpec(MenuStyle.CAROUSEL, false, LayoutGlyphSide.NONE), glyph(PageLayoutSpec.GAME_LIST, MenuOrientation.VERTICAL, R, dual = true))
        assertEquals(LayoutGlyphSpec(MenuStyle.CAROUSEL, true, LayoutGlyphSide.NONE), glyph(PageLayoutSpec.CONSOLES, MenuOrientation.VERTICAL, R))
        assertEquals(LayoutGlyphSpec(MenuStyle.CAROUSEL, false, LayoutGlyphSide.NONE), glyph(PageLayoutSpec.PLAIN, MenuOrientation.VERTICAL, R))
        val cells = PageLayoutSpec.GAME_LIST.cells(look(MenuStyle.CAROUSEL, MenuOrientation.VERTICAL, L), dual = false)
        for (i in listOf(1, 2, 3)) assertEquals(GameListLayouts.all[i], cells[i])
    }

    @Test fun theIconDrawsTheStyleAsItsArtDrawsIt() {
        val box = GameListLayouts.inUse(MenuStyle.CAROUSEL, CarouselArt.BOX3D, MenuOrientation.VERTICAL, R, dual = false)
        assertEquals(LayoutGlyphSpec(MenuStyle.BACKDROP, true, LayoutGlyphSide.RIGHT), box.glyph)
        val card = GameListLayouts.inUse(MenuStyle.CAROUSEL, CarouselArt.SQUARE, MenuOrientation.VERTICAL, L, dual = false)
        assertEquals(LayoutGlyphSpec(MenuStyle.CAROUSEL, true, LayoutGlyphSide.LEFT), card.glyph)
        assertEquals(LayoutGlyphSpec(MenuStyle.CAROUSEL, false, LayoutGlyphSide.NONE), GameListLayouts.inUse(MenuStyle.CAROUSEL, CarouselArt.SQUARE, MenuOrientation.VERTICAL, L, dual = true).glyph)
        assertEquals(LayoutGlyphSpec(MenuStyle.LIST, false, LayoutGlyphSide.NONE), GameListLayouts.inUse(MenuStyle.LIST, CarouselArt.SQUARE, MenuOrientation.VERTICAL, L, dual = false).glyph)
    }

    @Test fun main_menu_tabs_offer_their_layouts_and_orientation() {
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
        val tabs = listOf(GameListLayouts.all, GameListLayouts.steps) + MenuCategory.entries.map(MenuTabLayouts::choices)
        for (choices in tabs) assertEquals(choices.size, choices.map { it.glyph }.toSet().size, choices.map { it.label }.toString())
    }

    @Test fun the_panel_scrolls_the_least_to_show_the_highlighted_item() {
        assertEquals(0, scrollToShow(scroll = 0, viewport = 100, top = 40, bottom = 80))
        assertEquals(60, scrollToShow(scroll = 0, viewport = 100, top = 120, bottom = 160))
        assertEquals(30, scrollToShow(scroll = 90, viewport = 100, top = 30, bottom = 70))
        assertEquals(0, scrollToShow(scroll = 0, viewport = 200, top = 0, bottom = 200))
    }
}
