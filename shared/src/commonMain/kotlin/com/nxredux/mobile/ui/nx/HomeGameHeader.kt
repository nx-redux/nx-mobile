package com.nxredux.mobile.ui.nx

import com.nxredux.mobile.ui.gamesTabHeaderHeight

/**
 * Where List and Minimal Home's names start, dp: under the header on a handheld, as tall as the Games tab's
 * ([gamesTabHeaderHeight]) so both pages' names start alike, never above the icons' room ([iconsRoom]); a tablet
 * ([tv]) has no header (its dock holds the stats), so its names start under the icons.
 */
internal fun homeListTop(f: HomeFrame, tv: Boolean, iconsRoom: Float): Float = if (tv) iconsRoom else maxOf(iconsRoom, gamesTabHeaderHeight(f))
