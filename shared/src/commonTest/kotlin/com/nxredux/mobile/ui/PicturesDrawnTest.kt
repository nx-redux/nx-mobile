package com.nxredux.mobile.ui

import com.nxredux.mobile.library.GameEntry
import com.nxredux.mobile.library.SystemFolder
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.settings.CarouselArt
import com.nxredux.mobile.settings.ConsoleArt
import com.nxredux.mobile.settings.GameListArt
import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.storage.ResumeInfo
import com.nxredux.mobile.ui.PictureKind.APP_ICON
import com.nxredux.mobile.ui.PictureKind.BACKGROUND
import com.nxredux.mobile.ui.PictureKind.BOX_ART
import com.nxredux.mobile.ui.PictureKind.CONTROLLER
import com.nxredux.mobile.ui.PictureKind.TILE_ART
import com.nxredux.mobile.ui.games.homePictures
import com.nxredux.mobile.ui.games.tilePictures
import com.nxredux.mobile.ui.layouts.HomeShelf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PicturesDrawnTest {
    // A library with every picture a row can carry: a console with its bg.png and a pad, a game with every kind of art,
    // an Android game with none, an Android app tool.
    private val md = SystemFolder("Sega Genesis", "MD", null, emptyList(), bgRef = ContentRef("bg.png"), folderName = "Sega Genesis (MD)")
    private val android = SystemFolder("Android", ANDROID_TAG, null, emptyList(), folderName = "Android ($ANDROID_TAG)", android = true)
    private val full = Listed(md, GameEntry(
        ContentRef("r"), "Sonic.md", "Sonic", boxartRef = ContentRef("box.png"), screenshotRef = ContentRef("shot.png"),
        box2dRef = ContentRef("box2d.png"), wheelRef = ContentRef("wheel.png"), mixRef = ContentRef("mix.png"),
        folder = ContentRef("f"), sourceId = "home", relativeDir = "Roms/Sega Genesis (MD)",
    ))
    private val app = Listed(android, GameEntry(ContentRef("a"), "com.game", "Game", folder = ContentRef("f"), sourceId = "android", relativeDir = ""))
    private val appTool = ToolRow(ToolKind.APP, "Browser", null, appId = "com.browser")
    private val settingsTool = ToolRow(ToolKind.SETTINGS, "Settings", null)

    private val rows: Map<MenuCategory, List<MainRow>> = mapOf(
        MenuCategory.HOME to listOf(
            MainRow.Continue(full, ResumeInfo(1, "frame.png")), MainRow.Pin(full), MainRow.Pin(app), MainRow.Shelf(full, HomeShelf.NEW),
            MainRow.PinnedTool(appTool), MainRow.PinnedTool(settingsTool), MainRow.PickAGame,
        ),
        MenuCategory.CONSOLES to listOf(MainRow.System(md), MainRow.System(android)),
        MenuCategory.COLLECTIONS to listOf(MainRow.Collection("Favourites", 3, listOf("file:///first.png"))),
        MenuCategory.TOOLS to listOf(MainRow.Tool(appTool), MainRow.Tool(settingsTool)),
        MenuCategory.APPS to listOf(MainRow.Tool(appTool)),
    )
    private val games = listOf(full, app)

    private fun shownKinds(s: ListArtShown): Set<PictureKind> = when (s) {
        is ListArtShown.Full -> if (s.url != null) setOf(BACKGROUND) else emptySet()
        is ListArtShown.Boxed -> setOfNotNull(BOX_ART, BACKGROUND.takeIf { s.fallback != null })
        ListArtShown.None -> emptySet()
    }

    private fun backgroundKinds(bg: MenuBackground, listArt: GameListArt): Set<PictureKind> = when (bg) {
        is MenuBackground.Picture, is MenuBackground.Backdrop -> setOf(BACKGROUND)
        is MenuBackground.Game -> shownKinds(listArtShown(bg.entry, listArt, portrait = false, bg.shot))
        is MenuBackground.Pad -> setOf(CONTROLLER)
        is MenuBackground.Logo, MenuBackground.Plain -> emptySet()
    }

    private fun tileKinds(t: GridTile): Set<PictureKind> = when (t) {
        is GridTile.Logo -> if (t.pad != null) setOf(CONTROLLER) else emptySet()
        is GridTile.Game -> if (t.screenshotUrl != null || t.abstractUrl != null) setOf(TILE_ART) else setOfNotNull(APP_ICON.takeIf { t.appId != null })
        is GridTile.Tool -> setOfNotNull(APP_ICON.takeIf { t.appId != null }, TILE_ART.takeIf { t.backgroundUrl != null })
        is GridTile.Collection -> emptySet()
    }

    private fun backdropKinds(g: BackdropGame): Set<PictureKind> =
        setOfNotNull(BOX_ART, APP_ICON.takeIf { g.screenshotUrl == null && g.abstractUrl == null && g.appId != null })

    /**
     * What a tab or the game lists draw over this library, from the deciders the pages draw by: the page background
     * ([menuBackground], [gameListBack], [listArtShown]) and the tiles each body builds ([gridTiles], [homeCarouselTiles],
     * [gameGridTiles], [backdropGames]). Which body a style picks mirrors the pages' `when`.
     */
    private fun drawn(category: MenuCategory, style: MenuStyle, consoleArt: ConsoleArt, listArt: GameListArt, backdrop: Boolean): Set<PictureKind> {
        if (category == MenuCategory.GAMES) {
            val back = games.flatMap { e ->
                when (gameListBack(style, backdrop)) {
                    GameListBack.PLAIN -> emptySet()
                    GameListBack.BACKDROP -> setOfNotNull(BACKGROUND.takeIf { gameBackground(e) != null })
                    GameListBack.LIST_ART -> shownKinds(listArtShown(e, listArt, portrait = false))
                }
            }
            val tiles = when (style) {
                MenuStyle.GRID -> gameGridTiles(games).flatMap(::tileKinds)
                MenuStyle.CAROUSEL -> CarouselArt.entries.filter { it.card }.flatMap { art -> gameGridTiles(games, art).flatMap(::tileKinds) }
                MenuStyle.BACKDROP -> CarouselArt.entries.filterNot { it.card }.flatMap { art -> backdropGames(games, art).flatMap(::backdropKinds) }
                MenuStyle.LIST, MenuStyle.MINIMAL -> emptyList()
            }
            return (back + tiles).toSet()
        }
        val tabRows = rows.getValue(category)
        if (category == MenuCategory.HOME && (style == MenuStyle.GRID || style == MenuStyle.CAROUSEL || style == MenuStyle.BACKDROP)) {
            // The Calm grid's and the Carousel's game tiles and cards ([homePictures]), the pinned tools' app icons; the
            // Carousel by Home's own Art type and Backdrop, its cut-outs and the game's picture behind too.
            val art = tabRows.mapNotNull { r ->
                val pics = if (r is MainRow.Continue) homePictures(r, portrait = false) else tilePictures(r, portrait = false)
                TILE_ART.takeIf { pics.urls.isNotEmpty() }
            } +
                if (style == MenuStyle.GRID) emptyList() else listOf(BOX_ART, BACKGROUND)
            return (art + tabRows.mapNotNull { r -> APP_ICON.takeIf { (r as? MainRow.PinnedTool)?.row?.appId != null } }).toSet()
        }
        if (category == MenuCategory.HOME && (style == MenuStyle.LIST || style == MenuStyle.MINIMAL)) {
            // List and Minimal Home: the pinned tools' app icons; List Home its page background too, by its List art ([menuBackground]).
            val pictures = if (style == MenuStyle.LIST) tabRows.flatMap { backgroundKinds(menuBackground(style, category, it, consoleArt), listArt) } else emptyList()
            return (pictures + tabRows.mapNotNull { r -> APP_ICON.takeIf { (r as? MainRow.PinnedTool)?.row?.appId != null } }).toSet()
        }
        if (category == MenuCategory.APPS) return tabRows.flatMap { r -> setOfNotNull(APP_ICON.takeIf { (r as? MainRow.Tool)?.row?.appId != null }) }.toSet()
        val back = tabRows.flatMap { backgroundKinds(menuBackground(style, category, it, consoleArt), listArt) }
        val tiles = when (style) {
            // A Grid's collection tile draws its first games' pictures ([MenuMarkCell]); the Carousel's its name.
            MenuStyle.GRID -> gridTiles(tabRows).flatMap { t -> if (t is GridTile.Collection && t.previews.isNotEmpty()) setOf(TILE_ART) else tileKinds(t) }
            MenuStyle.CAROUSEL, MenuStyle.BACKDROP -> gridTiles(tabRows, controllerArt = consoleArt == ConsoleArt.CONTROLLER).flatMap(::tileKinds)
            MenuStyle.LIST, MenuStyle.MINIMAL -> emptyList()
        }
        return (back + tiles).toSet()
    }

    // The rule agrees with the pages' deciders ([drawn]): every tab and the game lists, in every style, with every art setting.
    @Test fun every_layout_is_said_to_draw_what_its_page_draws() {
        for (category in MenuCategory.entries - MenuCategory.WIDGETS) for (style in MenuStyle.entries) for (consoleArt in ConsoleArt.entries) for (listArt in GameListArt.entries) for (backdrop in listOf(true, false)) {
            assertEquals(drawn(category, style, consoleArt, listArt, backdrop), layoutDraws(category, style, consoleArt, listArt, backdrop), "$category $style $consoleArt $listArt $backdrop")
        }
        for (style in MenuStyle.entries) assertEquals(emptySet(), layoutDraws(MenuCategory.WIDGETS, style, ConsoleArt.CONTROLLER, GameListArt.SCREENSHOT))   // no layout
    }

    // The Backdrop picture goes behind either drawing of a game list Carousel while Backdrop is on; off, the page is plain.
    @Test fun the_backdrop_picture_follows_the_switch_behind_cards_and_cut_outs() {
        assertEquals(GameListBack.BACKDROP, gameListBack(MenuStyle.CAROUSEL, true))
        assertEquals(GameListBack.BACKDROP, gameListBack(MenuStyle.BACKDROP, true))
        assertEquals(GameListBack.PLAIN, gameListBack(MenuStyle.CAROUSEL, false))
        assertEquals(GameListBack.PLAIN, gameListBack(MenuStyle.BACKDROP, false))
        for (backdrop in listOf(true, false)) {
            assertEquals(GameListBack.LIST_ART, gameListBack(MenuStyle.LIST, backdrop))
            assertEquals(GameListBack.PLAIN, gameListBack(MenuStyle.GRID, backdrop))
            assertEquals(GameListBack.PLAIN, gameListBack(MenuStyle.MINIMAL, backdrop))
        }
        assertEquals(setOf(TILE_ART, BACKGROUND), layoutDraws(MenuCategory.GAMES, MenuStyle.CAROUSEL, ConsoleArt.CONTROLLER, GameListArt.SCREENSHOT, backdrop = true))
        assertEquals(setOf(BOX_ART), layoutDraws(MenuCategory.GAMES, MenuStyle.BACKDROP, ConsoleArt.CONTROLLER, GameListArt.SCREENSHOT, backdrop = false))
    }

    // Minimal shows names alone on every tab but Apps and Home (its pinned tools' app icons) and on the game lists: no picture of
    // any kind, whatever the art settings say.
    @Test fun minimal_draws_no_picture_anywhere() {
        for (category in MenuCategory.entries - MenuCategory.APPS - MenuCategory.HOME) for (consoleArt in ConsoleArt.entries) for (listArt in GameListArt.entries) {
            assertEquals(emptySet(), layoutDraws(category, MenuStyle.MINIMAL, consoleArt, listArt), "$category $consoleArt $listArt")
        }
    }

    // A List with its art and background off, and a Grid of marks, draw none either.
    @Test fun a_list_without_art_and_a_grid_of_marks_draw_none() {
        assertEquals(emptySet(), layoutDraws(MenuCategory.CONSOLES, MenuStyle.LIST, ConsoleArt.NONE, GameListArt.SCREENSHOT))
        assertEquals(emptySet(), layoutDraws(MenuCategory.GAMES, MenuStyle.LIST, ConsoleArt.CONTROLLER, GameListArt.NONE))
        for (consoleArt in ConsoleArt.entries) assertEquals(emptySet(), layoutDraws(MenuCategory.CONSOLES, MenuStyle.GRID, consoleArt, GameListArt.SCREENSHOT))
        for (style in MenuStyle.entries - MenuStyle.GRID) assertEquals(emptySet(), layoutDraws(MenuCategory.COLLECTIONS, style, ConsoleArt.CONTROLLER, GameListArt.SCREENSHOT))
        assertEquals(setOf(TILE_ART), layoutDraws(MenuCategory.COLLECTIONS, MenuStyle.GRID, ConsoleArt.CONTROLLER, GameListArt.SCREENSHOT))   // a tile's first games
    }

    private fun menu(
        styles: Map<MenuCategory, MenuStyle> = emptyMap(), games: MenuStyle = MenuStyle.LIST,
        consoleArt: ConsoleArt = ConsoleArt.CONTROLLER, listArt: GameListArt = GameListArt.SCREENSHOT, backdrop: Boolean = true,
    ) = menuPictures(styles, games, consoleArt, listArt, backdrop)

    // Every tab is in the map, the game lists under the Games tab, each by its own style.
    @Test fun the_menu_maps_each_tab_by_its_own_style() {
        val m = menu(mapOf(MenuCategory.HOME to MenuStyle.MINIMAL, MenuCategory.CONSOLES to MenuStyle.CAROUSEL), games = MenuStyle.BACKDROP)
        assertEquals(MenuCategory.entries.toSet(), m.keys)
        assertEquals(setOf(APP_ICON), m.getValue(MenuCategory.HOME))   // Minimal Home: its pinned tools' app icons alone
        assertEquals(setOf(CONTROLLER), m.getValue(MenuCategory.CONSOLES))
        assertEquals(setOf(BACKGROUND, BOX_ART), m.getValue(MenuCategory.GAMES))
    }

    // Carousel to Minimal lets the pictures go; going back, or a change that keeps every kind, releases nothing.
    @Test fun only_a_layout_drawing_fewer_kinds_releases() {
        val carousel = menu(games = MenuStyle.BACKDROP)
        val minimal = menu(games = MenuStyle.MINIMAL)
        assertEquals(PictureRelease.ALL, pictureRelease(carousel, minimal))
        assertEquals(PictureRelease.NONE, pictureRelease(minimal, carousel))
        assertEquals(PictureRelease.NONE, pictureRelease(carousel, carousel))
        // Backdrop off drops the full-screen pictures; on again releases nothing.
        assertEquals(PictureRelease.ALL, pictureRelease(carousel, menu(games = MenuStyle.BACKDROP, backdrop = false)))
        assertEquals(PictureRelease.NONE, pictureRelease(menu(games = MenuStyle.BACKDROP, backdrop = false), carousel))
        // Carousel without Backdrop and Grid draw the same kind of tile picture: the cache's own eviction is enough.
        assertEquals(PictureRelease.NONE, pictureRelease(menu(games = MenuStyle.CAROUSEL, backdrop = false), menu(games = MenuStyle.GRID)))
        // A boxed List art still shows the screenshot where a game has no box: nothing lost; back to Screenshot drops the boxes.
        assertEquals(PictureRelease.NONE, pictureRelease(menu(listArt = GameListArt.SCREENSHOT), menu(listArt = GameListArt.BOX3D)))
        assertEquals(PictureRelease.ALL, pictureRelease(menu(listArt = GameListArt.BOX3D), menu(listArt = GameListArt.SCREENSHOT)))
        // A tab other than the one showing (Settings → Layouts): its pictures go too.
        assertEquals(PictureRelease.ALL, pictureRelease(menu(mapOf(MenuCategory.HOME to MenuStyle.GRID)), menu(mapOf(MenuCategory.HOME to MenuStyle.MINIMAL))))
    }

    // Only the controllers lost (Consoles List or Carousel to Grid or Minimal, or Consoles background off): only they go.
    @Test fun losing_only_the_controllers_releases_only_them() {
        val list = mapOf(MenuCategory.CONSOLES to MenuStyle.LIST)
        assertEquals(PictureRelease.PADS, pictureRelease(menu(list), menu(mapOf(MenuCategory.CONSOLES to MenuStyle.GRID))))
        assertEquals(PictureRelease.PADS, pictureRelease(menu(list), menu(list, consoleArt = ConsoleArt.NONE)))
        // Controller to Background swaps the pads for bg.png: the pads go, the backgrounds stay theirs.
        assertEquals(PictureRelease.PADS, pictureRelease(menu(list), menu(list, consoleArt = ConsoleArt.BACKGROUND)))
        assertTrue(pictureRelease(menu(list, consoleArt = ConsoleArt.BACKGROUND), menu(list)) == PictureRelease.ALL)
    }

    // App icons are not in the image cache: losing them alone clears nothing there, and beside the controllers only the pads go.
    @Test fun losing_only_app_icons_releases_nothing_from_the_image_cache() {
        val toolsGrid = mapOf(MenuCategory.TOOLS to MenuStyle.GRID)
        val toolsList = mapOf(MenuCategory.TOOLS to MenuStyle.LIST)
        assertEquals(PictureRelease.NONE, pictureRelease(menu(toolsGrid), menu(toolsList)))
        val withPads = toolsGrid + (MenuCategory.CONSOLES to MenuStyle.LIST)
        val without = toolsList + (MenuCategory.CONSOLES to MenuStyle.GRID)
        assertEquals(PictureRelease.PADS, pictureRelease(menu(withPads), menu(without)))
        // Home Grid to Minimal drops its cards too (TILE_ART): the cache goes.
        assertEquals(PictureRelease.ALL, pictureRelease(menu(mapOf(MenuCategory.HOME to MenuStyle.GRID)), menu(mapOf(MenuCategory.HOME to MenuStyle.MINIMAL))))
    }
}
