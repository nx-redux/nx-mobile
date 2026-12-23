package com.nxredux.mobile.ui.games

import android.graphics.Bitmap
import coil3.size.Size
import coil3.transform.Transformation

/** [homeLetterbox] on the decoded bitmap: its picture cut out of the black bars, or the bitmap as it is. */
private object LetterboxTrim : Transformation() {
    override val cacheKey: String = "nx.letterboxTrim"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        val w = input.width
        val h = input.height
        // One row and one column buffer, read from the edges inward: only the bars and the picture's first line are read.
        val row = IntArray(w)
        val col = IntArray(h)
        val crop = homeLetterboxBy(
            w, h,
            rowHasPicture = { y -> input.getPixels(row, 0, w, 0, y, w, 1); lineHasPicture(row, 0, 1, w) },
            colHasPicture = { x, top, bottom -> input.getPixels(col, 0, 1, x, top, 1, bottom - top); lineHasPicture(col, 0, 1, bottom - top) },
        ) ?: return input.toHardware(own = false)
        return Bitmap.createBitmap(input, crop.left, crop.top, crop.right - crop.left, crop.bottom - crop.top).toHardware(own = true)
    }
}

/**
 * This bitmap as a hardware one, which a painter draws without a second copy in the app's memory (nothing reads a
 * trimmed frame's pixels after the trim); this one as it is when the copy fails. [own]: this copy is the trim's own, so
 * it goes at once rather than waiting for the collector.
 */
private fun Bitmap.toHardware(own: Boolean): Bitmap {
    val copy = copy(Bitmap.Config.HARDWARE, false) ?: return this
    if (own) recycle()
    return copy
}

internal actual fun homeCoverTrim(): Transformation = LetterboxTrim
