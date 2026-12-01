package com.nxredux.mobile.ui.nx

import com.nxredux.mobile.achievements.RaAchievement
import com.nxredux.mobile.achievements.RaAchievementState
import com.nxredux.mobile.cheats.CheatEntry
import com.nxredux.mobile.cheats.DolphinPatches
import com.nxredux.mobile.cheats.Ps2PatchGroup
import com.nxredux.mobile.cheats.Ps2PatchList
import com.nxredux.mobile.cheats.Ps2PatchSet
import com.nxredux.mobile.netplay.NetplayRole
import com.nxredux.mobile.netplay.NetplaySession
import com.nxredux.mobile.netplay.NetplayText
import com.nxredux.mobile.shortcuts.ShortcutAction
import com.nxredux.mobile.shortcuts.TouchSlot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GamePanelModelTest {
    private val speedTiles = listOf(Shortcut.FAST_FORWARD, Shortcut.REWIND, Shortcut.RESET)

    private fun shortcuts(
        discCount: Int = 1, discIndex: Int = 0, netplay: Boolean = false,
        ff: Boolean = false, rewind: Boolean? = false, mic: Boolean? = null,
        touch: List<ShortcutAction> = emptyList(), slot: Int? = null,
    ) = GamePanelModel.shortcuts(discCount, discIndex, netplay, ff, rewind, mic, touch, slot)

    @Test fun fast_forward_shows_its_speed() {
        val ff = GamePanelModel.shortcuts(1, 0, netplay = false, ff = false, rewind = null, ffSpeed = 4).first { it.shortcut == Shortcut.FAST_FORWARD }
        assertEquals("4x", ff.value)
        assertNull(shortcuts().first { it.shortcut == Shortcut.FAST_FORWARD }.value)   // no speed given: no value line
    }

    @Test fun tabs_shortcuts_only() {
        assertEquals(listOf(GamePanelTab.SHORTCUTS), GamePanelModel.tabs(raAvailable = false, players = false))
        assertEquals(listOf(GamePanelTab.SHORTCUTS), GamePanelModel.tabs(raAvailable = false, players = false))
    }

    @Test fun tabs_with_ra_and_players() {
        assertEquals(listOf(GamePanelTab.SHORTCUTS, GamePanelTab.ACHIEVEMENTS, GamePanelTab.PLAYERS), GamePanelModel.tabs(raAvailable = true, players = true))
        assertEquals(listOf(GamePanelTab.SHORTCUTS, GamePanelTab.ACHIEVEMENTS), GamePanelModel.tabs(raAvailable = true, players = false))
        assertEquals(listOf(GamePanelTab.SHORTCUTS, GamePanelTab.PLAYERS), GamePanelModel.tabs(raAvailable = false, players = true))
    }

    @Test fun players_show_with_more_than_one_controller() {
        val two = listOf(PlayerSlotRow("a", "Pad A", true), PlayerSlotRow(null, "", false))
        val padA = PlayerPadRow("a", "Pad A")
        val padB = PlayerPadRow("b", "Pad B")
        assertFalse(GamePanelModel.playersShown(two, emptyList()))
        assertFalse(GamePanelModel.playersShown(two, listOf(padA)))             // the built-in controls alone
        assertTrue(GamePanelModel.playersShown(two, listOf(padA, padB)))
        assertFalse(GamePanelModel.playersShown(two.take(1), listOf(padA, padB)))   // a one-player core
        // The only pad left is benched: the tab stays so it can be put back in play.
        assertTrue(GamePanelModel.playersShown(listOf(PlayerSlotRow(null, "", false), PlayerSlotRow(null, "", false)), listOf(padA.copy(benched = true))))
    }

    @Test fun tabs_with_cheats_sit_before_players() {
        assertEquals(listOf(GamePanelTab.SHORTCUTS, GamePanelTab.CHEATS), GamePanelModel.tabs(raAvailable = false, players = false, cheats = true))
        assertEquals(
            listOf(GamePanelTab.SHORTCUTS, GamePanelTab.ACHIEVEMENTS, GamePanelTab.CHEATS, GamePanelTab.PLAYERS),
            GamePanelModel.tabs(raAvailable = true, players = true, cheats = true),
        )
        assertEquals(GamePanelTab.SHORTCUTS, GamePanelModel.resolveTab(GamePanelTab.CHEATS, GamePanelModel.tabs(raAvailable = true, players = true)))
    }

    @Test fun tabs_with_patches_sit_after_cheats() {
        assertEquals(
            listOf(GamePanelTab.SHORTCUTS, GamePanelTab.CHEATS, GamePanelTab.PATCHES, GamePanelTab.PLAYERS),
            GamePanelModel.tabs(raAvailable = false, players = true, cheats = true, patches = true),
        )
        assertEquals(listOf(GamePanelTab.SHORTCUTS, GamePanelTab.PATCHES), GamePanelModel.tabs(raAvailable = false, players = false, patches = true))
    }

    @Test fun patch_rows_carry_notes() {
        val set = Ps2PatchSet.start(setOf("Widescreen 16:9"))
            .withGroups(listOf(Ps2PatchGroup("60 FPS", bootOnly = true), Ps2PatchGroup("Widescreen 16:9", bootOnly = false)))
            .toggle("60 FPS", true).toggle("Widescreen 16:9", false)
        assertEquals(
            listOf(PatchRow("60 FPS", "Takes effect after Reset", true), PatchRow("Widescreen 16:9", "Fully off after Reset", false)),
            GamePanelModel.patchTabRows(set, emptyList(), dolphin = false, launch = null),
        )
    }

    @Test fun patches_text_loading_then_none() {
        assertEquals("Loading the game's patches…", GamePanelModel.patchesText(Ps2PatchSet.EMPTY, emptyList(), dolphin = false))
        assertEquals(
            "No patches for this game.\nDownload them with Tools → Cheats & Patches.",
            GamePanelModel.patchesText(Ps2PatchSet.EMPTY.withGroups(emptyList()), emptyList(), dolphin = false),
        )
        assertNull(GamePanelModel.patchesText(Ps2PatchSet.EMPTY.withGroups(listOf(Ps2PatchGroup("60 FPS", false))), emptyList(), dolphin = false))
    }

    private val health = CheatEntry("Infinite health", "1", "Built-in: Infinite health", enabled = false)
    private val fps = CheatEntry("60FPS", "2", "Built-in: 60FPS", enabled = false)

    @Test fun dolphin_patch_codes_leave_the_cheats_tab() {
        val e = listOf(health, fps)
        assertEquals(listOf(1), GamePanelModel.patchCodes(e, dolphin = true).map { it.index })
        assertEquals(listOf("Infinite health"), GamePanelModel.cheatRows(GamePanelModel.cheatsWithoutPatchCodes(e, dolphin = true)).map { it.name })
        assertEquals(emptyList(), GamePanelModel.patchCodes(e, dolphin = false))
        assertEquals(e, GamePanelModel.cheatsWithoutPatchCodes(e, dolphin = false))
        // a user cheat named like a patch stays a cheat
        val own = CheatEntry("60FPS", "3", "(GameShark) 60FPS", enabled = false)
        assertEquals(emptyList(), GamePanelModel.patchCodes(listOf(own), dolphin = true))
    }

    @Test fun the_patches_tab_lists_dolphin_patches_then_codes() {
        val set = Ps2PatchSet.start(setOf("Fix")).withGroups(listOf(Ps2PatchGroup("Fix", bootOnly = false)))
        val rows = GamePanelModel.patchTabRows(set, listOf(health, fps.copy(enabled = true)), dolphin = true, launch = null)
        assertEquals(listOf("Fix", "60FPS"), rows.map { it.name })
        assertEquals(listOf(true, true), rows.map { it.on })
    }

    @Test fun the_cheats_tab_rows_name_their_cheat() {
        val rows = GamePanelModel.cheatTabRows(listOf(fps, health), dolphin = true)
        assertEquals(listOf("Infinite health"), rows.map { it.name })
        assertEquals(1, rows.single().index)
        assertEquals(GamePanelEvent.SetCheat(1, on = true), GamePanelModel.cheatEvent(0, rows))
        assertEquals(listOf(-1, -1), GamePanelModel.cheatTabRows(listOf(health, fps), dolphin = false).map { it.index })
    }

    @Test fun a_patches_tab_row_is_a_group_or_a_code() {
        val set = Ps2PatchSet.start(emptySet()).withGroups(listOf(Ps2PatchGroup("Fix", bootOnly = false)))
        val entries = listOf(health, fps)
        assertEquals(GamePanelModel.PatchTarget.Group("Fix"), GamePanelModel.patchTarget(0, set, entries, dolphin = true))
        assertEquals(GamePanelModel.PatchTarget.Code(1), GamePanelModel.patchTarget(1, set, entries, dolphin = true))
        assertNull(GamePanelModel.patchTarget(2, set, entries, dolphin = true))
        assertNull(GamePanelModel.patchTarget(1, set, entries, dolphin = false))
    }

    @Test fun wii_widescreen_rows_say_when_they_wait_for_a_fresh_start() {
        val wide = CheatEntry("Widescreen", "3", "Built-in: Widescreen", enabled = true)
        val set = Ps2PatchSet.start(emptySet()).withGroups(listOf(Ps2PatchGroup("16:9 Fix", bootOnly = false), Ps2PatchGroup("Bloom", bootOnly = false)))
        val shape = DolphinPatches.WiiLaunchShape(settingWide = false, patchWide = false)
        val rows = GamePanelModel.patchTabRows(set, listOf(health, fps, wide), dolphin = true, launch = shape)
        assertEquals(listOf("16:9 Fix", "Bloom", "60FPS", "Widescreen"), rows.map { it.name })
        val save = DolphinPatches.SAVE_THEN_FRESH_NOTE
        assertEquals(listOf(save, "", "", save), rows.map { it.note })
        // Saved for game: the fresh start now applies it.
        val saved = GamePanelModel.patchTabRows(set, listOf(health, fps, wide), dolphin = true, launch = shape.saved(DolphinPatches.SavedRows(patches = listOf("Widescreen"))))
        assertEquals(listOf(DolphinPatches.FRESH_START_NOTE, "", "", DolphinPatches.FRESH_START_NOTE), saved.map { it.note })
        // Switched back to the launch shape: no note.
        val back = GamePanelModel.patchTabRows(set, listOf(health, fps, wide.copy(enabled = false)), dolphin = true, launch = shape)
        assertEquals(listOf("", "", "", ""), back.map { it.note })
        assertEquals(listOf("", "", "", ""), GamePanelModel.patchTabRows(set, listOf(health, fps, wide), dolphin = true, launch = null).map { it.note })
    }

    @Test fun a_wii_default_on_widescreen_patch_left_on_says_nothing() {
        val list = Ps2PatchList("R-0", listOf(Ps2PatchGroup("16:9 Fix", bootOnly = false, defaultOn = true)))
        val set = Ps2PatchSet.dolphin(null).withList(list)
        val shape = DolphinPatches.WiiLaunchShape(settingWide = false, patchWide = true)
        assertEquals(listOf(""), GamePanelModel.patchTabRows(set, emptyList(), dolphin = true, launch = shape).map { it.note })
    }

    @Test fun gamecube_widescreen_rows_switched_this_session_wait_for_the_next_area() {
        val wide = CheatEntry("Widescreen", "3", "Built-in: Widescreen", enabled = true)
        val set = Ps2PatchSet.start(setOf("16:9 Fix")).withGroups(listOf(Ps2PatchGroup("16:9 Fix", bootOnly = false), Ps2PatchGroup("Aspect Ratio Fix", bootOnly = false)))
            .copy(resetNotes = false)
        val switched = DolphinPatches.GameCubeSwitches().group("16:9 Fix", wasOn = false).code(1, "60FPS", wasOn = true).code(2, "Widescreen", wasOn = false)
        val rows = GamePanelModel.patchTabRows(set, listOf(health, fps, wide), dolphin = true, launch = switched)
        assertEquals(listOf("16:9 Fix", "Aspect Ratio Fix", "60FPS", "Widescreen"), rows.map { it.name })
        // the unswitched widescreen row and the 60 FPS one say nothing
        assertEquals(listOf(DolphinPatches.NEXT_AREA_NOTE, "", "", DolphinPatches.NEXT_AREA_NOTE), rows.map { it.note })
    }

    @Test fun codes_show_before_the_list_arrives() {
        val rows = GamePanelModel.patchTabRows(Ps2PatchSet.EMPTY, listOf(fps), dolphin = true, launch = null)
        assertEquals(listOf("60FPS"), rows.map { it.name })
        assertNull(GamePanelModel.patchesText(Ps2PatchSet.EMPTY, listOf(fps), dolphin = true))
    }

    @Test fun dolphin_says_no_patches_in_its_own_words() {
        assertEquals(GamePanelModel.NO_PATCHES_DOLPHIN, GamePanelModel.patchesText(Ps2PatchSet.EMPTY.withGroups(emptyList()), emptyList(), dolphin = true))
        assertEquals("Loading the game's patches…", GamePanelModel.patchesText(Ps2PatchSet.EMPTY, emptyList(), dolphin = true))
    }

    @Test fun a_patch_tap_flips_its_switch() {
        val rows = listOf(PatchRow("A", "", false), PatchRow("B", "", true))
        assertEquals(GamePanelEvent.SetPatch(0, on = true), GamePanelModel.patchEvent(0, rows))
        assertEquals(GamePanelEvent.SetPatch(1, on = false), GamePanelModel.patchEvent(1, rows))
        assertNull(GamePanelModel.patchEvent(2, rows))
    }

    @Test fun cheat_rows_take_the_source_from_the_info() {
        val rows = GamePanelModel.cheatRows(listOf(
            CheatEntry("Infinite Lives", "01", "Infinite Lives", enabled = false),
            CheatEntry("Max Score", "02", "(GameShark) Max Score", enabled = true),
            CheatEntry("Speed", "03", "Built-in: Speed", enabled = false),
        ))
        assertEquals(listOf(CheatRow("Infinite Lives", "", false), CheatRow("Max Score", "GameShark", true), CheatRow("Speed", "Built-in", false)), rows)
    }

    @Test fun a_cheat_tap_flips_its_switch() {
        val rows = listOf(CheatRow("A", "", false), CheatRow("B", "", true))
        assertEquals(GamePanelEvent.SetCheat(0, on = true), GamePanelModel.cheatEvent(0, rows))
        assertEquals(GamePanelEvent.SetCheat(1, on = false), GamePanelModel.cheatEvent(1, rows))
        assertNull(GamePanelModel.cheatEvent(2, rows))
    }

    @Test fun no_cheats_text_says_where_to_get_them() {
        assertEquals(
            "No cheats for this game.\nDownload them with Tools → Cheats & Patches, or add a RetroArch .cht file as Cheats/PS/Crash.cht.",
            GamePanelModel.noCheatsText("Cheats/PS", "Crash.cht"),
        )
        assertEquals(
            "No cheats for this game.\nDownload them with Tools → Cheats & Patches, or add a RetroArch .cht file to the Cheats folder.",
            GamePanelModel.noCheatsText("Cheats/PS", ""),
        )
    }

    @Test fun resolve_tab_falls_back_when_gone() {
        val shortcutsOnly = GamePanelModel.tabs(raAvailable = false, players = false)
        assertEquals(GamePanelTab.SHORTCUTS, GamePanelModel.resolveTab(GamePanelTab.ACHIEVEMENTS, shortcutsOnly))
        assertEquals(GamePanelTab.SHORTCUTS, GamePanelModel.resolveTab(GamePanelTab.PLAYERS, shortcutsOnly))
        val all = GamePanelModel.tabs(raAvailable = true, players = true)
        assertEquals(GamePanelTab.PLAYERS, GamePanelModel.resolveTab(GamePanelTab.PLAYERS, all))
        assertEquals(GamePanelTab.ACHIEVEMENTS, GamePanelModel.resolveTab(GamePanelTab.ACHIEVEMENTS, all))
    }

    @Test fun swap_disc_only_multi_disc_and_not_netplay() {
        assertTrue(shortcuts(discCount = 1).none { it.shortcut == Shortcut.SWAP_DISC })
        assertTrue(shortcuts(discCount = 0).none { it.shortcut == Shortcut.SWAP_DISC })
        assertTrue(shortcuts(discCount = 3, netplay = true).none { it.shortcut == Shortcut.SWAP_DISC })
        val swap = shortcuts(discCount = 3, discIndex = 1).single { it.shortcut == Shortcut.SWAP_DISC }
        assertEquals("2/3", swap.value)
        assertEquals("Swap disc", swap.label)
    }

    // The touch buttons' tiles: each button's action in the buttons' order, Save and Load on the first two while unset;
    // one with a tile of the panel's own, a repeat, or a rewind hold where the game can't rewind is left out.
    @Test fun touch_buttons_get_tiles_with_save_and_load_by_default() {
        val save = ShortcutAction.SAVE_STATE; val load = ShortcutAction.LOAD_STATE
        assertEquals(listOf(save, load), GamePanelModel.panelTouchActions(emptyMap(), rewind = true))
        assertEquals(listOf(save, load), GamePanelModel.panelTouchActions(mapOf(TouchSlot.THREE to save, TouchSlot.FOUR to load), rewind = true))
        val set = mapOf(TouchSlot.ONE to ShortcutAction.HOLD_FF, TouchSlot.THREE to ShortcutAction.HOLD_REWIND, TouchSlot.FOUR to ShortcutAction.TOGGLE_FF)
        assertEquals(listOf(ShortcutAction.HOLD_FF, load, ShortcutAction.HOLD_REWIND), GamePanelModel.panelTouchActions(set, rewind = true))
        assertEquals(listOf(ShortcutAction.HOLD_FF, load), GamePanelModel.panelTouchActions(set, rewind = false))
        assertEquals(listOf(save, load), GamePanelModel.panelTouchActions(mapOf(TouchSlot.THREE to ShortcutAction.RESET, TouchSlot.FOUR to ShortcutAction.TOGGLE_REWIND), rewind = true))
    }

    // A core without save states gets no Save / Load tiles, not even the unset buttons' defaults.
    @Test fun no_save_and_load_tiles_without_save_states() {
        assertEquals(emptyList(), GamePanelModel.panelTouchActions(emptyMap(), rewind = true, saveStates = false))
        val set = mapOf(TouchSlot.ONE to ShortcutAction.HOLD_FF, TouchSlot.TWO to ShortcutAction.SAVE_STATE)
        assertEquals(listOf(ShortcutAction.HOLD_FF), GamePanelModel.panelTouchActions(set, rewind = true, saveStates = false))
    }

    // A touch tile is first, named for its action, with the save-state slot under Save and Load; netplay has none.
    @Test fun touch_tiles_come_first_and_name_the_slot() {
        val list = shortcuts(discCount = 2, touch = listOf(ShortcutAction.SAVE_STATE, ShortcutAction.LOAD_STATE, ShortcutAction.HOLD_FF), slot = 2)
        assertEquals(listOf("Save", "Load", "Hold fast forward", "Swap disc", "Fast forward", "Rewind", "Reset"), list.map { it.label })
        assertEquals(listOf("Slot 2", "Slot 2", null), list.take(3).map { it.value })
        assertTrue(list.take(3).all { it.shortcut == Shortcut.TOUCH && it.on == null })
        assertEquals(ShortcutAction.HOLD_FF, list[2].action)
        assertNull(shortcuts(touch = listOf(ShortcutAction.SAVE_STATE)).first().value)   // the slot not read yet
        assertNull(GamePanelModel.eventFor(list.first()))   // its press and release are the tile's own
        assertTrue(shortcuts(netplay = true, touch = listOf(ShortcutAction.SAVE_STATE)).isEmpty())
    }

    @Test fun tiles() {
        for (list in listOf(shortcuts(), shortcuts(discCount = 2))) {
            val tiles = list.filter { it.shortcut in speedTiles }
            assertEquals(speedTiles, tiles.map { it.shortcut })
            assertEquals(listOf(false, false, null), tiles.map { it.on })   // FF and Rewind toggles; Reset an action
        }
        // Display order: the touch buttons, Swap disc, then Fast forward, Rewind, Mic and Reset.
        assertEquals(Shortcut.entries.toList(), shortcuts(discCount = 2, mic = false, touch = listOf(ShortcutAction.SAVE_STATE)).map { it.shortcut })
        // The live state fills the toggle.
        assertEquals(true, shortcuts(ff = true).single { it.shortcut == Shortcut.FAST_FORWARD }.on)
        assertEquals(true, shortcuts(rewind = true).single { it.shortcut == Shortcut.REWIND }.on)
    }

    // The Settings tab is the second-screen panel's: after Shortcuts, only where asked for.
    @Test fun settings_tab_sits_after_shortcuts() {
        assertEquals(listOf(GamePanelTab.SHORTCUTS, GamePanelTab.SETTINGS, GamePanelTab.ACHIEVEMENTS), GamePanelModel.tabs(raAvailable = true, players = false, settings = true))
        assertTrue(GamePanelTab.SETTINGS !in GamePanelModel.tabs(raAvailable = true, players = true, cheats = true))
    }

    // A Settings option: up to four values sit side by side, more step between two arrows (wrapping); a value not among
    // them steps to the first or the last, and a step onto the value in use asks for nothing.
    @Test fun a_quick_choice_marks_its_value_and_steps_round() {
        val scaling = GamePanelModel.quickChoice("k", "Screen Scaling", listOf("Auto", "Native", "Aspect", "Fullscreen"), "Aspect")
        assertEquals(2, scaling.index); assertTrue(scaling.segments); assertTrue(scaling.enabled)
        val shader = GamePanelModel.quickChoice("s", "Shader", listOf("None", "nx/line.glslp", "nx/grid.glslp", "User/crt/easy.glslp", "x.glslp"), "None")
        assertTrue(!shader.segments)
        assertEquals("nx/line.glslp", GamePanelModel.quickStep(shader, 1))
        assertEquals("x.glslp", GamePanelModel.quickStep(shader, -1))
        val gone = shader.copy(index = -1, current = "User/removed.glslp")
        assertEquals("None", GamePanelModel.quickStep(gone, 1)); assertEquals("x.glslp", GamePanelModel.quickStep(gone, -1))
        assertNull(GamePanelModel.quickStep(GamePanelModel.quickChoice("o", "Overlay", listOf("None"), "None"), 1))
        assertTrue(!GamePanelModel.quickChoice("o", "Overlay", listOf("None"), "None").segments)   // one value: nothing to pick between
        assertEquals("easy", GamePanelModel.quickFileLabel("User/crt/easy.glslp"))
        assertEquals("None", GamePanelModel.quickFileLabel("None"))
        assertEquals("scan lines", GamePanelModel.quickFileLabel("scan lines.png"))
    }

    @Test fun rewindHiddenWithoutRewind() {
        val list = shortcuts(rewind = null)
        assertTrue(list.none { it.shortcut == Shortcut.REWIND })
        assertEquals(listOf(Shortcut.FAST_FORWARD, Shortcut.RESET), list.map { it.shortcut })
    }

    @Test fun micTileOrder() {
        val list = shortcuts(mic = false)
        assertEquals(listOf("Fast forward", "Rewind", "Mic", "Reset"), list.takeLast(4).map { it.label })
        assertEquals(false, list.single { it.shortcut == Shortcut.MIC }.on)
    }

    @Test fun micTileSaysWhetherTheButtonShows() {
        assertEquals("Hidden", shortcuts(mic = false).single { it.shortcut == Shortcut.MIC }.value)
        assertEquals("Shown", shortcuts(mic = true).single { it.shortcut == Shortcut.MIC }.value)
    }

    @Test fun micTileHidden() {
        assertTrue(shortcuts(mic = null).none { it.shortcut == Shortcut.MIC })
    }

    @Test fun sessionKeepsOnlyTheMicTile() {
        assertEquals(listOf(Shortcut.MIC), shortcuts(netplay = true, mic = true, discCount = 2, touch = listOf(ShortcutAction.SAVE_STATE)).map { it.shortcut })
    }

    private fun np(role: NetplayRole = NetplayRole.HOST, core: String = "snes9x", usb: Boolean = false) =
        NetplaySession(role, "192.168.1.2", core, core, overUsb = usb)

    @Test fun sessionCardOutsideASession() {
        assertNull(GamePanelModel.session(null, ended = false, dsWireless = false, wirelessNow = null))
    }

    @Test fun sessionCardLockstep() {
        val host = GamePanelModel.session(np(), ended = false, dsWireless = false, wirelessNow = null)!!
        assertEquals("Netplay", host.title)
        assertEquals(listOf("Player 1 · Host", "Wi-Fi"), host.detail)
        assertEquals(NetplayText.SYNC_LOCKED_NOTE, host.note)
        assertEquals("Press MENU to leave", host.hint)
        val guest = GamePanelModel.session(np(NetplayRole.CLIENT, usb = true), ended = false, dsWireless = false, wirelessNow = null)!!
        assertEquals(listOf("Player 2 · Guest", "USB Cable"), guest.detail)
    }

    @Test fun sessionCardNamesTheOtherPlayer() {
        val named = GamePanelModel.session(np().copy(peerName = "Nova"), ended = false, dsWireless = false, wirelessNow = null)!!
        assertEquals(listOf("Player 1 · Host", "Playing with Nova", "Wi-Fi"), named.detail)
    }

    @Test fun sessionCardLink() {
        val ds = GamePanelModel.session(np(NetplayRole.CLIENT, core = "melondsds"), ended = false, dsWireless = false, wirelessNow = null)!!
        assertEquals(listOf("Guest", "Wi-Fi"), ds.detail)
        assertEquals(NetplayText.LINK_LOCKED_NOTE, ds.note)
        assertEquals("Press MENU to disconnect", ds.hint)
    }

    @Test fun sessionCardEnded() {
        val over = GamePanelModel.session(np(), ended = true, dsWireless = false, wirelessNow = null)!!
        assertEquals("Netplay ended", over.title)
        assertEquals("Press MENU to quit", over.hint)
        val cable = GamePanelModel.session(np().copy(cableLink = true), ended = true, dsWireless = false, wirelessNow = null)!!
        assertEquals(NetplayText.CABLE_LINK_ENDED, cable.note)
    }

    @Test fun sessionCardDsWireless() {
        val ds = GamePanelModel.session(null, ended = false, dsWireless = true, wirelessNow = "linked with 1 device")!!
        assertEquals("Local wireless", ds.title)
        assertEquals(listOf("Linked with 1 device"), ds.detail)
        assertEquals("Press MENU to disconnect", ds.hint)
        assertEquals(emptyList(), GamePanelModel.session(null, ended = false, dsWireless = true, wirelessNow = null)!!.detail)
    }

    @Test fun micTileFlips() {
        assertEquals(GamePanelEvent.SetMicButton(shown = false), GamePanelModel.eventFor(shortcuts(mic = true).single { it.shortcut == Shortcut.MIC }))
        assertEquals(GamePanelEvent.SetMicButton(shown = true), GamePanelModel.eventFor(shortcuts(mic = false).single { it.shortcut == Shortcut.MIC }))
    }

    @Test fun netplayHidesAll() {
        for (list in listOf(shortcuts(netplay = true), shortcuts(netplay = true, ff = true, rewind = true), shortcuts(discCount = 2, netplay = true))) {
            assertTrue(list.none { it.shortcut in speedTiles })
        }
    }

    @Test fun ffTileToggles() {
        val off = shortcuts().single { it.shortcut == Shortcut.FAST_FORWARD }
        assertEquals(GamePanelEvent.SetFastForward(on = true), GamePanelModel.eventFor(off))
        val on = shortcuts(ff = true).single { it.shortcut == Shortcut.FAST_FORWARD }
        assertEquals(GamePanelEvent.SetFastForward(on = false), GamePanelModel.eventFor(on))
        assertEquals(GamePanelEvent.SetRewind(on = true), GamePanelModel.eventFor(shortcuts().single { it.shortcut == Shortcut.REWIND }))
        assertEquals(GamePanelEvent.SetRewind(on = false), GamePanelModel.eventFor(shortcuts(rewind = true).single { it.shortcut == Shortcut.REWIND }))
        assertEquals(GamePanelEvent.Reset, GamePanelModel.eventFor(shortcuts().single { it.shortcut == Shortcut.RESET }))
    }

    @Test fun the_event_follows_the_typed_state() {
        val list = shortcuts(discCount = 2)
        assertEquals(GamePanelEvent.SwapDisc, GamePanelModel.eventFor(list.single { it.shortcut == Shortcut.SWAP_DISC }))
        // The event follows the typed state, not the display text.
        val typed = ShortcutState(Shortcut.FAST_FORWARD, "Fast forward", value = "whatever", on = true)
        assertEquals(GamePanelEvent.SetFastForward(false), GamePanelModel.eventFor(typed))
    }

    @Test fun player_tap_cycles_empty_and_every_connected_pad() {
        val slots = listOf(PlayerSlotRow("a", "Pad A", true), PlayerSlotRow(null, "", false))
        val pads = listOf(PlayerPadRow("a", "Pad A"), PlayerPadRow("b", "Pad B"), PlayerPadRow("c", "Pad C"))
        assertEquals(GamePanelEvent.SetPlayer(0, "b"), GamePanelModel.nextPlayer(0, slots, pads))
        assertEquals(GamePanelEvent.SetPlayer(1, "a"), GamePanelModel.nextPlayer(1, slots, pads))
        // After the last pad (a benched one included), Empty again.
        assertEquals(GamePanelEvent.SetPlayer(0, null), GamePanelModel.nextPlayer(0, listOf(PlayerSlotRow("c", "Pad C", true)), pads))
    }

    @Test fun cycle_player_steps_both_ways_and_a_held_slot_starts_from_empty() {
        val slots = listOf(PlayerSlotRow("a", "Pad A", true), PlayerSlotRow("z", "Gone", false))
        val pads = listOf(PlayerPadRow("a", "Pad A"), PlayerPadRow("c", "Benched C"))
        assertEquals("c", GamePanelModel.cyclePlayer(0, 1, slots, pads))
        assertEquals(null, GamePanelModel.cyclePlayer(0, -1, slots, pads))
        assertEquals("a", GamePanelModel.cyclePlayer(1, 1, slots, pads))   // "z" is not connected: from Empty
        assertEquals("c", GamePanelModel.cyclePlayer(1, -1, slots, pads))  // wraps to the last pad
    }

    @Test fun disc_toast_is_one_based() {
        assertEquals("Disc 2 of 3", GamePanelModel.discToast(1, 3))
        assertEquals("Disc 1 of 2", GamePanelModel.discToast(0, 2))
    }

    @Test fun next_disc_cycles() {
        assertEquals(1, GamePanelModel.nextDisc(0, 3))
        assertEquals(2, GamePanelModel.nextDisc(1, 3))
        assertEquals(0, GamePanelModel.nextDisc(2, 3))
        assertEquals(0, GamePanelModel.nextDisc(5, 3))   // a stale index out of range wraps too
    }

    private fun achievement(state: RaAchievementState, points: Int = 10) =
        RaAchievement(1, "First Barrel", "Jump a barrel", points, "b", state, null, null, 0f, 0f, null)

    @Test fun points_badge_only_with_points() {
        assertEquals("10", GamePanelModel.pointsBadge(achievement(RaAchievementState.LOCKED, points = 10)))
        assertNull(GamePanelModel.pointsBadge(achievement(RaAchievementState.UNLOCKED, points = 0)))
    }

    @Test fun header_lines_total_only_and_ra_only_with_a_set() {
        val h = GamePanelHeader("Tetris", null, "GB", 4 * 3_600_000L + 12 * 60_000L, null, "9:00", null)
        assertEquals("Total 4h 12m", GamePanelModel.timeLine(h))
        assertNull(GamePanelModel.raLine(h))
        assertNull(GamePanelModel.raLine(h.copy(ra = 0 to 0)))   // a summary with no achievements: no line, no room
        assertEquals("Achievements 3 / 40", GamePanelModel.raLine(h.copy(ra = 3 to 40)))
    }
}
