package com.nxredux.mobile.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.size.Precision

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

/** The loader's holder name in [PictureHolders]. */
internal const val IMAGE_LOADER_HOLDER = "image-loader"

/**
 * Where a large picture is drawn, kept apart in the memory cache: see [largePicture]. Each names one kind of box, so a
 * box only ever reuses a decode made for a box of its own size.
 */
internal enum class LargePictureUse { SCREEN, LIST_BOX, BANNER, TOP_FILL, TOP_FIT, SWITCHER }

private const val LARGE_PICTURE_EXTRA = "nx.large"

/**
 * A request for a picture drawn in a box that may be larger than the picture itself (a full-screen background, the
 * Details banner, the top screen, the switcher): decoded at most at its own size, the draw enlarging it with the same
 * bilinear filter a decode-time enlargement uses, so an enlarged picture costs its own pixels, not the box's. A smaller
 * box would draw a larger cached decode shrunk by the GPU, which samples more coarsely than the decoder, so each [use]
 * keeps its own cache entries and small boxes (tiles) keep exact requests.
 */
internal fun ImageRequest.Builder.largePicture(use: LargePictureUse): ImageRequest.Builder =
    precision(Precision.INEXACT).memoryCacheKeyExtra(LARGE_PICTURE_EXTRA, use.name)

/** [model] (a picture's ref, or a request already built) as a [largePicture] request; null stays null. */
@Composable
internal fun rememberLargePicture(model: Any?, use: LargePictureUse): ImageRequest? {
    val context = LocalPlatformContext.current
    return remember(model, use, context) {
        when (model) {
            null -> null
            is ImageRequest -> model.newBuilder().largePicture(use).build()
            else -> ImageRequest.Builder(context).data(model).largePicture(use).build()
        }
    }
}
