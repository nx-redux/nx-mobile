package com.nxredux.mobile.scraper

import com.nxredux.mobile.library.ArtRefs
import com.nxredux.mobile.library.Entry
import com.nxredux.mobile.library.RomsSource
import com.nxredux.mobile.library.artRef
import com.nxredux.mobile.library.ensurePath
import com.nxredux.mobile.library.findDir
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.scraper.ScrapeEngine.Companion.MIX_ORIGIN
import com.nxredux.mobile.scraper.ScrapeEngine.Deleted
import com.nxredux.mobile.tryOrNull
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlin.concurrent.Volatile

/**
 * [ScrapeEngine]'s typed art files in the home tree ([home], through [source]): what is there, the writes and the
 * deletes. It takes no lock: a caller that must keep a pick out holds the engine's while it calls.
 */
internal class ArtDisk(
    private val source: RomsSource, private val home: ContentRef,
    /** The written-art log: only the app's own files are removed for a newer one. */
    private val logged: LoggedArt,
    /** Before each write: the home-relative path and where its image came from (the written-art log). */
    private val onWritten: suspend (List<Pair<String, ArtOrigin?>>) -> Unit,
) {
    private companion object {
        /**
         * The extensions a typed file is read with, as the scanner does (any case; `.png`, then `.jpg`, then `.jpeg`,
         * then `.webp`, as the handheld tries them).
         */
        private val DISK_EXTS = listOf("png", "jpg", "jpeg", "webp")

        /** [name] is `<base>.<ext>` for one of [DISK_EXTS] (the extension in any case); its rank there, or -1. */
        private fun extRank(name: String, base: String): Int {
            if (name.length <= base.length + 1 || !name.startsWith(base) || name[base.length] != '.') return -1
            val ext = name.substring(base.length + 1)
            return DISK_EXTS.indexOfFirst { it.equals(ext, ignoreCase = true) }
        }

        /** The box chain's order where box art is drawn: boxart, then box2d. */
        private val BOX_CHAIN = listOf(ArtSlot.BOX_3D, ArtSlot.BOX_2D)

        /** These refs, each slot without one taking [other]'s (the hero flag going with the screenshot). */
        private fun ArtRefs.orElse(other: ArtRefs) = ArtRefs(
            boxart ?: other.boxart, box2d ?: other.box2d, screenshot ?: other.screenshot, wheel = wheel ?: other.wheel, mix = mix ?: other.mix,
            heroShot = if (screenshot != null) heroShot else other.heroShot, square = square ?: other.square,
            landscape = landscape ?: other.landscape, portrait = portrait ?: other.portrait, hero = hero ?: other.hero,
        )
    }

    /**
     * Bumped by every write or delete outside a run's own [Listings]: listings made before it may not know the folders
     * or files made, or still hold ones removed.
     */
    @Volatile var diskGeneration = 0

    /**
     * One run's slot folders and their listings: each folder is found (a provider query per path segment) and listed at
     * most once per run (a console's games share them), then kept in step with the run's own writes, deletes and
     * folders made. A write or delete outside the run since ([diskGeneration]) drops what was kept. Per call of [ScrapeEngine.run]
     * (or of a public read), never shared.
     */
    inner class Listings {
        private val map = HashMap<String, MutableList<Entry>>()
        /** Folders below the home by their segments; null = not there when looked up. */
        private val dirs = HashMap<List<String>, ContentRef?>()
        private var writable = false
        private var generation = diskGeneration

        private fun dropIfChanged() {
            if (generation == diskGeneration) return
            drop()
        }

        fun drop() { map.clear(); dirs.clear(); generation = diskGeneration }

        /** The folder at [segments] was found or made earlier in this run (it may be gone since). */
        fun cached(segments: List<String>): Boolean = dirs[segments] != null

        suspend fun of(dir: ContentRef): List<Entry> {
            dropIfChanged()
            return map.getOrPut(dir.value) {
                (tryOrNull { source.listChildren(dir) } ?: emptyList()).toMutableList()
            }
        }
        // Ignoring case: on case-insensitive storage a write over `X.PNG` as `X.png` is the same file.
        fun wrote(dir: ContentRef, e: Entry) { map[dir.value]?.let { l -> l.removeAll { it.name.equals(e.name, ignoreCase = true) }; l += e } }
        fun deleted(dir: ContentRef, name: String) { map[dir.value]?.removeAll { it.name == name } }

        /** The existing folder at [segments] below the home ([findDir]), or null; nothing created. */
        suspend fun dir(segments: List<String>): ContentRef? {
            dropIfChanged()
            if (segments.isEmpty()) return home
            if (dirs.containsKey(segments)) return dirs[segments]
            val parent = dir(segments.dropLast(1)) ?: return null
            return source.child(parent, segments.last())?.takeIf { it.isDirectory }?.ref.also { dirs[segments] = it }
        }

        /** The folder at [segments] below the home, made as needed ([ensurePath]); null when it cannot be. */
        suspend fun ensure(segments: List<String>): ContentRef? {
            dropIfChanged()
            dirs[segments]?.let { return it }
            if (!writable) { if (!source.canWrite(home)) return null; writable = true }
            var dir = home
            for (i in segments.indices) {
                val key = segments.subList(0, i + 1).toList()
                dir = dirs[key] ?: run {
                    val existing = source.child(dir, segments[i])
                    when {
                        existing == null -> source.createDirectory(dir, segments[i])?.takeIf { it.isDirectory }?.ref
                        existing.isDirectory -> existing.ref
                        else -> null   // a file is in the way
                    }
                }?.also { dirs[key] = it } ?: return null
            }
            return dir
        }
    }

    /**
     * [t]'s slots on disk ([artOnDisk]); for an extra folder's game, each slot [t] has no file in is its home mirror's
     * ([ArtPaths.mirrorOrNull]), read until its files are moved home ([ExtraArtMove]).
     */
    suspend fun artOnDisk(ref: LibraryGameRef, t: ArtTarget, ls: Listings, heroes: Boolean = true): ArtRefs {
        val mine = artOnDisk(t, ls, heroes)
        val mirror = ArtPaths.mirrorOrNull(ref)?.takeIf { it != t } ?: return mine
        return mine.orElse(artOnDisk(mirror, ls, heroes))
    }

    /**
     * [t]'s slots on disk (the 2D box: `boxart2d/`, else the legacy `box2d/`; never `grid/`); the `.media`
     * folder is found once. [ArtRefs.heroShot]: the screenshot is a hero ([LoggedArt.hero]: its written-art origin is
     * SteamGridDB, or a moved hand-placed hero); not looked up without [heroes].
     */
    suspend fun artOnDisk(t: ArtTarget, ls: Listings, heroes: Boolean = true): ArtRefs {
        guard { ls.dir(t.mediaSegments) } ?: return ArtRefs()
        suspend fun entry(folder: String): Entry? = guard {
            val dir = ls.dir(t.mediaSegments + folder) ?: return@guard null
            filesIn(dir, t.base, ls).firstOrNull()
        }
        suspend fun slot(folder: String): String? = entry(folder)?.artRef()?.value
        val shot = entry(ArtSlot.SCREENSHOT.folder)
        val heroShot = heroes && shot != null &&
            guard { logged.hero((t.segments(ArtSlot.SCREENSHOT) + shot.name).joinToString("/")) } == true
        return ArtRefs(
            boxart = slot(ArtSlot.BOX_3D.folder), box2d = slot(ArtSlot.BOX_2D.folder) ?: slot(LEGACY_BOX2D_FOLDER),
            screenshot = shot?.artRef()?.value, wheel = slot(ArtSlot.WHEEL.folder), mix = slot(ArtSlot.MIX.folder), square = slot(ArtSlot.SQUARE.folder),
            landscape = slot(ArtSlot.LANDSCAPE.folder), portrait = slot(ArtSlot.PORTRAIT.folder), hero = slot(ArtSlot.HERO.folder),
            heroShot = heroShot,
        )
    }

    /**
     * [dir]'s files named `<base>.<png|jpg|jpeg|webp>` (the extension in any case, as the scanner matches it), best
     * first (`.png`, `.jpg`, `.jpeg`, `.webp`), from the run's listing of [dir] ([Listings]). An empty or failed listing (a provider
     * fault) falls back to the exact lower-case names.
     */
    suspend fun filesIn(dir: ContentRef, base: String, ls: Listings): List<Entry> {
        val listed = ls.of(dir)
        if (listed.isEmpty()) return DISK_EXTS.mapNotNull { ext -> source.child(dir, "$base.$ext")?.takeIf { !it.isDirectory } }
        return listed.filter { !it.isDirectory && extRank(it.name, base) >= 0 }.sortedBy { extRank(it.name, base) }
    }

    /** The ref of [base]'s best file in [dir] ([filesIn]), or null. */
    private suspend fun fileIn(dir: ContentRef, base: String, ls: Listings): String? = filesIn(dir, base, ls).firstOrNull()?.ref?.value

    /**
     * Writes the file of a [kind] hit in its folder ([fileSlot]: a grid is a 2D box) in [img]'s
     * encoding; logs its path (with [origin]) first, so a write cut short is still
     * resettable. Without [replace] a slot that already has a file (any extension, any case) is never written (the
     * has-art rule keeps such a slot from being asked for; this holds it here too) and counts as written. Under [replace],
     * a successful write removes the slot's file in the other extensions, so a stale one cannot win the scan.
     * False when the write failed.
     */
    suspend fun writeSlot(t: ArtTarget, kind: ArtSlot, img: FittedImage, origin: ArtOrigin, replace: Boolean, ls: Listings): Boolean {
        val slot = kind.fileSlot
        val segments = t.segments(slot)
        if (!replace && guard { ls.dir(segments)?.let { fileIn(it, t.base, ls) } } != null) return true
        val name = t.name(img.encoding)
        val path = t.path(slot, img.encoding)
        val loggedBefore = logged.contains(path)
        onWritten(listOf(path to origin))
        val (dir, written) = writeOne(segments, name, img.bytes, ls) ?: run {
            // No file came of it: an entry left behind would make a file the user later places there the app's to delete.
            if (!loggedBefore) logged.remove(path)
            return false
        }
        ls.wrote(dir, written)
        if (replace) guard {
            // A name differing only in case may be the file just written (case-insensitive /sdcard, exFAT cards).
            for (e in filesIn(dir, t.base, ls)) if (!e.name.equals(name, ignoreCase = true) && source.delete(dir, e.name)) ls.deleted(dir, e.name)
        }
        // A 2D box replaced in `boxart2d/`: the app's own file in the legacy `box2d/` goes too (hand-placed ones stay).
        if (replace && slot == ArtSlot.BOX_2D) removeLogged(listOf(t.mediaSegments + LEGACY_BOX2D_FOLDER), t.base, ls)
        return true
    }

    /**
     * Writes [name] under [segments] (created as needed); its folder and its entry, or null when the write failed. A
     * failed write into a folder this run found earlier is tried once more with nothing kept: the folder may have been
     * removed since by something [diskGeneration] does not see.
     */
    private suspend fun writeOne(segments: List<String>, name: String, bytes: ByteArray, ls: Listings): Pair<ContentRef, Entry>? = guard {
        suspend fun once(): Pair<ContentRef, Entry>? {
            val dir = ls.ensure(segments) ?: return null
            if (!source.writeBytes(dir, name, bytes)) return null
            return source.child(dir, name)?.takeIf { !it.isDirectory }?.let { dir to it }
        }
        val cached = ls.cached(segments)
        once() ?: if (cached) { ls.drop(); once() } else null
    }

    /**
     * Under Replace, after a box was written in [slot]: the higher box slots ([BOX_CHAIN]) this run did not write lose
     * the files the app wrote there (in the written-art log; dropped from it; the 2D box's legacy `box2d/` too), so the
     * new box is the one drawn. A file the log does not have (hand-placed) and a [picked] slot's are never removed.
     */
    suspend fun removeStaleHigherBoxes(t: ArtTarget, slot: ArtSlot, wrote: Set<ArtSlot>, picked: Set<ArtSlot>, ls: Listings) {
        val folders = BOX_CHAIN.takeWhile { it != slot }.filter { it !in wrote && it !in picked }.flatMap { higher ->
            if (higher == ArtSlot.BOX_2D) listOf(t.segments(higher), t.mediaSegments + LEGACY_BOX2D_FOLDER) else listOf(t.segments(higher))
        }
        if (folders.isNotEmpty()) removeLogged(folders, t.base, ls)
    }

    /**
     * Deletes [base]'s files under each of [folders] that the written-art log has, then drops them from it in one
     * change (each its own would rewrite or append to the log per file); others stay.
     */
    private suspend fun removeLogged(folders: List<List<String>>, base: String, ls: Listings) {
        val gone = ArrayList<String>()
        try {
            for (segments in folders) guard {
                val dir = ls.dir(segments) ?: return@guard null
                for (e in filesIn(dir, base, ls)) {
                    val path = (segments + e.name).joinToString("/")
                    if (logged.contains(path) && source.delete(dir, e.name)) { ls.deleted(dir, e.name); gone += path }
                }
            }
        } finally {
            if (gone.isNotEmpty()) withContext(NonCancellable) { guard { logged.remove(gone) } }
        }
    }

    /**
     * [t]'s mix on disk was built by the app: its best file's written-art origin is [MIX_ORIGIN]. A downloaded or picked
     * mix (logged with its source) and a hand-placed one (not logged) are not.
     */
    suspend fun appMix(t: ArtTarget, ls: Listings): Boolean = guard {
        val segments = t.segments(ArtSlot.MIX)
        val dir = ls.dir(segments) ?: return@guard null
        val e = filesIn(dir, t.base, ls).firstOrNull() ?: return@guard null
        logged.origin((segments + e.name).joinToString("/"))?.source == MIX_ORIGIN
    } ?: false

    /** Deletes the home-relative file [path] (for Reset); a failure that leaves it unknown whether the file is there is [Deleted.FAILED]. */
    suspend fun deleteArt(path: String): Deleted = guard {
        val parts = path.split('/')
        val dir = source.findDir(home, parts.dropLast(1)) ?: return@guard Deleted.ABSENT
        when {
            source.delete(dir, parts.last()) -> Deleted.DELETED.also { diskGeneration++ }
            source.child(dir, parts.last()) == null -> Deleted.ABSENT
            else -> Deleted.FAILED
        }
    } ?: Deleted.FAILED

    /**
     * The sizes of those of [paths] (home-relative files) still in the home tree, each folder listed once; a folder that
     * cannot be listed leaves its files out.
     */
    suspend fun fileSizes(paths: Collection<String>): Map<String, Long> {
        val out = HashMap<String, Long>()
        for ((dir, inDir) in paths.groupBy { it.split('/').dropLast(1) }) {
            val entries = guard { source.findDir(home, dir)?.let { source.listChildren(it) } } ?: continue
            val files = entries.filter { !it.isDirectory }.associateBy { it.name }
            for (p in inDir) files[p.substringAfterLast('/')]?.let { out[p] = it.sizeBytes ?: 0L }
        }
        return out
    }

    /**
     * After a Reset of [paths] (home-relative art and info files): removes each slot folder of theirs (`.media/<slot>/`,
     * `.media/info/`) that is left empty, then each of their `.media` folders left empty (NX Redux's `rmdir` after its
     * deletes). A folder that still holds anything is never removed.
     */
    suspend fun removeEmptyArtDirs(paths: Collection<String>) {
        val slotFolders = ArtSlot.entries.map { it.folder }.toSet() + LEGACY_BOX2D_FOLDER + INFO_FOLDER
        val dirs = paths.map { it.split('/').dropLast(1) }.toSet()
        val slots = dirs.filter { it.size >= 2 && it[it.size - 2] == ".media" && it.last() in slotFolders }
        val medias = dirs.mapNotNull { d -> d.lastIndexOf(".media").takeIf { it >= 0 }?.let { d.take(it + 1) } }.toSet()
        for (d in slots + medias) {
            if (guard { source.findDir(home, d.dropLast(1))?.let { source.deleteEmptyDirectory(it, d.last()) } } == true) diskGeneration++
        }
    }
}
