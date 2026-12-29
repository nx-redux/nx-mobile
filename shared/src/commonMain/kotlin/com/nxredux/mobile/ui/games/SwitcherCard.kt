package com.nxredux.mobile.ui.games

import com.nxredux.mobile.options.PxRect
import com.nxredux.mobile.runner.PicturePlace
import kotlin.math.min

/** The widest the Game Switcher's card gets, as a share of the area's width. */
const val SWITCHER_CARD_MAX_WIDTH = 0.93f

/** The gap above the card. */
const val SWITCHER_CARD_TOP_DP = 12f

/** The card's corners, as a Carousel card's. */
const val SWITCHER_CARD_CORNER_DP = NX_CARD_CORNER

/** Room under the card for the name row and the info / hints row. */
const val SWITCHER_CARD_ROWS_DP = 76f

/**
 * The Game Switcher's card in [area], in the same pixel space, for a picture of [aspect] (width / height). The game's
 * process and the menu's both take it from here, so the shrinking picture lands on the menu's card.
 */
fun switcherCardRect(area: PxRect, aspect: Float, density: Float): PxRect {
    val shape = shapeOf(aspect, area)
    val room = area.height - (SWITCHER_CARD_TOP_DP + SWITCHER_CARD_ROWS_DP) * density
    val width = min(area.width * SWITCHER_CARD_MAX_WIDTH, room * shape)
    return PxRect(area.x + (area.width - width) / 2f, area.y + SWITCHER_CARD_TOP_DP * density, width, width / shape)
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

private fun shapeOf(aspect: Float, area: PxRect): Float =
    if (aspect.isFinite() && aspect > 0f) aspect else area.width / area.height
