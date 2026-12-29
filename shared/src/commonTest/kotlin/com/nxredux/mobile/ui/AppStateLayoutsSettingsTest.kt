package com.nxredux.mobile.ui

import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.settings.AppIconStyle
import com.nxredux.mobile.settings.CarouselArt
import com.nxredux.mobile.settings.ConsoleArt
import com.nxredux.mobile.settings.GameListArt
import com.nxredux.mobile.settings.GridArt
import com.nxredux.mobile.settings.InfoElement
import com.nxredux.mobile.settings.InfoKey
import com.nxredux.mobile.settings.InfoPage
import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.settings.MenuOrientation
import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.settings.MenuStyles
import com.nxredux.mobile.settings.SwitcherLayout
import com.nxredux.mobile.settings.TitleElement
import com.nxredux.mobile.settings.TitleKey
import com.nxredux.mobile.settings.TitlePage
import com.nxredux.mobile.settings.VerticalListAlignment
import com.nxredux.mobile.settings.infoShown
import com.nxredux.mobile.settings.titleShown
import com.nxredux.mobile.storage.Recent
import com.nxredux.mobile.ui.components.FooterMode
import com.nxredux.mobile.ui.layouts.HomeFrame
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
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.CoroutineScope

/** Settings → Layouts: its groups, each tab's page, the Top row and Button hints rows, and the game list rows. */
@OptIn(ExperimentalCoroutinesApi::class)
class AppStateLayoutsSettingsTest : AppStateRig() {
    // The hint bar is text only on a touch-only screen, so Layouts → Button hints hides it there too.
    @Test fun hints_hidden_in_settings_are_hidden_on_a_touch_only_screen_too() = runTest {
        val state = ndsList(MemorySettings(ContentRef("Home")).apply { menuButtonHints = false }, RecordingRunner(), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.onFooterMode(FooterMode.BUTTONS)                           // no controller, no pad
        assertFalse(state.launcherChrome().buttonHints)
    }

    // Recent and Search are always icons, so the Button hints page has no rows for them; without netplay, no hint rows at all.
    @Test fun the_button_hints_page_has_no_recent_or_search_rows() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { menuButtonHints = true }
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.LAYOUT_BUTTON_HINTS)
        val rows = assertIs<Screen.Settings>(state.screen.value).rows
        assertEquals(listOf(SettingsKind.BUTTON_HINTS), rows.map { it.kind })
    }

    @Test fun game_switcher_layout_cycles_full_screen_and_list() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.MAIN_MENU)
        val i = state.selectLayoutsRow(SettingsKind.SWITCHER_LAYOUT)
        assertEquals("Full screen", state.layoutsRows()[i].secondary)
        assertTrue(settingsNxRow(state.layoutsRows()[i]).cycleable)
        state.padStep(NxButton.RIGHT); assertEquals(com.nxredux.mobile.settings.SwitcherLayout.LIST, settings.switcherLayout)
        state.padStep(NxButton.RIGHT); assertEquals(com.nxredux.mobile.settings.SwitcherLayout.FULL, settings.switcherLayout)
        state.padStep(NxButton.LEFT); assertEquals("List", state.layoutsRows()[i].secondary)
    }

    @Test fun layouts_rows_follow_the_handheld_order() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply {
            menuStyles = MenuCategory.entries.associateWith { MenuStyle.CAROUSEL }; menuButtonHints = true
            gameListStyle = MenuStyle.CAROUSEL; gameListOrientation = MenuOrientation.VERTICAL
        }
        val state = state(settings)
        state.load()
        fun page(section: SettingsSection) = state.openLayoutsPage(section).map { it.label }
        assertEquals(
            listOf("Tabs", "Home", "Games", "Consoles", "Collections", "Apps", "Every page", "Top row", "Button hints", "Game Switcher", "Reset to defaults"),
            page(SettingsSection.MAIN_MENU),
        )
        assertEquals(listOf("Visible", "Layout", "Carousel", "Orientation", "Art type", "Backdrop", "Shelves", "New", "Not started", "Most played", "Pick up again", "Page title", "Console", "Name", "Info", "Details", "Description", "Achievements", "Play time", "Stats"), page(SettingsSection.LAYOUT_HOME))   // Home's Carousel: its orientation, its own Art type and Backdrop
        assertEquals(listOf("Visible", "Layout", "Carousel", "Orientation", "Background", "Page title", "Name", "Count"), page(SettingsSection.LAYOUT_CONSOLES))
        assertEquals(listOf("Visible", "Layout", "Page title", "Name", "Count"), page(SettingsSection.LAYOUT_COLLECTIONS))   // only Consoles' Carousel turns
        assertEquals(listOf("Visible", "Layout", "Page title", "Name", "Count", "App icons"), page(SettingsSection.LAYOUT_TOOLS))
        assertEquals(listOf("Visible", "Layout", "Carousel", "Orientation", "Art type", "Backdrop", "Page title", "Console", "Name", "Count", "Info", "Details", "Description", "Achievements", "Play time"), page(SettingsSection.LAYOUT_GAMES_TAB))
        assertEquals(listOf("Tabs", "Tab name", "Recent icon", "Search icon", "Layout icon", "Details icon"), page(SettingsSection.LAYOUT_TOP_ROW))
        assertEquals(listOf("Button hints"), page(SettingsSection.LAYOUT_BUTTON_HINTS))
        assertEquals(listOf("Layout"), page(SettingsSection.LAYOUT_SWITCHER))
        settings.gameListStyle = MenuStyle.LIST
        assertEquals(listOf("Visible", "Layout", "List", "List art", "Page title", "Console", "Name", "Count", "Info", "Details", "Description", "Achievements", "Play time"), page(SettingsSection.LAYOUT_GAMES_TAB))
        settings.gameListStyle = MenuStyle.CAROUSEL; settings.carouselArt = CarouselArt.WHEEL   // cut-outs: still the Carousel's rows
        assertEquals(listOf("Visible", "Layout", "Carousel", "Orientation", "Art type", "Backdrop", "Page title", "Console", "Name", "Count", "Info", "Details", "Description", "Achievements", "Play time"), page(SettingsSection.LAYOUT_GAMES_TAB))
    }

    // Every tab page: Visible, Layout, then the layout's own options under its name, indented, then the page's own rows.
    @Test fun layouts_tab_pages_follow_one_order_with_the_layouts_options_labelled() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        fun page(section: SettingsSection) = state.openLayoutsPage(section).map { it.label }
        val shelves = listOf("Shelves", "New", "Not started", "Most played", "Pick up again", "Page title", "Console", "Name", "Info", "Details", "Description", "Achievements", "Play time", "Stats")
        val home = mapOf(
            MenuStyle.CAROUSEL to listOf("Carousel", "Orientation", "Art type", "Backdrop"),
            MenuStyle.GRID to listOf("Grid", "Art type"),
            MenuStyle.LIST to listOf("List", "List art"),
            MenuStyle.MINIMAL to emptyList(),
        )
        for ((style, options) in home) {
            settings.menuStyles = mapOf(MenuCategory.HOME to style)
            assertEquals(listOf("Visible", "Layout") + options + shelves, page(SettingsSection.LAYOUT_HOME), "Home $style")
        }
        val games = mapOf(
            MenuStyle.CAROUSEL to listOf("Carousel", "Orientation", "Art type", "Backdrop"),
            MenuStyle.GRID to listOf("Grid", "Art type"),
            MenuStyle.LIST to listOf("List", "List art"),
            MenuStyle.MINIMAL to emptyList(),
        )
        for ((style, options) in games) {
            settings.gameListStyle = style
            assertEquals(listOf("Visible", "Layout") + options + listOf("Page title", "Console", "Name", "Count", "Info", "Details", "Description", "Achievements", "Play time"), page(SettingsSection.LAYOUT_GAMES_TAB), "Games $style")
        }
        for (style in MenuStyles.MAIN_MENU_STYLES) {
            settings.menuStyles = mapOf(MenuCategory.CONSOLES to style, MenuCategory.COLLECTIONS to style, MenuCategory.TOOLS to style)
            val consoles = when (style) {
                MenuStyle.CAROUSEL -> listOf("Carousel", "Orientation", "Background")
                MenuStyle.LIST -> listOf("List", "Background")
                else -> emptyList()
            }
            assertEquals(listOf("Visible", "Layout") + consoles + listOf("Page title", "Name", "Count"), page(SettingsSection.LAYOUT_CONSOLES), "Consoles $style")
            assertEquals(listOf("Visible", "Layout", "Page title", "Name", "Count"), page(SettingsSection.LAYOUT_COLLECTIONS), "Collections $style")
            assertEquals(listOf("Visible", "Layout", "Page title", "Name", "Count", "App icons"), page(SettingsSection.LAYOUT_TOOLS), "Tools $style")
        }
        // A group's label is a section row.
        settings.menuStyles = mapOf(MenuCategory.HOME to MenuStyle.CAROUSEL)
        val rows = state.openLayoutsPage(SettingsSection.LAYOUT_HOME)
        assertEquals(SettingsKind.SECTION, rows[2].kind)
    }

    private val TABLET = HomeFrame(933f, 700f, false, insetStart = 38f, insetEnd = 38f)

    @Test fun layouts_pages_show_no_picture() = runTest {
        val state = state(MemorySettings(ContentRef("Home")))
        state.load()
        for (section in SettingsSection.entries.filter { it.layoutGroup || it == SettingsSection.MAIN_MENU }) {
            state.openSettings(section)
            assertNull(assertIs<Screen.Settings>(state.screen.value).shot, "$section")
        }
    }

    // Each page with a title (a game list's name and place, a tab's selected name and count) shows or hides its parts.
    @Test fun page_title_groups_set_each_pages_name_and_count() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply {
            menuStyles = mapOf(MenuCategory.CONSOLES to MenuStyle.GRID, MenuCategory.COLLECTIONS to MenuStyle.GRID, MenuCategory.TOOLS to MenuStyle.GRID)
            gameListStyle = MenuStyle.MINIMAL
        }
        val state = state(settings)
        state.load()
        val title = listOf("Page title", "Name", "Count")
        assertEquals(listOf("Visible", "Layout") + title, state.openLayoutsPage(SettingsSection.LAYOUT_CONSOLES).map { it.label })
        assertEquals(listOf("Visible", "Layout") + title, state.openLayoutsPage(SettingsSection.LAYOUT_COLLECTIONS).map { it.label })
        assertEquals(listOf("Visible", "Layout") + title + "App icons", state.openLayoutsPage(SettingsSection.LAYOUT_TOOLS).map { it.label })
        assertEquals(listOf("Visible", "Layout", "Page title", "Console", "Name", "Count") + listOf("Info", "Details", "Description", "Achievements", "Play time"), state.openLayoutsPage(SettingsSection.LAYOUT_GAMES_TAB).map { it.label })
        // Home: the row's name and its game's console, no count.
        val home = state.openLayoutsPage(SettingsSection.LAYOUT_HOME).map { it.label }
        assertEquals(listOf("Page title", "Console", "Name"), home.subList(home.indexOf("Page title"), home.indexOf("Page title") + 3))
        assertFalse("Count" in home)
        val rows = state.openLayoutsPage(SettingsSection.LAYOUT_TOOLS)
        val name = rows.indexOfFirst { it.label == "Name" }
        assertEquals(SettingsRow(SettingsKind.TITLE_SHOWN, "Name", "Show", title = TitleKey(TitlePage.TOOLS, TitleElement.NAME)), rows[name])
        assertTrue(settingsNxRow(rows[name]).cycleable)
        state.select(name); state.onButton(NxButton.A)
        assertFalse(settings.titleShown(TitleKey(TitlePage.TOOLS, TitleElement.NAME)))
        assertTrue(settings.titleShown(TitleKey(TitlePage.CONSOLES, TitleElement.NAME)))
        assertEquals("Hide", state.openLayoutsPage(SettingsSection.LAYOUT_TOOLS)[name].secondary)
        // A hidden tab keeps only Visible; a hidden Games tab keeps its title (console lists use it).
        settings.showToolsTab = false
        assertEquals(listOf("Visible", "App icons"), state.openLayoutsPage(SettingsSection.LAYOUT_TOOLS).map { it.label })
    }

    @Test fun home_page_ends_with_its_info_group() = runTest {
        val state = state(MemorySettings(ContentRef("Home")).apply { menuStyles = mapOf(MenuCategory.HOME to MenuStyle.CAROUSEL) })
        state.load()
        val rows = state.openLayoutsPage(SettingsSection.LAYOUT_HOME)
        assertEquals(listOf("Pick up again", "Page title", "Console", "Name", "Info", "Details", "Description", "Achievements", "Play time", "Stats"), rows.map { it.label }.takeLast(10))
        assertEquals(SettingsKind.SECTION, rows[rows.size - 6].kind)
    }

    @Test fun an_info_row_flips_its_own_page_only() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        val rows = state.openLayoutsPage(SettingsSection.LAYOUT_HOME)
        val at = rows.indexOfFirst { it.label == "Description" }
        assertEquals(SettingsRow(SettingsKind.INFO_SHOWN, "Description", "Show", info = InfoKey(InfoPage.HOME, InfoElement.DESCRIPTION)), rows[at])
        assertTrue(settingsNxRow(rows[at]).cycleable)
        state.select(at); state.onButton(NxButton.A)
        assertFalse(settings.infoShown(InfoKey(InfoPage.HOME, InfoElement.DESCRIPTION)))
        assertTrue(settings.infoShown(InfoKey(InfoPage.GAMES, InfoElement.DESCRIPTION)))
        assertEquals(at, state.selection.value.index)
        assertEquals("Hide", state.openLayoutsPage(SettingsSection.LAYOUT_HOME)[at].secondary)
    }

    @Test fun info_rows_leave_on_a_tablet_and_two_screens() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { infoHidden = setOf(InfoKey(InfoPage.GAMES, InfoElement.DETAILS)) }
        val state = state(settings)
        state.load()
        for (mode in listOf("tablet", "two screens")) {
            if (mode == "tablet") state.onSettingsTablet(true) else { state.onSettingsTablet(false); state.onDualMenu(true) }
            assertEquals(listOf("Pick up again", "Page title", "Console", "Name", "Info", "Stats"), state.openLayoutsPage(SettingsSection.LAYOUT_HOME).map { it.label }.takeLast(6), mode)
            assertFalse("Info" in state.openLayoutsPage(SettingsSection.LAYOUT_GAMES_TAB).map { it.label }, mode)
            settings.switcherLayout = SwitcherLayout.LIST
            assertEquals(listOf("Layout"), state.openLayoutsPage(SettingsSection.LAYOUT_SWITCHER).map { it.label }, mode)
            assertEquals(setOf(InfoKey(InfoPage.GAMES, InfoElement.DETAILS)), settings.infoHidden, mode)   // kept for one screen
        }
    }

    @Test fun info_rows_follow_a_fold_while_the_page_is_open() = runTest {
        val state = state(MemorySettings(ContentRef("Home")))
        state.load()
        state.openSettings(SettingsSection.LAYOUT_HOME)
        fun rows() = assertIs<Screen.Settings>(state.screen.value).rows
        state.select(rows().indexOfFirst { it.label == "Play time" })
        state.onSettingsTablet(true)                                        // unfolded with the page open
        assertFalse(rows().any { it.label == "Play time" })
        assertTrue(rows()[state.selection.value.index].selectable)
        state.onSettingsTablet(false)                                       // folded again
        assertTrue(rows().any { it.label == "Play time" })
        state.onPageFrame(TABLET)                                           // Home's or a game list's frame does not decide Settings'
        assertTrue(rows().any { it.label == "Play time" })
    }

    @Test fun layouts_a_hidden_tab_keeps_only_visible_but_games_keeps_its_game_list_rows() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { gameListStyle = MenuStyle.CAROUSEL }
        val state = state(settings)
        state.load()
        for (c in listOf(MenuCategory.HOME, MenuCategory.CONSOLES, MenuCategory.COLLECTIONS)) {
            settings.setTabShown(c, false)
            assertEquals(listOf("Visible"), state.openLayoutsPage(SettingsSection.entries.first { it.tab == c }).map { it.label }, "$c")
        }
        settings.showToolsTab = false
        assertEquals(listOf("Visible", "App icons"), state.openLayoutsPage(SettingsSection.LAYOUT_TOOLS).map { it.label })
        settings.showGamesTab = false
        assertEquals(listOf("Visible" to "Hide", "Layout" to "Carousel", "Carousel" to null, "Orientation" to "Horizontal", "Art type" to "3D box art", "Backdrop" to "On", "Page title" to null, "Console" to "Show", "Name" to "Show", "Count" to "Hide", "Info" to null, "Details" to "Show", "Description" to "Show", "Achievements" to "Show", "Play time" to "Show"),
            state.openLayoutsPage(SettingsSection.LAYOUT_GAMES_TAB).map { it.label to it.secondary })
        val page = assertIs<Screen.Settings>(state.screen.value)
        assertEquals("Also every console's and collection's game list.", page.banner)
    }

    @Test fun layouts_orientation_cycles_three_ways_on_home_and_games() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply {
            gameListStyle = MenuStyle.CAROUSEL; menuStyles = mapOf(MenuCategory.HOME to MenuStyle.CAROUSEL, MenuCategory.CONSOLES to MenuStyle.CAROUSEL)
        }
        val state = state(settings)
        state.load()
        fun orientation() = assertIs<Screen.Settings>(state.screen.value).rows.first { it.label == "Orientation" }
        state.openSettings(SettingsSection.LAYOUT_GAMES_TAB)
        state.select(state.layoutsRows().indexOfFirst { it.label == "Orientation" })
        assertEquals("Horizontal", orientation().secondary)
        state.padStep(NxButton.RIGHT)
        assertEquals("Vertical left", orientation().secondary)
        assertEquals(MenuOrientation.VERTICAL to VerticalListAlignment.LEFT, settings.gameListOrientation to settings.gameListVerticalAlignment)
        state.padStep(NxButton.RIGHT)
        assertEquals("Vertical right", orientation().secondary)
        assertEquals(MenuOrientation.VERTICAL to VerticalListAlignment.RIGHT, settings.gameListOrientation to settings.gameListVerticalAlignment)
        state.padStep(NxButton.RIGHT)
        assertEquals("Horizontal", orientation().secondary)
        assertEquals(MenuOrientation.HORIZONTAL, settings.gameListOrientation)
        assertEquals(VerticalListAlignment.RIGHT, settings.gameListVerticalAlignment)   // kept for the next turn on end
        state.openSettings(SettingsSection.LAYOUT_HOME)
        state.select(state.layoutsRows().indexOfFirst { it.label == "Orientation" })
        state.padStep(NxButton.RIGHT); state.padStep(NxButton.RIGHT)
        assertEquals("Vertical right", orientation().secondary)
        assertEquals(MenuOrientation.VERTICAL, MenuStyles.orientationOf(settings.menuOrientations, MenuCategory.HOME))
        assertEquals(VerticalListAlignment.RIGHT, settings.homeCarouselAlignment)
        // Consoles' Carousel turns without a side.
        state.openSettings(SettingsSection.LAYOUT_CONSOLES)
        state.select(state.layoutsRows().indexOfFirst { it.label == "Orientation" })
        state.padStep(NxButton.RIGHT); assertEquals("Vertical", orientation().secondary)
        state.padStep(NxButton.RIGHT); assertEquals("Horizontal", orientation().secondary)
        // Two screens: the game lists run across, so Games has no Orientation row.
        state.onDualMenu(true)
        assertFalse("Orientation" in state.openLayoutsPage(SettingsSection.LAYOUT_GAMES_TAB).map { it.label })
        // No page has an Alignment row; Layouts has no Game lists row.
        for (section in SettingsSection.entries.filter { it.layoutGroup || it == SettingsSection.MAIN_MENU })
            assertFalse(state.openLayoutsPage(section).any { it.label == "Alignment" || it.label == "Game lists" }, "$section")
    }

    @Test fun hiding_a_tab_keeps_the_highlight_on_its_row() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { menuStyles = LIST_TABS + (MenuCategory.CONSOLES to MenuStyle.CAROUSEL) }
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.MAIN_MENU)
        val at = state.selectLayoutsRow(SettingsKind.TAB_SHOWN, MenuCategory.CONSOLES)   // on the Consoles page
        val before = state.layoutsRows().size
        state.onButton(NxButton.A)
        assertFalse(settings.showConsolesTab)
        assertEquals(before - 7, state.layoutsRows().size)                 // its layout, its Carousel group and its Page title group go
        assertEquals(at, state.selection.value.index)
        assertEquals(SettingsRow(SettingsKind.TAB_SHOWN, "Visible", "Hide", category = MenuCategory.CONSOLES), state.layoutsRows()[at])
        assertTrue(settingsNxRow(state.layoutsRows()[at]).cycleable)
        state.padStep(NxButton.RIGHT); assertTrue(settings.showConsolesTab)
        state.padStep(NxButton.LEFT); assertFalse(settings.showConsolesTab)
        assertEquals(at, state.selection.value.index)
    }

    @Test fun list_art_and_backdrop_art_cycle_their_values() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.MAIN_MENU)
        val i = state.selectLayoutsRow(SettingsKind.LIST_ART)
        assertEquals("Screenshot", state.layoutsRows()[i].secondary)
        assertEquals(listOf("Mix", "3D box art", "2D box art", "Wheel", "None", "Screenshot"), List(6) { state.padStep(NxButton.RIGHT); state.layoutsRows()[i].secondary })
        state.padStep(NxButton.LEFT); assertEquals(GameListArt.NONE, settings.gameListArt)
        state.padStep(NxButton.RIGHT); assertEquals(GameListArt.SCREENSHOT, settings.gameListArt)
        assertEquals(i, state.selection.value.index)
        settings.gameListStyle = MenuStyle.CAROUSEL   // the default 3D box art: a cut-out type
        state.openSettings(SettingsSection.MAIN_MENU)
        val b = state.selectLayoutsRow(SettingsKind.CAROUSEL_ART)
        assertEquals(listOf("2D box art", "Wheel", "Mix"), List(3) { state.padStep(NxButton.RIGHT); state.layoutsRows()[b].secondary })
        state.padStep(NxButton.LEFT); assertEquals(CarouselArt.WHEEL, settings.carouselArt)
    }

    @Test fun leaving_list_drops_list_art_and_keeps_the_highlight_on_game_lists_layout() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { gameListArt = GameListArt.MIX }
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.MAIN_MENU)
        val at = state.selectLayoutsRow(SettingsKind.GAME_LIST_STYLE)
        state.padStep(NxButton.RIGHT)                                       // List -> Grid
        assertTrue(state.layoutsRows().none { it.kind == SettingsKind.LIST_ART })
        assertEquals(at, state.selection.value.index)                        // List art under it went: the highlight stays on the row
        assertEquals(SettingsKind.GAME_LIST_STYLE, state.layoutsRows()[state.selection.value.index].kind)
        assertEquals(GameListArt.MIX, settings.gameListArt)                  // kept while hidden
    }

    @Test fun layouts_home_row_cycles_the_home_style() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.LAYOUT_HOME)
        val page = assertIs<Screen.Settings>(state.screen.value)
        assertEquals(SettingsRow(SettingsKind.TAB_SHOWN, "Visible", "Show", category = MenuCategory.HOME), page.rows[0])
        // Home layout: right under Visible, as on every tab page; the rows under it come and go with the style.
        fun layout() = assertIs<Screen.Settings>(state.screen.value).rows[1]
        fun step() { state.select(1); state.padStep(NxButton.RIGHT) }
        assertEquals("Layout", layout().label)
        assertEquals("Grid", layout().secondary)
        step()
        assertEquals(MenuStyle.CAROUSEL, MenuStyles.styleOf(settings.menuStyles, MenuCategory.HOME))
        step()
        assertEquals(MenuStyle.MINIMAL, MenuStyles.styleOf(settings.menuStyles, MenuCategory.HOME))
        assertEquals("Minimal", layout().secondary)
        step()
        assertEquals(MenuStyle.LIST, MenuStyles.styleOf(settings.menuStyles, MenuCategory.HOME))
        assertEquals("List", layout().secondary)
    }

    // Layouts groups its options: a row per tab, the game lists, the title and hints and the Game Switcher, each a page.
    @Test fun layouts_lists_its_groups_with_their_summaries() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { menuButtonHints = true }
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.MAIN_MENU)
        val rows = assertIs<Screen.Settings>(state.screen.value).rows
        assertEquals(
            listOf("Tabs", "Home", "Games", "Consoles", "Collections", "Apps", "Every page", "Top row", "Button hints", "Game Switcher", RESET_DEFAULTS_LABEL),
            rows.map { it.label },
        )
        assertEquals(listOf(0, 6), rows.indices.filter { rows[it].kind == SettingsKind.SECTION })
        assertEquals("Grid", rows[1].secondary)                              // a shown tab: its layout
        assertEquals(menuStyleLabel(settings.gameListStyle), rows[2].secondary)
        assertEquals("Show", rows[7].secondary)                              // every top row item shown
        assertEquals("Show", rows[8].secondary)
        assertEquals(settings.switcherLayout.label, rows[9].secondary)
        settings.showToolsTab = false; settings.menuButtonHints = false; settings.menuRecentIcon = false
        state.openSettings(SettingsSection.MAIN_MENU)
        val after = assertIs<Screen.Settings>(state.screen.value).rows
        assertEquals("Hidden", after[5].secondary)
        assertEquals("Custom", after[7].secondary)                           // some top row items hidden
        assertEquals("Hide", after[8].secondary)
        settings.menuTabWords = false; settings.menuTabName = false; settings.menuSearchIcon = false; settings.gameListLayoutOptions = false; settings.gameListAchievementsPanel = false
        state.openSettings(SettingsSection.MAIN_MENU)
        assertEquals("Hide", assertIs<Screen.Settings>(state.screen.value).rows[7].secondary)
    }

    @Test fun layouts_home_opens_its_page_and_b_goes_back_to_its_row() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.MAIN_MENU)
        state.select(1); state.onButton(NxButton.A)
        val page = assertIs<Screen.Settings>(state.screen.value)
        assertEquals(SettingsSection.LAYOUT_HOME, page.section)
        assertEquals(listOf("Visible", "Layout", "Grid", "Art type", "Shelves", "New", "Not started", "Most played", "Pick up again", "Page title", "Console", "Name", "Info", "Details", "Description", "Achievements", "Play time", "Stats"), page.rows.map { it.label })
        state.select(1); state.padStep(NxButton.RIGHT)                       // Home layout, Grid -> Carousel
        state.onButton(NxButton.B)                                           // back on Home
        assertEquals(SettingsSection.MAIN_MENU, assertIs<Screen.Settings>(state.screen.value).section)
        assertEquals(1, state.selection.value.index)
        assertEquals("Carousel", assertIs<Screen.Settings>(state.screen.value).rows[1].secondary)
    }

    @Test fun layouts_group_b_goes_back_to_its_row() = runTest {
        val state = state(MemorySettings(ContentRef("Home")))
        state.load()
        state.openSettings(SettingsSection.MAIN_MENU)
        state.select(4); state.onButton(NxButton.A)                          // Collections
        val page = assertIs<Screen.Settings>(state.screen.value)
        assertEquals(SettingsSection.LAYOUT_COLLECTIONS, page.section)
        assertEquals(listOf("Visible", "Layout"), page.rows.map { it.label }.take(2))
        state.onButton(NxButton.B)
        assertEquals(SettingsSection.MAIN_MENU, assertIs<Screen.Settings>(state.screen.value).section)
        assertEquals(4, state.selection.value.index)
    }

    @Test fun layouts_a_hidden_tab_shows_only_its_tab_row_and_no_picture() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.LAYOUT_CONSOLES)
        state.select(0); state.padStep(NxButton.RIGHT)                      // Consoles tab: Show -> Hide
        val page = assertIs<Screen.Settings>(state.screen.value)
        assertEquals(listOf("Visible" to "Hide"), page.rows.map { it.label to it.secondary })
        assertNull(page.shot)
    }

    // Full screen shows no game info, so the Info rows are List's alone and come and go as the layout is stepped.
    @Test fun layouts_game_switcher_page_offers_info_only_for_the_list() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.LAYOUT_SWITCHER)
        fun rows() = assertIs<Screen.Settings>(state.screen.value).rows.map { it.label }
        assertEquals(SwitcherLayout.FULL, settings.switcherLayout)
        assertEquals(listOf("Layout"), rows())
        state.select(0); state.padStep(NxButton.RIGHT)
        assertEquals(SwitcherLayout.LIST, settings.switcherLayout)
        assertEquals(listOf("Layout", "Info", "Details", "Achievements", "Play time"), rows())
        state.padStep(NxButton.RIGHT)
        assertEquals(SwitcherLayout.FULL, settings.switcherLayout)
        assertEquals(listOf("Layout"), rows())
    }

    // Layouts is a Settings category of its own, right after Appearance (NX Redux's main page).
    @Test fun layouts_is_a_category_after_appearance_and_b_leaves_it_for_the_settings_menu() = runTest {
        val state = state(MemorySettings(ContentRef("Home")))
        state.load()
        state.openSettingsMenu()
        val sections = assertIs<Screen.SettingsMenu>(state.screen.value).sections
        assertEquals(sections.indexOf(SettingsSection.APPEARANCE) + 1, sections.indexOf(SettingsSection.MAIN_MENU))
        state.select(sections.indexOf(SettingsSection.MAIN_MENU)); state.onButton(NxButton.A)
        assertEquals(SettingsSection.MAIN_MENU, assertIs<Screen.Settings>(state.screen.value).section)
        assertEquals(SettingsSection.MAIN_MENU, settingsCategoryOf(state.screen.value))
        state.onButton(NxButton.DOWN)
        state.onButton(NxButton.B)                                       // a category: back to the menu, on Layouts
        assertIs<Screen.SettingsMenu>(state.screen.value)
        assertEquals(sections.indexOf(SettingsSection.MAIN_MENU), state.selection.value.index)
        state.onButton(NxButton.A)                                       // its row remembered
        assertEquals(2, state.selection.value.index)
    }

    // Layouts → Top row → Tab name, under Tabs: the current tab's name with the tabs hidden, and a console's or
    // collection's name over its game list, so it shows whatever Tabs says.
    @Test fun top_row_tab_name_sits_under_tabs() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        val rows = state.openLayoutsPage(SettingsSection.LAYOUT_TOP_ROW)
        assertEquals(listOf(SettingsKind.TAB_WORDS, SettingsKind.TAB_NAME, SettingsKind.RECENT_ICON), rows.take(3).map { it.kind })
        assertEquals(SettingsRow(SettingsKind.TAB_NAME, "Tab name", "Show"), rows[1])
        assertTrue(settingsNxRow(rows[1]).cycleable)
        state.select(1); state.onButton(NxButton.A)
        assertFalse(settings.menuTabName)
        assertEquals("Hide", assertIs<Screen.Settings>(state.screen.value).rows[1].secondary)
        assertEquals(1, state.selection.value.index)
    }

    @Test fun layouts_top_row_rows_flip_and_persist() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { menuButtonHints = true }
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.LAYOUT_TOP_ROW)
        val rows = assertIs<Screen.Settings>(state.screen.value).rows
        assertEquals(listOf("Tabs", "Tab name", "Recent icon", "Search icon", "Layout icon", "Details icon"), rows.map { it.label })
        assertEquals(listOf(SettingsKind.TAB_WORDS, SettingsKind.TAB_NAME, SettingsKind.RECENT_ICON, SettingsKind.SEARCH_ICON, SettingsKind.LAYOUT_OPTIONS, SettingsKind.ACHIEVEMENTS_PANEL), rows.map { it.kind })
        assertEquals(SettingsRow(SettingsKind.TAB_WORDS, "Tabs", "Show"), rows[0])
        assertTrue(rows.all { settingsNxRow(it).cycleable })
        state.select(0); state.onButton(NxButton.A)
        assertFalse(settings.menuTabWords)
        state.openSettings(SettingsSection.LAYOUT_TOP_ROW)                   // reopened: still hidden
        assertEquals("Hide", assertIs<Screen.Settings>(state.screen.value).rows[0].secondary)
        state.select(2); state.onButton(NxButton.A)                          // Tab name under Tabs
        assertFalse(settings.menuRecentIcon)
        state.select(3); state.onButton(NxButton.A)
        assertFalse(settings.menuSearchIcon)
        state.padStep(NxButton.LEFT); assertTrue(settings.menuSearchIcon)
        assertEquals(3, state.selection.value.index)
        state.openSettings(SettingsSection.LAYOUT_BUTTON_HINTS)
        state.select(0); state.padStep(NxButton.RIGHT)
        assertFalse(settings.menuButtonHints)
        assertEquals("Hide", assertIs<Screen.Settings>(state.screen.value).rows[0].secondary)
        state.onButton(NxButton.A); assertTrue(settings.menuButtonHints)
    }

    @Test fun layouts_netplay_hint_sits_under_button_hints() {
        assertEquals(listOf("Button hints", "Netplay hint"), layoutButtonHintRows(buttonHints = true, netplay = true, netplayHint = true).map { it.label })
        assertEquals(listOf("Button hints"), layoutButtonHintRows(buttonHints = false, netplay = true, netplayHint = true).map { it.label })
        assertEquals(listOf("Button hints"), layoutButtonHintRows(buttonHints = true, netplay = false, netplayHint = true).map { it.label })
    }

    // Layouts → Home → Stats, last in Home's Info group: Home's strip and cards; every press flips it, in every footer mode.
    @Test fun layouts_home_stats_row_flips_on_its_own() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.LAYOUT_HOME)
        val rows = assertIs<Screen.Settings>(state.screen.value).rows
        val home = rows.indexOfFirst { it.kind == SettingsKind.HOME_STATS }
        assertEquals(rows.indexOfFirst { it.label == "Play time" } + 1, home)   // last in Home's Info group
        assertEquals(SettingsRow(SettingsKind.HOME_STATS, "Stats", "Show"), rows[home])
        assertTrue(settingsNxRow(rows[home]).cycleable)
        state.select(home); state.onButton(NxButton.A)
        assertFalse(settings.menuHomeStats); assertEquals(emptySet(), settings.infoHidden)
        assertEquals("Hide", assertIs<Screen.Settings>(state.screen.value).rows[home].secondary)
        assertFalse(state.launcherChrome().homeStats)
        state.onFooterMode(FooterMode.BUTTONS); assertFalse(state.launcherChrome().homeStats)   // touch only too
        state.padStep(NxButton.RIGHT); assertTrue(settings.menuHomeStats)
        assertEquals(home, state.selection.value.index)
    }


    @Test fun main_menu_page_sets_each_tabs_style_then_the_game_list_style() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.MAIN_MENU)                   // Layouts
        val page = assertIs<Screen.Settings>(state.screen.value)
        assertEquals(SettingsSection.MAIN_MENU, page.section)
        assertEquals("Layouts", page.section.label)   // the page's title
        assertEquals(
            listOf("Tabs" to null, "Home" to "Grid", "Games" to "List", "Consoles" to "List", "Collections" to "List", "Apps" to "List", "Every page" to null,
                "Top row" to "Show", "Button hints" to "Show", "Game Switcher" to "Full screen", "Reset to defaults" to null),
            page.rows.map { it.label to it.secondary },
        )
        fun group(section: SettingsSection) = state.openLayoutsPage(section).map { it.label to it.secondary }
        assertEquals(listOf("Visible" to "Show", "Layout" to "Grid", "Grid" to null, "Art type" to "Square art", "Shelves" to null, "New" to "Show", "Not started" to "Show", "Most played" to "Show", "Pick up again" to "Show", "Page title" to null, "Console" to "Show", "Name" to "Show", "Info" to null, "Details" to "Show", "Description" to "Show", "Achievements" to "Show", "Play time" to "Show", "Stats" to "Show"), group(SettingsSection.LAYOUT_HOME))
        assertEquals(listOf("Visible" to "Show", "Layout" to "List", "List" to null, "Background" to settings.consoleArt.label, "Page title" to null, "Name" to "Show", "Count" to "Hide"), group(SettingsSection.LAYOUT_CONSOLES))
        assertEquals(listOf("Visible" to "Show", "Layout" to "List", "Page title" to null, "Name" to "Show", "Count" to "Hide"), group(SettingsSection.LAYOUT_COLLECTIONS))
        assertEquals(listOf("Visible" to "Show", "Layout" to "List", "Page title" to null, "Name" to "Show", "Count" to "Hide", "App icons" to "Original"), group(SettingsSection.LAYOUT_TOOLS))
        assertEquals(listOf("Visible" to "Show", "Layout" to "List", "List" to null, "List art" to "Screenshot", "Page title" to null, "Console" to "Show", "Name" to "Show", "Count" to "Hide", "Info" to null, "Details" to "Show", "Description" to "Show", "Achievements" to "Show", "Play time" to "Show"), group(SettingsSection.LAYOUT_GAMES_TAB))
        assertEquals(
            listOf("Tabs" to "Show", "Tab name" to "Show", "Recent icon" to "Show", "Search icon" to "Show", "Layout icon" to "Show", "Details icon" to "Show"),
            group(SettingsSection.LAYOUT_TOP_ROW),
        )
        assertEquals(listOf("Button hints" to "Show"), group(SettingsSection.LAYOUT_BUTTON_HINTS))
        assertEquals(listOf("Layout" to "Full screen"), group(SettingsSection.LAYOUT_SWITCHER))
        state.openSettings(SettingsSection.MAIN_MENU)
        state.selectLayoutsRow(SettingsKind.MENU_STYLE, MenuCategory.CONSOLES); state.padStep(NxButton.RIGHT)
        assertEquals(MenuStyle.GRID, MenuStyles.styleOf(settings.menuStyles, MenuCategory.CONSOLES))
        state.selectLayoutsRow(SettingsKind.MENU_STYLE, MenuCategory.TOOLS); state.padStep(NxButton.RIGHT)
        assertEquals(MenuStyle.GRID, MenuStyles.styleOf(settings.menuStyles, MenuCategory.TOOLS))
        val games = state.selectLayoutsRow(SettingsKind.GAME_LIST_STYLE); state.padStep(NxButton.RIGHT)
        assertEquals(MenuStyle.GRID, settings.gameListStyle)
        state.padStep(NxButton.LEFT)
        assertEquals(MenuStyle.LIST, settings.gameListStyle)
        assertEquals(games, state.selection.value.index)
        assertEquals("List", state.layoutsRows()[games].secondary)
        state.onButton(NxButton.B)                        // the group: back to Layouts
        assertEquals(SettingsSection.MAIN_MENU, assertIs<Screen.Settings>(state.screen.value).section)
        state.onButton(NxButton.B)                        // a category: back to the Settings menu
        assertIs<Screen.SettingsMenu>(state.screen.value)
    }

    // Layouts → Top row → Layout icon and Details icon. Hidden, the Layout dropdown does not open from a game list; the panel's icon and hint go, but X still opens it and a game's menu offers it.
    @Test fun layouts_hide_a_game_lists_layout_options_and_the_panels_icon() = runTest {
        val f = panelFixture()
        val settings = f.state.settings
        f.state.openSettings(SettingsSection.LAYOUT_TOP_ROW)
        val labels = assertIs<Screen.Settings>(f.state.screen.value).rows.map { it.label }
        assertTrue("Layout icon" in labels)
        assertTrue("Details icon" in labels)
        f.state.selectLayoutsRow(SettingsKind.LAYOUT_OPTIONS); f.state.onButton(NxButton.A)
        assertFalse(settings.gameListLayoutOptions)
        f.state.selectLayoutsRow(SettingsKind.ACHIEVEMENTS_PANEL); f.state.padStep(NxButton.RIGHT)
        assertFalse(settings.gameListAchievementsPanel)
        stepUntil({ f.state.screen.value is Screen.Systems }) { f.state.back() }
        f.state.openConsole("GB")
        f.state.toggleLayoutMenu()
        assertNull(assertIs<Screen.Games>(f.state.screen.value).layoutMenu)
        f.state.onButton(NxButton.X); advanceUntilIdle()
        assertNotNull(f.state.raPanel.value)
        f.state.onButton(NxButton.X)
        f.state.openContextMenu(0)
        val menu = assertNotNull(assertIs<Screen.Games>(f.state.screen.value).menu)
        val at = menu.items.indexOfFirst { it.kind == ContextKind.ACHIEVEMENTS }
        assertEquals(menu.items.lastIndex, at)
        f.state.menuSelect(at); f.state.menuOpen(); advanceUntilIdle()
        assertNull(assertIs<Screen.Games>(f.state.screen.value).menu)
        assertIs<RaPanelContent.Game>(f.state.raPanel.value?.content)
        // Shown (the default): the game's menu has no Achievements item.
        f.state.closeRaPanel(); settings.gameListAchievementsPanel = true
        f.state.openContextMenu(0)
        assertTrue(assertNotNull(assertIs<Screen.Games>(f.state.screen.value).menu).items.none { it.kind == ContextKind.ACHIEVEMENTS })
    }

    @Test fun the_main_menu_settings_page_has_style_rows_for_home_consoles_collections_and_tools() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { menuStyles = MenuStyles.decode("RECENT=CAROUSEL\nPINNED=GRID\nCONSOLES=GRID") }   // stored before Home
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.MAIN_MENU)
        // No Pinned row; Home first. Home, Collections and Tools are unset (their defaults: Minimal, Minimal, and Grid).
        assertEquals(
            listOf("Tabs" to null, "Home" to "Minimal", "Games" to "List", "Consoles" to "Grid", "Collections" to "Minimal", "Apps" to "Grid", "Every page" to null,
                "Top row" to "Show", "Button hints" to "Show", "Game Switcher" to "Full screen", "Reset to defaults" to null),
            state.layoutsRows().map { it.label to it.secondary },
        )
        // Every group's rows, in Layouts' order.
        val groups = listOf(SettingsSection.LAYOUT_HOME, SettingsSection.LAYOUT_GAMES_TAB, SettingsSection.LAYOUT_CONSOLES, SettingsSection.LAYOUT_COLLECTIONS, SettingsSection.LAYOUT_TOOLS,
            SettingsSection.LAYOUT_TOP_ROW, SettingsSection.LAYOUT_BUTTON_HINTS, SettingsSection.LAYOUT_SWITCHER)
        val rows = groups.flatMap { g -> state.openLayoutsPage(g) }
        assertEquals(listOf("Visible", "Layout", "Shelves", "New", "Not started", "Most played", "Pick up again", "Page title", "Console", "Name", "Info", "Details", "Description", "Achievements", "Play time", "Stats", "Visible", "Layout", "List", "List art", "Page title", "Console", "Name", "Count", "Info", "Details", "Description", "Achievements", "Play time", "Visible", "Layout", "Page title", "Name", "Count", "Visible", "Layout", "Page title", "Name", "Count", "Visible", "Layout", "Page title", "Name", "Count", "App icons", "Tabs", "Tab name", "Recent icon", "Search icon", "Layout icon", "Details icon", "Button hints", "Layout"), rows.map { it.label })
        val styles = rows.filter { it.kind == SettingsKind.MENU_STYLE }
        assertEquals(listOf(MenuCategory.HOME, MenuCategory.CONSOLES, MenuCategory.COLLECTIONS, MenuCategory.TOOLS), styles.map { it.category })
        assertTrue(styles.all { it.enabled })
        assertEquals(1, rows.count { it.kind == SettingsKind.GAME_LIST_STYLE })
        assertEquals(
            listOf("Show", "Minimal", null, "Show", "Show", "Show", "Show", null, "Show", "Show", null, "Show", "Show", "Show", "Show", "Show") +   // Home
                listOf("Show", "List", null, "Screenshot", null, "Show", "Show", "Hide", null, "Show", "Show", "Show", "Show") +   // Games
                listOf("Show", "Grid", null, "Show", "Hide", "Show", "Minimal", null, "Show", "Hide", "Show", "Grid", null, "Show", "Hide", "Original") +   // Consoles, Collections, Tools
                listOf("Show", "Show", "Show", "Show", "Show", "Show", "Show", "Full screen"),   // Top row, hints, Game Switcher
            rows.map { it.secondary },
        )
    }

    @Test fun the_games_tabs_layouts_page_has_visible_then_the_game_lists_layout() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openLayoutsPage(SettingsSection.LAYOUT_GAMES_TAB)
        val page = assertIs<Screen.Settings>(state.screen.value)
        assertEquals(listOf(SettingsKind.TAB_SHOWN to "Visible", SettingsKind.GAME_LIST_STYLE to "Layout"), page.rows.take(2).map { it.kind to it.label })
        assertEquals("Also every console's and collection's game list.", page.banner)
        state.selectLayoutsRow(SettingsKind.TAB_SHOWN, MenuCategory.GAMES); state.onButton(NxButton.A)
        assertFalse(settings.showGamesTab)
        assertEquals("Hide", assertIs<Screen.Settings>(state.screen.value).rows.first().secondary)
        state.openLayoutsPage(SettingsSection.MAIN_MENU)
        assertEquals("Hidden", assertIs<Screen.Settings>(state.screen.value).rows.first { it.kind == SettingsKind.LAYOUT_GAMES_TAB }.secondary)
    }

    @Test fun layouts_reset_shows_the_games_tab_again() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { showGamesTab = false }
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.MAIN_MENU)
        state.select(assertIs<Screen.Settings>(state.screen.value).rows.lastIndex); state.onButton(NxButton.A); state.onButton(NxButton.A)
        assertTrue(settings.showGamesTab)
    }

    @Test fun theGamesTabsLayoutsPageKeepsItsRowsAndPictureWhileHiddenAndTheTabShowsByDefault() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { menuStyles = emptyMap() }
        val state = state(settings)
        state.load()
        assertTrue(settings.showGamesTab)   // this fake stores it (its override), starting shown
        assertEquals(listOf("Visible", "Layout", "List", "List art", "Page title", "Console", "Name", "Count", "Info", "Details", "Description", "Achievements", "Play time"), state.openLayoutsPage(SettingsSection.LAYOUT_GAMES_TAB).map { it.label })
        assertEquals(MenuCategory.GAMES, SettingsSection.LAYOUT_GAMES_TAB.tab)
        state.selectLayoutsRow(SettingsKind.TAB_SHOWN, MenuCategory.GAMES); state.onButton(NxButton.A)
        assertFalse(settings.showGamesTab)
        assertEquals(listOf("Visible", "Layout", "List", "List art", "Page title", "Console", "Name", "Count", "Info", "Details", "Description", "Achievements", "Play time"), assertIs<Screen.Settings>(state.screen.value).rows.map { it.label })
        assertTrue(settings.menuStyles.isEmpty())
    }

    @Test fun layouts_page_defaults_to_carousel_tools_grid_and_cycles_four_main_menu_styles() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { menuStyles = emptyMap() }
        val state = state(settings)
        state.load()
        fun rows() = assertIs<Screen.Settings>(state.screen.value).rows
        assertEquals(listOf("Visible", "Layout", "Shelves", "New", "Not started", "Most played", "Pick up again", "Page title", "Console", "Name", "Info", "Details", "Description", "Achievements", "Play time", "Stats"), state.openLayoutsPage(SettingsSection.LAYOUT_HOME).map { it.label })
        assertEquals(listOf("Visible", "Layout", "Carousel", "Orientation", "Background", "Page title", "Name", "Count"), state.openLayoutsPage(SettingsSection.LAYOUT_CONSOLES).map { it.label })
        assertEquals(listOf("Visible", "Layout", "Page title", "Name", "Count"), state.openLayoutsPage(SettingsSection.LAYOUT_COLLECTIONS).map { it.label })
        assertEquals(listOf("Visible", "Layout", "Page title", "Name", "Count", "App icons"), state.openLayoutsPage(SettingsSection.LAYOUT_TOOLS).map { it.label })
        assertEquals(listOf("Visible", "Layout", "List", "List art", "Page title", "Console", "Name", "Count", "Info", "Details", "Description", "Achievements", "Play time"), state.openLayoutsPage(SettingsSection.LAYOUT_GAMES_TAB).map { it.label })
        // Layouts' group rows carry each layout: Tools' own default is Grid, Home's and Collections' Minimal; the fixture's game list is List.
        assertEquals(listOf("Minimal", "List", "Carousel", "Minimal", "Grid"), state.openLayoutsPage(SettingsSection.MAIN_MENU).drop(1).take(5).map { it.secondary })
        state.selectLayoutsRow(SettingsKind.MENU_STYLE, MenuCategory.CONSOLES); state.padStep(NxButton.RIGHT)   // Consoles: Carousel to Minimal, no Backdrop
        assertEquals(MenuStyle.MINIMAL, settings.menuStyles[MenuCategory.CONSOLES])
        state.padStep(NxButton.RIGHT)                                    // and Minimal wraps to List
        assertEquals(MenuStyle.LIST, settings.menuStyles[MenuCategory.CONSOLES])
        state.padStep(NxButton.LEFT)
        state.padStep(NxButton.LEFT)
        assertEquals(MenuStyle.CAROUSEL, settings.menuStyles[MenuCategory.CONSOLES])
        state.selectLayoutsRow(SettingsKind.GAME_LIST_STYLE)             // Game lists: all four
        val seen = List(5) { state.padStep(NxButton.RIGHT); rows().first { it.kind == SettingsKind.GAME_LIST_STYLE }.secondary }
        assertEquals(listOf("Grid", "Carousel", "Minimal", "List", "Grid"), seen)
    }

    @Test fun layouts_page_shows_an_orientation_row_under_carousel_and_backdrop_only() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply {
            menuStyles = LIST_TABS + mapOf(MenuCategory.CONSOLES to MenuStyle.CAROUSEL)
            gameListStyle = MenuStyle.CAROUSEL; carouselArt = CarouselArt.WHEEL
        }
        val state = state(settings)
        state.load()
        val home = state.openLayoutsPage(SettingsSection.LAYOUT_HOME)
        assertEquals(
            listOf(SettingsKind.TAB_SHOWN, SettingsKind.MENU_STYLE, SettingsKind.SECTION, SettingsKind.HOME_GRID_ART, SettingsKind.SECTION,
                SettingsKind.SHELF_SHOWN, SettingsKind.SHELF_SHOWN, SettingsKind.SHELF_SHOWN, SettingsKind.SHELF_SHOWN, SettingsKind.SECTION, SettingsKind.TITLE_SHOWN, SettingsKind.TITLE_SHOWN, SettingsKind.SECTION, SettingsKind.INFO_SHOWN, SettingsKind.INFO_SHOWN, SettingsKind.INFO_SHOWN, SettingsKind.INFO_SHOWN, SettingsKind.HOME_STATS),
            home.map { it.kind },
        )
        val consoles = state.openLayoutsPage(SettingsSection.LAYOUT_CONSOLES)
        assertEquals(listOf(SettingsKind.TAB_SHOWN, SettingsKind.MENU_STYLE, SettingsKind.SECTION, SettingsKind.MENU_ORIENTATION, SettingsKind.CONTROLLER_ART, SettingsKind.SECTION, SettingsKind.TITLE_SHOWN, SettingsKind.TITLE_SHOWN), consoles.map { it.kind })
        assertEquals(listOf("Visible", "Layout", "Carousel", "Orientation", "Background", "Page title", "Name", "Count"), consoles.map { it.label })
        assertEquals(MenuCategory.CONSOLES, consoles[0].category)
        for (g in listOf(SettingsSection.LAYOUT_COLLECTIONS, SettingsSection.LAYOUT_TOOLS)) {
            val rows = state.openLayoutsPage(g)
            val tools = if (g == SettingsSection.LAYOUT_TOOLS) listOf(SettingsKind.APP_ICONS) else emptyList()   // Tools ends with App icons
            assertEquals(listOf(SettingsKind.TAB_SHOWN, SettingsKind.MENU_STYLE, SettingsKind.SECTION, SettingsKind.TITLE_SHOWN, SettingsKind.TITLE_SHOWN) + tools, rows.map { it.kind }, "$g")
            assertEquals(listOf("Visible", "Layout", "Page title", "Name", "Count") + tools.map { "App icons" }, rows.map { it.label })
        }
        val games = state.openLayoutsPage(SettingsSection.LAYOUT_GAMES_TAB)
        assertEquals(
            listOf(SettingsKind.TAB_SHOWN, SettingsKind.GAME_LIST_STYLE, SettingsKind.SECTION, SettingsKind.GAME_LIST_ORIENTATION, SettingsKind.CAROUSEL_ART, SettingsKind.GAME_LIST_BACKDROP, SettingsKind.SECTION, SettingsKind.TITLE_SHOWN, SettingsKind.TITLE_SHOWN, SettingsKind.TITLE_SHOWN, SettingsKind.SECTION, SettingsKind.INFO_SHOWN, SettingsKind.INFO_SHOWN, SettingsKind.INFO_SHOWN, SettingsKind.INFO_SHOWN),
            games.map { it.kind },
        )
        assertEquals(listOf("Visible", "Layout", "Carousel", "Orientation", "Art type", "Backdrop", "Page title", "Console", "Name", "Count", "Info", "Details", "Description", "Achievements", "Play time"), games.map { it.label })
        assertEquals(listOf("Horizontal", "Horizontal"), (consoles + games).filter { it.label == "Orientation" }.map { it.secondary })   // the default
    }

    @Test fun layouts_page_ends_with_extra_info_page_title_button_hints_then_reset() = runTest {
        val state = state(MemorySettings(ContentRef("Home")).apply { menuButtonHints = true; switcherLayout = SwitcherLayout.LIST })
        state.load()
        val rows = state.openLayoutsPage(SettingsSection.MAIN_MENU)
        assertEquals(SettingsKind.RESET_DEFAULTS, rows.last().kind)
        assertEquals(listOf(SettingsKind.LAYOUT_TOP_ROW, SettingsKind.LAYOUT_BUTTON_HINTS, SettingsKind.LAYOUT_SWITCHER), rows.dropLast(1).takeLast(3).map { it.kind })
        // The top row's and hints' pages and the Game Switcher's: their value rows all cycle.
        val chrome = state.openLayoutsPage(SettingsSection.LAYOUT_TOP_ROW) + state.openLayoutsPage(SettingsSection.LAYOUT_BUTTON_HINTS)
        assertEquals(listOf(SettingsKind.TAB_WORDS, SettingsKind.TAB_NAME, SettingsKind.RECENT_ICON, SettingsKind.SEARCH_ICON, SettingsKind.LAYOUT_OPTIONS, SettingsKind.ACHIEVEMENTS_PANEL, SettingsKind.BUTTON_HINTS), chrome.map { it.kind })
        val switcher = state.openLayoutsPage(SettingsSection.LAYOUT_SWITCHER)
        assertEquals(listOf(SettingsKind.SWITCHER_LAYOUT, SettingsKind.SECTION, SettingsKind.INFO_SHOWN, SettingsKind.INFO_SHOWN, SettingsKind.INFO_SHOWN), switcher.map { it.kind })
        assertTrue((chrome + switcher).filter { it.selectable }.all { settingsNxRow(it).cycleable })
        val consoles = state.openLayoutsPage(SettingsSection.LAYOUT_CONSOLES)
        val controller = consoles.single { it.kind == SettingsKind.CONTROLLER_ART }
        assertEquals(SettingsRow(SettingsKind.CONTROLLER_ART, "Background", "Controller", category = MenuCategory.CONSOLES), controller)
        assertEquals(consoles.indexOfFirst { it.kind == SettingsKind.MENU_STYLE && it.category == MenuCategory.CONSOLES } + 2, consoles.indexOf(controller))   // List: its label, no orientation row between
    }

    // The Consoles background row shows while the Consoles tab is shown and its layout is List or Carousel (not Grid).
    @Test fun the_consoles_background_row_shows_under_a_list_or_carousel_consoles_layout() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        for (style in MenuStyles.MAIN_MENU_STYLES) for (shown in listOf(true, false)) {
            settings.menuStyles = LIST_TABS + (MenuCategory.CONSOLES to style)
            settings.setTabShown(MenuCategory.CONSOLES, shown)
            state.openSettings(SettingsSection.LAYOUT_CONSOLES)
            assertEquals(shown && style != MenuStyle.GRID && style != MenuStyle.MINIMAL, state.layoutsRows().any { it.kind == SettingsKind.CONTROLLER_ART }, "$style shown=$shown")
        }
    }

    // Layouts → Apps → App icons: Original (the default) or Minimal, shown with the tab hidden too; Layouts' Reset to
    // defaults brings Original back, Appearance's leaves it.
    @Test fun layouts_tools_app_icons_cycles_and_resets() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        settings.setTabShown(MenuCategory.TOOLS, false)
        state.openSettings(SettingsSection.LAYOUT_TOOLS)
        val i = assertIs<Screen.Settings>(state.screen.value).rows.indexOfFirst { it.kind == SettingsKind.APP_ICONS }
        assertTrue(i >= 0)
        state.select(i); state.padStep(NxButton.RIGHT)
        assertEquals(com.nxredux.mobile.settings.AppIconStyle.MINIMAL, settings.appIconStyle)
        assertEquals("Minimal", assertIs<Screen.Settings>(state.screen.value).rows[i].secondary)
        state.openSettings(SettingsSection.APPEARANCE)
        assertTrue(assertIs<Screen.Settings>(state.screen.value).rows.none { it.kind == SettingsKind.APP_ICONS })
        state.select(assertIs<Screen.Settings>(state.screen.value).rows.indexOfFirst { it.kind == SettingsKind.RESET_DEFAULTS }); state.onButton(NxButton.A); state.onButton(NxButton.A)
        assertEquals(com.nxredux.mobile.settings.AppIconStyle.MINIMAL, settings.appIconStyle)
        state.openSettings(SettingsSection.MAIN_MENU)
        state.select(assertIs<Screen.Settings>(state.screen.value).rows.indexOfFirst { it.kind == SettingsKind.RESET_DEFAULTS }); state.onButton(NxButton.A); state.onButton(NxButton.A)
        assertEquals(com.nxredux.mobile.settings.AppIconStyle.ORIGINAL, settings.appIconStyle)
    }

    @Test fun controller_row_cycles_controller_background_none_and_keeps_the_selection() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.LAYOUT_CONSOLES)
        fun rows() = assertIs<Screen.Settings>(state.screen.value).rows
        val i = rows().indexOfFirst { it.kind == SettingsKind.CONTROLLER_ART }
        state.select(i)
        assertEquals("Controller", rows()[i].secondary)
        state.padStep(NxButton.RIGHT)
        assertEquals(ConsoleArt.BACKGROUND, settings.consoleArt)
        assertEquals("Background", rows()[i].secondary)
        state.padStep(NxButton.RIGHT); assertEquals(ConsoleArt.NONE, settings.consoleArt)
        state.padStep(NxButton.RIGHT); assertEquals(ConsoleArt.CONTROLLER, settings.consoleArt)
        state.padStep(NxButton.LEFT); assertEquals(ConsoleArt.NONE, settings.consoleArt)
        assertEquals(i, state.selection.value.index)
    }

    @Test fun orientation_rows_flip_and_keep_the_selection_on_the_cycled_row() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.MAIN_MENU)
        fun rows() = assertIs<Screen.Settings>(state.screen.value).rows
        val consoles = state.selectLayoutsRow(SettingsKind.MENU_STYLE, MenuCategory.CONSOLES)
        assertEquals(7, rows().size)                                      // List: tab, layout, its label, background, the Page title group; no orientation row
        assertTrue(rows().none { it.kind == SettingsKind.MENU_ORIENTATION })
        state.padStep(NxButton.RIGHT); state.padStep(NxButton.RIGHT)    // List, Grid, Carousel
        assertEquals(8, rows().size)                                      // the orientation row in, above the background row
        assertEquals(consoles, state.selection.value.index)              // the row appeared below: the highlight stays
        assertEquals(SettingsKind.MENU_ORIENTATION, rows()[consoles + 2].kind)
        state.select(consoles + 2); state.padStep(NxButton.RIGHT)
        assertEquals(MenuOrientation.VERTICAL, settings.menuOrientations[MenuCategory.CONSOLES])
        assertEquals("Vertical", rows()[consoles + 2].secondary)
        assertEquals(consoles + 2, state.selection.value.index)
        state.padStep(NxButton.RIGHT)
        assertEquals(MenuOrientation.HORIZONTAL, settings.menuOrientations[MenuCategory.CONSOLES])
        state.padStep(NxButton.LEFT)
        assertEquals(MenuOrientation.VERTICAL, settings.menuOrientations[MenuCategory.CONSOLES])
        state.select(consoles); state.padStep(NxButton.RIGHT); state.padStep(NxButton.RIGHT)   // Carousel to Minimal, wrapping to List: the row goes
        assertEquals(7, rows().size)
        assertTrue(rows().none { it.kind == SettingsKind.MENU_ORIENTATION })
        assertEquals(consoles, state.selection.value.index)
        assertEquals(MenuOrientation.VERTICAL, settings.menuOrientations[MenuCategory.CONSOLES])   // kept
        state.padStep(NxButton.RIGHT); state.padStep(NxButton.RIGHT)   // back to Carousel: it returns as it was
        assertEquals("Vertical", rows()[consoles + 2].secondary)
        fun at(kind: SettingsKind) = rows().indexOfFirst { it.kind == kind }
        state.selectLayoutsRow(SettingsKind.GAME_LIST_STYLE)
        state.padStep(NxButton.RIGHT); state.padStep(NxButton.RIGHT)   // List, Grid, Carousel
        assertEquals(at(SettingsKind.GAME_LIST_BACKDROP) - 2, at(SettingsKind.GAME_LIST_ORIENTATION))   // the orientation row in under the layout, above Art type and Backdrop
        assertEquals(at(SettingsKind.GAME_LIST_STYLE) + 2, at(SettingsKind.GAME_LIST_ORIENTATION))   // under the Carousel label
        assertEquals(at(SettingsKind.GAME_LIST_STYLE), state.selection.value.index)
        state.select(at(SettingsKind.GAME_LIST_ORIENTATION)); state.padStep(NxButton.RIGHT)
        assertEquals(MenuOrientation.VERTICAL, settings.gameListOrientation)
        assertEquals("Vertical left", rows()[at(SettingsKind.GAME_LIST_ORIENTATION)].secondary)
        state.select(at(SettingsKind.GAME_LIST_STYLE)); state.padStep(NxButton.RIGHT)   // Minimal: the rows go
        assertEquals(listOf(SettingsKind.TAB_SHOWN, SettingsKind.GAME_LIST_STYLE, SettingsKind.SECTION, SettingsKind.TITLE_SHOWN, SettingsKind.TITLE_SHOWN, SettingsKind.TITLE_SHOWN, SettingsKind.SECTION, SettingsKind.INFO_SHOWN, SettingsKind.INFO_SHOWN, SettingsKind.INFO_SHOWN, SettingsKind.INFO_SHOWN), rows().map { it.kind })   // Minimal: no List art, no orientation
        state.padStep(NxButton.RIGHT)                                   // List
        assertEquals(listOf(SettingsKind.TAB_SHOWN, SettingsKind.GAME_LIST_STYLE, SettingsKind.SECTION, SettingsKind.LIST_ART, SettingsKind.SECTION, SettingsKind.TITLE_SHOWN, SettingsKind.TITLE_SHOWN, SettingsKind.TITLE_SHOWN, SettingsKind.SECTION, SettingsKind.INFO_SHOWN, SettingsKind.INFO_SHOWN, SettingsKind.INFO_SHOWN, SettingsKind.INFO_SHOWN), rows().map { it.kind })
        assertEquals(at(SettingsKind.GAME_LIST_STYLE), state.selection.value.index)
        assertEquals(MenuOrientation.VERTICAL, settings.gameListOrientation)
    }

    private fun layoutsLabels(state: AppState, section: SettingsSection = SettingsSection.LAYOUT_GAMES_TAB) = state.openLayoutsPage(section).map { it.label to it.secondary }

    @Test fun layouts_game_lists_carousel_has_orientation_art_type_and_backdrop_rows() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { gameListStyle = MenuStyle.CAROUSEL }
        val state = state(settings)
        state.load()
        assertEquals(
            listOf("Visible" to "Show", "Layout" to "Carousel", "Carousel" to null, "Orientation" to "Horizontal", "Art type" to "3D box art", "Backdrop" to "On", "Page title" to null, "Console" to "Show", "Name" to "Show", "Count" to "Hide", "Info" to null, "Details" to "Show", "Description" to "Show", "Achievements" to "Show", "Play time" to "Show"),
            layoutsLabels(state),
        )
        settings.carouselArt = CarouselArt.SQUARE   // a card type: still a Carousel
        assertEquals("Carousel", layoutsLabels(state).first { it.first == "Layout" }.second)
        for (style in listOf(MenuStyle.LIST, MenuStyle.GRID, MenuStyle.MINIMAL)) {
            settings.gameListStyle = style
            val labels = layoutsLabels(state).map { it.first }
            assertTrue("Orientation" !in labels && "Backdrop" !in labels, "$style")
            assertEquals(style == MenuStyle.GRID, "Art type" in labels, "$style")
        }
    }

    // The Grid's own Art type, right under its Layout row: Square art (the Grid as it was) or Landscape art.
    @Test fun layouts_game_lists_grid_has_its_art_type_row() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { gameListStyle = MenuStyle.GRID }
        val state = state(settings)
        state.load()
        assertEquals(
            listOf("Visible" to "Show", "Layout" to "Grid", "Grid" to null, "Art type" to "Square art", "Page title" to null, "Console" to "Show", "Name" to "Show", "Count" to "Hide", "Info" to null, "Details" to "Show", "Description" to "Show", "Achievements" to "Show", "Play time" to "Show"),
            layoutsLabels(state),
        )
        state.openSettings(SettingsSection.LAYOUT_GAMES_TAB)
        val a = state.selectLayoutsRow(SettingsKind.GRID_ART)
        assertTrue(settingsNxRow(state.layoutsRows()[a]).cycleable)
        state.padStep(NxButton.RIGHT)
        assertEquals(GridArt.LANDSCAPE, settings.gameListGridArt)
        assertEquals("Landscape art", state.layoutsRows()[a].secondary)
        assertEquals(GridArt.LANDSCAPE, state.artLayout.value.grid)          // the screens draw what the row says
        state.padStep(NxButton.RIGHT)
        assertEquals(GridArt.SQUARE, settings.gameListGridArt)
        assertEquals(CarouselArt.DEFAULT, settings.carouselArt)              // the Carousel's own is untouched
        assertEquals(
            "What each game shows in the Grid. Landscape tiles are two squares wide.",
            settingsInfo(state.layoutsRows()[a]).detail,
        )
        state.padStep(NxButton.RIGHT)
        assertEquals(GridArt.LANDSCAPE, settings.gameListGridArt)
        state.openSettings(SettingsSection.MAIN_MENU)
        state.selectLayoutsRow(SettingsKind.RESET_DEFAULTS); state.onButton(NxButton.A); state.onButton(NxButton.A)   /* asks, then Reset */
        assertEquals(GridArt.SQUARE, settings.gameListGridArt)               // Reset to defaults puts Square back
    }

    @Test fun art_type_and_backdrop_rows_step_their_values_and_update_what_the_list_draws() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { gameListStyle = MenuStyle.CAROUSEL }
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.LAYOUT_GAMES_TAB)
        val a = state.selectLayoutsRow(SettingsKind.CAROUSEL_ART)
        val order = listOf("2D box art", "Wheel", "Mix", "Square art", "Landscape art", "Portrait art", "3D box art")
        assertEquals(order, List(7) { state.padStep(NxButton.RIGHT); state.layoutsRows()[a].secondary })
        state.padStep(NxButton.LEFT); assertEquals(CarouselArt.PORTRAIT, settings.carouselArt)
        assertEquals(CarouselArt.PORTRAIT, state.artLayout.value.carousel)   // the screens draw what the row says
        state.padStep(NxButton.RIGHT); assertEquals(CarouselArt.BOX3D, settings.carouselArt)
        val b = state.selectLayoutsRow(SettingsKind.GAME_LIST_BACKDROP)
        assertEquals("On", state.layoutsRows()[b].secondary)
        state.padStep(NxButton.RIGHT)
        assertFalse(settings.gameListBackdrop); assertFalse(state.artLayout.value.picture)
        assertEquals("Off", state.layoutsRows()[b].secondary)
        state.onButton(NxButton.A)
        assertTrue(settings.gameListBackdrop); assertTrue(state.artLayout.value.picture)
    }

    @Test fun the_game_list_style_row_cycles_list_grid_carousel_minimal_never_backdrop() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { gameListStyle = MenuStyle.LIST }
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.LAYOUT_GAMES_TAB)
        state.selectLayoutsRow(SettingsKind.GAME_LIST_STYLE)
        assertEquals(listOf("Grid", "Carousel", "Minimal", "List"), List(4) { state.padStep(NxButton.RIGHT); state.layoutsRows().first { it.kind == SettingsKind.GAME_LIST_STYLE }.secondary })
        assertEquals(MenuStyle.LIST, settings.gameListStyle)
    }

    @Test fun reset_to_defaults_puts_back_carousel_3d_box_and_backdrop_on() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { gameListStyle = MenuStyle.CAROUSEL; carouselArt = CarouselArt.WHEEL; gameListBackdrop = false }
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.MAIN_MENU)
        state.select(assertIs<Screen.Settings>(state.screen.value).rows.lastIndex); state.onButton(NxButton.A); state.onButton(NxButton.A)   // asks, then Reset
        assertEquals(MenuStyle.CAROUSEL, settings.gameListStyle)
        assertEquals(CarouselArt.BOX3D, settings.carouselArt)
        assertTrue(settings.gameListBackdrop)
        assertEquals(CarouselArt.BOX3D, state.artLayout.value.carousel); assertTrue(state.artLayout.value.picture)
    }
}
