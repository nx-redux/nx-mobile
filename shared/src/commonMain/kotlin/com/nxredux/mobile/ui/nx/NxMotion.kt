package com.nxredux.mobile.ui.nx

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.tween

/** The app's one easing (CSS cubic-bezier(.2,.8,.2,1)): there almost at once, then settling, so a move answers the press. */
internal val NxMenuEasing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)

/**
 * The app's timings, each named by what moves. A step says how long (ms) and its function gives the whole spec on
 * [NxMenuEasing]; [fade] alone is linear. A drag's release and a scroll use springs, not these.
 *
 * Set apart, each beside its own code: the page slide, a Minimal folder's morph, the Backdrop's crossfade, the wrong
 * PIN's shake, the spinner and the caret.
 */
internal object NxMotion {
    /** A small control changing under the finger or the pad, and anything small leaving: short, as the pad repeats it. */
    const val QUICK = 120
    /** The selection's pill moving to the next row, and a colour that changes with the selection. */
    const val GLIDE = 150
    /** A panel or a notice arriving, a box changing size, a drawer leaving (quicker than it came). */
    const val SETTLE = 180
    /** Something crossing the screen: a drawer or the keyboard arriving, the tab row, a widget to its new cell. */
    const val TRAVEL = 220
    /** The content following the selection, in every layout. */
    const val FOLLOW = 300

    fun <T> quick(): TweenSpec<T> = tween(QUICK, easing = NxMenuEasing)
    fun <T> glide(): TweenSpec<T> = tween(GLIDE, easing = NxMenuEasing)
    fun <T> settle(): TweenSpec<T> = tween(SETTLE, easing = NxMenuEasing)
    fun <T> travel(): TweenSpec<T> = tween(TRAVEL, easing = NxMenuEasing)
    fun <T> follow(): TweenSpec<T> = tween(FOLLOW, easing = NxMenuEasing)
    /** A scrim or a picture coming or going in place, with nothing moving. */
    fun <T> fade(): TweenSpec<T> = tween(GLIDE, easing = LinearEasing)
}
