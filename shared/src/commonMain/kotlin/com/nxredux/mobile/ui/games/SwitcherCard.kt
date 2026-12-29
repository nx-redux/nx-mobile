package com.nxredux.mobile.ui.games

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nxredux.mobile.options.PxRect
import com.nxredux.mobile.runner.PicturePlace
import kotlin.math.max
import kotlin.math.min

/** The Game Switcher's card's width, as a share of the area's: the rest is for the cards beside it to show in. */
const val SWITCHER_CARD_WIDTH = 0.6f

/** The widest the card gets, so it does not fill a large screen. */
const val SWITCHER_CARD_MAX_WIDTH_DP = 480f

/** The card's shape, whatever its picture's. */
private const val SWITCHER_CARD_ASPECT = 4f / 3f

/** The least gap above the card. */
const val SWITCHER_CARD_TOP_DP = 12f

/** The card's corners, as a Carousel card's. */
const val SWITCHER_CARD_CORNER_DP = NX_CARD_CORNER

/** Room under the card for the name row and the info / hints row. */
const val SWITCHER_CARD_ROWS_DP = 76f

/** Between two cards in the row. */
internal val SWITCHER_CARD_GAP = 8.dp

/**
 * The Game Switcher's card in [area], in the same pixel space: a 4:3 box in the middle of the room over the rows, the
 * same for every game so the cards line up evenly. As wide as [SWITCHER_CARD_WIDTH] of the area, unless
 * [SWITCHER_CARD_MAX_WIDTH_DP] or the room's height allows less; empty where there is no room. The game's process and
 * the menu's both take it from here, so the shrinking picture lands on the menu's card.
 */
fun switcherCardSlot(area: PxRect, density: Float): PxRect {
    val room = (area.height - (SWITCHER_CARD_TOP_DP + SWITCHER_CARD_ROWS_DP) * density).coerceAtLeast(0f)
    val width = minOf(area.width * SWITCHER_CARD_WIDTH, SWITCHER_CARD_MAX_WIDTH_DP * density, room * SWITCHER_CARD_ASPECT)
    val height = width / SWITCHER_CARD_ASPECT
    return PxRect(area.x + (area.width - width) / 2f, area.y + SWITCHER_CARD_TOP_DP * density + (room - height) / 2f, width, height)
}

/**
 * Where the whole of a [width] x [height] picture lies to fill [card]: evenly scaled and centred, what runs past the card
 * to be cut off. Both processes crop by it, so the game's copy and the menu's card show the same part.
 */
fun switcherCropRect(card: PxRect, width: Float, height: Float): PxRect {
    val scale = max(card.width / width, card.height / height)
    return PxRect(card.x + (card.width - width * scale) / 2f, card.y + (card.height - height * scale) / 2f, width * scale, height * scale)
}

/**
 * Where the card grows to when its game comes back: [place] if it was written for this window size, else the picture
 * fitted and centred in [area].
 */
fun switcherGrowRect(area: PxRect, windowW: Int, windowH: Int, place: PicturePlace?, aspect: Float): PxRect {
    if (place != null && place.windowW == windowW && place.windowH == windowH) {
        return PxRect(place.x, place.y, place.w, place.h)
    }
    val shape = shapeOf(aspect, area)
    val width = min(area.width, area.height * shape)
    val height = width / shape
    return PxRect(area.x + (area.width - width) / 2f, area.y + (area.height - height) / 2f, width, height)
}

/**
 * [painter] filling [card] (px in [modifier]'s box), cut to its shape ([switcherCropRect]), corners rounded by [radius].
 * Drawn at the exact fractions of a pixel, not laid out: layout rounds to whole ones, and the game's shrinking copy does not.
 */
@Composable
internal fun SwitcherCardPicture(painter: Painter, card: PxRect, radius: Dp, modifier: Modifier) {
    Spacer(modifier.drawWithCache {
        val shape = Path().apply {
            addRoundRect(RoundRect(card.x, card.y, card.x + card.width, card.y + card.height, CornerRadius(radius.toPx())))
        }
        onDrawBehind {
            // An area too small for a card has none.
            if (card.width < 1f || card.height < 1f) return@onDrawBehind
            // A plain colour has no size of its own.
            val own = painter.intrinsicSize.takeIf { it.isSpecified && it.width > 0f && it.height > 0f } ?: Size(card.width, card.height)
            val whole = switcherCropRect(card, own.width, own.height)
            // Scaled by the canvas: a bitmap's painter rounds the size it is given to whole pixels.
            clipPath(shape) {
                withTransform({ translate(whole.x, whole.y); scale(whole.width / own.width, whole.height / own.height, Offset.Zero) }) {
                    with(painter) { draw(own) }
                }
            }
        }
    })
}

private fun shapeOf(aspect: Float, area: PxRect): Float =
    if (aspect.isFinite() && aspect > 0f) aspect else area.width / area.height

/**
 * The Full screen switcher's [count] cards lined up in [area] (px, from 0), [SWITCHER_CARD_GAP] apart: each the same
 * [switcherCardSlot] shifted sideways. `at`: the card in focus, a fraction between
 * two; `drag`: the finger's shift on top, px.
 */
internal class SwitcherRow(private val area: PxRect, private val count: Int, density: Float) {
    /** A card while it is in focus. */
    val slot: PxRect = switcherCardSlot(area, density)

    /** From one card to the next. */
    val step: Float = slot.width + SWITCHER_CARD_GAP.value * density

    /** How far card [i] is from its place in focus: exactly 0 for the card there. */
    fun shift(i: Int, at: Float): Float = (i - at) * step

    fun cardAt(x: Float, y: Float, at: Float, drag: Float): Int? =
        if (y < slot.y || y >= slot.y + slot.height) null
        else (0 until count).firstOrNull { x >= left(it, at, drag) && x < right(it, at, drag) }

    /** The cards in view and one more each way, so a card's picture is there before the card is. */
    fun near(at: Float, drag: Float): IntRange {
        val first = (0 until count).firstOrNull { right(it, at, drag) > 0f } ?: count - 1
        val last = (0 until count).lastOrNull { left(it, at, drag) < area.width } ?: 0
        return (first - 1).coerceAtLeast(0)..(last + 1).coerceAtMost(count - 1)
    }

    /**
     * How far from the area's start a fade may reach, for a frame of [inset] there: up to the card in focus, and past
     * the frame only as far as the first card has gone under it.
     */
    fun startRoom(at: Float, drag: Float, inset: Float): Float = min(slot.x, inset + (inset - left(0, at, drag)).coerceAtLeast(0f))

    /** [startRoom] at the area's end, for the last card. */
    fun endRoom(at: Float, drag: Float, inset: Float): Float =
        min(slot.x, inset + (right(count - 1, at, drag) - (area.width - inset)).coerceAtLeast(0f))

    private fun left(i: Int, at: Float, drag: Float) = slot.x + shift(i, at) + drag

    private fun right(i: Int, at: Float, drag: Float) = left(i, at, drag) + slot.width
}

private const val MINUTE_MS = 60_000L
private const val HOUR_MS = 60 * MINUTE_MS
private const val DAY_MS = 24 * HOUR_MS

/** The state under the cards, beside the hints: the [live] game's, else when its resume point was saved; null without one. */
fun switcherCardState(live: Boolean, savedAt: Long?, now: Long): String? {
    if (live) return "Playing now"
    val age = now - (savedAt ?: return null)
    return when {
        age < MINUTE_MS -> "Saved just now"
        age < HOUR_MS -> "Saved ${age / MINUTE_MS} min ago"
        age < DAY_MS -> "Saved ${age / HOUR_MS} h ago"
        else -> "Saved ${age / DAY_MS} d ago"
    }
}

/** When the first of [saves] next changes its [switcherCardState] after [now]; null with none. */
internal fun nextSavedChange(now: Long, saves: Iterable<Long>): Long? = saves.minOfOrNull { savedAt ->
    val age = (now - savedAt).coerceAtLeast(0)
    val unit = if (age < HOUR_MS) MINUTE_MS else if (age < DAY_MS) HOUR_MS else DAY_MS
    savedAt + (age / unit + 1) * unit
}
