package com.nxredux.mobile.ui.nx

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.EaseOut
import com.nxredux.mobile.ui.GridTile
import com.nxredux.mobile.ui.TileFit
import com.nxredux.mobile.ui.shownArt
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import kotlin.math.abs
import kotlin.math.ceil

internal const val NX_TILE_CORNER = 14f      // a menu tile's corner radius, dp
internal const val NX_TILE_RING = 3f         // the room kept around a tile for a selected game's ring, dp
private const val LINE_HEIGHT = 1.15f        // a tile text's line height, times its size
private val TITLE_SP = 14.sp                 // a card with no picture: its name
private val BADGE_SP = 13.sp                 // and the badge over it
private const val APP_ICON_SHARE = 0.5f      // an Android game tile's app icon, of the tile's smaller side

/**
 * One Carousel card (a game list's and Home's), clipped to its rounded shape; [lit] is the selection. A game's picture
 * is in colour when lit and grey otherwise ([nxDrain], where [LocalDrainGrey] says so), with a subtle edge that keeps
 * its rounded shape off a dark ground; a game with no picture shows its name. The caption sits outside the card.
 * A [GridTile.Collection] is the plain plate under a card Home draws itself.
 */
@Composable
internal fun NxMenuTile(tile: GridTile, lit: Boolean, modifier: Modifier = Modifier) {
    val colors = LocalNxColors.current
    val shape = RoundedCornerShape(NX_TILE_CORNER.dp)
    val edge = if (tile is GridTile.Game) Modifier.border(NX_DRAIN_EDGE, colors.inkEdge, shape) else Modifier
    Box(modifier.clip(shape).then(edge)) {
        when (tile) {
            is GridTile.Game -> GameTile(tile, lit)
            is GridTile.Collection -> {
                // Unlit: the black tile with a 1 dp inset edge. Lit: its own accent fill.
                val plate = if (lit) Modifier.background(nxHighlight()) else Modifier.tilePlate(colors.background, colors.inkEdge)
                Box(Modifier.fillMaxSize().then(plate), contentAlignment = Alignment.Center) {
                    TileTitle(tile.name, if (lit) colors.onAccent else colors.listText, 17.sp)
                }
            }
            is GridTile.Logo, is GridTile.Tool -> Unit   // the main menu's own tiles, never a card row's
        }
    }
}

@Composable
private fun GameTile(tile: GridTile.Game, lit: Boolean) {
    val colors = LocalNxColors.current
    // How lit the card is, 0 to 1, eased as the selection comes and goes ([nxDrain]).
    val litness = nxLitness(lit)
    // A card's pictures that did not load: its chain moves on to the next, so the row has no hole.
    var failed by remember(tile) { mutableStateOf(emptySet<String>()) }
    val grey = LocalDrainGrey.current
    // An opaque base, so nothing behind shows through a plain, loading or failed card.
    BoxWithConstraints(Modifier.fillMaxSize().background(colors.background)) {
        // The card's art type's chain ([shownArt]), last the generated abstract picture; a hero is drawn full height,
        // anchored right.
        val art = tile.shownArt(maxWidth.value, maxHeight.value, failed)
        val url = art?.url
        val onState: (AsyncImagePainter.State) -> Unit = { if (tile.card != null && url != null && it is AsyncImagePainter.State.Error) failed = failed + url }
        // An Android game's picture is its art, else its abstract picture, like any game's; its app icon (centred, full
        // colour) stands in only for one with no abstract picture.
        val icon = if (url == null && tile.abstractUrl == null) rememberAppIcon(tile.appId) else null
        when {
            icon != null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Image(
                    icon, contentDescription = null, contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(APP_ICON_SHARE).then(if (grey) Modifier.graphicsLayer { alpha = nxDimInk(litness()) } else Modifier),
                )
            }
            url != null -> InView {
                val drain = if (grey) Modifier.nxDrain(litness) else Modifier
                if (art.fit == TileFit.HERO) AsyncImage(
                    model = url, contentDescription = null, contentScale = ContentScale.FillHeight, alignment = Alignment.CenterEnd,
                    modifier = Modifier.fillMaxSize().then(drain), onState = onState,
                ) else AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().then(drain), onState = onState)
            }
            // No picture: a plain title card, so no hole in the row.
            else -> Column(
                Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(TILE_BADGE_GAP, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                tile.badge?.let { TileBadge(it, colors.listText) }
                TileTitle(tile.title, colors.listText, TITLE_SP)
            }
        }
    }
}

/** An unlit tile's ground: [ground] (black) with a 1 dp inset [edge] ([NxColors.inkEdge]), on the tile's rounded shape. */
internal fun Modifier.tilePlate(ground: Color, edge: Color): Modifier =
    background(ground).border(1.dp, edge, RoundedCornerShape(NX_TILE_CORNER.dp))

/** A logo's aspect (height over width) from its intrinsic size; null while unknown. */
@Composable
internal fun logoAspect(res: DrawableResource): Float? =
    painterResource(res).intrinsicSize.let { if (it.isSpecified && it.width > 0f) it.height / it.width else null }

/** A title filling a tile (Home's placeholder, a game without a picture): centred, on up to three balanced lines. */
@Composable
private fun TileTitle(text: String, color: Color, size: TextUnit) {
    Text(
        text, Modifier.padding(horizontal = 12.dp), color = color, maxLines = 3, overflow = TextOverflow.Ellipsis,
        style = TextStyle(
            fontFamily = LocalNxFont.current, fontWeight = FontWeight.SemiBold, fontSize = size, lineHeight = size * LINE_HEIGHT,
            textAlign = TextAlign.Center, lineBreak = LineBreak.Heading,
        ),
    )
}

/** Between a tile's badge and its name. */
private val TILE_BADGE_GAP = 3.dp

/**
 * A game tile's badge ([GridTile.Game.badge]) on its own row over the name: [word] in an outlined pill in [color], on
 * the page's ground at half strength.
 */
@Composable
private fun TileBadge(word: String, color: Color) {
    val ground = LocalNxColors.current.background.copy(alpha = 0.5f)   // role: a badge's ground
    Box(
        Modifier.background(ground, RoundedCornerShape(50)).pillOutline(1.dp, color.copy(alpha = 0.7f))   // role: the badge's outline, a little under its word
            .padding(horizontal = 6.dp, vertical = 1.dp),
    ) {
        BasicText(
            word, maxLines = 1, softWrap = false, color = { color },
            style = TextStyle(fontFamily = LocalNxFont.current, fontWeight = FontWeight.Medium, fontSize = BADGE_SP, lineHeight = BADGE_SP * LINE_HEIGHT),
        )
    }
}

/** A pill's [width] outline in [color], as a border on its fully rounded shape draws it. */
private fun Modifier.pillOutline(width: Dp, color: Color): Modifier = drawWithContent {
    drawContent()
    val stroke = ceil(width.toPx())   // a border's own rounding, so the outline is as thick as one
    val half = stroke / 2
    drawRoundRect(
        color, topLeft = Offset(half, half), size = Size(size.width - stroke, size.height - stroke),
        cornerRadius = CornerRadius((size.minDimension / 2 - half).coerceAtLeast(0f)), style = Stroke(stroke),
    )
}

/** The selection ([nxDrain]): a card's picture eases from grey to colour over this as it is selected. */
internal const val NX_DRAIN_MS = 150

/**
 * An unselected picture's opacity (greyscale, enough left to read what it shows), and an unselected art-less tile's ink.
 */
private const val DRAIN_PICTURE_ALPHA = 0.45f   // role: Grid Home's unselected picture
private const val DRAIN_INK_ALPHA = 0.42f   // role: Grid Home's unselected icon or name

/** A drained card's edge (no ring there): wide enough to show its rounded shape on a dark picture. */
internal val NX_DRAIN_EDGE = 2.dp

/**
 * How lit a tile is, 0 (not) to 1 (selected), eased over [NX_DRAIN_MS] (ease-out) as [lit] changes. A game tile's
 * name, subtitle and badge and a mark tile's mark read it at draw time; a tile showing info lines reads it in
 * composition, so it recomposes through the ease. A tile holds no animation until [lit] first changes: most tiles in
 * a scrolling list are never selected, and each would otherwise start an animation and its coroutine as it scrolls in.
 */
@Composable
internal fun nxLitness(lit: Boolean): () -> Float {
    val held = remember { Litness(lit) }
    val anim = held.animationFor(lit) ?: return held.still
    LaunchedEffect(anim, lit) { anim.animateTo(if (lit) 1f else 0f, tween(NX_DRAIN_MS, easing = EaseOut)) }
    return held.eased
}

/** [nxLitness]'s state: the [start] it was first composed at, and its animation once [lit] has left it. */
internal class Litness(val start: Boolean) {
    private var anim: Animatable<Float, AnimationVector1D>? = null
    val still: () -> Float = if (start) { { 1f } } else { { 0f } }
    val eased: () -> Float = { anim?.value ?: still() }

    /**
     * The animation to ease [lit] with: none while [lit] has never left [start]; else one, made at [start]'s value the
     * first time, and the same one after, so an ease turned back midway goes on from where it is.
     */
    fun animationFor(lit: Boolean): Animatable<Float, AnimationVector1D>? =
        anim ?: if (lit == start) null else Animatable(if (start) 1f else 0f).also { anim = it }
}

/**
 * A Grid Home picture at [litness]: greyscale at [DRAIN_PICTURE_ALPHA] unlit, full colour and opacity lit, eased between.
 * The picture fills its card, so the layer clips itself to the card's rounded shape: a parent's rounded clip misses a
 * child layer drawn with alpha. The opacity rides on the greying's own layer
 * ([nxSaturation]), so an unlit tile takes one GPU surface, not two.
 */
internal fun Modifier.nxDrain(litness: () -> Float): Modifier = graphicsLayer {
    shape = RoundedCornerShape(NX_TILE_CORNER.dp)
    clip = true
}.nxSaturation(alpha = { DRAIN_PICTURE_ALPHA + (1f - DRAIN_PICTURE_ALPHA) * litness() }, saturation = litness)   // clipped to the card: no reach past it

/**
 * Content at [saturation], 0 (greyscale) to 1 (full colour), and [alpha], read at draw time; both 1 draw it as is. The
 * layer reaches [reach] past each edge, so what draws outside the bounds (a Backdrop box's drop shadow,
 * [BOX_SHADOW_REACH]) is greyed, not cut; no further, as each unlit item's layer is a GPU surface of that size.
 */
internal fun Modifier.nxSaturation(reach: Dp = 0.dp, alpha: () -> Float = { 1f }, saturation: () -> Float): Modifier = drawWithContent {
    val t = saturation()
    val a = alpha()
    if (t >= 1f && a >= 1f) { drawContent(); return@drawWithContent }
    val paint = Paint().apply {
        if (t < 1f) colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(t) })
        this.alpha = a.coerceIn(0f, 1f)
    }
    val r = reach.toPx()
    drawIntoCanvas { c ->
        c.saveLayer(Rect(-r, -r, size.width + r, size.height + r), paint)
        drawContent()
        c.restore()
    }
}

/** A Backdrop game's colour at [distance] (items) from the row's position: full on the selection, grey a step out. */
internal fun backdropSaturation(distance: Float): Float = (1f - abs(distance)).coerceIn(0f, 1f)

internal fun backdropFocusSaturation(distance: Float, focus: Float): Float =
    minOf(backdropSaturation(distance), focus.coerceIn(0f, 1f))

internal fun backdropFocusAlpha(alpha: Float, focus: Float, sideAlpha: Float = 0.5f): Float =
    minOf(alpha, sideAlpha + (1f - sideAlpha) * focus.coerceIn(0f, 1f))

/** An art-less tile's ink opacity at [litness]: [DRAIN_INK_ALPHA] unlit, full lit. */
internal fun nxDimInk(litness: Float): Float = DRAIN_INK_ALPHA + (1f - DRAIN_INK_ALPHA) * litness
