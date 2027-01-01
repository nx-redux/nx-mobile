package com.nxredux.mobile.runner

import com.nxredux.mobile.options.ScreenScaling
import kotlin.math.roundToInt

/** A resume's screenshot, [width] x [height], and where the game's picture was in its window when it was taken. */
internal class ResumeShot(private val width: Int, private val height: Int, private val place: PicturePlace?) {
    /**
     * The frame size to lay the picture out from before the core's first frame, in a [windowW] x [windowH] window. Native
     * draws a whole multiple of the core's own frame, not known yet: the size it was drawn at stands for that frame, as
     * the multiple is the same in a window of the same size. Null when that is not known.
     */
    fun frame(scaling: ScreenScaling, windowW: Int, windowH: Int): Pair<Int, Int>? {
        if (width <= 0 || height <= 0) return null
        if (scaling != ScreenScaling.NATIVE) return width to height
        val at = place?.takeIf { it.windowW == windowW && it.windowH == windowH } ?: return null
        return (at.w.roundToInt() to at.h.roundToInt()).takeIf { it.first > 0 && it.second > 0 }
    }
}
