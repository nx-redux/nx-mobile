package com.nxredux.mobile.ui.games

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nxredux.mobile.options.PxRect
import com.nxredux.mobile.runner.PicturePlace
import com.nxredux.mobile.ui.components.NX_TILE_HAIRLINE
import com.nxredux.mobile.ui.components.NX_TILE_HAIRLINE_ALPHA
import com.nxredux.mobile.ui.components.SWIPE_FLING_S
import com.nxredux.mobile.ui.theme.LocalNxColors
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** The Game Switcher's card's width, as a share of the area's: the rest is for the cards beside it to show in. */
const val SWITCHER_CARD_WIDTH = 0.6f

/** The widest the card gets, so it does not fill a large screen. */
const val SWITCHER_CARD_MAX_WIDTH_DP = 480f

/** The size of a card beside the one in focus, as a share of its. */
const val SWITCHER_CARD_SIDE_SCALE = 0.9f

/** The card's shape, whatever its picture's. */
private const val SWITCHER_CARD_ASPECT = 4f / 3f

/** The least gap above the card. */
const val SWITCHER_CARD_TOP_DP = 12f

/** The card's corners, as a Carousel card's. */
const val SWITCHER_CARD_CORNER_DP = NX_CARD_CORNER

/** Room under the card for the name row and the state / hints row. */
const val SWITCHER_CARD_ROWS_DP = 76f

/** Between two cards in the row. */
internal val SWITCHER_CARD_GAP = 8.dp

/**
 * The Game Switcher's card in focus in [area], in the same pixel space: a 4:3 box in the middle of the room over the
 * rows, the same for every game. As wide as [SWITCHER_CARD_WIDTH] of the area, unless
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
 * Whether a game's [picture] is on the screen of [area], the switcher's, and not in another window of a skin that
 * splits the screen: a card can't move from one to the other, so nothing shrinks or grows between them.
 */
fun switcherSharesScreen(area: PxRect, picture: PxRect): Boolean {
    val x = picture.x + picture.width / 2f
    val y = picture.y + picture.height / 2f
    return x >= area.x && x < area.x + area.width && y >= area.y && y < area.y + area.height
}

/**
 * Where the card grows to when its game comes back: [place] if it was written for this window size and is on [area]'s
 * screen ([switcherSharesScreen]), else the picture fitted and centred in [area].
 */
fun switcherGrowRect(area: PxRect, windowW: Int, windowH: Int, place: PicturePlace?, aspect: Float): PxRect {
    val at = place?.takeIf { it.windowW == windowW && it.windowH == windowH }?.let { PxRect(it.x, it.y, it.w, it.h) }
    if (at != null && switcherSharesScreen(area, at)) return at
    val shape = shapeOf(aspect, area)
    val width = min(area.width, area.height * shape)
    val height = width / shape
    return PxRect(area.x + (area.width - width) / 2f, area.y + (area.height - height) / 2f, width, height)
}

/**
 * A card at [box] in its area, [share] of the way to where its game's picture will be ([switcherGrowRect]). [inWindow]:
 * the same area in window px, which [place] is written in.
 */
fun switcherGrownBox(box: PxRect, inWindow: PxRect, windowW: Int, windowH: Int, place: PicturePlace?, aspect: Float, share: Float): PxRect {
    if (share <= 0f) return box
    val to = switcherGrowRect(inWindow, windowW, windowH, place, aspect)
    fun mix(from: Float, to: Float) = from + (to - from) * share
    return PxRect(mix(box.x, to.x - inWindow.x), mix(box.y, to.y - inWindow.y), mix(box.width, to.width), mix(box.height, to.height))
}

/**
 * [painter] filling [card] (px in [modifier]'s box, read as it draws), cut to its shape ([switcherCropRect]), corners
 * rounded by [radius] (read as it draws too). Drawn at the exact fractions of a pixel, not laid out: layout rounds to whole ones, and the game's
 * shrinking copy does not.
 */
@Composable
internal fun SwitcherCardPicture(painter: Painter, card: () -> PxRect, radius: () -> Dp, modifier: Modifier) {
    Spacer(modifier.drawWithCache {
        val shape = Path()
        onDrawBehind {
            val at = card()
            // An area too small for a card has none.
            if (at.width < 1f || at.height < 1f) return@onDrawBehind
            shape.reset()
            shape.addRoundRect(RoundRect(at.x, at.y, at.x + at.width, at.y + at.height, CornerRadius(radius().toPx())))
            // A plain colour has no size of its own.
            val own = painter.intrinsicSize.takeIf { it.isSpecified && it.width > 0f && it.height > 0f } ?: Size(at.width, at.height)
            val whole = switcherCropRect(at, own.width, own.height)
            // Scaled by the canvas: a bitmap's painter rounds the size it is given to whole pixels.
            clipPath(shape) {
                withTransform({ translate(whole.x, whole.y); scale(whole.width / own.width, whole.height / own.height, Offset.Zero) }) {
                    with(painter) { draw(own) }
                }
            }
        }
    })
}

/**
 * The hairline of the app's tiles ([NX_TILE_HAIRLINE]) inside [card]'s edge, over its picture, so a dark one keeps its
 * shape on the black page. [radius] and [alpha] are read as it draws.
 */
@Composable
internal fun SwitcherCardEdge(card: () -> PxRect, radius: () -> Dp, alpha: () -> Float, modifier: Modifier) {
    val ink = LocalNxColors.current.listText.copy(alpha = NX_TILE_HAIRLINE_ALPHA)   // role: a card's hairline
    Spacer(modifier.drawBehind {
        val at = card()
        val w = NX_TILE_HAIRLINE.toPx()
        if (at.width < 2 * w || at.height < 2 * w) return@drawBehind
        drawRoundRect(
            ink, Offset(at.x + w / 2, at.y + w / 2), Size(at.width - w, at.height - w),
            CornerRadius((radius().toPx() - w / 2).coerceAtLeast(0f)), style = Stroke(w), alpha = alpha(),
        )
    })
}

private fun shapeOf(aspect: Float, area: PxRect): Float =
    if (aspect.isFinite() && aspect > 0f) aspect else area.width / area.height

/**
 * The switcher's [count] cards lined up in [area] (px, from 0), [SWITCHER_CARD_GAP] between their edges: the
 * one in focus on [switcherCardSlot], the others [SWITCHER_CARD_SIDE_SCALE] of it, on its middle line. `at`: the card in
 * the middle, a fraction between two; a card's size and place follow from its distance to it alone, so
 * nothing jumps as the row moves.
 */
internal class SwitcherRow(private val area: PxRect, private val count: Int, density: Float) {
    /** The card in focus. */
    val slot: PxRect = switcherCardSlot(area, density)

    private val gap = SWITCHER_CARD_GAP.value * density

    /** From the middle of the card in focus to the next one's. */
    val step: Float = slot.width * (1f + SWITCHER_CARD_SIDE_SCALE) / 2f + gap

    /** From one card beside it to the one after. */
    private val sideStep = slot.width * SWITCHER_CARD_SIDE_SCALE + gap

    /** How far a finger's [drag] (px, right positive) moves the row, in cards: the one in the middle stays under the finger. */
    fun swipeMove(drag: Float): Float {
        if (slot.width < 1f) return 0f
        val d = abs(drag)
        val cards = if (d <= step) d / step else 1f + (d - step) / sideStep
        return if (drag > 0f) -cards else cards
    }

    /** [swipeMove]'s rate at [drag], cards per px. */
    fun swipeSlope(drag: Float): Float = if (slot.width < 1f) 0f else -1f / (if (abs(drag) <= step) step else sideStep)

    /**
     * The card a swipe from [start] comes to rest on, let go [drag] px along at [velocity] px/s: the nearest to where it
     * carries on to ([SWIPE_FLING_S]). At [flick] px/s or faster the drag's own way it is the next card at least: the
     * cards are wide, so a short flick would otherwise fall back.
     */
    fun swipeTarget(start: Float, drag: Float, velocity: Float, flick: Float): Int {
        val rest = (start + swipeMove(drag + velocity * SWIPE_FLING_S)).roundToInt()
        val from = start.roundToInt()
        val to = when {
            drag < 0f && velocity <= -flick -> maxOf(rest, from + 1)
            drag > 0f && velocity >= flick -> minOf(rest, from - 1)
            else -> rest
        }
        return to.coerceIn(0, count - 1)
    }

    /** Card [i]'s size, as a share of the one in focus. */
    fun scale(i: Int, at: Float): Float = 1f - (1f - SWITCHER_CARD_SIDE_SCALE) * min(abs(i - at), 1f)

    /** Where card [i] is drawn: exactly [slot] for the one in focus. */
    fun box(i: Int, at: Float): PxRect {
        val away = i - at
        val width = slot.width * scale(i, at)
        val height = slot.height * scale(i, at)
        val shift = away.coerceIn(-1f, 1f) * step + (away - away.coerceIn(-1f, 1f)) * sideStep
        return PxRect(slot.x + (slot.width - width) / 2f + shift, slot.y + (slot.height - height) / 2f, width, height)
    }

    fun cardAt(x: Float, y: Float, at: Float): Int? = (0 until count).firstOrNull {
        val box = box(it, at)
        x >= box.x && x < box.x + box.width && y >= box.y && y < box.y + box.height
    }

    /**
     * The cards in view and one more each way, so a card's picture is there before the card is; where there is no room
     * for a card, the one in focus alone.
     */
    fun near(at: Float): IntRange {
        if (slot.width < 1f) return at.roundToInt().coerceIn(0, count - 1).let { it..it }
        val first = (0 until count).firstOrNull { right(it, at) > 0f } ?: (count - 1)
        val last = (0 until count).lastOrNull { box(it, at).x < area.width } ?: 0
        return (first - 1).coerceAtLeast(0)..(last + 1).coerceAtMost(count - 1)
    }

    /**
     * How far from the area's start a fade may reach, for a frame of [inset] there: up to the card in focus, and past
     * the frame only as far as the first card has gone under it.
     */
    fun startRoom(at: Float, inset: Float): Float = min(slot.x, inset + (inset - box(0, at).x).coerceAtLeast(0f))

    /** [startRoom] at the area's end, for the last card. */
    fun endRoom(at: Float, inset: Float): Float = min(slot.x, inset + (right(count - 1, at) - (area.width - inset)).coerceAtLeast(0f))

    private fun right(i: Int, at: Float) = box(i, at).let { it.x + it.width }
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
