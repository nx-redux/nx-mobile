package com.nxredux.mobile.ui.nx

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.transformations
import com.nxredux.mobile.ui.HomeMonthCell
import com.nxredux.mobile.ui.HomeStrip
import com.nxredux.mobile.ui.homeMonthAchievements
import com.nxredux.mobile.ui.Listed
import com.nxredux.mobile.ui.MainRow
import com.nxredux.mobile.ui.abstractArtFor
import com.nxredux.mobile.ui.gameShotBackground
import com.nxredux.mobile.ui.listShotBackground
import com.nxredux.mobile.ui.isWideArt
import com.nxredux.mobile.ui.TALL_WIDE_ART_BIAS
import com.nxredux.mobile.ui.continueFrame
import com.nxredux.mobile.ui.continuePictures

/**
 * A Home picture's sources in fallback order ([urls]), the one that is a save's frame to trim and zoom ([trimmed]), and
 * those that are wide art on a tall screen, filling its height at [TALL_WIDE_ART_BIAS] ([tallWide]).
 */
data class HomePictures(val urls: List<String>, val trimmed: String?, val tallWide: Set<String> = emptySet())

/**
 * [row]'s picture: Continue's resume frame, else a game's hidden save frame, then its screenshot (a hero one not in
 * [portrait]), last its abstract picture. Rows with no game: none.
 */
internal fun homePictures(row: MainRow, portrait: Boolean): HomePictures = when (row) {
    is MainRow.Continue -> continueFrame(row).let { HomePictures(continuePictures(it, row.entry, portrait), it) }
    is MainRow.Pin -> gamePictures(row.entry, row.shot, portrait)
    is MainRow.Shelf -> gamePictures(row.entry, row.shot, portrait)
    else -> HomePictures(emptyList(), null)
}

/** [e]'s pictures with its save frame [shot] first. */
internal fun gamePictures(e: Listed, shot: String?, portrait: Boolean): HomePictures =
    HomePictures(listOfNotNull(shot, gameShotBackground(e, portrait), abstractArtFor(e)).distinct(), shot)

/**
 * List Home's picture for [row], behind its names: [homePictures]' save frame first (Continue's resume frame, a game's
 * hidden save frame: where the player left off), then the List layout's picture ([listShotBackground]: its hero, then
 * its screenshot, never landscape art, whose logo would sit under the names), last its abstract picture. On a
 * [portrait] screen its wide art fills the height ([HomePictures.tallWide]). Rows with no game: none.
 */
internal fun listHomePictures(row: MainRow, portrait: Boolean): HomePictures {
    val (e, frame) = when (row) {
        is MainRow.Continue -> row.entry to continueFrame(row)
        is MainRow.Pin -> row.entry to row.shot
        is MainRow.Shelf -> row.entry to row.shot
        else -> return HomePictures(emptyList(), null)
    }
    val hero = e.game.heroRef?.value
    val urls = listOfNotNull(frame, hero, e.game.screenshotRef?.value, abstractArtFor(e)).distinct()
    val wide = if (portrait) urls.filterTo(HashSet()) { it != frame && isWideArt(e, it) } else emptySet()
    return HomePictures(urls, frame, wide)
}

/**
 * A game tile's pictures ([HomeGameTile]: Home Grid's and Home Carousel's pins and shelves): [gameTilePictures], as the
 * game list's tiles take square art first ([com.nxredux.mobile.ui.tileArt]); Continue keeps [homePictures].
 */
internal fun tilePictures(row: MainRow, portrait: Boolean): HomePictures = when (row) {
    is MainRow.Pin -> gameTilePictures(row.entry, row.shot, portrait)
    is MainRow.Shelf -> gameTilePictures(row.entry, row.shot, portrait)
    else -> homePictures(row, portrait)
}

/** [gamePictures] with [e]'s square art after the save frame [shot]: made for square tiles, where a screenshot is cropped. */
internal fun gameTilePictures(e: Listed, shot: String?, portrait: Boolean): HomePictures =
    HomePictures(listOfNotNull(shot, e.game.squareRef?.value, gameShotBackground(e, portrait), abstractArtFor(e)).distinct(), shot)

private const val PICTURE_BIAS = -0.2f   // framed at 40% from the top, as Continue's

/** [pictures] cropped to the box, the next one shown when one will not load; a save's frame trimmed and zoomed. */
@Composable
internal fun HomePicture(pictures: HomePictures, modifier: Modifier = Modifier) {
    val failed = remember(pictures) { mutableIntStateOf(0) }
    val url = pictures.urls.getOrNull(failed.intValue) ?: return
    val context = LocalPlatformContext.current
    val frame = url == pictures.trimmed
    val model: Any = remember(url, frame, context) {
        if (frame) ImageRequest.Builder(context).data(url).transformations(homeCoverTrim()).memoryCacheKey("$url#trim").build() else url
    }
    InView {
        AsyncImage(
            model, null, contentScale = ContentScale.Crop,
            alignment = if (url in pictures.tallWide) BiasAlignment(TALL_WIDE_ART_BIAS, 0f) else BiasAlignment(0f, PICTURE_BIAS),
            modifier = modifier.then(
                if (frame) Modifier.graphicsLayer {
                    scaleX = HOME_CONTINUE_ZOOM; scaleY = HOME_CONTINUE_ZOOM
                    transformOrigin = TransformOrigin(HOME_CONTINUE_PIVOT_X, HOME_CONTINUE_PIVOT_Y)
                } else Modifier,
            ),
            onError = { failed.intValue++ },
        )
    }
}

/** A game's tile: its picture alone (the name is in the top block), at [tint], the hairline or the ring. */
@Composable
internal fun HomeGameTile(pictures: HomePictures, selected: Boolean, tint: ArtTint, instant: Boolean, radius: Dp, modifier: Modifier = Modifier) {
    Box(modifier.homeFrame(selected, radius)) {
        Box(Modifier.fillMaxSize().clip(RoundedCornerShape(radius)).background(LocalNxColors.current.modalPanel)) {
            HomePicture(pictures, Modifier.fillMaxSize().homeArt(tint, instant))
        }
    }
}

private val CARD_RADIUS = 8.dp
private const val CARD_FADE_SHARE = 0.55f

/** A card's title at its top ([title]), small and grey. */
@Composable
private fun CardTitle(title: String, small: Boolean, modifier: Modifier = Modifier) = Text(
    title, color = LocalNxColors.current.hint, fontFamily = LocalNxFont.current, fontWeight = FontWeight.SemiBold,
    fontSize = homeSp(if (small) 11f else 12f), lineHeight = homeSp(14f), maxLines = 1, modifier = modifier,
)

/** The cards' bottom fade: black at the foot to clear [CARD_FADE_SHARE] up, so the text over it reads. */
@Composable
private fun CardFade(modifier: Modifier) {
    val ground = LocalNxColors.current.background
    // role: the card fade's clear end, then 85% partway, then the ground at the foot
    val stops = listOf(0f to ground.copy(alpha = 0f), 0.55f to ground.copy(alpha = 0.85f), 1f to ground)
    Box(modifier.fillMaxWidth().fillMaxHeight(CARD_FADE_SHARE).drawBehind { drawDitheredVerticalGradient(stops, 0f, size.height) })
}

private val CARD_ART_TOP = 26.dp
private val CARD_TOP_FADE = 28.dp

/** A picture card's top fade: the ground under the title band melting into the picture, so it has no hard top edge. */
@Composable
private fun CardTopFade() {
    val ground = LocalNxColors.current.background
    // role: the card top fade: the ground, 60% partway, then clear
    val stops = listOf(0f to ground, 0.45f to ground.copy(alpha = 0.6f), 1f to ground.copy(alpha = 0f))
    Box(Modifier.padding(top = CARD_ART_TOP).fillMaxWidth().height(CARD_TOP_FADE).drawBehind { drawDitheredVerticalGradient(stops, 0f, size.height) })
}

/**
 * This month: its title at the top, the month's day grid as the background (7 a row), a bottom fade under the play
 * time and the achievements; on a landscape card the grid on the right beside them instead. Selected, the played days
 * take the accent. Never greyed.
 */
@Composable
internal fun HomeMonthCard(strip: HomeStrip, cells: List<HomeMonthCell>, selected: Boolean, modifier: Modifier = Modifier) {
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    BoxWithConstraints(modifier.homeFrame(selected, CARD_RADIUS).clip(RoundedCornerShape(CARD_RADIUS))) {
        val small = maxWidth < 150.dp
        val pad = 10.dp
        val gap = 3.dp
        // A landscape card (Home Grid's Art type Landscape): the day grid on the right, centred top to bottom, the
        // title and the play time beside it on the left; a square one: the grid across, the text over its foot.
        val wide = maxWidth > maxHeight * 1.4f
        if (wide) {
            val cell = (maxHeight - CARD_ART_TOP - pad - gap * 4) / 5
            HomeMonthGrid(cells, selected, cell, gap, Modifier.align(Alignment.CenterEnd).padding(end = pad).width(cell * 7 + gap * 6).height(cell * 5 + gap * 4))
        } else {
            val cell = (maxWidth - pad * 2 - gap * 6) / 7
            HomeMonthGrid(cells, selected, cell, gap, Modifier.padding(start = pad, top = 28.dp).fillMaxSize())
            CardFade(Modifier.align(Alignment.BottomCenter))
        }
        CardTitle("This month", small, Modifier.padding(start = pad, top = pad))
        Column(Modifier.align(Alignment.BottomStart).padding(pad)) {
            Text(strip.played, color = colors.listText, fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = homeSp(if (small) 17f else 20f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            homeMonthAchievements(strip)?.let {
                Text(it, color = colors.hint, fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = homeSp(11f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/**
 * Most played this month: the title band at the top, the game's picture through the middle (greyed with its row),
 * a bottom fade under its [name] (two lines at most) and its [time] this month.
 */
@Composable
internal fun HomeMostPlayedCard(name: String, time: String?, pictures: HomePictures, selected: Boolean, tint: ArtTint, instant: Boolean, modifier: Modifier = Modifier) {
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    BoxWithConstraints(modifier.homeFrame(selected, CARD_RADIUS).clip(RoundedCornerShape(CARD_RADIUS)).background(colors.background)) {
        val small = maxWidth < 150.dp
        HomePicture(pictures, Modifier.padding(top = CARD_ART_TOP).fillMaxSize().homeArt(tint, instant))
        CardTopFade()
        CardFade(Modifier.align(Alignment.BottomCenter))
        CardTitle("Most played", small, Modifier.padding(start = 10.dp, top = 8.dp))
        Column(Modifier.align(Alignment.BottomStart).padding(10.dp)) {
            Text(name, color = colors.listText, fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = homeSp(if (small) 14f else 16f), lineHeight = homeSp(if (small) 17f else 19f), maxLines = 2, overflow = TextOverflow.Ellipsis)
            time?.let { Text("$it this month", color = colors.hint, fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = homeSp(11f), maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
    }
}

/**
 * All games (Carousel): four library pictures as a 2 × 2 mosaic, 3 dp of black between them (greyed with the row), the
 * title band, then the big [count] and "games · [consoles] consoles" over a bottom fade.
 */
@Composable
internal fun HomeAllGamesCard(count: Int, consoles: Int, pictures: List<HomePictures>, selected: Boolean, tint: ArtTint, instant: Boolean, modifier: Modifier = Modifier) {
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    Box(modifier.homeFrame(selected, CARD_RADIUS).clip(RoundedCornerShape(CARD_RADIUS)).background(colors.background)) {
        Column(Modifier.fillMaxSize().padding(top = CARD_ART_TOP).homeArt(tint, instant), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            for (r in 0 until 2) Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                for (c in 0 until 2) Box(Modifier.weight(1f).fillMaxHeight().background(colors.modalPanel)) {
                    pictures.getOrNull(r * 2 + c)?.let { HomePicture(it, Modifier.fillMaxSize()) }
                }
            }
        }
        CardTopFade()
        CardFade(Modifier.align(Alignment.BottomCenter))
        CardTitle("All games", small = false, modifier = Modifier.padding(start = 12.dp, top = 8.dp))
        Column(Modifier.align(Alignment.BottomStart).padding(12.dp)) {
            Text("$count", color = colors.listText, fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = homeSp(34f), lineHeight = homeSp(38f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("games · $consoles consoles", color = colors.hint, fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = homeSp(12f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** A fresh install's card in Continue's place: the library ready to play, and where the last game will wait. */
@Composable
internal fun HomeWelcomeCard(count: Int, selected: Boolean, modifier: Modifier = Modifier) {
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    Column(modifier.homeFrame(selected, 12.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.Bottom)) {
        Text("$count games ready", color = colors.listText, fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = homeSp(22f), lineHeight = homeSp(26f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("The last game you play waits here", color = colors.hint, fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = homeSp(13f), maxLines = 2)
    }
}
