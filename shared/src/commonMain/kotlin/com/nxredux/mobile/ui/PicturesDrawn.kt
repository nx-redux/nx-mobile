package com.nxredux.mobile.ui

import com.nxredux.mobile.settings.ConsoleArt
import com.nxredux.mobile.settings.GameListArt
import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.settings.MenuStyles

/**
 * A kind of picture a menu layout loads: decoded through the image loader, or an Android app's icon. The bundled marks,
 * console logos and tool glyphs are not among them: the resource library keeps those whatever is drawn.
 */
internal enum class PictureKind {
    /** The full-page picture behind a layout: a game's screenshot or abstract picture, a console's bg.png. */
    BACKGROUND,
    /** A game's box art (3D, 2D, wheel, mix) or the placeholder case's cover. */
    BOX_ART,
    /** A game's or a pinned tool's picture in a tile or card: its screenshot, resume frame or abstract picture. */
    TILE_ART,
    /** A console's controller. */
    CONTROLLER,
    /** An Android app's icon. */
    APP_ICON,
}

/** What a game list draws behind its body. */
internal enum class GameListBack { PLAIN, BACKDROP, LIST_ART }

/**
 * A game list's background in its [drawn] style ([MenuStyles.drawnGameListStyle]): a Carousel's, cards or cut-outs, is
 * the Backdrop picture while Layouts → [backdrop] is on, else plain; the List's List art; plain for the rest (the tiles
 * carry the art; Minimal none).
 */
internal fun gameListBack(drawn: MenuStyle, backdrop: Boolean): GameListBack = when (drawn) {
    MenuStyle.CAROUSEL, MenuStyle.BACKDROP -> if (backdrop) GameListBack.BACKDROP else GameListBack.PLAIN
    MenuStyle.LIST -> GameListBack.LIST_ART
    MenuStyle.GRID, MenuStyle.MINIMAL -> GameListBack.PLAIN
}

/** What a List's List art ([listArtShown]) can draw: a boxed kind falls back to the full-screen picture for a game without it. */
private fun listArtKinds(art: GameListArt): Set<PictureKind> = when (art) {
    GameListArt.SCREENSHOT -> setOf(PictureKind.BACKGROUND)
    GameListArt.MIX, GameListArt.BOX3D, GameListArt.BOX2D, GameListArt.WHEEL -> setOf(PictureKind.BOX_ART, PictureKind.BACKGROUND)
    GameListArt.NONE -> emptySet()
}

/** What a List or Carousel Consoles tab can draw by Layouts → Consoles background ([menuBackground], [gridTiles]). */
private fun consoleArtKinds(art: ConsoleArt): Set<PictureKind> = when (art) {
    ConsoleArt.CONTROLLER -> setOf(PictureKind.CONTROLLER)
    ConsoleArt.BACKGROUND -> setOf(PictureKind.BACKGROUND)
    ConsoleArt.NONE -> emptySet()
}

/**
 * The kinds of picture [category]'s tab can draw in [style] ([MenuCategory.GAMES]: every game list, which share one
 * layout, in its drawn style), with Layouts → Consoles background [consoleArt], List art [listArt] and the game lists'
 * Backdrop switch [backdrop]; empty for a layout of names and marks
 * alone (Minimal everywhere, a List with its art off, a Grid of logos). A main menu tab is never Backdrop; its arm is the
 * Carousel's body with a plain page, as the main menu draws it. Kids Mode's Apps tab draws its app tiles whatever the style.
 */
internal fun layoutDraws(
    category: MenuCategory, style: MenuStyle, consoleArt: ConsoleArt, listArt: GameListArt, backdrop: Boolean = true,
    homeListArt: GameListArt = listArt,
): Set<PictureKind> = when (category) {
    // Home's pinned tools draw their Android apps' icons (a tablet's dock does in every layout); List Home its game's picture by its own List art.
    MenuCategory.HOME -> when (style) {
        MenuStyle.LIST -> listArtKinds(homeListArt) + PictureKind.APP_ICON
        MenuStyle.GRID -> setOf(PictureKind.TILE_ART, PictureKind.APP_ICON)
        // By Home's own Art type and Backdrop: cards or cut-outs, the game's picture behind.
        MenuStyle.CAROUSEL, MenuStyle.BACKDROP -> setOf(PictureKind.TILE_ART, PictureKind.BOX_ART, PictureKind.BACKGROUND, PictureKind.APP_ICON)
        MenuStyle.MINIMAL -> setOf(PictureKind.APP_ICON)
    }
    MenuCategory.GAMES -> when (style) {
        MenuStyle.LIST -> listArtKinds(listArt)
        MenuStyle.GRID -> setOf(PictureKind.TILE_ART)
        MenuStyle.CAROUSEL -> setOfNotNull(PictureKind.TILE_ART, PictureKind.BACKGROUND.takeIf { backdrop })
        MenuStyle.BACKDROP -> setOfNotNull(PictureKind.BOX_ART, PictureKind.BACKGROUND.takeIf { backdrop })
        MenuStyle.MINIMAL -> emptySet()
    }
    MenuCategory.CONSOLES -> when (style) {
        MenuStyle.LIST, MenuStyle.CAROUSEL -> consoleArtKinds(consoleArt)
        MenuStyle.BACKDROP -> if (consoleArt == ConsoleArt.CONTROLLER) setOf(PictureKind.CONTROLLER) else emptySet()
        MenuStyle.GRID, MenuStyle.MINIMAL -> emptySet()
    }
    MenuCategory.COLLECTIONS -> if (style == MenuStyle.GRID) setOf(PictureKind.TILE_ART) else emptySet()   // a tile's first games
    MenuCategory.TOOLS -> when (style) {
        MenuStyle.GRID, MenuStyle.CAROUSEL, MenuStyle.BACKDROP -> setOf(PictureKind.APP_ICON)
        MenuStyle.LIST, MenuStyle.MINIMAL -> emptySet()
    }
    MenuCategory.APPS -> setOf(PictureKind.APP_ICON)
    MenuCategory.WIDGETS -> emptySet()   // no layout: its widgets draw themselves
}

/** [layoutDraws] for every tab, each in its own style from [styles], the game lists in [gameListStyle] with Backdrop [backdrop]. */
internal fun menuPictures(
    styles: Map<MenuCategory, MenuStyle>, gameListStyle: MenuStyle, consoleArt: ConsoleArt, listArt: GameListArt, backdrop: Boolean,
    homeListArt: GameListArt = listArt,
): Map<MenuCategory, Set<PictureKind>> = MenuCategory.entries.associateWith { c ->
    layoutDraws(c, if (c == MenuCategory.GAMES) gameListStyle else MenuStyles.styleOf(styles, c), consoleArt, listArt, backdrop, homeListArt)
}

/** What a change of layouts lets go of. */
internal enum class PictureRelease {
    NONE,
    /** The controllers alone: the only kind whose pictures can be told apart in the cache. */
    PADS,
    /** The image loader's whole memory cache: what is still on screen stays drawn by its painter. */
    ALL,
}

/**
 * What to release when the layouts go from drawing [before] to [after] ([menuPictures]): nothing while every tab still
 * draws every kind it drew (the cache's own eviction is enough), the controllers when they are all a tab stopped
 * drawing, else the image cache. App icons are not in that cache, so losing them releases nothing there.
 */
internal fun pictureRelease(before: Map<MenuCategory, Set<PictureKind>>, after: Map<MenuCategory, Set<PictureKind>>): PictureRelease {
    val lost = before.flatMap { (category, kinds) -> kinds - after[category].orEmpty() }.toSet() - PictureKind.APP_ICON
    return when {
        lost.isEmpty() -> PictureRelease.NONE
        lost == setOf(PictureKind.CONTROLLER) -> PictureRelease.PADS
        else -> PictureRelease.ALL
    }
}
