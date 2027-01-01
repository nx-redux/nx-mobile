package com.nxredux.mobile.ui

import com.nxredux.mobile.cheats.db.*
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.settings.BackdropArt
import com.nxredux.mobile.settings.CarouselArt
import com.nxredux.mobile.settings.GameListArt
import com.nxredux.mobile.settings.GridArt
import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.settings.MenuOrientation
import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.settings.MenuStyles
import com.nxredux.mobile.settings.VerticalListAlignment
import com.nxredux.mobile.storage.Recent
import com.nxredux.mobile.ui.pad.NxButton
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.CoroutineScope

/** A game list's layout: the style and orientation a screen draws in, the art types, and the layout panel. */
@OptIn(ExperimentalCoroutinesApi::class)
class AppStateGameListLayoutTest : AppStateRig() {
    // Dual screen: the top screen has the game's details, so a game list never draws a vertical Carousel or Backdrop.
    @Test fun a_dual_screen_game_list_draws_a_vertical_carousel_or_backdrop_across() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = stateWithTools(FakeCheatDbPlatform(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)), settings)
        state.onConsoles()
        settings.gameListStyle = MenuStyle.CAROUSEL; settings.carouselArt = CarouselArt.WHEEL
        settings.gameListOrientation = MenuOrientation.VERTICAL
        state.openSelected()
        val list = assertIs<Screen.Games>(state.screen.value)
        assertEquals(MenuStyle.BACKDROP, state.styleOf(list))
        assertEquals(MenuOrientation.VERTICAL, state.orientationOf(list))
        state.onDualMenu(true)
        assertEquals(MenuStyle.BACKDROP, state.styleOf(list))
        assertEquals(MenuOrientation.HORIZONTAL, state.orientationOf(list))
        settings.gameListStyle = MenuStyle.CAROUSEL
        assertEquals(MenuOrientation.HORIZONTAL, state.orientationOf(list))
        settings.gameListStyle = MenuStyle.GRID
        assertEquals(MenuStyle.GRID, state.styleOf(list))
        settings.gameListStyle = MenuStyle.CAROUSEL
        assertEquals(MenuStyle.BACKDROP, state.styleOf(list))
        assertEquals(MenuStyle.LIST, state.styleOf(Screen.Systems(emptyList())))   // the main menu tabs are not game lists
        state.onDualMenu(false)
        assertEquals(MenuStyle.BACKDROP, state.styleOf(list))   // the saved layout was never changed
        assertEquals(MenuOrientation.VERTICAL, state.orientationOf(list))
        assertEquals(MenuStyle.CAROUSEL, settings.gameListStyle)
        assertEquals(CarouselArt.WHEEL, settings.carouselArt)
        assertEquals(MenuOrientation.VERTICAL, settings.gameListOrientation)
    }

    @Test fun dual_screen_layouts_hide_the_vertical_carousel_and_backdrop_for_game_lists() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        fun row(kind: SettingsKind) = state.layoutsRows().firstOrNull { it.kind == kind }
        for (dual in listOf(false, true)) for (art in listOf(CarouselArt.SQUARE, CarouselArt.BOX3D)) for (style in MenuStyles.GAME_LIST_STYLES) for (o in MenuOrientation.entries) {
            state.onDualMenu(dual)
            settings.gameListStyle = style; settings.carouselArt = art; settings.gameListOrientation = o
            state.openSettings(SettingsSection.LAYOUT_GAMES_TAB)
            val shown = MenuStyles.drawnGameListStyle(style, art)
            val turns = !dual && MenuStyles.hasOrientation(shown)
            assertEquals(turns, row(SettingsKind.GAME_LIST_ORIENTATION) != null, "dual=$dual $style $o")
            assertEquals(menuStyleLabel(style), row(SettingsKind.GAME_LIST_STYLE)?.secondary, "dual=$dual $style $o")
            assertEquals(style, settings.gameListStyle); assertEquals(o, settings.gameListOrientation)   // showing never saves
        }
        // Stepping the layout in dual: Grid, Carousel, Minimal.
        state.onDualMenu(true)
        settings.gameListStyle = MenuStyle.GRID
        state.openSettings(SettingsSection.LAYOUT_GAMES_TAB)
        state.select(state.layoutsRows().indexOfFirst { it.kind == SettingsKind.GAME_LIST_STYLE }); state.padStep(NxButton.RIGHT)
        assertEquals(MenuStyle.CAROUSEL, settings.gameListStyle)
        state.padStep(NxButton.RIGHT)
        assertEquals(MenuStyle.MINIMAL, settings.gameListStyle)
        settings.gameListStyle = MenuStyle.CAROUSEL
        state.openSettings(SettingsSection.LAYOUT_GAMES_TAB)
        state.select(state.layoutsRows().indexOfFirst { it.kind == SettingsKind.GAME_LIST_STYLE }); state.padStep(NxButton.RIGHT)
        assertEquals(MenuStyle.MINIMAL, settings.gameListStyle)
        // On one screen as well.
        state.onDualMenu(false)
        settings.gameListStyle = MenuStyle.CAROUSEL
        state.openSettings(SettingsSection.LAYOUT_GAMES_TAB)
        state.select(state.layoutsRows().indexOfFirst { it.kind == SettingsKind.GAME_LIST_STYLE }); state.padStep(NxButton.RIGHT)
        assertEquals(MenuStyle.MINIMAL, settings.gameListStyle)
    }

    @Test fun the_dual_screen_layout_panel_has_no_orientation_section() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { gameListStyle = MenuStyle.CAROUSEL; gameListOrientation = MenuOrientation.VERTICAL }
        val state = searchState(settings)
        state.onDualMenu(true)
        state.openSystem(assertIs<Screen.Systems>(state.screen.value).systems.first { it.tag == "SFC" })
        state.toggleLayoutMenu()
        val panel = { assertIs<Screen.Games>(state.screen.value).layoutMenu }
        assertEquals(LayoutPanelItem(LayoutSection.LAYOUT, 0), panel())   // Carousel
        state.onButton(NxButton.DOWN)
        assertEquals(LayoutPanelItem(LayoutSection.ART), panel())          // straight to the art types, no orientation
        state.stepLayoutRow(LayoutSection.ART, CarouselArt.SQUARE.ordinal)
        assertEquals(CarouselArt.SQUARE, settings.carouselArt)
        assertEquals(MenuOrientation.VERTICAL, settings.gameListOrientation)    // the stored one is kept for one screen
        assertEquals(LayoutPanelItem(LayoutSection.ART), panel())   // still open, on the row
        state.stepLayoutRow(LayoutSection.ORIENTATION, 1)                    // not shown on two screens: nothing
        assertEquals(MenuOrientation.VERTICAL, settings.gameListOrientation)
        state.onButton(NxButton.B)
        assertNull(panel())
    }

    // A Carousel's Backdrop row: On and Off, last; a step sets it at once with the panel open. The Grid has none.
    @Test fun the_layout_panel_turns_the_carousel_backdrop_on_and_off() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { gameListStyle = MenuStyle.CAROUSEL; gameListOrientation = MenuOrientation.HORIZONTAL }
        val state = searchState(settings)
        state.openSystem(assertIs<Screen.Systems>(state.screen.value).systems.first { it.tag == "SFC" })
        val panel = { assertIs<Screen.Games>(state.screen.value).layoutMenu }
        val backdrop = LayoutPanelItem(LayoutSection.BACKDROP)
        state.toggleLayoutMenu()
        repeat(3) { state.onButton(NxButton.DOWN) }   // Orientation, Art type, Backdrop
        assertEquals(backdrop, panel())
        state.onButton(NxButton.RIGHT)
        assertFalse(settings.gameListBackdrop); assertFalse(state.artLayout.value.picture)
        assertEquals(backdrop, panel())   // still open
        state.onButton(NxButton.RIGHT)   // wraps to On
        assertTrue(settings.gameListBackdrop); assertTrue(state.artLayout.value.picture)
        state.pickLayoutItem(LayoutPanelItem(LayoutSection.LAYOUT, 1))   // Grid: no Backdrop row
        state.stepLayoutRow(LayoutSection.BACKDROP, 1)
        assertTrue(settings.gameListBackdrop)
        assertEquals(LayoutPanelItem(LayoutSection.LAYOUT, 1), panel())
        // Two screens keep it.
        state.pickLayoutItem(LayoutPanelItem(LayoutSection.LAYOUT, 0))
        state.onDualMenu(true)   // closes the panel: its rows differ there
        state.toggleLayoutMenu()
        state.stepLayoutRow(LayoutSection.BACKDROP, 1)
        assertFalse(settings.gameListBackdrop)
        assertEquals(backdrop, panel())
    }

    // SELECT + Left / Right: the page's previous or next layout as its Layout dropdown lists them, wrapping, the new one
    // named in a notice; a main menu tab's for that tab, a game list's for every game list, with the Layout icon hidden too.
    @Test fun select_left_right_steps_the_layout() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = searchState(settings)
        val cat = assertNotNull(assertIs<Screen.Systems>(state.screen.value).category)
        val tab = MenuTabLayouts.choices(cat)
        val from = MenuTabLayouts.indexOf(cat, MenuStyles.styleOf(settings.menuStyles, cat), MenuStyles.orientationOf(settings.menuOrientations, cat))
        val picks = state.layoutPicks.value
        state.stepLayout(1)
        assertEquals(picks + 1, state.layoutPicks.value)   // the page redraws though the screen is as it was
        val next = tab[(from + 1) % tab.size]
        assertEquals(next.style, MenuStyles.styleOf(settings.menuStyles, cat))
        assertEquals("Layout: ${next.label}", state.notice.value)
        state.stepLayout(-1)
        assertEquals(tab[from].style, MenuStyles.styleOf(settings.menuStyles, cat))
        repeat(tab.size) { state.stepLayout(1) }
        assertEquals(tab[from].style, MenuStyles.styleOf(settings.menuStyles, cat))   // round to where it started
        state.openSystem(assertIs<Screen.Systems>(state.screen.value).systems.first { it.tag == "SFC" })
        val lists = GameListLayouts.steps
        val at = GameListLayouts.stepIndex(settings.gameListStyle, settings.gameListOrientation, settings.gameListVerticalAlignment)
        state.stepLayout(-1)
        val prev = lists[(at - 1).mod(lists.size)]
        assertEquals(prev.style, settings.gameListStyle)
        assertEquals("Layout: ${prev.label}", state.notice.value)
        state.toggleLayoutMenu()                                    // the dropdown open: its own keys, no step
        state.stepLayout(1)
        assertEquals(prev.style, settings.gameListStyle)
        state.toggleLayoutMenu()
        settings.gameListLayoutOptions = false                      // the Layout icon hidden: the shortcut still steps
        state.stepLayout(1)
        assertEquals(lists[at].style, settings.gameListStyle)
    }

    // SELECT + Left / Right turns a Carousel on end on either side, Home's and the game lists', before the next style.
    @Test fun select_right_turns_the_carousel_on_end_on_either_side() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = searchState(settings)
        settings.menuStyles = settings.menuStyles + (MenuCategory.HOME to MenuStyle.CAROUSEL)
        settings.menuOrientations = settings.menuOrientations + (MenuCategory.HOME to MenuOrientation.HORIZONTAL)
        state.stepLayout(1)
        assertEquals(MenuOrientation.VERTICAL, MenuStyles.orientationOf(settings.menuOrientations, MenuCategory.HOME))
        assertEquals(VerticalListAlignment.LEFT, settings.homeCarouselAlignment)
        state.stepLayout(1)
        assertEquals(VerticalListAlignment.RIGHT, settings.homeCarouselAlignment)
        assertEquals("Layout: Carousel, vertical right", state.notice.value)
        state.stepLayout(1)
        assertEquals(MenuStyle.GRID, MenuStyles.styleOf(settings.menuStyles, MenuCategory.HOME))
        state.openSystem(assertIs<Screen.Systems>(state.screen.value).systems.first { it.tag == "SFC" })
        settings.gameListStyle = MenuStyle.CAROUSEL
        settings.gameListOrientation = MenuOrientation.HORIZONTAL
        state.stepLayout(1)
        assertEquals(MenuOrientation.VERTICAL, settings.gameListOrientation)
        assertEquals(VerticalListAlignment.LEFT, settings.gameListVerticalAlignment)
        state.stepLayout(1)
        assertEquals(VerticalListAlignment.RIGHT, settings.gameListVerticalAlignment)
        state.stepLayout(1)
        assertEquals(MenuStyle.GRID, settings.gameListStyle)
    }

    // On two screens a Carousel only runs across: SELECT + Left / Right skips the stood-on-end steps and keeps the stored
    // orientation and side for when it can turn again.
    @Test fun select_right_on_two_screens_keeps_the_stored_vertical_side() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply {
            gameListStyle = MenuStyle.MINIMAL; gameListOrientation = MenuOrientation.VERTICAL; gameListVerticalAlignment = VerticalListAlignment.RIGHT
        }
        val state = searchState(settings)
        state.openSystem(assertIs<Screen.Systems>(state.screen.value).systems.first { it.tag == "SFC" })
        state.onDualMenu(true)
        state.stepLayout(1)
        assertEquals(MenuStyle.CAROUSEL, settings.gameListStyle)
        assertEquals("Layout: Carousel", state.notice.value)
        state.stepLayout(1)
        assertEquals(MenuStyle.GRID, settings.gameListStyle)
        assertEquals(MenuOrientation.VERTICAL, settings.gameListOrientation)
        assertEquals(VerticalListAlignment.RIGHT, settings.gameListVerticalAlignment)
    }

    @Test fun style_of_follows_the_screen() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = stateWithTools(FakeCheatDbPlatform(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)), settings)
        state.onConsoles()
        settings.gameListStyle = MenuStyle.GRID
        state.openSelected()
        assertEquals(settings.gameListStyle, state.styleOf(assertIs<Screen.Games>(state.screen.value)))
        settings.menuStyles = MenuCategory.entries.associateWith { MenuStyle.GRID }
        assertEquals(MenuStyle.LIST, state.styleOf(Screen.Systems(emptyList())))   // no category: List
    }

    @Test fun game_lists_are_drawn_in_the_game_list_style() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { gameListStyle = MenuStyle.LIST }
        val state = state(settings)
        assertEquals(MenuStyle.LIST, state.styleOf(Screen.Games(ListSource.Recent, emptyList())))
    }

    @Test fun orientation_of_screens_is_vertical_only_for_carousel_and_backdrop() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply {
            menuOrientations = MenuCategory.entries.associateWith { MenuOrientation.VERTICAL }
            gameListOrientation = MenuOrientation.VERTICAL
            menuStyles = LIST_TABS + mapOf(MenuCategory.CONSOLES to MenuStyle.GRID)
        }
        val state = state(settings)
        val consoles = Screen.Systems(listOf(MenuTab(MenuCategory.CONSOLES, emptyList())))
        assertEquals(MenuOrientation.HORIZONTAL, state.orientationOf(consoles))
        settings.menuStyles = LIST_TABS + mapOf(MenuCategory.CONSOLES to MenuStyle.CAROUSEL)
        assertEquals(MenuOrientation.VERTICAL, state.orientationOf(consoles))
        assertEquals(MenuOrientation.HORIZONTAL, state.orientationOf(Screen.Systems(listOf(MenuTab(MenuCategory.HOME, emptyList())))))
        assertEquals(MenuOrientation.HORIZONTAL, state.orientationOf(Screen.Systems(emptyList())))
        val games = Screen.Games(ListSource.Recent, emptyList())
        settings.gameListStyle = MenuStyle.GRID
        assertEquals(MenuOrientation.HORIZONTAL, state.orientationOf(games))
        settings.gameListStyle = MenuStyle.LIST
        assertEquals(MenuOrientation.HORIZONTAL, state.orientationOf(games))
        settings.gameListStyle = MenuStyle.CAROUSEL
        assertEquals(MenuOrientation.VERTICAL, state.orientationOf(games))
        settings.gameListStyle = MenuStyle.CAROUSEL; settings.carouselArt = CarouselArt.WHEEL
        assertEquals(MenuOrientation.VERTICAL, state.orientationOf(games))
        assertEquals(MenuOrientation.HORIZONTAL, state.orientationOf(Screen.Loading))
    }

    // The Layout panel sets the game list style for every game list at once; a Carousel's Orientation, Art type and
    // Value rows step with LEFT and RIGHT at once (an exception to Settings' A first), A steps forward, UP and DOWN move freely.
    @Test fun the_layout_panel_applies_each_pick_and_stays_open() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { gameListStyle = MenuStyle.LIST; gameListOrientation = MenuOrientation.HORIZONTAL }
        val state = searchState(settings)
        state.openSystem(assertIs<Screen.Systems>(state.screen.value).systems.first { it.tag == "SFC" })
        state.onButton(NxButton.DOWN)
        val row = state.selection.value.index
        val panel = { assertIs<Screen.Games>(state.screen.value).layoutMenu }
        fun cell(i: Int) = LayoutPanelItem(LayoutSection.LAYOUT, i)
        val orientation = LayoutPanelItem(LayoutSection.ORIENTATION)
        val art = LayoutPanelItem(LayoutSection.ART)
        val backdrop = LayoutPanelItem(LayoutSection.BACKDROP)
        state.toggleLayoutMenu()
        assertEquals(cell(2), panel())
        state.onButton(NxButton.UP)
        assertEquals(cell(2), panel())
        state.onButton(NxButton.DOWN)   // List: its own Art type row
        assertEquals(art, panel())
        state.onButton(NxButton.RIGHT)   // Mix, at once, into the stored List art and the art flow
        assertEquals(GameListArt.MIX, settings.gameListArt)
        assertEquals(GameListArt.MIX, state.artLayout.value.list)
        assertEquals(CarouselArt.BOX3D, settings.carouselArt)
        state.stepLayoutRow(LayoutSection.ART, -1)
        assertEquals(GameListArt.SCREENSHOT, settings.gameListArt)
        assertEquals(GameListArt.SCREENSHOT, state.artLayout.value.list)
        state.onButton(NxButton.UP)
        assertEquals(cell(2), panel())
        repeat(2) { state.onButton(NxButton.LEFT) }
        state.onButton(NxButton.A)   // Carousel applies at once
        assertEquals(MenuStyle.CAROUSEL, settings.gameListStyle)
        assertEquals(cell(0), panel())
        state.onButton(NxButton.DOWN)
        assertEquals(orientation, panel())
        state.onButton(NxButton.RIGHT)   // Vertical left, at once, no A first
        assertEquals(orientation, panel())
        assertEquals(MenuOrientation.VERTICAL, settings.gameListOrientation)
        assertEquals(VerticalListAlignment.LEFT, settings.gameListVerticalAlignment)
        assertEquals(MenuOrientation.VERTICAL, state.currentOrientation())
        state.onButton(NxButton.A)   // A steps the value forward
        assertEquals(MenuOrientation.VERTICAL, settings.gameListOrientation)
        assertEquals(VerticalListAlignment.RIGHT, settings.gameListVerticalAlignment)
        assertEquals(orientation, panel())
        state.onButton(NxButton.DOWN)   // UP and DOWN are never blocked
        assertEquals(art, panel())
        state.onButton(NxButton.RIGHT); state.onButton(NxButton.RIGHT)   // 2D box, Wheel
        assertEquals(CarouselArt.WHEEL, settings.carouselArt)
        assertEquals(art, panel())
        assertEquals(row, state.selection.value.index)   // the same game stays selected
        state.stepLayoutRow(LayoutSection.ART, -1)   // a tap on ◀
        assertEquals(CarouselArt.BOX2D, settings.carouselArt)
        assertEquals(art, panel())
        state.onButton(NxButton.DOWN)
        assertEquals(backdrop, panel())
        state.onButton(NxButton.DOWN)   // the last row: stays
        assertEquals(backdrop, panel())
        repeat(3) { state.onButton(NxButton.UP) }   // back onto the style in use
        assertEquals(cell(0), panel())
        state.pickLayoutItem(cell(1))   // Grid keeps the orientation, alignment and art for Carousel
        assertEquals(MenuStyle.GRID, settings.gameListStyle)
        assertEquals(MenuOrientation.VERTICAL, settings.gameListOrientation)
        assertEquals(CarouselArt.BOX2D, settings.carouselArt)
        state.stepLayoutRow(LayoutSection.ORIENTATION, 1)   // not shown for the Grid: nothing
        state.stepLayoutRow(LayoutSection.BACKDROP, 1)
        assertEquals(MenuOrientation.VERTICAL, settings.gameListOrientation)
        assertTrue(settings.gameListBackdrop)
        assertEquals(cell(1), panel())
        state.onButton(NxButton.DOWN)   // the Grid's own Art type row
        assertEquals(art, panel())
        state.onButton(NxButton.RIGHT)   // the Grid's Landscape art, not the Carousel's
        assertEquals(GridArt.LANDSCAPE, settings.gameListGridArt)
        assertEquals(CarouselArt.BOX2D, settings.carouselArt)
        assertEquals(art, panel())
        assertTrue(state.back())   // back closes the panel, not the list
        assertNull(panel())
        state.toggleLayoutMenu()
        state.onButton(NxButton.DOWN); state.onButton(NxButton.B)
        assertNull(panel())
        state.toggleLayoutMenu()
        state.closeLayoutMenu()   // a tap outside closes it
        assertNull(panel())
    }

    // SELECT + Left from Grid reaches the last Carousel step, stood on end on the right, with the art it already had.
    @Test fun select_left_from_grid_reaches_the_right_vertical_carousel_keeping_its_art() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply {
            gameListStyle = MenuStyle.GRID; gameListOrientation = MenuOrientation.VERTICAL
            gameListVerticalAlignment = VerticalListAlignment.RIGHT; carouselArt = CarouselArt.MIX
        }
        val state = searchState(settings)
        state.openSystem(assertIs<Screen.Systems>(state.screen.value).systems.first { it.tag == "SFC" })
        state.stepLayout(-1)
        assertEquals(MenuStyle.CAROUSEL, settings.gameListStyle)
        assertEquals(MenuOrientation.VERTICAL, settings.gameListOrientation)
        assertEquals(VerticalListAlignment.RIGHT, settings.gameListVerticalAlignment)
        assertEquals(CarouselArt.MIX, settings.carouselArt)
        assertEquals("Layout: Carousel, vertical right", state.notice.value)
    }

    // A game list Carousel draws its cut-out types as the Backdrop row and its card types as the Carousel row; the Backdrop
    // switch changes only the picture behind, never the drawing, its orientation or its row.
    @Test fun a_game_list_carousel_draws_by_art_type_and_the_backdrop_switch_never_moves_it() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { gameListStyle = MenuStyle.CAROUSEL; gameListOrientation = MenuOrientation.VERTICAL }
        val state = searchState(settings)
        state.openSystem(assertIs<Screen.Systems>(state.screen.value).systems.first { it.tag == "SFC" })
        for (art in CarouselArt.entries) {
            settings.carouselArt = art
            val drawn = if (art.card) MenuStyle.CAROUSEL else MenuStyle.BACKDROP
            for (backdrop in listOf(true, false)) {
                settings.gameListBackdrop = backdrop
                assertEquals(drawn, state.currentStyle(), "$art $backdrop")
                assertEquals(MenuOrientation.VERTICAL, state.currentOrientation(), "$art $backdrop")
                assertEquals(backdrop, PictureKind.BACKGROUND in state.picturesDrawn().getValue(MenuCategory.GAMES), "$art $backdrop")
            }
        }
        settings.carouselArt = CarouselArt.WHEEL
        assertEquals(MenuStyle.BACKDROP, state.currentStyle())
        settings.carouselArt = CarouselArt.LANDSCAPE
        assertEquals(MenuStyle.CAROUSEL, state.currentStyle())
    }

    // The screens read the art type and the Backdrop switch with Layouts' other art settings.
    @Test fun the_art_layout_carries_the_art_type_and_the_backdrop_switch() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { carouselArt = CarouselArt.LANDSCAPE; gameListBackdrop = false }
        val state = searchState(settings)
        assertEquals(CarouselArt.LANDSCAPE, state.artLayout.value.carousel)
        assertFalse(state.artLayout.value.picture)
        assertEquals(BackdropArt.BOX3D, state.artLayout.value.backdrop)
    }

    @Test fun the_art_layout_box_kind_keeps_a_card_art_players_stored_box() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { carouselArt = CarouselArt.SQUARE; backdropArt = BackdropArt.BOX2D }
        val state = searchState(settings)
        assertEquals(BackdropArt.BOX2D, state.artLayout.value.backdrop)
        val wheel = searchState(MemorySettings(ContentRef("Home")).apply { carouselArt = CarouselArt.WHEEL; backdropArt = BackdropArt.BOX2D })
        assertEquals(BackdropArt.WHEEL, wheel.artLayout.value.backdrop)   // a cut-out Art type wins
    }

    // A Grid's d-pad steps by the columns it reports; picking an art type in the Layout panel drops the old count, so
    // the wider tiles' own count takes over once the Grid lays out again.
    @Test fun the_grid_steps_by_the_columns_of_its_art_type() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { gameListStyle = MenuStyle.GRID }
        val state = searchState(settings)
        state.openSystem(assertIs<Screen.Systems>(state.screen.value).systems.first { it.tag == "SFC" })
        advanceUntilIdle()
        state.select(0)
        state.onGridLayout(2)                                                // as a narrow Grid reports its square tiles
        state.onButton(NxButton.DOWN)
        val square = state.selection.value.index
        state.toggleLayoutMenu()
        state.stepLayoutRow(LayoutSection.ART, 1)
        assertEquals(GridArt.LANDSCAPE, settings.gameListGridArt)
        state.closeLayoutMenu()
        state.onGridLayout(1)                                                // and its landscape ones, half as many
        state.select(0)
        state.onButton(NxButton.DOWN)
        assertEquals(2 to 1, square to state.selection.value.index)
    }

    // The Layout panel works on every main menu tab (Home, Consoles, Collections, Tools) and respects Layout options.
    @Test fun the_layout_panel_switches_every_main_menu_tabs_layout() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { menuStyles = emptyMap(); gameListLayoutOptions = true }
        val state = searchState(settings)
        fun panel() = assertIs<Screen.Systems>(state.screen.value).layoutMenu
        fun cell(i: Int) = LayoutPanelItem(LayoutSection.LAYOUT, i)
        // Home: default Minimal (cell 3) -> Carousel (cell 0) via d-pad, then List (cell 2) via tap.
        assertEquals(MenuCategory.HOME, assertIs<Screen.Systems>(state.screen.value).category)
        state.toggleLayoutMenu()
        assertEquals(cell(3), panel())
        state.onButton(NxButton.R1)   // tab switching blocked while the panel is open
        assertEquals(MenuCategory.HOME, assertIs<Screen.Systems>(state.screen.value).category)
        state.openSearch()            // search blocked while the panel is open
        assertNull(assertIs<Screen.Systems>(state.screen.value).search)
        state.onButton(NxButton.DOWN) // Minimal's one value row, Show badge
        assertEquals(LayoutPanelItem(LayoutSection.BADGES), panel())
        state.onButton(NxButton.LEFT)
        assertTrue(settings.homeBadges)
        state.onButton(NxButton.UP)
        assertEquals(cell(3), panel())
        repeat(3) { state.onButton(NxButton.LEFT) }
        assertEquals(cell(0), panel())
        state.onButton(NxButton.A)    // Carousel, and the panel stays open on it
        assertEquals(cell(0), panel())
        assertEquals(MenuStyle.CAROUSEL, settings.menuStyles[MenuCategory.HOME])
        assertEquals(MenuStyle.CAROUSEL, state.currentStyle())
        state.pickLayoutItem(cell(2))   // List
        assertEquals(MenuStyle.LIST, settings.menuStyles[MenuCategory.HOME])
        state.onButton(NxButton.B)
        assertNull(panel())
        // Consoles: Carousel's Orientation row turns it on end; B closes.
        val consolesIdx = assertIs<Screen.Systems>(state.screen.value).tabs.indexOfFirst { it.category == MenuCategory.CONSOLES }
        state.selectTab(consolesIdx)
        state.toggleLayoutMenu()
        assertEquals(cell(0), panel())
        state.onButton(NxButton.DOWN)
        assertEquals(LayoutPanelItem(LayoutSection.ORIENTATION), panel())
        state.onButton(NxButton.RIGHT)
        assertEquals(MenuStyle.CAROUSEL, settings.menuStyles[MenuCategory.CONSOLES] ?: MenuStyle.CAROUSEL)
        assertEquals(MenuOrientation.VERTICAL, settings.menuOrientations[MenuCategory.CONSOLES])
        assertEquals(MenuOrientation.VERTICAL, state.currentOrientation())
        assertEquals(LayoutPanelItem(LayoutSection.ORIENTATION), panel())
        state.onButton(NxButton.UP)
        assertEquals(cell(0), panel())
        state.onButton(NxButton.RIGHT); state.onButton(NxButton.A)
        assertEquals(MenuStyle.GRID, settings.menuStyles[MenuCategory.CONSOLES])
        state.onButton(NxButton.DOWN)
        assertEquals(cell(1), panel())
        assertTrue(state.back())
        assertNull(panel())
        // Layout options off: the panel does not open on main tabs either.
        settings.gameListLayoutOptions = false
        state.toggleLayoutMenu()
        assertNull(panel())
    }
}
