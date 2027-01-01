package com.nxredux.mobile.runner

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File

/** An all black PNG of a save state's picture size is a few KB: a larger file has something in it and is not decoded. */
private const val BLACK_MAX_BYTES = 16 * 1024L

/** The brightest a colour channel of a black screen gets: video black is 16. */
private const val BLACK_MAX_LEVEL = 16

/** Whether [file], a save state's picture, is a black screen (a game left while it loads or fades). Blocking I/O. */
internal fun isBlackPicture(file: File): Boolean {
    if (file.length() !in 1..BLACK_MAX_BYTES) return false
    return runCatching {
        val bmp: Bitmap = BitmapFactory.decodeFile(file.path) ?: return false
        try {
            val row = IntArray(bmp.width)
            (0 until bmp.height).all { y -> bmp.getPixels(row, 0, bmp.width, 0, y, bmp.width, 1); isBlack(row) }
        } finally { bmp.recycle() }
    }.getOrDefault(false)
}

/** Whether every ARGB pixel of [pixels] is black. */
internal fun isBlack(pixels: IntArray): Boolean =
    pixels.all { p -> (p shr 16 and 0xff) <= BLACK_MAX_LEVEL && (p shr 8 and 0xff) <= BLACK_MAX_LEVEL && (p and 0xff) <= BLACK_MAX_LEVEL }
