package com.nxredux.mobile.ui

import coil3.ImageLoader
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.key.Keyer
import coil3.request.Options
import com.nxredux.mobile.shared.res.Res
import com.nxredux.mobile.shared.res.allDrawableResources
import okio.Buffer
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.getDrawableResourceBytes
import org.jetbrains.compose.resources.getSystemResourceEnvironment

/*
 * The large bundled raster pictures (the Layouts and first-run pictures, the NX mark behind pages) are drawn through
 * the image loader with the [DrawableResource] itself as the model: the resource library keeps every raster it decodes,
 * at full size and in software, until the process ends, while the loader decodes at the size drawn into its bounded,
 * released cache. Vectors and the small button glyphs stay with the library, which draws them in their first frame.
 */

/** Each drawable by its resource name, for [bundledPictureKey]. */
private val drawableNames: Map<DrawableResource, String> by lazy {
    Res.allDrawableResources.entries.associate { (name, res) -> res to name }
}

/** [res]'s image memory-cache key: its resource name, unique among the bundled drawables. Null for one not bundled here. */
internal fun bundledPictureKey(res: DrawableResource): String? = drawableNames[res]?.let { "nx.bundled:$it" }

/** Reads a bundled raster's file for the loader to decode; a vector here fails as an undecodable picture. */
internal object BundledPictureFetcher : Fetcher.Factory<DrawableResource> {
    override fun create(data: DrawableResource, options: Options, imageLoader: ImageLoader): Fetcher = Fetcher { fetch(data, options) }

    @OptIn(ExperimentalResourceApi::class)
    private suspend fun fetch(res: DrawableResource, options: Options): FetchResult {
        val bytes = getDrawableResourceBytes(getSystemResourceEnvironment(), res)
        return SourceFetchResult(ImageSource(Buffer().write(bytes), options.fileSystem), mimeType = null, dataSource = DataSource.DISK)
    }
}

/** Keys a bundled raster by [bundledPictureKey]. */
internal object BundledPictureKeyer : Keyer<DrawableResource> {
    override fun key(data: DrawableResource, options: Options): String? = bundledPictureKey(data)
}
