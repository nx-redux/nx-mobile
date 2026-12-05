package com.nxredux.mobile.scraper

import com.nxredux.mobile.library.Entry
import com.nxredux.mobile.library.RomsSource
import com.nxredux.mobile.library.ensurePath
import com.nxredux.mobile.library.findDir
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.storage.FileRefs
import com.nxredux.mobile.storage.PrivateFiles
import com.nxredux.mobile.tryOr
import com.nxredux.mobile.tryOrNull
import com.nxredux.mobile.tryQuietly
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.concurrent.Volatile
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext

/** The home tree's folder of the Android games' pictures and info files ([HomeAndroidArt]), named as a console's is. */
const val ANDROID_ART_FOLDER = "Android ($ANDROID_CONSOLE_TAG)"

/**
 * The Android games console's pictures and info files in the home tree, laid out as a console's `.media`:
 * `Roms/Android (ANDROID)/.media/<kind folder>/<package>.<png|jpg|webp>` ([ArtSlot.folder], the extension the bytes'
 * own type), the info file in `.media/info/<package>.json`, and an empty `.media/screenshot/<package>.hero` while the
 * screenshot is a SteamGridDB hero. Named by package, as it is the same on every device and in every language. The
 * folders are made by the first write only, and a delete removes the ones it leaves empty.
 *
 * Without a home ([home] null) the pictures stay in [privateStore], the app-private store. When there is one, what
 * [privateStore] holds is moved in at the first [load] ([migrate]); a file that cannot be moved stays there for the next.
 *
 * Reset deletes only what the app wrote, as for ROM art: each path this store writes (moved-in files too) is kept in
 * its own written-art log ([LOG_FILE] in [logFiles]), and [appWritten] answers from it. A picture the user put in the
 * folder by hand is shown but never Reset or sized for Reset (Optimize images keeps it the user's); Change art's Delete
 * still takes it.
 *
 * What is stored is read once per home ([load]) and kept up to date by this store's own writes, so the console build's
 * per-game [art] lookups never touch storage. One instance per process, so every caller sees the same.
 */
class HomeAndroidArt(
    private val source: RomsSource,
    private val home: () -> ContentRef?,
    private val privateStore: PrivateAndroidArt,
    /** App-private files holding the written-art log ([LOG_FILE]); null = kept in memory only. */
    private val logFiles: PrivateFiles? = null,
    /** Where the storage calls run (Android: off the main thread). */
    private val work: CoroutineContext = EmptyCoroutineContext,
) : AndroidArtStore {
    companion object {
        val MEDIA = listOf("Roms", ANDROID_ART_FOLDER, ".media")
        /** The home-relative paths this store wrote, one per line. */
        const val LOG_FILE = "android_art_written.txt"
        private const val HERO_EXT = "hero"
        private const val INFO_EXT = "json"
        /** The extensions read, in the scanner's order (any case): a ROM's art folder is read the same way. */
        private val EXTS = listOf("png", "jpg", "jpeg", "webp")
        private val PACKAGE = Regex("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)*")
        private const val READ_MAX = 32 * 1024 * 1024

        private fun extOf(bytes: ByteArray): String = when (imageTypeOf(bytes)) {
            ImageType.JPEG -> ArtEncoding.JPEG.ext
            ImageType.WEBP -> ArtEncoding.WEBP.ext
            else -> ArtEncoding.PNG.ext
        }

        /** A file ref versioned by its modified time, so a replaced picture is a new image model; any other ref as it is. */
        private fun refOf(e: Entry): ContentRef {
            val modified = e.lastModified
            return if (FileRefs.isFile(e.ref) && modified != null) ContentRef(FileRefs.versioned(FileRefs.path(e.ref), modified)) else e.ref
        }
    }

    private data class Key(val pkg: String, val slot: ArtSlot)

    /** What [home] held at the last [load]: [home] null = no home, [privateStore] in use. */
    private class Loaded(val home: ContentRef?, val files: Map<Key, Entry>, val heroes: Set<String>)

    @Volatile private var loaded: Loaded? = null
    private val lock = Mutex()

    /** The written-art log, read at first need (the caller holds [lock]). */
    private var written: MutableSet<String>? = null
    /** The log could not be read: never saved over, as it may hold more than this process knows. */
    private var logUnread = false

    private suspend fun log(): MutableSet<String> = written ?: run {
        val text = tryOr({ logUnread = true; null }) { logFiles?.read(LOG_FILE) }
        text.orEmpty().lineSequence().map { it.trim() }.filterTo(LinkedHashSet()) { it.isNotEmpty() }
    }.also { written = it }

    private suspend fun logged(path: String): Boolean = path in log()

    /** Adds and removes paths, saving the log when it changed (the caller holds [lock]). */
    private suspend fun logEdit(add: Collection<String> = emptyList(), remove: Collection<String> = emptyList()) {
        val l = log()
        val changed = l.addAll(add) or l.removeAll(remove.toSet())
        if (changed && !logUnread) tryQuietly { logFiles?.write(LOG_FILE, l.joinToString("") { "$it\n" }) }
    }

    private fun pathOf(folder: String, name: String): String = (MEDIA + folder + name).joinToString("/")

    /** [appId]'s package (the id before `/`), or null for one that is not a package name: nothing else is ever named. */
    private fun pkg(appId: String): String? = appId.substringBefore('/').takeIf { PACKAGE.matches(it) }

    override suspend fun load(fresh: Boolean) = withContext(work) { lock.withLock { current(fresh) }; Unit }

    /** The caller holds [lock]. */
    private suspend fun current(fresh: Boolean = false): Loaded {
        val h = home()
        loaded?.let { if (!fresh && it.home == h) return it }
        if (h == null) return Loaded(null, emptyMap(), emptySet()).also { loaded = it }
        loaded = list(h)
        migrate(h)
        return loaded!!
    }

    private suspend fun list(h: ContentRef): Loaded {
        val files = HashMap<Key, Entry>()
        val heroes = HashSet<String>()
        val media = source.findDir(h, MEDIA) ?: return Loaded(h, files, heroes)
        for (slot in AndroidArtStore.STORED) {
            val dir = source.child(media, slot.folder)?.takeIf { it.isDirectory } ?: continue
            val entries = tryOr({ emptyList() }) { source.listChildren(dir.ref) }
            val ranks = HashMap<String, Int>()
            for (e in entries) {
                if (e.isDirectory) continue
                val base = e.name.substringBeforeLast('.')
                if (!PACKAGE.matches(base)) continue
                val ext = e.name.substringAfterLast('.').lowercase()
                if (slot == ArtSlot.SCREENSHOT && ext == HERO_EXT) { heroes += base; continue }
                val rank = EXTS.indexOf(ext).takeIf { it >= 0 } ?: continue
                if (rank < (ranks[base] ?: Int.MAX_VALUE)) { ranks[base] = rank; files[Key(base, slot)] = e }
            }
        }
        return Loaded(h, files, heroes)
    }

    private fun update(change: (MutableMap<Key, Entry>, MutableSet<String>) -> Unit) {
        val l = loaded ?: return
        val files = HashMap(l.files); val heroes = HashSet(l.heroes)
        change(files, heroes)
        loaded = Loaded(l.home, files, heroes)
    }

    /**
     * Moves each of [privateStore]'s files into the home ([write] / [writeHomeInfo]), then deletes it there. A file the home
     * already has as new or newer is kept (one with no modified time counts as newer) and the private one deleted. A
     * file that cannot be read, written or deleted stays, to be tried at the next load. The caller holds [lock].
     */
    private suspend fun migrate(h: ContentRef) {
        val stored = tryOr({ emptyList() }) { privateStore.stored() }
        if (stored.isEmpty()) return
        for (s in stored) tryQuietly {
            val slot = s.slot
            if (slot == null) {
                val have = source.findDir(h, MEDIA + INFO_FOLDER)?.let { source.child(it, "${s.pkg}.$INFO_EXT") }
                if (have == null || (have.lastModified ?: Long.MAX_VALUE) < s.modified) {
                    val text = privateStore.readInfo(s.pkg) ?: return@tryQuietly
                    if (!writeHomeInfo(h, s.pkg, text)) return@tryQuietly
                }
                privateStore.deleteInfo(s.pkg)
                return@tryQuietly
            }
            val have = loaded?.files?.get(Key(s.pkg, slot))
            if (have == null || (have.lastModified ?: Long.MAX_VALUE) < s.modified) {
                val bytes = privateStore.read(s.pkg, slot) ?: return@tryQuietly
                if (bytes.isNotEmpty()) {
                    val hero = slot == ArtSlot.SCREENSHOT && privateStore.heroShot(s.pkg)
                    writeHome(h, s.pkg, slot, bytes, hero) ?: return@tryQuietly
                }
            }
            privateStore.delete(s.pkg, slot)
        }
        tryQuietly { privateStore.tidy() }
    }

    override fun art(appId: String, slot: ArtSlot): ContentRef? {
        val l = loaded ?: return null
        if (l.home == null) return privateStore.art(appId, slot)
        return pkg(appId)?.let { l.files[Key(it, slot)] }?.let(::refOf)
    }

    override fun heroShot(appId: String): Boolean {
        val l = loaded ?: return false
        if (l.home == null) return privateStore.heroShot(appId)
        return pkg(appId)?.let { it in l.heroes } == true
    }

    override suspend fun write(appId: String, slot: ArtSlot, bytes: ByteArray, hero: Boolean): ContentRef? = withContext(work) {
        lock.withLock {
            val h = current().home ?: return@withLock privateStore.write(appId, slot, bytes, hero)
            val p = pkg(appId) ?: return@withLock null
            writeHome(h, p, slot, bytes, hero)
        }
    }

    override suspend fun rewrite(appId: String, slot: ArtSlot, bytes: ByteArray): ContentRef? = withContext(work) {
        lock.withLock {
            val l = current()
            val h = l.home ?: return@withLock privateStore.rewrite(appId, slot, bytes)
            val p = pkg(appId) ?: return@withLock null
            val mine = l.files[Key(p, slot)]?.let { logged(pathOf(slot.folder, it.name)) } ?: true
            writeHome(h, p, slot, bytes, hero = slot == ArtSlot.SCREENSHOT && p in l.heroes, log = mine)
        }
    }

    override suspend fun homePictures(slot: ArtSlot): List<AndroidArtStore.HomePicture> = withContext(work) {
        val l = lock.withLock { current() }
        if (l.home == null) return@withContext emptyList()
        l.files.filterKeys { it.slot == slot }.map { (k, e) -> AndroidArtStore.HomePicture(k.pkg, pathOf(slot.folder, e.name), e.sizeBytes ?: 0L, e.lastModified) }
    }

    /**
     * Writes [bytes] as [p]'s picture in [slot] named by their type, then deletes its other extensions there (one picture
     * per slot), and sets or clears the hero mark of a screenshot. [log] false: the picture stays the user's (unlogged).
     * The caller holds [lock].
     */
    private suspend fun writeHome(h: ContentRef, p: String, slot: ArtSlot, bytes: ByteArray, hero: Boolean, log: Boolean = true): ContentRef? {
        if (slot !in AndroidArtStore.STORED) return null
        val dir = source.ensurePath(h, MEDIA + slot.folder) ?: return null
        val name = "$p.${extOf(bytes)}"
        val key = Key(p, slot)
        val old = loaded?.files?.get(key)
        val path = pathOf(slot.folder, name)
        // Logged before the write, as ROM art is: a write cut short is still the app's to Reset.
        val wasLogged = logged(path)
        if (log) logEdit(add = listOf(path)) else logEdit(remove = listOf(path))
        if (!source.writeBytes(dir, name, bytes)) {
            if (log && !wasLogged && source.child(dir, name) == null) logEdit(remove = listOf(path))
            // The write may have taken the old file with it.
            if (old != null && source.child(dir, old.name) == null) update { f, _ -> f.remove(key) }
            return null
        }
        val entry = source.child(dir, name) ?: return null
        val others = (EXTS.map { "$p.$it" } + listOfNotNull(old?.name)).filter { it != name }.toSet()
        for (n in others) if (source.child(dir, n) != null && source.delete(dir, n)) logEdit(remove = listOf(pathOf(slot.folder, n)))
        var marked = loaded?.heroes?.contains(p) == true
        if (slot == ArtSlot.SCREENSHOT) {
            val mark = "$p.$HERO_EXT"
            marked = if (hero) source.writeBytes(dir, mark, ByteArray(0)) || source.child(dir, mark) != null
            else !(source.child(dir, mark) == null || source.delete(dir, mark))
        }
        update { f, heroes -> f[key] = entry; if (marked) heroes += p else heroes -= p }
        return refOf(entry)
    }

    override suspend fun read(appId: String, slot: ArtSlot): ByteArray? = withContext(work) {
        val l = lock.withLock { current() }
        if (l.home == null) return@withContext privateStore.read(appId, slot)
        val e = pkg(appId)?.let { l.files[Key(it, slot)] } ?: return@withContext null
        tryOrNull { source.readHead(e.ref, READ_MAX) }
    }

    override suspend fun size(appId: String, slot: ArtSlot): Long = withContext(work) {
        val l = lock.withLock { current() }
        if (l.home == null) return@withContext privateStore.size(appId, slot)
        pkg(appId)?.let { l.files[Key(it, slot)] }?.sizeBytes ?: 0L
    }

    override suspend fun delete(appId: String, slot: ArtSlot): Boolean = withContext(work) {
        lock.withLock {
            val h = current().home ?: return@withLock privateStore.delete(appId, slot)
            val p = pkg(appId) ?: return@withLock false
            if (slot !in AndroidArtStore.STORED) return@withLock false
            val dir = source.findDir(h, MEDIA + slot.folder)
            if (dir != null) {
                val key = Key(p, slot)
                val names = (EXTS.map { "$p.$it" } + listOfNotNull(loaded?.files?.get(key)?.name)).toSet()
                for (n in names) {
                    if (source.child(dir, n) != null && !source.delete(dir, n)) return@withLock false
                    logEdit(remove = listOf(pathOf(slot.folder, n)))
                }
                update { f, _ -> f.remove(key) }
                if (slot == ArtSlot.SCREENSHOT) {
                    val mark = "$p.$HERO_EXT"
                    if (source.child(dir, mark) == null || source.delete(dir, mark)) update { _, heroes -> heroes -= p }
                }
                prune(h, listOf(slot.folder))
            }
            true
        }
    }

    /**
     * Deletes every picture this store wrote ([LOG_FILE]) and the hero mark of each screenshot among them, and what
     * [privateStore] still holds; counts the pictures. A picture the user put there by hand stays. The info files stay:
     * Reset deletes those per game ([deleteInfo]), keeping picked ids.
     */
    override suspend fun deleteAll(): Int = withContext(work) {
        lock.withLock {
            val h = current().home ?: return@withLock privateStore.deleteAll()
            val folders = AndroidArtStore.STORED.associateBy { it.folder }
            val prefix = MEDIA.joinToString("/") + "/"
            var count = 0
            val gone = ArrayList<String>()
            for (path in log().toList()) {
                val (folder, name) = path.removePrefix(prefix).split('/').takeIf { path.startsWith(prefix) && it.size == 2 } ?: continue
                val slot = folders[folder] ?: continue
                val dir = source.findDir(h, MEDIA + folder)
                if (dir == null || source.child(dir, name) == null) { gone += path; continue }
                if (!tryOr({ false }) { source.delete(dir, name) }) continue   // stays logged: a later Reset tries again
                gone += path
                count++
                if (slot == ArtSlot.SCREENSHOT) tryQuietly { source.delete(dir, "${name.substringBeforeLast('.')}.$HERO_EXT") }
            }
            logEdit(remove = gone)
            loaded = list(h)
            prune(h, folders.keys)
            count + tryOr({ 0 }) { privateStore.deleteAll() }
        }
    }

    override suspend fun appWritten(appId: String, slot: ArtSlot): Boolean = withContext(work) {
        lock.withLock {
            val l = current()
            if (l.home == null) return@withLock privateStore.appWritten(appId, slot)
            val e = pkg(appId)?.let { l.files[Key(it, slot)] } ?: return@withLock false
            logged(pathOf(slot.folder, e.name))
        }
    }

    override suspend fun readInfo(appId: String): String? = withContext(work) {
        val h = lock.withLock { current() }.home ?: return@withContext privateStore.readInfo(appId)
        val p = pkg(appId) ?: return@withContext null
        val dir = source.findDir(h, MEDIA + INFO_FOLDER) ?: return@withContext null
        val file = source.child(dir, "$p.$INFO_EXT")?.takeIf { !it.isDirectory } ?: return@withContext null
        source.readText(file.ref) ?: throw IllegalStateException("info file unreadable")
    }

    override suspend fun writeInfo(appId: String, text: String): Boolean = withContext(work) {
        lock.withLock {
            val h = current().home ?: return@withLock privateStore.writeInfo(appId, text)
            val p = pkg(appId) ?: return@withLock false
            writeHomeInfo(h, p, text)
        }
    }

    private suspend fun writeHomeInfo(h: ContentRef, p: String, text: String): Boolean {
        val dir = source.ensurePath(h, MEDIA + INFO_FOLDER) ?: return false
        logEdit(add = listOf(pathOf(INFO_FOLDER, "$p.$INFO_EXT")))
        return source.writeText(dir, "$p.$INFO_EXT", text)
    }

    /** Deletes [appId]'s info file when this store wrote it (a hand-placed one stays: false), and one [privateStore] still holds. */
    override suspend fun deleteInfo(appId: String): Boolean = withContext(work) {
        lock.withLock {
            val h = current().home ?: return@withLock privateStore.deleteInfo(appId)
            val p = pkg(appId) ?: return@withLock false
            val dir = source.findDir(h, MEDIA + INFO_FOLDER)
            val name = "$p.$INFO_EXT"
            val path = pathOf(INFO_FOLDER, name)
            if (dir != null && source.child(dir, name) != null) {
                if (!logged(path) || !source.delete(dir, name)) return@withLock false
            }
            logEdit(remove = listOf(path))
            prune(h, listOf(INFO_FOLDER))
            tryOr({ true }) { privateStore.deleteInfo(appId) }
        }
    }

    /** Removes [folders] in `.media` when empty, then `.media` and the Android folder when that left them empty. */
    private suspend fun prune(h: ContentRef, folders: Collection<String>) = tryQuietly {
        val roms = source.findDir(h, listOf("Roms")) ?: return@tryQuietly
        val android = source.child(roms, ANDROID_ART_FOLDER)?.takeIf { it.isDirectory } ?: return@tryQuietly
        val media = source.child(android.ref, MEDIA.last())?.takeIf { it.isDirectory }
        if (media != null) {
            for (f in folders) source.deleteEmptyDirectory(media.ref, f)
            source.deleteEmptyDirectory(android.ref, MEDIA.last())
        }
        source.deleteEmptyDirectory(roms, ANDROID_ART_FOLDER)
    }
}
