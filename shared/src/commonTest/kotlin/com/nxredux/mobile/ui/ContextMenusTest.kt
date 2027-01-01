package com.nxredux.mobile.ui

import com.nxredux.mobile.library.GameEntry
import com.nxredux.mobile.library.GameMarks
import com.nxredux.mobile.library.Names
import com.nxredux.mobile.library.SystemFolder
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.runner.CoreRegistry
import com.nxredux.mobile.runner.DsMenu
import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.storage.GamePath
import com.nxredux.mobile.ui.pad.NxButton
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ContextMenusTest {
    private fun system(tag: String, unassigned: Boolean = false) =
        SystemFolder(tag, tag, CoreRegistry.forTag(tag), emptyList(), unassigned = unassigned)

    private fun entry(tag: String, unassigned: Boolean = false, file: String = "Mario.gba"): Listed {
        val s = system(tag, unassigned)
        val g = GameEntry(ContentRef("Home/Roms/X ($tag)/$file"), file, Names.stripExtension(file), folder = ContentRef("Home/Roms/X ($tag)"), sourceId = GamePath.HOME, relativeDir = "Roms/X ($tag)")
        return Listed(s, g)
    }

    /** The indices of [items] whose row starts a new group (never 0). */
    private fun groupStarts(items: List<ContextItem>): Set<Int> =
        (1 until items.size).filterTo(mutableSetOf()) { items[it].kind.group != items[it - 1].kind.group }

    private fun kinds(source: ListSource, e: Listed, pinned: Boolean = false) = ContextMenus.itemsFor(source, e, pinned).map { it.kind }

    @Test fun console_lists_offer_pin_hide_rename_collection_then_emulator_for_multi_tag_consoles() {
        val gba = entry("MGBA")
        assertEquals(listOf(ContextKind.PIN, ContextKind.FAVOURITE, ContextKind.FINISH, ContextKind.ADD_TO_COLLECTION, ContextKind.HIDE, ContextKind.RENAME, ContextKind.GAME_SETTINGS, ContextKind.EMULATOR), kinds(ListSource.Console(gba.system), gba))
        assertEquals(listOf(ContextKind.UNPIN, ContextKind.FAVOURITE, ContextKind.FINISH, ContextKind.ADD_TO_COLLECTION, ContextKind.HIDE, ContextKind.RENAME, ContextKind.GAME_SETTINGS, ContextKind.EMULATOR), kinds(ListSource.Console(gba.system), gba, pinned = true))
        val gb = entry("GB", file = "Tetris.gb")
        assertEquals(listOf(ContextKind.PIN, ContextKind.FAVOURITE, ContextKind.FINISH, ContextKind.ADD_TO_COLLECTION, ContextKind.HIDE, ContextKind.RENAME, ContextKind.GAME_SETTINGS), kinds(ListSource.Console(gb.system), gb))
        assertEquals(listOf("Pin to Home", "Add to favourites", "Mark as finished", "Add to collection", "Hide game", "Rename", "Game Settings"), ContextMenus.itemsFor(ListSource.Console(gb.system), gb, false).map { it.label })
        assertEquals("Unpin from Home", ContextMenus.itemsFor(ListSource.Console(gb.system), gb, true)[0].label)
    }

    // With the Home tab hidden a game's menu has no pin row; the rest keeps its order.
    @Test fun aHiddenHomeTabTakesThePinRowsOut() {
        val gb = entry("GB", file = "Tetris.gb")
        val items = ContextMenus.itemsFor(ListSource.Console(gb.system), gb, false)
        assertEquals(items.filter { it.kind != ContextKind.PIN }, ContextMenus.withoutPins(items))
        assertEquals(listOf("Add to favourites", "Mark as finished", "Add to collection", "Hide game", "Rename", "Game Settings"), ContextMenus.withoutPins(items).map { it.label })
        assertEquals(emptyList(), ContextMenus.withoutPins(ContextMenus.itemsFor(ListSource.Console(gb.system), gb, true)).filter { it.kind == ContextKind.UNPIN })
    }

    @Test fun phoneItemFollowsPin() {
        val gb = entry("GB", file = "Tetris.gb")
        val items = ContextMenus.withPhoneShortcut(ContextMenus.itemsFor(ListSource.Console(gb.system), gb, false))
        val kinds = items.map { it.kind }
        assertEquals(kinds.indexOf(ContextKind.PIN) + 1, kinds.indexOf(ContextKind.ADD_TO_PHONE))
        assertEquals("Add home screen icon", items[kinds.indexOf(ContextKind.ADD_TO_PHONE)].label)
        // No pin row (Home tab hidden): after the lead items, here the first row.
        val noPin = ContextMenus.withPhoneShortcut(ContextMenus.withoutPins(ContextMenus.itemsFor(ListSource.Console(gb.system), gb, false, canResume = true)))
        assertEquals(listOf(ContextKind.PLAY_FROM_START, ContextKind.ADD_TO_PHONE, ContextKind.FAVOURITE), noPin.map { it.kind }.take(3))
    }

    @Test fun phoneItemNotForKids() {
        val gb = entry("GB", file = "Tetris.gb")
        val items = ContextMenus.withPhoneShortcut(ContextMenus.itemsFor(ListSource.Console(gb.system), gb, false))
        assertFalse(ContextMenus.kidsPlayItems(items).any { it.kind == ContextKind.ADD_TO_PHONE })
    }

    @Test fun unassigned_lists_offer_hide_rename_and_console_only() {
        val u = entry("", unassigned = true, file = "thing.chd")
        assertEquals(listOf(ContextKind.HIDE, ContextKind.RENAME, ContextKind.CONSOLE), kinds(ListSource.Console(u.system), u))
        assertEquals(listOf(ContextKind.HIDE, ContextKind.RENAME, ContextKind.CONSOLE), kinds(ListSource.Console(u.system), u, pinned = true))
    }

    @Test fun recent_collection_and_hidden_lists_have_their_own_tables() {
        val gba = entry("MGBA")
        assertEquals(listOf(ContextKind.REMOVE_RECENT), kinds(ListSource.Recent, gba))
        assertEquals("Remove from recents", ContextMenus.itemsFor(ListSource.Recent, gba, false)[0].label)
        assertEquals(listOf(ContextKind.PIN, ContextKind.FAVOURITE, ContextKind.FINISH, ContextKind.ADD_TO_COLLECTION, ContextKind.HIDE, ContextKind.RENAME, ContextKind.GAME_SETTINGS, ContextKind.EMULATOR, ContextKind.REMOVE_FROM_COLLECTION), kinds(ListSource.Collection("RPGs"), gba))
        assertEquals("Remove from collection", ContextMenus.itemsFor(ListSource.Collection("RPGs"), gba, false).last().label)
        assertEquals(emptyList(), kinds(ListSource.Hidden, gba))            // Hidden: no menu, A unhides
    }

    @Test fun a_tool_row_offers_pin_or_unpin_when_pinned() {
        assertEquals(listOf(ContextItem(ContextKind.PIN_TOOL, "Pin to Home")), ContextMenus.toolItems(pinned = false))
        assertEquals(emptyList(), ContextMenus.toolItems(pinned = false, pin = false))   // Kids Mode on, or the Home tab hidden
        assertEquals(listOf(ContextItem(ContextKind.UNPIN_TOOL, "Unpin from Home")), ContextMenus.toolItems(pinned = true))
    }

    @Test fun a_collection_row_offers_rename_and_delete_captioned_with_its_name() {
        assertEquals(
            listOf(ContextItem(ContextKind.RENAME_COLLECTION, "Rename"), ContextItem(ContextKind.DELETE_COLLECTION, "Delete")),
            ContextMenus.collectionItems(),
        )
        val m = ContextMenu(null, ContextMenus.collectionItems(), collection = "RPGs")
        assertEquals("RPGs", m.caption)
        assertNull(m.entry)
        assertNull(m.tool)
    }

    @Test fun fetch_art_follows_game_settings_where_offered_and_never_in_unassigned() {
        val gb = entry("GB", file = "Tetris.gb")
        assertEquals(listOf(ContextKind.PIN, ContextKind.FAVOURITE, ContextKind.FINISH, ContextKind.ADD_TO_COLLECTION, ContextKind.HIDE, ContextKind.RENAME, ContextKind.GAME_SETTINGS, ContextKind.FETCH_ART),
            ContextMenus.itemsFor(ListSource.Console(gb.system), gb, false, art = ArtMenuItem.FETCH).map { it.kind })
        assertEquals("Fetch art", ContextMenus.itemsFor(ListSource.Collection("RPGs"), gb, false, art = ArtMenuItem.FETCH)[7].label)
        val u = entry("", unassigned = true, file = "thing.chd")
        assertTrue(ContextKind.FETCH_ART !in ContextMenus.itemsFor(ListSource.Console(u.system), u, false, art = ArtMenuItem.FETCH).map { it.kind })
    }

    @Test fun change_art_replaces_fetch_art_when_game_has_art() {
        val gb = entry("GB", file = "Tetris.gb")
        for (src in listOf(ListSource.Console(gb.system), ListSource.Collection("RPGs"), ListSource.Search("tetris"))) {
            val change = ContextMenus.itemsFor(src, gb, false, art = ArtMenuItem.CHANGE).map { it.label }
            assertTrue("Change art" in change, "$src $change")
            assertTrue("Fetch art" !in change, "$src $change")
            val fetch = ContextMenus.itemsFor(src, gb, false, art = ArtMenuItem.FETCH).map { it.label }
            assertTrue("Fetch art" in fetch && "Change art" !in fetch, "$src $fetch")
            val none = ContextMenus.itemsFor(src, gb, false, art = ArtMenuItem.NONE).map { it.label }
            assertTrue("Fetch art" !in none && "Change art" !in none, "$src $none")
        }
        // In Fetch art's place: after Game Settings, before Remove from collection.
        assertEquals(ContextKind.CHANGE_ART, ContextMenus.itemsFor(ListSource.Collection("RPGs"), gb, false, art = ArtMenuItem.CHANGE)[7].kind)
    }

    @Test fun context_menu_has_netplay_only_for_supported_tags() {
        val sfc = entry("SFC", file = "Super Mario Kart (USA).sfc")
        val gba = entry("GBA")
        val gg = entry("GG", file = "Sonic.gg")
        val nds = entry("NDS", file = "Mario Kart DS.nds")
        val dc = entry("DC", file = "Daxter.cdi")
        val vb = entry("VB", file = "Wario Land.vb")
        fun netplay(e: Listed, source: ListSource = ListSource.Console(e.system), on: Boolean = true) =
            ContextMenus.itemsFor(source, e, false, netplay = on).filter { it.kind == ContextKind.NETPLAY }
        assertEquals(listOf(ContextItem(ContextKind.NETPLAY, "Netplay")), netplay(sfc))
        assertEquals(listOf(ContextItem(ContextKind.NETPLAY, "Netplay")), netplay(sfc, ListSource.Collection("RPGs")))
        assertEquals(ContextKind.NETPLAY, ContextMenus.itemsFor(ListSource.Console(sfc.system), sfc, false, netplay = true)
            .map { it.kind }.first())   // the first row, ahead of the library items
        assertEquals(listOf(ContextItem(ContextKind.NETPLAY, "Netplay")), netplay(gba))   // GBA link
        assertEquals(listOf(ContextItem(ContextKind.NETPLAY, "Netplay")), netplay(gg))   // GG lockstep, as the handheld's GG.pak
        assertEquals(listOf(ContextItem(ContextKind.NETPLAY, "Netplay")), netplay(nds))   // DS local wireless
        assertEquals(listOf(ContextItem(ContextKind.NETPLAY, "Netplay")), netplay(dc))   // flycast's GGPO rollback
        assertTrue(netplay(vb).isEmpty())
        assertTrue(netplay(sfc, on = false).isEmpty())   // a platform without netplay
        assertTrue(netplay(sfc, ListSource.Recent).isEmpty())
        val u = entry("SFC", unassigned = true, file = "thing.sfc")
        assertTrue(netplay(u).isEmpty())
    }

    @Test fun the_collection_picker_ends_with_new_collection() {
        val m = ContextMenus.collectionMenu(listOf("Racing", "RPGs"))
        assertEquals("Add to collection", m.title)
        assertEquals(listOf("Racing", "RPGs", "New collection…"), m.labels)
        assertEquals(listOf("Racing", "RPGs", ""), m.values)
        assertEquals(0, m.index)
        assertNull(m.current)
        assertEquals(listOf("New collection…"), ContextMenus.collectionMenu(emptyList()).labels)
    }

    @Test fun list_titles() {
        assertEquals("Recently Played", ListSource.Recent.title)
        assertEquals("RPGs", ListSource.Collection("RPGs").title)
        assertEquals("Hidden games", ListSource.Hidden.title)
        assertEquals("Game Boy Advance", ListSource.Console(SystemFolder("Game Boy Advance", "GBA", CoreRegistry.forTag("GBA"), emptyList())).title)
    }
    @Test fun game_list_titles_are_the_lists_own_names() {
        val sfc = SystemFolder("Super Nintendo ES", "SFC", CoreRegistry.forTag("SFC"), emptyList())
        val supa = SystemFolder("Super Nintendo ES", "SUPA", CoreRegistry.forTag("SUPA"), emptyList())
        assertEquals("ColecoVision", ListSource.Console(SystemFolder("ColecoVision", "COLECO", CoreRegistry.forTag("COLECO"), emptyList())).title)
        assertEquals("Super Nintendo ES", ListSource.Console(listOf(sfc, supa)).title)
        assertEquals("Android", ListSource.Console(SystemFolder("Android", ANDROID_TAG, null, emptyList(), android = true)).title)
        assertEquals("RPGs", ListSource.Collection("RPGs").title)
        assertEquals("Unassigned", ListSource.Console(SystemFolder("Unassigned", "", null, emptyList(), unassigned = true)).title)
        assertEquals("Hidden games", ListSource.Hidden.title)
        assertEquals("Recently Played", ListSource.Recent.title)
    }
    @Test fun emulator_menu_lists_the_consoles_tags_with_the_current_one_marked() {
        val m = ContextMenus.emulatorMenu(system("MGBA"))!!
        assertEquals("Emulator", m.title)
        assertEquals(listOf("GBA", "MGBA"), m.values)
        assertEquals(listOf("GBA (gpsp)", "MGBA (mgba)"), m.labels)
        assertEquals(1, m.current)
        assertEquals(1, m.index)
        val md = ContextMenus.emulatorMenu(system("GPGX"))!!   // Sega Genesis: PicoDrive or Genesis Plus GX
        assertEquals(listOf("MD", "GPGX"), md.values)
        assertEquals(listOf("MD (picodrive)", "GPGX (genesis_plus_gx)"), md.labels)
        assertEquals(1, md.current)
        val sms = ContextMenus.emulatorMenu(system("GPGX_SMS"))!!   // Master System: Genesis Plus GX shows as the handheld's GPGX
        assertEquals(listOf("SMS", "GPGX_SMS"), sms.values)
        assertEquals(listOf("SMS (picodrive)", "GPGX (genesis_plus_gx)"), sms.labels)
        assertEquals(1, sms.current)
        assertNull(ContextMenus.emulatorMenu(system("GB")))
    }
    @Test fun console_menu_offers_consoles_whose_core_runs_the_file_and_that_own_its_extension() {
        val m = ContextMenus.consoleMenu("thing.chd")!!
        assertEquals("Console", m.title)
        assertEquals(listOf("psp", "ps2", "ps", "segacd", "pce", "dc", "saturn"), m.values)   // not md: Sega Genesis does not own .chd
        assertEquals(m.values.map { id -> CoreRegistry.consoles.first { it.id == id }.displayName }, m.labels)
        assertEquals(0, m.index)
        assertNull(m.current)
        assertEquals(listOf("gb", "sgb"), ContextMenus.consoleMenu("x.GB")!!.values)
        assertEquals(listOf("ps"), ContextMenus.consoleMenu("v.img")!!.values)
        val every = CoreRegistry.consoles.filter { c -> c.tags.any { CoreRegistry.forTag(it) != null } }.map { it.id }
        assertEquals(every, ContextMenus.consoleMenu("w.zip")!!.values)   // any core may run what an archive holds
        assertEquals(every, ContextMenus.consoleMenu("w.7Z")!!.values)
        assertTrue(every.containsAll(listOf("a2600", "pce", "gba", "sgb")))
        assertNull(ContextMenus.consoleMenu("cart.png"))   // fake08 runs it, but no console owns png
        assertNull(ContextMenus.consoleMenu("notes.txt"))
    }

    @Test fun android_games_offer_pin_or_unpin_rename_the_art_item_and_remove() {
        val s = SystemFolder("Android", ANDROID_TAG, null, emptyList(), android = true)
        val e = Listed(s, GameEntry(ContentRef("app:a/A"), "a/A", "Alpha", folder = ContentRef("app:"), sourceId = "android", relativeDir = ""))
        assertEquals(listOf(ContextKind.PIN, ContextKind.FAVOURITE, ContextKind.FINISH, ContextKind.RENAME, ContextKind.REMOVE_FROM_ANDROID_GAMES), kinds(ListSource.Console(s), e))
        assertEquals(listOf(ContextKind.UNPIN, ContextKind.FAVOURITE, ContextKind.FINISH, ContextKind.RENAME, ContextKind.REMOVE_FROM_ANDROID_GAMES), kinds(ListSource.Console(s), e, pinned = true))
        assertEquals(listOf(ContextKind.PIN, ContextKind.FAVOURITE, ContextKind.FINISH, ContextKind.RENAME, ContextKind.FETCH_ART, ContextKind.REMOVE_FROM_ANDROID_GAMES), ContextMenus.itemsFor(ListSource.Console(s), e, pinned = false, art = ArtMenuItem.FETCH).map { it.kind })
        assertEquals(listOf(ContextKind.UNPIN, ContextKind.FAVOURITE, ContextKind.FINISH, ContextKind.RENAME, ContextKind.CHANGE_ART, ContextKind.REMOVE_FROM_ANDROID_GAMES), ContextMenus.itemsFor(ListSource.Console(s), e, pinned = true, art = ArtMenuItem.CHANGE).map { it.kind })
    }

    @Test fun allGamesOffersSearchItemsForRomsAndAndroidItemsForApps() {
        val rom = entry("GB", file = "Tetris.gb")
        for ((pinned, art) in listOf(false to ArtMenuItem.FETCH, true to ArtMenuItem.CHANGE)) {
            for (canResume in listOf(false, true)) {
                assertEquals(
                    ContextMenus.itemsFor(ListSource.Search("x"), rom, pinned, art, netplay = true, canResume = canResume, netplayLeads = canResume),
                    ContextMenus.itemsFor(ListSource.AllGames, rom, pinned, art, netplay = true, canResume = canResume, netplayLeads = canResume),
                )
            }
        }
        val s = SystemFolder("Android", ANDROID_TAG, null, emptyList(), android = true)
        val app = Listed(s, GameEntry(ContentRef("app:a/A"), "a/A", "Alpha", folder = ContentRef("app:"), sourceId = "android", relativeDir = ""))
        for ((pinned, art) in listOf(false to ArtMenuItem.FETCH, true to ArtMenuItem.CHANGE)) {
            assertEquals(
                ContextMenus.itemsFor(ListSource.Console(s), app, pinned, art),
                ContextMenus.itemsFor(ListSource.AllGames, app, pinned, art),
            )
        }
    }

    @Test fun a_search_list_offers_the_collection_items_without_remove() {
        val entry = entry("GB", file = "Tetris.gb")
        val items = ContextMenus.itemsFor(ListSource.Search("mario"), entry, pinned = false, art = ArtMenuItem.FETCH, netplay = true).map { it.kind }
        val collection = ContextMenus.itemsFor(ListSource.Collection("RPGs"), entry, pinned = false, art = ArtMenuItem.FETCH, netplay = true).map { it.kind }
        assertEquals(collection - ContextKind.REMOVE_FROM_COLLECTION, items)
    }

    private fun lead(source: ListSource, e: Listed, canResume: Boolean = true, netplay: Boolean = true, art: ArtMenuItem = ArtMenuItem.NONE) =
        ContextMenus.itemsFor(source, e, pinned = false, art = art, netplay = netplay, canResume = canResume, netplayLeads = true)

    // A resumes a game with a save state, so its menu leads with Play from start and has no Resume.
    @Test fun a_game_with_a_save_leads_its_menu_with_play_from_start() {
        val e = entry("SFC", file = "Kart.sfc")
        val src = ListSource.Console(e.system)
        val shown = ContextMenus.itemsFor(src, e, pinned = false, netplay = true, canResume = true)
        assertEquals(listOf(ContextKind.PLAY_FROM_START, ContextKind.NETPLAY, ContextKind.PIN, ContextKind.FAVOURITE, ContextKind.FINISH, ContextKind.ADD_TO_COLLECTION, ContextKind.HIDE, ContextKind.RENAME, ContextKind.GAME_SETTINGS, ContextKind.EMULATOR), shown.map { it.kind })
        assertEquals("Play from start", shown[0].label)
        assertEquals(ContextKind.NETPLAY, ContextMenus.itemsFor(src, e, pinned = false, netplay = true).first().kind)   // no save: A plays from the start already
    }

    @Test fun a_hidden_netplay_hint_puts_netplay_after_play_from_start() {
        val e = entry("SFC", file = "Kart.sfc")
        val src = ListSource.Console(e.system)
        assertEquals(listOf(ContextKind.PLAY_FROM_START, ContextKind.NETPLAY, ContextKind.PIN), lead(src, e).map { it.kind }.take(3))
        assertEquals(listOf(ContextKind.NETPLAY, ContextKind.PIN), lead(src, e, canResume = false).map { it.kind }.take(2))
        assertEquals(listOf(ContextKind.PLAY_FROM_START, ContextKind.PIN), lead(src, e, netplay = false).map { it.kind }.take(2))
        val vb = entry("VB", file = "Wario Land.vb")   // a tag without netplay: never Netplay
        assertTrue(ContextKind.NETPLAY !in lead(ListSource.Console(vb.system), vb).map { it.kind })
    }

    @Test fun collection_and_search_menus_list_netplay_once() {
        val e = entry("SFC", file = "Kart.sfc")
        for (src in listOf(ListSource.Collection("RPGs"), ListSource.Search("kart"))) {
            val kinds = lead(src, e, art = ArtMenuItem.FETCH).map { it.kind }
            assertEquals(listOf(ContextKind.PLAY_FROM_START, ContextKind.NETPLAY, ContextKind.PIN), kinds.take(3))
            assertEquals(1, kinds.count { it == ContextKind.NETPLAY })
            assertTrue(ContextKind.FETCH_ART in kinds)
        }
        assertEquals(ContextKind.REMOVE_FROM_COLLECTION, lead(ListSource.Collection("RPGs"), e).last().kind)
    }

    @Test fun recently_played_puts_play_from_start_and_netplay_above_remove() {
        val e = entry("SFC", file = "Kart.sfc")
        assertEquals(listOf(ContextKind.PLAY_FROM_START, ContextKind.NETPLAY, ContextKind.REMOVE_RECENT), lead(ListSource.Recent, e).map { it.kind })
        assertEquals(listOf(ContextKind.REMOVE_RECENT), lead(ListSource.Recent, e, canResume = false, netplay = false).map { it.kind })
    }

    @Test fun unassigned_and_hidden_lists_get_no_lead_items() {
        val u = entry("", unassigned = true, file = "x.7z")
        assertEquals(ContextMenus.itemsFor(ListSource.Console(u.system), u, false), lead(ListSource.Console(u.system), u))
        assertTrue(lead(ListSource.Hidden, u).isEmpty())
    }

    @Test fun aHiddenGamesTabIsOfferedFirst() {
        assertEquals(
            listOf(ContextItem(ContextKind.OPEN_GAMES, "Games"), ContextItem(ContextKind.OPEN_TOOLS, "Apps")),
            ContextMenus.hiddenTabItems(listOf(MenuCategory.TOOLS, MenuCategory.GAMES)),
        )
        assertEquals(MenuCategory.GAMES, ContextMenus.tabOf(ContextKind.OPEN_GAMES))
    }

    @Test fun hiddenTabItemsComeInTheTabsOrder() {
        assertEquals(
            listOf(ContextItem(ContextKind.OPEN_CONSOLES, "Consoles"), ContextItem(ContextKind.OPEN_COLLECTIONS, "Collections"), ContextItem(ContextKind.OPEN_TOOLS, "Apps")),
            ContextMenus.hiddenTabItems(listOf(MenuCategory.TOOLS, MenuCategory.CONSOLES, MenuCategory.COLLECTIONS)),
        )
        assertEquals(emptyList<ContextItem>(), ContextMenus.hiddenTabItems(listOf(MenuCategory.HOME)))
        assertEquals(MenuCategory.TOOLS, ContextMenus.tabOf(ContextKind.OPEN_TOOLS))
        assertEquals(null, ContextMenus.tabOf(ContextKind.PIN))
    }

    @Test fun resume_leads_when_a_resumes_is_off() {
        val e = entry("GB", file = "Tetris.gb")
        val src = ListSource.Console(e.system)
        val off = ContextMenus.itemsFor(src, e, pinned = false, canResume = true, aResumes = false).map { it.kind }
        assertEquals(ContextKind.RESUME, off.first())
        assertTrue(ContextKind.PLAY_FROM_START !in off)
        assertEquals(ContextKind.PLAY_FROM_START, ContextMenus.itemsFor(src, e, pinned = false, canResume = true).first().kind)
        assertTrue(ContextKind.RESUME !in ContextMenus.itemsFor(src, e, pinned = false, canResume = false, aResumes = false).map { it.kind })
        assertTrue(ContextMenus.kidsMayPick(ContextKind.RESUME))
    }

    @Test fun labels_are_sentence_case() {
        val allowed = setOf("Play from start", "Resume", "Netplay", "Pin to Home", "Unpin from Home", "Add to favourites", "Mark as finished", "Add to collection", "Hide game", "Rename", "Game Settings", "Change art", "Fetch art", "Emulator", "Console")
        val gba = entry("MGBA")
        val full = ContextMenus.itemsFor(ListSource.Console(gba.system), gba, false, art = ArtMenuItem.CHANGE, netplay = true, canResume = true, netplayLeads = true).map { it.label }
        assertTrue(full.isNotEmpty() && allowed.containsAll(full), "$full")
        assertEquals("Remove from recents", ContextMenus.itemsFor(ListSource.Recent, gba, false).last().label)
        assertEquals("Remove from collection", ContextMenus.itemsFor(ListSource.Collection("RPGs"), gba, false).last().label)
        val picker = ContextMenus.collectionMenu(listOf("RPG"))
        assertEquals("Add to collection", picker.title)
        assertEquals("New collection…", picker.labels.last())
        assertEquals(listOf("Add to Apps", "Remove from Apps"), listOf(false, true).map { ContextMenus.drawerItems(it, pinned = false)[0].label })
        assertEquals(listOf("Unpin from Home", "Pin to Home"), listOf(true, false).map { ContextMenus.drawerItems(false, pinned = it)[1].label })
    }

    // With no pin row the menu still opens on a way to play, never on a mark.
    @Test fun the_marks_follow_the_ways_to_play_with_the_home_tab_hidden() {
        val sfc = entry("SFC", file = "Kart.sfc")
        val items = ContextMenus.withoutPins(ContextMenus.itemsFor(ListSource.Console(sfc.system), sfc, false, art = ArtMenuItem.CHANGE, netplay = true, canResume = true, netplayLeads = true))
        assertEquals(
            listOf(ContextKind.PLAY_FROM_START, ContextKind.NETPLAY, ContextKind.FAVOURITE, ContextKind.FINISH),
            contextMenuTabs(items)[0].indices.map { items[it].kind }.take(4),
        )
    }

    @Test fun a_marked_game_offers_to_take_its_marks_back() {
        val gb = entry("GB", file = "Tetris.gb")
        val marked = gb.copy(game = gb.game.copy(marks = GameMarks(favourite = true, finished = true)))
        val items = ContextMenus.itemsFor(ListSource.Console(gb.system), marked, false)
        assertEquals(listOf(ContextKind.UNFAVOURITE, ContextKind.UNFINISH), items.map { it.kind }.subList(1, 3))
        assertEquals(listOf("Remove from favourites", "Mark as not finished"), items.map { it.label }.subList(1, 3))
        assertTrue(items.none { ContextMenus.kidsMayPick(it.kind) && it.kind != ContextKind.PIN })
    }

    @Test fun library_items_are_ordered_by_group() {
        val sfc = entry("DC", file = "Daxter.cdi")
        val items = ContextMenus.itemsFor(ListSource.Console(sfc.system), sfc, false, art = ArtMenuItem.CHANGE, netplay = true, canResume = true, netplayLeads = true)
        assertEquals(
            listOf(ContextKind.PLAY_FROM_START, ContextKind.NETPLAY, ContextKind.PIN, ContextKind.FAVOURITE, ContextKind.FINISH, ContextKind.ADD_TO_COLLECTION, ContextKind.HIDE, ContextKind.RENAME, ContextKind.GAME_SETTINGS, ContextKind.CHANGE_ART),
            items.map { it.kind },
        )
    }

    @Test fun the_panel_row_joins_the_set_up_rows_before_the_source_row() {
        val gb = entry("GB", file = "Tetris.gb")
        val recent = ContextMenus.withPanel(ContextMenus.itemsFor(ListSource.Recent, gb, false), "Details")
        assertEquals(listOf(ContextKind.ACHIEVEMENTS, ContextKind.REMOVE_RECENT), recent.map { it.kind })
        assertEquals("Details", recent.first().label)
        assertEquals(setOf(1), groupStarts(recent))
        val collection = ContextMenus.withPanel(ContextMenus.itemsFor(ListSource.Collection("RPGs"), gb, false), "Achievements")
        assertEquals(
            listOf(ContextKind.PIN, ContextKind.FAVOURITE, ContextKind.FINISH, ContextKind.ADD_TO_COLLECTION, ContextKind.HIDE, ContextKind.RENAME, ContextKind.GAME_SETTINGS, ContextKind.ACHIEVEMENTS, ContextKind.REMOVE_FROM_COLLECTION),
            collection.map { it.kind },
        )
        assertEquals("Achievements", collection[7].label)
        assertEquals(setOf(6, 8), groupStarts(collection))
        // No source row: last.
        assertEquals(ContextKind.ACHIEVEMENTS, ContextMenus.withPanel(ContextMenus.itemsFor(ListSource.Console(gb.system), gb, false), "Details").last().kind)
    }

    @Test fun a_group_starts_where_the_kind_changes_never_at_the_top() {
        fun item(k: ContextKind) = ContextItem(k, k.name)
        fun starts(vararg k: ContextKind) = groupStarts(k.map(::item))
        val sfc = entry("DC", file = "Daxter.cdi")
        val items = ContextMenus.itemsFor(ListSource.Console(sfc.system), sfc, false, art = ArtMenuItem.CHANGE, netplay = true, canResume = true, netplayLeads = true)
        assertEquals(setOf(2, 8), groupStarts(items))
        assertEquals(setOf(1), starts(ContextKind.PIN, ContextKind.CHANGE_ART))
        assertEquals(setOf(2), starts(ContextKind.HIDE, ContextKind.RENAME, ContextKind.CONSOLE))
        assertEquals(emptySet(), starts(ContextKind.OPEN_GAMES, ContextKind.OPEN_TOOLS))
        assertEquals(emptySet(), starts())
    }

    @Test fun every_game_list_ends_a_multi_emulator_games_set_up_rows_with_emulator() {
        val gba = entry("MGBA")
        val setUp = listOf(ContextKind.PIN, ContextKind.FAVOURITE, ContextKind.FINISH, ContextKind.ADD_TO_COLLECTION, ContextKind.HIDE, ContextKind.RENAME, ContextKind.GAME_SETTINGS, ContextKind.EMULATOR)
        for (src in listOf(ListSource.AllGames, ListSource.Search("mario"), ListSource.Filtered(ListSource.AllGames, "m"), ListSource.Filtered(ListSource.Search("mario"), "m"))) {
            assertEquals(setUp, kinds(src, gba), "$src")
        }
        for (src in listOf(ListSource.Collection("RPGs"), ListSource.Filtered(ListSource.Collection("RPGs"), "m"))) {
            assertEquals(setUp + ContextKind.REMOVE_FROM_COLLECTION, kinds(src, gba), "$src")
        }
        assertEquals("Emulator", ContextMenus.itemsFor(ListSource.AllGames, gba, false).last().label)
        // After the art row, as in a console's list; the panel row follows it, and the source row stays last.
        val full = ContextMenus.withPanel(
            ContextMenus.itemsFor(ListSource.Collection("RPGs"), gba, false, art = ArtMenuItem.CHANGE, netplay = true, canResume = true, netplayLeads = true),
            "Details",
        )
        assertEquals(
            listOf(
                ContextKind.PLAY_FROM_START, ContextKind.NETPLAY, ContextKind.PIN, ContextKind.FAVOURITE, ContextKind.FINISH, ContextKind.ADD_TO_COLLECTION, ContextKind.HIDE, ContextKind.RENAME,
                ContextKind.GAME_SETTINGS, ContextKind.CHANGE_ART, ContextKind.EMULATOR, ContextKind.ACHIEVEMENTS, ContextKind.REMOVE_FROM_COLLECTION,
            ),
            full.map { it.kind },
        )
        assertEquals(setOf(2, 8, 12), groupStarts(full))
    }

    @Test fun no_emulator_row_for_one_emulator_android_unassigned_system_rows_recents_or_hidden() {
        val gb = entry("GB", file = "Tetris.gb")
        for (src in listOf(ListSource.AllGames, ListSource.Search("t"), ListSource.Collection("RPGs"), ListSource.Filtered(ListSource.Collection("RPGs"), "t"))) {
            assertTrue(ContextKind.EMULATOR !in kinds(src, gb), "$src")
        }
        val android = Listed(
            SystemFolder("Android", ANDROID_TAG, null, emptyList(), android = true),
            GameEntry(ContentRef("app:a/A"), "a/A", "Alpha", folder = ContentRef("app:"), sourceId = "android", relativeDir = ""),
        )
        assertTrue(ContextKind.EMULATOR !in kinds(ListSource.AllGames, android))
        val unassigned = entry("MGBA", unassigned = true)
        for (src in listOf(ListSource.Console(unassigned.system), ListSource.Search("m"), ListSource.Collection("RPGs"))) {
            assertTrue(ContextKind.EMULATOR !in kinds(src, unassigned), "$src")
        }
        val gba = entry("MGBA")
        val row = gba.copy(game = gba.game.copy(ref = ContentRef(DsMenu.CONTENT), fileName = DsMenu.FILE_NAME))
        for (src in listOf(ListSource.Console(row.system), ListSource.AllGames, ListSource.Search("d"), ListSource.Collection("RPGs"))) {
            assertTrue(ContextKind.EMULATOR !in kinds(src, row), "$src")
        }
        assertTrue(ContextKind.EMULATOR !in kinds(ListSource.Recent, gba))
        assertTrue(ContextKind.EMULATOR !in kinds(ListSource.Hidden, gba))
    }

    @Test fun drawer_menu_hides_and_unhides() {
        assertEquals(listOf("Add to Apps", "Pin to Home", "Add to Android games", "Hide app", "App info"), ContextMenus.drawerItems(inTools = false, pinned = false).map { it.label })
        assertEquals(listOf("Unhide app", "App info"), ContextMenus.drawerItems(inTools = false, pinned = false, hidden = true).map { it.label })
        assertEquals(listOf(ContextKind.HIDE_APP, ContextKind.UNHIDE_APP).map { ContextGroup.ORGANISE }, listOf(ContextKind.HIDE_APP, ContextKind.UNHIDE_APP).map { it.group })
        assertFalse(ContextMenus.kidsMayPick(ContextKind.HIDE_APP))
        assertFalse(ContextMenus.kidsMayPick(ContextKind.UNHIDE_APP))
    }

    @Test fun drawer_menu_offers_uninstall_only_for_an_app_the_user_installed() {
        assertEquals(listOf("App info", "Uninstall"), ContextMenus.drawerItems(inTools = false, pinned = false, uninstall = true).takeLast(2).map { it.label })
        assertEquals(listOf("Unhide app", "App info", "Uninstall"), ContextMenus.drawerItems(inTools = false, pinned = false, hidden = true, uninstall = true).map { it.label })
        assertFalse(ContextKind.APP_INFO.opensView)   // Android's own pages: no chevron
        assertFalse(ContextKind.UNINSTALL_APP.opensView)
        listOf(ContextKind.ADD_TO_ANDROID_GAMES, ContextKind.APP_INFO, ContextKind.UNINSTALL_APP).forEach { assertFalse(ContextMenus.kidsMayPick(it)) }
        assertEquals(emptyList(), contextMenuTabs(ContextMenus.drawerItems(inTools = true, pinned = true, uninstall = true)))   // one plain list
    }

    @Test fun hide_app_text_names_only_where_it_is() {
        val x = "\nPress X in the drawer to see hidden apps."
        assertEquals("It also leaves the Apps tab and Home.$x", hideAppText(inTools = true, pinned = true))
        assertEquals("It also leaves the Apps tab.$x", hideAppText(inTools = true, pinned = false))
        assertEquals("It also leaves Home.$x", hideAppText(inTools = false, pinned = true))
    }

    @Test fun hidden_notice_says_what_left() {
        assertEquals("Hidden", hiddenNotice(inTools = false, pinned = false))
        assertEquals("Hidden, and taken out of Apps", hiddenNotice(inTools = true, pinned = false))
        assertEquals("Hidden, and taken out of Home", hiddenNotice(inTools = false, pinned = true))
        assertEquals("Hidden, and taken out of Apps and Home", hiddenNotice(inTools = true, pinned = true))
    }

    @Test fun short_menus_stay_untabbed_and_full_game_menus_split_into_quick_and_more() {
        assertEquals(emptyList(), contextMenuTabs(ContextMenus.drawerItems(inTools = false, pinned = false)))
        assertEquals(emptyList(), contextMenuTabs(ContextMenus.collectionItems()))

        val gba = entry("MGBA")
        val full = ContextMenus.withPanel(
            ContextMenus.itemsFor(ListSource.Collection("RPGs"), gba, false, art = ArtMenuItem.CHANGE, netplay = true, canResume = true, netplayLeads = true),
            "Details",
        )
        val tabs = contextMenuTabs(full)
        assertEquals(listOf("Quick", "More"), tabs.map { it.label })
        assertEquals(
            listOf(ContextKind.PLAY_FROM_START, ContextKind.NETPLAY, ContextKind.PIN, ContextKind.FAVOURITE, ContextKind.FINISH, ContextKind.GAME_SETTINGS, ContextKind.CHANGE_ART),
            tabs[0].indices.map { full[it].kind },
        )
        assertEquals(
            listOf(ContextKind.ADD_TO_COLLECTION, ContextKind.HIDE, ContextKind.RENAME, ContextKind.EMULATOR, ContextKind.ACHIEVEMENTS, ContextKind.REMOVE_FROM_COLLECTION),
            tabs[1].indices.map { full[it].kind },
        )
        assertEquals(tabs[0].indices.first(), contextMenuStartIndex(full))

        // Without Play from start, Netplay leads Quick.
        val netplayFirst = ContextMenus.itemsFor(ListSource.AllGames, gba, false, art = ArtMenuItem.FETCH, netplay = true, canResume = false, netplayLeads = true)
        assertEquals(ContextKind.NETPLAY, netplayFirst.first().kind)
        val nfTabs = contextMenuTabs(netplayFirst)
        assertEquals(nfTabs[0].indices.first(), contextMenuStartIndex(netplayFirst))
        assertEquals(ContextKind.NETPLAY, netplayFirst[contextMenuStartIndex(netplayFirst)].kind)
    }

    @Test fun tabbed_step_loops_within_the_active_tab_and_switches_tabs_on_horizontal_or_shoulders() {
        val gba = entry("MGBA")
        val items = ContextMenus.itemsFor(ListSource.AllGames, gba, false, art = ArtMenuItem.CHANGE, canResume = true)
        val tabs = contextMenuTabs(items)
        val quick = tabs[0].indices
        val more = tabs[1].indices
        assertEquals(quick[1], contextMenuStep(items, quick[0], NxButton.DOWN))
        assertEquals(quick.last(), contextMenuStep(items, quick[0], NxButton.UP))
        assertEquals(quick.first(), contextMenuStep(items, quick.last(), NxButton.DOWN))
        for (switch in listOf(NxButton.RIGHT, NxButton.LEFT, NxButton.R1, NxButton.L1)) {
            assertEquals(more.first(), contextMenuStep(items, quick[2], switch), "$switch from Quick")
            assertEquals(quick.first(), contextMenuStep(items, more.last(), switch), "$switch from More")
        }
        // Short untabbed menu: horizontal and shoulder buttons do nothing; UP/DOWN loop.
        val short = ContextMenus.drawerItems(inTools = false, pinned = false)
        assertEquals(short.size - 1, contextMenuStep(short, 0, NxButton.UP))
        assertEquals(1, contextMenuStep(short, 0, NxButton.DOWN))
        assertEquals(1, contextMenuStep(short, 1, NxButton.RIGHT))
        assertEquals(1, contextMenuStep(short, 1, NxButton.R1))
    }

    private fun extra(tag: String, file: String): Listed = entry(tag, file = file).let { it.copy(game = it.game.copy(sourceId = "e1", relativeDir = "")) }

    @Test fun a_placed_game_of_an_added_folder_can_change_console() {
        val chd = extra("PS", "Game.chd")
        for (src in listOf(ListSource.Console(chd.system), ListSource.Search(""), ListSource.AllGames)) assertEquals(ContextKind.CONSOLE, kinds(src, chd).last(), "$src")
        assertTrue(ContextKind.CONSOLE !in kinds(ListSource.Console(chd.system), entry("PS", file = "Game.chd")))   // home: its folder is its console
        val gba = extra("GBA", "Mario.gba")
        assertTrue(ContextKind.CONSOLE !in kinds(ListSource.Console(gba.system), gba))   // nothing else runs it
    }

    @Test fun a_placed_games_console_menu_leads_with_auto_and_marks_what_is_in_effect() {
        val auto = ContextMenus.consoleMenu("Game.chd", system("PS"), picked = false)!!
        assertEquals("Auto", auto.labels.first())
        assertEquals(ContextMenus.AUTO_CONSOLE, auto.values.first())
        assertEquals(0, auto.current)
        val picked = ContextMenus.consoleMenu("Game.chd", system("PSX"), picked = true)!!
        assertEquals("ps", picked.values[picked.current!!])
        assertEquals(picked.current, picked.index)
    }

    @Test fun files_two_playstations_run_offer_both() {
        assertEquals(listOf("psp", "ps"), ContextMenus.consoleMenu("G.pbp")!!.values)
        assertEquals(listOf("psp", "ps2"), ContextMenus.consoleMenu("G.cso")!!.values)
        assertTrue("ps2" in ContextMenus.consoleMenu("G.bin")!!.values)
    }

    @Test fun gamecube_wii_and_ps2_files_offer_the_consoles_that_share_them() {
        assertEquals(listOf("wii", "gc"), ContextMenus.consoleMenu("G.rvz")!!.values)
        assertEquals(listOf("wii", "gc"), ContextMenus.consoleMenu("G.gcz")!!.values)
        assertTrue(ContextMenus.consoleMenu("G.iso")!!.values.containsAll(listOf("ps2", "wii", "gc")))
        assertTrue("ps2" in ContextMenus.consoleMenu("G.m3u")!!.values)
    }

    // .bin is not a Master System file, but the folder and the Emulator choice can put one there.
    @Test fun a_placed_games_own_console_is_always_offered_so_auto_can_undo_it() {
        val m = ContextMenus.consoleMenu("Game.bin", system("GPGX_SMS"), picked = true)!!
        assertEquals("sms", m.values[m.current!!])
    }
}
