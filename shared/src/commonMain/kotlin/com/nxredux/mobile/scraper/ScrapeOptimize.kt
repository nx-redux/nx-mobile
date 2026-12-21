package com.nxredux.mobile.scraper

import com.nxredux.mobile.library.Sidecars
import com.nxredux.mobile.library.findDir
import com.nxredux.mobile.scraper.ScrapeEngine.OptimizeCandidate
import com.nxredux.mobile.scraper.ScrapeEngine.Optimized
import com.nxredux.mobile.scraper.ScrapeEngine.OptimizedImage
import kotlinx.coroutines.sync.withLock

/** A file larger than this is not optimized (the largest SteamGridDB art is a few megabytes). */
private const val OPTIMIZE_INPUT_MAX = 32 * 1024 * 1024
/** The extensions Optimize images converts (any case): WebP is what it writes. */
private val OPTIMIZE_EXTS = setOf("png", "jpg", "jpeg")

/**
 * Every picture of [kinds] in the home tree that is not WebP yet, the app's or the user's: in each console's
 * `Roms/<console>/.media`, each extra folder's mirror `Roms/.sources/<id>/<console>/.media`, the [mediaDirs] given
 * (home-relative `.media` folders, e.g. of games in subfolders), and the Android games' folder (through its store,
 * which keeps its own listing and log). Never an extra folder's own files: only the home tree is listed.
 */
suspend fun ScrapeEngine.optimizeCandidates(kinds: Collection<ArtSlot>, mediaDirs: Collection<List<String>>): List<OptimizeCandidate> {
    val dirs = LinkedHashSet<List<String>>()
    val roms = listOf("Roms")
    val consoles = guard { source.findDir(home, roms)?.let { source.listChildren(it) } }.orEmpty()
    for (c in consoles) {
        if (!c.isDirectory || c.name == ANDROID_ART_FOLDER) continue
        if (c.name == Sidecars.SOURCES) {
            for (id in guard { source.listChildren(c.ref) }.orEmpty()) if (id.isDirectory) {
                for (m in guard { source.listChildren(id.ref) }.orEmpty()) if (m.isDirectory) dirs += listOf("Roms", Sidecars.SOURCES, id.name, m.name, ".media")
            }
        } else if (!c.name.startsWith('.')) dirs += listOf("Roms", c.name, ".media")
    }
    for (d in mediaDirs) if (d.firstOrNull() == "Roms" && d.getOrNull(1) != ANDROID_ART_FOLDER) dirs += d
    val out = ArrayList<OptimizeCandidate>()
    for (d in dirs) {
        val media = guard { source.findDir(home, d) } ?: continue
        for (kind in kinds) {
            val dir = guard { source.child(media, kind.folder) }?.takeIf { it.isDirectory } ?: continue
            val listed = guard { source.listChildren(dir.ref) }.orEmpty()
            val convertible = listed.filter { !it.isDirectory && it.name.substringAfterLast('.', "").lowercase() in OPTIMIZE_EXTS }
            // A name with two such files is left alone: the scanner reads .png, .jpg and .jpeg before .webp, so once
            // one became WebP the other would be shown in its place.
            for (same in convertible.groupBy { it.name.substringBeforeLast('.') }.values) {
                val e = same.singleOrNull() ?: continue
                out += OptimizeCandidate((d + kind.folder + e.name).joinToString("/"), kind, e.sizeBytes ?: 0L, e.lastModified)
            }
            // A Mix in WebP may still have its canvas's clear sides (written before they were cut); one with a
            // convertible twin is left to it.
            if (kind == ArtSlot.MIX && pixels != null) {
                val stems = convertible.mapTo(HashSet()) { it.name.substringBeforeLast('.') }
                for (e in listed) {
                    if (e.isDirectory || e.name.substringAfterLast('.', "").lowercase() != "webp" || e.name.substringBeforeLast('.') in stems) continue
                    out += OptimizeCandidate((d + kind.folder + e.name).joinToString("/"), kind, e.sizeBytes ?: 0L, e.lastModified, trim = true)
                }
            }
        }
    }
    androidArt?.let { store ->
        for (kind in kinds) if (kind in AndroidArtStore.STORED) for (p in guard { store.homePictures(kind) }.orEmpty()) {
            val ext = p.path.substringAfterLast('.').lowercase()
            val trim = kind == ArtSlot.MIX && pixels != null && ext == "webp"
            if (ext !in OPTIMIZE_EXTS && !trim) continue
            out += OptimizeCandidate(p.path, kind, p.bytes, p.modified, appId = p.appId, trim = trim)
        }
    }
    return out
}

/**
 * Writes the file at the home-relative [path] (a [kind] file, the app's or the user's) again fitted to [kind]'s cap
 * ([ArtCaps]) when that is smaller: the new file first, then the old one deleted, so a crash in between loses no
 * art. The app's file (logged) stays the app's: the new one is logged with its origin and the old entry dropped; the
 * user's stays the user's, unlogged, so Reset keeps it. A different extension has to replace it: the scanner reads
 * `.png`, `.jpg` and `.jpeg` before `.webp`. KEPT when it would not get smaller or a hand-placed file already has
 * the new name; SKIPPED when it cannot be read, decoded or written (left as it is).
 */
suspend fun ScrapeEngine.optimizeFile(path: String, kind: ArtSlot): OptimizedImage = pickWrites.withLock {
    guard { optimizeFileLocked(path, kind) } ?: OptimizedImage(Optimized.SKIPPED)
}

private suspend fun ScrapeEngine.optimizeFileLocked(path: String, kind: ArtSlot): OptimizedImage {
    val skipped = OptimizedImage(Optimized.SKIPPED)
    val undecodable = OptimizedImage(Optimized.SKIPPED, settled = true)
    // Deleted since it was listed (a Reset or the user's own): nothing to do, and no failure.
    val gone = OptimizedImage(Optimized.KEPT, settled = false)
    val parts = path.split('/')
    val name = parts.last()
    val dir = source.findDir(home, parts.dropLast(1)) ?: return gone
    val file = source.child(dir, name)?.takeIf { !it.isDirectory } ?: return gone
    val old = lenient { source.readHead(file.ref, OPTIMIZE_INPUT_MAX) } ?: return skipped
    if (old.isEmpty() || old.size >= OPTIMIZE_INPUT_MAX) return undecodable
    val mine = logged.contains(path)
    val hero = kind == ArtSlot.SCREENSHOT && logged.hero(path)
    // A hand-placed hero is one by its path ([MovedHeroes]): a new name would make it a plain screenshot.
    if (hero && !mine) return OptimizedImage(Optimized.KEPT)
    val mix = if (kind == ArtSlot.MIX) pixels else null
    val trimmed: Boolean
    val fitted = if (mix != null) {
        val m = optimizedMix(mix, old) ?: return undecodable
        if (m == MixRewrite.Tight) return OptimizedImage(Optimized.KEPT)
        trimmed = m.trimmed
        m.fitted ?: return skipped
    } else {
        trimmed = false
        lenient { fitter.fit(old, ArtCaps.of(capKind(path, kind, hero))) } ?: return undecodable
    }
    if (!trimmed && fitted.bytes.size >= old.size) return OptimizedImage(Optimized.KEPT)
    val newName = "${name.substringBeforeLast('.')}.${fitted.encoding.ext}"
    val newPath = (parts.dropLast(1) + newName).joinToString("/")
    val inPlace = newName.equals(name, ignoreCase = true)
    val newLogged = logged.contains(newPath)
    if (!inPlace && source.child(dir, newName) != null && !newLogged) return OptimizedImage(Optimized.KEPT)
    if (mine) onWritten(listOf(newPath to logged.origin(path)))
    if (!source.writeBytes(dir, newName, fitted.bytes)) {
        if (mine && !inPlace && !newLogged) logged.remove(newPath)
        return skipped
    }
    disk.diskGeneration++
    if (!inPlace) {
        if (!source.delete(dir, name)) {
            // The old file would still be the one shown: the new one goes again.
            source.delete(dir, newName)
            if (mine && !newLogged) logged.remove(newPath)
            return skipped
        }
        if (mine) logged.remove(path)
    }
    // The user's picture took the place of an app file of the new name: it is the user's now.
    if (!mine && newLogged) logged.remove(newPath)
    val keep = if (mix == null) null else guard { source.child(dir, newName) }?.let {
        OptimizeCandidate(newPath, kind, it.sizeBytes ?: 0L, it.lastModified, trim = true)
    }
    return OptimizedImage(Optimized.CONVERTED, (old.size - fitted.bytes.size).toLong().coerceAtLeast(0L), keep = keep)
}

/** What Optimize images makes of a Mix ([optimizedMix]). */
private class MixRewrite(val fitted: FittedImage?, val trimmed: Boolean) {
    companion object { val Tight = MixRewrite(null, false) }
}

/**
 * A Mix [old] as Optimize images writes it: a WebP one only when it has clear sides to cut ([MixRewrite.Tight]:
 * left as it is, no second lossy encode); any other placed on the mix canvas as a download is, its clear sides cut,
 * as WebP. Null: undecodable; [MixRewrite.fitted] null: the encode failed.
 */
private suspend fun optimizedMix(codec: PixelCodec, old: ByteArray): MixRewrite? {
    val img = lenient { codec.decode(old) } ?: return null
    val webp = imageTypeOf(old) == ImageType.WEBP
    val base = if (webp) img else MixCompositor.onCanvas(img)
    val cut = MixCompositor.trimClear(base)
    if (webp && cut == null) return MixRewrite.Tight
    val bytes = lenient { codec.encodeWebp(cut ?: base, ArtCaps.of(ArtSlot.MIX).quality) }
    return MixRewrite(bytes?.let { FittedImage(it, ArtEncoding.WEBP) }, cut != null)
}

/** The kind whose cap [path] is fitted to: a hero screenshot and a SteamGridDB 2D box (a grid) keep their hit's. */
private suspend fun ScrapeEngine.capKind(path: String, kind: ArtSlot, hero: Boolean): ArtSlot = when {
    hero -> ArtSlot.HERO
    kind == ArtSlot.BOX_2D && logged.origin(path)?.source == SourceId.SGDB -> ArtSlot.GRID
    else -> kind
}

/**
 * As [optimizeFile] for the Android games console's picture of [appId] in [slot], the app's or the user's, through
 * its store ([AndroidArtStore.rewrite]: it stays whose it was); a WebP one is KEPT.
 */
suspend fun ScrapeEngine.optimizeAndroid(appId: String, slot: ArtSlot): OptimizedImage {
    val skipped = OptimizedImage(Optimized.SKIPPED)
    val store = androidArt ?: return skipped
    return pickWrites.withLock {
        val old = guard { store.read(appId, slot) } ?: return@withLock skipped
        if (old.isEmpty()) return@withLock OptimizedImage(Optimized.SKIPPED, settled = true)
        val mix = if (slot == ArtSlot.MIX) pixels else null
        if (mix != null) {
            val m = optimizedMix(mix, old) ?: return@withLock OptimizedImage(Optimized.SKIPPED, settled = true)
            if (m == MixRewrite.Tight) return@withLock OptimizedImage(Optimized.KEPT)
            val fitted = m.fitted ?: return@withLock skipped
            if (!m.trimmed && fitted.bytes.size >= old.size) return@withLock OptimizedImage(Optimized.KEPT)
            guard { store.rewrite(appId, slot, fitted.bytes) } ?: return@withLock skipped
            disk.diskGeneration++
            // Kept as written, as a home Mix is: tight now, so the next run need not decode it again.
            val keep = guard { store.homePictures(slot) }?.firstOrNull { it.appId == appId }?.let {
                OptimizeCandidate(it.path, slot, it.bytes, it.modified, appId = appId, trim = true)
            }
            return@withLock OptimizedImage(Optimized.CONVERTED, (old.size - fitted.bytes.size).toLong().coerceAtLeast(0L), keep = keep)
        }
        if (imageTypeOf(old) == ImageType.WEBP) return@withLock OptimizedImage(Optimized.KEPT)
        val capKind = if (slot == ArtSlot.SCREENSHOT && guard { store.heroShot(appId) } == true) ArtSlot.HERO else slot
        val fitted = lenient { fitter.fit(old, ArtCaps.of(capKind)) } ?: return@withLock OptimizedImage(Optimized.SKIPPED, settled = true)
        if (fitted.bytes.size >= old.size) return@withLock OptimizedImage(Optimized.KEPT)
        guard { store.rewrite(appId, slot, fitted.bytes) } ?: return@withLock skipped
        disk.diskGeneration++
        OptimizedImage(Optimized.CONVERTED, (old.size - fitted.bytes.size).toLong())
    }
}
