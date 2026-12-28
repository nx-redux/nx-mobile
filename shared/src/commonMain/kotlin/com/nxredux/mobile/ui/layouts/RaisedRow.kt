package com.nxredux.mobile.ui.layouts

import kotlin.math.roundToInt
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.nxredux.mobile.ui.components.LocalCarouselWhole
import com.nxredux.mobile.ui.components.FollowSelection
import com.nxredux.mobile.ui.components.ItemSlots
import com.nxredux.mobile.ui.components.SWIPE_FLING_S
import com.nxredux.mobile.ui.components.horizontalSwipe
import com.nxredux.mobile.ui.components.rememberItemTaps
import com.nxredux.mobile.ui.components.rememberShownPosition
import com.nxredux.mobile.ui.games.backdropFocusAlpha
import com.nxredux.mobile.ui.screenFrame
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.min

/** The lifted item's width, of the body's. */
internal const val RAISED_SHARE = 0.8f
/** The strip's items against the lifted one. */
internal const val RAISED_STRIP_SCALE = 0.3f
/** Between the lifted item and the strip under it, dp: the lift. */
internal const val RAISED_GAP = 24f
/** Between two strip items, dp. */
internal const val RAISED_STRIP_GAP = 10f
/** A strip item's opacity: the lifted one is the selection. */
private const val RAISED_STRIP_ALPHA = 0.55f

/**
 * The lifted row's measures in a box [areaDp] tall and [bodyW] wide for items of [aspect] (width over height), dp: the
 * lifted item [bigW] x [bigH] at [bigTop], centred across on [centreX]; the strip's items [RAISED_STRIP_SCALE] of it,
 * their centres [pitch] apart from the lifted one's, on the line [stripCentreY]. The lifted item is [RAISED_SHARE] of
 * the width, smaller where it and the strip would not keep [CAROUSEL_BLOCK_MARGIN] over and under the block, which is
 * centred in the box.
 */
internal data class RaisedGeometry(
    val bigW: Float, val bigH: Float, val bigTop: Float, val centreX: Float, val pitch: Float, val stripCentreY: Float,
) {
    val bigCentreY: Float get() = bigTop + bigH / 2

    /** The steps out an item is drawn: past the box's half width, one more. */
    fun reach(bodyW: Float): Float = if (pitch <= 0f) 1f else ceil(bodyW / 2 / pitch) + 1f
}

internal fun raisedGeometry(areaDp: Float, bodyW: Float, aspect: Float): RaisedGeometry {
    val a = aspect.coerceAtLeast(0.1f)
    var w = RAISED_SHARE * bodyW
    var h = w / a
    val room = areaDp - 2 * CAROUSEL_BLOCK_MARGIN - RAISED_GAP
    if (h * (1 + RAISED_STRIP_SCALE) > room) {
        h = (room / (1 + RAISED_STRIP_SCALE)).coerceAtLeast(0f)
        w = h * a
    }
    val small = h * RAISED_STRIP_SCALE
    val top = (areaDp - h - RAISED_GAP - small) / 2
    return RaisedGeometry(w, h, top, bodyW / 2, w * RAISED_STRIP_SCALE + RAISED_STRIP_GAP, top + h + RAISED_GAP + small / 2)
}

/**
 * Where an item [d] steps from the shown position (index − position) sits in the lifted row: (centre x offset, centre
 * y, scale). The selection lifted out at full size; the others in the strip under it, the previous ones to the left of
 * the hole it left and the next ones to the right; between, the item rises and grows (or sinks and shrinks) as it
 * slides, its x moving linearly so the strip runs on.
 */
internal fun raisedPlace(g: RaisedGeometry, d: Float): Triple<Float, Float, Float> {
    val t = min(1f, abs(d))
    val y = g.bigCentreY + (g.stripCentreY - g.bigCentreY) * t
    val scale = 1f + (RAISED_STRIP_SCALE - 1f) * t
    return Triple(d * g.pitch, y, scale)
}

/**
 * A narrow box's Carousel on two screens (no caption, [captionHidden]; [raisedRowShown]): the selection lifted out
 * large above a strip of the others ([raisedGeometry], [raisedPlace]). It slides with the selection ([NxMotion.FOLLOW],
 * [NxMenuEasing]) and follows a finger dragged across it; a tap on a strip item selects it, a tap on the lifted one opens it, a long press calls
 * [onLongPress]. [item] draws item i in the lifted item's box (scaled for the strip); `lit` is whether it is the
 * selection, `distance` its steps from the shown position (read at draw time).
 */
@Composable
internal fun RaisedRow(
    count: Int, selectedIndex: () -> Int, g: RaisedGeometry, bodyW: Float,
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?,
    vararg keys: Any?,
    focus: () -> Float = { 1f },
    item: @Composable BoxScope.(i: Int, lit: Boolean, distance: () -> Float) -> Unit,
) {
    if (count <= 0 || g.bigW <= 1f || g.bigH <= 1f) return
    val pos = rememberRowPosition(selectedIndex, count, *keys)
    FollowSelection(pos, selectedIndex, count)
    // While a finger drags the row: the position it shows (NaN otherwise, the animated one).
    val dragPos = remember(pos) { mutableFloatStateOf(Float.NaN) }
    val at = rememberShownPosition(pos, dragPos)
    val pitch by rememberUpdatedState(g.pitch)
    val taps = rememberItemTaps(selectedIndex, count, onSelect, onOpen, onLongPress)
    val hasLongPress = onLongPress != null
    val reach = g.reach(bodyW)
    val window by remember(at, count, reach) { derivedStateOf { rowComposeWindow(at(), count, reach) } }
    val slots = remember { ItemSlots() }.of(window)
    val sel = selectedIndex().coerceIn(0, count - 1)
    val whole = LocalCarouselWhole.current
    // A drag across moves the strip a pitch an item; on release it settles on the nearest, carrying the finger's speed.
    Box(
        Modifier.fillMaxSize().horizontalSwipe(
            key = pos, value = pos, live = dragPos, perDp = -1f / g.pitch.coerceAtLeast(1f),
            lo = 0f, hi = (count - 1).toFloat(), give = 0.5f,
            target = { start, drag, velocity ->
                val i = (start - (drag + velocity * SWIPE_FLING_S) / pitch.coerceAtLeast(1f)).roundToInt().coerceIn(0, count - 1)
                i to i.toFloat()
            },
            onSelect = { taps.swipeSelect(it) },
        ).rowEdgeFade(screenFrame()),
    ) {
        for (i in window) key(slots.getValue(i)) {
            val distance = remember(i, at) { { i - at() } }
            Box(
                Modifier
                    .offset { IntOffset((g.centreX - g.bigW / 2).dp.roundToPx(), 0) }
                    .size(g.bigW.dp, g.bigH.dp)
                    .graphicsLayer {
                        val d = i - at()
                        val (x, y, s) = raisedPlace(g, d)
                        translationX = x.dp.toPx()
                        translationY = (y - g.bigH / 2).dp.toPx()
                        scaleX = s
                        scaleY = s
                        alpha = if (abs(d) >= reach) 0f else if (whole(i)) 1f else backdropFocusAlpha(1f + (RAISED_STRIP_ALPHA - 1f) * min(1f, abs(d)), focus(), RAISED_STRIP_ALPHA)
                    }
                    .shownItemTaps(i, taps, hasLongPress) { abs(i - at()) < reach },
            ) {
                item(i, i == sel, distance)
            }
        }
    }
}

/**
 * Whether a Carousel here is the lifted row ([RaisedRow]): no caption (two screens), art of [aspect] at least
 * [RAISED_MIN_ASPECT] wide, and a box not much wider than tall
 * ([RAISED_MAX_RATIO]: the skin's bottom screen, near square), where a row across would leave its items small; a wide
 * one (a 4:3 bottom screen, about 1.6 between its rows) keeps the row.
 */
@Composable
internal fun raisedRowShown(bodyW: Float, areaDp: Float, aspect: Float): Boolean =
    captionHidden() && aspect >= RAISED_MIN_ASPECT && areaDp > 0f && bodyW / areaDp < RAISED_MAX_RATIO

/**
 * The least art shape, width over height, that takes the lifted row: landscape-like art (Landscape cards, Wheel logos),
 * which a row across leaves thin; Square, Portrait, box art and Mix keep the row, their cards grown ([captionlessCarouselPlace]).
 */
internal const val RAISED_MIN_ASPECT = 2f

/**
 * Whether a captionless Carousel here grows its cards into the caption's room ([captionlessCarouselPlace]): a box not
 * much wider than tall ([RAISED_MAX_RATIO]: the skin's bottom screen), where the usual card would be small; a regular
 * one (a 4:3 bottom screen) keeps the usual size, centred.
 */
internal fun narrowCarouselBox(bodyW: Float, areaDp: Float): Boolean = areaDp > 0f && bodyW / areaDp < RAISED_MAX_RATIO

/** The widest box, width over height, that takes the lifted row. */
internal const val RAISED_MAX_RATIO = 1.25f
