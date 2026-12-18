package com.nxredux.mobile.ui.nx

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import kotlin.math.floor
import kotlin.math.min

/** Home's discovery shelves, in page order, with their labels. */
enum class HomeShelf(val label: String) { NEW("New"), NOT_STARTED("Not started"), PICK_UP("Pick up again"), MOST_PLAYED("Most played") }

internal fun homeInsetStart(f: HomeFrame): Float = f.insetStart ?: PAGE_INSET_TOUCH

internal fun homeInsetEnd(f: HomeFrame): Float = f.insetEnd ?: PAGE_INSET_TOUCH

/**
 * Body bounds and layout flags as last measured ([w] × [h] dp between the bars).
 * [inSkin] disables the TV face; [nameLine] and [topRow] control reserved header space.
 */
data class HomeFrame(
    val w: Float, val h: Float, val portrait: Boolean,
    val insetStart: Float? = null, val insetEnd: Float? = null, val inSkin: Boolean = false, val edge: Float = 0f,
    val hints: Boolean = true,
    val landscape: Boolean = false,
    val twoLineName: Boolean = false,
    val nameLine: Boolean = true,
    val topRow: Boolean = true,
    val row: Float = MENU_TAB_ROW_HEIGHT.value,
)

val LocalBottomHints = compositionLocalOf { true }

/** Home's caption fade (Continue, a lit pinned game) covers the card's bottom 80%. */
internal const val HOME_CAPTION_SHARE = 0.8f
private const val HOME_CAPTION_EDGE = 0.92f   // its alpha at the bottom edge
private const val HOME_CAPTION_POWER = 3f     // eased: dark further up than the Grid's linear one

/**
 * Home's caption fade of [ground] over the element's bounds (size it to [HOME_CAPTION_SHARE] of the card): the Continue
 * card's and a lit pinned game's, one fade for both ([nxEasedFade]: edge 0.92, power 3, 20 stops).
 */
internal fun Modifier.homeCaptionFade(ground: Color): Modifier = nxEasedFade(ground, HOME_CAPTION_EDGE, power = HOME_CAPTION_POWER)

/** Continue's picture zoom: 1.15× over its Crop fill, so a game's black screen border falls outside the card. */
internal const val HOME_CONTINUE_ZOOM = 1.15f
/** The zoom's pivot, (0.5, 0.4) of the card: the same point the Crop frames the picture at (40% from the top). */
internal const val HOME_CONTINUE_PIVOT_X = 0.5f
internal const val HOME_CONTINUE_PIVOT_Y = 0.4f

/**
 * Pick a game's NX mark box: the square the 108-unit mark is drawn in (contain), so the drawn mark (44.13 units with
 * its strokes) is 60% of the card's [cardH].
 */
internal fun homeMarkBox(cardH: Float): Float = 0.6f * cardH * 108f / 44.13f

/** The mark's alpha: the ink at 10%. */
internal const val HOME_MARK_ALPHA = 0.10f

/** A Home title tile's name: its line height, times its size (the tiles' text line height). */
private const val HOME_TITLE_LINE = 1.15f

/**
 * The room a lit Home title tile keeps free at its bottom for its caption: the info line's 14 dp line (times [scale],
 * the text scale) and 8 more, so the centred name never runs into it.
 */
internal fun homeTitleCaptionRoom(scale: Float): Float = 14f * scale + 8f

/**
 * How many lines a Home title tile's name at [titleSp] (times [scale]) takes in a tile [tileH] tall, less [captionRoom]
 * at the bottom ([homeTitleCaptionRoom] when lit with its info line): as many as fit, at most [maxLines], at least one.
 */
internal fun homeTitleLines(tileH: Float, titleSp: Float, captionRoom: Float, maxLines: Int, scale: Float = 1f): Int =
    min(maxLines, floor((tileH - captionRoom) / (titleSp * HOME_TITLE_LINE * scale) + 1e-4f).toInt()).coerceAtLeast(1)

/**
 * How far up a Home caption (Continue, a pinned game) may reach, of the card's height: its top at 52% keeps the
 * text inside the [homeCaptionFade] (the bottom 80%, so 65% of the way up it) where it is still at least 0.35 dark at
 * the very top of a wrapped name, darker down its lines; the wrapped name also carries [titleShadow]. The Fold cover's
 * 114 dp pins just hold 2 lines over the 13 sp info line (58 of 59.3 dp).
 */
internal const val HOME_CAPTION_WRAP_SHARE = 0.52f

/**
 * How many lines a Home caption's title takes in a card [cardH] dp tall: the title's line is [titleLine] dp and
 * everything under it (the gaps, the info and subtitle lines, the bottom padding) [below] dp, all at the drawn text
 * scale. As many as keep the bottom-anchored block within [HOME_CAPTION_WRAP_SHARE] of the card, at most [maxLines] (2),
 * at least one: a short card keeps the one ellipsized line.
 */
internal fun homeCaptionTitleLines(cardH: Float, titleLine: Float, below: Float, maxLines: Int = 2): Int {
    if (titleLine <= 0f) return 1
    return min(maxLines, floor((HOME_CAPTION_WRAP_SHARE * cardH - below) / titleLine + 1e-4f).toInt()).coerceAtLeast(1)
}
