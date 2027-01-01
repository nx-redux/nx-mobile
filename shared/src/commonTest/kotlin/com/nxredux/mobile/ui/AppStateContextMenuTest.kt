package com.nxredux.mobile.ui

import com.nxredux.mobile.library.CountingRomsSource
import com.nxredux.mobile.library.Entry
import com.nxredux.mobile.library.FakeRomsSource
import com.nxredux.mobile.library.LibraryIndexCodec
import com.nxredux.mobile.library.RomsSource
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.settings.ExtraFolder
import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.storage.LibraryIndexStore
import com.nxredux.mobile.storage.MemoryLibraryIndexStore
import com.nxredux.mobile.storage.Recent
import com.nxredux.mobile.storage.Shortcut
import com.nxredux.mobile.ui.pad.NxButton
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CompletableDeferred

/** A game's context menu: opening and closing it, its tabs, the emulator switch and Rename. */
@OptIn(ExperimentalCoroutinesApi::class)
class AppStateContextMenuTest : AppStateRig() {
    @Test fun menu_opens_on_multi_tag_consoles_and_switching_writes_the_sidecar_and_moves_the_game() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        val systems = assertIs<Screen.Systems>(state.screen.value).systems
        state.openSystem(systems.first { it.tag == "GB" })
        state.onButton(NxButton.MENU)
        assertNotNull(assertIs<Screen.Games>(state.screen.value).menu)   // every console list has a menu
        assertTrue(ContextKind.EMULATOR !in menuKinds(state))          // GB has one emulator: no Emulator item
        state.onButton(NxButton.B)
        state.back()
        state.openSystem(systems.first { it.tag == "GBA" })
        state.onButton(NxButton.MENU)
        val menu = assertIs<Screen.Games>(state.screen.value).menu!!
        assertEquals("Mario", menu.entry!!.game.shownName)
        assertEquals(listOf(ContextKind.PIN, ContextKind.FAVOURITE, ContextKind.FINISH, ContextKind.ADD_TO_COLLECTION, ContextKind.HIDE, ContextKind.RENAME, ContextKind.GAME_SETTINGS, ContextKind.EMULATOR), menu.items.map { it.kind })
        state.onButton(NxButton.B)
        choose(state, ContextKind.EMULATOR)              // open the Emulator submenu
        assertEquals(listOf("GBA", "MGBA"), assertIs<Screen.Games>(state.screen.value).menu!!.sub!!.values)
        state.onButton(NxButton.DOWN)
        state.onButton(NxButton.A)                       // choose MGBA
        assertEquals("Mario.gba\tMGBA\n", source.textAt("Home/Roms/Game Boy Advance (GBA)/systems.txt"))
        val games = assertIs<Screen.Games>(state.screen.value)
        assertEquals("MGBA", games.system.tag)
        assertEquals(listOf("Mario"), games.games.map { it.shownName })
        assertNull(games.menu)
    }

    @Test fun menu_closes_on_b_and_menu_and_long_press_opens_on_a_row() = runTest {
        val state = state(MemorySettings(ContentRef("Home")))
        state.load()
        val gba = assertIs<Screen.Systems>(state.screen.value).systems.first { it.tag == "GBA" }
        state.openSystem(gba)
        state.openContextMenu(0)
        assertNotNull(assertIs<Screen.Games>(state.screen.value).menu)
        state.onButton(NxButton.B)
        assertNull(assertIs<Screen.Games>(state.screen.value).menu)
        state.onButton(NxButton.MENU); state.onButton(NxButton.MENU)
        assertNull(assertIs<Screen.Games>(state.screen.value).menu)
        assertIs<Screen.Games>(state.screen.value)       // B with the menu closed would have gone back; MENU did not
    }

    @Test fun unassigned_games_get_a_console_menu_that_assigns_the_default_tag() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { extraFolders = listOf(ExtraFolder("e1", ContentRef("sd/Loose"))) }
        val state = state(settings)
        state.load()
        openUnassigned(state)
        choose(state, ContextKind.CONSOLE)                       // Console submenu
        val sub = assertIs<Screen.Games>(state.screen.value).menu!!.sub!!
        repeat(sub.values.indexOf("psp")) { state.onButton(NxButton.DOWN) }
        state.onButton(NxButton.A)
        assertEquals("thing.chd\tPSP\n", source.textAt("Home/Roms/.sources/${settings.extraFolders.single().id}/systems.txt"))
        assertTrue(source.written.none { it.startsWith("sd/") })   // nothing written inside the extra
        val games = assertIs<Screen.Games>(state.screen.value)
        assertEquals("PSP", games.system.tag)
        assertEquals(listOf("thing"), games.games.map { it.shownName })
    }

    private fun AppState.pickConsole(value: String) {
        val menu = assertIs<Screen.Games>(screen.value).menu!!.sub!!
        repeat((menu.values.indexOf(value) - menu.index).mod(menu.values.size)) { onButton(NxButton.DOWN) }
        onButton(NxButton.A)
    }

    @Test fun a_wrongly_placed_game_changes_console_and_auto_takes_it_back() = runTest {
        val src = FakeRomsSource(dirs = mapOf("Home" to listOf("Roms"), "Home/Roms" to emptyList(), "sd/PlayStation" to listOf("G.chd", "H.chd")))
        val settings = MemorySettings(ContentRef("Home")).apply { extraFolders = listOf(ExtraFolder("e1", ContentRef("sd/PlayStation"))) }
        val state = state(settings, src = src)
        state.load()
        state.openSystem(assertIs<Screen.Systems>(state.screen.value).systems.first { it.tag == "PS" })
        choose(state, ContextKind.CONSOLE)
        assertEquals(0, assertIs<Screen.Games>(state.screen.value).menu!!.sub!!.current)   // Auto
        state.pickConsole("ps2")
        assertEquals("G.chd\tPS2\n", src.textAt("Home/Roms/.sources/e1/systems.txt"))
        assertTrue(src.written.none { it.startsWith("sd/") })
        assertEquals("PS2", assertIs<Screen.Games>(state.screen.value).system.tag)

        state.rescan { systems -> state.openSystem(systems.first { it.tag == "PS2" }) }   // the scan keeps it, whatever the folder says
        assertEquals(listOf("G"), assertIs<Screen.Games>(state.screen.value).games.map { it.shownName })
        choose(state, ContextKind.CONSOLE)
        assertIs<Screen.Games>(state.screen.value).menu!!.sub!!.let { assertEquals("ps2", it.values[it.current!!]) }
        state.pickConsole(ContextMenus.AUTO_CONSOLE)
        val games = assertIs<Screen.Games>(state.screen.value)
        assertEquals("PS", games.system.tag)
        assertEquals(listOf("G", "H"), games.games.map { it.shownName })
        assertNull(games.menu)
        assertNull(state.error.value)
    }

    @Test fun a_genesis_pick_on_its_second_emulator_survives_a_scan_of_a_game_gear_folder() = runTest {
        val src = FakeRomsSource(dirs = mapOf("Home" to listOf("Roms"), "Home/Roms" to emptyList(), "sd/Game Gear" to listOf("G.bin")))
        val settings = MemorySettings(ContentRef("Home")).apply {
            extraFolders = listOf(ExtraFolder("e1", ContentRef("sd/Game Gear"))); defaultTags = mapOf("md" to "GPGX")
        }
        val state = state(settings, src = src)
        state.load()
        state.openSystem(assertIs<Screen.Systems>(state.screen.value).systems.first { it.tag == "GG" })
        choose(state, ContextKind.CONSOLE)
        state.pickConsole("md")
        state.rescan { systems -> state.openSystem(systems.first { it.tag == "GPGX" }) }
        assertEquals(listOf("G"), assertIs<Screen.Games>(state.screen.value).games.map { it.shownName })
        choose(state, ContextKind.CONSOLE)
        assertIs<Screen.Games>(state.screen.value).menu!!.sub!!.let { assertEquals("md", it.values[it.current!!]) }
    }

    @Test fun picking_the_console_a_game_is_on_keeps_it_there() = runTest {
        val src = FakeRomsSource(dirs = mapOf("Home" to listOf("Roms"), "Home/Roms" to emptyList(), "sd/PlayStation" to listOf("G.chd")))
        val settings = MemorySettings(ContentRef("Home")).apply { extraFolders = listOf(ExtraFolder("e1", ContentRef("sd/PlayStation"))) }
        val state = state(settings, src = src)
        state.load()
        state.openSystem(assertIs<Screen.Systems>(state.screen.value).systems.first { it.tag == "PS" })
        choose(state, ContextKind.CONSOLE)
        state.pickConsole("ps")
        assertEquals("G.chd\tPS\n", src.textAt("Home/Roms/.sources/e1/systems.txt"))
        val games = assertIs<Screen.Games>(state.screen.value)
        assertEquals("PS", games.system.tag)
        assertNull(games.menu)
    }

    @Test fun context_menu_tabs_switch_with_left_right_and_shoulders_and_submenus_stay_one_column() = runTest {
        val names = (1..9).map { "C$it" }
        val src = FakeRomsSource(
            dirs = mapOf(
                "Home" to listOf("Roms", "Collections"),
                "Home/Roms" to listOf("Game Boy (GB)"),
                "Home/Roms/Game Boy (GB)" to listOf("Tetris.gb"),
                "Home/Collections" to names.map { "$it.txt" },
            ),
            texts = names.associate { "Home/Collections/$it.txt" to "" },
        )
        val state = state(MemorySettings(ContentRef("Home")), src = src)
        state.load()
        state.selectTab(assertIs<Screen.Systems>(state.screen.value).tabs.indexOfFirst { it.category == MenuCategory.CONSOLES })
        state.select(0); state.onButton(NxButton.A)
        state.onButton(NxButton.MENU)
        val menu = assertNotNull(assertIs<Screen.Games>(state.screen.value).menu)
        val tabs = contextMenuTabs(menu.items)
        assertEquals(listOf("Quick", "More"), tabs.map { it.label })
        assertEquals(tabs[0].indices.first(), menu.index)
        state.onButton(NxButton.UP)
        assertEquals(tabs[0].indices.last(), assertIs<Screen.Games>(state.screen.value).menu!!.index)   // UP loops within Quick
        state.onButton(NxButton.R1)
        assertEquals(tabs[1].indices.first(), assertIs<Screen.Games>(state.screen.value).menu!!.index)  // R1 switches to More
        state.onButton(NxButton.LEFT)
        assertEquals(tabs[0].indices.first(), assertIs<Screen.Games>(state.screen.value).menu!!.index)  // LEFT returns to Quick
        state.onButton(NxButton.B)
        choose(state, ContextKind.ADD_TO_COLLECTION)
        fun sub() = assertIs<Screen.Games>(state.screen.value).menu!!.sub!!
        assertTrue(sub().values.size in 9..16, "picker: ${sub().values.size}")
        state.onButton(NxButton.RIGHT)
        assertEquals(0, sub().index)                 // single-column drawer submenu: LEFT/RIGHT do nothing
        repeat(20) { state.onButton(NxButton.DOWN) }
        assertEquals(20 % sub().values.size, sub().index)   // DOWN loops round the picker
    }

    @Test fun an_unassigned_img_offers_only_the_playstation() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { extraFolders = listOf(ExtraFolder("e1", ContentRef("sd/Loose"))) }
        val state = state(settings)
        state.load()
        openUnassigned(state)
        val games = assertIs<Screen.Games>(state.screen.value)
        state.select(games.games.indexOfFirst { it.fileName == "v.img" })
        choose(state, ContextKind.CONSOLE)
        assertEquals(listOf("ps"), assertIs<Screen.Games>(state.screen.value).menu!!.sub!!.values)
        assertNull(state.error.value)
        assertNull(source.textAt("sd/Loose/systems.txt"))
    }

    @Test fun switching_emulator_never_prompts_and_switches_at_once() = runTest {
        val state = state(MemorySettings(ContentRef("Home")), source)
        state.load()
        state.openSystem(assertIs<Screen.Systems>(state.screen.value).systems.first { it.tag == "GBA" })
        choose(state, ContextKind.EMULATOR); state.onButton(NxButton.DOWN); state.onButton(NxButton.A)
        val games = assertIs<Screen.Games>(state.screen.value)
        assertNull(games.menu)
        assertNull(state.error.value)
        assertEquals("MGBA", games.system.tag)
        assertEquals("Mario.gba\tMGBA\n", source.textAt("Home/Roms/Game Boy Advance (GBA)/systems.txt"))
    }

    @Test fun buttons_are_swallowed_while_the_sidecar_write_runs() = runTest {
        val gate = CompletableDeferred<Unit>()
        var writes = 0
        val gated = object : RomsSource by source {
            override suspend fun writeText(dir: ContentRef, name: String, text: String): Boolean { writes++; gate.await(); return source.writeText(dir, name, text) }
        }
        val state = state(MemorySettings(ContentRef("Home")), gated)
        state.load()
        state.openSystem(assertIs<Screen.Systems>(state.screen.value).systems.first { it.tag == "GBA" })
        choose(state, ContextKind.EMULATOR); state.onButton(NxButton.DOWN); state.onButton(NxButton.A)   // choose MGBA: the write suspends
        val during = assertIs<Screen.Games>(state.screen.value)
        assertTrue(during.menu!!.busy)
        state.onButton(NxButton.A); state.onButton(NxButton.B); state.onButton(NxButton.DOWN); state.onButton(NxButton.MENU)
        state.menuSelect(0); state.menuOpen(); state.openContextMenu(0)
        assertTrue(state.back())                          // Back is swallowed too: the menu stays open
        assertEquals(during, state.screen.value)
        assertEquals(1, writes)
        gate.complete(Unit)
        val after = assertIs<Screen.Games>(state.screen.value)
        assertEquals("MGBA", after.system.tag)
        assertNull(after.menu)
        assertEquals(1, writes)
    }

    /** [twoConsoles] with Home's pin on Mario, loaded, on the Games tab with Mario highlighted. */
    private fun TestScope.onGamesTabAtMario(src: FakeRomsSource, store: LibraryIndexStore = MemoryLibraryIndexStore()): AppState {
        val st = state(MemorySettings(ContentRef("Home")), src = src, data = FakeUserData(pins = listOf(Shortcut(mario, "Mario"))), store = store)
        st.load()
        st.onButton(NxButton.R1)
        st.select(st.gamesTab().entries.indexOfFirst { it.game.shownName == "Mario" })
        return st
    }

    @Test fun an_emulator_pick_on_the_games_tab_keeps_the_tab_on_the_game_under_its_new_tag() = runTest {
        val src = twoConsoles()
        val store = MemoryLibraryIndexStore()
        val st = onGamesTabAtMario(src, store)
        choose(st, ContextKind.EMULATOR)
        val sub = assertNotNull(st.screen.value.contextMenu?.sub)
        assertEquals(listOf("GBA", "MGBA"), sub.values)
        assertEquals(0, sub.current)                                    // GBA, the game's own tag, marked
        st.onButton(NxButton.DOWN); st.onButton(NxButton.A)            // MGBA
        assertEquals("Mario.gba\tMGBA\n", src.textAt("Home/Roms/Game Boy Advance (GBA)/systems.txt"))
        val tab = st.gamesTab()
        assertNull(tab.menu)
        assertEquals("Mario", st.highlighted())
        assertEquals("MGBA", tab.entries[st.selection.value.index].system.tag)
        val saved = assertNotNull(store.text?.let(LibraryIndexCodec::decode))
        assertEquals(listOf("Mario.gba"), saved.systems.first { it.tag == "MGBA" }.games.map { it.file })
    }

    @Test fun picking_the_emulator_in_use_on_the_games_tab_only_closes_the_menu() = runTest {
        val src = twoConsoles()
        val st = onGamesTabAtMario(src)
        choose(st, ContextKind.EMULATOR); st.onButton(NxButton.A)       // GBA, already in use
        assertNull(st.gamesTab().menu)
        assertEquals("GBA", st.gamesTab().entries[st.selection.value.index].system.tag)
        assertNull(src.textAt("Home/Roms/Game Boy Advance (GBA)/systems.txt"))
    }

    @Test fun an_emulator_pick_in_search_results_stays_in_them_on_the_game() = runTest {
        val st = state(MemorySettings(ContentRef("Home")), src = twoConsoles()).also { it.load() }
        st.showSearch("mario")
        choose(st, ContextKind.EMULATOR); st.onButton(NxButton.DOWN); st.onButton(NxButton.A)
        val list = assertIs<Screen.Games>(st.screen.value)
        assertEquals(ListSource.Search("mario"), list.source)
        assertNull(list.menu)
        val game = list.entries[st.selection.value.index]
        assertEquals("Mario", game.game.shownName)
        assertEquals("MGBA", game.system.tag)
    }

    @Test fun an_emulator_pick_in_a_collection_stays_in_it_on_the_game() = runTest {
        val src = FakeRomsSource(
            dirs = mapOf(
                "Home" to listOf("Roms", "Collections"),
                "Home/Roms" to listOf("Game Boy (GB)", "Game Boy Advance (GBA)"),
                "Home/Roms/Game Boy (GB)" to listOf("Tetris.gb"),
                "Home/Roms/Game Boy Advance (GBA)" to listOf("Mario.gba"),
                "Home/Collections" to listOf("Mix.txt"),
            ),
            texts = mapOf("Home/Collections/Mix.txt" to "$tetris\n$mario\n"),
        )
        val st = state(MemorySettings(ContentRef("Home")), src = src).also { it.load() }
        assertEquals(listOf("Mix"), st.openCollectionsTab())
        st.onButton(NxButton.A)
        st.select(1)                                                    // Mario, after Tetris
        choose(st, ContextKind.EMULATOR); st.onButton(NxButton.DOWN); st.onButton(NxButton.A)
        assertEquals("Mario.gba\tMGBA\n", src.textAt("Home/Roms/Game Boy Advance (GBA)/systems.txt"))
        val list = assertIs<Screen.Games>(st.screen.value)
        assertEquals(ListSource.Collection("Mix"), list.source)
        assertNull(list.menu)
        assertEquals(1, st.selection.value.index)
        assertEquals("MGBA", list.entries[1].system.tag)
        assertEquals(listOf("Tetris", "Mario"), list.entries.map { it.game.shownName })
    }

    @Test fun a_throwing_sidecar_write_reports_and_closes_the_menu_without_moving_the_game() = runTest {
        var failing = false
        val throwing = object : RomsSource by source {
            override suspend fun writeText(dir: ContentRef, name: String, text: String): Boolean =
                if (failing) throw IllegalStateException("provider gone") else source.writeText(dir, name, text)
            override suspend fun createDirectory(parent: ContentRef, name: String): Entry? =
                if (failing) throw IllegalStateException("provider gone") else source.createDirectory(parent, name)
        }
        val store = MemoryLibraryIndexStore()
        val st = state(MemorySettings(ContentRef("Home")), throwing, store = store)
        st.load()
        val before = store.read()
        st.openSystem(assertIs<Screen.Systems>(st.screen.value).systems.first { it.tag == "GBA" })
        failing = true
        choose(st, ContextKind.EMULATOR); st.onButton(NxButton.DOWN); st.onButton(NxButton.A)   // choose MGBA
        assertEquals("Could not save the emulator choice", st.error.value)
        val games = assertIs<Screen.Games>(st.screen.value)
        assertNull(games.menu)
        assertEquals("GBA", games.system.tag)
        assertEquals(listOf("Mario.gba"), games.games.map { it.fileName })
        assertEquals(before, store.read())
    }

    @Test fun a_switch_whose_move_changes_nothing_rescans_instead_of_keeping_the_old_tag() = runTest {
        val gate = CompletableDeferred<Unit>()
        var gated = false
        val inner = object : RomsSource by source {
            override suspend fun writeText(dir: ContentRef, name: String, text: String): Boolean {
                if (gated) gate.await()
                return source.writeText(dir, name, text)
            }
        }
        val counting = CountingRomsSource(inner)
        val st = state(MemorySettings(ContentRef("Home")), counting)
        st.load()
        st.openSystem(assertIs<Screen.Systems>(st.screen.value).systems.first { it.tag == "GBA" })
        gated = true
        choose(st, ContextKind.EMULATOR); st.onButton(NxButton.DOWN); st.onButton(NxButton.A)   // choose MGBA: the write suspends
        // Meanwhile the library changes under the open list: Mario is no longer in GBA, so the stale list's move is a no-op.
        source.writeText(ContentRef("Home/Roms/Game Boy Advance (GBA)"), "systems.txt", "Mario.gba\tMGBA\n")
        st.rescan()
        assertEquals(listOf("MGBA"), assertIs<Screen.Systems>(st.screen.value).systems.filter { s -> s.games.any { it.fileName == "Mario.gba" } }.map { it.tag })
        counting.calls.clear()
        gate.complete(Unit)
        assertTrue("listChildren:Home/Roms" in counting.calls, counting.calls.toString())   // the scan fallback ran
        val games = assertIs<Screen.Games>(st.screen.value)
        assertEquals("MGBA", games.system.tag)
        assertEquals(listOf("Mario.gba"), games.games.map { it.fileName })
    }

    @Test fun rename_writes_the_alias_updates_the_index_recents_and_pins_and_resorts_the_list() = runTest {
        val src = FakeRomsSource(
            dirs = mapOf("Home" to listOf("Roms"), "Home/Roms" to listOf("Game Boy (GB)"), "Home/Roms/Game Boy (GB)" to listOf("Tetris.gb", "Zelda.gb", "map.txt")),
            texts = mapOf("Home/Roms/Game Boy (GB)/map.txt" to "Zelda.gb\tLink's Awakening\n"),
        )
        val data = FakeUserData(recents = listOf(Recent(tetris, "Tetris")), pins = listOf(Shortcut(tetris, "Tetris")))
        val store = MemoryLibraryIndexStore()
        val state = state(MemorySettings(ContentRef("Home")), src = src, data = data, store = store)
        state.load()
        state.onConsoles(); state.onButton(NxButton.A)                   // GB list
        assertEquals(listOf("Link's Awakening", "Tetris"), assertIs<Screen.Games>(state.screen.value).games.map { it.shownName })
        state.onButton(NxButton.DOWN)
        rename(state, "  Zed Tetris ")
        assertEquals("Tetris.gb\tZed Tetris\nZelda.gb\tLink's Awakening\n", src.textAt("Home/Roms/Game Boy (GB)/map.txt"))
        val list = assertIs<Screen.Games>(state.screen.value)
        assertEquals(listOf("Link's Awakening", "Zed Tetris"), list.games.map { it.shownName })
        assertEquals(1, state.selection.value.index)                     // the row follows the renamed game
        assertNull(list.menu)
        assertEquals("Renamed", state.notice.value)
        assertEquals(listOf(Recent(tetris, "Zed Tetris")), data.recents)
        assertEquals(listOf(Shortcut(tetris, "Zed Tetris")), data.pins)
        assertTrue(LibraryIndexCodec.decode(store.text!!)!!.systems.first { it.tag == "GB" }.games.any { it.file == "Tetris.gb" && it.name == "Zed Tetris" })
        assertTrue(state.back())
        assertEquals(listOf("games", "GB", "tools"), rowKinds(state))             // Tetris is Continue: not in the Pinned row
    }

    @Test fun rename_with_a_blank_or_unchanged_name_writes_nothing() = runTest {
        val state = state(MemorySettings(ContentRef("Home")))
        state.load()
        state.onConsoles()
        state.onButton(NxButton.A)
        rename(state, "   ")
        assertNull(assertIs<Screen.Games>(state.screen.value).menu)
        rename(state, " Tetris ")
        assertNull(assertIs<Screen.Games>(state.screen.value).menu)
        rename(state, "a/b")
        assertNull(assertIs<Screen.Games>(state.screen.value).menu)
        assertTrue(source.written.none { it.endsWith("map.txt") })
        assertNull(state.notice.value)
        choose(state, ContextKind.RENAME); state.onButton(NxButton.B)   // B cancels the prompt
        assertNull(assertIs<Screen.Games>(state.screen.value).menu)
    }

    @Test fun rename_a_home_disc_folder_keys_the_folder_name_in_the_parent_map() = runTest {
        val src = FakeRomsSource(dirs = mapOf(
            "Home" to listOf("Roms"), "Home/Roms" to listOf("PlayStation (PS)"),
            "Home/Roms/PlayStation (PS)" to listOf("FF7"), "Home/Roms/PlayStation (PS)/FF7" to listOf("FF7.m3u", "FF7 (Disc 1).cue", "FF7 (Disc 1).bin"),
        ), texts = mapOf("Home/Roms/PlayStation (PS)/FF7/FF7.m3u" to "FF7 (Disc 1).cue\n"))
        val state = state(MemorySettings(ContentRef("Home")), src = src)
        state.load()
        state.onConsoles()
        state.onButton(NxButton.A)
        rename(state, "Final Fantasy VII")
        assertEquals("FF7\tFinal Fantasy VII\n", src.textAt("Home/Roms/PlayStation (PS)/map.txt"))
        assertEquals(listOf("Final Fantasy VII"), assertIs<Screen.Games>(state.screen.value).games.map { it.shownName })
    }

    @Test fun rename_in_an_extra_writes_the_sources_copy() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { extraFolders = listOf(ExtraFolder("e1", ContentRef("sd/Loose"))) }
        val state = state(settings)
        state.load()
        state.onConsoles()
        state.select(1); state.onButton(NxButton.A)                      // GBA: Kirby (extra) and Mario (home)
        val list = assertIs<Screen.Games>(state.screen.value)
        state.select(list.games.indexOfFirst { it.fileName == "Kirby.gba" })
        rename(state, "Kirby's Dream Land")
        assertEquals("Kirby.gba\tKirby's Dream Land\n", source.textAt("Home/Roms/.sources/${settings.extraFolders.single().id}/map.txt"))
        assertTrue(source.written.none { it.startsWith("sd/") })
    }

    @Test fun text_entry_is_open_only_while_a_rename_or_new_collection_prompt_shows() = runTest {
        val src = sourceWithCollections()
        val state = state(MemorySettings(ContentRef("Home")), src = src)
        state.load()
        state.onConsoles()
        assertFalse(state.textEntryOpen)
        state.select(1); state.onButton(NxButton.A)                      // GB list
        assertFalse(state.textEntryOpen)
        state.onButton(NxButton.MENU); assertFalse(state.textEntryOpen)  // the menu itself is a list
        state.onButton(NxButton.B)
        choose(state, ContextKind.RENAME); assertTrue(state.textEntryOpen)
        state.onButton(NxButton.B); assertFalse(state.textEntryOpen)
        choose(state, ContextKind.ADD_TO_COLLECTION); assertFalse(state.textEntryOpen)   // the collection submenu
        repeat(2) { state.onButton(NxButton.DOWN) }; state.onButton(NxButton.A)          // New collection…
        assertTrue(state.textEntryOpen)
        state.onButton(NxButton.B); assertFalse(state.textEntryOpen)
    }

    @Test fun a_failed_alias_write_reports_and_changes_nothing() = runTest {
        val src = FakeRomsSource(dirs = mapOf("Home" to listOf("Roms"), "Home/Roms" to listOf("Game Boy (GB)"), "Home/Roms/Game Boy (GB)" to listOf("Tetris.gb")), readOnly = setOf("Home"))
        val refusing = object : com.nxredux.mobile.storage.SidecarStore {
            override suspend fun read(sourceId: String, relativeDir: String, file: String): String? = null
            override suspend fun write(sourceId: String, relativeDir: String, file: String, text: String) = false
            override suspend fun list(sourceId: String, relativeDir: String): List<String> = emptyList()
            override suspend fun delete(sourceId: String, relativeDir: String, file: String) = false
        }
        val state = AppState(AppDeps(MemorySettings(ContentRef("Home")), src, RecordingRunner(), RecordingPicker(), sidecarStore = refusing, compute = UnconfinedTestDispatcher(testScheduler)), CoroutineScope(UnconfinedTestDispatcher(testScheduler)))
        state.load()
        state.onConsoles()
        state.onButton(NxButton.A)
        rename(state, "New")
        assertEquals("Could not save the name", state.error.value)
        assertEquals(listOf("Tetris"), assertIs<Screen.Games>(state.screen.value).games.map { it.shownName })
    }
}
