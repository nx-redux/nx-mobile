package com.nxredux.mobile.ui

import com.nxredux.mobile.library.GameEntry

/**
 * A game's stored pictures for the Details tab's banner, as the game list already holds them (resolved by the library
 * scan): nothing is looked up for the panel, and nothing is loaded until the Details tab draws them.
 */
data class DetailsArt(val screenshot: String?, val box3d: String?, val box2d: String?, val wheel: String?)

/**
 * [DetailsArt] of [game]'s stored screenshot (or the wide art in its place: [shotArt]), boxes and wheel. The mix is
 * never the banner's.
 */
internal fun detailsArt(game: GameEntry): DetailsArt =
    DetailsArt(game.shotArt.url, game.boxartRef?.value, game.box2dRef?.value, game.wheelRef?.value)

/** What sits on the banner's lower-left corner. */
sealed interface BannerOverlay {
    /** A 3D or 2D box, hanging under the banner's corner with the facts beside it. */
    data class Box(val url: String) : BannerOverlay
    /** A wheel (logo), inside the corner over a dark gradient. */
    data class Wheel(val url: String) : BannerOverlay
    data object None : BannerOverlay
}

/** The Details tab's banner: its [screenshot] and the picture on its corner. */
data class DetailsBanner(val screenshot: String, val overlay: BannerOverlay)

/**
 * The banner for [art]: its screenshot with the first stored of the 3D box, the 2D box and the wheel; no screenshot, no
 * banner (the tab is text only), whatever else is stored. [failed]: pictures that did not load, as not stored.
 */
internal fun detailsBanner(art: DetailsArt?, failed: Set<String> = emptySet()): DetailsBanner? {
    fun ok(url: String?) = url?.takeIf { it !in failed }
    val shot = ok(art?.screenshot) ?: return null
    val box = ok(art?.box3d) ?: ok(art?.box2d)
    val wheel = ok(art?.wheel)
    val overlay = when {
        box != null -> BannerOverlay.Box(box)
        wheel != null -> BannerOverlay.Wheel(wheel)
        else -> BannerOverlay.None
    }
    return DetailsBanner(shot, overlay)
}

/** The banner's height for its [width]: a 354 x 150 frame. */
internal fun bannerHeight(width: Float): Float = width * 150f / 354f

/** [imageW] x [imageH] scaled to fit [maxW] x [maxH] whole, aspect kept (grown or shrunk). */
private fun fitWithin(maxW: Float, maxH: Float, imageW: Float, imageH: Float): Pair<Float, Float> {
    val scale = minOf(maxW / imageW, maxH / imageH)
    return imageW * scale to imageH * scale
}

/**
 * The room [overlay] is fitted in on a [bannerW] x [bannerH] banner (width to height): a box's 30% of its width by 72% of
 * its height, a wheel's 42% by 35%; none without one. The picture is decoded to fit it, so never larger than drawn.
 */
internal fun bannerOverlayRoom(overlay: BannerOverlay, bannerW: Float, bannerH: Float): Pair<Float, Float>? = when (overlay) {
    is BannerOverlay.Box -> bannerW * BOX_W_SHARE to bannerH * BOX_H_SHARE
    is BannerOverlay.Wheel -> bannerW * WHEEL_W_SHARE to bannerH * WHEEL_H_SHARE
    BannerOverlay.None -> null
}

private const val BOX_W_SHARE = 0.3f
private const val BOX_H_SHARE = 0.72f
private const val WHEEL_W_SHARE = 0.42f
private const val WHEEL_H_SHARE = 0.35f

/** A box on a [bannerW] x [bannerH] banner: 72% of its height at its own aspect, at most 30% of its width. */
internal fun bannerBoxSize(bannerW: Float, bannerH: Float, imageW: Float, imageH: Float): Pair<Float, Float> =
    fitWithin(bannerW * BOX_W_SHARE, bannerH * BOX_H_SHARE, imageW, imageH)

/** A wheel on a [bannerW] x [bannerH] banner: fitted within 42% of its width and 35% of its height. */
internal fun bannerWheelSize(bannerW: Float, bannerH: Float, imageW: Float, imageH: Float): Pair<Float, Float> =
    fitWithin(bannerW * WHEEL_W_SHARE, bannerH * WHEEL_H_SHARE, imageW, imageH)

/** How far a box or wheel sits in from the banner's left edge (and a wheel from its bottom edge). */
internal const val BANNER_INSET = 12f

/** How far a box hangs under the banner's bottom edge. */
internal const val BOX_HANG = 30f

/**
 * Where the Details tab's pieces sit under a banner, in dp from the column's top-left: the box ([boxX], [boxY]), the
 * facts line ([factsX], [factsY]), the synopsis' top ([synopsisY]) and the content's [bottom].
 */
data class DetailsPlacement(val boxX: Float, val boxY: Float, val factsX: Float, val factsY: Float, val synopsisY: Float, val bottom: Float)

/**
 * The Details tab's layout under a [bannerH] banner. With a [box] (width to height): the box [BOX_HANG] under the
 * banner's corner, the facts beside it 8 under the banner, the synopsis 14 under the lower of the two. Without one
 * (a wheel sits inside the banner, or the screenshot is alone): the facts full width 12 under the banner and the
 * synopsis 14 under them. [factsH] / [synopsisH]: the measured text, null where the game has none.
 */
internal fun detailsPlacement(bannerH: Float, box: Pair<Float, Float>?, factsH: Float?, synopsisH: Float?): DetailsPlacement {
    if (box != null) {
        val (w, h) = box
        val boxBottom = bannerH + BOX_HANG
        val factsY = bannerH + 8f
        val above = maxOf(boxBottom, if (factsH != null) factsY + factsH else boxBottom)
        val synopsisY = above + 14f
        return DetailsPlacement(
            BANNER_INSET, boxBottom - h, BANNER_INSET + w + 12f, factsY, synopsisY,
            if (synopsisH != null) synopsisY + synopsisH else above,
        )
    }
    val factsY = bannerH + 12f
    val synopsisY = if (factsH != null) factsY + factsH + 14f else factsY
    val bottom = when {
        synopsisH != null -> synopsisY + synopsisH
        factsH != null -> factsY + factsH
        else -> bannerH
    }
    return DetailsPlacement(BANNER_INSET, 0f, 0f, factsY, synopsisY, bottom)
}
