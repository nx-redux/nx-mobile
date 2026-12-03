package com.nxredux.mobile.launcher

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import com.nxredux.mobile.tryOrNull
import com.nxredux.mobile.ui.PictureHolderSet
import com.nxredux.mobile.ui.PictureHolders
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async

/** About a hundred drawer silhouettes, or a few dozen colour icons or filled tiles' layers: more than any page shows at once. */
private const val APP_ICON_BYTES = 6L shl 20

/** The holder's name in [PictureHolders]. */
internal const val APP_ICONS_HOLDER = "app-icons"

/**
 * Android apps' icons by id, each asked of [launcher] once while it is kept: tiles look an app's icon up here instead
 * of loading it on every composition. The full-colour icon, the [mono] one (its [AppLauncher.silhouette]) and its
 * layers ([AppLauncher.layers]) are kept apart. A missing one (null) is kept too; its tile draws the generic app glyph. Loads run in [scope], so tiles asking
 * at once share one, and one finishes for the cache when its tile leaves. Up to [maxBytes] of icons stay, the one
 * asked for longest ago going first, so the app drawer reopens drawn; the system's memory signal ([holders]) empties
 * them, and a tile asking again loads its icon in place. [retain] drops uninstalled apps' icons. Main thread only.
 *
 * The holder is in [holders] for as long as [scope] lives and leaves with it: the set is process-wide and the launcher
 * holds its screen, so a screen the system ends must not stay reachable through it.
 */
class AppIcons(
    private val launcher: AppLauncher,
    private val scope: CoroutineScope,
    private val holders: PictureHolderSet = PictureHolders,
    private val maxBytes: Long = APP_ICON_BYTES,
) {
    private enum class Kind { COLOUR, MONO, LAYERS }
    private data class Key(val id: String, val kind: Kind)

    /** In the order asked for, the least recent first: an [ImageBitmap], or [AppIconLayers] for [Kind.LAYERS]. */
    private val loaded = LinkedHashMap<Key, Any?>()
    private val loading = HashMap<Key, Deferred<Any?>>()
    private var bytes = 0L
    private val releaser: () -> Unit = { release() }

    init {
        holders.register(APP_ICONS_HOLDER, releaser)
        val job = scope.coroutineContext[Job]
        job?.invokeOnCompletion { holders.unregister(APP_ICONS_HOLDER, releaser) }
    }

    /** [id]'s icon if it has loaded already (a tile's first frame); null before then, or when it has none. */
    fun cached(id: String, mono: Boolean = false): ImageBitmap? = touch(iconKey(id, mono)) as ImageBitmap?

    /** [id]'s icon, loaded through [launcher] the first time (or joining the load under way) and cached. */
    suspend fun load(id: String, mono: Boolean = false): ImageBitmap? = get(iconKey(id, mono)) as ImageBitmap?

    /** [id]'s layers if they have loaded already; null before then, or when its icon has none (a legacy one). */
    fun cachedLayers(id: String): AppIconLayers? = touch(Key(id, Kind.LAYERS)) as AppIconLayers?

    /** Whether [id]'s layers have loaded, found or not: a tile waits for them before falling back to the icon. */
    fun layersKnown(id: String): Boolean = Key(id, Kind.LAYERS) in loaded

    /** [id]'s layers, loaded as [load] loads an icon. */
    suspend fun loadLayers(id: String): AppIconLayers? = get(Key(id, Kind.LAYERS)) as AppIconLayers?

    private fun iconKey(id: String, mono: Boolean) = Key(id, if (mono) Kind.MONO else Kind.COLOUR)

    private suspend fun get(key: Key): Any? {
        if (key in loaded) return touch(key)
        val id = key.id
        val pending = loading.getOrPut(key) {
            scope.async {
                // A failure is a missing icon, never the scope's end.
                tryOrNull {
                    when (key.kind) {
                        Kind.COLOUR -> launcher.icon(id)
                        Kind.MONO -> launcher.silhouette(id)
                        Kind.LAYERS -> launcher.layers(id)
                    }
                }
            }
        }
        val icon = pending.await()
        // The first caller back caches it; none does when [retain] dropped the app meanwhile.
        if (loading[key] === pending) { loading.remove(key); keep(key, icon) }
        return icon
    }

    /** Keeps only [ids]' icons (and loads), every kind, dropping the rest. */
    fun retain(ids: Collection<String>) {
        val keep = ids.toSet()
        loaded.keys.filter { it.id !in keep }.forEach(::drop)
        loading.keys.retainAll { it.id in keep }
    }

    /** Drops every icon; a tile still drawing one keeps it until it leaves. */
    private fun release() {
        loaded.clear()
        bytes = 0
    }

    private fun touch(key: Key): Any? {
        if (key !in loaded) return null
        val icon = loaded.remove(key)
        loaded[key] = icon
        return icon
    }

    private fun keep(key: Key, icon: Any?) {
        drop(key)
        loaded[key] = icon
        bytes += bytesOf(icon)
        while (bytes > maxBytes && loaded.size > 1) drop(loaded.keys.first())
    }

    private fun drop(key: Key) {
        if (key !in loaded) return
        bytes -= bytesOf(loaded.remove(key))
    }
}

private fun bytesOf(icon: Any?): Long = when (icon) {
    is ImageBitmap -> bitmapBytes(icon)
    is AppIconLayers -> bitmapBytes(icon.art)
    else -> 0
}

private fun bitmapBytes(icon: ImageBitmap): Long {
    val perPixel = when (icon.config) {
        ImageBitmapConfig.Alpha8 -> 1
        ImageBitmapConfig.Rgb565 -> 2
        ImageBitmapConfig.F16 -> 8
        else -> 4
    }
    return icon.width.toLong() * icon.height * perPixel
}
