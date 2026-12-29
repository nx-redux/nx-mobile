package com.nxredux.mobile.runner

/** Where a game's picture sat ([x], [y], [w], [h]) in a window of [windowW] x [windowH] pixels. */
data class PicturePlace(val windowW: Int, val windowH: Int, val x: Float, val y: Float, val w: Float, val h: Float) {
    /** One line, space separated. */
    fun encode(): String = "$windowW $windowH $x $y $w $h"

    companion object {
        /** Null for damaged text. */
        fun decode(text: String): PicturePlace? {
            val parts = text.split(' ')
            if (parts.size != 6) return null
            val windowW = parts[0].toIntOrNull() ?: return null
            val windowH = parts[1].toIntOrNull() ?: return null
            val values = parts.drop(2).map { part -> part.toFloatOrNull()?.takeIf { it.isFinite() } ?: return null }
            val (x, y, w, h) = values
            if (windowW <= 0 || windowH <= 0 || w <= 0f || h <= 0f) return null
            return PicturePlace(windowW, windowH, x, y, w, h)
        }
    }
}
