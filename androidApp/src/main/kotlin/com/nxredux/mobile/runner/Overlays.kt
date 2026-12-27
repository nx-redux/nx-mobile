package com.nxredux.mobile.runner

import android.content.Context
import com.nxredux.mobile.options.OverlayFile
import com.nxredux.mobile.options.OverlayResolver
import com.nxredux.mobile.options.OverlaySets
import java.io.File

/**
 * Overlay PNGs: the bundled set on the private root (`Overlays/<TAG>/{768p,720p}/`, app-owned and replaced whole
 * on APK update), plus the user's own in the home's `Overlays/<TAG>/` (flat, `768p/`, or `720p/`, never touched by
 * the app). Follows the nx-redux handheld folder layout; user files beat bundled files of the same name.
 */
object Overlays {
    const val DIR = "Overlays"

    /** Where overlays are read from: the [bundled] private root, and the home ([user]); null when that is the private root itself. */
    data class Roots(val bundled: File, val user: File?) {
        companion object {
            /** The home is the user's folder unless it is the private root, whose set is the bundled one. */
            fun of(privateRoot: File, dataRoot: File): Roots =
                Roots(privateRoot, dataRoot.takeIf { it.absoluteFile != privateRoot.absoluteFile })
        }
    }

    /** The on-disk [File] for [file], under the user home when [OverlayFile.user] else the bundled private root. */
    fun file(roots: Roots, file: OverlayFile): File? =
        (if (file.user) roots.user else roots.bundled)?.let { File(it, file.path) }

    /**
     * Checks only [name] across the bundled and user roots (six `isFile` stats, no directory listing), for launch-time
     * preload without scanning the full overlay folders. Blocking I/O.
     */
    fun setsForName(roots: Roots, tag: String, name: String): OverlaySets {
        if (!OverlayResolver.isOverlayFile(name)) return OverlaySets()
        val rel = OverlayResolver.folder(tag)
        fun one(dir: File): List<String> = if (File(dir, name).isFile) listOf(name) else emptyList()
        val bundled = File(roots.bundled, rel)
        val user = roots.user?.let { File(it, rel) }
        return OverlaySets(
            p768 = one(File(bundled, "768p")),
            p720 = one(File(bundled, "720p")),
            flat = one(bundled),
            userP768 = user?.let { one(File(it, "768p")) }.orEmpty(),
            userP720 = user?.let { one(File(it, "720p")) }.orEmpty(),
            userFlat = user?.let { one(it) }.orEmpty(),
        )
    }

    /** The overlay file names present for [tag] across bundled and user roots (GPGX_<X> reads <X>'s). Blocking I/O. */
    fun sets(roots: Roots, tag: String): OverlaySets {
        val rel = OverlayResolver.folder(tag)
        fun list(dir: File): List<String> =
            dir.listFiles()?.filter { it.isFile && OverlayResolver.isOverlayFile(it.name) }?.map { it.name }.orEmpty()
        val bundled = File(roots.bundled, rel)
        val user = roots.user?.let { File(it, rel) }
        return OverlaySets(
            p768 = list(File(bundled, "768p")),
            p720 = list(File(bundled, "720p")),
            flat = list(bundled),
            userP768 = user?.let { list(File(it, "768p")) }.orEmpty(),
            userP720 = user?.let { list(File(it, "720p")) }.orEmpty(),
            userFlat = user?.let { list(it) }.orEmpty(),
        )
    }

    /**
     * Syncs `sd/Overlays/` with the APK's overlay sets: the tree is app-owned and replaced whole on APK update
     * (see [BundledAssets.sync]). Blocking I/O: call off the main thread.
     */
    fun extractBundled(context: Context): Boolean = BundledAssets.sync(context, "overlays", DIR)
}
