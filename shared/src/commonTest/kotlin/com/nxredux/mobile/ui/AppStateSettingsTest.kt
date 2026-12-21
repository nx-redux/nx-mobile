package com.nxredux.mobile.ui

import com.nxredux.mobile.library.CountingRomsSource
import com.nxredux.mobile.library.fits
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.settings.ConsoleArt
import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.settings.PadTheme
import com.nxredux.mobile.settings.PadVibration
import com.nxredux.mobile.settings.GameRumble
import com.nxredux.mobile.storage.Recent
import com.nxredux.mobile.storage.Shortcuts
import com.nxredux.mobile.ui.nx.Hint
import com.nxredux.mobile.ui.nx.ListSelection
import com.nxredux.mobile.ui.nx.NxButton
import com.nxredux.mobile.ui.nx.NxSettingEvent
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CompletableDeferred

/** Settings: the section menu and the Emulators, Controls, System, Second screen and About pages. */
@OptIn(ExperimentalCoroutinesApi::class)
class AppStateSettingsTest : AppStateRig() {
    @Test fun tools_settings_opens_the_section_menu_and_b_returns_to_the_settings_row() = runTest {
        val state = state(MemorySettings(ContentRef("Home")))
        state.load()
        state.openTools()
        assertEquals(listOf("Cheats & Patches", "NX Settings"), state.screen.value.toolRows().map { it.label })
        state.onButton(NxButton.DOWN); state.onButton(NxButton.A)
        val menu = assertIs<Screen.SettingsMenu>(state.screen.value)
        assertEquals(listOf(SettingsSection.LIBRARY, SettingsSection.EMULATORS, SettingsSection.APPEARANCE, SettingsSection.MAIN_MENU, SettingsSection.CONTROLS, SettingsSection.SYSTEM), menu.sections)
        assertEquals(listOf("Library", "Emulation", "Appearance", "Layouts", "Controls", "System"), menu.sections.map { it.label })
        assertEquals(ListSelection(0, 6), state.selection.value)
        state.onButton(NxButton.B)
        state.screen.value.toolRows()
        assertEquals(ListSelection(1, 2), state.selection.value)       // Settings stays highlighted
    }

    @Test fun emulation_page_ends_with_save_on_quit_and_a_resumes() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettingsMenu()
        state.onButton(NxButton.DOWN); state.onButton(NxButton.A)       // Emulation
        var emu = assertIs<Screen.Settings>(state.screen.value)
        assertEquals(SettingsSection.EMULATORS, emu.section)
        assertEquals(listOf(SettingsKind.SAVE_ON_QUIT, SettingsKind.A_RESUMES), emu.rows.takeLast(2).map { it.kind })
        assertEquals(listOf("Save on quit", "A resumes"), emu.rows.takeLast(2).map { it.label })
        assertEquals(listOf("On", "On"), emu.rows.takeLast(2).map { it.secondary })
        repeat(emu.rows.size - 2) { state.onButton(NxButton.DOWN) }
        state.onButton(NxButton.A)
        assertFalse(settings.saveOnQuit)
        state.onButton(NxButton.DOWN); state.onButton(NxButton.A)
        assertFalse(settings.aResumes)
        emu = assertIs<Screen.Settings>(state.screen.value)
        assertEquals(listOf("Off", "Off"), emu.rows.takeLast(2).map { it.secondary })
    }

    @Test fun each_section_opens_its_rows_and_b_returns_to_the_menu_on_that_section() = runTest {
        val state = state(MemorySettings(ContentRef("Home")))
        state.load()
        state.openTools()
        state.onButton(NxButton.DOWN); state.onButton(NxButton.A)       // Settings menu
        state.onButton(NxButton.A)                                      // Library
        val lib = assertIs<Screen.Settings>(state.screen.value)
        assertEquals(SettingsSection.LIBRARY, lib.section)
        assertEquals(listOf("3 games · 3 consoles", "Home folder"), lib.rows.take(2).map { it.label })
        state.onButton(NxButton.B)
        assertIs<Screen.SettingsMenu>(state.screen.value)
        assertEquals(0, state.selection.value.index)
        state.onButton(NxButton.DOWN); state.onButton(NxButton.A)       // Emulators
        val emu = assertIs<Screen.Settings>(state.screen.value)
        assertEquals(SettingsSection.EMULATORS, emu.section)
        assertEquals(listOf("Default emulators", "Default settings", "Save on quit", "A resumes"), emu.rows.map { it.label })   // Saves under Library, Pause when unfocused under System
        state.onButton(NxButton.B)
        assertEquals(ListSelection(1, 6), state.selection.value)
        state.onButton(NxButton.DOWN); state.onButton(NxButton.A)       // Appearance
        assertEquals(SettingsSection.APPEARANCE, assertIs<Screen.Settings>(state.screen.value).section)
        state.onButton(NxButton.B)
        assertEquals(ListSelection(2, 6), state.selection.value)
        state.onButton(NxButton.DOWN); state.onButton(NxButton.A)       // Layouts
        assertEquals(SettingsSection.MAIN_MENU, assertIs<Screen.Settings>(state.screen.value).section)
        state.onButton(NxButton.B)
        assertEquals(ListSelection(3, 6), state.selection.value)
        state.onButton(NxButton.DOWN); state.onButton(NxButton.A)       // Controls
        assertEquals(SettingsSection.CONTROLS, assertIs<Screen.Settings>(state.screen.value).section)
        assertEquals(listOf("Pad vibration", "Game rumble", "Shortcuts", "Turbo", "System buttons", "Reset to defaults"), assertIs<Screen.Settings>(state.screen.value).rows.map { it.label })
        state.onButton(NxButton.B)
        assertEquals(ListSelection(4, 6), state.selection.value)
        state.onButton(NxButton.DOWN); state.onButton(NxButton.A)       // System, the last
        val sys = assertIs<Screen.Settings>(state.screen.value)
        assertEquals(SettingsSection.SYSTEM, sys.section)
        assertEquals(listOf("About", "Licenses"), sys.rows.filter { it.kind == SettingsKind.SECTION }.map { it.label })   // its options one group, under the title
        state.onButton(NxButton.B)
        assertIs<Screen.SettingsMenu>(state.screen.value)
        assertEquals(ListSelection(5, 6), state.selection.value)
    }

    @Test fun default_emulators_explains_itself_and_left_right_a_cycle_the_tag() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val st = state(settings)
        st.load()
        openLibraryOn(st, SettingsKind.DEFAULTS)
        st.onButton(NxButton.A)
        val d = assertIs<Screen.Settings>(st.screen.value)
        assertEquals(SettingsSection.DEFAULT_EMULATORS, d.section)
        assertEquals(
            listOf("A game's own Emulator choice still wins. Saves and settings follow the tag."),
            d.details,
        )
        // Consoles with several emulators first, by console name; then the single-emulator ones (Game Boy, Nintendo DS, dimmed).
        assertEquals(
            listOf(
                SettingsRow(SettingsKind.DEFAULT_TAG, "Game Boy Advance", "gpSP (GBA)", consoleId = "gba"),
                SettingsRow(SettingsKind.DEFAULT_TAG, "Sega CD", "PicoDrive (SEGACD)", consoleId = "segacd"),
                SettingsRow(SettingsKind.DEFAULT_TAG, "Sega Game Gear", "PicoDrive (GG)", consoleId = "gg"),
                SettingsRow(SettingsKind.DEFAULT_TAG, "Sega Genesis", "PicoDrive (MD)", consoleId = "md"),
                SettingsRow(SettingsKind.DEFAULT_TAG, "Sega Master System", "PicoDrive (SMS)", consoleId = "sms"),
                SettingsRow(SettingsKind.DEFAULT_TAG, "Sega SG-1000", "PicoDrive (SG1000)", consoleId = "sg1000"),
                SettingsRow(SettingsKind.DEFAULT_TAG, "Sony PlayStation", "PCSX-ReARMed (PS)", consoleId = "ps"),
                SettingsRow(SettingsKind.DEFAULT_TAG, "Super Nintendo ES", "Snes9x (SFC)", consoleId = "sfc"),
                SettingsRow(SettingsKind.DEFAULT_TAG, "Game Boy", "Gambatte (GB)", consoleId = "gb", enabled = false),
                SettingsRow(SettingsKind.DEFAULT_TAG, "Nintendo DS", "melonDS DS (NDS)", consoleId = "nds", enabled = false),
            ),
            d.rows,
        )
        val value = { id: String -> assertIs<Screen.Settings>(st.screen.value).rows.first { it.consoleId == id }.secondary }
        val goTo = { id: String -> st.select(assertIs<Screen.Settings>(st.screen.value).rows.indexOfFirst { it.consoleId == id }) }
        goTo("gb")
        st.onButton(NxButton.A); st.padStep(NxButton.RIGHT); st.padStep(NxButton.LEFT)   // Game Boy: one emulator, nothing moves
        assertEquals("Gambatte (GB)", value("gb"))
        assertEquals(emptyMap(), settings.defaultTags)
        goTo("gba")
        st.padStep(NxButton.RIGHT); assertEquals("mGBA (MGBA)", value("gba"))
        st.padStep(NxButton.LEFT); assertEquals("gpSP (GBA)", value("gba"))
        st.onButton(NxButton.A); st.onButton(NxButton.DOWN); st.onButton(NxButton.A); assertEquals("mGBA (MGBA)", value("gba"))   // A: the picker; DOWN, A pick the next
        assertEquals(mapOf("gba" to "MGBA"), settings.defaultTags)
        goTo("segacd")
        st.padStep(NxButton.RIGHT); assertEquals("Genesis Plus GX (GPGX)", value("segacd"))   // Sega CD: its GPGX_SEGACD, shown as GPGX
        assertEquals(mapOf("gba" to "MGBA", "segacd" to "GPGX_SEGACD"), settings.defaultTags)
        st.padStep(NxButton.LEFT); assertEquals("PicoDrive (SEGACD)", value("segacd"))
        goTo("md")
        st.padStep(NxButton.RIGHT); assertEquals("Genesis Plus GX (GPGX)", value("md"))   // Genesis: PicoDrive or Genesis Plus GX
        assertEquals("GPGX", settings.defaultTags["md"])
        st.padStep(NxButton.LEFT); assertEquals("PicoDrive (MD)", value("md"))
        goTo("ps")
        st.padStep(NxButton.RIGHT); assertEquals("SwanStation (PSX)", value("ps"))
        st.padStep(NxButton.LEFT); assertEquals("PCSX-ReARMed (PS)", value("ps"))
        goTo("sfc")
        st.padStep(NxButton.RIGHT); assertEquals("Supafaust (SUPA)", value("sfc"))
    }

    @Test fun b_from_default_emulators_rescans_only_after_a_change_and_lands_on_its_row() = runTest {
        val counting = CountingRomsSource(source)
        val st = state(MemorySettings(ContentRef("Home")), counting)
        st.load()
        st.openSettings(SettingsSection.DEFAULT_EMULATORS)
        counting.calls.clear()
        st.onButton(NxButton.B)                                                                  // nothing changed: no scan
        assertTrue(counting.calls.isEmpty())
        var lib = assertIs<Screen.Settings>(st.screen.value)
        assertEquals(SettingsKind.DEFAULTS, lib.rows[st.selection.value.index].kind)
        st.onButton(NxButton.A)
        st.padStep(NxButton.RIGHT)                                                              // GBA (row 0) -> MGBA
        st.onButton(NxButton.B)
        assertTrue("listChildren:Home/Roms" in counting.calls)                                   // rescanned, under the overlay
        lib = assertIs<Screen.Settings>(st.screen.value)
        assertEquals(SettingsSection.EMULATORS, lib.section)
        assertEquals(SettingsKind.DEFAULTS, lib.rows[st.selection.value.index].kind)
        assertEquals("Library rescanned: 3 games", st.notice.value)
    }

    // --- Settings -> Emulators: Default emulators and Emulator Settings ---

    @Test fun the_emulators_page_opens_default_emulators_and_b_returns_to_its_row() = runTest {
        val st = state(MemorySettings(ContentRef("Home")))
        st.load()
        st.onSecondScreenChanged(true)
        st.openTools(); st.onButton(NxButton.DOWN); st.onButton(NxButton.A)                    // Settings
        st.onButton(NxButton.DOWN); st.onButton(NxButton.A)                                      // Emulators
        val e = assertIs<Screen.Settings>(st.screen.value)
        assertEquals(SettingsSection.EMULATORS, e.section)
        assertEquals(listOf(SettingsRow(SettingsKind.DEFAULTS, "Default emulators"), SettingsRow(SettingsKind.EMULATORS, "Default settings"), SettingsRow(SettingsKind.SAVE_ON_QUIT, "Save on quit", "On"), SettingsRow(SettingsKind.A_RESUMES, "A resumes", "On")), e.rows)   // Saves under Library, Pause when unfocused under System
        assertTrue(e.details.isEmpty())
        st.onButton(NxButton.A)                                                                  // Default emulators
        assertEquals(SettingsSection.DEFAULT_EMULATORS, assertIs<Screen.Settings>(st.screen.value).section)
        st.onButton(NxButton.DOWN)
        st.onButton(NxButton.B)
        val back = assertIs<Screen.Settings>(st.screen.value)
        assertEquals(SettingsSection.EMULATORS, back.section)
        assertEquals(SettingsKind.DEFAULTS, back.rows[st.selection.value.index].kind)
        st.onButton(NxButton.A)
        assertEquals(1, st.selection.value.index)                                                // the sub-page's row is remembered
        st.onButton(NxButton.B); st.onButton(NxButton.B)
        assertIs<Screen.SettingsMenu>(st.screen.value)
        assertEquals(1, st.selection.value.index)                                                // B from Emulators: the menu on Emulators
    }

    @Test fun a_changed_default_from_the_emulators_category_rescans_on_b_and_lands_on_emulators() = runTest {
        val counting = CountingRomsSource(source)
        val settings = MemorySettings(ContentRef("Home"))
        val st = state(settings, counting)
        st.load()
        st.openSettingsMenu(); st.onButton(NxButton.DOWN); st.onButton(NxButton.A)              // Emulators
        st.onButton(NxButton.A)                                                                  // Default emulators
        st.padStep(NxButton.RIGHT)                                                              // GBA (row 0) -> MGBA
        assertEquals(mapOf("gba" to "MGBA"), settings.defaultTags)
        counting.calls.clear()
        st.onButton(NxButton.B)
        assertTrue("listChildren:Home/Roms" in counting.calls)                                   // the index no longer fits: rescanned
        val e = assertIs<Screen.Settings>(st.screen.value)
        assertEquals(SettingsSection.EMULATORS, e.section)
        assertEquals(SettingsKind.DEFAULTS, e.rows[st.selection.value.index].kind)
        counting.calls.clear()
        st.onButton(NxButton.B)                                                                  // the index fits now: straight to the menu
        assertTrue(counting.calls.isEmpty())
        assertIs<Screen.SettingsMenu>(st.screen.value)
        assertEquals(1, st.selection.value.index)
    }

    @Test fun leaving_the_emulators_page_over_a_stale_library_reloads() = runTest {
        val counting = CountingRomsSource(source)
        val st = state(MemorySettings(ContentRef("Home")), counting)
        st.load()
        st.openSettings(SettingsSection.DEFAULT_EMULATORS)
        st.cycleDefaultTag("gba")                                                                // the index no longer fits
        st.openSettingsMenu(); st.openSettings(SettingsSection.EMULATORS)                        // reached without B: no rescan yet
        counting.calls.clear()
        val log = screenLog(st)
        st.onButton(NxButton.B)
        assertTrue("listChildren:Home/Roms" in counting.calls)
        assertTrue(Screen.Loading in log, log.toString())
        assertIs<Screen.SettingsMenu>(st.screen.value)
    }

    @Test fun b_from_settings_lands_on_tools_and_r1_wraps_to_home() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings, data = FakeUserData(recents = listOf(Recent(tetris))))
        state.load()
        assertEquals(MenuCategory.HOME, assertIs<Screen.Systems>(state.screen.value).category)
        state.onButton(NxButton.L1)                                     // Tools (wraps)
        state.select(state.screen.value.toolRows().indexOfFirst { it.kind == ToolKind.SETTINGS }); state.onButton(NxButton.A)
        // By section and kind, not by DOWN presses, so the test does not depend on the category order.
        state.select(state.settingsSections().indexOf(SettingsSection.MAIN_MENU)); state.onButton(NxButton.A)   // Layouts
        assertEquals(SettingsSection.MAIN_MENU, assertIs<Screen.Settings>(state.screen.value).section)
        state.selectLayoutsRow(SettingsKind.MENU_STYLE, MenuCategory.CONSOLES); state.padStep(NxButton.RIGHT)   // Consoles: Grid
        repeat(3) { state.onButton(NxButton.B) }                        // Layouts, the Settings menu, the main menu
        advanceUntilIdle()
        val s = assertIs<Screen.Systems>(state.screen.value)
        assertEquals(MenuCategory.TOOLS, s.category)                    // B from the Settings menu lands on Tools
        assertTrue(state.selection.value.index in 0 until s.rows.size)
        state.onButton(NxButton.R1)                                     // wraps to the first tab: Home
        assertEquals(MenuCategory.HOME, assertIs<Screen.Systems>(state.screen.value).category)
    }

    /** System's About group: the rows between its label and the gap before Licenses. */
    private fun aboutGroup(st: AppState): List<SettingsRow> {
        val rows = assertIs<Screen.Settings>(st.screen.value).rows
        val from = rows.indexOfFirst { it.kind == SettingsKind.SECTION && it.label == "About" } + 1
        val to = rows.indexOfFirst { it.kind == SettingsKind.SECTION && it.label == "Licenses" } - 1
        return rows.subList(from, to)
    }

    private val aboutInfo = AppInfo(
        "1.2.3", 7, "abc1234-dirty", "2026-09-30T23:30:00+08:00", "Android 15 (API 35)", "Samsung SM-F956B", "Qualcomm SM8650", 16,
    )

    @Test fun the_about_rows_show_the_injected_info_and_info_rows_do_nothing_on_a() = runTest {
        val gpu = CompletableDeferred<String?>()
        var asked = 0
        val state = AppState(
            AppDeps(
                MemorySettings(ContentRef("Home")), source, RecordingRunner(), RecordingPicker(), appInfo = aboutInfo,
                deviceGpu = { asked++; gpu.await() }, compute = UnconfinedTestDispatcher(testScheduler),
            ),
            CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
        )
        state.load()
        assertEquals(0, asked)                                          // not at start: only when About shows
        state.openSettings(SettingsSection.SYSTEM)
        val released = formatInstallDate(isoEpochMillis("2026-09-30T23:30:00+08:00")!!)
        fun rows(gpuValue: String) = listOf(
            SettingsRow(SettingsKind.INFO, "NX Redux", "1.2.3 (7)"),
            SettingsRow(SettingsKind.INFO, "Build", "abc1234-dirty"),
            SettingsRow(SettingsKind.INFO, "Released", released),
            SettingsRow(SettingsKind.INFO, "Platform", "Android 15 (API 35)"),
            SettingsRow(SettingsKind.INFO, "Device", "Samsung SM-F956B"),
            SettingsRow(SettingsKind.INFO, "Chip", "Qualcomm SM8650"),
            SettingsRow(SettingsKind.INFO, "GPU", gpuValue),
            SettingsRow(SettingsKind.INFO, "Page size", "16 KB"),
            SettingsRow(SettingsKind.COPY_INFO, "Copy device info"),
        )
        assertEquals(rows("…"), aboutGroup(state))
        gpu.complete("Adreno (TM) 750")
        val s = assertIs<Screen.Settings>(state.screen.value)
        assertEquals(rows("Adreno (TM) 750"), aboutGroup(state))        // the page re-reads its rows when the GPU lands
        state.select(s.rows.indexOfFirst { it.kind == SettingsKind.INFO })
        val on = state.screen.value
        state.onButton(NxButton.A); state.onButton(NxButton.DOWN); state.onButton(NxButton.A)
        assertEquals(on, state.screen.value)
        assertNull(state.error.value)
        assertNull(state.notice.value)
        state.onButton(NxButton.B); state.openSettings(SettingsSection.SYSTEM)
        assertEquals(1, asked)                                          // asked once per AppState
    }

    @Test fun a_failed_gpu_query_reads_unknown() = runTest {
        val state = AppState(
            AppDeps(
                MemorySettings(ContentRef("Home")), source, RecordingRunner(), RecordingPicker(), appInfo = aboutInfo,
                deviceGpu = { throw IllegalStateException("no EGL") }, compute = UnconfinedTestDispatcher(testScheduler),
            ),
            CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
        )
        state.load()
        state.openSettings(SettingsSection.SYSTEM)
        assertEquals("Unknown", assertIs<Screen.Settings>(state.screen.value).rows.first { it.label == "GPU" }.secondary)
    }

    @Test fun copy_device_info_waits_for_the_gpu_then_copies_and_shows_a_notice() = runTest {
        val gpu = CompletableDeferred<String?>()
        val copied = mutableListOf<String>()
        val state = AppState(
            AppDeps(
                MemorySettings(ContentRef("Home")), source, RecordingRunner(), RecordingPicker(), appInfo = aboutInfo,
                deviceGpu = { gpu.await() }, copyText = { copied += it }, compute = UnconfinedTestDispatcher(testScheduler),
            ),
            CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
        )
        state.load()
        state.openSettings(SettingsSection.SYSTEM)
        val rows = assertIs<Screen.Settings>(state.screen.value).rows
        assertEquals(SettingsKind.COPY_INFO, aboutGroup(state).last().kind)   // no updater: no update row
        state.select(rows.indexOfFirst { it.kind == SettingsKind.COPY_INFO })
        state.onButton(NxButton.A)
        assertEquals(emptyList(), copied)                               // the GPU is still being asked
        gpu.complete("Mali-G715")
        assertEquals(listOf(aboutCopyText(aboutInfo, "Mali-G715")), copied)
        assertEquals("Device info copied", state.notice.value)
        state.openSelected()                                            // a tap on the row copies too
        assertEquals(2, copied.size)
    }

    @Test fun the_main_menu_row_survives_tools_settings_and_a_section() = runTest {
        val state = state(MemorySettings(ContentRef("Home")))
        state.load()
        state.onConsoles()
        val systems = assertIs<Screen.Systems>(state.screen.value).systems
        state.select(systems.size - 1)                                  // the last console
        state.onButton(NxButton.R1)                                     // Tools
        state.onButton(NxButton.DOWN); state.onButton(NxButton.A)       // Settings
        repeat(2) { state.onButton(NxButton.DOWN) }; state.onButton(NxButton.A)   // Appearance
        state.onButton(NxButton.DOWN)
        repeat(2) { state.onButton(NxButton.B) }
        state.screen.value.toolRows()
        assertEquals(ListSelection(1, 2), state.selection.value)       // Tools: back on Settings
        state.onButton(NxButton.L1)                                     // Consoles: its row survived
        assertEquals(ListSelection(systems.size - 1, systems.size), state.selection.value)
        state.onButton(NxButton.R1)                                     // Tools again: still on Settings
        state.onButton(NxButton.A)
        assertEquals(ListSelection(2, 6), state.selection.value)       // Settings menu: back on Appearance
        state.onButton(NxButton.A)
        assertEquals(SettingsSection.APPEARANCE, assertIs<Screen.Settings>(state.screen.value).section)
        assertEquals(1, state.selection.value.index)                    // the section's row is remembered too
    }

    @Test fun the_select_hint_shows_only_when_the_selected_row_acts() {
        val info = listOf(SettingsRow(SettingsKind.INFO, "NX Redux", "1"), SettingsRow(SettingsKind.INFO, "Platform", "x"))
        assertEquals(listOf(Hint(NxButton.B, "Back")), settingsHints(info, 0))
        assertEquals(listOf(Hint(NxButton.B, "Back")), settingsHints(info, -1))
        val about = info + SettingsRow(SettingsKind.COPY_INFO, "Copy device info")
        assertEquals(listOf(Hint(NxButton.B, "Back")), settingsHints(about, 1))
        assertEquals(listOf(Hint(NxButton.B, "Back"), Hint(NxButton.A, "Copy")), settingsHints(about, 2))
        val appearance = listOf(SettingsRow(SettingsKind.PAD_THEME, "Pad theme"), SettingsRow(SettingsKind.RESET_DEFAULTS, "Reset to defaults"))
        assertEquals(listOf(Hint(NxButton.B, "Back"), Hint(NxButton.A, "Select")), settingsHints(appearance, 1))
    }

    @Test fun controls_is_a_category_after_layouts_with_pad_vibration_and_reset() = runTest {
        val settings = freshSettings()
        val state = state(settings)
        state.load()
        state.openSettingsMenu()
        val sections = assertIs<Screen.SettingsMenu>(state.screen.value).sections
        assertEquals(sections.indexOf(SettingsSection.MAIN_MENU) + 1, sections.indexOf(SettingsSection.CONTROLS))
        state.openSettings(SettingsSection.CONTROLS)
        assertEquals(
            listOf(
                SettingsRow(SettingsKind.PAD_VIBRATION, "Pad vibration", "Light"),
                SettingsRow(SettingsKind.GAME_RUMBLE, "Game rumble", "Medium"),
                SettingsRow(SettingsKind.SHORTCUTS, "Shortcuts"),
                SettingsRow(SettingsKind.TURBO, "Turbo"),
                SettingsRow(SettingsKind.SYSTEM_BUTTONS, "System buttons"),
                SettingsRow(SettingsKind.RESET_DEFAULTS, "Reset to defaults"),
            ),
            assertIs<Screen.Settings>(state.screen.value).rows,
        )
        assertEquals(PadVibration.LIGHT, settings.padVibration)
        assertEquals(GameRumble.MEDIUM, settings.gameRumble)
        assertTrue(settingsNxRow(assertIs<Screen.Settings>(state.screen.value).rows[0]).cycleable)
        assertTrue(settingsNxRow(assertIs<Screen.Settings>(state.screen.value).rows[1]).cycleable)
    }

    @Test fun game_rumble_row_cycles_on_left_right_and_a_and_previews_each_level() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val previews = mutableListOf<GameRumble>()
        val state = state(settings, rumblePreview = { previews += it })
        state.load()
        state.openSettings(SettingsSection.CONTROLS)
        fun rows() = assertIs<Screen.Settings>(state.screen.value).rows
        state.select(1)
        state.padStep(NxButton.RIGHT)
        assertEquals(GameRumble.STRONG, settings.gameRumble)
        assertEquals("Strong", rows()[1].secondary)
        assertEquals(ListSelection(1, 6), state.selection.value)
        state.padStep(NxButton.RIGHT)                                   // wraps
        assertEquals(GameRumble.OFF, settings.gameRumble)
        assertEquals("Off", rows()[1].secondary)
        state.padStep(NxButton.LEFT)
        assertEquals(GameRumble.STRONG, settings.gameRumble)
        state.padStep(NxButton.LEFT)
        assertEquals(GameRumble.MEDIUM, settings.gameRumble)
        assertEquals(listOf(GameRumble.STRONG, GameRumble.OFF, GameRumble.STRONG, GameRumble.MEDIUM), previews)
        assertEquals(PadVibration.LIGHT, settings.padVibration)      // the pad's row is its own
    }

    // Settings → System → Debug log (its Developer group), Off by default; two values, so A, left and right each flip it.
    @Test fun debug_log_row_flips_on_a_left_and_right() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.SYSTEM)
        fun row() = assertIs<Screen.Settings>(state.screen.value).rows.single { it.kind == SettingsKind.DEBUG_LOG }
        assertEquals("Debug log" to "Off", row().label to row().secondary)
        state.onButton(NxButton.DOWN)                 // from Player name to Pause when unfocused
        state.onButton(NxButton.DOWN)                 // then Screen care
        state.onButton(NxButton.DOWN)                 // then Debug log
        assertEquals(SettingsKind.DEBUG_LOG, assertIs<Screen.Settings>(state.screen.value).rows[state.selection.value.index].kind)
        state.onButton(NxButton.A)
        assertEquals(true, settings.debugLog)
        assertEquals("On", row().secondary)
        state.padStep(NxButton.RIGHT)
        assertEquals(false, settings.debugLog)
        state.padStep(NxButton.LEFT)
        assertEquals(true, settings.debugLog)
        assertEquals("On", row().secondary)
    }

    // The Cable Link rows (delay, overlay, cache) are mGBA's (EmulatorSettingsControllerTest): neither Emulation nor System lists them.
    @Test fun cable_link_rows_are_in_neither_emulation_nor_system() = runTest {
        val cache = com.nxredux.mobile.netplay.cablelink.LinkRomCache(com.nxredux.mobile.netplay.cablelink.MemoryCacheStore())
        val state = state(MemorySettings(ContentRef("Home")), linkRomCache = cache)
        state.load()
        val cableKinds = setOf(SettingsKind.CABLE_LINK_DELAY, SettingsKind.CABLE_LINK_DELAY_OVERLAY, SettingsKind.CLEAR_LINK_ROMS)
        state.openSettings(SettingsSection.EMULATORS)
        assertEquals(listOf(SettingsKind.DEFAULTS, SettingsKind.EMULATORS, SettingsKind.SAVE_ON_QUIT, SettingsKind.A_RESUMES), assertIs<Screen.Settings>(state.screen.value).rows.map { it.kind })
        state.onButton(NxButton.B); state.openSettings(SettingsSection.SYSTEM)
        assertEquals(false, assertIs<Screen.Settings>(state.screen.value).rows.any { it.kind in cableKinds })
    }

    @Test fun player_name_row_opens_a_prompt_that_saves_ten_characters() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.SYSTEM)
        fun page() = assertIs<Screen.Settings>(state.screen.value)
        fun row() = page().rows.single { it.kind == SettingsKind.PLAYER_NAME }
        assertEquals("Player name" to "Player", row().label to row().secondary)   // no saved name, no device name
        state.onButton(NxButton.A)
        assertEquals("Player", page().nameDraft)
        state.onButton(NxButton.A)                    // OK on the name as shown: nothing is saved, it keeps following the device
        assertEquals("", settings.playerName)
        state.onButton(NxButton.A)
        state.playerNameDraft("Mohammad Syuhada")
        assertEquals("Mohammad S", page().nameDraft)
        state.onButton(NxButton.B)                    // Cancel keeps the old name
        assertEquals(null, page().nameDraft)
        assertEquals("", settings.playerName)
        state.onButton(NxButton.A)
        state.playerNameDraft(" Syu ")
        state.onButton(NxButton.A)
        assertEquals(null, page().nameDraft)
        assertEquals("Syu", settings.playerName)
        assertEquals("Syu", row().secondary)
    }

    @Test fun pause_when_unfocused_row_flips_on_a_left_and_right() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.SYSTEM)
        fun row() = assertIs<Screen.Settings>(state.screen.value).rows.single { it.kind == SettingsKind.PAUSE_UNFOCUSED }
        assertEquals("Pause when unfocused" to "On", row().label to row().secondary)
        assertEquals(0, state.selection.value.index)  // the first row (Player name): no group label above it
        state.onButton(NxButton.DOWN)
        state.onButton(NxButton.A)
        assertEquals(false, settings.pauseWhenUnfocused)
        assertEquals("Off", row().secondary)
        state.padStep(NxButton.RIGHT)
        assertEquals(true, settings.pauseWhenUnfocused)
        state.padStep(NxButton.LEFT)
        assertEquals(false, settings.pauseWhenUnfocused)
    }

    // Settings → Second screen: a root section between Controls and System that exists only while a second screen is connected.
    @Test fun the_second_screen_section_is_on_the_root_only_while_a_second_screen_is_connected() = runTest {
        val state = state(MemorySettings(ContentRef("Home")))
        state.load()
        state.openSettingsMenu()
        fun sections() = assertIs<Screen.SettingsMenu>(state.screen.value).sections
        assertTrue(SettingsSection.SECOND_SCREEN !in sections())
        state.onSecondScreenChanged(true)                       // plugged in while the root is open
        val s = sections()
        assertEquals(SettingsSection.CONTROLS, s[s.indexOf(SettingsSection.SECOND_SCREEN) - 1])
        assertEquals(SettingsSection.SYSTEM, s[s.indexOf(SettingsSection.SECOND_SCREEN) + 1])
        state.onSecondScreenChanged(false)
        assertTrue(SettingsSection.SECOND_SCREEN !in sections())
        state.openSettings(SettingsSection.EMULATORS)
        state.onSecondScreenChanged(true)
        assertEquals(listOf("Default emulators", "Default settings", "Save on quit", "A resumes"), assertIs<Screen.Settings>(state.screen.value).rows.map { it.label })   // no row under Emulators
    }

    @Test fun the_second_screen_page_has_enable_then_bottom_screen_and_b_returns_to_the_root_on_it() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.onSecondScreenChanged(true)
        state.openSettingsMenu()
        val sections = assertIs<Screen.SettingsMenu>(state.screen.value).sections
        state.select(sections.indexOf(SettingsSection.SECOND_SCREEN))
        state.onButton(NxButton.A)
        val page = assertIs<Screen.Settings>(state.screen.value)
        assertEquals(SettingsSection.SECOND_SCREEN, page.section)
        assertEquals(listOf(SettingsRow(SettingsKind.SECOND_SCREEN_ENABLE, "Enable", "On"), SettingsRow(SettingsKind.BOTTOM_SCREEN, "Bottom screen", "Auto")), page.rows)
        state.onButton(NxButton.B)
        assertIs<Screen.SettingsMenu>(state.screen.value)
        assertEquals(sections.indexOf(SettingsSection.SECOND_SCREEN), state.selection.value.index)
    }

    @Test fun the_second_screen_page_goes_back_to_the_root_when_the_screen_is_removed() = runTest {
        val state = state(MemorySettings(ContentRef("Home")))
        state.load()
        state.onSecondScreenChanged(true)
        state.openSettings(SettingsSection.SECOND_SCREEN)
        state.onSecondScreenChanged(false)
        val root = assertIs<Screen.SettingsMenu>(state.screen.value)
        assertTrue(SettingsSection.SECOND_SCREEN !in root.sections)
    }

    // Enable is On by default; two values, so A, left and right each flip it.
    @Test fun second_screen_enable_flips_on_a_left_and_right() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.onSecondScreenChanged(true)
        state.openSettings(SettingsSection.SECOND_SCREEN)
        fun row() = assertIs<Screen.Settings>(state.screen.value).rows.single { it.kind == SettingsKind.SECOND_SCREEN_ENABLE }
        assertEquals("On", row().secondary)
        assertTrue(settingsNxRow(row()).cycleable)
        state.select(0)
        state.onButton(NxButton.A)
        assertEquals(false, settings.secondScreen)
        assertEquals("Off", row().secondary)
        state.padStep(NxButton.RIGHT)
        assertEquals(true, settings.secondScreen)
        state.padStep(NxButton.LEFT)
        assertEquals(false, settings.secondScreen)
        assertEquals("Off", row().secondary)
    }

    // Bottom screen, right after Enable: Auto by default; A and RIGHT step on, LEFT back.
    @Test fun bottom_screen_row_defaults_to_auto_and_cycles() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.onSecondScreenChanged(true)
        state.openSettings(SettingsSection.SECOND_SCREEN)
        fun rows() = assertIs<Screen.Settings>(state.screen.value).rows
        fun row() = rows().single { it.kind == SettingsKind.BOTTOM_SCREEN }
        assertEquals(1, rows().indexOf(row()))
        assertEquals("Bottom screen", row().label)
        assertEquals("Auto", row().secondary)
        assertTrue(settingsNxRow(row()).cycleable)
        state.select(rows().indexOf(row()))
        state.padStep(NxButton.RIGHT)
        assertEquals("main", settings.bottomScreen.value)
        assertEquals("Main screen", row().secondary)
        state.padStep(NxButton.RIGHT)
        assertEquals("second", settings.bottomScreen.value)
        assertEquals("Second screen", row().secondary)
        state.padStep(NxButton.RIGHT)
        assertEquals("auto", settings.bottomScreen.value)
        state.padStep(NxButton.LEFT)
        assertEquals("second", settings.bottomScreen.value)
    }

    // System's Licenses group: paragraphs the selection skips, then a row that opens the website's full list.
    @Test fun system_ends_with_licence_paragraphs_and_a_link_row_that_opens_the_full_list() = runTest {
        val opened = mutableListOf<String>()
        val st = AppState(
            AppDeps(MemorySettings(ContentRef("Home")), source, RecordingRunner(), RecordingPicker(), openUrl = { opened += it }, compute = UnconfinedTestDispatcher(testScheduler)),
            CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
        )
        st.load()
        st.openSettings(SettingsSection.SYSTEM)
        val rows = assertIs<Screen.Settings>(st.screen.value).rows
        val label = rows.indexOfFirst { it.kind == SettingsKind.SECTION && it.label == "Licenses" }
        assertEquals(ABOUT_LICENSES.map { SettingsRow(SettingsKind.TEXT, it) }, rows.subList(label + 1, label + 1 + ABOUT_LICENSES.size))
        assertTrue(ABOUT_LICENSES.any { "MiSans" in it })
        assertEquals(SettingsRow(SettingsKind.LICENSES_LINK, "Full list of licenses", "https://nxredux.com/reference/licenses/"), rows.last())
        assertTrue(rows.filter { it.kind == SettingsKind.TEXT }.none { it.selectable })
        val paragraph = settingsTouchRow(rows[label + 1], null, SettingsSection.SYSTEM)
        assertTrue(paragraph.paragraph)
        val link = settingsTouchRow(rows.last(), null, SettingsSection.SYSTEM)
        assertEquals("", link.info); assertEquals(null, link.value)                    // the URL behind the info icon
        assertEquals("https://nxredux.com/reference/licenses/", link.detail)
        assertEquals(listOf(Hint(NxButton.B, "Back"), Hint(NxButton.A, "Open")), settingsHints(rows, rows.lastIndex))
        st.select(rows.indexOfFirst { it.kind == SettingsKind.COPY_INFO })
        st.onButton(NxButton.DOWN)                                   // past the label and the paragraphs
        assertEquals(rows.lastIndex, st.selection.value.index)
        st.onButton(NxButton.A)
        assertEquals(listOf("https://nxredux.com/reference/licenses/"), opened)
        st.openSelected()                                            // a tap opens it too
        assertEquals(2, opened.size)
        st.onButton(NxButton.UP)                                     // back up past the paragraphs
        assertEquals(SettingsKind.COPY_INFO, rows[st.selection.value.index].kind)
    }

    // Every Settings reset asks first: the row (A or a tap) shows the question and changes nothing; Reset (A) resets,
    // Cancel (B) or Back keeps everything. Layouts' Reset to defaults, Shortcuts' Clear all, the preview pane's tap too.
    @Test fun settings_resets_ask_first() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.MAIN_MENU)
        fun page() = assertIs<Screen.Settings>(state.screen.value)
        settings.infoHidden = com.nxredux.mobile.settings.InfoToggles.hiddenAfterExtraInfo(false)
        val reset = page().rows.indexOfFirst { it.kind == SettingsKind.RESET_DEFAULTS }
        labelTap(state, reset)                                                    // a tap: the question, nothing reset
        assertTrue(page().confirmReset); assertTrue(settings.infoHidden.isNotEmpty())
        assertEquals("Reset to defaults?", settingsResetAsk(page(), state.selection.value.index)?.title)
        state.onButton(NxButton.DOWN)                                             // the dialog holds the pad
        assertEquals(reset, state.selection.value.index)
        state.onButton(NxButton.B)                                                // Cancel: kept
        assertFalse(page().confirmReset); assertTrue(settings.infoHidden.isNotEmpty())
        state.onButton(NxButton.A)                                                // A on the row: asks again
        assertTrue(page().confirmReset)
        assertTrue(state.back())                                                  // Back: kept, still on the page
        assertFalse(page().confirmReset); assertTrue(settings.infoHidden.isNotEmpty()); assertEquals(SettingsSection.MAIN_MENU, page().section)
        state.onButton(NxButton.A); state.onButton(NxButton.A)                    // ask, then Reset
        assertFalse(page().confirmReset); assertTrue(settings.infoHidden.isEmpty())
        // Shortcuts' Clear all asks with its own words.
        state.openSettings(SettingsSection.SHORTCUTS)
        val clear = page().rows.indexOfFirst { it.kind == SettingsKind.RESET_DEFAULTS }
        state.select(clear); state.onButton(NxButton.A)
        assertTrue(page().confirmReset)
        assertEquals("Clear all shortcuts?", settingsResetAsk(page(), clear)?.title)
        state.onButton(NxButton.B)
        assertFalse(page().confirmReset)
    }

    // Controls' reset question names what it puts back: Pad vibration and Game rumble, no pad layouts.
    @Test fun controls_reset_asks_with_its_settings() = runTest {
        val state = state(MemorySettings(ContentRef("Home")))
        state.load()
        state.openSettings(SettingsSection.CONTROLS)
        val page = assertIs<Screen.Settings>(state.screen.value)
        val ask = assertNotNull(settingsResetAsk(page, page.rows.indexOfFirst { it.kind == SettingsKind.RESET_DEFAULTS }))
        assertEquals("Reset to defaults?", ask.title)
        assertTrue("Pad vibration" in ask.text && "Game rumble" in ask.text, ask.text)
        assertFalse("layout" in ask.text, ask.text)
    }

    // A row's full description: its info icon or X (when its line is cut off or says less) opens it; A, B or X close it.
    @Test fun setting_info_popup_opens_on_the_icon_and_x() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.SYSTEM)
        val rows = assertIs<Screen.Settings>(state.screen.value).rows
        val pause = rows.indexOfFirst { it.kind == SettingsKind.PAUSE_UNFOCUSED }
        state.settingEvent(NxSettingEvent.Info(pause))
        val info = state.settingInfo.value ?: error("no info")
        assertEquals("Pause when unfocused", info.title)
        assertEquals(settingsInfo(rows[pause], SettingsSection.SYSTEM).detail, info.text)
        state.onButton(NxButton.DOWN)
        assertEquals(1, state.settingInfo.value!!.scrollSeq)
        state.onButton(NxButton.A)
        assertNull(state.settingInfo.value)
        state.select(pause); state.onButton(NxButton.X)                           // a fuller text: X shows it
        assertNotNull(state.settingInfo.value)
        state.onButton(NxButton.X)
        assertNull(state.settingInfo.value)
        val copy = rows.indexOfFirst { it.kind == SettingsKind.COPY_INFO }
        state.select(copy); state.onButton(NxButton.X)                            // a compact row: X shows its text
        assertEquals(settingsInfo(rows[copy], SettingsSection.SYSTEM).detail, state.settingInfo.value?.text)
        state.onButton(NxButton.X)
        assertNull(state.settingInfo.value)
        val version = rows.indexOfFirst { it.kind == SettingsKind.INFO }
        state.select(version); state.onButton(NxButton.X)                         // no text at all: nothing
        assertNull(state.settingInfo.value)
        state.select(copy); state.onButton(NxButton.X)
        assertTrue(state.back())                                                  // Back closes it
        assertNull(state.settingInfo.value)
        assertIs<Screen.Settings>(state.screen.value)
    }

    @Test fun pad_vibration_row_cycles_on_left_right_and_a_and_keeps_the_selection() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.CONTROLS)
        fun rows() = assertIs<Screen.Settings>(state.screen.value).rows
        state.select(0)
        state.padStep(NxButton.RIGHT)
        assertEquals(PadVibration.MEDIUM, settings.padVibration)
        assertEquals("Medium", rows()[0].secondary)
        assertEquals(ListSelection(0, 6), state.selection.value)
        state.padStep(NxButton.RIGHT)
        assertEquals(PadVibration.STRONG, settings.padVibration)
        assertEquals("Strong", rows()[0].secondary)
        state.padStep(NxButton.RIGHT)                               // wraps
        assertEquals(PadVibration.OFF, settings.padVibration)
        assertEquals("Off", rows()[0].secondary)
        state.padStep(NxButton.LEFT)
        assertEquals(PadVibration.STRONG, settings.padVibration)
    }

    @Test fun controls_reset_puts_pad_vibration_back_and_leaves_the_others() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { changeEveryAppearanceOption(); padVibration = PadVibration.OFF; gameRumble = GameRumble.STRONG }
        val previews = mutableListOf<GameRumble>()
        val state = state(settings, rumblePreview = { previews += it })
        state.load()
        state.openSettings(SettingsSection.CONTROLS)
        state.select(5); state.onButton(NxButton.A); state.onButton(NxButton.A)   // asks, then Reset
        assertEquals(PadVibration.LIGHT, settings.padVibration)
        assertEquals(GameRumble.MEDIUM, settings.gameRumble)
        assertEquals(false, settings.padSkin)                          // Appearance's stays
        assertEquals(emptyList(), previews)                          // a reset plays no preview
        assertEquals(PadTheme.NX_EMBER, settings.padTheme)              // Appearance's stays
        assertEquals(ConsoleArt.NONE, settings.consoleArt)             // Layouts' stays
        assertEquals(SettingsSection.CONTROLS, assertIs<Screen.Settings>(state.screen.value).section)
        assertEquals(ListSelection(5, 6), state.selection.value)
    }

    @Test fun appearance_and_layouts_resets_leave_pad_vibration() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { padVibration = PadVibration.STRONG; gameRumble = GameRumble.OFF }
        val state = state(settings)
        state.load()
        for (section in listOf(SettingsSection.APPEARANCE, SettingsSection.MAIN_MENU)) {
            state.openSettings(section)
            state.select(assertIs<Screen.Settings>(state.screen.value).rows.lastIndex)
            state.onButton(NxButton.A); state.onButton(NxButton.A)   // ask, then confirm
            assertEquals(PadVibration.STRONG, settings.padVibration, section.name)
            assertEquals(GameRumble.OFF, settings.gameRumble, section.name)
        }
    }

    @Test fun home_screen_and_android_games_rows_show_only_with_a_launcher() = runTest {
        val none = state(MemorySettings(ContentRef("Home"))); none.load()
        none.openSettings(SettingsSection.SYSTEM)
        assertTrue(assertIs<Screen.Settings>(none.screen.value).rows.none { it.kind == SettingsKind.HOME_SCREEN })
        none.openSettings(SettingsSection.LIBRARY)
        assertTrue(assertIs<Screen.Settings>(none.screen.value).rows.none { it.kind == SettingsKind.ANDROID_GAMES })
        val with = state(MemorySettings(ContentRef("Home")), launcher = FakeLauncher(), gpuDrivers = FakeGpuDrivers()); with.load(); with.openSettingsMenu()
        val sections = listOf(SettingsSection.LIBRARY, SettingsSection.EMULATORS, SettingsSection.APPEARANCE, SettingsSection.MAIN_MENU, SettingsSection.CONTROLS, SettingsSection.SYSTEM)
        assertEquals(sections, assertIs<Screen.SettingsMenu>(with.screen.value).sections)   // no Launcher category: its rows are on System and Library
        assertEquals(sections, with.settingsSections())   // the two-pane left pane lists the same
        with.openSettings(SettingsSection.SYSTEM)
        // System's options are one group (Player name, Pause when unfocused, Screen care, Use as home screen, Debug log), then About and Licenses.
        val sys = assertIs<Screen.Settings>(with.screen.value).rows
        assertEquals(listOf("About", "Licenses"), sys.filter { it.kind == SettingsKind.SECTION }.map { it.label })
        assertEquals(listOf(SettingsKind.PLAYER_NAME, SettingsKind.PAUSE_UNFOCUSED, SettingsKind.SCREEN_CARE, SettingsKind.HOME_SCREEN, SettingsKind.DEBUG_LOG), sys.take(5).map { it.kind })
    }

    @Test fun the_system_page_toggles_the_home_screen() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { toolApps = listOf("a/A", "b/B") }
        val launcher = FakeLauncher()
        val state = state(settings, launcher = launcher)
        state.load()
        state.openSettings(SettingsSection.SYSTEM)
        val page = assertIs<Screen.Settings>(state.screen.value)
        val at = rowIndex(state, SettingsKind.HOME_SCREEN)
        assertEquals(SettingsKind.SCREEN_CARE, page.rows[at - 1].kind)                         // right under Screen care, no group of its own
        assertEquals(SettingsRow(SettingsKind.HOME_SCREEN, "Use as home screen", "Off"), page.rows[at])
        state.select(at); state.onButton(NxButton.A)
        assertEquals(listOf(true), launcher.homeRequests)
        launcher.home = true; state.onLauncherChanged()                    // the role dialog came back
        assertEquals("On", libraryRow(state, SettingsKind.HOME_SCREEN).secondary)
        state.onButton(NxButton.A)
        assertEquals(listOf(true, false), launcher.homeRequests)
    }

    @Test fun a_refused_home_role_says_where_to_set_it() = runTest {
        val state = state(MemorySettings(ContentRef("Home")), launcher = FakeLauncher())
        state.load()
        state.openSettings(SettingsSection.SYSTEM)
        state.onHomeRoleRefused()
        assertEquals("Set NX Redux as the home app in Android settings → Default apps", state.notice.value)
        assertEquals(SettingsSection.SYSTEM, assertIs<Screen.Settings>(state.screen.value).section)
    }
}
