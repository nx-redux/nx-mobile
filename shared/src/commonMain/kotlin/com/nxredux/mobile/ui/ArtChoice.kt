package com.nxredux.mobile.ui

import com.nxredux.mobile.library.GameEntry
import com.nxredux.mobile.scraper.ArtChain
import com.nxredux.mobile.scraper.ArtSlot
import com.nxredux.mobile.settings.AppSettings
import com.nxredux.mobile.settings.BackdropArt
import com.nxredux.mobile.settings.CarouselArt
import com.nxredux.mobile.settings.GameListArt
import com.nxredux.mobile.settings.GridArt
import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.settings.MenuStyles
import com.nxredux.mobile.settings.SwitcherLayout
import com.nxredux.mobile.storage.GamePath

/**
 * What a game's box slot draws: the 3D box art (or portrait art, drawn the same way: fitted whole over its shadow, as a
 * cover that is its own shape), a flat 2D cover in the case, a wheel fitted whole, or the placeholder case.
 */
sealed interface BoxShown {
    data class Art3d(val url: String) : BoxShown
    data class Cover(val url: String) : BoxShown
    /** A picture drawn whole, fitted in the slot, never cut into a case and with no shadow. */
    sealed interface Fitted : BoxShown { val url: String }
    /** A wheel (logo). */
    data class Wheel(override val url: String) : Fitted
    /** A Mix picture (a composed cut-out). */
    data class Mix(override val url: String) : Fitted
    data object Placeholder : BoxShown
}

/**
 * The box chain: the [prefer]red kind (Layouts → Art type) first, then the 3D box art, the 2D box (drawn in the
 * case), the [portrait] art (a 2:3 cover, drawn as the 3D box art is: never cut into the case) and the wheel (fitted
 * whole); none of them, the placeholder. Never the screenshot. [failed]: urls that did not load, skipped so a broken
 * file falls to the next link, never a hole.
 */
internal fun boxShown(
    prefer: BackdropArt, boxart: String?, box2d: String?, wheel: String?, failed: Set<String> = emptySet(), portrait: String? = null,
): BoxShown {
    fun ok(url: String?) = url?.takeIf { it !in failed }
    val art3d = ok(boxart)?.let { BoxShown.Art3d(it) }
    val cover = ok(box2d)?.let { BoxShown.Cover(it) }
    val tall = ok(portrait)?.let { BoxShown.Art3d(it) }
    val logo = ok(wheel)?.let { BoxShown.Wheel(it) }
    val first = when (prefer) {
        BackdropArt.BOX3D -> art3d
        BackdropArt.BOX2D -> cover
        BackdropArt.WHEEL -> logo
    }
    return first ?: art3d ?: cover ?: tall ?: logo ?: BoxShown.Placeholder
}

/**
 * A cut-out [art] type's chain (a card type has none: [cardArt]): the type's own picture, then art of the same shape,
 * as in the Art type's fallback table. Portrait art draws as the 3D box art does. Mix never falls to the wheel.
 * [failed]: urls that did not load, skipped so a broken file falls to the next link.
 */
internal fun cutOutShown(
    art: CarouselArt, boxart: String?, box2d: String?, wheel: String?, mix: String?, portrait: String?, failed: Set<String> = emptySet(),
): BoxShown {
    fun ok(url: String?) = url?.takeIf { it !in failed }
    val art3d = ok(boxart)?.let { BoxShown.Art3d(it) }
    val cover = ok(box2d)?.let { BoxShown.Cover(it) }
    val tall = ok(portrait)?.let { BoxShown.Art3d(it) }
    val logo = ok(wheel)?.let { BoxShown.Wheel(it) }
    val composed = ok(mix)?.let { BoxShown.Mix(it) }
    val chain = when (art) {
        CarouselArt.BOX2D -> listOf(cover, art3d, tall, logo)
        CarouselArt.WHEEL -> listOf(logo, art3d, cover, tall)
        CarouselArt.MIX -> listOf(composed, art3d, cover, tall)
        else -> listOf(art3d, cover, tall, logo)
    }
    return chain.firstNotNullOfOrNull { it } ?: BoxShown.Placeholder
}

/**
 * A card [art] type's picture (a cut-out type has none: [cutOutShown]), or null for the placeholder: Square, then
 * the 2D box, then the screenshot; Landscape, then the hero, then the screenshot; Portrait, then the 2D box, then the
 * screenshot. Landscape art is [TileFit.HERO]; a hero, far wider than a Landscape card, is centre-cropped so both its
 * ends lose the same. [failed]: urls that did not load, skipped as [cutOutShown] skips them.
 */
internal fun cardArt(
    art: CarouselArt, square: String?, landscape: String?, hero: String?, portrait: String?, box2d: String?, screenshot: String?,
    failed: Set<String> = emptySet(),
): TileArt? {
    fun crop(url: String?) = url?.takeIf { it !in failed }?.let { TileArt(it, TileFit.CROP) }
    fun wide(url: String?) = url?.takeIf { it !in failed }?.let { TileArt(it, TileFit.HERO) }
    return when (art) {
        CarouselArt.SQUARE -> crop(square) ?: crop(box2d) ?: crop(screenshot)
        CarouselArt.LANDSCAPE -> wide(landscape) ?: crop(hero) ?: crop(screenshot)
        CarouselArt.PORTRAIT -> crop(portrait) ?: crop(box2d) ?: crop(screenshot)
        else -> null
    }
}

/**
 * The game panel's header picture (the launcher hands it to the game screen): the [boxShown] chain's picture, else
 * [androidShot] (an Android game's screenshot, passed only for one: its single stored picture); null draws the console
 * logo. A ROM's screenshot is never the header.
 */
internal fun panelArt(
    prefer: BackdropArt, boxart: String?, box2d: String?, wheel: String?, androidShot: String? = null, portrait: String? = null,
): String? =
    when (val shown = boxShown(prefer, boxart, box2d, wheel, portrait = portrait)) {
        is BoxShown.Art3d -> shown.url
        is BoxShown.Cover -> shown.url
        is BoxShown.Fitted -> shown.url
        BoxShown.Placeholder -> androidShot
    }

/**
 * An Android game's screenshot (its single stored picture), its box and header's last fallback ([panelArt]'s
 * androidShot); null for a ROM, whose screenshot is never a box or the header.
 */
internal val GameEntry.androidShot: String? get() = screenshotRef?.value?.takeIf { sourceId == GamePath.ANDROID }

/** [panelArt] for [game]: its boxes, portrait art and wheel by [prefer], else its [androidShot]. */
internal fun panelArt(prefer: BackdropArt, game: GameEntry): String? =
    panelArt(prefer, game.boxartRef?.value, game.box2dRef?.value, game.wheelRef?.value, game.androidShot, game.portraitRef?.value)

/**
 * A game's picture where a screenshot is drawn ([shotArt]): its [url], whether it is wide art drawn as a [hero], and
 * the real screenshot ([plain]) for a place that cannot draw wide art (a tall tile, a portrait background).
 */
data class ShotArt(val url: String?, val hero: Boolean, val plain: String? = null)

/**
 * What [GameEntry] draws where a screenshot goes (tiles, the Details banner, backgrounds): its landscape art as a hero,
 * as SteamGridDB's is made to be shown and a screenshot is only a frame of play; else its real screenshot; else a
 * SteamGridDB hero saved as the screenshot ([GameEntry.heroShot]); else none.
 */
internal val GameEntry.shotArt: ShotArt get() {
    val shot = screenshotRef?.value
    val real = shot?.takeUnless { heroShot }
    val landscape = landscapeRef?.value
    return when {
        landscape != null -> ShotArt(landscape, hero = true, plain = real)
        real != null -> ShotArt(real, hero = false, plain = real)
        else -> ShotArt(shot, heroShot)
    }
}

/**
 * Where wide art (a hero, landscape art) sits on a background taller than wide ([isWideArt]): its full height shown,
 * placed at this horizontal bias (-1 its left edge, 1 its right edge with the left cropped), as a [TileFit.HERO] tile
 * anchors it where its subject usually is. Every such background reads this one value.
 */
internal const val TALL_WIDE_ART_BIAS = 1f

/**
 * A full-screen background: the game's screenshot only (no grid stand-in), or wide art in its place ([shotArt]). Wide
 * art ([heroShot]) is never on a [portrait] background, which then takes the real screenshot ([plain]) or the plain one.
 */
internal fun backgroundArt(screenshot: String?, heroShot: Boolean, portrait: Boolean, plain: String? = null): String? =
    if (heroShot && portrait) plain else screenshot

/**
 * How a tile draws its picture: [CROP] scales it to fill and centre-crops (a screenshot, the abstract art); [HERO]
 * scales wide art (landscape art, a SteamGridDB hero) to the tile's full height (no top or bottom cut) and anchors it
 * right, where its subject usually is, the left part running off the tile.
 */
enum class TileFit { CROP, HERO }

/** A tile's picture: its [url] and how it fills the tile ([fit]). */
data class TileArt(val url: String, val fit: TileFit)

/**
 * A Grid, Carousel or Home pin game tile's picture: its [square] art in any tile, else the screenshot (never a box);
 * wide art in its place ([heroShot], [shotArt]) drawn [TileFit.HERO] in a [width] x [height] tile wider than tall,
 * and in a taller or square one the real screenshot behind it ([plain]); last, the game's generated [abstract]
 * picture, so a tile is never a plain title tile. An unmeasured tile (0 x 0) takes only square art or a plain screenshot. The Home Continue card has its own
 * chain ([continuePictures]); RetroAchievements and Game Time stay screenshot-only.
 */
internal fun tileArt(
    width: Float, height: Float, screenshot: String?, heroShot: Boolean, abstract: String? = null, square: String? = null,
    plain: String? = null,
): TileArt? {
    if (square != null) return TileArt(square, TileFit.CROP)
    if (screenshot != null && !heroShot) return TileArt(screenshot, TileFit.CROP)
    if (width <= 0f || height <= 0f) return plain?.let { TileArt(it, TileFit.CROP) }
    if (screenshot != null && width > height) return TileArt(screenshot, TileFit.HERO)
    return (plain ?: abstract)?.let { TileArt(it, TileFit.CROP) }
}

/** A Backdrop row's box: [cutOutShown] by the Art type ([BackdropGame.art]); [failed]: files that did not load. */
internal fun backdropBoxShown(game: BackdropGame, failed: Set<String> = emptySet()): BoxShown =
    cutOutShown(game.art, game.boxartUrl, game.box2dUrl, game.wheelUrl, game.mixUrl, game.portraitUrl, failed)

/**
 * The artwork fallback chains relevant to the active [screen] and layout [settings] for background browse fetching:
 * empty for layouts that draw no game artwork (Minimal, List with art off), so only game details are fetched there.
 */
internal fun browseArtChains(screen: Screen, settings: AppSettings): List<ArtChain> = when (screen) {
    is Screen.Games -> styleBrowseChains(
        settings.gameListStyle, settings.gameListArt, settings.gameListGridArt, settings.carouselArt, settings.gameListBackdrop,
    )
    is Screen.Systems -> styleBrowseChains(
        MenuStyles.styleOf(settings.menuStyles, MenuCategory.HOME), settings.homeListArt, settings.homeGridArt,
        settings.homeCarouselArt, settings.homeCarouselBackdrop,
    )
    is Screen.Switcher -> when (settings.switcherLayout) {
        SwitcherLayout.LIST -> listOf(ArtChain(listOf(ArtSlot.SCREENSHOT), satisfiedBy = setOf(ArtSlot.HERO)))
        SwitcherLayout.FULL -> listOf(
            boxBrowseChain(settings.boxKind),
            ArtChain(listOf(ArtSlot.SCREENSHOT), satisfiedBy = setOf(ArtSlot.HERO, ArtSlot.LANDSCAPE)),
        )
    }
    else -> emptyList()
}

internal fun styleBrowseChains(
    style: MenuStyle, listArt: GameListArt, gridArt: GridArt, carouselArt: CarouselArt, backdrop: Boolean,
): List<ArtChain> = when (style) {
    MenuStyle.MINIMAL -> emptyList()
    MenuStyle.LIST -> listBrowseChains(listArt)
    MenuStyle.GRID -> gridBrowseChains(gridArt)
    MenuStyle.CAROUSEL, MenuStyle.BACKDROP -> carouselBrowseChains(carouselArt, backdrop)
}

internal fun listBrowseChains(art: GameListArt): List<ArtChain> = when (art) {
    GameListArt.NONE -> emptyList()
    GameListArt.SCREENSHOT -> listOf(ArtChain(listOf(ArtSlot.SCREENSHOT), satisfiedBy = setOf(ArtSlot.HERO)))
    GameListArt.BOX3D -> listOf(ArtChain(listOf(ArtSlot.BOX_3D, ArtSlot.BOX_2D, ArtSlot.WHEEL, ArtSlot.SCREENSHOT)))
    GameListArt.BOX2D -> listOf(ArtChain(listOf(ArtSlot.BOX_2D, ArtSlot.BOX_3D, ArtSlot.WHEEL, ArtSlot.SCREENSHOT)))
    GameListArt.WHEEL -> listOf(ArtChain(listOf(ArtSlot.WHEEL, ArtSlot.BOX_3D, ArtSlot.BOX_2D, ArtSlot.SCREENSHOT)))
    GameListArt.MIX -> listOf(ArtChain(listOf(ArtSlot.MIX, ArtSlot.SCREENSHOT)))
}

internal fun gridBrowseChains(art: GridArt): List<ArtChain> = when (art) {
    GridArt.SQUARE -> listOf(ArtChain(listOf(ArtSlot.SQUARE, ArtSlot.BOX_2D, ArtSlot.SCREENSHOT)))
    GridArt.LANDSCAPE -> listOf(ArtChain(listOf(ArtSlot.LANDSCAPE, ArtSlot.HERO, ArtSlot.SCREENSHOT)))
}

internal fun carouselBrowseChains(art: CarouselArt, backdrop: Boolean): List<ArtChain> {
    val main = when (art) {
        CarouselArt.SQUARE -> ArtChain(listOf(ArtSlot.SQUARE, ArtSlot.BOX_2D, ArtSlot.SCREENSHOT))
        CarouselArt.PORTRAIT -> ArtChain(listOf(ArtSlot.PORTRAIT, ArtSlot.BOX_2D, ArtSlot.SCREENSHOT))
        CarouselArt.LANDSCAPE -> ArtChain(listOf(ArtSlot.LANDSCAPE, ArtSlot.HERO, ArtSlot.SCREENSHOT))
        CarouselArt.BOX3D -> ArtChain(listOf(ArtSlot.BOX_3D, ArtSlot.BOX_2D, ArtSlot.PORTRAIT, ArtSlot.WHEEL))
        CarouselArt.BOX2D -> ArtChain(listOf(ArtSlot.BOX_2D, ArtSlot.BOX_3D, ArtSlot.PORTRAIT, ArtSlot.WHEEL))
        CarouselArt.WHEEL -> ArtChain(listOf(ArtSlot.WHEEL, ArtSlot.BOX_3D, ArtSlot.BOX_2D, ArtSlot.PORTRAIT))
        CarouselArt.MIX -> ArtChain(listOf(ArtSlot.MIX, ArtSlot.BOX_3D, ArtSlot.BOX_2D, ArtSlot.PORTRAIT))
    }
    val back = if (!art.card && backdrop) ArtChain(listOf(ArtSlot.SCREENSHOT), satisfiedBy = setOf(ArtSlot.HERO, ArtSlot.LANDSCAPE)) else null
    return listOfNotNull(main, back)
}

private fun boxBrowseChain(prefer: BackdropArt): ArtChain = when (prefer) {
    BackdropArt.BOX3D -> ArtChain(listOf(ArtSlot.BOX_3D, ArtSlot.BOX_2D, ArtSlot.PORTRAIT, ArtSlot.WHEEL))
    BackdropArt.BOX2D -> ArtChain(listOf(ArtSlot.BOX_2D, ArtSlot.BOX_3D, ArtSlot.PORTRAIT, ArtSlot.WHEEL))
    BackdropArt.WHEEL -> ArtChain(listOf(ArtSlot.WHEEL, ArtSlot.BOX_3D, ArtSlot.BOX_2D, ArtSlot.PORTRAIT))
}
