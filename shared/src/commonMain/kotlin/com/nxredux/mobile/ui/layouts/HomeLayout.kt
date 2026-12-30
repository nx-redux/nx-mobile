package com.nxredux.mobile.ui.layouts

import androidx.compose.runtime.compositionLocalOf
import com.nxredux.mobile.ui.components.MENU_TAB_ROW_HEIGHT
import com.nxredux.mobile.ui.components.PAGE_INSET_TOUCH

/** Home's discovery shelves, in page order, with their labels; [RECENT] and [TRY]: Home Grid's games played last and its suggestions. */
enum class HomeShelf(val label: String) { NEW("New"), NOT_STARTED("Not started"), PICK_UP("Pick up again"), MOST_PLAYED("Most played"), TRY("Try this"), RECENT("Recent") }

internal fun homeInsetStart(f: HomeFrame): Float = f.insetStart ?: PAGE_INSET_TOUCH

internal fun homeInsetEnd(f: HomeFrame): Float = f.insetEnd ?: PAGE_INSET_TOUCH

/**
 * Body bounds and layout flags as last measured ([w] × [h] dp between the bars).
 * [homeGrid]: Home Grid, sized by [homeGridUnits]. [inSkin] disables the TV face; [nameLine] and [topRow] control reserved header space.
 */
data class HomeFrame(
    val w: Float, val h: Float, val portrait: Boolean,
    val insetStart: Float? = null, val insetEnd: Float? = null, val inSkin: Boolean = false, val edge: Float = 0f,
    val hints: Boolean = true,
    val landscape: Boolean = false,
    val twoLineName: Boolean = false,
    val smallFacts: Boolean = false,
    val nameLine: Boolean = true,
    val topRow: Boolean = true,
    val row: Float = MENU_TAB_ROW_HEIGHT.value,
    val fontScale: Float = 1f,
    val homeGrid: Boolean = false,
)

val LocalBottomHints = compositionLocalOf { true }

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
