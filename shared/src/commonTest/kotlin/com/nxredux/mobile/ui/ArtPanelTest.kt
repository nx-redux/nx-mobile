package com.nxredux.mobile.ui

import com.nxredux.mobile.library.GameEntry
import com.nxredux.mobile.library.Names
import com.nxredux.mobile.library.SystemFolder
import com.nxredux.mobile.library.path
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.runner.CoreRegistry
import com.nxredux.mobile.scraper.ArtOption
import com.nxredux.mobile.scraper.ArtOptionsPort
import com.nxredux.mobile.scraper.ArtOptionsResult
import com.nxredux.mobile.scraper.ArtPlatforms
import com.nxredux.mobile.scraper.ArtSearch
import com.nxredux.mobile.scraper.ArtSlot
import com.nxredux.mobile.scraper.fileSlot
import com.nxredux.mobile.scraper.FetchResult
import com.nxredux.mobile.scraper.ItemStatus
import com.nxredux.mobile.scraper.OptionImage
import com.nxredux.mobile.scraper.SourceId
import com.nxredux.mobile.settings.AppSettings
import com.nxredux.mobile.settings.BackdropArt
import com.nxredux.mobile.settings.FakeAppSettings
import com.nxredux.mobile.settings.GameListArt
import com.nxredux.mobile.storage.GamePath
import com.nxredux.mobile.ui.nx.NxButton
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
    private class Settings : FakeAppSettings(ContentRef("Home"), padSkin = false) {
        override var onboardingDone: Boolean? = true
        override var onboardingStep: String? = null
        override var artBox2d = false
        override var artWheel = false
        override var artMix = false
    }

    /**
     * Records every call; [options] is what artOptions answers, [fetchGate] holds fetchGame until completed. [early]: the
     * lists a searching call reports as the sources answer (fetchGame, or artOptions when it searches), before its gate
     * ([fetchGate], [searchGate] for artOptions).
     */
    private class FakePort(var options: List<ArtOption>, var currentKey: String? = null, var currentKeys: Map<ArtSlot, String>? = null) : ArtOptionsPort {
        val calls = mutableListOf<String>()
        /** Each artOptions call's replaceExisting, in order. */
        val replaces = mutableListOf<Boolean>()
        var fetchGate: CompletableDeferred<Unit>? = null
        var searchGate: CompletableDeferred<Unit>? = null
        var pickGate: CompletableDeferred<Unit>? = null
        var early: List<List<ArtOption>> = emptyList()
        val picked = mutableListOf<ArtOption>()
        /** The keys optionImage was asked for, in order. */
        val images = mutableListOf<String>()
        override suspend fun fetchGame(gamePath: String, replaceExisting: Boolean, wide: Boolean, found: suspend (List<ArtOption>) -> Unit): FetchResult {
            calls += "fetch wide=$wide"
            early.forEach { found(it) }
            fetchGate?.await()
            return FetchResult(ItemStatus.DONE)
        }
        override suspend fun artOptions(gamePath: String, replaceExisting: Boolean, searchAgain: Boolean, autoSearch: Boolean, found: suspend (List<ArtOption>) -> Unit): ArtOptionsResult {
            calls += "options searchAgain=$searchAgain" + (if (autoSearch) "" else " autoSearch=false")
            replaces += replaceExisting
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
    }

    private val game: Listed = run {
        val s = SystemFolder("GB", "GB", CoreRegistry.forTag("GB"), emptyList())
        val file = "Tetris.gb"
        Listed(s, GameEntry(ContentRef("Home/Roms/GB/$file"), file, Names.stripExtension(file), folder = ContentRef("Home/Roms/GB"), sourceId = GamePath.HOME, relativeDir = "Roms/GB"))
    }

    /** A panel on [port], opened on [game] without a fetch first, and settled. */
    private fun TestScope.opened(port: ArtOptionsPort, settings: Settings = Settings()): ArtPanelController =
        ArtPanelController(this, port, settings, onPicked = {}).also { it.open(game, fetchFirst = false); advanceUntilIdle() }

    private fun opt(slot: ArtSlot, source: String, id: String, note: String? = null) =
        ArtOption(slot, "https://m/$id", source, gameId = "g", assetId = id, note = note)

    private val mixed = listOf(
        opt(ArtSlot.SCREENSHOT, SourceId.SS, "s1", note = "us"),
        opt(ArtSlot.GRID, SourceId.SGDB, "g1"),
        opt(ArtSlot.SCREENSHOT, SourceId.TGDB, "s2"),
        opt(ArtSlot.SCREENSHOT, SourceId.LIBRETRO, "s3"),
        opt(ArtSlot.HERO, SourceId.SGDB, "h1"),
    )

    // AppSettings' default getter: a fake that does not override showGamesTab reads true, and a set is dropped.
    @Test fun theGamesTabShowsByDefault() {
        val settings = Settings()
        assertTrue(settings.showGamesTab)
        settings.showGamesTab = false
        assertTrue(settings.showGamesTab)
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
        assertEquals(listOf("s1", "s2", "s3", "h1", "g1"), p.tiles.map { it.option.assetId })   // the screenshots (a hero is one), then the 2D boxes
        assertEquals(listOf("ScreenScraper · us", "TheGamesDB", "libretro", "SteamGridDB · Hero", "SteamGridDB · Grid"), p.tiles.map { it.label })
        assertEquals(listOf("Screenshot", "2D box"), p.sections.map { it.title })
        assertEquals(ContentRef("file:///cache/s1"), p.tiles[0].image)   // the previews loaded
        assertNull(p.message)
    }

    @Test fun change_art_lists_without_a_fetch_and_marks_a_failed_preview() = runTest {
        val port = FakePort(listOf(opt(ArtSlot.SCREENSHOT, SourceId.SS, "s1"), ArtOption(ArtSlot.SCREENSHOT, "https://m/bad", SourceId.TGDB, assetId = "s2")), currentKey = ArtOption(ArtSlot.SCREENSHOT, "https://m/bad", SourceId.TGDB, assetId = "s2").key)
        val c = ArtPanelController(this, port, Settings(), onPicked = {})
        c.open(game, fetchFirst = false)
        assertEquals(ArtPanelPhase.LOADING, c.panel.value!!.phase)
        advanceUntilIdle()
        val p = assertNotNull(c.panel.value)
        assertEquals(listOf("options searchAgain=false"), port.calls)
        assertEquals(listOf(false, true), p.tiles.map { it.failed })
        assertEquals(1, p.focus)   // on the picture in use
    }

    @Test fun a_dead_link_leaves_the_panel_an_offline_one_stays_failed() = runTest {
        val bad = ArtOption(ArtSlot.SCREENSHOT, "https://m/bad", SourceId.TGDB, assetId = "s2")
        val gone = ArtOption(ArtSlot.SCREENSHOT, "https://m/gone", SourceId.LIBRETRO, assetId = "s3")
        val port = FakePort(listOf(opt(ArtSlot.SCREENSHOT, SourceId.SS, "s1"), gone, bad))
        val c = opened(port)
        val p = assertNotNull(c.panel.value)
        assertEquals(listOf("s1", "s2"), p.tiles.map { it.option.assetId })
        assertEquals(listOf(false, true), p.tiles.map { it.failed })   // "Couldn't load" for the offline one
        c.onButton(NxButton.RIGHT)
        assertEquals(1, c.panel.value!!.focus)
        c.onButton(NxButton.DOWN)
        assertTrue(c.panel.value!!.onSearchAgain)
    }

    @Test fun a_picks_focused_tile_and_marks_it() = runTest {
        val port = FakePort(mixed)
        val picked = mutableListOf<String>()
        val c = ArtPanelController(this, port, Settings(), onPicked = { picked += it })
        c.open(game, fetchFirst = false)
        advanceUntilIdle()
        c.onButton(NxButton.RIGHT); c.onButton(NxButton.LEFT); c.onButton(NxButton.DOWN)   // tile 2: the second row's left
        assertEquals(2, c.panel.value!!.focus)
        c.onButton(NxButton.A)
        advanceUntilIdle()
        val tile2 = c.panel.value!!.tiles[2].option
        assertEquals(listOf(tile2), port.picked)
        assertEquals(mapOf(ArtSlot.SCREENSHOT to tile2.key), c.panel.value!!.currentKeys)
        assertNull(c.panel.value!!.question)   // a screenshot asks nothing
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
        repeat(4) { c.onButton(NxButton.DOWN) }   // the screenshots' rows, the 2D box, then Search again (it stays)
        assertEquals(mixed.size, c.panel.value!!.focus)
        port.options = mixed.take(1)
        c.onButton(NxButton.A)
        assertEquals(ArtPanelPhase.LOADING, c.panel.value!!.phase)
        advanceUntilIdle()
        assertEquals(listOf("options searchAgain=false", "options searchAgain=true"), port.calls)
        assertEquals(1, c.panel.value!!.tiles.size)
        assertEquals("Only one picture found", c.panel.value!!.message)
        c.tap(1)   // a tap on Search again
        advanceUntilIdle()
        assertEquals("options searchAgain=true", port.calls.last())
        assertEquals(3, port.calls.size)
    }

    @Test fun a_grid_and_hero_with_one_asset_id_are_two_tiles() = runTest {
        val port = FakePort(listOf(opt(ArtSlot.GRID, SourceId.SGDB, "77"), opt(ArtSlot.HERO, SourceId.SGDB, "77")))
        val c = opened(port)
        val p = assertNotNull(c.panel.value)
        assertEquals(listOf("SteamGridDB · Hero", "SteamGridDB · Grid"), p.tiles.map { it.label })
        assertEquals(2, p.tiles.map { it.option.key }.toSet().size)
    }

    @Test fun empty_says_none_found() = runTest {
        val c = ArtPanelController(this, FakePort(emptyList()), Settings(), onPicked = {})
        c.open(game, fetchFirst = true)
        advanceUntilIdle()
        val p = assertNotNull(c.panel.value)
        assertEquals(ArtPanelPhase.READY, p.phase)
        assertEquals("No pictures found", p.message)
        assertEquals(0, p.focus)
        assertTrue(p.tiles.isEmpty())
    }

    @Test fun sectionsInOrder() {
        val given = listOf(
            opt(ArtSlot.WHEEL, SourceId.SS, "w1"), opt(ArtSlot.BOX_3D, SourceId.SS, "b3"), opt(ArtSlot.GRID, SourceId.SGDB, "g1"),
            opt(ArtSlot.HERO, SourceId.SGDB, "h1"), opt(ArtSlot.BOX_2D, SourceId.TGDB, "b2"), opt(ArtSlot.SCREENSHOT, SourceId.SS, "s1"),
            opt(ArtSlot.MIX, SourceId.SS, "m1"),
        )
        val sections = artSections(given.map { ArtTile(it, artTileLabel(it), null, false) })
        assertEquals(listOf(ArtSlot.SCREENSHOT, ArtSlot.BOX_2D, ArtSlot.BOX_3D, ArtSlot.WHEEL, ArtSlot.MIX), sections.map { it.slot })
        assertEquals(listOf("Screenshot", "2D box", "3D box", "Wheel", "Mix"), sections.map { it.title })
        assertEquals(listOf(2, 3, 3, 2, 2), sections.map { it.columns })
        assertEquals(listOf("h1", "s1"), sections[0].tiles.map { it.option.assetId })   // a hero is a screenshot
        assertEquals(listOf("g1", "b2"), sections[1].tiles.map { it.option.assetId })   // a grid is a 2D box
        assertEquals(listOf(4f / 3f, 3f / 4f, 3f / 4f, 2f, 4f / 3f), sections.map { it.aspect })
        assertEquals(listOf(ArtSlot.WHEEL), artSections(given.take(1).map { ArtTile(it, "", null, false) }).map { it.slot })   // empty ones left out
    }

    @Test fun moveAcrossSections() {
        fun tiles(n: Int, slot: ArtSlot) = List(n) { ArtTile(opt(slot, SourceId.SS, "$slot$it"), "", null, false) }
        val sections = listOf(
            ArtSection(ArtSlot.SCREENSHOT, "Screenshot", 2, tiles(3, ArtSlot.SCREENSHOT)),
            ArtSection(ArtSlot.BOX_2D, "2D box", 3, tiles(4, ArtSlot.BOX_2D)),
        )
        assertEquals(3, artPanelMove(sections, 2, NxButton.DOWN))
        assertEquals(6, artPanelMove(sections, 4, NxButton.DOWN))   // no tile below column 1: the row's last
        assertEquals(7, artPanelMove(sections, 6, NxButton.DOWN))   // Search again
        assertEquals(7, artPanelMove(sections, 7, NxButton.DOWN))
        assertEquals(2, artPanelMove(sections, 3, NxButton.UP))
        assertEquals(6, artPanelMove(sections, 7, NxButton.UP))
        assertEquals(2, artPanelMove(sections, 2, NxButton.RIGHT))
        assertEquals(1, artPanelMove(sections, 0, NxButton.RIGHT))
        assertEquals(0, artPanelMove(sections, 1, NxButton.LEFT))
        assertEquals(3, artPanelMove(sections, 3, NxButton.LEFT))
        assertEquals(0, artPanelMove(sections, 0, NxButton.UP))
        assertEquals(2, artPanelMove(sections, 5, NxButton.UP))     // the section above's last row: its nearest tile
        assertEquals(2, artPanelMove(sections, 1, NxButton.DOWN))   // no tile below column 1: the row's last
        // The nearest column across shapes: a 2-column row's right tile lands on a 3-column row's right one.
        val wide = listOf(sections[0].copy(tiles = sections[0].tiles.take(2)), sections[1])
        assertEquals(4, artPanelMove(wide, 1, NxButton.DOWN))
        assertEquals(2, artPanelMove(wide, 0, NxButton.DOWN))
        assertEquals(1, artPanelMove(wide, 4, NxButton.UP))
        assertEquals(0, artPanelMove(emptyList(), 0, NxButton.UP))
    }

    @Test fun questionRules() {
        assertEquals(LayoutQuestion(BackdropArt.BOX2D, GameListArt.BOX2D, alsoListArt = false, yesFocused = true), layoutQuestionFor(ArtSlot.BOX_2D, BackdropArt.BOX3D, GameListArt.SCREENSHOT))
        assertEquals(LayoutQuestion(BackdropArt.BOX2D, GameListArt.BOX2D, alsoListArt = true, yesFocused = true), layoutQuestionFor(ArtSlot.BOX_2D, BackdropArt.BOX2D, GameListArt.BOX3D))
        assertNull(layoutQuestionFor(ArtSlot.BOX_2D, BackdropArt.BOX2D, GameListArt.MIX))
        assertNull(layoutQuestionFor(ArtSlot.SCREENSHOT, BackdropArt.BOX3D, GameListArt.BOX2D))
        assertNull(layoutQuestionFor(ArtSlot.WHEEL, BackdropArt.WHEEL, GameListArt.WHEEL))
        assertEquals(LayoutQuestion(BackdropArt.WHEEL, GameListArt.WHEEL, alsoListArt = true, yesFocused = true), layoutQuestionFor(ArtSlot.WHEEL, BackdropArt.BOX3D, GameListArt.BOX2D))
        // A mix pick asks about List art alone.
        assertEquals(LayoutQuestion(null, GameListArt.MIX, true, true), layoutQuestionFor(ArtSlot.MIX, BackdropArt.BOX3D, GameListArt.SCREENSHOT))
        assertNull(layoutQuestionFor(ArtSlot.MIX, BackdropArt.WHEEL, GameListArt.MIX))
        assertEquals(
            "Layouts → List art is set to Screenshot. Switch it to Mix?",
            layoutQuestionText(LayoutQuestion(null, GameListArt.MIX, true, true), BackdropArt.BOX3D, GameListArt.SCREENSHOT),
        )
        assertEquals(
            "Layouts → Backdrop art is set to 3D box art. Switch it to 2D box art?",
            layoutQuestionText(LayoutQuestion(BackdropArt.BOX2D, GameListArt.BOX2D, false, true), BackdropArt.BOX3D, GameListArt.SCREENSHOT),
        )
        assertEquals(
            "Layouts → Backdrop art is set to Wheel. Switch it to 3D box art? List art too.",
            layoutQuestionText(LayoutQuestion(BackdropArt.BOX3D, GameListArt.BOX3D, true, true), BackdropArt.WHEEL, GameListArt.BOX2D),
        )
        // Backdrop art already matches: only List art is asked about.
        assertEquals(
            "Layouts → List art is set to 3D box art. Switch it to 2D box art?",
            layoutQuestionText(LayoutQuestion(BackdropArt.BOX2D, GameListArt.BOX2D, true, true), BackdropArt.BOX2D, GameListArt.BOX3D),
        )
    }

    @Test fun switchingAMixQuestionLeavesBackdropArt() = runTest {
        val mix = opt(ArtSlot.MIX, SourceId.SS, "m1")
        val s = Settings().apply { backdropArt = BackdropArt.WHEEL; gameListArt = GameListArt.SCREENSHOT }
        val c = opened(FakePort(listOf(mix)), s)
        c.tap(0)
        advanceUntilIdle()
        assertEquals(LayoutQuestion(null, GameListArt.MIX, true, true), c.panel.value!!.question)
        c.answer(true)
        assertEquals(BackdropArt.WHEEL, s.backdropArt)
        assertEquals(GameListArt.MIX, s.gameListArt)
    }

    @Test fun switchWritesSettings() = runTest {
        val box = opt(ArtSlot.BOX_3D, SourceId.SS, "b3")
        val s = Settings().apply { backdropArt = BackdropArt.WHEEL; gameListArt = GameListArt.BOX2D }
        val port = FakePort(listOf(opt(ArtSlot.SCREENSHOT, SourceId.SS, "s1"), box))
        val c = opened(port, s)
        // Keep: nothing changes, B too.
        c.tap(1)
        advanceUntilIdle()
        assertEquals(LayoutQuestion(BackdropArt.BOX3D, GameListArt.BOX3D, alsoListArt = true, yesFocused = true), c.panel.value!!.question)
        c.onButton(NxButton.UP); c.onButton(NxButton.DOWN)   // the question has the pad alone
        assertEquals(1, c.panel.value!!.focus)
        c.onButton(NxButton.RIGHT)
        assertEquals(false, c.panel.value!!.question!!.yesFocused)
        c.onButton(NxButton.A)   // Keep
        assertNull(c.panel.value!!.question)
        assertEquals(BackdropArt.WHEEL, s.backdropArt)
        assertEquals(GameListArt.BOX2D, s.gameListArt)
        c.onButton(NxButton.A)   // picks again: asks again
        advanceUntilIdle()
        assertNotNull(c.panel.value!!.question)
        c.onButton(NxButton.B)   // B is Keep; the panel stays open
        assertNull(c.panel.value!!.question)
        assertNotNull(c.panel.value)
        assertEquals(BackdropArt.WHEEL, s.backdropArt)
        // Switch.
        c.onButton(NxButton.A)
        advanceUntilIdle()
        c.onButton(NxButton.RIGHT); c.onButton(NxButton.LEFT)
        c.onButton(NxButton.A)
        assertNull(c.panel.value!!.question)
        assertEquals(BackdropArt.BOX3D, s.backdropArt)
        assertEquals(GameListArt.BOX3D, s.gameListArt)
        c.onButton(NxButton.A)   // now matching: no question
        advanceUntilIdle()
        assertNull(c.panel.value!!.question)
    }

    @Test fun answerByTap() = runTest {
        val s = Settings()
        val port = FakePort(listOf(opt(ArtSlot.WHEEL, SourceId.SS, "w1")))
        val c = opened(port, s)
        c.tap(0)
        advanceUntilIdle()
        assertNotNull(c.panel.value!!.question)
        c.tap(1)   // a tile tap while asked does nothing
        assertEquals(0, c.panel.value!!.focus)
        c.answer(switch = true)
        assertEquals(BackdropArt.WHEEL, s.backdropArt)
        assertEquals(GameListArt.SCREENSHOT, s.gameListArt)   // not a boxed kind: left alone
    }

    @Test fun noQuestionWhenThePickFails() = runTest {
        val port = object : ArtOptionsPort by FakePort(listOf(opt(ArtSlot.BOX_2D, SourceId.SS, "b2"))) {
            override suspend fun pickOption(gamePath: String, option: ArtOption): Boolean = false
        }
        val c = opened(port)
        c.onButton(NxButton.A)
        advanceUntilIdle()
        assertNull(c.panel.value!!.question)
        assertEquals("Couldn't use that picture", c.panel.value!!.message)
    }

    @Test fun aPickFinishingOverAnotherListMarksNothing() = runTest {
        val box = opt(ArtSlot.BOX_2D, SourceId.SS, "b2")
        val port = FakePort(listOf(box)).apply { pickGate = CompletableDeferred() }
        val c = opened(port)
        c.onButton(NxButton.A)   // the pick waits
        runCurrent()
        c.onButton(NxButton.DOWN); c.onButton(NxButton.A)   // Search again
        runCurrent()
        port.pickGate!!.complete(Unit)
        advanceUntilIdle()
        assertNull(c.panel.value!!.question)
        assertEquals(emptyMap(), c.panel.value!!.currentKeys)
        // A close and reopen too.
        port.pickGate = CompletableDeferred(); port.currentKey = null
        c.onButton(NxButton.UP); c.onButton(NxButton.A)
        runCurrent()
        c.close(); port.currentKey = null; c.open(game, fetchFirst = false)
        advanceUntilIdle()
        port.pickGate!!.complete(Unit)
        advanceUntilIdle()
        assertNull(c.panel.value!!.question)
        assertEquals(emptyMap(), c.panel.value!!.currentKeys)
    }

    @Test fun currentMarkPerSection() = runTest {
        val s1 = opt(ArtSlot.SCREENSHOT, SourceId.SS, "s1"); val s2 = opt(ArtSlot.SCREENSHOT, SourceId.TGDB, "s2")
        val b1 = opt(ArtSlot.BOX_2D, SourceId.TGDB, "b1"); val g1 = opt(ArtSlot.GRID, SourceId.SGDB, "g1")
        val port = FakePort(listOf(s1, s2, b1, g1), currentKeys = mapOf(ArtSlot.SCREENSHOT to s2.key, ArtSlot.BOX_2D to g1.key))
        val c = opened(port)
        val p = assertNotNull(c.panel.value)
        assertEquals(listOf(false, true, false, true), p.tiles.map { p.isCurrent(it) })
        assertEquals(1, p.focus)   // the first one in use
        c.tap(2)   // the 2D box b1: its section's mark moves, the screenshot's stays
        advanceUntilIdle()
        val q = c.panel.value!!
        assertEquals(listOf(false, true, true, false), q.tiles.map { q.isCurrent(it) })
    }

    @Test fun tiles_show_as_sources_answer_while_the_fetch_runs() = runTest {
        val port = FakePort(mixed).apply { fetchGate = CompletableDeferred(); early = listOf(mixed.take(1), mixed.take(3)) }
        val c = ArtPanelController(this, port, Settings(), onPicked = {})
        c.open(game, fetchFirst = true)
        runCurrent()
        val p = assertNotNull(c.panel.value)
        assertEquals(ArtPanelPhase.READY, p.phase)   // usable while the fetch runs
        assertEquals(listOf("s1", "s2", "g1"), p.tiles.map { it.option.assetId })
        assertEquals(listOf("Screenshot", "2D box"), p.sections.map { it.title })
        assertEquals(ArtPanelController.STILL_LOOKING, p.message)
        assertTrue(p.tiles.all { it.image != null })   // their previews loaded at once
        assertEquals(listOf("fetch wide=true"), port.calls)
        port.fetchGate!!.complete(Unit)
        advanceUntilIdle()
        val q = assertNotNull(c.panel.value)
        assertEquals(ArtPanelPhase.READY, q.phase)
        assertEquals(listOf("s1", "s2", "s3", "h1", "g1"), q.tiles.map { it.option.assetId })
        assertNull(q.message)
        assertTrue(q.tiles.all { it.image != null })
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
        assertEquals(5, c.panel.value!!.tiles.size)
    }

    @Test fun search_again_shows_tiles_as_they_come() = runTest {
        val port = FakePort(mixed)
        val c = opened(port)
        port.early = listOf(mixed.take(2)); port.searchGate = CompletableDeferred()
        c.tap(mixed.size)   // Search again
        runCurrent()
        val p = assertNotNull(c.panel.value)
        assertEquals(ArtPanelPhase.READY, p.phase)
        assertEquals(listOf("s1", "g1"), p.tiles.map { it.option.assetId })
        assertEquals(ArtPanelController.STILL_LOOKING, p.message)
        port.searchGate!!.complete(Unit)
        advanceUntilIdle()
        assertEquals(5, c.panel.value!!.tiles.size)
        assertNull(c.panel.value!!.message)
    }

    @Test fun an_early_pick_keeps_its_mark_after_the_fetch() = runTest {
        val port = FakePort(mixed).apply { fetchGate = CompletableDeferred(); early = listOf(mixed.take(3)) }
        val picked = mutableListOf<String>()
        val c = ArtPanelController(this, port, Settings(), onPicked = { picked += it })
        c.open(game, fetchFirst = true)
        runCurrent()
        c.tap(1)   // TheGamesDB's screenshot, while the fetch still runs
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
    private val app: Listed = run {
        val g = GameEntry(ContentRef("app:com.game.x"), "com.game.x", "Game X", folder = ContentRef("app:"), sourceId = ANDROID_SOURCE, relativeDir = "")
        Listed(SystemFolder("Android", ANDROID_TAG, null, listOf(g), android = true), g)
    }

    private fun TestScope.openedApp(port: ArtOptionsPort, settings: Settings = Settings()): ArtPanelController =
        ArtPanelController(this, port, settings, onPicked = {}).also { it.open(app, fetchFirst = false); advanceUntilIdle() }

    @Test fun searchPillAfterSearchAgainForAndroid() = runTest {
        val c = openedApp(FakePort(mixed))
        val p = c.panel.value!!
        assertTrue(p.canSearch)
        val again = p.tiles.size
        repeat(6) { c.onButton(NxButton.DOWN) }
        assertTrue(c.panel.value!!.onSearchAgain)
        c.onButton(NxButton.RIGHT)
        assertEquals(again + 1, c.panel.value!!.focus)
        assertTrue(c.panel.value!!.onSearchPill)
        c.onButton(NxButton.LEFT)
        assertTrue(c.panel.value!!.onSearchAgain)
        c.onButton(NxButton.RIGHT)
        c.onButton(NxButton.UP)
        assertEquals(again - 1, c.panel.value!!.focus)   // the last tile
        c.onButton(NxButton.DOWN); c.onButton(NxButton.RIGHT); c.onButton(NxButton.A)
        assertNotNull(c.panel.value!!.searchPrompt)

        // A ROM game: no pill, RIGHT on Search again stays.
        val rom = opened(FakePort(mixed))
        assertFalse(rom.panel.value!!.canSearch)
        repeat(6) { rom.onButton(NxButton.DOWN) }
        rom.onButton(NxButton.RIGHT)
        assertTrue(rom.panel.value!!.onSearchAgain)
        rom.tap(mixed.size + 1)
        assertNull(rom.panel.value!!.searchPrompt)
    }

    @Test fun searchPromptStartsFromTheSavedSearchElseTheShownName() = runTest {
        val c = openedApp(FakePort(mixed))
        c.tap(c.panel.value!!.tiles.size + 1)
        assertEquals(ArtSearchPrompt("Game X", ArtPlatforms.ANDROID), c.panel.value!!.searchPrompt)
        val settings = Settings().apply { androidSearches = mapOf("com.game.x" to ArtSearch("Zelda", "SWITCH")) }
        val saved = openedApp(FakePort(mixed), settings)
        saved.tap(saved.panel.value!!.tiles.size + 1)
        assertEquals(ArtSearchPrompt("Zelda", "SWITCH"), saved.panel.value!!.searchPrompt)
    }

    @Test fun searchSavesThenReloadsWide() = runTest {
        val port = FakePort(mixed)
        val settings = Settings().apply { artReplaceExisting = true }
        val c = openedApp(port, settings)
        port.options = mixed.take(1)
        c.searchWith(app.game.path, ArtSearch("Zelda", "SWITCH"))
        assertEquals(mapOf("com.game.x" to ArtSearch("Zelda", "SWITCH")), settings.androidSearches)
        assertEquals(ArtPanelPhase.LOADING, c.panel.value!!.phase)
        advanceUntilIdle()
        assertEquals("options searchAgain=true", port.calls.last())
        assertEquals(false, port.replaces.last())   // the pictures on file stay until one is picked
        assertEquals(1, c.panel.value!!.tiles.size)
        // The prompt's Search button runs it too, and opens next time on it.
        c.tap(c.panel.value!!.tiles.size + 1)
        repeat(2) { c.onButton(NxButton.DOWN) }
        c.onButton(NxButton.A)
        assertNull(c.panel.value!!.searchPrompt)
        advanceUntilIdle()
        assertEquals(3, port.calls.size)
        c.tap(c.panel.value!!.tiles.size + 1)
        assertEquals(ArtSearchPrompt("Zelda", "SWITCH"), c.panel.value!!.searchPrompt)
    }

    @Test fun searchNameNeverRenames() = runTest {
        val settings = Settings().apply { androidNames = mapOf("com.game.x" to "My X") }
        val c = openedApp(FakePort(mixed), settings)
        c.tap(c.panel.value!!.tiles.size + 1)
        c.onButton(NxButton.A)   // Name: typing starts
        assertEquals("Game X", c.panel.value!!.searchPrompt!!.editing)
        c.searchDraft("Other")
        c.onButton(NxButton.A)
        assertEquals(ArtSearchPrompt("Other", ArtPlatforms.ANDROID), c.panel.value!!.searchPrompt)
        c.searchPromptTap(ArtSearchPrompt.SEARCH)
        advanceUntilIdle()
        assertEquals(mapOf("com.game.x" to "My X"), settings.androidNames)
        assertEquals("Game X", c.panel.value!!.title)
        assertEquals(ArtSearch("Other", ArtPlatforms.ANDROID), settings.androidSearches["com.game.x"])
        // B while typing keeps the name it had; a blank one too.
        c.tap(c.panel.value!!.tiles.size + 1)
        c.onButton(NxButton.A); c.searchDraft("Typo"); c.onButton(NxButton.B)
        assertEquals("Other", c.panel.value!!.searchPrompt!!.name)
        c.onButton(NxButton.A); c.searchDraft("  "); c.onButton(NxButton.A)
        assertEquals("Other", c.panel.value!!.searchPrompt!!.name)
        c.onButton(NxButton.B)   // B closes the prompt, not the panel
        assertNull(c.panel.value!!.searchPrompt)
        assertNotNull(c.panel.value)
    }

    @Test fun platformRowChangesOnlyAfterA() = runTest {
        val c = openedApp(FakePort(mixed))
        c.tap(c.panel.value!!.tiles.size + 1)
        c.onButton(NxButton.DOWN)
        assertEquals(ArtSearchPrompt.PLATFORM, c.panel.value!!.searchPrompt!!.focus)
        c.onButton(NxButton.RIGHT); c.onButton(NxButton.LEFT); c.onButton(NxButton.RIGHT)
        assertEquals(ArtSearchPrompt("Game X", ArtPlatforms.ANDROID, focus = ArtSearchPrompt.PLATFORM), c.panel.value!!.searchPrompt)
        c.onButton(NxButton.A)
        assertEquals(0, c.panel.value!!.searchPrompt!!.list)   // the list, on the platform set
        c.onButton(NxButton.DOWN); c.onButton(NxButton.DOWN); c.onButton(NxButton.UP)
        c.onButton(NxButton.A)
        val s = c.panel.value!!.searchPrompt!!
        assertNull(s.list)
        assertEquals(ArtPlatforms.all[1].key, s.platform)
        // B in the list leaves the platform as it was.
        c.onButton(NxButton.A); c.onButton(NxButton.DOWN); c.onButton(NxButton.B)
        assertEquals(ArtPlatforms.all[1].key, c.panel.value!!.searchPrompt!!.platform)
        assertNull(c.panel.value!!.searchPrompt!!.list)
    }

    @Test fun touchOpensPlatformList() = runTest {
        val c = openedApp(FakePort(mixed))
        c.tap(c.panel.value!!.tiles.size + 1)
        c.searchPromptTap(ArtSearchPrompt.PLATFORM)
        assertEquals(0, c.panel.value!!.searchPrompt!!.list)
        val ps = ArtPlatforms.all.indexOfFirst { it.key == "PS" }
        c.pickPlatform(ps)
        assertEquals(ArtSearchPrompt("Game X", "PS", focus = ArtSearchPrompt.PLATFORM), c.panel.value!!.searchPrompt)
        // The list's Scroll word: a page down, then back to the top from the last row.
        c.searchPromptTap(ArtSearchPrompt.PLATFORM)
        c.platformListPage()
        assertEquals(ps + ArtSearchPrompt.LIST_ROWS, c.panel.value!!.searchPrompt!!.list)
        while (c.panel.value!!.searchPrompt!!.list!! < ArtPlatforms.all.lastIndex - ArtSearchPrompt.LIST_ROWS) c.platformListPage()
        c.platformListPage()   // a part page stops on the last row
        assertEquals(ArtPlatforms.all.lastIndex, c.panel.value!!.searchPrompt!!.list)
        c.platformListPage()
        assertEquals(0, c.panel.value!!.searchPrompt!!.list)
        c.onButton(NxButton.B)
        c.searchPromptTap(ArtSearchPrompt.NAME)
        assertEquals("Game X", c.panel.value!!.searchPrompt!!.editing)
        c.onButton(NxButton.B)
        c.searchPromptTap(ArtSearchPrompt.CANCEL)
        assertNull(c.panel.value!!.searchPrompt)
    }
}
