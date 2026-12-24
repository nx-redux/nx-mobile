package com.nxredux.mobile.ui

import com.nxredux.mobile.library.GameEntry
import com.nxredux.mobile.library.Names
import com.nxredux.mobile.library.SystemFolder
import com.nxredux.mobile.library.path
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.runner.CoreRegistry
import com.nxredux.mobile.scraper.ArtOption
import com.nxredux.mobile.scraper.ArtOptionStore
import com.nxredux.mobile.scraper.ArtOptionsPort
import com.nxredux.mobile.scraper.ArtOptionsResult
import com.nxredux.mobile.scraper.ArtSlot
import com.nxredux.mobile.scraper.FetchResult
import com.nxredux.mobile.scraper.GameChoice
import com.nxredux.mobile.scraper.GameChoicesResult
import com.nxredux.mobile.scraper.ItemStatus
import com.nxredux.mobile.scraper.MixCompositor
import com.nxredux.mobile.scraper.OptionImage
import com.nxredux.mobile.scraper.QuietMatch
import com.nxredux.mobile.scraper.ScraperSystems
import com.nxredux.mobile.scraper.SourceId
import com.nxredux.mobile.scraper.fileSlot
import com.nxredux.mobile.settings.ArtMemorySettings
import com.nxredux.mobile.settings.CarouselArt
import com.nxredux.mobile.settings.GameListArt
import com.nxredux.mobile.storage.GamePath
import com.nxredux.mobile.ui.pad.NxButton
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ArtPanelTest {
    private class Settings : ArtMemorySettings(padSkin = false)

    /**
     * Records every call; [options] is what artOptions answers, [fetchGate] holds fetchGame until completed. [early]: the
     * lists a searching call reports as the sources answer (fetchGame, or artOptions when it searches), before its gate
     * ([fetchGate], [searchGate] for artOptions). [choices] per source is what "Which game is this?" lists.
     */
    private class FakePort(var options: List<ArtOption>, var currentKey: String? = null, var currentKeys: Map<ArtSlot, String>? = null) : ArtOptionsPort {
        val calls = mutableListOf<String>()
        var fetchGate: CompletableDeferred<Unit>? = null
        var searchGate: CompletableDeferred<Unit>? = null
        var pickGate: CompletableDeferred<Unit>? = null
        var early: List<List<ArtOption>> = emptyList()
        val picked = mutableListOf<ArtOption>()
        /** The keys optionImage was asked for, in order. */
        val images = mutableListOf<String>()
        var sgdb = false
        var match = QuietMatch.NOT_NEEDED
        var sources = emptyList<String>()
        var choices: Map<String, List<GameChoice>> = emptyMap()
        var currentId: String? = null
        var pickedGame: GameChoice? = null
        var deleted: ArtSlot? = null
        var deleteOk = true
        var kinds = listOf(ArtSlot.SCREENSHOT, ArtSlot.BOX_3D, ArtSlot.BOX_2D, ArtSlot.WHEEL, ArtSlot.MIX, ArtSlot.HERO)
        override suspend fun fetchGame(gamePath: String, replaceExisting: Boolean, wide: Boolean, found: suspend (List<ArtOption>) -> Unit): FetchResult {
            calls += "fetch wide=$wide"
            early.forEach { found(it) }
            fetchGate?.await()
            return FetchResult(ItemStatus.DONE)
        }
        override suspend fun artOptions(gamePath: String, replaceExisting: Boolean, searchAgain: Boolean, autoSearch: Boolean, found: suspend (List<ArtOption>) -> Unit): ArtOptionsResult {
            calls += "options searchAgain=$searchAgain" + (if (autoSearch) "" else " autoSearch=false")
            if (searchAgain || autoSearch) { early.forEach { found(it) }; searchGate?.await() }
            return ArtOptionsResult(options, currentKeys ?: currentKey?.let { k -> options.firstOrNull { it.key == k }?.let { mapOf(it.slot.fileSlot to k) } }.orEmpty())
        }
        /** A link ending "bad" fails (offline); one ending "gone" is a dead link the controller drops. */
        override suspend fun optionImage(gamePath: String, option: ArtOption): OptionImage {
            images += option.key
            return when {
                option.url.endsWith("bad") -> OptionImage(null)
                option.url.endsWith("gone") -> OptionImage(null, dropped = true)
                else -> OptionImage(ContentRef("file:///cache/${option.assetId}"))
            }
        }
        override suspend fun pickOption(gamePath: String, option: ArtOption): Boolean {
            pickGate?.await()
            picked += option; currentKey = option.key; return true
        }
        override val sgdbOn get() = sgdb
        override suspend fun quietMatch(gamePath: String): QuietMatch { calls += "quietMatch"; return match }
        override suspend fun gameSources(gamePath: String) = sources
        override suspend fun gameChoices(gamePath: String, source: String, name: String?, system: Int?): GameChoicesResult {
            calls += "choices $source" + (name?.let { " $it" } ?: "") + (system?.let { " on $it" } ?: "")
            // ScreenScraper answers with the console searched, Game Boy (9) being the game's own.
            return GameChoicesResult(choices[source].orEmpty(), currentId, system = if (source == SourceId.SS) system ?: 9 else null)
        }
        var pickGameGate: CompletableDeferred<Unit>? = null
        override suspend fun pickGame(gamePath: String, choice: GameChoice): Boolean { calls += "pickGame"; pickGameGate?.await(); pickedGame = choice; return true }
        override suspend fun deleteArt(gamePath: String, slot: ArtSlot): Boolean { deleted = slot; return deleteOk }
        override suspend fun kindsOn(gamePath: String) = kinds
    }

    private val game: Listed = run {
        val s = SystemFolder("GB", "GB", CoreRegistry.forTag("GB"), emptyList())
        val file = "Tetris.gb"
        Listed(s, GameEntry(ContentRef("Home/Roms/GB/$file"), file, Names.stripExtension(file), folder = ContentRef("Home/Roms/GB"), sourceId = GamePath.HOME, relativeDir = "Roms/GB"))
    }

    /** A panel on [port], opened on [entry] without a fetch first, and settled. */
    private fun TestScope.opened(port: ArtOptionsPort, entry: Listed = game, onAskName: (String) -> Unit = {}): ArtPanelController =
        ArtPanelController(this, port, Settings(), onPicked = {}, onAskName = onAskName).also { it.open(entry, fetchFirst = false); advanceUntilIdle() }

    private fun opt(slot: ArtSlot, source: String, id: String, note: String? = null) =
        ArtOption(slot, "https://m/$id", source, gameId = "g", assetId = id, note = note)

    private val mixed = listOf(
        opt(ArtSlot.SCREENSHOT, SourceId.SS, "s1", note = "us"),
        opt(ArtSlot.GRID, SourceId.SGDB, "g1"),
        opt(ArtSlot.SCREENSHOT, SourceId.LIBRETRO, "s2"),
        opt(ArtSlot.SCREENSHOT, SourceId.LIBRETRO, "s3"),
        opt(ArtSlot.HERO, SourceId.SGDB, "h1"),
    )

    private val choices = listOf(
        GameChoice(SourceId.SGDB, "1", "Tetris", "1989"),
        GameChoice(SourceId.SGDB, "2", "Tetris DX", "1998"),
    )

    private fun ArtPanel.tabOf(slot: ArtSlot): ArtTab = tabs.first { it.slot == slot }

    // AppSettings' default getter: a fake that does not override showGamesTab reads true, and a set is dropped.
    @Test fun theGamesTabShowsByDefault() {
        val settings = Settings()
        assertTrue(settings.showGamesTab)
        settings.showGamesTab = false
        assertTrue(settings.showGamesTab)
    }

    @Test fun tab_columns_per_kind() {
        assertEquals(4, artTabColumns(ArtSlot.SCREENSHOT))
        assertEquals(5, artTabColumns(ArtSlot.BOX_3D))
        assertEquals(5, artTabColumns(ArtSlot.BOX_2D))
        assertEquals(4, artTabColumns(ArtSlot.WHEEL))
        assertEquals(4, artTabColumns(ArtSlot.MIX))
        assertEquals(5, artTabColumns(ArtSlot.SQUARE))
        assertEquals(3, artTabColumns(ArtSlot.LANDSCAPE))
        assertEquals(5, artTabColumns(ArtSlot.PORTRAIT))
    }

    /** Art fetched while the panel opens (its own fetch, a console run) is the art in use once the list is read. */
    @Test fun the_art_in_use_follows_what_was_fetched() = runTest {
        var library = game
        val c = ArtPanelController(
            this, FakePort(mixed), Settings(), onPicked = {}, resolve = { library },
            refresh = { library = game.copy(game = game.game.copy(boxartRef = ContentRef("box"))) },
        )
        c.open(game, fetchFirst = true); advanceUntilIdle()
        assertEquals(ContentRef("box"), c.panel.value?.tabOf(ArtSlot.BOX_3D)?.inUse)
        assertNull(c.panel.value?.tabOf(ArtSlot.WHEEL)?.inUse)
    }

    /** UP and DOWN scroll a tab without tiles, and move among the tiles of one that has them. */
    @Test fun the_pad_scrolls_an_empty_tab() = runTest {
        val c = opened(FakePort(mixed))
        val steps = mutableListOf<Int>()
        backgroundScope.launch { c.scrollSteps.collect { steps += it } }
        runCurrent()
        c.onButton(NxButton.DOWN); runCurrent()
        assertEquals(emptyList(), steps)
        c.onButton(NxButton.R1); c.onButton(NxButton.DOWN); c.onButton(NxButton.UP); runCurrent()
        assertEquals(listOf(1, -1), steps)
    }

    @Test fun landscape_and_portrait_tabs_follow_square() = runTest {
        val port = FakePort(
            listOf(
                opt(ArtSlot.PORTRAIT, SourceId.SGDB, "p1"), opt(ArtSlot.LANDSCAPE, SourceId.SGDB, "l1"), opt(ArtSlot.SQUARE, SourceId.SGDB, "q1"),
                opt(ArtSlot.SCREENSHOT, SourceId.SS, "s1"),
            ),
        ).apply { kinds = listOf(ArtSlot.SCREENSHOT, ArtSlot.BOX_3D, ArtSlot.SQUARE, ArtSlot.LANDSCAPE, ArtSlot.PORTRAIT) }
        val entry = game.copy(game = game.game.copy(landscapeRef = ContentRef("l"), portraitRef = ContentRef("p")))
        val p = assertNotNull(opened(port, entry).panel.value)
        assertEquals(listOf("Screenshot", "3D box", "Square", "Landscape", "Portrait"), p.tabs.map { it.title })
        assertEquals(listOf(listOf("s1"), emptyList(), listOf("q1"), listOf("l1"), listOf("p1")), p.tabs.map { t -> t.tiles.map { it.option.assetId } })
        assertEquals(listOf(920f / 430f, 2f / 3f), p.tabs.drop(3).map { it.aspect })
        assertEquals(listOf(ContentRef("l"), ContentRef("p")), p.tabs.drop(3).map { it.inUse })
        assertEquals(listOf("Landscape · SteamGridDB", "Portrait · SteamGridDB"), p.tabs.drop(3).map { it.tiles.single().label })
        assertTrue(hasAnyArt(game.game.copy(portraitRef = ContentRef("p"))))
    }

    /** ScreenScraper's region in words where it is a known one, in capitals where not; another source's note as it is. */
    @Test fun a_tiles_label_starts_with_what_tells_it_apart() {
        fun label(source: String, note: String?) = artTileLabel(ArtOption(ArtSlot.SCREENSHOT, "u", source, note = note))
        assertEquals("World · ScreenScraper", label(SourceId.SS, "wor"))
        assertEquals("Japan · ScreenScraper", label(SourceId.SS, "jp"))
        assertEquals("KR · ScreenScraper", label(SourceId.SS, "kr"))
        assertEquals("ScreenScraper", label(SourceId.SS, null))
        assertEquals("Hero · SteamGridDB", artTileLabel(ArtOption(ArtSlot.HERO, "u", SourceId.SGDB, note = "alternate")))
    }

    @Test fun fetch_first_runs_wide_fetch_then_lists_screenshot_options() = runTest {
        val port = FakePort(mixed).apply { fetchGate = CompletableDeferred() }
        val c = ArtPanelController(this, port, Settings(), onPicked = {})
        c.open(game, fetchFirst = true)
        runCurrent()
        assertEquals(ArtPanelPhase.FETCHING, assertNotNull(c.panel.value).phase)
        assertEquals("Tetris", c.panel.value!!.title)
        assertEquals(game.game.path, c.panel.value!!.gamePath)
        port.fetchGate!!.complete(Unit)
        advanceUntilIdle()
        val p = assertNotNull(c.panel.value)
        assertEquals(ArtPanelPhase.READY, p.phase)
        assertEquals(listOf("fetch wide=true", "options searchAgain=false autoSearch=false"), port.calls)   // no second search
        assertEquals(0, p.tab)
        assertEquals(listOf("s1", "s2", "s3"), p.tiles.map { it.option.assetId })   // the Screenshot tab: a hero is not one
        assertEquals(listOf("USA · ScreenScraper", "libretro", "libretro"), p.tiles.map { it.label })
        assertEquals(listOf("Hero · SteamGridDB"), p.tabOf(ArtSlot.HERO).tiles.map { it.label })   // its own tab
        assertEquals("Hero", p.tabOf(ArtSlot.HERO).title)
        assertEquals(listOf("Grid · SteamGridDB"), p.tabOf(ArtSlot.BOX_2D).tiles.map { it.label })   // a grid is a 2D box
        assertEquals(ContentRef("file:///cache/s1"), p.tiles[0].image)   // the previews loaded
        assertNull(p.message)
    }

    @Test fun change_art_lists_without_a_fetch_and_marks_a_failed_preview() = runTest {
        val port = FakePort(listOf(opt(ArtSlot.SCREENSHOT, SourceId.SS, "s1"), ArtOption(ArtSlot.SCREENSHOT, "https://m/bad", SourceId.LIBRETRO, assetId = "s2")), currentKey = ArtOption(ArtSlot.SCREENSHOT, "https://m/bad", SourceId.LIBRETRO, assetId = "s2").key)
        val c = ArtPanelController(this, port, Settings(), onPicked = {})
        c.open(game, fetchFirst = false)
        assertEquals(ArtPanelPhase.LOADING, c.panel.value!!.phase)
        advanceUntilIdle()
        val p = assertNotNull(c.panel.value)
        assertEquals(listOf("options searchAgain=false"), port.calls)
        assertEquals(listOf(false, true), p.tiles.map { it.failed })
        assertEquals(1, p.focus)   // on the picture in use
    }

    // A kind that is off has no tab, so its pictures are never drawn: none of them is downloaded.
    @Test fun a_kind_with_no_tab_downloads_no_preview() = runTest {
        val shot = opt(ArtSlot.SCREENSHOT, SourceId.SS, "s1")
        val port = FakePort(listOf(shot, opt(ArtSlot.WHEEL, SourceId.SS, "w1")))
        port.kinds = listOf(ArtSlot.SCREENSHOT)
        port.early = listOf(port.options)
        val c = ArtPanelController(this, port, Settings(), onPicked = {}, onAskName = {}).also { it.open(game, fetchFirst = true); advanceUntilIdle() }
        assertEquals(listOf(shot.key), port.images)
        assertEquals(listOf(shot.key), c.panel.value!!.tabs.flatMap { it.tiles }.map { it.option.key })
    }

    @Test fun a_dead_link_leaves_the_panel_an_offline_one_stays_failed() = runTest {
        val bad = ArtOption(ArtSlot.SCREENSHOT, "https://m/bad", SourceId.LIBRETRO, assetId = "s2")
        val gone = ArtOption(ArtSlot.SCREENSHOT, "https://m/gone", SourceId.LIBRETRO, assetId = "s3")
        val port = FakePort(listOf(opt(ArtSlot.SCREENSHOT, SourceId.SS, "s1"), gone, bad))
        val c = opened(port)
        val p = assertNotNull(c.panel.value)
        assertEquals(listOf("s1", "s2"), p.tiles.map { it.option.assetId })
        assertEquals(listOf(false, true), p.tiles.map { it.failed })   // "Couldn't load" for the offline one
        c.onButton(NxButton.RIGHT)
        assertEquals(1, c.panel.value!!.focus)
        c.onButton(NxButton.DOWN)   // no row below
        assertEquals(1, c.panel.value!!.focus)
    }

    @Test fun a_picks_focused_tile_and_marks_it() = runTest {
        val port = FakePort(mixed)
        val picked = mutableListOf<String>()
        val c = ArtPanelController(this, port, Settings(), onPicked = { picked += it })
        c.open(game, fetchFirst = false)
        advanceUntilIdle()
        c.onButton(NxButton.RIGHT); c.onButton(NxButton.RIGHT); c.onButton(NxButton.RIGHT); c.onButton(NxButton.LEFT); c.onButton(NxButton.RIGHT)
        assertEquals(2, c.panel.value!!.focus)
        c.onButton(NxButton.A)
        advanceUntilIdle()
        val tile2 = c.panel.value!!.tiles[2].option
        assertEquals(listOf(tile2), port.picked)
        assertEquals(mapOf(ArtSlot.SCREENSHOT to tile2.key), c.panel.value!!.currentKeys)
        assertEquals(listOf(game.game.path), picked)
        assertNotNull(c.panel.value)   // stays open
        c.tap(0)                        // a tap picks too
        advanceUntilIdle()
        assertEquals(c.panel.value!!.tiles[0].option.key, c.panel.value!!.currentKeys[ArtSlot.SCREENSHOT])
        assertEquals(0, c.panel.value!!.focus)
    }

    @Test fun picking_the_current_picture_goes_through() = runTest {
        val port = FakePort(mixed, currentKey = mixed[0].key)   // the ScreenScraper screenshot, tile 0
        val c = opened(port)
        assertEquals(0, c.panel.value!!.focus)
        c.onButton(NxButton.A)
        advanceUntilIdle()
        assertEquals(listOf(mixed[0]), port.picked)   // the controller records it as the pick
    }

    @Test fun search_again_reloads_with_search_again_true() = runTest {
        val port = FakePort(mixed)
        val c = opened(port)
        port.options = mixed.take(1)
        c.onButton(NxButton.X)
        assertEquals(ArtPanelPhase.LOADING, c.panel.value!!.phase)
        advanceUntilIdle()
        assertEquals(listOf("options searchAgain=false", "options searchAgain=true"), port.calls)
        assertEquals(1, c.panel.value!!.tiles.size)
        assertTrue(c.panel.value!!.tabOf(ArtSlot.BOX_2D).tiles.isEmpty())
        assertNull(c.panel.value!!.message)
    }

    @Test fun a_grid_and_hero_with_one_asset_id_are_two_tiles() = runTest {
        val port = FakePort(listOf(opt(ArtSlot.GRID, SourceId.SGDB, "77"), opt(ArtSlot.HERO, SourceId.SGDB, "77")))
        val c = opened(port)
        val p = assertNotNull(c.panel.value)
        assertEquals(listOf("Grid · SteamGridDB", "Hero · SteamGridDB"), p.tabs.flatMap { it.tiles }.map { it.label })
        assertEquals(2, p.tabs.flatMap { it.tiles }.map { it.option.key }.toSet().size)
    }

    @Test fun an_empty_list_leaves_every_tab_empty() = runTest {
        val c = ArtPanelController(this, FakePort(emptyList()), Settings(), onPicked = {})
        c.open(game, fetchFirst = true)
        advanceUntilIdle()
        val p = assertNotNull(c.panel.value)
        assertEquals(ArtPanelPhase.READY, p.phase)
        assertNull(p.message)   // each tab says "None found"
        assertEquals(0, p.focus)
        assertEquals(6, p.tabs.size)
        assertTrue(p.tabs.all { it.tiles.isEmpty() })
    }

    @Test fun tabs_follow_kinds_on() = runTest {
        val port = FakePort(
            listOf(
                opt(ArtSlot.WHEEL, SourceId.SS, "w1"), opt(ArtSlot.BOX_3D, SourceId.SS, "b3"), opt(ArtSlot.SQUARE, SourceId.SGDB, "q1"),
                opt(ArtSlot.HERO, SourceId.SGDB, "h1"), opt(ArtSlot.SCREENSHOT, SourceId.SS, "s1"),
            ),
        ).apply { kinds = listOf(ArtSlot.SCREENSHOT, ArtSlot.BOX_3D, ArtSlot.SQUARE) }
        val p = assertNotNull(opened(port).panel.value)
        assertEquals(listOf("Screenshot", "3D box", "Square"), p.tabs.map { it.title })
        assertEquals(listOf(listOf("s1"), listOf("b3"), listOf("q1")), p.tabs.map { t -> t.tiles.map { it.option.assetId } })   // the wheel's and the hero's kinds are off
        assertEquals(listOf(4f / 3f, 3f / 4f, 1f), p.tabs.map { it.aspect })
        assertEquals(
            listOf("Screenshot", "3D box", "2D box", "Wheel", "Mix", "Square"),
            listOf(ArtSlot.SCREENSHOT, ArtSlot.BOX_3D, ArtSlot.BOX_2D, ArtSlot.WHEEL, ArtSlot.MIX, ArtSlot.SQUARE).map(::artTabTitle),
        )
        assertEquals(MixCompositor.W.toFloat() / MixCompositor.H, ArtTab(ArtSlot.MIX, "Mix", null, emptyList()).aspect)
    }

    @Test fun an_enabled_tab_with_no_choices_shows() = runTest {
        val port = FakePort(listOf(opt(ArtSlot.SCREENSHOT, SourceId.SS, "s1"))).apply { kinds = listOf(ArtSlot.SCREENSHOT, ArtSlot.BOX_3D, ArtSlot.SQUARE) }
        val p = assertNotNull(opened(port).panel.value)
        assertEquals(ArtSlot.SQUARE, p.tabs.last().slot)
        assertTrue(p.tabs.last().tiles.isEmpty())
    }

    @Test fun in_use_comes_from_the_game_and_a_cleared_slot_has_none() = runTest {
        val entry = game.copy(game = game.game.copy(
            boxartRef = ContentRef("b3"), wheelRef = ContentRef("w"), screenshotRef = ContentRef("s"), heroRef = ContentRef("h"),
        ))
        val port = FakePort(mixed, currentKeys = mapOf(ArtSlot.WHEEL to ArtOptionStore.CLEARED))
        val p = assertNotNull(opened(port, entry).panel.value)
        assertEquals(listOf(ContentRef("s"), ContentRef("b3"), null, null, null, ContentRef("h")), p.tabs.map { it.inUse })
    }

    @Test fun l1_r1_switch_tabs_and_reset_focus() = runTest {
        val c = opened(FakePort(mixed))
        c.onButton(NxButton.RIGHT)
        assertEquals(1, c.panel.value!!.focus)
        c.onButton(NxButton.L1)   // already the first
        assertEquals(0, c.panel.value!!.tab)
        c.onButton(NxButton.R1)
        assertEquals(1, c.panel.value!!.tab)
        assertEquals(0, c.panel.value!!.focus)
        repeat(7) { c.onButton(NxButton.R1) }
        assertEquals(5, c.panel.value!!.tab)   // the last
        c.onButton(NxButton.L1)
        assertEquals(4, c.panel.value!!.tab)
        c.selectTab(2)   // a tap on a tab
        assertEquals(2, c.panel.value!!.tab)
        assertEquals(listOf("g1"), c.panel.value!!.tiles.map { it.option.assetId })
    }

    @Test fun a_uses_the_choice_with_no_layout_question() = runTest {
        val box = opt(ArtSlot.BOX_3D, SourceId.SS, "b3")
        val s = Settings().apply { carouselArt = CarouselArt.WHEEL; gameListArt = GameListArt.BOX2D }
        val port = FakePort(listOf(opt(ArtSlot.SCREENSHOT, SourceId.SS, "s1"), box))
        val c = ArtPanelController(this, port, s, onPicked = {})
        c.open(game, fetchFirst = false)
        advanceUntilIdle()
        c.onButton(NxButton.R1)
        assertNull(c.panel.value!!.currentKeys[ArtSlot.BOX_3D])
        c.onButton(NxButton.A)
        advanceUntilIdle()
        val p = c.panel.value!!
        assertEquals(listOf(box), port.picked)
        assertEquals(box.key, p.currentKeys[ArtSlot.BOX_3D])
        assertEquals(ContentRef("file:///cache/b3"), p.tabOf(ArtSlot.BOX_3D).inUse)   // the index not read here: its preview
        assertEquals(CarouselArt.WHEEL, s.carouselArt)   // Layouts untouched
        assertEquals(GameListArt.BOX2D, s.gameListArt)
        assertNull(p.gamePick); assertNull(p.confirmDelete)
    }

    @Test fun a_failed_pick_says_so() = runTest {
        val port = object : ArtOptionsPort by FakePort(listOf(opt(ArtSlot.SCREENSHOT, SourceId.SS, "s1"))) {
            override suspend fun pickOption(gamePath: String, option: ArtOption): Boolean = false
        }
        val c = opened(port)
        c.onButton(NxButton.A)
        advanceUntilIdle()
        assertEquals("Couldn't use that picture", c.panel.value!!.message)
        assertEquals(emptyMap(), c.panel.value!!.currentKeys)
    }

    @Test fun not_found_opens_on_the_game_list() = runTest {
        val port = FakePort(mixed).apply {
            sgdb = true; match = QuietMatch.NOT_FOUND; sources = listOf(SourceId.SGDB, SourceId.SS); choices = mapOf(SourceId.SGDB to this@ArtPanelTest.choices)
        }
        val p = assertNotNull(opened(port).panel.value)
        val pick = assertNotNull(p.gamePick)
        assertEquals(SourceId.SGDB, pick.source)
        assertEquals(listOf(SourceId.SGDB, SourceId.SS), pick.sources)
        assertEquals(choices, pick.choices)
        assertEquals(false, pick.loading)
        assertEquals(0, pick.focus)
        assertEquals("quietMatch", port.calls.first())
        assertEquals(6, p.tabs.size)   // the tabs load behind it
    }

    @Test fun offline_opens_on_the_tabs_with_a_message() = runTest {
        val port = FakePort(mixed).apply { sgdb = true; match = QuietMatch.OFFLINE; sources = listOf(SourceId.SGDB) }
        val c = ArtPanelController(this, port, Settings(), onPicked = {})
        c.open(game, fetchFirst = false)
        advanceUntilIdle()
        val p = assertNotNull(c.panel.value)
        assertNull(p.gamePick)
        assertEquals("No connection", p.message)
        assertEquals(listOf("quietMatch", "options searchAgain=false autoSearch=false"), port.calls)   // as stored: no fetch, no search
        assertEquals(3, p.tiles.size)
    }

    @Test fun fetch_art_fetches_without_a_quiet_match() = runTest {
        val port = FakePort(mixed).apply { sgdb = true; match = QuietMatch.NOT_FOUND; sources = listOf(SourceId.SGDB, SourceId.SS) }
        val c = ArtPanelController(this, port, Settings(), onPicked = {})
        c.open(game, fetchFirst = true)
        advanceUntilIdle()
        assertTrue("quietMatch" !in port.calls)
        assertEquals(listOf("fetch wide=true", "options searchAgain=false autoSearch=false"), port.calls)
        assertNull(c.panel.value!!.gamePick)
    }

    @Test fun a_game_pick_finishes_after_a_close() = runTest {
        val gate = CompletableDeferred<Unit>()
        val port = FakePort(mixed).apply { sources = listOf(SourceId.SGDB); choices = mapOf(SourceId.SGDB to this@ArtPanelTest.choices); pickGameGate = gate }
        val picked = mutableListOf<String>()
        val c = ArtPanelController(this, port, Settings(), onPicked = { picked += it })
        c.open(game, fetchFirst = false)
        advanceUntilIdle()
        c.onButton(NxButton.Y)
        advanceUntilIdle()
        c.onButton(NxButton.A)
        runCurrent()
        c.close()
        gate.complete(Unit)
        advanceUntilIdle()
        assertEquals(choices[0], port.pickedGame)
        assertEquals(listOf(game.game.path), picked)
        assertNull(c.panel.value)
    }

    @Test fun no_key_never_opens_the_game_list_first() = runTest {
        val port = FakePort(mixed).apply { match = QuietMatch.NOT_FOUND; sources = listOf(SourceId.SS) }
        val p = assertNotNull(opened(port).panel.value)
        assertNull(p.gamePick)
        assertTrue("quietMatch" !in port.calls)
        assertEquals(ArtPanelPhase.READY, p.phase)
    }

    @Test fun y_opens_the_game_list_and_a_picks() = runTest {
        val port = FakePort(mixed).apply { sgdb = true; match = QuietMatch.MATCHED; sources = listOf(SourceId.SGDB, SourceId.SS); currentId = "1"; choices = mapOf(SourceId.SGDB to this@ArtPanelTest.choices) }
        val picked = mutableListOf<String>()
        val c = ArtPanelController(this, port, Settings(), onPicked = { picked += it })
        c.open(game, fetchFirst = false)
        advanceUntilIdle()
        assertNull(c.panel.value!!.gamePick)
        c.onButton(NxButton.Y)
        advanceUntilIdle()
        val pick = assertNotNull(c.panel.value!!.gamePick)
        assertEquals(SourceId.SGDB, pick.source)
        assertEquals("1", pick.current)
        c.onButton(NxButton.DOWN)
        c.onButton(NxButton.A)
        advanceUntilIdle()
        val p = c.panel.value!!
        assertEquals(choices[1], port.pickedGame)
        assertNull(p.gamePick)
        assertEquals(ArtPanelPhase.READY, p.phase)
        assertEquals("options searchAgain=false autoSearch=false", port.calls.last())   // the tabs read again
        assertEquals(listOf(game.game.path), picked)
    }

    @Test fun the_game_list_switches_source_and_searches_a_name() = runTest {
        val asked = mutableListOf<String>()
        val port = FakePort(mixed).apply { sources = listOf(SourceId.SGDB, SourceId.SS); choices = mapOf(SourceId.SGDB to this@ArtPanelTest.choices) }
        val c = opened(port, onAskName = { asked += it })
        c.onButton(NxButton.Y)
        advanceUntilIdle()
        c.onButton(NxButton.R1)
        advanceUntilIdle()
        assertEquals(SourceId.SS, c.panel.value!!.gamePick!!.source)
        assertEquals("choices ${SourceId.SS}", port.calls.last())
        c.onButton(NxButton.R1)   // the last source
        assertEquals(SourceId.SS, c.panel.value!!.gamePick!!.source)
        c.onButton(NxButton.L1)
        advanceUntilIdle()
        c.onButton(NxButton.Y)
        assertEquals(listOf("Tetris"), asked)
        c.searchName("Tetris DX")
        advanceUntilIdle()
        assertEquals("choices ${SourceId.SGDB} Tetris DX", port.calls.last())
        c.onButton(NxButton.DOWN); c.onButton(NxButton.DOWN)   // the search row, after the choices
        assertEquals(2, c.panel.value!!.gamePick!!.focus)
        c.onButton(NxButton.A)
        assertEquals(listOf("Tetris", "Tetris DX"), asked)
    }

    @Test fun a_name_typed_on_screenscraper_asks_which_console_to_search_it_on() = runTest {
        val port = FakePort(mixed).apply { sources = listOf(SourceId.SS) }
        val c = opened(port)
        c.onButton(NxButton.Y)
        advanceUntilIdle()
        assertEquals(9, c.panel.value!!.gamePick!!.system)
        c.searchName("Tetris DX")
        val consoles = ScraperSystems.searchConsoles
        val g = c.panel.value!!.gamePick!!
        assertEquals(consoles.indexOfFirst { it.id == 9 }, g.consoles)   // on the game's own console
        assertEquals("choices ${SourceId.SS}", port.calls.last())   // not searched yet
        c.onButton(NxButton.B)   // back to the game list, nothing searched
        assertNull(c.panel.value!!.gamePick!!.consoles)
        assertEquals("choices ${SourceId.SS}", port.calls.last())
        c.searchName("Tetris DX")
        val ps4 = consoles.indexOfFirst { it.id == 60 }
        c.tap(ps4)
        advanceUntilIdle()
        assertEquals("choices ${SourceId.SS} Tetris DX on 60", port.calls.last())
        assertNull(c.panel.value!!.gamePick!!.consoles)
        assertEquals(60, c.panel.value!!.gamePick!!.system)
        c.searchName("Tetris")   // the list opens on the console searched last
        assertEquals(ps4, c.panel.value!!.gamePick!!.consoles)
        c.onButton(NxButton.UP)
        c.onButton(NxButton.A)
        advanceUntilIdle()
        assertEquals("choices ${SourceId.SS} Tetris on ${consoles[ps4 - 1].id}", port.calls.last())
    }

    @Test fun a_name_typed_on_steamgriddb_is_searched_at_once() = runTest {
        val port = FakePort(mixed).apply { sources = listOf(SourceId.SGDB, SourceId.SS) }
        val c = opened(port)
        c.onButton(NxButton.Y)
        advanceUntilIdle()
        c.searchName("Tetris DX")
        advanceUntilIdle()
        assertNull(c.panel.value!!.gamePick!!.consoles)
        assertEquals("choices ${SourceId.SGDB} Tetris DX", port.calls.last())
    }

    @Test fun y_does_nothing_without_sources() = runTest {
        val c = opened(FakePort(mixed))
        assertFalse(c.panel.value!!.canPickGame)   // no "Wrong game?" hint
        c.onButton(NxButton.Y)
        assertNull(c.panel.value!!.gamePick)
        assertTrue(opened(FakePort(mixed).apply { sources = listOf(SourceId.SS) }).panel.value!!.canPickGame)
    }

    @Test fun menu_confirms_then_deletes() = runTest {
        val entry = game.copy(game = game.game.copy(wheelRef = ContentRef("w")))
        val port = FakePort(mixed)
        val c = opened(port, entry)
        c.onButton(NxButton.MENU)   // no screenshot in use
        assertNull(c.panel.value!!.confirmDelete)
        repeat(3) { c.onButton(NxButton.R1) }
        assertEquals(ArtSlot.WHEEL, c.panel.value!!.current?.slot)
        c.onButton(NxButton.MENU)
        assertEquals(ArtSlot.WHEEL, c.panel.value!!.confirmDelete)
        c.onButton(NxButton.A)
        advanceUntilIdle()
        val p = c.panel.value!!
        assertEquals(ArtSlot.WHEEL, port.deleted)
        assertNull(p.confirmDelete)
        assertNull(p.tabOf(ArtSlot.WHEEL).inUse)
        assertEquals(ArtOptionStore.CLEARED, p.currentKeys[ArtSlot.WHEEL])
        assertNull(p.message)
        port.deleted = null
        c.onButton(NxButton.MENU)   // nothing in use now
        assertNull(c.panel.value!!.confirmDelete)
    }

    @Test fun a_failed_delete_keeps_the_art() = runTest {
        val entry = game.copy(game = game.game.copy(screenshotRef = ContentRef("s")))
        val port = FakePort(mixed).apply { deleteOk = false }
        val c = opened(port, entry)
        c.onButton(NxButton.MENU); c.onButton(NxButton.A)
        advanceUntilIdle()
        assertEquals(ContentRef("s"), c.panel.value!!.current?.inUse)
        assertEquals("Couldn't delete that picture", c.panel.value!!.message)
    }

    @Test fun b_closes_the_sheet_before_the_panel() = runTest {
        val entry = game.copy(game = game.game.copy(screenshotRef = ContentRef("s")))
        val port = FakePort(mixed).apply { sources = listOf(SourceId.SS) }
        val c = opened(port, entry)
        c.onButton(NxButton.Y)
        advanceUntilIdle()
        assertNotNull(c.panel.value!!.gamePick)
        c.onButton(NxButton.B)
        assertNull(c.panel.value!!.gamePick)
        c.onButton(NxButton.MENU)
        assertNotNull(c.panel.value!!.confirmDelete)
        c.onButton(NxButton.B)
        assertNull(c.panel.value!!.confirmDelete)
        assertNull(port.deleted)
        assertNotNull(c.panel.value)
        c.onButton(NxButton.B)
        assertNull(c.panel.value)
    }

    @Test fun aPickFinishingOverAnotherListMarksNothing() = runTest {
        val shot = opt(ArtSlot.SCREENSHOT, SourceId.SS, "s1")
        val port = FakePort(listOf(shot)).apply { pickGate = CompletableDeferred() }
        val c = opened(port)
        c.onButton(NxButton.A)   // the pick waits
        runCurrent()
        c.onButton(NxButton.X)   // Search again
        runCurrent()
        port.pickGate!!.complete(Unit)
        advanceUntilIdle()
        assertEquals(emptyMap(), c.panel.value!!.currentKeys)
        // A close and reopen too.
        port.pickGate = CompletableDeferred(); port.currentKey = null
        c.onButton(NxButton.A)
        runCurrent()
        c.close(); port.currentKey = null; c.open(game, fetchFirst = false)
        advanceUntilIdle()
        port.pickGate!!.complete(Unit)
        advanceUntilIdle()
        assertEquals(emptyMap(), c.panel.value!!.currentKeys)
    }

    @Test fun currentMarkPerTab() = runTest {
        val s1 = opt(ArtSlot.SCREENSHOT, SourceId.SS, "s1"); val s2 = opt(ArtSlot.SCREENSHOT, SourceId.LIBRETRO, "s2")
        val b1 = opt(ArtSlot.BOX_2D, SourceId.LIBRETRO, "b1"); val g1 = opt(ArtSlot.GRID, SourceId.SGDB, "g1")
        val port = FakePort(listOf(s1, s2, b1, g1), currentKeys = mapOf(ArtSlot.SCREENSHOT to s2.key, ArtSlot.BOX_2D to g1.key))
        val c = opened(port)
        val p = assertNotNull(c.panel.value)
        assertEquals(listOf(false, true), p.tiles.map { p.isCurrent(it) })
        assertEquals(1, p.focus)   // the one in use
        c.selectTab(2)
        c.tap(0)   // the 2D box b1: its tab's mark moves, the screenshot's stays
        advanceUntilIdle()
        val q = c.panel.value!!
        assertEquals(listOf(true, false), q.tiles.map { q.isCurrent(it) })
        assertEquals(listOf(false, true), q.tabs[0].tiles.map { q.isCurrent(it) })
    }

    @Test fun moveInATab() {
        fun tab(n: Int) = ArtTab(ArtSlot.BOX_2D, "2D box", null, List(n) { ArtTile(opt(ArtSlot.BOX_2D, SourceId.SS, "b$it"), "", null, false) })
        val t = tab(7)   // rows of 3: 0 1 2 / 3 4 5 / 6
        assertEquals(3, artTabMove(t, 3, 0, NxButton.DOWN))
        assertEquals(6, artTabMove(t, 3, 4, NxButton.DOWN))   // no tile below column 1: the row's last
        assertEquals(6, artTabMove(t, 3, 6, NxButton.DOWN))
        assertEquals(3, artTabMove(t, 3, 6, NxButton.UP))
        assertEquals(1, artTabMove(t, 3, 1, NxButton.UP))
        assertEquals(2, artTabMove(t, 3, 2, NxButton.RIGHT))
        assertEquals(1, artTabMove(t, 3, 0, NxButton.RIGHT))
        assertEquals(6, artTabMove(t, 3, 6, NxButton.RIGHT))
        assertEquals(3, artTabMove(t, 3, 3, NxButton.LEFT))
        assertEquals(0, artTabMove(t, 3, 1, NxButton.LEFT))
        assertEquals(0, artTabMove(tab(0), 3, 0, NxButton.DOWN))
    }

    @Test fun tiles_show_as_sources_answer_while_the_fetch_runs() = runTest {
        val port = FakePort(mixed).apply { fetchGate = CompletableDeferred(); early = listOf(mixed.take(1), mixed.take(3)) }
        val c = ArtPanelController(this, port, Settings(), onPicked = {})
        c.open(game, fetchFirst = true)
        runCurrent()
        val p = assertNotNull(c.panel.value)
        assertEquals(ArtPanelPhase.READY, p.phase)   // usable while the fetch runs
        assertEquals(listOf("s1", "s2"), p.tiles.map { it.option.assetId })
        assertEquals(listOf("g1"), p.tabOf(ArtSlot.BOX_2D).tiles.map { it.option.assetId })
        assertEquals(ArtPanelController.STILL_LOOKING, p.message)
        assertTrue(p.tabs.flatMap { it.tiles }.all { it.image != null })   // their previews loaded at once
        assertEquals(listOf("fetch wide=true"), port.calls)
        port.fetchGate!!.complete(Unit)
        advanceUntilIdle()
        val q = assertNotNull(c.panel.value)
        assertEquals(ArtPanelPhase.READY, q.phase)
        assertEquals(listOf("s1", "s2", "s3"), q.tiles.map { it.option.assetId })
        assertEquals(listOf("h1"), q.tabOf(ArtSlot.HERO).tiles.map { it.option.assetId })
        assertNull(q.message)
        assertTrue(q.tabs.flatMap { it.tiles }.all { it.image != null })
        assertEquals(mixed.map { it.key }.sorted(), port.images.sorted())   // each preview loaded once
    }

    @Test fun no_tiles_yet_keeps_looking_for_pictures() = runTest {
        val port = FakePort(mixed).apply { searchGate = CompletableDeferred() }
        val c = ArtPanelController(this, port, Settings(), onPicked = {})
        c.open(game, fetchFirst = false)
        runCurrent()
        assertEquals(ArtPanelPhase.LOADING, c.panel.value!!.phase)
        port.searchGate!!.complete(Unit)
        advanceUntilIdle()
        assertEquals(ArtPanelPhase.READY, c.panel.value!!.phase)
        assertEquals(5, c.panel.value!!.tabs.sumOf { it.tiles.size })
    }

    @Test fun search_again_shows_tiles_as_they_come() = runTest {
        val port = FakePort(mixed)
        val c = opened(port)
        port.early = listOf(mixed.take(2)); port.searchGate = CompletableDeferred()
        c.onButton(NxButton.X)
        runCurrent()
        val p = assertNotNull(c.panel.value)
        assertEquals(ArtPanelPhase.READY, p.phase)
        assertEquals(listOf("s1"), p.tiles.map { it.option.assetId })
        assertEquals(listOf("g1"), p.tabOf(ArtSlot.BOX_2D).tiles.map { it.option.assetId })
        assertEquals(ArtPanelController.STILL_LOOKING, p.message)
        port.searchGate!!.complete(Unit)
        advanceUntilIdle()
        assertEquals(5, c.panel.value!!.tabs.sumOf { it.tiles.size })
        assertNull(c.panel.value!!.message)
    }

    @Test fun an_early_pick_keeps_its_mark_after_the_fetch() = runTest {
        val port = FakePort(mixed).apply { fetchGate = CompletableDeferred(); early = listOf(mixed.take(3)) }
        val picked = mutableListOf<String>()
        val c = ArtPanelController(this, port, Settings(), onPicked = { picked += it })
        c.open(game, fetchFirst = true)
        runCurrent()
        c.tap(1)   // libretro's screenshot, while the fetch still runs
        runCurrent()
        assertEquals(listOf(mixed[2]), port.picked)
        assertEquals(listOf(game.game.path), picked)
        assertEquals(mapOf(ArtSlot.SCREENSHOT to mixed[2].key), c.panel.value!!.currentKeys)
        assertEquals(ArtPanelController.STILL_LOOKING, c.panel.value!!.message)   // still looking
        port.fetchGate!!.complete(Unit)
        advanceUntilIdle()
        val p = assertNotNull(c.panel.value)
        assertEquals(mapOf(ArtSlot.SCREENSHOT to mixed[2].key), p.currentKeys)
        assertEquals(mixed[2].key, p.tiles[p.focus].option.key)   // the focus stays on it
        assertNull(p.message)
    }

    @Test fun an_early_pick_keeps_its_mark_over_a_list_read_before_it() = runTest {
        // The final list's marks were read before the pick was stored: the pick still shows.
        val port = FakePort(mixed, currentKeys = emptyMap()).apply { fetchGate = CompletableDeferred(); early = listOf(mixed.take(3)) }
        val c = ArtPanelController(this, port, Settings(), onPicked = {})
        c.open(game, fetchFirst = true)
        runCurrent()
        c.tap(0)
        runCurrent()
        port.fetchGate!!.complete(Unit)
        advanceUntilIdle()
        assertEquals(mapOf(ArtSlot.SCREENSHOT to mixed[0].key), c.panel.value!!.currentKeys)
    }

    @Test fun a_dead_link_found_early_is_not_added_back() = runTest {
        val gone = ArtOption(ArtSlot.SCREENSHOT, "https://m/gone", SourceId.LIBRETRO, assetId = "s9")
        val port = FakePort(mixed + gone).apply { fetchGate = CompletableDeferred(); early = listOf(listOf(mixed[0], gone)) }
        val c = ArtPanelController(this, port, Settings(), onPicked = {})
        c.open(game, fetchFirst = true)
        runCurrent()
        assertEquals(listOf("s1"), c.panel.value!!.tiles.map { it.option.assetId })
        port.fetchGate!!.complete(Unit)
        advanceUntilIdle()
        assertTrue(c.panel.value!!.tiles.none { it.option.key == gone.key })
        assertEquals(1, port.images.count { it == gone.key })
    }

    @Test fun anyArtCountsTheWheelAndTheBox() {
        val g = game.game
        assertEquals(false, hasAnyArt(g))
        assertTrue(hasAnyArt(g.copy(wheelRef = ContentRef("w"))))
        assertTrue(hasAnyArt(g.copy(box2dRef = ContentRef("b"))))
        assertTrue(hasAnyArt(g.copy(screenshotRef = ContentRef("s"))))
        assertTrue(hasAnyArt(g.copy(boxartRef = ContentRef("b"))))
        assertTrue(hasAnyArt(g.copy(squareRef = ContentRef("q"))))
        assertTrue(hasAnyArt(g.copy(mixRef = ContentRef("m"))))
    }

    @Test fun b_closes() = runTest {
        val port = FakePort(mixed).apply { fetchGate = CompletableDeferred() }
        val c = ArtPanelController(this, port, Settings(), onPicked = {})
        c.open(game, fetchFirst = true)
        runCurrent()
        c.onButton(NxButton.B)   // while fetching too
        assertNull(c.panel.value)
        port.fetchGate!!.complete(Unit)
        advanceUntilIdle()
        assertNull(c.panel.value)   // the cancelled load does not bring it back
        c.open(game, fetchFirst = false)
        advanceUntilIdle()
        c.onButton(NxButton.B)
        assertNull(c.panel.value)
    }
}
