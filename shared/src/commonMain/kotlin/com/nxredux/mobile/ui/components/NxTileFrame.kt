package com.nxredux.mobile.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.nxredux.mobile.ui.theme.LocalNxColors
import com.nxredux.mobile.ui.theme.NxColors

/*
 * The one frame of a selectable tile, on every screen: its corner, its ground, its unlit edge and its selection mark.
 * A tile never scales, fills or draws anything inside itself to show the selection: the ring outside it is the mark.
 * Not tiles, so not framed here: a Carousel card (its place and size are the selection, [NxMenuTile]), a list row's
 * picture, a Layouts picture, a button.
 */

/** Every selectable tile's corner. One number, so tiles of any size read as one family. */
internal val NX_TILE_RADIUS = 8.dp
internal val NX_TILE_SHAPE = RoundedCornerShape(NX_TILE_RADIUS)

/** An unlit tile's edge: the ink at 14%, 1 dp, drawn over the tile so a dark picture keeps its shape on the black page. */
internal const val NX_TILE_HAIRLINE_ALPHA = 0.14f
internal val NX_TILE_HAIRLINE = 1.dp

/** The ground between a selected tile and its ring, then the ring: clear of the tile, so it never covers a picture. */
internal const val NX_TILE_RING_GAP = 3f
internal const val NX_TILE_RING_WIDTH = 2f

/** How far a selected tile's ring reaches outside it (3 dp black and 2 dp accent): the room a layout keeps round a tile. */
internal const val HOME_RING_OUT = NX_TILE_RING_GAP + NX_TILE_RING_WIDTH

/**
 * Whether tiles take the selection ring ([nxTileFrame]): not in Carousel Home, whose centre card is the selection,
 * where every card keeps its grey hairline.
 */
val LocalHomeRing = staticCompositionLocalOf { true }

/**
 * Whether a Carousel's item i draws in full as soon as it is selected, not only once it has slid to the centre: one with
 * a ring of its own (Home's tools' group), which the sides' fade and greyscale would show late and, drawing the item in
 * a layer of its bounds, cut. Read at draw time.
 */
internal val LocalCarouselWhole = staticCompositionLocalOf<(Int) -> Boolean> { { false } }

/**
 * What a selected tile [width] × [height] px asks its scroll to show ([androidx.compose.foundation.relocation.BringIntoViewRequester]):
 * itself with its ring and the scroll fade ([fadePx]) above and below, so the scroll's clip never cuts the ring and the
 * fade never dims it.
 */
internal fun nxTileKeepRect(width: Int, height: Int, ringPx: Float, fadePx: Float): Rect =
    Rect(0f, -(ringPx + fadePx), width.toFloat(), height + ringPx + fadePx)

/** What a tile's frame draws round it ([nxTileMark]). */
internal enum class NxTileMark { RING, HAIRLINE, NONE }

/**
 * The one mark a tile wears: [selected] where tiles ring ([ringing], [LocalHomeRing]), the ring alone, so no faint line
 * shows inside it; else its hairline, selected or not; a [bare] tile has no hairline.
 */
internal fun nxTileMark(selected: Boolean, ringing: Boolean, bare: Boolean): NxTileMark = when {
    selected && ringing -> NxTileMark.RING
    bare -> NxTileMark.NONE
    else -> NxTileMark.HAIRLINE
}

/** A tile's ground where it has no picture, or one that does not fill it: a step off the page's black ([nxTileGround]). */
internal fun nxTileGroundColor(colors: NxColors): Color = colors.modalPanel

/**
 * A tile's frame: [selected], the selection ring outside the tile (3 dp of [ringGround], then 2 dp accent) and no
 * hairline, so no faint line shows inside the ring; else the hairline over the content, none when [bare] (a mark on
 * the page with no square of its own).
 */
@Composable
internal fun Modifier.nxTileFrame(selected: Boolean, ringGround: Color = Color.Black, bare: Boolean = false): Modifier {
    val accent = LocalNxColors.current.accent
    val ink = LocalNxColors.current.listText.copy(alpha = NX_TILE_HAIRLINE_ALPHA)   // role: an unlit tile's hairline
    val mark = nxTileMark(selected, LocalHomeRing.current, bare)
    return drawWithContent {
        drawContent()
        val r = NX_TILE_RADIUS.toPx()
        if (mark == NxTileMark.RING) {
            val gap = NX_TILE_RING_GAP.dp.toPx()
            val w = NX_TILE_RING_WIDTH.dp.toPx()
            drawRoundRect(ringGround, Offset(-gap / 2, -gap / 2), Size(size.width + gap, size.height + gap), CornerRadius(r + gap / 2), style = Stroke(gap))
            val o = gap + w / 2
            drawRoundRect(accent, Offset(-o, -o), Size(size.width + 2 * o, size.height + 2 * o), CornerRadius(r + o), style = Stroke(w))
        } else if (mark == NxTileMark.HAIRLINE) {
            val w = NX_TILE_HAIRLINE.toPx()
            drawRoundRect(ink, Offset(w / 2, w / 2), Size(size.width - w, size.height - w), CornerRadius(r - w / 2), style = Stroke(w))
        }
    }
}

/**
 * A tile's ground, clipped to its corner: what shows where it has no picture, or one that is loading or does not fill
 * it. A step off the page's black, so an empty tile still reads as a tile; a tile on a panel of that same colour passes
 * the next step up as [ground], or it would not show at all.
 */
@Composable
internal fun Modifier.nxTileGround(ground: Color = nxTileGroundColor(LocalNxColors.current)): Modifier = clip(NX_TILE_SHAPE).background(ground)
