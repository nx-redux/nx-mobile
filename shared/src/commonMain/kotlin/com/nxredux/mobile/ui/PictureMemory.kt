package com.nxredux.mobile.ui

import coil3.ImageLoader
import coil3.PlatformContext

private const val MB = 1L shl 20

/** About four screens of tiles and two or three full-screen pictures. */
private const val CACHE_CAP = 20 * MB
private const val LOW_RAM_CACHE_CAP = 12 * MB

/**
 * The image memory cache's size in bytes: a fixed cap, so a phone with a larger heap does not hold more pictures for
 * the same menus, and never more than the platform's own share of [memoryClassMb] (a fifth; 15% on a [lowRam] device),
 * so a small heap keeps the room it had. An unknown memory class (0) takes the cap.
 */
internal fun pictureCacheBytes(lowRam: Boolean, memoryClassMb: Int): Long {
    val cap = if (lowRam) LOW_RAM_CACHE_CAP else CACHE_CAP
    if (memoryClassMb <= 0) return cap
    val share = memoryClassMb * MB * (if (lowRam) 15 else 20) / 100
    return minOf(cap, share)
}

/**
 * The memory cache sized by [pictureCacheBytes] for this device, emptied while none of the app's screens is shown and
 * back to its size when one is; read when the cache is first used, so a process that never shows a picture never asks.
 */
internal expect fun ImageLoader.Builder.pictureMemory(context: PlatformContext): ImageLoader.Builder

/**
 * A full-screen background's decode under a dim or scrim, as a share of the screen in each direction: the dim hides
 * the detail a full-size decode would add, at up to a quarter of the bytes (a wide screen saves less). Pictures shown
 * sharp keep their own decode: a reduced copy in the image cache never stands in for a larger request (only a file
 * decoded whole, at its own size, does).
 */
internal const val DIMMED_ART_DECODE_SHARE = 0.5f

/** The loader's holder name in [PictureHolders]. */
internal const val IMAGE_LOADER_HOLDER = "image-loader"

