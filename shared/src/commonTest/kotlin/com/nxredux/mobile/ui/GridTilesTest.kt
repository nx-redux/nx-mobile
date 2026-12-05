package com.nxredux.mobile.ui

import com.nxredux.mobile.achievements.RaProgress
import com.nxredux.mobile.library.GameEntry
import com.nxredux.mobile.library.path
import com.nxredux.mobile.library.SystemFolder
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.scraper.StoredGameInfo
import com.nxredux.mobile.settings.BackdropArt
import com.nxredux.mobile.settings.CarouselArt
import com.nxredux.mobile.ui.nx.consolePad
import com.nxredux.mobile.ui.nx.homePictures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GridTilesTest {
    private val gba = SystemFolder("Game Boy Advance", "GBA", null, emptyList(), null, null, "Game Boy Advance (GBA)", false)
    private fun listed(name: String, shot: String? = null, box: String? = null, label: String? = null) = Listed(gba, GameEntry(ContentRef("r/$name"), "$name.gba", name,
        boxartRef = box?.let(::ContentRef), screenshotRef = shot?.let(::ContentRef), folder = ContentRef("f"), sourceId = "home", relativeDir = "Roms/Game Boy Advance (GBA)"), label)

    @Test fun gamesUseTheScreenshotOrATitleTile() {
        val tiles = gameGridTiles(listOf(listed("Zelda", shot = "s/zelda.png"), listed("Kirby")))
        assertEquals("s/zelda.png", tiles[0].screenshotUrl)
        assertNull(tiles[1].screenshotUrl)
        assertEquals("Kirby", tiles[1].title)
    }

    // Every ROM carries its generated abstract picture (by tag and file name), each slot's last fallback after its real
    // art ([tileArt], [backgroundArt], [boxShown]); an Android game too, seeded by its app id.
    @Test fun everyRomCarriesItsAbstractArt() {
        val bare = listed("Kirby")
        assertEquals(abstractArtUrl("GBA", "Kirby.gba"), abstractArtFor(bare))
        assertEquals(abstractArtUrl("GBA", "Kirby.gba"), gameGridTiles(listOf(bare)).single().abstractUrl)
        assertEquals(abstractArtUrl("GBA", "Kirby.gba"), backdropGames(listOf(bare)).single().abstractUrl)
        assertEquals(abstractArtUrl("GBA", "Zelda.gba"), abstractArtFor(listed("Zelda", shot = "s/zelda.png", box = "b/zelda.png")))
        assertEquals(abstractAppArtUrl("Kirby.gba"), abstractArtFor(bare.copy(system = gba.copy(android = true))))
    }

    // A game list's background: the screenshot, else the stand-in of the screen's shape, else the abstract picture
    // (a box-only game too: its box stays in the box slot).
    @Test fun backgroundsFallBackToAbstractArt() {
        val boxOnly = listed("Kirby", box = "b/kirby.png")
        assertEquals(abstractArtUrl("GBA", "Kirby.gba"), gameBackground(boxOnly))
        assertEquals("s/z.png", gameBackground(listed("Zelda", shot = "s/z.png")))
        // An Android game's background: its icon-less form (the cover shows the icon); a ROM's unchanged.
        val app = boxOnly.copy(system = gba.copy(android = true))
        assertEquals(abstractAppArtUrl("Kirby.gba", icon = false), gameBackground(app))
        assertEquals(abstractAppArtUrl("Kirby.gba"), abstractArtFor(app))                       // its cover keeps the icon
        assertEquals(abstractArtFor(boxOnly), abstractBackgroundFor(boxOnly))
        assertEquals("s/a.png", gameBackground(listed("Alpha", shot = "s/a.png").copy(system = gba.copy(android = true))))
    }

    @Test fun rowsMapToTheirTiles() {
        val tiles = gridTiles(listOf(MainRow.System(gba), MainRow.Collection("Co-op", count = 2), MainRow.Tool(ToolRow(ToolKind.RETRO_ACHIEVEMENTS, "RetroAchievements", null))))
        assertIs<GridTile.Logo>(tiles[0])
        assertEquals(GridTile.Collection("Co-op", count = 2), tiles[1])
        assertEquals(listOf("Retro", "Achievements"), (tiles[2] as GridTile.Tool).lines)
    }

    // A merged console row's count is its systems' games summed, the number its info line shows.
    @Test fun aConsoleTileCountsTheGamesOfEveryMergedSystem() {
        val mgba = gba.copy(tag = "MGBA", games = List(2) { listed("G$it").game })
        val one = gba.copy(games = List(3) { listed("H$it").game })
        assertEquals(5, (gridTiles(listOf(MainRow.System(listOf(one, mgba)))).single() as GridTile.Logo).count)
    }

    // Dual screen: the top screen shows the counts, so the carousel's items carry none.
    @Test fun countsAreLeftOffWhenAsked() {
        val tiles = gridTiles(listOf(MainRow.System(gba), MainRow.Collection("Co-op", count = 2)), counts = false)
        assertNull((tiles[0] as GridTile.Logo).count)
        assertEquals(GridTile.Collection("Co-op", count = null), tiles[1])
    }

    // The Carousel's console tile carries its controller; Grid and Home pins leave it off (the default).
    @Test fun aConsoleTileCarriesItsPadOnlyWhenAsked() {
        val tiles = { art: Boolean -> gridTiles(listOf(MainRow.System(gba)), controllerArt = art).single() as GridTile.Logo }
        assertEquals(consolePad("GBA"), tiles(true).pad)
        assertNull(tiles(false).pad)
        assertNull((gridTiles(listOf(MainRow.System(gba))).single() as GridTile.Logo).pad)   // the default: Grid and Home pins
    }

    // A tag no console claims has no pad, even when asked.
    @Test fun aConsoleWithoutHardwareArtHasNoPad() {
        val unknown = gba.copy(displayName = "Unknown", tag = "NOPE", folderName = "Unknown (NOPE)")
        assertNull((gridTiles(listOf(MainRow.System(unknown)), controllerArt = true).single() as GridTile.Logo).pad)
    }

    // The Android games console (not a registry console) has its Galaxy Fold.
    @Test fun theAndroidConsoleHasItsPad() {
        val android = gba.copy(displayName = "Android", tag = ANDROID_TAG, folderName = "Android ($ANDROID_TAG)", android = true)
        assertEquals(consolePad(ANDROID_TAG), (gridTiles(listOf(MainRow.System(android)), controllerArt = true).single() as GridTile.Logo).pad)
    }

    @Test fun toolLinesBreakRetroAchievementsAndCheatsAndPatches() {
        assertEquals(listOf("Retro", "Achievements"), toolDisplayLines("RetroAchievements"))
        assertEquals(listOf("Cheats &", "Patches"), toolDisplayLines("Cheats & Patches"))
        assertEquals(listOf("Game Tracker"), toolDisplayLines("Game Tracker"))
    }

    @Test fun toolAbstractArtUsesPinKeyOrIconlessAppArt() {
        val builtIn = ToolRow(ToolKind.RETRO_ACHIEVEMENTS, "RetroAchievements", null)
        val app = ToolRow(ToolKind.APP, "YouTube", null, appId = "com.google.android.youtube")
        assertEquals(abstractArtUrl("TOOL", builtIn.pinKey), toolAbstractArtUrl(builtIn))
        assertEquals(abstractAppArtUrl("com.google.android.youtube", icon = false), toolAbstractArtUrl(app))
    }

    @Test fun backdropGamesTakeBoxartScreenshotAndShownTitle() {
        val games = backdropGames(listOf(listed("Zelda", shot = "s/zelda.png", box = "b/zelda.png", label = "Zelda (GBA)"), listed("Kirby")))
        assertEquals(BackdropGame("b/zelda.png", "s/zelda.png", "Zelda (GBA)", "GBA", abstractUrl = abstractArtUrl("GBA", "Zelda.gba")), games[0])
        assertEquals(BackdropGame(null, null, "Kirby", "GBA", abstractUrl = abstractArtUrl("GBA", "Kirby.gba")), games[1])   // no art: its abstract picture
    }

    // The 2D front travels with the game, for the cover drawn in the case (a grid is stored as a 2D box).
    @Test fun backdropGamesCarryBox2d() {
        val zelda = listed("Zelda").let { it.copy(game = it.game.copy(box2dRef = ContentRef("2/zelda.jpg"))) }
        val game = backdropGames(listOf(zelda)).single()
        assertEquals("2/zelda.jpg", game.box2dUrl)
        assertNull(game.boxartUrl)
        assertNull(game.screenshotUrl)
        // A tile never draws a box: a 2D-box-only game's tile is its abstract picture.
        val tile = gameGridTiles(listOf(zelda)).single()
        assertNull(tile.screenshotUrl)
        assertEquals(false, tile.heroShot)
        assertEquals(TileArt(abstractArtUrl("GBA", "Zelda.gba"), TileFit.CROP), tileArt(140f, 154f, tile.screenshotUrl, tile.heroShot, tile.abstractUrl))
        assertEquals(TileArt(abstractArtUrl("GBA", "Zelda.gba"), TileFit.CROP), tileArt(340f, 240f, tile.screenshotUrl, tile.heroShot, tile.abstractUrl))
        val pin = gridTiles(listOf(MainRow.Pin(zelda))).single() as GridTile.Game
        assertEquals(tile.copy(title = pin.title), pin)
    }

    // A hero screenshot's flag travels with the tile, and the background drops it in portrait.
    @Test fun heroShotTravelsToTheTileAndBackground() {
        val zelda = listed("Zelda", shot = "s/zelda.png").let { it.copy(game = it.game.copy(heroShot = true)) }
        assertEquals(true, gameGridTiles(listOf(zelda)).single().heroShot)
        assertEquals("s/zelda.png", gameBackground(zelda))
        // Home's resume frame is never a hero.
        assertEquals(false, (gridTiles(listOf(MainRow.Pin(zelda, "frame.png"))).single() as GridTile.Game).heroShot)
    }

    // A game's landscape art goes where a screenshot does, drawn as a hero: wide tiles only, landscape backgrounds only.
    // It comes before a real screenshot, which a tall or unmeasured tile and a portrait background still draw; an old
    // hero screenshot gives way to it and still works without one.
    @Test fun landscapeArtComesBeforeTheScreenshot() {
        val land = listed("Zelda").let { it.copy(game = it.game.copy(landscapeRef = ContentRef("l/zelda.png"))) }
        val tile = gameGridTiles(listOf(land)).single()
        assertEquals("l/zelda.png" to true, tile.screenshotUrl to tile.heroShot)
        assertEquals(TileArt("l/zelda.png", TileFit.HERO), tileArt(340f, 240f, tile.screenshotUrl, tile.heroShot, tile.abstractUrl))
        assertEquals(TileArt(abstractArtUrl("GBA", "Zelda.gba"), TileFit.CROP), tileArt(140f, 154f, tile.screenshotUrl, tile.heroShot, tile.abstractUrl))
        assertEquals("l/zelda.png", gameBackground(land))
        assertEquals(listOf("l/zelda.png", abstractArtUrl("GBA", "Zelda.gba")), continuePictures(null, land))
        assertEquals(listOf("l/zelda.png", abstractArtUrl("GBA", "Zelda.gba")), homePictures(MainRow.Pin(land), portrait = false).urls)

        val both = land.copy(game = land.game.copy(screenshotRef = ContentRef("s/zelda.png")))
        val bothTile = gameGridTiles(listOf(both)).single()
        assertEquals(Triple("l/zelda.png", true, "s/zelda.png"), Triple(bothTile.screenshotUrl, bothTile.heroShot, bothTile.plainUrl))
        assertEquals(TileArt("l/zelda.png", TileFit.HERO), tileArt(340f, 240f, bothTile.screenshotUrl, bothTile.heroShot, bothTile.abstractUrl, plain = bothTile.plainUrl))
        assertEquals(TileArt("s/zelda.png", TileFit.CROP), tileArt(140f, 154f, bothTile.screenshotUrl, bothTile.heroShot, bothTile.abstractUrl, plain = bothTile.plainUrl))
        assertEquals(TileArt("s/zelda.png", TileFit.CROP), tileArt(0f, 0f, bothTile.screenshotUrl, bothTile.heroShot, bothTile.abstractUrl, plain = bothTile.plainUrl))
        assertFalse(bothTile.artLess(140f, 154f))
        assertEquals("s/zelda.png", gameBackground(both))   // the Backdrop: a real screenshot before landscape art's logo

        val oldHero = both.copy(game = both.game.copy(heroShot = true))
        assertEquals("l/zelda.png" to true, gameGridTiles(listOf(oldHero)).single().let { it.screenshotUrl to it.heroShot })
        val heroOnly = oldHero.copy(game = oldHero.game.copy(landscapeRef = null))
        assertEquals("s/zelda.png" to true, gameGridTiles(listOf(heroOnly)).single().let { it.screenshotUrl to it.heroShot })
    }

    // The Backdrop background: hero, then the real screenshot, then landscape art (its logo last), on any screen.
    @Test fun backdropBackgroundIsHeroThenScreenshotThenLandscape() {
        val base = listed("Zelda", shot = "s/zelda.png")
        val all = base.copy(game = base.game.copy(heroRef = ContentRef("h/zelda.png"), landscapeRef = ContentRef("l/zelda.png")))
        assertEquals("h/zelda.png", gameBackground(all))
        val noHero = all.copy(game = all.game.copy(heroRef = null))
        assertEquals("s/zelda.png", gameBackground(noHero))
        val landOnly = noHero.copy(game = noHero.game.copy(screenshotRef = null))
        assertEquals("l/zelda.png", gameBackground(landOnly))
        val heroOnly = listed("Zelda").let { it.copy(game = it.game.copy(heroRef = ContentRef("h/zelda.png"))) }
        assertEquals("h/zelda.png", gameBackground(heroOnly))
        // A hero on file as the screenshot: after a real hero.
        val standIn = landOnly.copy(game = landOnly.game.copy(screenshotRef = ContentRef("s/zelda.png"), heroShot = true))
        assertEquals("s/zelda.png", gameBackground(standIn))
        // Every other place keeps its order: wide tiles, Continue, the top screen and the Details banner never take the hero.
        val tile = gameGridTiles(listOf(all)).single()
        assertEquals(Triple("l/zelda.png", true, "s/zelda.png"), Triple(tile.screenshotUrl, tile.heroShot, tile.plainUrl))
        assertEquals("l/zelda.png", all.game.shotArt.url)
        assertEquals(listOf("l/zelda.png", abstractArtUrl("GBA", "Zelda.gba")), continuePictures(null, all.copy(game = all.game.copy(screenshotRef = null))))
        assertEquals(listOf("l/zelda.png", abstractArtUrl("GBA", "Zelda.gba")), homePictures(MainRow.Pin(landOnly.copy(game = all.game.copy(screenshotRef = null))), portrait = false).urls)
    }

    // The List layout: hero, then the screenshot, never landscape art (its logo would sit under the names).
    @Test fun listBackgroundIsHeroThenScreenshotNeverLandscape() {
        val base = listed("Zelda", shot = "s/zelda.png")
        val all = base.copy(game = base.game.copy(heroRef = ContentRef("h/zelda.png"), landscapeRef = ContentRef("l/zelda.png")))
        assertEquals("h/zelda.png", listBackground(all))
        val noHero = all.copy(game = all.game.copy(heroRef = null))
        assertEquals("s/zelda.png", listBackground(noHero))
        val landOnly = noHero.copy(game = noHero.game.copy(screenshotRef = null))
        assertEquals(abstractBackgroundFor(landOnly), listBackground(landOnly))   // landscape art is not used
        assertEquals(ListArtShown.Full("h/zelda.png"), listArtShown(all, com.nxredux.mobile.settings.GameListArt.SCREENSHOT, portrait = false))
        assertEquals(ListArtShown.Full(abstractBackgroundFor(landOnly)), listArtShown(landOnly, com.nxredux.mobile.settings.GameListArt.SCREENSHOT, portrait = false))
        // List Home: the save frame first, then the hero and the screenshot; no landscape art; a tall screen the same.
        for (portrait in listOf(false, true)) assertEquals(
            listOf("f/save.png", "h/zelda.png", "s/zelda.png", abstractArtUrl("GBA", "Zelda.gba")),
            com.nxredux.mobile.ui.nx.listHomePictures(MainRow.Pin(all, shot = "f/save.png"), portrait).urls,
        )
        assertEquals(
            listOf(abstractArtUrl("GBA", "Zelda.gba")),
            com.nxredux.mobile.ui.nx.listHomePictures(MainRow.Pin(landOnly), portrait = false).urls,
        )
    }

    // A tall screen shows the same pictures; wide art there fills the height at the one bias, its left cropped.
    @Test fun tallScreensDrawWideArtFillingTheHeight() {
        val base = listed("Zelda", shot = "s/zelda.png")
        val all = base.copy(game = base.game.copy(heroRef = ContentRef("h/zelda.png"), landscapeRef = ContentRef("l/zelda.png"), boxartRef = ContentRef("b/zelda.png")))
        assertEquals(1f, TALL_WIDE_ART_BIAS)                                                         // right-aligned
        assertTrue(isWideArt(all, "h/zelda.png") && isWideArt(all, "l/zelda.png"))
        assertFalse(isWideArt(all, "s/zelda.png") || isWideArt(all, null))
        assertTrue(isWideArt(base.copy(game = base.game.copy(heroShot = true)), "s/zelda.png"))      // a hero kept as the screenshot
        val art = com.nxredux.mobile.settings.GameListArt.SCREENSHOT
        assertEquals(ListArtShown.Full("h/zelda.png", tallWide = true), listArtShown(all, art, portrait = true))
        assertEquals(ListArtShown.Full("h/zelda.png"), listArtShown(all, art, portrait = false))
        assertEquals(ListArtShown.Full("s/zelda.png"), listArtShown(base, art, portrait = true))
        assertEquals(ListArtShown.Boxed("b/zelda.png", "h/zelda.png", fallbackTallWide = true), listArtShown(all, com.nxredux.mobile.settings.GameListArt.BOX3D, portrait = true))
        assertEquals(ListArtShown.Full("f/save.png"), listArtShown(all, art, portrait = true, shot = "f/save.png"))   // a save frame is no wide art
        val home = com.nxredux.mobile.ui.nx.listHomePictures(MainRow.Pin(all, shot = "f/save.png"), portrait = true)
        assertEquals(setOf("h/zelda.png"), home.tallWide)
        assertEquals(emptySet(), com.nxredux.mobile.ui.nx.listHomePictures(MainRow.Pin(all, shot = "f/save.png"), portrait = false).tallWide)
        val landOnly = all.copy(game = all.game.copy(heroRef = null, screenshotRef = null))
        assertEquals("l/zelda.png", gameBackground(landOnly))
        assertTrue(isWideArt(landOnly, gameBackground(landOnly)))
    }

    // A game's square art travels to its tile; Home's resume frame (Save & Quit's) still beats it.
    @Test fun continue_keeps_the_resume_frame() {
        val zelda = listed("Zelda", shot = "s/zelda.png").let { it.copy(game = it.game.copy(squareRef = ContentRef("q/zelda.png"))) }
        assertEquals("q/zelda.png", gameGridTiles(listOf(zelda)).single().squareUrl)
        val pin = gridTiles(listOf(MainRow.Pin(zelda, "frame.png"))).single() as GridTile.Game
        assertEquals("frame.png", pin.screenshotUrl)
        assertEquals(TileArt("frame.png", TileFit.CROP), tileArt(140f, 154f, pin.screenshotUrl, pin.heroShot, pin.abstractUrl, pin.squareUrl))
        val shelf = gridTiles(listOf(MainRow.Pin(zelda))).single() as GridTile.Game
        assertEquals(TileArt("q/zelda.png", TileFit.CROP), tileArt(140f, 154f, shelf.screenshotUrl, shelf.heroShot, shelf.abstractUrl, shelf.squareUrl))
    }

    // A pinned tool on Home is the Tools tab's tile.
    @Test fun aPinnedToolIsTheToolTile() {
        val tool = ToolRow(ToolKind.RETRO_ACHIEVEMENTS, "RetroAchievements", null)
        assertEquals(gridTiles(listOf(MainRow.Tool(tool))), gridTiles(listOf(MainRow.PinnedTool(tool))))
        assertIs<GridTile.Tool>(gridTiles(listOf(MainRow.PinnedTool(tool))).single())
    }

    // An Android app's tile carries its id (its icon is looked up by it); other tools have none.
    @Test fun anAppToolTileCarriesItsId() {
        val app = ToolRow(ToolKind.APP, "Beta", null, appId = "b/B")
        assertEquals("b/B", (gridTiles(listOf(MainRow.Tool(app))).single() as GridTile.Tool).appId)
        assertEquals("b/B", (gridTiles(listOf(MainRow.PinnedTool(app))).single() as GridTile.Tool).appId)
        assertNull((gridTiles(listOf(MainRow.Tool(ToolRow(ToolKind.SETTINGS, "Settings", null)))).single() as GridTile.Tool).appId)
    }

    // Portrait art travels with a ROM and an Android game alike, into the Backdrop box chain after the 2D box.
    @Test fun backdropGamesCarryPortraitArt() {
        val zelda = listed("Zelda").let { it.copy(game = it.game.copy(portraitRef = ContentRef("p/zelda.webp"), wheelRef = ContentRef("w/zelda.webp"))) }
        val rom = backdropGames(listOf(zelda)).single()
        assertEquals("p/zelda.webp", rom.portraitUrl)
        assertEquals(BoxShown.Art3d("p/zelda.webp"), backdropBoxShown(rom))
        assertEquals(BoxShown.Cover("2/zelda.jpg"), backdropBoxShown(rom.copy(box2dUrl = "2/zelda.jpg")))
        val android = SystemFolder("Android", ANDROID_TAG, null, emptyList(), android = true)
        val app = Listed(android, GameEntry(
            ContentRef("app:a/A"), "a/A", "Alpha", portraitRef = ContentRef("file:///art/a.portrait.webp"), wheelRef = ContentRef("file:///art/a.wheel.webp"),
            folder = ContentRef("app:"), sourceId = "android", relativeDir = "",
        ))
        val game = backdropGames(listOf(app)).single()
        assertEquals(BoxShown.Art3d("file:///art/a.portrait.webp"), backdropBoxShown(game))
        assertEquals(BoxShown.Wheel("file:///art/a.wheel.webp"), backdropBoxShown(game, failed = setOf("file:///art/a.portrait.webp")))
        assertEquals("file:///art/a.portrait.webp", panelArt(BackdropArt.BOX3D, app.game))
    }

    // An Android game's tile carries its app id (the icon its tile falls back to) and the art store's screenshot, if any.
    @Test fun androidGameTilesCarryTheAppId() {
        val android = SystemFolder("Android", ANDROID_TAG, null, emptyList(), android = true)
        val alpha = Listed(android, GameEntry(ContentRef("app:a/A"), "a/A", "Alpha", folder = ContentRef("app:"), sourceId = "android", relativeDir = ""))
        val art = abstractAppArtUrl("a/A")
        assertEquals(GridTile.Game(null, "Alpha", appId = "a/A", abstractUrl = art), gameGridTiles(listOf(alpha)).single())
        assertEquals(BackdropGame(null, null, "Alpha", ANDROID_TAG, appId = "a/A", abstractUrl = art), backdropGames(listOf(alpha)).single())
        val shot = alpha.copy(game = alpha.game.copy(screenshotRef = ContentRef("file:///art/a.png")))
        assertEquals(GridTile.Game("file:///art/a.png", "Alpha", appId = "a/A", abstractUrl = art), gameGridTiles(listOf(shot)).single())
        assertNull(gameGridTiles(listOf(listed("Kirby"))).single().appId)   // a ROM has none
        assertNull(backdropGames(listOf(listed("Kirby"))).single().appId)
    }

    // An Android game's abstract picture is seeded by its app id: stable per app, and never a ROM's of the same file name
    // (nor a ROM's in another console), so two apps differ too.
    @Test fun androidAbstractArtIsStablePerAppAndApartFromRoms() {
        val android = SystemFolder("Android", ANDROID_TAG, null, emptyList(), android = true)
        fun app(id: String, name: String = "Alpha") =
            Listed(android, GameEntry(ContentRef("app:$id"), id, name, folder = ContentRef("app:"), sourceId = "android", relativeDir = ""))
        val url = abstractArtFor(app("com.example.alpha"))
        assertEquals(abstractAppArtUrl("com.example.alpha"), url)
        assertEquals("nxabstract://app/com.example.alpha", url)   // its own form: the fetcher draws it from the app's icon
        assertEquals(url, abstractArtFor(app("com.example.alpha", name = "Renamed")))   // the label never moves it
        assertNotEquals(url, abstractArtFor(app("com.example.beta")))
        val rom = Listed(gba, GameEntry(ContentRef("r/x"), "com.example.alpha", "Alpha", folder = ContentRef("f"), sourceId = "home", relativeDir = "Roms/Game Boy Advance (GBA)"))
        assertNotEquals(url, abstractArtFor(rom))
        assertEquals(abstractArtUrl("GBA", "com.example.alpha"), abstractArtFor(rom))
    }

    // Home's Continue card: the resume frame, the screenshot, then the abstract picture; a missing link is skipped, so
    // a game with no art at all still has a picture.
    @Test fun continuePicturesRunTheWholeChain() {
        val full = listed("Zelda", shot = "s")
        assertEquals(listOf("r", "s", abstractArtUrl("GBA", "Zelda.gba")), continuePictures("r", full))
        assertEquals(listOf("s", abstractArtUrl("GBA", "Zelda.gba")), continuePictures(null, full))
        assertEquals(listOf(abstractArtUrl("GBA", "Kirby.gba")), continuePictures(null, listed("Kirby", box = "b")))   // a box never fills the card
        val android = SystemFolder("Android", ANDROID_TAG, null, emptyList(), android = true)
        val alpha = Listed(android, GameEntry(ContentRef("app:a/A"), "a/A", "Alpha", folder = ContentRef("app:"), sourceId = "android", relativeDir = ""))
        assertEquals(listOf(abstractAppArtUrl("a/A")), continuePictures(null, alpha))
    }

    // A hero screenshot never fills a portrait Continue card or Switcher List background (the next picture shows); in
    // landscape, and behind a resume frame, it stays in the chain.
    @Test fun continuePicturesDropAHeroInPortrait() {
        val hero = listed("Zelda", shot = "s").let { it.copy(game = it.game.copy(heroShot = true)) }
        val abstract = abstractArtUrl("GBA", "Zelda.gba")
        assertEquals(listOf(abstract), continuePictures(null, hero, portrait = true))
        assertEquals(listOf("r", abstract), continuePictures("r", hero, portrait = true))
        assertEquals(listOf("s", abstract), continuePictures(null, hero, portrait = false))
        assertEquals(listOf("s", abstract), continuePictures(null, listed("Zelda", shot = "s"), portrait = true))   // a plain screenshot stays
    }

    // The Grid's reset identity ignores game counts: a rescan that only changes them keeps the grid steady.
    @Test fun theResetIdentityIgnoresCounts() {
        val before = listOf(GridTile.Logo(null, "GBA", count = 3), GridTile.Collection("Co-op", count = 2), GridTile.Game(null, "Kirby"))
        val after = listOf(GridTile.Logo(null, "GBA", count = 4), GridTile.Collection("Co-op", count = 5), GridTile.Game(null, "Kirby"))
        assertEquals(gridTileIdentity(before), gridTileIdentity(after))
        val renamed = after.toMutableList().also { it[1] = GridTile.Collection("Solo", count = 5) }
        assertNotEquals(gridTileIdentity(before), gridTileIdentity(renamed))
    }

    // "No real screenshot": the tile's picture would be its abstract one (or none, a title tile). A screenshot is real
    // art at any size; a hero only on a wide tile, a grid only on a tall or square one (the stand-in [tileArt] draws).
    @Test fun aTileIsArtLessWithoutRealArtOfItsShape() {
        val bare = GridTile.Game(null, "Kirby", abstractUrl = "abstract:kirby")
        assertEquals(true, bare.artLess(200f, 120f))
        assertEquals(true, bare.artLess(140f, 154f))
        assertEquals(true, bare.copy(abstractUrl = null).artLess(140f, 154f))               // a title tile
        val shot = bare.copy(screenshotUrl = "s/kirby.png")
        assertEquals(false, shot.artLess(200f, 120f))
        assertEquals(false, shot.artLess(0f, 0f))                                           // unmeasured: still its screenshot
        val hero = bare.copy(screenshotUrl = "s/kirby.png", heroShot = true)
        assertEquals(false, hero.artLess(200f, 120f))                                       // wide: the hero
        assertEquals(true, hero.artLess(140f, 154f))                                        // tall: never a hero, the abstract picture
        assertEquals(true, hero.artLess(0f, 0f))                                            // unmeasured: a hero waits for the shape
        assertEquals(true, bare.artLess(0f, 0f))                                            // unmeasured, no screenshot: a title tile
    }

    // The per-tile info lookups hand each tile its own game's info (the Grid's count-only form), none for a row without one.
    @Test fun eachTileLooksUpItsOwnGamesInfo() {
        val zelda = listed("Zelda")
        val kirby = listed("Kirby")
        val day = 86_400_000L
        val now = 10 * day
        val info = mapOf(
            zelda.game.path to GameInfo(now - day, null, null),
            kirby.game.path to GameInfo(now, null, RaProgress(3, 35, next = "Next one")),
        )
        val rows = listOf(MainRow.Collection("Favourites", 2), MainRow.Pin(zelda), MainRow.Pin(kirby))
        val byRow = rowTileInfo(rows, info, now)
        assertEquals(emptyList(), byRow(0))
        assertEquals(emptyList(), byRow(1))   // last played, no play time: nothing
        assertEquals(listOf(InfoLine(InfoKind.ACHIEVEMENTS, "3 of 35")), byRow(2))   // no Next: not full
        assertEquals(emptyList(), byRow(3))
    }

    // Layouts → Game info preferring achievements: for the game list header's line to fall back on ([gameInfoApart]),
    // the details stay beside the achievements; every other place keeps the setting.
    @Test fun theHeadersFactsHoldBothKindsWhateverGameInfoPicks() {
        val zelda = listed("Zelda")
        val now = 10 * 86_400_000L
        val info = mapOf(zelda.game.path to GameInfo(now, 60_000L, RaProgress(3, 35, next = "Next one")))
        val stored = mapOf(zelda.game.path to StoredGameInfo(null, "Adventure", "1986", "Nintendo", null, null, 0L))
        for (always in listOf(false, true)) {
            val meta = GameMeta(stored, always = always, shown = true)
            val apart = gameInfoApart(info, now, zelda.game, meta)
            assertEquals(listOf(InfoKind.ACHIEVEMENTS, InfoKind.NEXT, InfoKind.TIME, InfoKind.GENRE, InfoKind.RELEASE), apart.map { it.kind }, "always=$always")
            val split = com.nxredux.mobile.ui.nx.carouselGameLines(apart)
            assertEquals(listOf(InfoKind.ACHIEVEMENTS, InfoKind.NEXT, InfoKind.TIME), split.picture.map { it.kind })
            assertEquals(listOf(InfoKind.GENRE, InfoKind.RELEASE), split.underTitle.map { it.kind })
        }
        // Every other place keeps the setting: achievements preferred, no facts; details preferred, no achievements.
        assertEquals(listOf(InfoKind.ACHIEVEMENTS, InfoKind.NEXT, InfoKind.TIME), gameInfoFor(info, now, zelda.game, full = true, GameMeta(stored, always = false, shown = true)).map { it.kind })
        assertEquals(listOf(InfoKind.GENRE, InfoKind.RELEASE, InfoKind.TIME), gameInfoFor(info, now, zelda.game, full = true, GameMeta(stored, always = true, shown = true)).map { it.kind })
        // Extra info off: nothing.
        assertEquals(emptyList(), gameInfoApart(emptyMap(), now, zelda.game, GameMeta.NONE))
    }

    // The header's line ([gameListHeaderLine]) for games with stats, details, both or neither.
    @Test fun theHeadersLineFollowsWhatEachGameHas() {
        val statsOnly = listed("Kirby")
        val detailsOnly = listed("Zelda")
        val both = listed("Sonic")
        val none = listed("Metroid")
        val games = listOf(statsOnly, detailsOnly, both, none)
        val now = 10 * 86_400_000L
        val info = mapOf(
            statsOnly.game.path to GameInfo(now, 60_000L, RaProgress(3, 35, next = "Next one")),
            both.game.path to GameInfo(now, 60_000L, RaProgress(1, 20, next = "First")),
        )
        val stored = mapOf(
            detailsOnly.game.path to StoredGameInfo(null, "Adventure", "1986", "Nintendo", null, null, 0L),
            both.game.path to StoredGameInfo(null, "Platform", "1991", "Sega", null, null, 0L),
        )
        val details = listOf(InfoKind.GENRE, InfoKind.RELEASE)
        for (always in listOf(false, true)) {
            val meta = GameMeta(stored, always = always, shown = true)
            fun header(i: Int) =
                gameListHeaderLine(gameInfoApart(info, now, games[i].game, meta), achievements = !always).map { it.kind }
            assertEquals(listOf(InfoKind.TIME), header(0), "always=$always")
            assertEquals(details, header(1), "always=$always")   // never played: its details either way, it has no set
            assertEquals(listOf(InfoKind.TIME), header(2), "always=$always")
            assertEquals(listOf(InfoKind.GENRE), header(3), "always=$always")   // nothing known: the stand-in tag
        }
    }

    // The header's line from what a game list holds ([gameInfoApart]): both kinds whatever Game info says, so a game
    // whose picked kind has nothing still shows the other.
    @Test fun theHeaderLineReadsBothKindsWhateverGameInfoSays() {
        val game = listed("Sonic")
        val now = 10 * 86_400_000L
        val stored = mapOf(game.game.path to StoredGameInfo(null, "Platform", "1991", "Sega", null, null, 0L))
        val set = mapOf(game.game.path to GameInfo(null, null, RaProgress(0, 47, next = "Mechanical Missiles")))
        val played = mapOf(game.game.path to GameInfo(now - 4 * 86_400_000L, 1_063_000L, RaProgress(0, 47, next = "Mechanical Missiles")))
        fun line(info: Map<String, GameInfo>, achievements: Boolean) =
            gameListHeaderLine(gameInfoApart(info, now, game.game, GameMeta(stored, always = !achievements, shown = true)), achievements).map { it.text }
        assertEquals(listOf("17m 43s · 4 days ago"), line(played, achievements = true))
        assertEquals(listOf("17m 43s · 4 days ago"), line(played, achievements = false))
        assertEquals(listOf("0 of 47", "Next: Mechanical Missiles"), line(set, achievements = true))
        assertEquals(listOf("Platform", "1991 · Sega"), line(set, achievements = false))
        // Signed out (no progress read) with Achievements picked: the details.
        assertEquals(listOf("Platform", "1991 · Sega"), line(emptyMap(), achievements = true))
        // Unscraped, never played, no set: the stand-in genre tag alone.
        for (achievements in listOf(true, false)) {
            val bare = gameListHeaderLine(gameInfoApart(emptyMap(), now, game.game, GameMeta(emptyMap(), always = !achievements, shown = true)), achievements)
            assertEquals(listOf(InfoLine(InfoKind.GENRE, NO_GENRE)), bare)
        }
    }

    // The Game Switcher's List takes a console list's header line ([gameListHeaderFor]): a played game with a set shows
    // its play time alone, not the whole info line Full screen shows; no game, no line.
    @Test fun theSwitchersListHeaderIsAConsoleListsLine() {
        val game = listed("Sonic")
        val now = 10 * 86_400_000L
        val info = mapOf(game.game.path to GameInfo(now - 4 * 86_400_000L, 1_063_000L, RaProgress(3, 35, next = "Next one")))
        val meta = GameMeta(emptyMap(), always = false, shown = true)
        assertEquals(listOf(InfoKind.ACHIEVEMENTS, InfoKind.NEXT, InfoKind.TIME), gameInfoFor(info, now, game.game, full = true, meta).map { it.kind })
        assertEquals(listOf("17m 43s · 4 days ago"), gameListHeaderFor(info, now, game.game, meta, achievements = true).map { it.text })
        assertEquals(listOf("17m 43s · 4 days ago"), gameListHeaderFor(info, now, game.game, meta, achievements = false).map { it.text })
        assertEquals(emptyList(), gameListHeaderFor(info, now, null, meta, achievements = true))
    }

    // A game list row's selected card is placed by its caption as drawn with Extra info on and one screen
    // ([captionLayoutInfo]), signed in or out as the player is and as Game info picks: so default settings place every
    // card where it is drawn, and Extra info off or two screens never move it.
    @Test fun aRowsCardIsPlacedByItsCaptionWithExtraInfoOnAndOneScreen() {
        val game = listed("Sonic")
        val now = 10 * 86_400_000L
        val stored = mapOf(game.game.path to StoredGameInfo(null, "Platform", "1991", "Sega", null, null, 0L))
        val unplayed = GameInfo(null, null, null)
        val signedOut = mapOf(game.game.path to unplayed)
        val signedIn = mapOf(game.game.path to unplayed.copy(ra = RaProgress(0, 47, next = "Mechanical Missiles")))
        // What a game list draws under a chrome ([GamesPage]: [gameListChrome], [launcherGameInfo], [launcherGameMeta]).
        fun drawn(info: Map<String, GameInfo>, always: Boolean, extraInfo: Boolean, dual: Boolean): List<InfoLine> {
            val chrome = gameListChrome(com.nxredux.mobile.ui.nx.LauncherChrome(extraInfo = extraInfo), dual)
            return gameInfoFor(launcherGameInfo(info, chrome.extraInfo), now, game.game, full = true, launcherGameMeta(stored, always, chrome.extraInfo))
        }
        for (info in listOf(signedOut, signedIn)) for (always in listOf(false, true)) {
            val laid = captionLayoutInfo(info, now, game.game, stored, always)
            assertEquals(drawn(info, always, extraInfo = true, dual = false), laid, "always=$always")
            // Extra info off and two screens draw no lines; the card is placed by the same lines.
            assertEquals(emptyList(), drawn(info, always, extraInfo = false, dual = false))
            assertEquals(emptyList(), drawn(info, always, extraInfo = true, dual = true))
        }
        // Signed in with a set, achievements picked: placed by the count and its next goal, as drawn.
        assertEquals(listOf(InfoKind.ACHIEVEMENTS, InfoKind.NEXT), captionLayoutInfo(signedIn, now, game.game, stored, always = false).map { it.kind })
        assertEquals(listOf(InfoKind.GENRE, InfoKind.RELEASE), captionLayoutInfo(signedOut, now, game.game, stored, always = false).map { it.kind })
        assertEquals(emptyList(), captionLayoutInfo(signedOut, now, null, stored, always = false))
    }

    private fun art(e: Listed, art: CarouselArt?, failed: Set<String> = emptySet()) =
        gameGridTiles(listOf(e), art).single().shownArt(340f, 240f, failed)

    private fun carded(
        shot: String? = null, heroShot: Boolean = false, square: String? = null, landscape: String? = null, hero: String? = null,
        portrait: String? = null, box2d: String? = null,
    ) = Listed(gba, GameEntry(
        ContentRef("r/Zelda"), "Zelda.gba", "Zelda", screenshotRef = shot?.let(::ContentRef), heroShot = heroShot,
        squareRef = square?.let(::ContentRef), landscapeRef = landscape?.let(::ContentRef), heroRef = hero?.let(::ContentRef),
        portraitRef = portrait?.let(::ContentRef), box2dRef = box2d?.let(::ContentRef),
        folder = ContentRef("f"), sourceId = "home", relativeDir = "Roms/Game Boy Advance (GBA)",
    ))

    // A game list Carousel's cards follow the art type's chain, of the card's own shape.
    @Test fun carousel_cards_follow_the_art_types_chain() {
        val all = carded(shot = "shot", square = "sq", landscape = "l", hero = "h", portrait = "p", box2d = "b2")
        assertEquals(TileArt("sq", TileFit.CROP), art(all, CarouselArt.SQUARE))
        assertEquals(TileArt("l", TileFit.HERO), art(all, CarouselArt.LANDSCAPE))
        assertEquals(TileArt("p", TileFit.CROP), art(all, CarouselArt.PORTRAIT))
        assertEquals(TileArt("b2", TileFit.CROP), art(carded(shot = "shot", box2d = "b2"), CarouselArt.PORTRAIT))
        assertEquals(TileArt("h", TileFit.HERO), art(carded(shot = "shot", hero = "h"), CarouselArt.LANDSCAPE))
    }

    // Square and Landscape fall to the real screenshot, never the landscape art held in its place or a hero kept as one.
    @Test fun card_fallbacks_take_the_real_screenshot() {
        assertEquals(TileArt("shot", TileFit.CROP), art(carded(shot = "shot", landscape = "l"), CarouselArt.SQUARE))
        assertEquals(TileArt("shot", TileFit.CROP), art(carded(shot = "shot"), CarouselArt.LANDSCAPE))
        val heroAsShot = carded(shot = "hs", heroShot = true)
        assertEquals(TileArt(abstractArtUrl("GBA", "Zelda.gba"), TileFit.CROP), art(heroAsShot, CarouselArt.SQUARE))
    }

    // No picture of the chain (or none that loads): the placeholder, the game's abstract picture, as every tile's last.
    @Test fun a_card_without_its_art_is_the_placeholder() {
        val abstract = TileArt(abstractArtUrl("GBA", "Zelda.gba"), TileFit.CROP)
        assertEquals(abstract, art(carded(shot = "shot", landscape = "l"), CarouselArt.PORTRAIT))
        assertEquals(abstract, art(carded(square = "sq"), CarouselArt.SQUARE, failed = setOf("sq")))
        assertTrue(gameGridTiles(listOf(carded(shot = "shot", landscape = "l")), CarouselArt.PORTRAIT).single().artLess(340f, 240f))
        assertFalse(gameGridTiles(listOf(carded(portrait = "p")), CarouselArt.PORTRAIT).single().artLess(340f, 240f))
    }

    // A card whose whole chain failed to load shows the placeholder, so it counts as art-less and its caption is forced.
    @Test fun a_card_whose_chain_failed_is_art_less() {
        val tile = gameGridTiles(listOf(carded(square = "sq")), CarouselArt.SQUARE).single()
        assertFalse(tile.artLess(240f, 240f))
        assertTrue(tile.artLess(240f, 240f, failed = setOf("sq")))
    }

    // Android apps follow the same chains with their stored kinds.
    @Test fun android_apps_follow_the_same_card_chains() {
        val app = Listed(gba.copy(displayName = "Android", tag = ANDROID_TAG, android = true), GameEntry(
            ContentRef("app:com.game"), "com.game", "Game", squareRef = ContentRef("sq"), landscapeRef = ContentRef("l"),
            folder = ContentRef("app:"), sourceId = ANDROID_SOURCE, relativeDir = "",
        ))
        assertEquals(TileArt("sq", TileFit.CROP), art(app, CarouselArt.SQUARE))
        assertEquals(TileArt("l", TileFit.HERO), art(app, CarouselArt.LANDSCAPE))
        assertEquals(TileArt(abstractAppArtUrl("com.game"), TileFit.CROP), art(app, CarouselArt.PORTRAIT))
    }

    // Without an art type (Home, the Grid) a tile keeps its own picture rule.
    @Test fun tiles_without_an_art_type_keep_their_own_rule() {
        val e = carded(shot = "shot", landscape = "l")
        assertNull(gameGridTiles(listOf(e)).single().card)
        assertEquals(TileArt("l", TileFit.HERO), art(e, null))
    }

    // A landscape Grid tile: the Carousel's Landscape card chain (landscape, hero, the real screenshot), the placeholder last.
    @Test fun a_landscape_grid_tile_follows_the_landscape_card_chain() {
        val abstract = TileArt(abstractArtUrl("GBA", "Zelda.gba"), TileFit.CROP)
        val all = carded(shot = "shot", square = "sq", landscape = "l", hero = "h")
        assertEquals(TileArt("l", TileFit.HERO), gridLandscapeArt(all))
        assertEquals(TileArt("h", TileFit.HERO), gridLandscapeArt(all, failed = setOf("l")))
        assertEquals(TileArt("shot", TileFit.CROP), gridLandscapeArt(all, failed = setOf("l", "h")))
        assertEquals(abstract, gridLandscapeArt(all, failed = setOf("l", "h", "shot")))
        assertEquals(abstract, gridLandscapeArt(carded(shot = "hs", heroShot = true)))   // a hero kept as the screenshot is not a real one
    }
}
