package com.nxredux.mobile.ui.games

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.transformations
import com.nxredux.mobile.storage.FileRefs
import com.nxredux.mobile.ui.HomeMonthCell
import com.nxredux.mobile.ui.HomeStrip
import com.nxredux.mobile.ui.Listed
import com.nxredux.mobile.ui.MainRow
import com.nxredux.mobile.ui.TALL_WIDE_ART_BIAS
import com.nxredux.mobile.ui.abstractArtFor
import com.nxredux.mobile.ui.components.InView
import com.nxredux.mobile.ui.components.KeepUntilLoaded
import com.nxredux.mobile.ui.components.NX_TILE_SHAPE
import com.nxredux.mobile.ui.components.ditheredVerticalGradient
import com.nxredux.mobile.ui.components.nxTileFrame
import com.nxredux.mobile.ui.components.nxTileGround
import com.nxredux.mobile.ui.consolesLabel
import com.nxredux.mobile.ui.continueFrame
import com.nxredux.mobile.ui.continuePictures
import com.nxredux.mobile.ui.gameShotBackground
import com.nxredux.mobile.ui.gamesLabel
import com.nxredux.mobile.ui.homeMonthAchievements
import com.nxredux.mobile.ui.layouts.ArtTint
import com.nxredux.mobile.ui.layouts.HOME_CONTINUE_PIVOT_X
import com.nxredux.mobile.ui.layouts.HOME_CONTINUE_PIVOT_Y
import com.nxredux.mobile.ui.layouts.HOME_CONTINUE_ZOOM
import com.nxredux.mobile.ui.layouts.HomeMonthGrid
import com.nxredux.mobile.ui.layouts.homeArt
import com.nxredux.mobile.ui.layouts.rememberArtFade
import com.nxredux.mobile.ui.theme.LocalNxColors
import com.nxredux.mobile.ui.theme.LocalNxFont
import com.nxredux.mobile.ui.theme.NxTextSizes

/**
 * A Home picture's sources in fallback order ([urls]), the one that is a save's frame to trim and zoom ([trimmed]), and
 * those that are wide art on a tall screen, filling its height at [TALL_WIDE_ART_BIAS] ([tallWide]).
 */
data class HomePictures(val urls: List<String>, val trimmed: String?, val tallWide: Set<String> = emptySet())

internal fun homePictures(row: MainRow.Continue, portrait: Boolean): HomePictures =
    continueFrame(row).let { HomePictures(continuePictures(it, row.entry, portrait), it) }

internal fun gamePictures(e: Listed, shot: String?, portrait: Boolean): HomePictures =
    HomePictures(listOfNotNull(shot, gameShotBackground(e, portrait), abstractArtFor(e)).distinct(), shot)

internal fun tilePictures(row: MainRow, portrait: Boolean): HomePictures = when (row) {
    is MainRow.Pin -> gameTilePictures(row.entry, row.shot, portrait)
    is MainRow.Shelf -> gameTilePictures(row.entry, row.shot, portrait)
    else -> HomePictures(emptyList(), null)
}

/** [gamePictures] with [e]'s square art and 2D box art after the save frame [shot]: made for square tiles. */
internal fun gameTilePictures(e: Listed, shot: String?, portrait: Boolean): HomePictures =
    HomePictures(listOfNotNull(shot, e.game.squareRef?.value, e.game.box2dRef?.value, gameShotBackground(e, portrait), abstractArtFor(e)).distinct(), shot)

private const val PICTURE_BIAS = -0.2f   // framed at 40% from the top, as Continue's

/**
 * [pictures] cropped to the box, the next one shown when one will not load; a save's frame trimmed and zoomed, its
 * last version kept under a new one until that has loaded ([KeepUntilLoaded]).
 * [colorFilter] tints the picture as it draws ([rememberArtFade]).
 */
@Composable
internal fun HomePicture(pictures: HomePictures, modifier: Modifier = Modifier, colorFilter: ColorFilter? = null) {
    val failed = remember(pictures) { mutableIntStateOf(0) }
    val url = pictures.urls.getOrNull(failed.intValue) ?: return
    val context = LocalPlatformContext.current
    // The save's frame by its file: the version kept under a new one is the frame too, trimmed and zoomed alike.
    val frameFile = pictures.trimmed?.let(FileRefs::unversioned)
    InView {
        // By file: a save's frame written again keeps its last version under the new one until that has loaded, and
        // another game's picture never stands in for this one.
        key(FileRefs.unversioned(url)) {
            KeepUntilLoaded(url) { shown, done ->
                val frame = FileRefs.unversioned(shown) == frameFile
                val model: Any = remember(shown, frame, context) {
                    if (frame) ImageRequest.Builder(context).data(shown).transformations(homeCoverTrim()).memoryCacheKey("$shown#trim").build() else shown
                }
                AsyncImage(
                    model, null, contentScale = ContentScale.Crop,
                    alignment = if (shown in pictures.tallWide) BiasAlignment(TALL_WIDE_ART_BIAS, 0f) else BiasAlignment(0f, PICTURE_BIAS),
                    modifier = modifier.then(
                        if (frame) Modifier.graphicsLayer {
                            scaleX = HOME_CONTINUE_ZOOM; scaleY = HOME_CONTINUE_ZOOM
                            transformOrigin = TransformOrigin(HOME_CONTINUE_PIVOT_X, HOME_CONTINUE_PIVOT_Y)
                        } else Modifier,
                    ),
                    onSuccess = { done() },
                    onError = { done(); if (shown == url) failed.intValue++ }, colorFilter = colorFilter,
                )
            }
        }
    }
}

/** A game's tile: its picture alone (the name is in the top block), at [tint], the hairline or the ring ([nxTileFrame]). */
@Composable
internal fun HomeGameTile(pictures: HomePictures, selected: Boolean, tint: ArtTint, instant: Boolean, modifier: Modifier = Modifier) {
    Box(modifier.nxTileFrame(selected)) {
        Box(Modifier.fillMaxSize().nxTileGround()) {
            val fade = rememberArtFade(tint, instant)
            HomePicture(pictures, Modifier.fillMaxSize().then(fade.layer), fade.filter)
        }
    }
}

private const val CARD_FADE_SHARE = 0.55f

/** A landscape card (Art type Landscape). */
private fun wideCard(w: Dp, h: Dp): Boolean = w > h * 1.4f

/** A card whose main line takes the small step: a narrow one, or a landscape one, low and with the day grid beside its time. */
private fun smallCard(w: Dp, h: Dp): Boolean = w < 150.dp || wideCard(w, h)

/** Where a landscape card's day grid may start: past "12 achievements" at [NxTextSizes.cardSmall]. */
private val WIDE_GRID_START = 108.dp
/** The smallest day cell that still reads as a day; a card too narrow for it lets the grid start sooner. */
private val WIDE_GRID_MIN_CELL = 4.5.dp
/** The lowest card with room for a name of two lines between its label and its time. */
private val TWO_LINE_CARD_MIN_H = 80.dp

/** A card's label at its top ([title]), small and grey. */
@Composable
private fun CardLabel(title: String, modifier: Modifier = Modifier) = Text(
    title, color = LocalNxColors.current.hint, fontFamily = LocalNxFont.current, fontWeight = FontWeight.SemiBold,
    fontSize = NxTextSizes.cardSmall, lineHeight = 14.sp, maxLines = 1, modifier = modifier,
)

/** The cards' bottom fade: black at the foot to clear [CARD_FADE_SHARE] up, so the text over it reads. */
@Composable
private fun CardFade(modifier: Modifier) {
    val ground = LocalNxColors.current.background
    // role: the card fade's clear end, then 85% partway, then the ground at the foot
    val stops = listOf(0f to ground.copy(alpha = 0f), 0.55f to ground.copy(alpha = 0.85f), 1f to ground)
    Box(modifier.fillMaxWidth().fillMaxHeight(CARD_FADE_SHARE).drawWithCache { onDrawBehind(ditheredVerticalGradient(stops, 0f, size.height)) })
}

private val CARD_ART_TOP = 26.dp
private val CARD_TOP_FADE = 28.dp

/** A picture card's top fade: the ground under the label band melting into the picture, so it has no hard top edge. */
@Composable
private fun CardTopFade() {
    val ground = LocalNxColors.current.background
    // role: the card top fade: the ground, 60% partway, then clear
    val stops = listOf(0f to ground, 0.45f to ground.copy(alpha = 0.6f), 1f to ground.copy(alpha = 0f))
    Box(Modifier.padding(top = CARD_ART_TOP).fillMaxWidth().height(CARD_TOP_FADE).drawWithCache { onDrawBehind(ditheredVerticalGradient(stops, 0f, size.height)) })
}

/**
 * This month: its label at the top, the month's day grid as the background (7 a row), a bottom fade under the play
 * time and the achievements; on a landscape card the grid on the right beside them instead. Selected, the played days
 * take the accent. Never greyed.
 */
@Composable
internal fun HomeMonthCard(strip: HomeStrip, cells: List<HomeMonthCell>, selected: Boolean, modifier: Modifier = Modifier) {
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    BoxWithConstraints(modifier.nxTileFrame(selected).clip(NX_TILE_SHAPE).background(colors.background)) {
        val small = smallCard(maxWidth, maxHeight)
        val pad = 10.dp
        val gap = 3.dp
        val wide = wideCard(maxWidth, maxHeight)
        if (wide) {
            val byHeight = (maxHeight - CARD_ART_TOP - pad - gap * 4) / 5
            val byWidth = (maxWidth - WIDE_GRID_START - pad - gap * 6) / 7
            val cell = minOf(byHeight, maxOf(byWidth, WIDE_GRID_MIN_CELL))
            HomeMonthGrid(cells, selected, cell, gap, Modifier.align(Alignment.CenterEnd).padding(end = pad).width(cell * 7 + gap * 6).height(cell * 5 + gap * 4))
        } else {
            val cell = (maxWidth - pad * 2 - gap * 6) / 7
            HomeMonthGrid(cells, selected, cell, gap, Modifier.padding(start = pad, top = 28.dp).fillMaxSize())
            CardFade(Modifier.align(Alignment.BottomCenter))
        }
        CardLabel("This month", Modifier.padding(start = pad, top = pad))
        val figure = NxTextSizes.cardFigure(small)
        Column(Modifier.align(Alignment.BottomStart).padding(pad)) {
            Text(strip.played, color = colors.listText, fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = figure, lineHeight = NxTextSizes.line(figure), maxLines = 1, overflow = TextOverflow.Ellipsis)
            homeMonthAchievements(strip)?.let {
                Text(it, color = colors.hint, fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = NxTextSizes.cardSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/**
 * Most played this month: the label band at the top, the game's picture through the middle (greyed with its row),
 * a bottom fade under its [name] (two lines at most, one on a low card) and its [time] this month. No [name], where
 * the page says it ([homeMostPlayedCardName]): the time at the other cards' figure size.
 */
@Composable
internal fun HomeMostPlayedCard(name: String?, time: String?, pictures: HomePictures, selected: Boolean, tint: ArtTint, instant: Boolean, modifier: Modifier = Modifier) {
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    BoxWithConstraints(modifier.nxTileFrame(selected).clip(NX_TILE_SHAPE).background(colors.background)) {
        val small = smallCard(maxWidth, maxHeight)
        val fade = rememberArtFade(tint, instant)
        HomePicture(pictures, Modifier.padding(top = CARD_ART_TOP).fillMaxSize().then(fade.layer), fade.filter)
        CardTopFade()
        CardFade(Modifier.align(Alignment.BottomCenter))
        CardLabel("Most played", Modifier.padding(start = 10.dp, top = 8.dp))
        val title = NxTextSizes.cardTitle(small)
        val lines = if (maxHeight < TWO_LINE_CARD_MIN_H) 1 else 2
        Column(Modifier.align(Alignment.BottomStart).padding(10.dp)) {
            if (name == null) {
                val figure = NxTextSizes.cardFigure(small)
                time?.let { Text(it, color = colors.listText, fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = figure, lineHeight = NxTextSizes.line(figure), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                return@Column
            }
            Text(name, color = colors.listText, fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = title, lineHeight = NxTextSizes.line(title), maxLines = lines, overflow = TextOverflow.Ellipsis)
            time?.let { Text(it, color = colors.hint, fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = NxTextSizes.cardSmall, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
    }
}

/**
 * All games (Carousel): four library pictures as a 2 × 2 mosaic, 3 dp of black between them (greyed with the row), the
 * label band, then the big [count] and "[consoles] consoles" over a bottom fade.
 */
@Composable
internal fun HomeAllGamesCard(count: Int, consoles: Int, pictures: List<HomePictures>, selected: Boolean, tint: ArtTint, instant: Boolean, modifier: Modifier = Modifier) {
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    BoxWithConstraints(modifier.nxTileFrame(selected).clip(NX_TILE_SHAPE).background(colors.background)) {
        val figure = NxTextSizes.cardFigure(smallCard(maxWidth, maxHeight))
        Column(Modifier.fillMaxSize().padding(top = CARD_ART_TOP).homeArt(tint, instant), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            for (r in 0 until 2) Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                for (c in 0 until 2) Box(Modifier.weight(1f).fillMaxHeight().background(colors.modalPanel)) {
                    pictures.getOrNull(r * 2 + c)?.let { HomePicture(it, Modifier.fillMaxSize()) }
                }
            }
        }
        CardTopFade()
        CardFade(Modifier.align(Alignment.BottomCenter))
        CardLabel("All games", Modifier.padding(start = 12.dp, top = 8.dp))
        Column(Modifier.align(Alignment.BottomStart).padding(12.dp)) {
            Text("$count", color = colors.listText, fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = figure, lineHeight = NxTextSizes.line(figure), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(consolesLabel(consoles), color = colors.hint, fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = NxTextSizes.cardSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Home Grid's Show others or Browse all games ([row]) as a tile: its icon at the top, [title] over [line] at the foot. */
@Composable
internal fun HomeActionCard(row: MainRow, title: String, line: String, selected: Boolean, modifier: Modifier = Modifier) {
    val colors = LocalNxColors.current
    BoxWithConstraints(modifier.nxTileFrame(selected).background(colors.background, NX_TILE_SHAPE).padding(10.dp)) {
        val size = NxTextSizes.cardTitle(smallCard(maxWidth + 20.dp, maxHeight + 20.dp))
        HomeActionGlyph(row, 18.dp, colors.listText)
        Column(Modifier.align(Alignment.BottomStart)) {
            CardLine(title, colors.listText, size)
            CardLine(line, colors.hint, NxTextSizes.cardSmall)
        }
    }
}

/** Browse all games ([row]) as a bar on a row of its own: its icon and [title] at the start, [line] at the end. */
@Composable
internal fun HomeActionBar(row: MainRow, title: String, line: String, selected: Boolean, modifier: Modifier = Modifier) {
    val colors = LocalNxColors.current
    Row(
        modifier.nxTileFrame(selected).background(colors.background, NX_TILE_SHAPE).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        HomeActionGlyph(row, 18.dp, colors.listText)
        CardLine(title, colors.listText, NxTextSizes.cardTitle(), Modifier.weight(1f))
        CardLine(line, colors.hint, NxTextSizes.cardSmall)
    }
}

@Composable
private fun CardLine(text: String, color: Color, size: TextUnit, modifier: Modifier = Modifier) = Text(
    text, color = color, fontFamily = LocalNxFont.current, fontWeight = FontWeight.SemiBold, fontSize = size, lineHeight = NxTextSizes.line(size),
    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = modifier,
)

internal fun homeWelcomeTitle(games: Int): String = "${gamesLabel(games)} ready"

private const val HOME_WELCOME_LINE = "The last game you play waits here"

/** The welcome card's text at one size: its [title] and [line] sp, [pad] around them and [gap] between, for a card [minWidth] wide or more. */
private class WelcomeSize(val minWidth: Dp, val title: Float, val line: Float, val pad: Dp, val gap: Dp, val ready: Boolean = false)

private val WELCOME_SIZES = listOf(
    WelcomeSize(200.dp, 22f, 13f, 16.dp, 6.dp, ready = true),
    WelcomeSize(150.dp, 17f, 12f, 12.dp, 4.dp, ready = true),
    WelcomeSize(0.dp, 16f, 11f, 12.dp, 4.dp),
    WelcomeSize(0.dp, 14f, 10f, 8.dp, 2.dp),
)

/**
 * A fresh install's card in Continue's place: the library ready to play, and where the last game will wait. At the
 * largest of [WELCOME_SIZES] whose text fits the card; one too short for any (a phone's Landscape stack) has the count alone.
 */
@Composable
internal fun HomeWelcomeCard(count: Int, selected: Boolean, modifier: Modifier = Modifier) {
    val colors = LocalNxColors.current
    val base = LocalTextStyle.current.copy(fontFamily = LocalNxFont.current, fontWeight = FontWeight.SemiBold)
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier.nxTileFrame(selected)) {
        val w = maxWidth
        val h = maxHeight
        fun WelcomeSize.words() = if (ready) homeWelcomeTitle(count) else gamesLabel(count)
        // The card cannot grow, so its text keeps its size whatever the font scale.
        fun style(size: Float, lead: Float) = with(density) { base.copy(fontSize = size.dp.toSp(), lineHeight = (size + lead).dp.toSp()) }
        val fit = remember(count, w, h, base, density) {
            WELCOME_SIZES.firstOrNull { s ->
                w >= s.minWidth && with(density) {
                    val room = Constraints(maxWidth = (w - s.pad * 2).roundToPx().coerceAtLeast(0))
                    val title = measurer.measure(s.words(), style(s.title, 4f), constraints = room).size.height
                    val line = measurer.measure(HOME_WELCOME_LINE, style(s.line, 3f), constraints = room).size.height
                    title + line + (s.pad * 2 + s.gap).roundToPx() <= h.roundToPx()
                }
            }
        }
        val s = fit ?: WELCOME_SIZES.last()
        Column(Modifier.align(Alignment.BottomStart).padding(s.pad), verticalArrangement = Arrangement.spacedBy(s.gap)) {
            Text(s.words(), color = colors.listText, style = style(s.title, 4f))
            if (fit != null) Text(HOME_WELCOME_LINE, color = colors.hint, style = style(s.line, 3f))
        }
    }
}
