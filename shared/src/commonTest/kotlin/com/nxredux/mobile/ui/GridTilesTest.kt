package com.nxredux.mobile.ui

import com.nxredux.mobile.achievements.RaProgress
import com.nxredux.mobile.library.GameEntry
import com.nxredux.mobile.library.path
import com.nxredux.mobile.library.SystemFolder
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.scraper.StoredGameInfo
import com.nxredux.mobile.settings.MenuOrientation
import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.ui.nx.consolePad
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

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
        assertEquals(abstractArtUrl("GBA", "Kirby.gba"), gameBackground(boxOnly, portrait = false))
        assertEquals(abstractArtUrl("GBA", "Kirby.gba"), gameBackground(boxOnly, portrait = true))
        assertEquals("s/z.png", gameBackground(listed("Zelda", shot = "s/z.png"), portrait = false))
        // An Android game's background: its icon-less form (the cover shows the icon); a ROM's unchanged.
        val app = boxOnly.copy(system = gba.copy(android = true))
        assertEquals(abstractAppArtUrl("Kirby.gba", icon = false), gameBackground(app, portrait = false))
        assertEquals("nxabstract://app/Kirby.gba?icon=0", gameBackground(app, portrait = true))
        assertEquals(abstractAppArtUrl("Kirby.gba"), abstractArtFor(app))                       // its cover keeps the icon
        assertEquals(abstractArtFor(boxOnly), abstractBackgroundFor(boxOnly))
        assertEquals("s/a.png", gameBackground(listed("Alpha", shot = "s/a.png").copy(system = gba.copy(android = true)), portrait = false))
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
        assertEquals("s/zelda.png", gameBackground(zelda, portrait = false))
        assertEquals(abstractBackgroundFor(zelda), gameBackground(zelda, portrait = true))
        // Home's resume frame is never a hero.
        assertEquals(false, (gridTiles(listOf(MainRow.Pin(zelda, "frame.png"))).single() as GridTile.Game).heroShot)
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
        assertEquals(listOf(InfoLine(InfoKind.TIME, "Yesterday")), byRow(1))
        assertEquals(listOf(InfoLine(InfoKind.ACHIEVEMENTS, "3 of 35"), InfoLine(InfoKind.TIME, "Today")), byRow(2))   // no Next: not full; the count before the time
        assertEquals(emptyList(), byRow(3))
        val byEntry = entryTileInfo(listOf(kirby, zelda, listed("Metroid")), info, now)
        assertEquals(listOf(InfoLine(InfoKind.TIME, "Yesterday")), byEntry(1))
        assertEquals(byRow(2), byEntry(0))
        assertEquals(emptyList(), byEntry(2))                                               // no info yet
        assertEquals(emptyList(), byEntry(-1))
    }

    // A game list Grid's tile: its count-only stats, then its details (the ones a Carousel puts under its name).
    @Test fun aGridTileHasItsStatsThenItsDetails() {
        val time = InfoLine(InfoKind.TIME, "Today")
        val ach = InfoLine(InfoKind.ACHIEVEMENTS, "3 of 35")
        val genre = InfoLine(InfoKind.GENRE, "Platform")
        val release = InfoLine(InfoKind.RELEASE, "1991 · Sega")
        assertEquals(listOf(ach, time), gameTileLines(listOf(ach, time), listOf(ach, InfoLine(InfoKind.NEXT, "Next: X"), time)))   // stats only
        assertEquals(listOf(genre, release), gameTileLines(emptyList(), listOf(genre, release)))                                   // details only
        assertEquals(listOf(time, genre, release), gameTileLines(listOf(time), listOf(time, genre, release)))                     // both
        assertEquals(emptyList(), gameTileLines(emptyList(), emptyList()))                                                         // none
        assertEquals(listOf(time), gameTileLines(listOf(time), listOf(time, InfoLine(InfoKind.GENRE, NO_GENRE))))                  // the genre's stand-in is no detail
    }

    // The details read from the stored facts, lazily per tile, only while the menus show them (Extra info: [GameMeta.shown]).
    @Test fun aGridTilesDetailsFollowTheStoredFacts() {
        val zelda = listed("Zelda")
        val kirby = listed("Kirby")
        val now = 10 * 86_400_000L
        val info = mapOf(zelda.game.path to GameInfo(now, null, null))
        val stored = mapOf(zelda.game.path to StoredGameInfo(null, "Adventure", "1986", "Nintendo", null, null, 0L))
        val tiles = entryTileInfo(listOf(zelda, kirby), info, now, GameMeta(stored, always = false, shown = true))
        assertEquals(listOf(InfoKind.TIME, InfoKind.GENRE, InfoKind.RELEASE), tiles(0).map { it.kind })
        assertEquals(emptyList(), tiles(1))                                                  // no stats, no facts: the stand-in alone
        assertEquals(listOf(InfoKind.TIME), entryTileInfo(listOf(zelda), info, now, GameMeta.NONE)(0).map { it.kind })   // Extra info off
    }

    // Layouts → Game info preferring achievements: where the details have their own place (a horizontal Carousel's
    // caption, a Grid tile's rows) they show for a game with achievements too; the achievements keep theirs.
    @Test fun gameInfoDoesNotHideDetailsThatHaveTheirOwnPlace() {
        val zelda = listed("Zelda")
        val now = 10 * 86_400_000L
        val info = mapOf(zelda.game.path to GameInfo(now, null, RaProgress(3, 35, next = "Next one")))
        val stored = mapOf(zelda.game.path to StoredGameInfo(null, "Adventure", "1986", "Nintendo", null, null, 0L))
        for (always in listOf(false, true)) {
            val meta = GameMeta(stored, always = always, shown = true)
            val apart = gameInfoApart(info, now, zelda.game, meta)
            assertEquals(listOf(InfoKind.ACHIEVEMENTS, InfoKind.NEXT, InfoKind.TIME, InfoKind.GENRE, InfoKind.RELEASE), apart.map { it.kind }, "always=$always")
            val split = com.nxredux.mobile.ui.nx.carouselGameLines(apart)
            assertEquals(listOf(InfoKind.ACHIEVEMENTS, InfoKind.NEXT, InfoKind.TIME), split.picture.map { it.kind })
            assertEquals(listOf(InfoKind.GENRE, InfoKind.RELEASE), split.underTitle.map { it.kind })
            assertEquals(listOf(InfoKind.ACHIEVEMENTS, InfoKind.TIME, InfoKind.GENRE, InfoKind.RELEASE), entryTileInfo(listOf(zelda), info, now, meta)(0).map { it.kind }, "always=$always")
        }
        // Every other place keeps the setting: achievements preferred, no facts; details preferred, no achievements.
        assertEquals(listOf(InfoKind.ACHIEVEMENTS, InfoKind.NEXT, InfoKind.TIME), gameInfoFor(info, now, zelda.game, full = true, GameMeta(stored, always = false, shown = true)).map { it.kind })
        assertEquals(listOf(InfoKind.TIME, InfoKind.GENRE, InfoKind.RELEASE), gameInfoFor(info, now, zelda.game, full = true, GameMeta(stored, always = true, shown = true)).map { it.kind })
        // Extra info off: nothing.
        assertEquals(emptyList(), gameInfoApart(emptyMap(), now, zelda.game, GameMeta.NONE))
        assertEquals(emptyList(), entryTileInfo(listOf(zelda), emptyMap(), now, GameMeta.NONE)(0))
    }

    // A game list Grid with the info line under its title ([gameListTopStats]): the details in the selected tile,
    // whatever Layouts → Game info says, the line the header's own ([gameListHeaderLine]); without that line, the tile
    // has its count-only stats then its details.
    @Test fun aGridsDetailsGoInTheTileAndItsStatsInTheHeader() {
        val statsOnly = listed("Kirby")
        val detailsOnly = listed("Zelda")
        val both = listed("Sonic")
        val none = listed("Metroid")
        val games = listOf(statsOnly, detailsOnly, both, none)
        val now = 10 * 86_400_000L
        val info = mapOf(
            statsOnly.game.path to GameInfo(now, null, RaProgress(3, 35, next = "Next one")),
            both.game.path to GameInfo(now, null, RaProgress(1, 20, next = "First")),
        )
        val stored = mapOf(
            detailsOnly.game.path to StoredGameInfo(null, "Adventure", "1986", "Nintendo", null, null, 0L),
            both.game.path to StoredGameInfo(null, "Platform", "1991", "Sega", null, null, 0L),
        )
        val details = listOf(InfoKind.GENRE, InfoKind.RELEASE)
        for (always in listOf(false, true)) {
            val meta = GameMeta(stored, always = always, shown = true)
            val tileInfo = entryTileInfo(games, info, now, meta)
            fun header(i: Int) =
                gameListHeaderLine(gameListInfo(MenuStyle.GRID, MenuOrientation.HORIZONTAL, info, now, games[i].game, meta), achievements = !always).map { it.kind }
            fun tile(i: Int, topStats: Boolean) = gridTileInfo(topStats, tileInfo)(i).map { it.kind }
            // The line shown: the played games' time in the header, the tile the details only.
            assertEquals(listOf(InfoKind.TIME), header(0), "always=$always")
            assertEquals(emptyList(), tile(0, true), "always=$always")
            assertEquals(details, header(1), "always=$always")   // never played: its details either way, it has no set
            assertEquals(details, tile(1, true), "always=$always")
            assertEquals(listOf(InfoKind.TIME), header(2), "always=$always")
            assertEquals(details, tile(2, true), "always=$always")
            assertEquals(emptyList(), header(3), "always=$always")
            assertEquals(emptyList(), tile(3, true), "always=$always")
            // No stats line (Page title hidden): the tile's count-only stats then its details.
            assertEquals(listOf(InfoKind.ACHIEVEMENTS, InfoKind.TIME), tile(0, false), "always=$always")
            assertEquals(details, tile(1, false), "always=$always")
            assertEquals(listOf(InfoKind.ACHIEVEMENTS, InfoKind.TIME) + details, tile(2, false), "always=$always")
            assertEquals(emptyList(), tile(3, false), "always=$always")
        }
        // Extra info off: nothing in either place.
        for (topStats in listOf(false, true)) {
            assertEquals(emptyList(), gridTileInfo(topStats, entryTileInfo(games, emptyMap(), now, GameMeta.NONE))(2))
            assertEquals(emptyList(), gameListHeaderLine(gameListInfo(MenuStyle.GRID, MenuOrientation.HORIZONTAL, emptyMap(), now, both.game, GameMeta.NONE), achievements = topStats))
        }
        // Every non-Grid style follows Layouts → Game info (both horizontal and vertical Carousel included).
        val meta = GameMeta(stored, always = true, shown = true)
        for (style in listOf(MenuStyle.CAROUSEL, MenuStyle.LIST, MenuStyle.MINIMAL, MenuStyle.BACKDROP)) {
            assertEquals(gameInfoFor(info, now, both.game, full = true, meta), gameListInfo(style, MenuOrientation.HORIZONTAL, info, now, both.game, meta))
        }
        assertEquals(gameInfoFor(info, now, both.game, full = true, meta), gameListInfo(MenuStyle.CAROUSEL, MenuOrientation.VERTICAL, info, now, both.game, meta))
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
        assertEquals(listOf("4 days ago, 17m 43s total"), line(played, achievements = true))
        assertEquals(listOf("4 days ago, 17m 43s total"), line(played, achievements = false))
        assertEquals(listOf("0 of 47", "Next: Mechanical Missiles"), line(set, achievements = true))
        assertEquals(listOf("Platform", "1991 · Sega"), line(set, achievements = false))
        // Signed out (no progress read) with Achievements picked: the details.
        assertEquals(listOf("Platform", "1991 · Sega"), line(emptyMap(), achievements = true))
    }
}
