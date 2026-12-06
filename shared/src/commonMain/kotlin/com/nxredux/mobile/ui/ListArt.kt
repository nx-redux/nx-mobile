package com.nxredux.mobile.ui

import com.nxredux.mobile.settings.GameListArt

/** What a List-style game list draws behind or beside its names (Layouts → List art). */
sealed interface ListArtShown {
    /**
     * The full-screen picture ([listBackground]); null: the NX mark, as an empty list shows. [tallWide]: wide art on a
     * tall screen, filling its height at [TALL_WIDE_ART_BIAS].
     */
    data class Full(val url: String?, val tallWide: Boolean = false) : ListArtShown
    /** [url] whole, in a box on the right over plain black; [fallback] (the full-screen picture, [Full]) if it fails to load. */
    data class Boxed(val url: String, val fallback: String?, val fallbackTallWide: Boolean = false) : ListArtShown
    /** No picture and no background: plain black. */
    data object None : ListArtShown
}

/**
 * The List art for the highlighted [e] by Layouts → List art ([art]): Screenshot, the full-screen picture; Mix, that
 * picture in a box on the right, a game without one showing its full-screen picture (the handheld's ROM_findListArt);
 * 3D box art, 2D box art or Wheel, that picture boxed, else the first of 3D → 2D → wheel, else the full-screen
 * picture; None, nothing at all, whatever is highlighted. [shot]: List Home's game's hidden save state's frame
 * ([HomeShot]), its full-screen picture in place of the screenshot.
 */
internal fun listArtShown(e: Listed?, art: GameListArt, portrait: Boolean, shot: String? = null): ListArtShown {
    if (art == GameListArt.NONE) return ListArtShown.None
    if (e == null) return ListArtShown.Full(null)
    val full = shot ?: listBackground(e)
    val tallWide = portrait && shot == null && isWideArt(e, full)
    val g = e.game
    val chain = listOf(g.boxartRef, g.box2dRef, g.wheelRef)
    val boxed = when (art) {
        GameListArt.MIX -> listOf(g.mixRef)
        GameListArt.BOX3D -> chain
        GameListArt.BOX2D -> listOf(g.box2dRef) + chain
        GameListArt.WHEEL -> listOf(g.wheelRef) + chain
        GameListArt.SCREENSHOT, GameListArt.NONE -> emptyList()
    }.firstNotNullOfOrNull { it }
    return boxed?.let { ListArtShown.Boxed(it.value, full, tallWide) } ?: ListArtShown.Full(full, tallWide)
}

/** The List art box's share of the page's width, on the right. */
internal const val LIST_ART_WIDTH_SHARE = 0.38f

/** On a small screen ([smallScreen]): the names would be cut short beside a box of [LIST_ART_WIDTH_SHARE]. */
internal const val LIST_ART_SMALL_WIDTH_SHARE = 0.28f

/** The List art box's share of the page's width on a [small] screen or not. */
internal fun listArtWidthShare(small: Boolean): Float = if (small) LIST_ART_SMALL_WIDTH_SHARE else LIST_ART_WIDTH_SHARE

/** The List art box's share of the page's height, centred. */
internal const val LIST_ART_HEIGHT_SHARE = 0.7f

/**
 * Where a List's names stop with a boxed List art, in dp from the list's end on a [widthDp] page ([small]: a small
 * screen's, [listArtWidthShare]): the box, the page's
 * end inset it ends on ([insetEnd], [nxPageInset]) and an 8 dp gap. Applied whenever List art is a boxed value, so the names never jump as a game falls back to its screenshot.
 */
internal fun listArtLabelEnd(widthDp: Float, insetEnd: Float, small: Boolean = false): Float = widthDp * listArtWidthShare(small) + insetEnd + 8f
