package com.nxredux.mobile.ui.components

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.nxredux.mobile.ui.pad.LocalInSkin

/**
 * The margin a touch-only phone's screen keeps from the device's edge, dp, which runs nearly to it; with a controller
 * ([LocalControllerConnected]: a handheld's own, or one the phone clips into) the screen sits in a frame already, so
 * its pages go without it: above and below the main menu's rows, and at the sides ([PAGE_INSET_FRAMED]).
 */
internal const val SCREEN_EDGE = 12f

/** The thin black frame a framed screen (a controller or the pad skin) draws round every page, dp, in place of [SCREEN_EDGE]. */
internal const val FRAMED_SCREEN_EDGE = 5f

/**
 * With a controller or inside a pad skin's frame, on any screen: the frame and its bezel being a margin already, only
 * [FRAMED_SCREEN_EDGE], a highlight's room ([nxListInset]) and a hair, so the pill clears the frame.
 */
internal const val PAGE_INSET_FRAMED = 20f

/** A touch-only device's side inset, dp, on any screen: [SCREEN_EDGE], a highlight's room ([nxListInset]) and a hair. */
internal const val PAGE_INSET_TOUCH = 27f

/** One side's inset from the screen's edge, dp: the page [inset], or the camera [cutout] on that side when deeper. */
internal fun pageInsetSide(inset: Float, cutout: Float): Float = maxOf(inset, cutout)

/**
 * A screen's side insets, each from the screen's edge ([nxPageInset]): where text, titles, tab words, tiles, captions,
 * hint glyphs and top icons start ([start]) and end ([end]). Only a highlight behind a word (the pill, the focus plate)
 * reaches [nxListInset] outside them, from [pillStart] / [pillEnd]; on the camera side it may run under the hole.
 */
internal data class PageInset(val start: Dp, val end: Dp) {
    /** A highlight's edge on the start side: [nxListInset] outside [start]. Never content's. */
    val pillStart: Dp get() = start - nxListInset()
    /** A highlight's edge on the end side: [nxListInset] outside [end]. Never content's. */
    val pillEnd: Dp get() = end - nxListInset()
}

/**
 * Every screen's side insets (the in-game menu's too, not the game screen's), from the screen's edge: [PAGE_INSET_TOUCH]
 * on each side, or inside a pad skin's frame ([LocalInSkin]) or with a controller [PAGE_INSET_FRAMED]; or the camera
 * cutout on that side when deeper ([pageInsetSide]; upright the hole is in the status bar). The page roots pad only the
 * vertical cutout ([nxScreenInsets]), so the side cutout counts here, once. A 3-button navigation bar on a side is a
 * visible edge the roots pad by: the inset is measured from it, and the cutout counts past it.
 */
@Composable
internal fun nxPageInset(): PageInset {
    val inSkin = LocalInSkin.current
    val inset = if (inSkin || LocalControllerConnected.current) PAGE_INSET_FRAMED else PAGE_INSET_TOUCH
    val density = LocalDensity.current
    val dir = LocalLayoutDirection.current
    val cutout = WindowInsets.displayCutout
    val bars = restingSystemBars()
    // in a skin's glass a side cutout is under the shell beside it, never the page
    val left = if (inSkin) 0f else with(density) { (cutout.getLeft(this, dir) - bars.getLeft(this, dir)).coerceAtLeast(0).toDp().value }
    val right = if (inSkin) 0f else with(density) { (cutout.getRight(this, dir) - bars.getRight(this, dir)).coerceAtLeast(0).toDp().value }
    val (start, end) = if (dir == LayoutDirection.Ltr) left to right else right to left
    return PageInset(pageInsetSide(inset, start).dp, pageInsetSide(inset, end).dp)
}

/**
 * The insets a page root pads by: the system bars, and the cutout above and below only. The side cutout is left to
 * [nxPageInset], so the page lays out from the screen's edge and its backgrounds reach it.
 */
@Composable
internal fun nxScreenInsets(): WindowInsets = restingSystemBars().union(WindowInsets.displayCutout.only(WindowInsetsSides.Vertical))
