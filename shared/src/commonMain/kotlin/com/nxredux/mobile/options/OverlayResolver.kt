package com.nxredux.mobile.options

import com.nxredux.mobile.runner.CoreRegistry

/**
 * Overlay file names found for one console across the bundled private root (`p768`, `p720`, `flat`) and the
 * user's Home `Overlays/<TAG>/` (`userP768`, `userP720`, `userFlat`).
 */
data class OverlaySets(
    val p768: List<String> = emptyList(),
    val p720: List<String> = emptyList(),
    val flat: List<String> = emptyList(),
    val userP768: List<String> = emptyList(),
    val userP720: List<String> = emptyList(),
    val userFlat: List<String> = emptyList(),
)

/** An overlay picked for the current window shape: [path] relative to its root, [aspect] of its set, [user] = in Home. */
data class OverlayFile(val path: String, val aspect: Float, val user: Boolean = false)

/** The transparent screen opening of an overlay PNG, as 0..1 fractions of the image's size. */
data class OverlayCutout(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top

    /** This opening placed inside [box] (game-area pixels). */
    fun inBox(box: PxRect): PxRect = PxRect(
        x = box.x + left * box.width,
        y = box.y + top * box.height,
        width = width * box.width,
        height = height * box.height,
    )
}

/**
 * nx-redux ships a 768p (Brick, 4:3) and a 720p (Smart Pro S, 16:9) overlay set per console; a wide window
 * (16:10, 16:9, landscape phone) uses the 720p set while a 4:3, near-square or portrait window (Brick, Nova,
 * Fold unfolded, portrait phone) uses the 768p set, falling back to the other set for a name only one has.
 * Flat files count as 768p.
 */
object OverlayResolver {
    const val ASPECT_768P = 4f / 3f
    const val ASPECT_720P = 16f / 9f
    /** Geometric midpoint of 4:3 and 16:9 (`sqrt(4/3 * 16/9)`): wider windows fill more area with 720p than 768p. */
    const val WIDE_ASPECT_THRESHOLD = 1.54f
    /** Alpha at or above this counts as solid bezel; grid/scanline lines inside the opening sit well below it. */
    private const val OPAQUE_ALPHA = 250

    /** Whether a [width] x [height] window fits a 16:9 (`720p`) overlay better than a 4:3 (`768p`) one. */
    fun preferWide(width: Int, height: Int): Boolean =
        width > 0 && height > 0 && width.toFloat() / height >= WIDE_ASPECT_THRESHOLD

    /** A visible `.png` (skips `.keep`, macOS `._*` files and anything else). */
    fun isOverlayFile(name: String): Boolean = !name.startsWith(".") && name.endsWith(".png", ignoreCase = true)

    /** The names offered in the Overlay setting: the union of every bundled and user set, sorted case-insensitively. */
    fun names(sets: OverlaySets): List<String> =
        (sets.p768 + sets.p720 + sets.flat + sets.userP768 + sets.userP720 + sets.userFlat)
            .filter(::isOverlayFile).distinct()
            .sortedWith(compareBy<String> { it.lowercase() }.thenBy { it })

    /** [tag]'s overlay folder: a console's screen, so a GPGX_<X> tag uses <X>'s ([CoreRegistry.baseTag]: GPGX_GG → `Overlays/GG`). */
    fun folder(tag: String): String = "Overlays/${CoreRegistry.baseTag(tag)}"

    fun resolve(tag: String, sets: OverlaySets, name: String?, wide: Boolean): OverlayFile? {
        if (name == null || name == FrontendOptions.NONE || !isOverlayFile(name)) return null
        val dir = folder(tag)
        val u768 = if (name in sets.userP768) OverlayFile("$dir/768p/$name", ASPECT_768P, user = true) else null
        val u720 = if (name in sets.userP720) OverlayFile("$dir/720p/$name", ASPECT_720P, user = true) else null
        val uFlat = if (name in sets.userFlat) OverlayFile("$dir/$name", ASPECT_768P, user = true) else null
        val user = if (wide) u720 ?: uFlat ?: u768 else u768 ?: uFlat ?: u720
        if (user != null) return user
        val p768 = when (name) {
            in sets.p768 -> OverlayFile("$dir/768p/$name", ASPECT_768P)
            in sets.flat -> OverlayFile("$dir/$name", ASPECT_768P)
            else -> null
        }
        val p720 = if (name in sets.p720) OverlayFile("$dir/720p/$name", ASPECT_720P) else null
        return if (wide) p720 ?: p768 else p768 ?: p720
    }

    /**
     * Finds the transparent (or semi-transparent grid) screen opening around the center of an overlay image.
     * Returns null when the center is opaque or the opening already reaches all four edges (no bezel).
     */
    fun findCutout(width: Int, height: Int, alphaAt: (x: Int, y: Int) -> Int): OverlayCutout? {
        if (width <= 0 || height <= 0) return null
        val cx = width / 2
        val cy = height / 2
        if (alphaAt(cx, cy) >= OPAQUE_ALPHA) return null
        var left = cx
        while (left > 0 && alphaAt(left - 1, cy) < OPAQUE_ALPHA) left--
        var right = cx
        while (right < width - 1 && alphaAt(right + 1, cy) < OPAQUE_ALPHA) right++
        var top = cy
        while (top > 0 && alphaAt(cx, top - 1) < OPAQUE_ALPHA) top--
        var bottom = cy
        while (bottom < height - 1 && alphaAt(cx, bottom + 1) < OPAQUE_ALPHA) bottom++
        if (left == 0 && top == 0 && right == width - 1 && bottom == height - 1) return null
        return OverlayCutout(
            left = left.toFloat() / width,
            top = top.toFloat() / height,
            right = (right + 1).toFloat() / width,
            bottom = (bottom + 1).toFloat() / height,
        )
    }
}
