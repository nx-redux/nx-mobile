package com.nxredux.mobile.ui.games

import com.nxredux.mobile.ui.COLLECTION_PREVIEWS
import com.nxredux.mobile.ui.GridTile
import com.nxredux.mobile.ui.TOOL_APPS_ICON_MAX
import com.nxredux.mobile.ui.TOOL_APPS_ICON_SHARE
import com.nxredux.mobile.ui.components.InView
import com.nxredux.mobile.ui.components.LocalAppIconStyle
import com.nxredux.mobile.ui.components.NX_TILE_SHAPE
import com.nxredux.mobile.ui.components.ToolIcon
import com.nxredux.mobile.ui.components.ToolIconOriginal
import com.nxredux.mobile.ui.components.appIconOriginal
import com.nxredux.mobile.ui.components.ditheredVerticalGradient
import com.nxredux.mobile.ui.components.drawFitTinted
import com.nxredux.mobile.ui.components.nxListLabel
import com.nxredux.mobile.ui.components.nxTileFrame
import com.nxredux.mobile.ui.layouts.LocalUnselectedArt
import com.nxredux.mobile.ui.layouts.TOOL_TILE_PAD_V
import com.nxredux.mobile.ui.layouts.homeArt
import com.nxredux.mobile.ui.layouts.homeArtTint
import com.nxredux.mobile.ui.theme.LocalNxColors
import com.nxredux.mobile.ui.theme.LocalNxFont
import com.nxredux.mobile.ui.theme.NxTextSizes
import coil3.compose.AsyncImage
import androidx.compose.foundation.background
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.painterResource
import kotlin.math.min
import kotlin.math.sqrt

/*
 * The main menu's Consoles, Collections and Tools tabs in the Grid style: each tile its mark on the ground (a console's
 * logo, a collection's name, a tool's icon) inside the tile's hairline, no plate; the selected one ringed ([nxTileFrame]).
 * Every logo fills the same optical area ([consoleLogoBox]), so a thin wordmark and a two-line logo read at one weight.
 * Unselected logos are the ink at [CONSOLE_DIM_ALPHA]; the selected one is the accent; the selection eases in
 * ([MenuMarkCell]).
 */

private const val CONSOLE_DIM_ALPHA = 0.42f   // role: an unselected console logo

/** A logo's optical area, as a share of its cell's, and the most of the cell's width and height it may take. */
private const val CONSOLE_LOGO_AREA = 0.15f
private const val CONSOLE_LOGO_MAX_W = 0.82f
private const val CONSOLE_LOGO_MAX_H = 0.5f

/** A name's room from the tile's left and right edges (a tool's, a collection's), so a long line wraps clear of them. */
private val MARK_NAME_INSET = 12.dp

/**
 * The box a logo [aspect] (height over width) is drawn in, dp, in a cell [cellW] × [cellH]: the same area for every logo
 * ([CONSOLE_LOGO_AREA] of the cell's), so a thin wordmark grows and a tall two-line logo shrinks, held within
 * [CONSOLE_LOGO_MAX_W] of the width and [CONSOLE_LOGO_MAX_H] of the height (keeping its aspect).
 */
internal fun consoleLogoBox(aspect: Float, cellW: Float, cellH: Float): Pair<Float, Float> {
    val a = aspect.coerceAtLeast(0.01f)
    var w = sqrt(CONSOLE_LOGO_AREA * cellW * cellH / a)
    var h = w * a
    val fit = min(1f, min(CONSOLE_LOGO_MAX_W * cellW / w, CONSOLE_LOGO_MAX_H * cellH / h))
    w *= fit; h *= fit
    return w to h
}

/**
 * One main menu tile in the Grid, [cellW] × [cellH] dp, as its mark on the ground in the tile's hairline (no plate): a
 * console's logo ([consoleLogoBox]) or, without one, its name; a collection's name; a tool's icon alone (its name in the
 * Grid's title, [gridTitle]).
 * The mark is the ink at [CONSOLE_DIM_ALPHA], easing to full as it is selected ([lit]), in the tile's centre; the
 * selection ringed as every tile's ([nxTileFrame]); no game count (it is in the Grid's name line).
 */
@Composable
internal fun MenuMarkCell(tile: GridTile, lit: Boolean, cellW: Float, cellH: Float, modifier: Modifier = Modifier, focused: Boolean = true) {
    // A collection with games: its first games' pictures ([CollectionPicturesTile]).
    if (tile is GridTile.Collection && tile.previews.isNotEmpty()) return CollectionPicturesTile(tile, lit, focused, modifier)
    if (tile is GridTile.Tool) {
        // App icons Original: an app's own colours, which cannot take the accent, so its ink is only its fallback glyph's.
        if (appIconOriginal(LocalAppIconStyle.current, tile.appId)) {
            ToolTileCell(lit, cellW, modifier) { m, ink -> ToolIconOriginal(tile.icon, tile.appId, ink, m) }
        } else ToolTileCell(lit, cellW, modifier) { m, ink -> ToolIcon(tile.icon, tile.appId, ink, m, whole = true) }
        return
    }
    val colors = LocalNxColors.current
    val litness = nxLitness(lit)
    val main = colors.main
    val dim = main.copy(alpha = CONSOLE_DIM_ALPHA)   // role: an unselected console logo
    // Read while drawing, so the ease redraws the mark without recomposing the tile.
    val ink = remember(litness, main, dim) { { lerp(dim, main, litness()) } }
    val inkOf = remember(ink) { ColorProducer { ink() } }
    // A name broken only between words ([markNameLines]), each line on its own: one wider than the tile ends in "…".
    val nameStyle = TextStyle(fontFamily = LocalNxFont.current, fontWeight = FontWeight.SemiBold, fontSize = nxListLabel(), textAlign = TextAlign.Center)
    val measurer = rememberTextMeasurer()
    @Composable fun name(text: String) = BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = MARK_NAME_INSET)) {
        val width = constraints.maxWidth
        val lines = remember(text, width, nameStyle) {
            markNameLines(text, MARK_NAME_LINES) { measurer.measure(it, nameStyle, softWrap = false, maxLines = 1).size.width <= width }
        }
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            lines.forEach { BasicText(it, style = nameStyle, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, color = inkOf) }
        }
    }
    Column(
        modifier.fillMaxSize().nxTileFrame(lit, ringGround = colors.background).wrapContentHeight(Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        when (tile) {
            is GridTile.Logo -> tile.res?.let { res ->
                val (w, h) = consoleLogoBox(logoAspect(res) ?: 0.3f, cellW, cellH)
                Box(Modifier.size(w.dp, h.dp).semantics { contentDescription = tile.name; role = Role.Image }.drawFitTinted(painterResource(res), ink, whole = true))
            } ?: name(tile.name)
            is GridTile.Collection -> name(tile.name)
            is GridTile.Tool -> Unit   // [ToolTileCell], above
            is GridTile.Game -> Unit
        }
    }
}

/**
 * The Tools grid's tile, [cellW] dp wide: [mark] (drawn in the modifier and the ink it is given, read while drawing)
 * alone in its middle, in the tile's hairline (the selected tool's name is in the page's title, [gridTitle]);
 * the ink eases to full as it is [lit], the lit tile ringed in the accent ([nxTileFrame]).
 */
@Composable
internal fun ToolTileCell(lit: Boolean, cellW: Float, modifier: Modifier = Modifier, mark: @Composable (Modifier, () -> Color) -> Unit) {
    val colors = LocalNxColors.current
    val litness = nxLitness(lit)
    val main = colors.main
    val dim = main.copy(alpha = CONSOLE_DIM_ALPHA)   // role: an unselected tool tile's mark
    // Read while drawing, so the ease redraws the mark without recomposing the tile.
    val ink = remember(litness, main, dim) { { lerp(dim, main, litness()) } }
    Box(
        modifier.fillMaxSize().nxTileFrame(lit, ringGround = colors.background).padding(TOOL_TILE_PAD_V.dp),
        contentAlignment = Alignment.Center,
    ) {
        // A tile short of its height (a skin's glass) shrinks the icon to fit.
        val icon = min(cellW * TOOL_APPS_ICON_SHARE, TOOL_APPS_ICON_MAX).dp
        mark(Modifier.sizeIn(maxWidth = icon, maxHeight = icon).aspectRatio(1f, matchHeightConstraintsFirst = true), ink)
    }
}

/** The most lines a collection's or console's name takes in its tile. */
private const val MARK_NAME_LINES = 2

/**
 * A tile's name in at most [max] lines, broken only between words: each line takes the words that [fits] on it, the
 * last any left over. A word wider than the line stays whole on a line of its own, and the line ends in "…" when drawn.
 */
internal fun markNameLines(name: String, max: Int, fits: (String) -> Boolean): List<String> {
    val lines = mutableListOf<String>()
    var line = ""
    for (word in name.split(' ').filter { it.isNotEmpty() }) {
        val next = if (line.isEmpty()) word else "$line $word"
        if (line.isEmpty() || lines.size == max - 1 || fits(next)) line = next
        else { lines += line; line = word }
    }
    if (line.isNotEmpty()) lines += line
    return lines
}

/** A Grid's title: a [name] over its game [count] (null while unknown), or over [label] where words stand in the count's place. */
internal data class GridTitle(val name: String, val count: Int?, val label: String? = null)

/** The Grid's title for its selected [tile]: a console's or collection's ([GridTitle]), or a tool's name over its [place]; null for nothing. */
internal fun gridTitle(tile: GridTile?, place: String? = null): GridTitle? = when (tile) {
    is GridTile.Logo -> GridTitle(tile.name, tile.count, tile.countLabel)
    is GridTile.Collection -> GridTitle(tile.name, tile.count)
    is GridTile.Tool -> GridTitle(tile.name, null, place)
    else -> null
}

/**
 * A collection's Grid tile with games ([GridTile.Collection.previews]): its first two games' pictures side by side, 3 dp
 * of black between them (one alone filling the tile), greyed by Appearance → Unselected art as game art ([homeArtTint],
 * [focused]: its row holds the selection); its name at the lower left over a bottom fade, as Home's stat cards; ringed
 * when [lit], as every Grid tile.
 */
@Composable
private fun CollectionPicturesTile(tile: GridTile.Collection, lit: Boolean, focused: Boolean, modifier: Modifier) {
    val colors = LocalNxColors.current
    val tint = homeArtTint(LocalUnselectedArt.current, lit, focused)
    Box(modifier.fillMaxSize().nxTileFrame(lit, ringGround = colors.background).clip(NX_TILE_SHAPE).background(colors.background)) {
        Row(Modifier.fillMaxSize().homeArt(tint, instant = false), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            tile.previews.take(COLLECTION_PREVIEWS).forEach { url ->
                Box(Modifier.weight(1f).fillMaxHeight().background(colors.modalPanel)) {
                    InView { AsyncImage(url, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
                }
            }
        }
        val ground = colors.background
        // role: the name's bottom fade, as the stat cards'
        val stops = listOf(0f to ground.copy(alpha = 0f), 0.55f to ground.copy(alpha = 0.85f), 1f to ground)
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(0.5f).drawWithCache { onDrawBehind(ditheredVerticalGradient(stops, 0f, size.height)) })
        Text(
            tile.name, color = colors.listText, fontFamily = LocalNxFont.current, fontWeight = FontWeight.SemiBold, fontSize = NxTextSizes.cardTitle(),
            lineHeight = NxTextSizes.line(NxTextSizes.cardTitle()), maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.BottomStart).padding(horizontal = 10.dp, vertical = 8.dp),
        )
    }
}
