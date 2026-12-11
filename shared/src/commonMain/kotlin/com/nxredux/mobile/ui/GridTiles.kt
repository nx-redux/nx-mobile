package com.nxredux.mobile.ui

import com.nxredux.mobile.settings.CarouselArt
import com.nxredux.mobile.ui.nx.ConsolePad
import com.nxredux.mobile.ui.nx.consoleLogo
import com.nxredux.mobile.ui.nx.consolePad
import com.nxredux.mobile.ui.nx.toolIcon
import org.jetbrains.compose.resources.DrawableResource

/** What a Grid tile shows: a console's logo, a game's screenshot (or its abstract picture), a tool's icon and name, a collection's name. */
sealed interface GridTile {
    data class Logo(val res: DrawableResource?, val name: String, val count: Int? = null, val pad: ConsolePad? = null, val countLabel: String? = null) : GridTile     // null res: the name as a title tile; count: its games; pad: its controller (Carousel only); countLabel: the words in the count's place ([consoleDownloadPlay])
    /**
     * null urls: a plain title tile ([appId]: an Android game's, its app icon until the tile is measured); [heroShot]:
     * the picture is wide art, landscape art or a SteamGridDB hero ([tileArt]: wide tiles only); [abstractUrl]: its
     * generated picture ([abstractArtFor]), the tile's last fallback, drawn as a screenshot; [squareUrl]: its square
     * art, drawn first in any tile (none on a resume frame, which comes first).
     */
    data class Game(
        val screenshotUrl: String?, val title: String, val appId: String? = null, val heroShot: Boolean = false,
        val abstractUrl: String? = null,
        val resumeFrame: Boolean = false,   // the picture is Continue's resume frame: trimmed of its letterbox and zoomed, as Grid Home's card
        val badge: String? = null,   // a pill on its own row over the name ([GameEntry.badge])
        val squareUrl: String? = null,
        val plainUrl: String? = null,   // the real screenshot behind wide art ([shotArt]): a tall or unmeasured tile's
        val card: CardPictures? = null,   // a game list Carousel card: its art type's chain instead ([shownArt])
    ) : GridTile
    // appId: an Android app's, drawn with its own icon; backgroundUrl: abstract art ground (Carousel Home); name: the tool's
    // own, for a title (its [lines] may split a word: "Retro" over "Achievements").
    data class Tool(
        val icon: DrawableResource, val lines: List<String>, val appId: String? = null, val backgroundUrl: String? = null,
        val name: String = lines.joinToString(" "),
    ) : GridTile
    data class Collection(val name: String, val count: Int? = null, val previews: List<String> = emptyList()) : GridTile   // count: its games; null when unknown; previews: its first games' pictures
}

/**
 * Whether a game tile [width] x [height] dp shows no real art ([failed]: a card's urls that did not load): [tileArt]
 * without the abstract picture finds nothing (no screenshot, or a hero one in a tile that is not wide), so it draws its
 * abstract picture, an app icon or a title tile. Such a tile's caption always shows
 * ([com.nxredux.mobile.ui.nx.NxMenuTile]); one with real art shows it lit only.
 */
internal fun GridTile.Game.artLess(width: Float, height: Float, failed: Set<String> = emptySet()): Boolean =
    if (card != null) card.shown(failed) == null else tileArt(width, height, screenshotUrl, heroShot, square = squareUrl, plain = plainUrl) == null

/**
 * A game list Carousel card's pictures for its [art] type's chain ([cardArt]); [screenshot] is the real one, never the
 * wide art [shotArt] puts in its place, so Square and Landscape fall back to a frame of play.
 */
data class CardPictures(
    val art: CarouselArt, val square: String?, val landscape: String?, val hero: String?, val portrait: String?, val box2d: String?,
    val screenshot: String?,
) {
    /** The chain's picture, skipping [failed] urls; null when none is left. */
    fun shown(failed: Set<String> = emptySet()): TileArt? = cardArt(art, square, landscape, hero, portrait, box2d, screenshot, failed)
}

/**
 * What a game tile [width] x [height] dp draws: a card's chain ([CardPictures.shown]), else its own rule ([tileArt]);
 * either way last its abstract picture. [failed]: a card's urls that did not load.
 */
internal fun GridTile.Game.shownArt(width: Float, height: Float, failed: Set<String> = emptySet()): TileArt? =
    if (card != null) card.shown(failed) ?: abstractUrl?.let { TileArt(it, TileFit.CROP) }
    else tileArt(width, height, screenshotUrl, heroShot, abstractUrl, squareUrl, plainUrl)

/**
 * A tool's name as a tile shows it: "RetroAchievements" breaks as "Retro / Achievements" and "Cheats & Patches" as
 * "Cheats & / Patches", so neither runs to the tile's edges; the row keeps one line.
 */
internal fun toolDisplayLines(label: String): List<String> = when (label) {
    "RetroAchievements" -> listOf("Retro", "Achievements")
    "Cheats & Patches" -> listOf("Cheats &", "Patches")
    else -> listOf(label)
}

/** An Android game's app id (its file name), which its tile's icon is looked up by; null for a ROM. */
internal val Listed.appId: String? get() = game.fileName.takeIf { system.android }

/** A game list's tiles; with a card [art] type (a Carousel's), each a card of that type ([CardPictures]). */
internal fun gameGridTiles(entries: List<Listed>, art: CarouselArt? = null): List<GridTile.Game> =
    entries.map { e -> gameTile(e, e.shown).let { t -> if (art?.card == true) t.copy(card = cardPictures(e, art)) else t } }

/**
 * A landscape Grid tile's picture: the Carousel's Landscape card chain (landscape art, the hero, the real screenshot)
 * skipping [failed] urls, last the game's abstract picture.
 */
internal fun gridLandscapeArt(e: Listed, failed: Set<String> = emptySet()): TileArt =
    cardPictures(e, CarouselArt.LANDSCAPE).shown(failed) ?: TileArt(abstractArtFor(e), TileFit.CROP)

private fun cardPictures(e: Listed, art: CarouselArt) = e.game.let { g ->
    CardPictures(
        art, g.squareRef?.value, g.landscapeRef?.value, g.heroRef?.value, g.portraitRef?.value, g.box2dRef?.value,
        g.screenshotRef?.value?.takeUnless { g.heroShot },
    )
}

private fun gameTile(e: Listed, title: String, shot: String? = null) =
    GridTile.Game(
        shot ?: e.game.shotArt.url, title, e.appId, heroShot = shot == null && e.game.shotArt.hero, abstractUrl = abstractArtFor(e),
        resumeFrame = shot != null,   // a hidden save state's frame: trimmed and zoomed, as Continue's
        badge = e.game.badge, squareUrl = e.game.squareRef?.value.takeIf { shot == null },
        plainUrl = e.game.shotArt.plain.takeIf { shot == null && e.game.shotArt.hero },
    )

/**
 * A game's generated abstract picture ([abstractArtUrl], by its system's tag and its file name): every slot's last
 * fallback, after its real art (a tile's [tileArt], a background's [backgroundArt], the box chain's placeholder case,
 * Home's [continuePictures]). An Android game's is [abstractAppArtUrl] by its app id: seeded by [ANDROID_TAG] and the
 * app id (stable per app, so its shapes never match a ROM of the same name), in its launcher icon's colours with the
 * icon in the middle. Never art for fetching: the refs stay empty, so a game showing it still counts as missing.
 */
internal fun abstractArtFor(e: Listed): String =
    e.appId?.let(::abstractAppArtUrl) ?: abstractArtUrl(e.system.tag, e.game.fileName)

/** Continue's resume frame: the hidden save state's (Save & Quit's, [HomeShot]), else the resume slot's screenshot. */
internal fun continueFrame(row: MainRow.Continue): String? = row.shot ?: row.resume.previewPath

/**
 * Home's Continue card pictures (and the Game Switcher List's background), in fallback order (the next shows when one
 * fails to load): the [resumeFrame] (its hidden save state's frame, else the resume slot's: [continueFrame]), the
 * screenshot, and last the game's abstract picture ([abstractArtFor]); empty only for a game with none, which the card
 * draws as a title card. Wide art in the screenshot's place ([shotArt]) is left out when [portrait], as on every
 * portrait background ([backgroundArt]).
 */
internal fun continuePictures(resumeFrame: String?, e: Listed, portrait: Boolean = false): List<String> =
    listOfNotNull(resumeFrame, gameShotBackground(e, portrait), abstractArtFor(e)).distinct()

/** [backgroundArt] of [e]'s picture in the screenshot's place ([shotArt]). */
internal fun gameShotBackground(e: Listed, portrait: Boolean): String? =
    e.game.shotArt.let { backgroundArt(it.url, it.hero, portrait, it.plain) }

/**
 * The Backdrop layout's full-screen picture for [e], on any screen: [listShotBackground] (its hero, then its
 * screenshot), then its landscape art, last as it usually carries the game's logo; else its abstract picture
 * ([abstractBackgroundFor]: an Android game's without its icon), a box-only game's too (its real box stays in the box
 * slot). Wide art on a tall screen is drawn at [TALL_WIDE_ART_BIAS] ([isWideArt]).
 */
internal fun gameBackground(e: Listed): String? =
    listShotBackground(e) ?: e.game.landscapeRef?.value ?: abstractBackgroundFor(e)

/**
 * A game list's own picture for [e], made to sit behind it, on any screen: its hero ([GameEntry.heroRef]), then what
 * its screenshot slot holds. Never landscape art: its logo would sit under the List layout's names.
 */
internal fun listShotBackground(e: Listed): String? = e.game.let { g -> g.heroRef?.value ?: g.screenshotRef?.value }

/** The List layout's full-screen picture for [e]: [listShotBackground], else its abstract picture ([abstractBackgroundFor]). */
internal fun listBackground(e: Listed): String? = listShotBackground(e) ?: abstractBackgroundFor(e)

/**
 * [url] is [e]'s wide art (its hero, its landscape art, or a hero kept as its screenshot): on a background taller
 * than wide it fills the height at [TALL_WIDE_ART_BIAS], as a sliver of its middle would show nothing of it.
 */
internal fun isWideArt(e: Listed, url: String?): Boolean = url != null && e.game.let { g ->
    url == g.heroRef?.value || url == g.landscapeRef?.value || (g.heroShot && url == g.screenshotRef?.value)
}

/**
 * A game's abstract picture as a full-screen background ([gameBackground]): an Android game's without its icon
 * ([abstractAppArtUrl] icon = false: the same palette and shapes; the Backdrop cover already shows the icon, and a
 * centred icon reads oddly behind a list); a ROM's as [abstractArtFor].
 */
internal fun abstractBackgroundFor(e: Listed): String =
    e.appId?.let { abstractAppArtUrl(it, icon = false) } ?: abstractArtFor(e)

/** A pinned tool's abstract background art: an Android app's icon-palette art without the icon, else seeded by its pin key. */
internal fun toolAbstractArtUrl(row: ToolRow): String =
    row.appId?.let { abstractAppArtUrl(it, icon = false) } ?: abstractArtUrl("TOOL", row.pinKey)

/**
 * A merged console row (SFC + SUPA) takes the first logo any of its tags has, as [menuBackground] does, and counts the
 * games of all its systems ([consoleInfoLines]' number). [controllerArt]: a console also carries its controller
 * ([consolePad], the first of its tags' as the logo), which the Carousel draws behind the focused logo; Grid and Home
 * leave it off. [counts] false: no console or collection carries its game count (the top screen of two shows it).
 */
internal fun gridTiles(rows: List<MainRow>, controllerArt: Boolean = false, counts: Boolean = true): List<GridTile> = rows.map { r ->
    when (r) {
        is MainRow.System -> GridTile.Logo(
            r.systems.firstNotNullOfOrNull { consoleLogo(it.tag) }, r.system.displayName, r.systems.sumOf { it.gameCount }.takeIf { counts },
            pad = if (controllerArt) r.systems.firstNotNullOfOrNull { consolePad(it.tag) } else null,
            countLabel = consoleDownloadPlay(r).takeIf { counts },
        )
        // Home's pinned and shelf games: their hidden save state's frame (Save & Quit's) first, else their screenshot.
        is MainRow.Pin -> gameTile(r.entry, r.entry.game.shownName, r.shot)
        is MainRow.Shelf -> gameTile(r.entry, r.entry.game.shownName, r.shot)
        is MainRow.Collection -> GridTile.Collection(r.name, r.count.takeIf { counts }, r.previews)
        is MainRow.Tool -> GridTile.Tool(toolIcon(r.row.kind), toolDisplayLines(r.row.label), r.row.appId, name = r.row.label)
        is MainRow.PinnedTool -> GridTile.Tool(toolIcon(r.row.kind), toolDisplayLines(r.row.label), r.row.appId, name = r.row.label)
        is MainRow.Continue, MainRow.PickAGame, MainRow.MonthCard, MainRow.MostPlayedCard, MainRow.AllGames, is MainRow.MoreTools -> homeOnly(r)
    }
}

/**
 * [tiles] without their game counts: the Grid's reset identity, so a rescan that only changes counts neither snaps the
 * eased values nor drops a swipe's hold nor restarts the lit fade.
 */
internal fun gridTileIdentity(tiles: List<GridTile>): List<GridTile> = tiles.map { t ->
    when (t) {
        is GridTile.Logo -> if (t.count == null) t else t.copy(count = null, countLabel = null)
        is GridTile.Collection -> if (t.count == null) t else t.copy(count = null)
        is GridTile.Game, is GridTile.Tool -> t
    }
}

/** A row only the Home tab has: the Home screens draw it (List, Grid, Carousel), so no other tab's style body is ever handed one. */
internal fun homeOnly(row: MainRow): Nothing = error("${row::class.simpleName} is a Home row: the Home screens draw it")

/**
 * What a Backdrop game shows: its cut-out ([backdropBoxShown]: the Art type [art]'s chain over the 3D box art, the 2D
 * front [box2dUrl] in the case, the [portraitUrl] art, the [wheelUrl] and the [mixUrl]); null urls are drawn plain. [tag]: its system's, for the console
 * logo on the placeholder box of a game without box art. [appId]: an Android game's, whose placeholder box shows the
 * app icon when it has no screenshot. [abstractUrl]: its generated picture ([abstractArtFor]): the placeholder case's cover.
 */
data class BackdropGame(
    val boxartUrl: String?, val screenshotUrl: String?, val title: String, val tag: String? = null, val appId: String? = null,
    val box2dUrl: String? = null, val abstractUrl: String? = null,
    val wheelUrl: String? = null, val art: CarouselArt = CarouselArt.BOX3D, val portraitUrl: String? = null,
    val mixUrl: String? = null,
)

internal fun backdropGames(entries: List<Listed>, art: CarouselArt = CarouselArt.BOX3D): List<BackdropGame> =
    entries.map {
        BackdropGame(
            it.game.boxartRef?.value, it.game.shotArt.url, it.shown, it.system.tag, it.appId,
            box2dUrl = it.game.box2dRef?.value, abstractUrl = abstractArtFor(it),
            wheelUrl = it.game.wheelRef?.value, art = art, portraitUrl = it.game.portraitRef?.value,
            mixUrl = it.game.mixRef?.value,
        )
    }

