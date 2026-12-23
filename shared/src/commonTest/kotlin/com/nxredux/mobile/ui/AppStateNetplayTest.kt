package com.nxredux.mobile.ui

import com.nxredux.mobile.library.FakeRomsSource
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.storage.NoUserData
import com.nxredux.mobile.storage.Recent
import com.nxredux.mobile.ui.pad.NxButton
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertSame
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.CoroutineScope

/** Netplay from the menu: Y and the menu entry, and the cable link's search for the other ROM. */
@OptIn(ExperimentalCoroutinesApi::class)
class AppStateNetplayTest : AppStateRig() {
    @Test fun y_opens_netplay_on_supported_game() = runTest {
        val src = FakeRomsSource(
            dirs = mapOf(
                "Home" to listOf("Roms"),
                "Home/Roms" to listOf("Super Nintendo (SFC)", "Game Boy Advance (MGBA)", "Virtual Boy (VB)"),
                "Home/Roms/Super Nintendo (SFC)" to listOf("Super Mario Kart (USA).sfc"),
                "Home/Roms/Game Boy Advance (MGBA)" to listOf("Pokemon Emerald (USA).gba"),
                "Home/Roms/Virtual Boy (VB)" to listOf("Wario Land (USA).vb"),
            ),
        )
        val runner = RecordingRunner()
        val np = com.nxredux.mobile.netplay.FakeNetplayPlatform()
        val state = AppState(
            // The (MGBA) folder names only the console: Default emulators puts its game on mGBA.
            AppDeps(MemorySettings(ContentRef("Home")).apply { defaultTags = mapOf("gba" to "MGBA") }, src, runner, RecordingPicker(), compute = UnconfinedTestDispatcher(testScheduler), netplay = np),
            CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
        )
        state.load()
        val systems = assertIs<Screen.Systems>(state.screen.value).systems
        val controller = assertNotNull(state.netplay)

        // An MGBA game without a Wi-Fi link mode and no cable: the sheet opens on the USB-cable-only page.
        state.openSystem(systems.first { it.tag == "MGBA" })
        state.onButton(NxButton.Y)
        assertEquals("mGBA links this game over the USB cable only, which this device does not have.", assertIs<NetplayPage.Error>(controller.page.value).text)
        state.onButton(NxButton.B)
        assertNull(controller.page.value)
        assertIs<Screen.Games>(state.screen.value)
        state.back()

        state.openSystem(systems.first { it.tag == "VB" })   // no netplay for the Virtual Boy at all: Y does nothing
        state.onButton(NxButton.Y)
        assertNull(controller.page.value)
        assertIs<Screen.Games>(state.screen.value)
        assertTrue(ContextKind.NETPLAY !in run { state.onButton(NxButton.MENU); menuKinds(state) })
        state.onButton(NxButton.B)
        state.back()

        state.openSystem(systems.first { it.tag == "SFC" })
        val games = assertIs<Screen.Games>(state.screen.value)
        state.onButton(NxButton.Y)
        assertEquals("Super Mario Kart", assertIs<NetplayPage.Role>(controller.page.value).title)   // the shown name
        val before = assertIs<NetplayPage.Role>(controller.page.value).selected
        state.onButton(NxButton.RIGHT)   // the sheet takes the pad, not the list: Host Game to Join Game
        assertEquals(before + 1, assertIs<NetplayPage.Role>(controller.page.value).selected)
        assertTrue(state.back())        // Back closes the sheet, the list stays
        assertNull(controller.page.value)
        assertSame(games, state.screen.value)

        choose(state, ContextKind.NETPLAY)   // the context menu's Netplay opens the same sheet
        assertNull(state.screen.value.contextMenu)
        assertIs<NetplayPage.Role>(controller.page.value)
        state.onButton(NxButton.B)
        assertNull(controller.page.value)

        val session = com.nxredux.mobile.netplay.NetplaySession(com.nxredux.mobile.netplay.NetplayRole.CLIENT, "10.0.0.1", "mednafen_supafaust", "snes9x")
        state.launchNetplay(games.entries[0], session)
        assertEquals("mednafen_supafaust", runner.launched.single().core.id)
        assertEquals(session, runner.launched.single().netplay)
        assertNull(runner.launched.single().resumeSlot)
        assertEquals("SFC", runner.launched.single().systemTag)
    }

    @Test fun without_a_netplay_platform_y_and_the_menu_offer_none() = runTest {
        val src = FakeRomsSource(
            dirs = mapOf(
                "Home" to listOf("Roms"),
                "Home/Roms" to listOf("Super Nintendo (SFC)"),
                "Home/Roms/Super Nintendo (SFC)" to listOf("Super Mario Kart (USA).sfc"),
            ),
        )
        val state = AppState(AppDeps(MemorySettings(ContentRef("Home")), src, RecordingRunner(), RecordingPicker(), compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load()
        state.openSystem(assertIs<Screen.Systems>(state.screen.value).systems.first { it.tag == "SFC" })
        assertNull(state.netplay)
        state.onButton(NxButton.Y)
        assertIs<Screen.Games>(state.screen.value)
        state.onButton(NxButton.MENU)
        assertTrue(ContextKind.NETPLAY !in menuKinds(state))
    }

    // Layouts → Button hints / Netplay hint. On the main menu (no hint bar) Netplay always leads a game's menu; Recent
    // and Search are icons, never menu items.
    @Test fun netplay_is_in_the_main_menus_game_menu_recent_and_search_never_are() = runTest {
        val src = FakeRomsSource(
            dirs = mapOf("Home" to listOf("Roms"), "Home/Roms" to listOf("Super Nintendo (SFC)"), "Home/Roms/Super Nintendo (SFC)" to listOf("Super Mario Kart (USA).sfc")),
        )
        suspend fun homeMenu(configure: MemorySettings.() -> Unit): List<ContextKind> {
            val data = FakeUserData(recents = listOf(Recent("/Roms/Super Nintendo (SFC)/Super Mario Kart (USA).sfc")))
            val state = AppState(
                AppDeps(MemorySettings(ContentRef("Home")).apply(configure), src, RecordingRunner(), RecordingPicker(), data, compute = UnconfinedTestDispatcher(testScheduler), netplay = com.nxredux.mobile.netplay.FakeNetplayPlatform()),
                CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
            )
            state.load(); advanceUntilIdle()
            state.selectHome { it is MainRow.Continue }
            state.onButton(NxButton.MENU)
            return menuKinds(state)
        }
        for (configure in listOf<MemorySettings.() -> Unit>({}, { menuButtonHints = false }, { menuButtonHints = true }, { showNetplayHint = false })) {
            val kinds = homeMenu(configure)
            assertEquals(listOf(ContextKind.NETPLAY, ContextKind.PIN), kinds.take(2))
            assertEquals(1, kinds.count { it == ContextKind.NETPLAY })
        }
    }

    // The Games tab is the main menu too and has no hint bar: Netplay leads its game's menu, once, whatever the hints.
    @Test fun netplay_leads_the_games_tabs_game_menu_whatever_the_hints() = runTest {
        val src = FakeRomsSource(
            dirs = mapOf("Home" to listOf("Roms"), "Home/Roms" to listOf("Super Nintendo (SFC)"), "Home/Roms/Super Nintendo (SFC)" to listOf("Super Mario Kart (USA).sfc")),
        )
        suspend fun tabMenu(configure: MemorySettings.() -> Unit): List<ContextKind> {
            val state = AppState(
                AppDeps(MemorySettings(ContentRef("Home")).apply(configure), src, RecordingRunner(), RecordingPicker(), NoUserData, compute = UnconfinedTestDispatcher(testScheduler), netplay = com.nxredux.mobile.netplay.FakeNetplayPlatform()),
                CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
            )
            state.load(); advanceUntilIdle()
            state.selectTab(1); state.gamesTab()
            state.onButton(NxButton.MENU)
            return menuKinds(state)
        }
        for (configure in listOf<MemorySettings.() -> Unit>({ menuButtonHints = true }, { menuButtonHints = false }, { showNetplayHint = false })) {
            val kinds = tabMenu(configure)
            assertEquals(ContextKind.NETPLAY, kinds.first(), kinds.toString())
            assertEquals(1, kinds.count { it == ContextKind.NETPLAY }, kinds.toString())
        }
    }

    @Test fun find_local_rom_looks_only_in_gba_folders() = runTest {
        val gba = ByteArray(4096) { (it * 5).toByte() }
        val gb = ByteArray(4096) { (it * 11).toByte() }
        val src = FakeRomsSource(
            dirs = mapOf(
                "Home" to listOf("Roms"),
                "Home/Roms" to listOf("Game Boy (GB)", "Game Boy Advance (GBA)"),
                "Home/Roms/Game Boy (GB)" to listOf("Tetris.gb"),
                "Home/Roms/Game Boy Advance (GBA)" to listOf("Mario.gba"),
            ),
            bytes = mapOf("Home/Roms/Game Boy Advance (GBA)/Mario.gba" to gba, "Home/Roms/Game Boy (GB)/Tetris.gb" to gb),
        )
        src.sizes["Home/Roms/Game Boy Advance (GBA)/Mario.gba"] = gba.size.toLong()
        src.sizes["Home/Roms/Game Boy (GB)/Tetris.gb"] = gb.size.toLong()
        val state = state(MemorySettings(ContentRef("Home")), src)
        state.load(); advanceUntilIdle()
        fun sha(x: ByteArray) = com.nxredux.mobile.netplay.cablelink.RomHash.sha1Hex(sequenceOf(x))
        assertEquals("Home/Roms/Game Boy Advance (GBA)/Mario.gba", state.findLocalRom(sha(gba), gba.size.toLong(), "GBA"))
        assertEquals("Home/Roms/Game Boy Advance (GBA)/Mario.gba", state.findLocalRom(sha(gba), gba.size.toLong(), "MGBA"))
        assertNull(state.findLocalRom(sha(gb), gb.size.toLong(), "GBA"))
        assertNull(state.findLocalRom(sha(gba), gba.size.toLong(), "GB"))
    }
}
