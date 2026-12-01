package com.nxredux.mobile.ui

import coil3.Extras
import coil3.PlatformContext
import coil3.decode.Decoder
import coil3.request.ImageRequest
import coil3.size.Scale
import kotlin.math.roundToInt

/** How a tile draws its picture, so a decode can keep only the part it shows. */
enum class TileCropAnchor {
    /** Scaled to cover the tile, centred (ContentScale.Crop). */
    CENTRE,

    /** Scaled to the tile's height, its right end at the tile's right (FillHeight, CenterEnd: a hero). */
    END_HEIGHT,
}

/** A decode of a picture for a tile: the source scaled to [scaledW] × [scaledH] px, then the part [left], [top], [width] × [height] kept. */
data class TileCrop(val scaledW: Int, val scaledH: Int, val left: Int, val top: Int, val width: Int, val height: Int)

/**
 * What a [tileW] × [tileH] px tile drawing a [srcW] × [srcH] px picture by [anchor] shows of it: the scale it is drawn
 * at, never above 1 (a small picture keeps its own pixels and the tile draws it up), and the part inside the tile at
 * that scale. The tile shows every pixel kept and needs no other; an unknown tile size keeps the whole source.
 */
fun tileCrop(srcW: Int, srcH: Int, tileW: Int, tileH: Int, anchor: TileCropAnchor): TileCrop {
    if (srcW <= 0 || srcH <= 0 || tileW <= 0 || tileH <= 0) return TileCrop(srcW, srcH, 0, 0, srcW, srcH)
    val cover = when (anchor) {
        TileCropAnchor.CENTRE -> maxOf(tileW / srcW.toDouble(), tileH / srcH.toDouble())
        TileCropAnchor.END_HEIGHT -> tileH / srcH.toDouble()
    }
    val m = cover.coerceAtMost(1.0)
    val w = (srcW * m).roundToInt().coerceAtLeast(1)
    val h = (srcH * m).roundToInt().coerceAtLeast(1)
    // The tile's own shape at this scale: its width in the scaled picture's px over its height.
    val wide = w.toLong() * tileH > h.toLong() * tileW
    return when (anchor) {
        TileCropAnchor.CENTRE -> if (wide) {
            val cw = (h * tileW / tileH.toDouble()).roundToInt().coerceIn(1, w)
            TileCrop(w, h, (w - cw) / 2, 0, cw, h)
        } else {
            val ch = (w * tileH / tileW.toDouble()).roundToInt().coerceIn(1, h)
            TileCrop(w, h, 0, (h - ch) / 2, w, ch)
        }
        TileCropAnchor.END_HEIGHT -> {
            val cw = if (wide) (h * tileW / tileH.toDouble()).roundToInt().coerceIn(1, w) else w
            TileCrop(w, h, w - cw, 0, cw, h)
        }
    }
}

/** A tile request's [TileCropAnchor]: set, the picture is decoded as the tile draws it ([tileCrop]) where the platform can. */
internal val TileCropKey = Extras.Key<TileCropAnchor?>(default = null)

/** Decodes a [TileCropKey] request's picture at its [tileCrop] scale and part; null where the platform has no such decode. */
internal expect fun tileCropDecoder(): Decoder.Factory?

/**
 * The request for a [wPx] × [hPx] px tile drawing [url] by [anchor]: decoded at the scale it is drawn at, only the part the
 * tile shows kept, under a memory cache key of its own (the size and anchor), so no other use of the picture is ever
 * handed the cut copy and the tile is never handed a larger one it would hold for nothing. The size is known before
 * layout, so a picture already in memory is there on the tile's first frame.
 */
internal fun tileRequest(context: PlatformContext, url: String, wPx: Int, hPx: Int, anchor: TileCropAnchor): ImageRequest =
    ImageRequest.Builder(context).data(url).size(wPx, hPx).scale(Scale.FILL)
        .memoryCacheKeyExtra(TILE_CROP_EXTRA, "${wPx}x$hPx-${anchor.name}")
        .apply { extras[TileCropKey] = anchor }
        .build()

private const val TILE_CROP_EXTRA = "nx.tileCrop"
