package com.nxredux.mobile.ui

import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.runner.CoreRegistry
import com.nxredux.mobile.runner.WiiPad
import com.nxredux.mobile.settings.AccentPreset
import com.nxredux.mobile.settings.AppSettings
import com.nxredux.mobile.settings.CarouselArt
import com.nxredux.mobile.settings.ConsoleArt
import com.nxredux.mobile.settings.GameListArt
import com.nxredux.mobile.settings.InfoElement
import com.nxredux.mobile.settings.InfoKey
import com.nxredux.mobile.settings.InfoPage
import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.settings.MenuOrientation
import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.settings.MenuStyles
import com.nxredux.mobile.settings.PadTheme
import com.nxredux.mobile.settings.SecondaryAccent
import com.nxredux.mobile.settings.SecondaryPreset
import com.nxredux.mobile.settings.VerticalListAlignment
import com.nxredux.mobile.skin.SkinTweak
import com.nxredux.mobile.skin.SkinTweaks
import com.nxredux.mobile.storage.Recent
import com.nxredux.mobile.ui.components.Hint
import com.nxredux.mobile.ui.components.ListSelection
import com.nxredux.mobile.ui.pad.NxButton
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest

/** Settings → Appearance: its rows, the pad skin, Button layout, and Reset to defaults there and on Layouts. */
@OptIn(ExperimentalCoroutinesApi::class)
class AppStateAppearanceTest : AppStateRig() {
    // Pad skin On: the skin is round every page after setup, the tools (Settings among them) too; Off: none anywhere.
    @Test fun the_pad_skin_shows_on_the_menu_and_every_tool() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { padSkin = true }
        val state = state(settings)
        state.load()
        assertIs<Screen.Systems>(state.screen.value)
        assertEquals(true, state.menuPadShown())                           // the menu
        state.openSettingsMenu()
        assertEquals(true, state.menuPadShown())                           // Apps → NX Settings
        for (section in listOf(SettingsSection.LIBRARY, SettingsSection.EMULATORS, SettingsSection.MAIN_MENU, SettingsSection.LAYOUT_HOME, SettingsSection.SYSTEM,
            SettingsSection.CONTROLS, SettingsSection.BUTTON_LAYOUT, SettingsSection.APPEARANCE)) {
            state.openSettings(section)
            assertEquals(true, state.menuPadShown(), "$section")
        }
        settings.padSkin = false
        state.openSettings(SettingsSection.CONTROLS)
        assertEquals(false, state.menuPadShown())                          // off is off there too
    }

    @Test fun the_appearance_rows() = runTest {
        val state = state(MemorySettings(ContentRef("Home")))
        state.load()
        state.openSettings(SettingsSection.APPEARANCE)
        assertEquals(
            listOf(
                SettingsRow(SettingsKind.PAD_SKIN, "Pad skin", "On"),
                SettingsRow(SettingsKind.PAD_THEME, "Pad theme", "NX Carbon"),
                SettingsRow(SettingsKind.ACCENT, "Accent", "White"),
                SettingsRow(SettingsKind.SECONDARY_ACCENT, "Secondary accent", "Auto"),
                SettingsRow(SettingsKind.BUTTON_LAYOUT, "Button layout", "Default"),
                SettingsRow(SettingsKind.UNSELECTED_ART, "Unselected art", "Row focus"),
                SettingsRow(SettingsKind.RESET_DEFAULTS, "Reset to defaults", note = appearanceResetScope(padShown = true)),
            ),
            assertIs<Screen.Settings>(state.screen.value).rows,
        )
    }

    @Test fun the_pad_theme_row_cycles_and_persists() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.APPEARANCE)
        assertEquals(SettingsRow(SettingsKind.PAD_THEME, "Pad theme", "NX Carbon"), assertIs<Screen.Settings>(state.screen.value).rows[1])
        state.select(1); state.padStep(NxButton.RIGHT)
        assertEquals(PadTheme.NX_ONYX, settings.padTheme)
        assertEquals("NX Onyx", assertIs<Screen.Settings>(state.screen.value).rows[1].secondary)
        for ((theme, label) in listOf(PadTheme.NX_OBSIDIAN to "NX Obsidian", PadTheme.NX_PLASMA to "NX Plasma", PadTheme.NX_EMBER to "NX Ember", PadTheme.NX_VOLT to "NX Volt", PadTheme.NX_TIDE to "NX Tide")) {
            state.padStep(NxButton.RIGHT)
            assertEquals(theme, settings.padTheme)
            assertEquals(label, assertIs<Screen.Settings>(state.screen.value).rows[1].secondary)
            assertEquals(ListSelection(1, 7), state.selection.value)
        }
        state.padStep(NxButton.RIGHT)                                       // past the last: back to the first
        assertEquals(PadTheme.NX_CARBON, settings.padTheme)
        assertEquals("NX Carbon", assertIs<Screen.Settings>(state.screen.value).rows[1].secondary)
        assertEquals(ListSelection(1, 7), state.selection.value)
    }

    @Test fun appearance_value_rows_step_on_left_and_right() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.APPEARANCE)
        state.select(1)
        state.padStep(NxButton.LEFT); assertEquals(PadTheme.NX_TIDE, settings.padTheme)
        state.padStep(NxButton.RIGHT); assertEquals(PadTheme.NX_CARBON, settings.padTheme)
        assertEquals(ListSelection(1, 7), state.selection.value)   // the row stays highlighted
    }

    // Pad skin On / Off: Off is the full-screen overlay pad, no skin, so Pad theme goes while it is Off; Reset turns it On.
    @Test fun the_pad_skin_row_turns_the_skin_off_and_hides_the_theme() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.APPEARANCE)
        fun rows() = assertIs<Screen.Settings>(state.screen.value).rows
        assertEquals(SettingsRow(SettingsKind.PAD_SKIN, "Pad skin", "On"), rows()[0])
        assertEquals(SettingsKind.PAD_THEME, rows()[1].kind)
        state.select(0); state.onButton(NxButton.A)
        assertEquals(false, settings.padSkin)
        assertEquals(SettingsRow(SettingsKind.PAD_SKIN, "Pad skin", "Off"), rows()[0])
        assertEquals(null, rows().firstOrNull { it.kind == SettingsKind.PAD_THEME })
        state.select(rows().indexOfFirst { it.kind == SettingsKind.RESET_DEFAULTS }); state.onButton(NxButton.A); state.onButton(NxButton.A)   /* asks, then Reset */
        assertEquals(true, settings.padSkin)
        assertEquals(SettingsKind.PAD_THEME, rows()[1].kind)
    }

    // A controller hides the pad's rows: Reset to defaults names only what shows and leaves the pad's settings alone.
    @Test fun appearance_reset_with_a_controller_leaves_the_hidden_pad_settings() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.onControllerConnected(true)
        state.openSettings(SettingsSection.APPEARANCE)
        settings.padSkin = false
        settings.skinTweaks = "kept"
        settings.unselectedArt = com.nxredux.mobile.settings.UnselectedArt.entries.first { it != com.nxredux.mobile.settings.UnselectedArt.DEFAULT }
        fun page() = assertIs<Screen.Settings>(state.screen.value)
        val reset = page().rows.indexOfFirst { it.kind == SettingsKind.RESET_DEFAULTS }
        assertEquals("Accent, Secondary accent and Unselected art go back to their defaults.", settingsResetAsk(page(), reset)?.text)
        state.select(reset); state.onButton(NxButton.A); state.onButton(NxButton.A)   /* asks, then Reset */
        assertEquals(false, settings.padSkin)
        assertEquals("kept", settings.skinTweaks)
        assertEquals(com.nxredux.mobile.settings.UnselectedArt.DEFAULT, settings.unselectedArt)
    }

    @Test fun the_accent_row_is_a_value_row_on_appearance_and_not_on_layouts() = runTest {
        val state = state(MemorySettings(ContentRef("Home")))
        state.load()
        state.openSettings(SettingsSection.APPEARANCE)
        val accent = assertIs<Screen.Settings>(state.screen.value).rows.first { it.kind == SettingsKind.ACCENT }
        assertEquals(true, settingsNxRow(accent).cycleable)
        state.openSettings(SettingsSection.MAIN_MENU)
        assertTrue(assertIs<Screen.Settings>(state.screen.value).rows.none { it.kind == SettingsKind.ACCENT })   // not on Layouts
    }

    @Test fun accent_row_cycles_through_the_presets_and_keeps_the_selection() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.APPEARANCE)
        fun rows() = assertIs<Screen.Settings>(state.screen.value).rows
        val i = rows().indexOfFirst { it.kind == SettingsKind.ACCENT }
        state.select(i)
        val seen = mutableListOf<String?>()
        repeat(AccentPreset.entries.size) {
            seen += rows()[i].secondary
            state.padStep(NxButton.RIGHT)
        }
        assertEquals(listOf<String?>("White", "Red", "Orange", "Amber", "Lime", "Teal", "Sky", "Violet", "Pink"), seen)
        assertEquals(AccentPreset.WHITE, settings.accent)   // wrapped round
        assertEquals(i, state.selection.value.index)
        state.padStep(NxButton.LEFT)
        assertEquals(AccentPreset.PINK, settings.accent)
        assertEquals("Pink", rows()[i].secondary)
        state.padStep(NxButton.RIGHT)
        assertEquals(AccentPreset.WHITE, settings.accent)
        state.padStep(NxButton.RIGHT)                                         // its swatches: A then RIGHT steps, no picker
        assertNull(state.chooser.value)
        assertEquals(AccentPreset.RED, settings.accent)
    }

    @Test fun secondary_accent_row_cycles_auto_then_the_presets_and_keeps_the_selection() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        assertEquals(SecondaryAccent.Auto, settings.secondaryAccent)   // a fresh store
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.APPEARANCE)
        fun rows() = assertIs<Screen.Settings>(state.screen.value).rows
        val i = rows().indexOfFirst { it.kind == SettingsKind.SECONDARY_ACCENT }
        assertEquals(rows().indexOfFirst { it.kind == SettingsKind.ACCENT } + 1, i)   // directly under Accent
        assertEquals(true, settingsNxRow(rows()[i]).cycleable)
        state.select(i)
        val seen = mutableListOf<String?>()
        repeat(SecondaryAccent.entries.size) {
            seen += rows()[i].secondary
            state.padStep(NxButton.RIGHT)
        }
        assertEquals(listOf<String?>("Auto", "Teal", "Red", "Rust", "Bronze", "Moss", "Navy", "Plum", "Wine", "Graphite"), seen)
        assertEquals(SecondaryAccent.Auto, settings.secondaryAccent)   // wrapped round
        assertEquals(i, state.selection.value.index)
        settings.secondaryAccent = SecondaryAccent.Auto
        state.padStep(NxButton.LEFT)
        assertEquals(SecondaryAccent.Preset(SecondaryPreset.GRAPHITE), settings.secondaryAccent)   // Auto <- Graphite
        assertEquals("Graphite", rows()[i].secondary)
        state.padStep(NxButton.RIGHT)
        assertEquals(SecondaryAccent.Auto, settings.secondaryAccent)                        // Graphite -> Auto
        state.padStep(NxButton.RIGHT)
        assertEquals(SecondaryAccent.Preset(SecondaryPreset.TEAL), settings.secondaryAccent)
    }

    private fun assertAppearanceAtDefaults(settings: AppSettings) {
        assertEquals(true, settings.padSkin)
        assertEquals(PadTheme.NX_CARBON, settings.padTheme)
        assertEquals(AccentPreset.WHITE, settings.accent)
        assertEquals(SecondaryAccent.Auto, settings.secondaryAccent)
    }

    private fun assertLayoutsAtDefaults(settings: AppSettings) {
        assertEquals(MenuStyle.MINIMAL, MenuStyles.styleOf(settings.menuStyles, MenuCategory.HOME))
        assertEquals(MenuStyle.CAROUSEL, MenuStyles.styleOf(settings.menuStyles, MenuCategory.CONSOLES))
        assertEquals(MenuStyle.MINIMAL, MenuStyles.styleOf(settings.menuStyles, MenuCategory.COLLECTIONS))
        assertEquals(MenuStyle.GRID, MenuStyles.styleOf(settings.menuStyles, MenuCategory.TOOLS))
        for (c in listOf(MenuCategory.CONSOLES, MenuCategory.COLLECTIONS, MenuCategory.TOOLS))
            assertEquals(MenuOrientation.HORIZONTAL, MenuStyles.orientationOf(settings.menuOrientations, c), c.name)
        assertEquals(MenuStyle.CAROUSEL, settings.gameListStyle)
        assertEquals(MenuOrientation.HORIZONTAL, settings.gameListOrientation)
        assertEquals(VerticalListAlignment.LEFT, settings.gameListVerticalAlignment)
        assertEquals(VerticalListAlignment.LEFT, settings.homeCarouselAlignment)
        assertEquals(ConsoleArt.CONTROLLER, settings.consoleArt)
        assertEquals(GameListArt.SCREENSHOT, settings.gameListArt)
        assertEquals(CarouselArt.BOX3D, settings.carouselArt)
        assertTrue(settings.gameListBackdrop)
        assertEquals(listOf(true, true, true, true), listOf(settings.showHomeTab, settings.showConsolesTab, settings.showCollectionsTab, settings.showToolsTab))
        assertEquals(com.nxredux.mobile.settings.InfoToggles.DEFAULT_TITLE_HIDDEN, settings.titleHidden)
        assertEquals(true, settings.menuButtonHints)
        assertEquals(emptySet(), settings.infoHidden)
        assertEquals(true, settings.menuHomeStats)
        assertEquals(true, settings.menuTabWords)
        assertEquals(true, settings.menuTabName)
        assertEquals(emptySet(), settings.infoHidden)
    }

    @Test fun a_fresh_install_shows_every_appearance_and_layouts_default() = runTest {
        val settings = freshSettings()
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.APPEARANCE)
        assertEquals(listOf("On", "NX Carbon", "White"), assertIs<Screen.Settings>(state.screen.value).rows.take(3).map { it.secondary })
        fun page(section: SettingsSection) = state.openLayoutsPage(section).map { it.label to it.secondary }
        assertEquals(
            listOf(
                "Tabs" to null, "Home" to "Minimal", "Games" to "Backdrop", "Consoles" to "Carousel", "Collections" to "Minimal", "Apps" to "Grid", "Every page" to null,
                "Top row" to "Show", "Button hints" to "Show", "Game Switcher" to "Full screen", "Reset to defaults" to null,
            ),
            page(SettingsSection.MAIN_MENU),
        )
        assertEquals(
            listOf("Visible" to "Show", "Layout" to "Minimal", "Shelves" to null, "New" to "Show", "Not started" to "Show", "Most played" to "Show", "Pick up again" to "Show", "Page title" to null, "Console" to "Show", "Name" to "Show", "Info" to null, "Details" to "Show", "Description" to "Show", "Achievements" to "Show", "Play time" to "Show", "Stats" to "Show"),
            page(SettingsSection.LAYOUT_HOME),
        )
        assertEquals(listOf("Visible" to "Show", "Layout" to "Carousel", "Carousel" to null, "Orientation" to "Horizontal", "Background" to "Controller", "Page title" to null, "Name" to "Show", "Count" to "Hide"), page(SettingsSection.LAYOUT_CONSOLES))
        assertEquals(
            listOf("Visible" to "Show", "Layout" to "Minimal", "Page title" to null, "Name" to "Show", "Count" to "Hide"),
            page(SettingsSection.LAYOUT_COLLECTIONS),
        )
        assertEquals(listOf("Visible" to "Show", "Layout" to "Grid", "Page title" to null, "Name" to "Show", "Count" to "Hide", "App icons" to "Original"), page(SettingsSection.LAYOUT_TOOLS))
        assertEquals(
            listOf("Visible" to "Show", "Layout" to "Carousel", "Carousel" to null, "Orientation" to "Horizontal", "Art type" to "3D box art", "Backdrop" to "On", "Page title" to null, "Console" to "Show", "Name" to "Show", "Count" to "Hide", "Info" to null, "Details" to "Show", "Description" to "Show", "Achievements" to "Show", "Play time" to "Show"),
            page(SettingsSection.LAYOUT_GAMES_TAB),
        )
        assertEquals(
            listOf("Tabs" to "Show", "Tab name" to "Show", "Recent icon" to "Show", "Search icon" to "Show", "Layout icon" to "Show", "Details icon" to "Show"),
            page(SettingsSection.LAYOUT_TOP_ROW),
        )
        assertEquals(listOf("Button hints" to "Show"), page(SettingsSection.LAYOUT_BUTTON_HINTS))
        assertEquals(listOf("Layout" to "Full screen", "Info" to null, "Details" to "Show", "Achievements" to "Show", "Play time" to "Show"), page(SettingsSection.LAYOUT_SWITCHER))
        assertLayoutsAtDefaults(settings)
    }

    @Test fun appearance_and_layouts_end_with_reset_to_defaults() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        for (section in listOf(SettingsSection.APPEARANCE, SettingsSection.MAIN_MENU)) {
            state.openSettings(section)
            val rows = assertIs<Screen.Settings>(state.screen.value).rows
            assertEquals(SettingsKind.RESET_DEFAULTS, rows.last().kind, section.name)
            assertEquals("Reset to defaults", rows.last().label, section.name)
            assertEquals(1, rows.count { it.kind == SettingsKind.RESET_DEFAULTS }, section.name)
            assertEquals(listOf(Hint(NxButton.B, "Back"), Hint(NxButton.A, "Select")), settingsHints(rows, rows.lastIndex))
        }
    }

    // Layouts is its own category, so Appearance's reset leaves it (NX Redux's neither recurses).
    @Test fun appearance_reset_puts_only_the_appearance_options_back() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { changeEveryAppearanceOption() }
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.APPEARANCE)
        val reset = assertIs<Screen.Settings>(state.screen.value).rows.lastIndex
        state.select(reset); state.onButton(NxButton.A)
        assertTrue(assertIs<Screen.Settings>(state.screen.value).confirmReset)   // asks first
        state.onButton(NxButton.A)
        assertAppearanceAtDefaults(settings)
        assertEquals(MenuStyle.GRID, settings.gameListStyle)                // Layouts' options stay
        assertEquals(ConsoleArt.NONE, settings.consoleArt)
        assertEquals(com.nxredux.mobile.settings.InfoToggles.titleHiddenAfterPageTitle(false), settings.titleHidden)
        assertEquals(true, settings.menuButtonHints)
        assertEquals(setOf(InfoKey(InfoPage.HOME, InfoElement.DESCRIPTION)), settings.infoHidden)
        val page = assertIs<Screen.Settings>(state.screen.value)
        assertEquals(SettingsSection.APPEARANCE, page.section); assertFalse(page.confirmReset)   // the question gone, no page change
        assertEquals(listOf("On", "NX Carbon", "White"), page.rows.take(3).map { it.secondary })   // the rows re-read
        assertEquals(ListSelection(page.rows.lastIndex, page.rows.size), state.selection.value)   // still on the reset row (Pad theme back above it)
    }

    @Test fun layouts_reset_puts_only_the_layouts_options_back() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { changeEveryAppearanceOption() }
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.MAIN_MENU)
        state.select(assertIs<Screen.Settings>(state.screen.value).rows.lastIndex); state.onButton(NxButton.A); state.onButton(NxButton.A)   // asks, then Reset
        assertLayoutsAtDefaults(settings)                     // Page title and Button hints too
        assertEquals(PadTheme.NX_EMBER, settings.padTheme)       // Appearance's own options stay
        assertEquals(AccentPreset.RED, settings.accent)
        assertEquals(SecondaryAccent.Auto, settings.secondaryAccent)
        val page = assertIs<Screen.Settings>(state.screen.value)
        assertEquals(SettingsSection.MAIN_MENU, page.section)
        // The orientation rows the defaults bring push the reset row down: the highlight follows it.
        assertEquals(SettingsKind.RESET_DEFAULTS, page.rows[state.selection.value.index].kind)
        assertEquals(ListSelection(page.rows.lastIndex, page.rows.size), state.selection.value)
    }

    /** A [SkinEditorLauncher] that records what it was asked to open. */
    private class RecordingSkinEditor : SkinEditorLauncher {
        val opened = mutableListOf<Pair<SkinEditRequest, String>>()
        override fun open(request: SkinEditRequest, title: String) { opened += request to title }
    }

    /** The Button layout page, its Console row cycled to [name]. */
    private fun AppState.buttonLayoutOn(name: String) {
        openSettings(SettingsSection.BUTTON_LAYOUT)
        select(0)
        var guard = 0
        while (assertIs<Screen.Settings>(screen.value).rows[0].secondary != name) { padStep(NxButton.RIGHT); check(++guard < 200) { "no $name" } }
    }

    // Appearance → Button layout opens its page: Console, Portrait, Landscape, Reset console; B goes back to the row.
    @Test fun appearance_button_layout_row_opens_its_page() = runTest {
        val settings = freshSettings()
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.APPEARANCE)
        val rows = assertIs<Screen.Settings>(state.screen.value).rows
        assertEquals(SettingsRow(SettingsKind.BUTTON_LAYOUT, "Button layout", "Default"), rows[4])
        assertEquals(SettingsKind.RESET_DEFAULTS, rows.last().kind)
        state.select(4)
        state.onButton(NxButton.A)
        assertEquals(SettingsSection.BUTTON_LAYOUT, assertIs<Screen.Settings>(state.screen.value).section)
        state.buttonLayoutOn("Game Boy Advance")
        assertEquals(
            listOf(
                SettingsRow(SettingsKind.BUTTON_LAYOUT_CONSOLE, "Console", "Game Boy Advance"),
                SettingsRow(SettingsKind.BUTTON_LAYOUT_ORIENTATION, "Portrait", landscape = false),
                SettingsRow(SettingsKind.BUTTON_LAYOUT_ORIENTATION, "Landscape", landscape = true),
                SettingsRow(SettingsKind.BUTTON_LAYOUT_RESET, "Reset console"),
            ),
            assertIs<Screen.Settings>(state.screen.value).rows,
        )
        state.onButton(NxButton.B)
        val back = assertIs<Screen.Settings>(state.screen.value)
        assertEquals(SettingsSection.APPEARANCE, back.section)
        assertEquals(SettingsKind.BUTTON_LAYOUT, back.rows[state.selection.value.index].kind)
    }

    // Auto-rotate off: only the window's own orientation is offered (the other's editor would get no rotation); switching
    // it back on brings both again once the page re-reads it.
    @Test fun button_layout_offers_only_the_current_orientation_while_rotation_is_locked() = runTest {
        var rotates = false
        var window = 1280 to 960
        val state = state(freshSettings(), screenRotates = { rotates }, windowPx = { window })
        state.load()
        state.buttonLayoutOn("Game Boy Advance")
        fun orientations() = assertIs<Screen.Settings>(state.screen.value).rows.filter { it.kind == SettingsKind.BUTTON_LAYOUT_ORIENTATION }
        assertEquals(listOf(SettingsRow(SettingsKind.BUTTON_LAYOUT_ORIENTATION, "Landscape", landscape = true)), orientations())
        window = 960 to 1280
        state.onRotationChanged()
        assertEquals(listOf(SettingsRow(SettingsKind.BUTTON_LAYOUT_ORIENTATION, "Portrait", landscape = false)), orientations())
        rotates = true
        state.onForeground()
        assertEquals(listOf(false, true), orientations().map { it.landscape })
    }

    @Test fun button_layout_orientations_follow_the_rotation_setting() {
        assertEquals(listOf(false, true), buttonLayoutOrientations(screenRotates = true, windowPx = 1280 to 960))
        assertEquals(listOf(true), buttonLayoutOrientations(screenRotates = false, windowPx = 1280 to 960))
        assertEquals(listOf(false), buttonLayoutOrientations(screenRotates = false, windowPx = 960 to 1280))
        assertEquals(listOf(false, true), buttonLayoutOrientations(screenRotates = false, windowPx = null))
    }

    // Every console, by name; the Wii adds its Controller row, which cycles Classic, Nunchuk, Sideways, Upright.
    @Test fun button_layout_console_cycles_every_console_and_the_wii_picks_its_controller() = runTest {
        val editor = RecordingSkinEditor()
        val state = state(freshSettings(), skinEditor = editor)
        state.load()
        state.openSettings(SettingsSection.BUTTON_LAYOUT)
        fun rows() = assertIs<Screen.Settings>(state.screen.value).rows
        val seen = mutableListOf<String>()
        state.select(0)
        repeat(CoreRegistry.consoles.size) { seen += rows()[0].secondary!!; state.padStep(NxButton.RIGHT) }
        assertEquals(CoreRegistry.consoles.map { it.displayName }.sortedBy { it.lowercase() }, seen)
        assertEquals(seen.first(), rows()[0].secondary)   // wraps
        state.buttonLayoutOn("Nintendo Wii")
        assertEquals(
            listOf(
                SettingsRow(SettingsKind.BUTTON_LAYOUT_CONSOLE, "Console", "Nintendo Wii"),
                SettingsRow(SettingsKind.BUTTON_LAYOUT_WII_PAD, "Controller", "Classic"),
                SettingsRow(SettingsKind.BUTTON_LAYOUT_ORIENTATION, "Portrait", landscape = false),
                SettingsRow(SettingsKind.BUTTON_LAYOUT_ORIENTATION, "Landscape", landscape = true),
                SettingsRow(SettingsKind.BUTTON_LAYOUT_RESET, "Reset console"),
            ),
            rows(),
        )
        state.select(1)
        val pads = mutableListOf<String>()
        repeat(5) { pads += rows()[1].secondary!!; state.padStep(NxButton.RIGHT) }
        assertEquals(listOf("Classic", "Nunchuk", "Sideways", "Upright", "Classic"), pads)
        assertEquals("Nunchuk", rows()[1].secondary)                     // five steps: round once, then Nunchuk
        state.select(3)
        state.onButton(NxButton.A)
        assertEquals(SkinEditRequest("wii", true, WiiPad.NUNCHUK) to "Nintendo Wii · Nunchuk", editor.opened.single())
    }

    // The 3DS's Controller row: Regular (what most games resolve to) or New, carried in the request.
    @Test fun the_3ds_picks_regular_or_new_controls() = runTest {
        val editor = RecordingSkinEditor()
        val state = state(freshSettings(), skinEditor = editor)
        state.load()
        state.buttonLayoutOn("Nintendo 3DS")
        fun rows() = assertIs<Screen.Settings>(state.screen.value).rows
        assertEquals(
            listOf(
                SettingsRow(SettingsKind.BUTTON_LAYOUT_CONSOLE, "Console", "Nintendo 3DS"),
                SettingsRow(SettingsKind.BUTTON_LAYOUT_N3DS_PAD, "Controller", "Regular"),
                SettingsRow(SettingsKind.BUTTON_LAYOUT_ORIENTATION, "Portrait", landscape = false),
                SettingsRow(SettingsKind.BUTTON_LAYOUT_ORIENTATION, "Landscape", landscape = true),
                SettingsRow(SettingsKind.BUTTON_LAYOUT_RESET, "Reset console"),
            ),
            rows(),
        )
        state.select(2)
        state.onButton(NxButton.A)
        assertEquals(SkinEditRequest("3ds", false, null, n3dsNew = false) to "Nintendo 3DS · Regular", editor.opened.last())
        state.onSkinLayoutEdited()
        state.select(1)
        state.padStep(NxButton.RIGHT)
        assertEquals("New", rows()[1].secondary)
        state.padStep(NxButton.RIGHT)
        assertEquals("Regular", rows()[1].secondary)                     // two values, wraps
        state.padStep(NxButton.LEFT)
        state.select(2)
        state.onButton(NxButton.A)
        assertEquals(SkinEditRequest("3ds", false, null, n3dsNew = true) to "Nintendo 3DS · New", editor.opened.last())
        state.onSkinLayoutEdited()
        state.buttonLayoutOn("Game Boy Advance")                          // another console: no Controller row, never New
        assertTrue(rows().none { it.kind == SettingsKind.BUTTON_LAYOUT_N3DS_PAD })
        state.select(1)
        state.onButton(NxButton.A)
        assertEquals(SkinEditRequest("gba", false, null, n3dsNew = false), editor.opened.last().first)
    }

    @Test fun portrait_opens_the_editor_for_the_chosen_console_once() = runTest {
        val editor = RecordingSkinEditor()
        val state = state(freshSettings(), skinEditor = editor)
        state.load()
        state.buttonLayoutOn("Game Boy Advance")
        state.select(1)
        state.onButton(NxButton.A)
        assertEquals(SkinEditRequest("gba", false, null) to "Game Boy Advance", editor.opened.single())
        state.onButton(NxButton.A)                                       // a second quick press while it opens: no second editor
        assertEquals(1, editor.opened.size)
        state.onSkinLayoutEdited()
        state.select(2)
        state.onButton(NxButton.A)
        assertEquals(SkinEditRequest("gba", true, null), editor.opened.last().first)
    }

    @Test fun an_edit_landing_republishes_the_button_layout_row() = runTest {
        val settings = freshSettings()
        val state = state(settings, skinEditor = RecordingSkinEditor())
        state.load()
        state.openSettings(SettingsSection.APPEARANCE)
        settings.skinTweaks = SkinTweaks.encode(mapOf("gba" to mapOf("grip" to mapOf("face" to SkinTweak(dx = 4f)))))   // the activity writes it
        state.onSkinLayoutEdited()
        assertEquals("Custom", assertIs<Screen.Settings>(state.screen.value).rows[4].secondary)
    }

    @Test fun reset_console_clears_only_that_consoles_tweaks() = runTest {
        val t = mapOf("face" to SkinTweak(dx = 4f))
        val settings = freshSettings().apply {
            skinTweaks = SkinTweaks.encode(mapOf("gba" to mapOf("grip" to t, "stack" to t), "gb" to mapOf("grip" to t)))
            overlayTweaks = SkinTweaks.encode(mapOf("gba" to mapOf("grip" to t), "gb" to mapOf("stack" to t)))
        }
        val state = state(settings)
        state.load()
        state.buttonLayoutOn("Game Boy Advance")
        state.select(3)
        state.onButton(NxButton.A)
        assertEquals(setOf("gba", "gb"), SkinTweaks.decode(settings.skinTweaks).keys)   // asked: nothing yet
        assertEquals("Reset button layout?", settingsResetAsk(assertIs<Screen.Settings>(state.screen.value), 3)?.title)
        state.onButton(NxButton.A)
        assertEquals(mapOf("gb" to mapOf("grip" to t)), SkinTweaks.decode(settings.skinTweaks))   // every gba layout, gb kept
        assertEquals(mapOf("gb" to mapOf("stack" to t)), SkinTweaks.decode(settings.overlayTweaks))   // the overlay's too
        assertEquals(SettingsKind.BUTTON_LAYOUT_RESET, assertIs<Screen.Settings>(state.screen.value).rows[state.selection.value.index].kind)
    }

    @Test fun appearance_reset_to_defaults_clears_every_button_layout() = runTest {
        val settings = freshSettings().apply { skinTweaks = SkinTweaks.encode(mapOf("gba" to mapOf("grip" to mapOf("face" to SkinTweak(scale = 1.1f))))) }
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.APPEARANCE)
        assertEquals("Custom", assertIs<Screen.Settings>(state.screen.value).rows[4].secondary)
        state.select(assertIs<Screen.Settings>(state.screen.value).rows.indexOfFirst { it.kind == SettingsKind.RESET_DEFAULTS })
        state.onButton(NxButton.A); state.onButton(NxButton.A)   // asks, then Reset
        assertEquals("", settings.skinTweaks)
        assertEquals("Default", assertIs<Screen.Settings>(state.screen.value).rows[4].secondary)
    }

    @Test fun overlay_tweaks_alone_read_custom_and_appearance_reset_clears_them() = runTest {
        val settings = freshSettings().apply { overlayTweaks = SkinTweaks.encode(mapOf("gba" to mapOf("grip" to mapOf("face" to SkinTweak(dx = 4f))))) }
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.APPEARANCE)
        assertEquals("Custom", assertIs<Screen.Settings>(state.screen.value).rows[4].secondary)
        state.select(assertIs<Screen.Settings>(state.screen.value).rows.indexOfFirst { it.kind == SettingsKind.RESET_DEFAULTS })
        state.onButton(NxButton.A); state.onButton(NxButton.A)
        assertEquals("", settings.overlayTweaks)
        assertEquals("Default", assertIs<Screen.Settings>(state.screen.value).rows[4].secondary)
    }

    // Settings → Appearance → Pad skin, On by default; two values, so A, left and right each flip it.
    @Test fun pad_skin_row_flips_on_a_left_and_right() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.APPEARANCE)
        fun row() = assertIs<Screen.Settings>(state.screen.value).rows[0]
        assertEquals(SettingsRow(SettingsKind.PAD_SKIN, "Pad skin", "On"), row())
        assertTrue(settingsNxRow(row()).cycleable)
        state.select(0)
        state.onButton(NxButton.A)
        assertEquals(false, settings.padSkin)
        assertEquals("Off", row().secondary)
        state.padStep(NxButton.RIGHT)
        assertEquals(true, settings.padSkin)
        state.padStep(NxButton.LEFT)
        assertEquals(false, settings.padSkin)
        assertEquals(ListSelection(0, 6), state.selection.value)   // Pad theme gone with the skin
    }

    // Appearance → Unselected art: Row focus (the default), Full colour, Greyscale; Reset to defaults brings Row focus back.
    @Test fun appearance_unselected_art_cycles_and_resets() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.APPEARANCE)
        val i = assertIs<Screen.Settings>(state.screen.value).rows.indexOfFirst { it.kind == SettingsKind.UNSELECTED_ART }
        state.select(i); state.padStep(NxButton.RIGHT)
        assertEquals(com.nxredux.mobile.settings.UnselectedArt.FULL_COLOUR, settings.unselectedArt)
        assertEquals("Full colour", assertIs<Screen.Settings>(state.screen.value).rows[i].secondary)
        state.padStep(NxButton.RIGHT)
        assertEquals(com.nxredux.mobile.settings.UnselectedArt.GREYSCALE, settings.unselectedArt)
        state.select(assertIs<Screen.Settings>(state.screen.value).rows.indexOfFirst { it.kind == SettingsKind.RESET_DEFAULTS }); state.onButton(NxButton.A); state.onButton(NxButton.A)
        assertEquals(com.nxredux.mobile.settings.UnselectedArt.ROW_FOCUS, settings.unselectedArt)
    }
}
