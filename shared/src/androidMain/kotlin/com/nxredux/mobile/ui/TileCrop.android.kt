package com.nxredux.mobile.ui

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.Rect
import android.os.Build
import androidx.annotation.RequiresApi
import coil3.ImageLoader
import coil3.annotation.InternalCoilApi
import coil3.asImage
import coil3.decode.DecodeResult
import coil3.decode.Decoder
import coil3.decode.toImageDecoderSourceOrNull
import coil3.fetch.SourceFetchResult
import coil3.getExtra
import coil3.request.Options
import coil3.request.allowRgb565
import coil3.request.bitmapConfig
import coil3.request.colorSpace
import coil3.request.premultipliedAlpha
import coil3.size.pxOrElse
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/** As many tile decodes at once as the loader's own decoders allow, so a grid filling in does not take every core. */
private val tileDecodes = Semaphore(4)

/**
 * A tile's picture through the platform decoder, scaled while decoding and cut to the part the tile shows
 * ([tileCrop]), into the bitmap kind the request allows (a hardware one in the menus). The result counts as unsampled:
 * its cache key is this tile size's own ([tileRequest]), so only the same tile's requests ever see it.
 */
@RequiresApi(29)
private class TileCropDecoder(
    private val source: ImageDecoder.Source, private val closeable: AutoCloseable, private val options: Options,
    private val anchor: TileCropAnchor,
) : Decoder {
    override suspend fun decode(): DecodeResult = tileDecodes.withPermit {
        closeable.use {
            val tileW = options.size.width.pxOrElse { 0 }
            val tileH = options.size.height.pxOrElse { 0 }
            val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                val c = tileCrop(info.size.width, info.size.height, tileW, tileH, anchor)
                if (c.scaledW != info.size.width || c.scaledH != info.size.height) decoder.setTargetSize(c.scaledW, c.scaledH)
                if (c.width != c.scaledW || c.height != c.scaledH) decoder.crop = Rect(c.left, c.top, c.left + c.width, c.top + c.height)
                decoder.allocator = if (options.bitmapConfig == Bitmap.Config.HARDWARE) ImageDecoder.ALLOCATOR_HARDWARE else ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.memorySizePolicy = if (options.allowRgb565) ImageDecoder.MEMORY_POLICY_LOW_RAM else ImageDecoder.MEMORY_POLICY_DEFAULT
                options.colorSpace?.let { decoder.setTargetColorSpace(it) }
                decoder.isUnpremultipliedRequired = !options.premultipliedAlpha
            }
            DecodeResult(image = bitmap.asImage(), isSampled = false)
        }
    }
}

/**
 * [TileCropDecoder] for a [TileCropKey] request whose picture the platform decoder can read (a file, an asset, a
 * content URI), from Android 10 (the platform decoder's scaling is unreliable before); any other request goes to the
 * loader's own decoders, which keep the whole picture at the tile's scale.
 */
private object TileCropDecoderFactory : Decoder.Factory {
    @OptIn(InternalCoilApi::class)
    override fun create(result: SourceFetchResult, options: Options, imageLoader: ImageLoader): Decoder? {
        if (Build.VERSION.SDK_INT < 29) return null
        val anchor = options.getExtra(TileCropKey) ?: return null
        val config = options.bitmapConfig
        if (config != Bitmap.Config.HARDWARE && config != Bitmap.Config.ARGB_8888) return null
        val source = result.source.toImageDecoderSourceOrNull(options, animated = false) ?: return null
        return TileCropDecoder(source, result.source, options, anchor)
    }
}

internal actual fun tileCropDecoder(): Decoder.Factory? = TileCropDecoderFactory
