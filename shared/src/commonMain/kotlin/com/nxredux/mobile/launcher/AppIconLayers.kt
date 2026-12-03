package com.nxredux.mobile.launcher

import androidx.compose.ui.graphics.ImageBitmap
import kotlin.math.pow

/**
 * An adaptive icon unmasked, for a tile to fill itself with: [art], its two layers drawn whole (half as large again as the
 * square a launcher shows, [ADAPTIVE_ICON_SPAN]), and [ground], the colour along its background's edges, which the tile
 * takes around it, so the icon runs out into the tile. [light]: [ground] takes dark text ([appIconFillLight]).
 */
class AppIconLayers(val art: ImageBitmap, val ground: Int, val light: Boolean)

/** An adaptive icon's whole layer over the square a launcher shows of it (108 dp over 72). */
const val ADAPTIVE_ICON_SPAN = 1.5f

/** Relative luminance past which white text on a fill stops reading; set high, so most colours keep the UI's white. */
private const val LIGHT_FILL = 0.4

/** Whether a fill of [argb] (its average colour) takes dark text: its relative luminance past [LIGHT_FILL]. */
fun appIconFillLight(argb: Int): Boolean {
    fun lin(c: Int): Double = (c / 255.0).let { if (it <= 0.04045) it / 12.92 else ((it + 0.055) / 1.055).pow(2.4) }
    val l = 0.2126 * lin(argb shr 16 and 0xFF) + 0.7152 * lin(argb shr 8 and 0xFF) + 0.0722 * lin(argb and 0xFF)
    return l > LIGHT_FILL
}
