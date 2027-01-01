package com.nxredux.mobile.library

import com.nxredux.mobile.runner.Console
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.runner.CoreDescriptor
import com.nxredux.mobile.runner.CoreRegistry
import com.nxredux.mobile.scraper.ANDROID_CONSOLE_TAG
import com.nxredux.mobile.scraper.ArtPaths
import com.nxredux.mobile.scraper.ArtSlot
import com.nxredux.mobile.scraper.LegacyArtMove
import com.nxredux.mobile.settings.ExtraFolder
import com.nxredux.mobile.storage.FileRefs
import com.nxredux.mobile.storage.GamePath
import com.nxredux.mobile.storage.GameRef
import com.nxredux.mobile.storage.MemorySidecarStore
import com.nxredux.mobile.storage.Recents
import com.nxredux.mobile.tryOrAny
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * One playable file found by the walk, before its folder's lookups. [relativeDir] is "Roms/<System (TAG)>" for the home
 * ("Roms/<System (TAG)>/D" for a disc folder), "" or "a/b" in an extra folder. [lookupFolder]/[lookupDir] are where its
 * art and map.txt name live: its own folder, or for a disc folder (home or extra) the folder around it.
 */
internal data class IndexedFile(
    val entry: Entry,
    val folder: ContentRef,
    val sourceId: String,
    val relativeDir: String,
    val lookupFolder: ContentRef = folder,
    val lookupDir: String = relativeDir,
    val badge: String? = null,   // [IndexedGame.badge]
)

/** One console list, built from the index by [toSystems]: every game across the home and the extra folders that resolved to [tag]. */
data class SystemFolder(
    val displayName: String,
    val tag: String,
    val core: CoreDescriptor?,
    val games: List<GameEntry>,
    val artRef: ContentRef? = null,
    val bgRef: ContentRef? = null,   // <home>/Roms/<system>/.media/bg.png (null -> app default)
    val folderName: String = "",     // the home skeleton folder's name, e.g. "Game Boy (GB)", when one exists
    val unassigned: Boolean = false, // the "Unassigned" pseudo-console: files no rule could place
    val android: Boolean = false,    // the Android games console: installed apps, not ROMs (never in the index)
) {
    val gameCount: Int get() = games.size
}

data class GameEntry(
    val ref: ContentRef,
    val fileName: String,
    val shownName: String,
    val boxartRef: ContentRef? = null,     // .media/boxart/<name> (3D box)
    val screenshotRef: ContentRef? = null, // .media/screenshot/<name>
    val box2dRef: ContentRef? = null,      // .media/boxart2d/<name>, else the legacy .media/box2d/<name> (2D front cover)
    val wheelRef: ContentRef? = null,      // .media/wheel/<name> (known, not shown)
    val mixRef: ContentRef? = null,        // .media/mix/<name> (known, not shown: Mix's has-art rule)
    val squareRef: ContentRef? = null,     // .media/square/<name> (Grid and Carousel tiles)
    val landscapeRef: ContentRef? = null,  // .media/landscape/<name> (wide tiles and backgrounds without a screenshot)
    val portraitRef: ContentRef? = null,   // .media/portrait/<name> (the box chain after the 2D box)
    val heroRef: ContentRef? = null,       // .media/hero/<name> (a game list's background)
    val heroShot: Boolean = false,         // the screenshot is a SteamGridDB hero ([IndexedGame.heroShot])
    val folder: ContentRef,
    val sourceId: String,
    val relativeDir: String,
    val lookupDir: String = relativeDir,   // where its art and map.txt name live (a disc folder's: the folder around it)
    val subtitle: String? = null,          // Unassigned list: where the file is
    val firstSeen: Long? = null,          // Home's new games ([IndexedGame.firstSeen])
    val hiddenCopies: List<GameRef> = emptyList(),   // extra copies hidden behind this home game ([IndexedGame.hiddenCopies])
    val badge: String? = null,            // the pill by its name ([IndexedGame.shownBadge])
    val msuSet: String? = null,           // its MSU set's kind, whose files go where it goes ([IndexedGame.badge])
    val badgeChoice: String? = null,      // its own badge choice; null is Auto ([IndexedGame.badgeChoice])
    val marks: GameMarks = GameMarks.NONE, // marks.txt's, never in the index
)

/** The game's line in recent.txt, shortcuts.txt, hidden.txt, marks.txt and collection files. */
val GameEntry.path: String get() = GamePath.of(GameRef(sourceId, relativeDir, fileName))

/** Every line that opens this game: its [path] and its hidden copies' ([GameEntry.hiddenCopies]). */
val GameEntry.lines: Set<String> get() = if (hiddenCopies.isEmpty()) setOf(path) else setOf(path) + hiddenCopies.map(GamePath::of)

fun GameEntry.matches(ref: GameRef): Boolean =
    sourceId == ref.sourceId && relativeDir == ref.relativeDir && fileName == ref.fileName

class LibraryScanner(
    private val source: RomsSource,
    private val sidecars: Sidecars = Sidecars(source, MemorySidecarStore()) { null },
    private val arcadeSets: () -> ArcadeSets = { ArcadeSets.EMPTY },
    private val naomiSets: () -> NaomiSets = { NaomiSets.EMPTY },
    /**
     * Where [scan], [scanOutsideConsoles] and [readArt] run: the app passes its compute dispatcher, so the work between tree
     * reads (resolving each file, parsing sheets, `systems.txt` and `map.txt`, building the art maps and the lists) never
     * lands on the main thread, while each read still hops to the source's own I/O context. Null keeps it all on the
     * caller's context (the set tables still load on `Dispatchers.Default`).
     */
    private val compute: CoroutineContext? = null,
    /** A CD or DVD CHD's sectors for the disc probe (Android's libchdr); null places GD CHDs, and takes every DVD one for PSP. */
    private val chdSectors: com.nxredux.mobile.library.disc.ChdSectors? = null,
    /**
     * The Change art picks: per game ([GameEntry.path]) its picked file slots, read once per [scan] and [readArt]: an
     * extra folder's game shows a picked slot's file from its home console folder (where the pick is written) over the
     * folder's own.
     */
    private val picks: suspend () -> Map<String, Set<ArtSlot>> = { emptyMap() },
    /**
     * The written-art log's SteamGridDB hero screenshots, as home-relative file paths
     * (`Roms/GB/.media/screenshot/Tetris.jpg`): a game whose chosen screenshot is the home tree's file at such a path
     * is [ArtRefs.heroShot]. Read at most once per [scan] and [readArt] (again after a [legacyMove] changed a folder).
     */
    private val heroShots: suspend () -> Set<String> = { emptySet() },
    /** The games' own badge choices (`badges.txt`, [GameBadges.parse]) by game path, read once per [scan]. */
    private val badgeChoices: suspend () -> Map<String, String> = { emptyMap() },
    /**
     * The one-time `grid/` move, run on each `.media` listing the scan and [readArt] read (the home tree's,
     * the mirrors' and an extra folder's own) before it is mapped. A function, so the app can hand over a mover built
     * after the scanner; null runs none.
     */
    private val legacyMove: suspend () -> LegacyArtMove? = { null },
    /** The disc-set playlists the scan writes ([DiscSets.write]): the app moves each lead disc's data to its playlist's name. */
    private val playlists: PlaylistWrites = PlaylistWrites(),
) {
    private val art = ArtworkResolver(source)

    /** The typed `.media` maps the last scan and [readArt] read, for [readArt]'s `reuse` ([ArtworkResolver.SubArtMaps]). */
    private val artMaps = ArtworkResolver.SubArtMaps()

    private class HomeFolder(val folderName: String, val displayName: String, val artRef: ContentRef?, val bgRef: ContentRef?)

    /** One folder's typed `.media` art (by base name, per [ArtworkResolver.TYPED] folder) and `map.txt` aliases, looked up once per scan. */
    private class FolderLookup(
        val box3d: Map<String, ContentRef>, val box2d: Map<String, ContentRef>, val screenshot: Map<String, ContentRef>,
        val names: Map<String, String>,
        val wheel: Map<String, ContentRef> = emptyMap(), val mix: Map<String, ContentRef> = emptyMap(),
        val square: Map<String, ContentRef> = emptyMap(),
        val landscape: Map<String, ContentRef> = emptyMap(), val portrait: Map<String, ContentRef> = emptyMap(),
        val hero: Map<String, ContentRef> = emptyMap(),
        /** The names in [screenshot] whose file is a SteamGridDB hero ([heroShots]); an extra folder's own files never are. */
        val heroes: Set<String> = emptySet(),
        /** An extra folder's game's art in the home tree alone ([withMirror]), for its picked slots. */
        val mirror: FolderLookup? = null,
    ) {
        /**
         * A game's art of every kind: the file named for [key] (a disc folder's name, else the file's base name), else
         * for [base]. The one place an art kind is mapped: the scan and [readArt] both read it. [picked]: the file slots
         * that are a Change art pick, each the mirror's first.
         */
        fun artFor(key: String, base: String, picked: Set<ArtSlot> = emptySet()): ArtRefs {
            fun Map<String, ContentRef>.of(): String? = (this[key] ?: this[base])?.value
            fun Map<String, ContentRef>.nameOf(): String? = if (key in this) key else base.takeIf { it in this }
            val m = mirror?.takeIf { picked.isNotEmpty() }
            fun slot(s: ArtSlot, mine: Map<String, ContentRef>, theirs: Map<String, ContentRef>?): String? =
                (if (s in picked) theirs?.of() else null) ?: mine.of()
            // The screenshot and whether it is a hero, from the same map and name.
            val mirrorName = if (ArtSlot.SCREENSHOT in picked) m?.screenshot?.nameOf() else null
            val shotName = if (mirrorName != null) null else screenshot.nameOf()
            return ArtRefs(
                boxart = slot(ArtSlot.BOX_3D, box3d, m?.box3d), box2d = slot(ArtSlot.BOX_2D, box2d, m?.box2d),
                screenshot = mirrorName?.let { m?.screenshot?.get(it) }?.value ?: shotName?.let { screenshot[it] }?.value,
                wheel = slot(ArtSlot.WHEEL, wheel, m?.wheel), mix = slot(ArtSlot.MIX, mix, m?.mix), square = slot(ArtSlot.SQUARE, square, m?.square),
                landscape = slot(ArtSlot.LANDSCAPE, landscape, m?.landscape), portrait = slot(ArtSlot.PORTRAIT, portrait, m?.portrait),
                hero = slot(ArtSlot.HERO, hero, m?.hero),
                heroShot = if (mirrorName != null) mirrorName in m?.heroes.orEmpty() else shotName != null && shotName in heroes,
            )
        }
    }

    /**
     * The whole library: the home's `Roms/<System (TAG)>/` folders (a file's `systems.txt` entry may move it to another
     * tag) plus every extra folder resolved in place with [defaultTags], merged by tag, each game filled from its
     * folder's `.media` and `map.txt`. Empty and coreless systems are kept; Unassigned is last when not empty. An extra
     * folder that cannot be listed is reported to [onExtraFailed], skipped and left out of [LibraryIndex.extras]; one
     * that cannot be listed because its storage is not mounted ([RomsSource.isOffline]) is not a failure: it stays in
     * [LibraryIndex.extras] with no games and is recorded in [LibraryIndex.offline]. An extra [previous] recorded offline
     * whose volume is mounted again may still fail as gone for a moment (the provider refreshes its roots after the
     * volume reports mounted): it is listed again after [REMOUNT_RETRY_MILLIS], and when that fails too it is kept as
     * offline once more ([LibraryIndex.lateMount]); a second such scan reports it. A listing the provider hides
     * ([ListingUnavailable]) fails the whole scan: the caller keeps its index. Each folder is listed once per scan
     * ([ScanReads]); the whole walk runs on [compute] (the source's reads switch to its I/O context themselves). Each disc
     * sheet's and peeked zip's head is read once and kept in [LibraryIndex.heads]: a later scan reuses it while the file's
     * size and modified time are unchanged ([HeadReads]).
     */
    suspend fun scan(
        home: ContentRef,
        extras: List<ExtraFolder>,
        defaultTags: Map<String, String>,
        previous: LibraryIndex? = null,
        onExtraFailed: suspend (ExtraFolder, Throwable) -> Unit = { _, _ -> },
    ): LibraryIndex = onCompute {
        val byTag = LinkedHashMap<String, MutableList<IndexedFile>>()
        val unassigned = ArrayList<IndexedFile>()
        val homeFolders = HashMap<String, HomeFolder>()
        val reads = ScanReads(source, sidecars, home)
        artMaps.clear()   // refilled with every typed folder this scan lists
        val heads = HeadReads(source, previous?.heads.orEmpty())
        indexHome(reads, heads, byTag, homeFolders, defaultTags)
        val probes = DiscProbes(com.nxredux.mobile.library.disc.DiscProbe(source, chdSectors), previous?.probes.orEmpty())
        val loose = LooseResolver(source, reads, { console -> console.defaultTagFor(defaultTags[console.id]) }, probes::consoleOf, heads, playlists)
        val scanned = ArrayList<ExtraFolder>()
        val offline = ArrayList<String>()
        val lateMount = ArrayList<String>()
        suspend fun list(extra: ExtraFolder): Result<List<LooseFile>> =
            try {
                // Revoked access can list a file extra as empty rather than fail: offline is decided before any listing is trusted.
                if (FileRefs.isFile(extra.ref) && source.isOffline(extra.ref)) throw IllegalStateException("File folder is offline")
                Result.success(loose.scan(extra.ref, extra.id))
            } catch (e: CancellationException) { throw e } catch (e: ListingUnavailable) { throw e } catch (e: Throwable) { Result.failure(e) }
        for (extra in extras) {
            var listed = list(extra)
            val remounted = listed.isFailure && previous != null && extra.id in previous.offline && extra.id !in previous.lateMount
            if (remounted && !source.isOffline(extra.ref)) {
                delay(REMOUNT_RETRY_MILLIS)
                listed = list(extra)
            }
            val files = listed.getOrNull()
            if (files == null) {
                when {
                    source.isOffline(extra.ref) -> { scanned += extra; offline += extra.id }
                    remounted -> { scanned += extra; offline += extra.id; lateMount += extra.id }   // not back yet: kept offline for one more scan
                    else -> onExtraFailed(extra, listed.exceptionOrNull()!!)
                }
                continue
            }
            // Only a root that listed nothing can be a hidden one: an extra whose games moved away but whose folders stay
            // lists those folders, so it is a really empty extra (the listing is cached, so this costs no read).
            if (files.isEmpty() && previous != null && reads.list(extra.ref).isEmpty()) hiddenRootCheck(extra, previous)
            scanned += extra
            for (f in files) {
                val ix = IndexedFile(f.entry, f.folder, extra.id, f.relativeDir, f.lookupFolder, f.lookupDir, f.badge)
                if (f.tag == null) unassigned += ix else byTag.getOrPut(f.tag) { ArrayList() } += ix
            }
        }
        val lookups = HashMap<Pair<ContentRef, String?>, FolderLookup>()
        val sets = ScanSets()
        val picked = pickedGames()
        val badges = tryOrAny({ emptyMap() }) { badgeChoices() }
        val heroes = HeroShots()
        val consoles = ConsoleMedia(reads, heroes)
        val extraNames = scanned.associate { it.id to source.displayName(it.ref) }
        val systems = ArrayList<IndexedSystem>()
        for ((tag, files) in byTag) {
            val hf = homeFolders[CoreRegistry.consoleTag(tag)]   // every emulator's games sit in the console's folders
            systems += IndexedSystem(
                tag = tag,
                displayName = hf?.displayName ?: CoreRegistry.consoleOf(tag)?.displayName ?: tag,
                folderName = hf?.folderName ?: "",
                art = hf?.artRef?.value,
                bg = hf?.bgRef?.value,
                games = indexGames(reads, files, lookups, tag, sets, extraNames, picked, badges, heroes, consoles, ArtPaths.homeConsoleFolder(tag, hf?.folderName)),
            )
        }
        if (unassigned.isNotEmpty()) systems += IndexedSystem(tag = "", displayName = UNASSIGNED, unassigned = true, games = indexGames(reads, unassigned, lookups, null, sets, extraNames, picked, badges, heroes, consoles, null))
        LibraryIndex(
            LibraryIndex.VERSION, home.value, scanned.map { IndexedExtra(it.id, it.ref.value) }, defaultTags, systems.inLibraryOrder(), offline, lateMount,
            probes = probes.used, heads = heads.used,
        )
    }

    /** [block] on [compute] (the caller's context when null): see [compute]. */
    private suspend fun <T> onCompute(block: suspend () -> T): T = withContext(compute ?: EmptyCoroutineContext) { block() }

    /**
     * The home's files outside its console folders, resolved as an extra folder's are: console from folder names, then
     * file type, then a disc's contents; a tag of null is a file nothing places. Those in `Roms/` itself or in a folder
     * there not named `<Console (TAG)>` ("Roms/GBA"), and, unless [romsOnly], those outside `Roms/`. The home's other own
     * folders and a card root's system ones ([HOME_SKIP]) and BIOS files are left out. The placed ones can be moved into
     * their console folder ([RomMover.planLoose]); they are never listed where they lie.
     */
    suspend fun scanOutsideConsoles(home: ContentRef, defaultTags: Map<String, String>, romsOnly: Boolean = false): List<LooseFile> = onCompute {
        val reads = ScanReads(source, sidecars, null)
        val probes = DiscProbes(com.nxredux.mobile.library.disc.DiscProbe(source, chdSectors), emptyList())
        val defaultTag = { console: Console -> console.defaultTagFor(defaultTags[console.id]) }
        val resolver = LooseResolver(source, reads, defaultTag, probes::consoleOf, playlists = PlaylistWrites(allowed = { false }))
        val roms = source.child(home, ROMS)?.ref?.let { dir ->
            val consoles = reads.list(dir).filter { it.isDirectory && Names.parseSystemFolder(it.name) != null }.mapTo(HashSet()) { it.name.lowercase() }
            resolver.scan(dir, OUTSIDE_SOURCE, skipTop = consoles + HOME_SKIP, at = ROMS)
        }.orEmpty()
        val outside = if (romsOnly) emptyList() else resolver.scan(home, OUTSIDE_SOURCE, skipTop = HOME_SKIP)
        (outside + roms).filter { it.entry.name.lowercase() !in CoreRegistry.biosFileNames }
            .map { f -> if (f.tag == null || outsidePlaced(f, defaultTag)) f else f.copy(tag = null) }
    }

    /**
     * Whether an outside file's console holds, so it may be moved: inside a folder that names a console it must be that
     * console's (a readme.md in "Game Boy Advance" is no Mega Drive game); anywhere, a `.md` placed by its extension alone
     * is taken for a text file. An extra folder lists such files as they are; a move would carry them off.
     */
    private fun outsidePlaced(f: LooseFile, defaultTag: (Console) -> String): Boolean {
        val console = CoreRegistry.consoleOf(f.tag ?: return false) ?: return true
        val named = Resolution.FolderHints.of(f.relativeDir.split('/').filter { it.isNotEmpty() }.reversed(), defaultTag).tags
            .mapNotNull { CoreRegistry.consoleOf(it) }
        if (named.isNotEmpty()) return console in named
        return Names.extensionOf(f.entry.name) != "md"
    }

    /**
     * An extra whose root listed nothing at all while [previous] had games in it: its root may be hidden by the provider (a
     * tree root has no parent to check). One previous game's first path segment is looked up by name; still there means the listing
     * lied, so the scan fails with [ListingUnavailable] and the caller keeps the old index.
     */
    private suspend fun hiddenRootCheck(extra: ExtraFolder, previous: LibraryIndex) {
        val game = previous.systems.asSequence().flatMap { it.games.asSequence() }.firstOrNull { it.source == extra.id } ?: return
        val segment = game.dir.substringBefore('/').ifEmpty { game.file }
        if (source.child(extra.ref, segment) != null) throw ListingUnavailable(extra.ref.value)
    }

    private suspend fun indexHome(reads: ScanReads, heads: HeadReads, byTag: MutableMap<String, MutableList<IndexedFile>>, homeFolders: MutableMap<String, HomeFolder>, defaultTags: Map<String, String>) {
        val roms = reads.home?.dir(listOf("Roms")) ?: return
        val systemFolders = reads.list(roms)
        val rootArt = art.mediaMap(systemFolders, reads::list)
        for (entry in systemFolders) {
            if (!entry.isDirectory || Names.isHidden(entry.name)) continue
            val (display, folderTag) = Names.parseSystemFolder(entry.name) ?: continue
            // The Android apps' own pictures and info (HomeAndroidArt): the apps come from the installed ones, never this folder.
            if (folderTag.uppercase() == ANDROID_CONSOLE_TAG) continue
            // A folder's tag names only its console (a tag the handheld shares across consoles, by the display name):
            // its games run the emulator Default emulators picks for that console. A tag of no console stands as it is.
            val console = CoreRegistry.consoleOfFolder(display, folderTag)
            val own = console?.defaultTagFor(defaultTags[console.id]) ?: folderTag.uppercase()
            val relativeDir = "Roms/${entry.name}"
            val children = listingWithPlaylists(reads, heads, entry.ref, Recents.HOME, relativeDir, own)
            // Several folders can hold one console: the one named like the console gives the system its name and art,
            // the one named by the console tag among those, else the first found.
            val key = console?.defaultTag ?: own
            fun rank(name: String, shown: String) =
                (if (shown == console?.displayName) 0 else 2) + (if (Names.parseSystemFolder(name)?.second?.uppercase() == key) 0 else 1)
            val known = homeFolders[key]
            if (known == null || rank(entry.name, display) < rank(known.folderName, known.displayName)) {
                homeFolders[key] = HomeFolder(entry.name, display, art.artFor(rootArt, entry.name, true), art.mediaMap(children, reads::list)["bg"])
            }
            byTag.getOrPut(own) { ArrayList() }   // an empty skeleton folder is still indexed (count 0)
            val sidecar = reads.sidecars.read(Recents.HOME, relativeDir, children)
            val files = children.filter { !it.isDirectory && !Names.isHidden(it.name) }
            val loaded = DiscSheet.hiddenNamed(files, heads::sheetNames) + MsuSets.hiddenSheets(files)
            val hidden = loaded + DiscSets.hidden(files.map { it.name }.filter { it.lowercase() !in loaded }, own)
            val sheetFolders = DiscSheet.foldersNamed(files, heads::sheetNames)
            val discs = CoreRegistry.forTag(own)?.extensions?.let { "m3u" in it || "cue" in it || "gdi" in it } == true
            val msu = console?.id in MsuSets.CONSOLES
            val sets = if (msu) MsuSets.Folder(files.map { it.name }) else null
            for (c in children) {
                if (Names.isHidden(c.name)) continue
                if (c.isDirectory) {
                    if (c.name.lowercase() in sheetFolders) continue
                    if (discs || msu) gameFolder(reads, c, entry.ref, relativeDir, own, console, discs, msu)?.let { (t, f) -> byTag.getOrPut(t) { ArrayList() } += f }
                    continue
                }
                if (c.name.lowercase() in hidden) continue
                val fileTag = homeTag(c.name, sidecar[c.name], own, console) ?: continue
                byTag.getOrPut(fileTag) { ArrayList() } += IndexedFile(c, entry.ref, Recents.HOME, relativeDir, badge = sets?.kind(c.name))
            }
        }
    }

    /**
     * The tag a home file lists under: its sidecar tag (when known and one of [console]'s, [CoreRegistry.tagOn]: a
     * handheld's GPGX in a Master System folder is GPGX_SMS; another console's is ignored), else [ownTag], the emulator
     * Default emulators picks for its folder's console (whichever of the console's tags names the folder). A folder of
     * no console takes any known sidecar tag. An archive keeps that tag: it is unpacked at launch, where its inner file
     * is checked against the core. A bare file that tag's core cannot run lists under the first tag of the same console
     * whose core can (a `.gba` in "Game Boy (GB)"). A tag with no core keeps every file. Null: nothing there runs it,
     * so it is not listed.
     */
    private fun homeTag(fileName: String, sidecarTag: String?, ownTag: String, console: Console?): String? {
        val side = sidecarTag?.takeIf { CoreRegistry.forTag(it) != null }
        val tag = (if (console == null) side else side?.let { CoreRegistry.tagOn(console, it) }) ?: ownTag
        val core = CoreRegistry.forTag(tag) ?: return tag
        if (Names.isArchive(fileName)) return tag
        val ext = Names.extensionOf(fileName)
        if (ext in core.extensions) return tag
        return CoreRegistry.consoleOf(tag)?.tags?.firstOrNull { t -> CoreRegistry.forTag(t)?.let { ext in it.extensions } == true }
    }

    /**
     * [dir]'s listing once each loose disc set in it that [tag]'s emulator can take as a playlist has one
     * ([DiscSets.write]); [playlists] hears of each right after it is written, before this folder's sidecars are read.
     */
    private suspend fun listingWithPlaylists(reads: ScanReads, heads: HeadReads, dir: ContentRef, sourceId: String, relativeDir: String, tag: String): List<Entry> {
        val children = reads.list(dir)
        val files = children.filter { !it.isDirectory && !Names.isHidden(it.name) }
        if (files.none { DiscSets.discNumber(it.name) != null }) return children
        val loaded = DiscSheet.hiddenNamed(files, heads::sheetNames)
        val sets = DiscSets.groups(files.map { it.name }.filter { it.lowercase() !in loaded }).filter { DiscSets.playlistFits(tag, it) }
        if (sets.isEmpty() || !playlists.allowed()) return children
        val names = files.map { it.name }
        var wrote = false
        for (set in sets) {
            val playlist = DiscSets.write(source, dir, set, names) ?: continue
            wrote = true
            playlists.made(PlaylistMade(sourceId, relativeDir, dir, tag, set.first(), playlist.name))
        }
        if (!wrote) return children
        reads.forget(dir)
        return reads.list(dir)
    }

    /**
     * A game folder: a subfolder `D/` of a system folder that is one game. [msu]: an MSU pack, its only ROM with its set
     * beside it ([MsuSets.folderRom]), checked first (a pack's cue would read as a disc folder's sheet); else, [discs]:
     * NX Redux's disc folder, `D/` holding `D.m3u` (else `D.cue`, else `D.gdi`, any case; [DiscSheet.folderSheet]). It is
     * listed from `D/` (so the launch finds its files and `D/systems.txt` holds its tag) with art and name from the
     * system folder, keyed by `D`. Null when `D/` is neither, or no tag of the console runs it.
     */
    private suspend fun gameFolder(
        reads: ScanReads, dir: Entry, systemFolder: ContentRef, systemDir: String, ownTag: String, console: Console?, discs: Boolean, msu: Boolean,
    ): Pair<String, IndexedFile>? {
        val children = reads.list(dir.ref)
        val pack = if (msu) MsuSets.folderRom(children) else null
        val file = pack ?: (if (discs) DiscSheet.folderSheet(dir.name, children) else null) ?: return null
        val dirPath = "$systemDir/${dir.name}"
        val tag = homeTag(file.name, reads.sidecars.read(Recents.HOME, dirPath, children)[file.name], ownTag, console) ?: return null
        val badge = pack?.let { MsuSets.Folder(children.map { c -> c.name }).kind(it.name) }
        return tag to IndexedFile(file, dir.ref, Recents.HOME, dirPath, lookupFolder = systemFolder, lookupDir = systemDir, badge = badge)
    }

    /** The arcade set tables for one scan: each resolved at most once, and only when a system that uses it is indexed. */
    private inner class ScanSets {
        private var sets: ArcadeSets? = null
        private var naomi: NaomiSets? = null

        /** The first call may parse a large file (Android reads it from assets), so it runs off the calling thread. */
        suspend fun get(): ArcadeSets = sets ?: withContext(compute ?: Dispatchers.Default) { arcadeSets() }.also { sets = it }

        suspend fun naomi(): NaomiSets = naomi ?: withContext(compute ?: Dispatchers.Default) { naomiSets() }.also { naomi = it }
    }

    /**
     * [files] as index games in list order; each lookup folder is looked up once per scan. [tag] null = Unassigned.
     * A game's name is its `map.txt` alias as written, else (as the Brick) its arcade title through [Names.plainTitle]
     * (fbneo's table, or flycast's for a DC zip/7z) or its file name through [Names.plainName]; plain names that collide in
     * the list show their stems instead ([disambiguated]). [extraNames] maps an extra's id to the name the user sees for it.
     * Runs on [compute] with the rest of the scan.
     */
    private suspend fun indexGames(
        reads: ScanReads, files: List<IndexedFile>, lookups: MutableMap<Pair<ContentRef, String?>, FolderLookup>, tag: String?, scanSets: ScanSets, extraNames: Map<String, String>,
        picked: Map<String, Set<ArtSlot>>, badges: Map<String, String>, heroes: HeroShots, consoles: ConsoleMedia, consoleFolder: String?,
    ): List<IndexedGame> {
        // Read only for a console with extra folder games: a home game's art is in its own folder.
        val console = if (files.any { it.sourceId != Recents.HOME }) consoles.of(consoleFolder) else null
        fun key(f: IndexedFile) = f.lookupFolder to (if (f.sourceId == Recents.HOME) null else console?.name)
        for (f in files) key(f).let { k -> if (k !in lookups) lookups[k] = lookup(reads, f, heroes, console) }
        val core = tag?.let { CoreRegistry.forTag(it)?.id }
        val sets = if (core == ARCADE_CORE && files.isNotEmpty()) scanSets.get() else ArcadeSets.EMPTY
        val naomi = if (core == NAOMI_CORE && files.any { Names.isArchive(it.entry.name) }) scanSets.naomi() else NaomiSets.EMPTY
        return buildGames(files, { f -> lookups.getValue(key(f)) }, tag, core, sets, naomi, extraNames, picked, badges)
    }

    private fun buildGames(
        files: List<IndexedFile>, lookups: (IndexedFile) -> FolderLookup, tag: String?, core: String?, sets: ArcadeSets, naomi: NaomiSets, extraNames: Map<String, String>,
        picked: Map<String, Set<ArtSlot>>, badges: Map<String, String>,
    ): List<IndexedGame> {
        val out = ArrayList<IndexedGame>()
        val plain = ArrayList<Boolean>()   // per out entry: named by a rule, not an alias
        val arcade = core == ARCADE_CORE
        for (f in files) {
            val look = lookups(f)
            val name = f.entry.name
            val base = Names.stripExtension(name)
            // A disc folder's game is keyed by its folder's name (its sheet matches it in any case).
            val discDir = if (f.lookupFolder != f.folder) f.relativeDir.substringAfterLast('/') else null
            val key = discDir ?: base
            val alias = look.names[name] ?: discDir?.let { look.names[it] }
            if (alias != null && alias.startsWith(".")) continue   // the Brick hides a "."-aliased entry (nextui content.c)
            if (name.lowercase() in CoreRegistry.biosFileNames) continue   // scph1001.bin, disksys.rom ... left in a ROM folder
            if (arcade && sets.isBios(base)) continue               // neogeo.zip, pgm.zip ...: needed beside the games, not listed
            val naomiSet = core == NAOMI_CORE && Names.isArchive(name)   // a DC zip/7z: a NAOMI/Atomiswave set or a zipped disc
            if (naomiSet && naomi.isBios(base)) continue           // naomi.zip, awbios.zip ...: belong in Bios/DC/, not listed
            out += IndexedGame(
                source = f.sourceId, dir = f.relativeDir, file = name, ref = f.entry.ref.value, folder = f.folder.value,
                name = alias ?: (if (arcade) sets.title(base)?.let(Names::plainTitle) else null)
                    ?: (if (naomiSet) naomi.title(base)?.let(Names::plainTitle) else null) ?: Names.plainName(key),
                lookupDir = f.lookupDir,
                firstSeen = f.entry.lastModified,   // the file's date; withFirstSeen keeps a known game's
                badge = f.badge,
                badgeChoice = GameBadges.choiceOf(badges[GamePath.of(GameRef(f.sourceId, f.relativeDir, name))]),
            ).withArt(look.artFor(key, base, picked = pickedSlots(picked, f.sourceId, f.relativeDir, name)))
            plain += alias == null
        }
        // An extra folder's copy of a home game (the same file name, any case) is left out: the home copy is the one
        // listed. Not for Unassigned (tag null), whose rows are each file where it lies. A copy is the same file name
        // in the same place: both loose in their console's folder, or both in a folder of the same name. A generic name
        // (a PSP EBOOT.PBP) in differently named game folders, or one loose and one in a game folder, is two games.
        // A game's own folder (lowercase), null when it lies loose in its console's folder: the home's Roms/<System>, an
        // extra's root or its <TAG> / "<System> (<TAG>)" folder, or one its console's name places ("My Game Boy Advance").
        val console = tag?.let { CoreRegistry.consoleOf(it) }
        fun namesConsole(folder: String): Boolean = console != null && (
            CoreRegistry.consoleForFolderName(folder) == console ||
                Names.parseSystemFolder(folder)?.let { (d, t) -> CoreRegistry.consoleOfFolder(d, t) } == console
            )
        fun gameFolder(g: IndexedGame): String? {
            val last = g.dir.substringAfterLast('/')
            val loose = if (g.source == Recents.HOME) g.dir.count { it == '/' } <= 1
            else last.isEmpty() || last.equals(tag, ignoreCase = true) || last.endsWith("($tag)", ignoreCase = true) || namesConsole(last)
            return if (loose) null else last.lowercase()
        }
        // Each hidden copy's path goes on the home game it duplicates, so lines written for the copy still resolve.
        val home = HashMap<Pair<String, String?>, Int>()
        if (tag != null) out.forEachIndexed { i, g -> if (g.source == Recents.HOME) home.putIfAbsent(g.file.lowercase() to gameFolder(g), i) }
        val copies = HashMap<Int, MutableList<String>>()
        val kept = out.indices.filter { i ->
            val g = out[i]
            val twin = if (g.source == Recents.HOME) null else home[g.file.lowercase() to gameFolder(g)]
            twin?.let { copies.getOrPut(it) { ArrayList() } += GamePath.of(GameRef(g.source, g.dir, g.file)) }
            twin == null
        }
        val games = kept.map { i -> copies[i]?.let { out[i].copy(hiddenCopies = it) } ?: out[i] }
        return disambiguated(games, kept.map { plain[it] }, byFolder = tag != null, extraNames).inNameOrder()
    }

    /**
     * The Brick's duplicate rule: a rule-named game whose name another rule-named game in its folder shares (case-sensitive)
     * shows its stem, or for a disc folder's game its folder's name. A folder is a source and [IndexedGame.lookupDir] (a
     * disc folder counts as the folder around it). When the name is shared across folders ([byFolder]; not Unassigned,
     * whose rows always show their dir, and where the whole list is one folder), a copy alone in its folder keeps its clean
     * name, and every copy in an extra folder shows that folder's last name as [IndexedGame.subtitle] ([folderLabel]); a
     * home copy shows none. Games with different badges ([IndexedGame.shownBadge]: an MSU pack beside its plain ROM, a
     * hack beside its original) never share a name: the badge tells them apart.
     */
    private fun disambiguated(games: List<IndexedGame>, plain: List<Boolean>, byFolder: Boolean, extraNames: Map<String, String>): List<IndexedGame> {
        fun folder(g: IndexedGame) = if (byFolder) g.source to g.lookupDir else "" to ""
        fun shown(g: IndexedGame) = g.name to g.shownBadge
        val folders = HashMap<Pair<String, String?>, MutableSet<Pair<String, String>>>()
        val counts = HashMap<Pair<Pair<String, String?>, Pair<String, String>>, Int>()
        games.forEachIndexed { i, g ->
            if (!plain[i]) return@forEachIndexed
            folders.getOrPut(shown(g)) { HashSet() } += folder(g)
            val key = shown(g) to folder(g)
            counts[key] = (counts[key] ?: 0) + 1
        }
        return games.mapIndexed { i, g ->
            if (!plain[i]) return@mapIndexed g
            val stem = counts.getValue(shown(g) to folder(g)) > 1
            val elsewhere = folders.getValue(shown(g)).size > 1
            g.copy(
                name = if (!stem) g.name else if (g.lookupDir != g.dir) g.dir.substringAfterLast('/') else Names.stripExtension(g.file),
                subtitle = if (elsewhere) folderLabel(g, extraNames) else g.subtitle,
            )
        }
    }

    /** The last name of the folder [g] comes from in an extra: its nested dir's last segment, else the extra's name. Null in the home. */
    private fun folderLabel(g: IndexedGame, extraNames: Map<String, String>): String? {
        if (g.source == Recents.HOME) return null
        return if (g.lookupDir.isEmpty()) extraNames[g.source] ?: g.source else g.lookupDir.substringAfterLast('/')
    }

    /**
     * [f]'s folder lookup; an extra folder's game's with its art in the home tree ([homeArt]: its [console]'s folder,
     * then its mirror). An extra folder's lookup failure (a revoked or odd provider) stays inside that extra: its
     * games keep their file names and no art. A home failure propagates, since it means the home is unreadable, and so
     * does a hidden listing ([ListingUnavailable]) anywhere.
     */
    private suspend fun lookup(reads: ScanReads, f: IndexedFile, heroes: HeroShots, console: ConsoleMedia.Folder?): FolderLookup {
        if (f.sourceId == Recents.HOME) return readLookup(reads, f, heroes)
        val own = try { readLookup(reads, f, heroes) } catch (e: CancellationException) { throw e } catch (e: ListingUnavailable) { throw e } catch (e: Throwable) { NO_LOOKUP }
        return withMirror(own, homeArt(console?.lookup, quietly { mirrorLookup(reads, f.sourceId, f.lookupDir, heroes) }))
    }

    /** [block]'s lookup, null when it fails; cancellation and a hidden listing ([ListingUnavailable]) still throw. */
    private suspend fun quietly(block: suspend () -> FolderLookup?): FolderLookup? =
        try { block() } catch (e: CancellationException) { throw e } catch (e: ListingUnavailable) { throw e } catch (e: Throwable) { null }

    /**
     * An extra folder's game's art in the home tree: its home console folder's `.media` ([console]), where its art is
     * written, each name it lacks filled from the extra's [mirror] (a mirror left from earlier versions, read until its
     * files are moved home).
     */
    private fun homeArt(console: FolderLookup?, mirror: FolderLookup?): FolderLookup? {
        if (console == null || mirror == null) return console ?: mirror
        return FolderLookup(
            mirror.box3d + console.box3d, mirror.box2d + console.box2d, mirror.screenshot + console.screenshot, emptyMap(),
            mirror.wheel + console.wheel, mirror.mix + console.mix, mirror.square + console.square,
            mirror.landscape + console.landscape, mirror.portrait + console.portrait, mirror.hero + console.hero,
            heroes = console.heroes + (mirror.heroes - console.screenshot.keys),
        )
    }

    /** [own] with an extra folder's game's art in the home tree ([homeArt]). */
    private fun withMirror(own: FolderLookup, mirror: FolderLookup?): FolderLookup {
        mirror ?: return own
        // The extra folder's own `.media` wins per typed folder; the home tree fills only the names it lacks there.
        return FolderLookup(
            mirror.box3d + own.box3d, mirror.box2d + own.box2d, mirror.screenshot + own.screenshot, own.names,
            mirror.wheel + own.wheel, mirror.mix + own.mix, mirror.square + own.square,
            mirror.landscape + own.landscape, mirror.portrait + own.portrait, mirror.hero + own.hero,
            heroes = own.heroes + (mirror.heroes - own.screenshot.keys), mirror = mirror,
        )
    }

    /** The picked slots per game; a failed read is none (the folders' own files then). */
    private suspend fun pickedGames(): Map<String, Set<ArtSlot>> =
        tryOrAny({ emptyMap() }) { picks() }

    /** An extra folder's game's picked slots in [picked] (a home game's pick is in its own folder: nothing to prefer). */
    private fun pickedSlots(picked: Map<String, Set<ArtSlot>>, sourceId: String, dir: String, file: String): Set<ArtSlot> =
        if (sourceId == Recents.HOME || picked.isEmpty()) emptySet() else picked[GamePath.of(GameRef(sourceId, dir, file))].orEmpty()

    /** The scan's (or [readArt]'s) [heroShots], read when first needed and again after a [legacyMove] changed a folder; a failed read is none. */
    private inner class HeroShots {
        private var shots: Set<String>? = null
        suspend fun get(): Set<String> = shots
            ?: tryOrAny({ emptySet() }) { heroShots() }.also { shots = it }
        fun stale() { shots = null }
    }

    /**
     * The `.media` folder [media]'s listing after the [legacyMove] ([homeSegments]: its home-relative path, null for an
     * extra folder's own, which the move leaves alone), and whether the move changed it (then it is listed again).
     */
    private suspend fun mediaEntries(reads: ScanReads, media: ContentRef, homeSegments: List<String>?, heroes: HeroShots): Pair<List<Entry>, Boolean> {
        val listed = reads.list(media)
        val mover = legacyMove() ?: return listed to false
        if (!mover.move(media, listed, homeSegments)) return listed to false
        reads.forget(media)
        heroes.stale()   // the log's hero paths moved with the files
        return reads.list(media) to true
    }

    /** A folder's `.media` path in the home tree ([Recents.HOME]'s [dir]), else null (an extra folder's own: nothing logged). */
    private fun homeMedia(sourceId: String, dir: String): List<String>? =
        if (sourceId == Recents.HOME) dir.split('/').filter { it.isNotEmpty() } + ".media" else null

    private suspend fun readLookup(reads: ScanReads, f: IndexedFile, heroes: HeroShots): FolderLookup {
        val children = reads.list(f.lookupFolder)   // already listed by the walk
        val homeSegments = homeMedia(f.sourceId, f.lookupDir)
        val media = children.firstOrNull { it.isDirectory && it.name == ".media" }
            ?.let { mediaEntries(reads, it.ref, homeSegments, heroes).first } ?: emptyList()
        val names = reads.sidecars.displayNames(f.sourceId, f.lookupDir, children)   // in-folder map.txt, then an extra's .sources copy
        return mediaLookup(reads, media, names, heroes = heroes, heroDir = homeSegments)
    }

    /**
     * Only the typed folders: an untyped `.media/<name>.png` (NX Redux's old mix) is not a game's art. The 2D box is
     * `boxart2d/`, else the legacy `box2d/` per name. An extra folder's own `.media` ([heroDir] null) is only read, never
     * moved to the typed names ([com.nxredux.mobile.scraper.LegacyArtMove]): its legacy `grid/` reads as the 2D box and
     * its `hero/` also as the screenshot, each under the typed folder's file of the same name. `hero/` is the hero
     * everywhere.
     */
    private suspend fun mediaLookup(
        reads: ScanReads, media: List<Entry>, names: Map<String, String>, reuse: Boolean = false, heroes: HeroShots, heroDir: List<String>?,
    ): FolderLookup {
        // Through the scan's listings: a home console folder's art is read for its own games and an extra's alike.
        suspend fun sub(name: String) = art.subArtMap(media, name, artMaps, reuse, reads::list)
        val shotFiles = art.subArtFiles(media, "screenshot", artMaps, reuse, reads::list)
        // [heroDir]: this `.media`'s home-relative path, where the log's hero paths are ([heroShots]). Each name's chosen
        // file is checked by its full name, as the engine checks it (a hand-placed G.png beside a logged hero G.jpg is
        // the one shown, and no hero).
        val hero = if (heroDir == null || shotFiles.isEmpty()) emptySet() else heroes.get().let { all ->
            val at = (heroDir + "screenshot").joinToString("/")
            if (all.isEmpty()) emptySet() else shotFiles.filterTo(HashMap()) { (_, f) -> "$at/${f.name}" in all }.keys
        }
        val extraOwn = heroDir == null
        val legacyBox = if (extraOwn) sub("grid") else emptyMap()
        val legacyShots = if (extraOwn) art.subArtFiles(media, "hero", artMaps, reuse, reads::list).mapValues { it.value.artRef() } else emptyMap()
        return FolderLookup(
            sub("boxart"), legacyBox + sub("box2d") + sub("boxart2d"), legacyShots + shotFiles.mapValues { it.value.artRef() }, names, sub("wheel"), sub("mix"), sub("square"),
            sub("landscape"), sub("portrait"), sub(ArtSlot.HERO.folder),
            heroes = hero,
        )
    }

    /**
     * An extra-folder game's art in its home mirror `<home>/Roms/.sources/<id>/<lookupDir>/.media`, read until its files
     * are moved to the home console folder ([com.nxredux.mobile.scraper.ExtraArtMove]). Null when any segment is missing;
     * names are not read here. Each segment is looked up once per scan ([ScanReads.home]): with no `.sources/<id>`, that
     * extra's folders cost no mirror lookups at all.
     */
    private suspend fun mirrorLookup(reads: ScanReads, sourceId: String, dir: String, heroes: HeroShots, reuse: Boolean = false): FolderLookup? =
        homeMediaLookup(reads, listOf("Roms", Sidecars.SOURCES, sourceId) + dir.split('/').filter { it.isNotEmpty() } + ".media", heroes, reuse)

    /** The typed art of the home tree's `.media` folder at [segments]; null when it is not there. */
    private suspend fun homeMediaLookup(reads: ScanReads, segments: List<String>, heroes: HeroShots, reuse: Boolean): FolderLookup? {
        val dir = reads.home?.dir(segments) ?: return null
        val (media, moved) = mediaEntries(reads, dir, segments, heroes)
        return mediaLookup(reads, media, emptyMap(), reuse && !moved, heroes, segments)
    }

    /**
     * The home console folders' `.media` lookups of one scan or [readArt], each read at most once: where an extra
     * folder's games' art is written ([ArtPaths.homeConsoleFolder]). A folder that fails to read is no art.
     */
    private inner class ConsoleMedia(private val reads: ScanReads, private val heroes: HeroShots, private val reuse: Boolean = false) {
        /** The folder [name] under `Roms/`, and its art ([lookup]; null when it has none). */
        inner class Folder(val name: String, val lookup: FolderLookup?)

        private val folders = HashMap<String, Folder>()

        suspend fun of(name: String?): Folder? = name?.let { n ->
            folders[n] ?: Folder(n, quietly { homeMediaLookup(reads, listOf("Roms", n, ".media"), heroes, reuse) }).also { folders[n] = it }
        }
    }

    /**
     * Every indexed game's art read again from its folder's typed `.media` (an extra folder's game: its home console
     * folder's and its mirror's too), as [scan] reads it, the rest of the index untouched: art deleted or added outside
     * the app since the scan. Only the `.media` folders of the folders holding games are listed (looked up by name, not
     * by listing the game folder), each once. A folder that won't list (an extra gone offline) keeps its games' art; a
     * hidden listing ([ListingUnavailable]) throws, and the caller keeps its index. Keyed as [artKey]. With [reuse], a
     * typed subfolder whose modified time is what the last scan or read saw is not listed again
     * ([ArtworkResolver.SubArtMaps]): each `.media` is still listed (its listing gives those times), but an unchanged
     * library costs one listing per folder, not one per typed subfolder. Runs on [compute].
     */
    suspend fun readArt(index: LibraryIndex, reuse: Boolean = false): Map<ArtKey, ArtRefs> = onCompute {
        val home = ContentRef(index.home)
        val reads = ScanReads(source, sidecars, home)
        val roots = mapOf(Recents.HOME to reads.home) + index.extras.associate { it.id to DirWalk(source, ContentRef(it.ref)) }
        val out = HashMap<ArtKey, ArtRefs>()
        val picked = pickedGames()
        val heroes = HeroShots()
        val consoles = ConsoleMedia(reads, heroes, reuse)
        val folders = index.systems.flatMap { s ->
            val console = if (s.unassigned) null else ArtPaths.homeConsoleFolder(s.tag, s.folderName)
            s.games.map { g -> Triple(g.source, g.lookupDir, if (g.source == Recents.HOME) null else console) to g }
        }.groupBy({ it.first }, { it.second })
        // Each folder's own art and its mirror's, read once however many consoles' games it holds.
        val read = HashMap<Pair<String, String>, Pair<FolderLookup, FolderLookup?>>()
        for ((at, games) in folders) {
            val (sourceId, dir, console) = at
            val look = try {
                val root = roots[sourceId] ?: continue
                val (own, mirror) = read[sourceId to dir] ?: run {
                    val media = root.dir(dir.split('/').filter { it.isNotEmpty() } + ".media")
                    val homeSegments = homeMedia(sourceId, dir)
                    val own = media?.let {
                        val (entries, moved) = mediaEntries(reads, it, homeSegments, heroes)
                        mediaLookup(reads, entries, emptyMap(), reuse && !moved, heroes, homeSegments)
                    } ?: NO_LOOKUP
                    (own to if (sourceId == Recents.HOME) null else mirrorLookup(reads, sourceId, dir, heroes, reuse)).also { read[sourceId to dir] = it }
                }
                if (sourceId == Recents.HOME) own else withMirror(own, homeArt(consoles.of(console)?.lookup, mirror))
            } catch (e: CancellationException) { throw e } catch (e: ListingUnavailable) { throw e } catch (e: Throwable) { continue }
            for (g in games) {
                val base = Names.stripExtension(g.file)
                val key = if (g.lookupDir != g.dir) g.dir.substringAfterLast('/') else base   // a disc folder's game: its folder's name
                out[artKey(g)] = look.artFor(key, base, picked = pickedSlots(picked, g.source, g.dir, g.file))
            }
        }
        out
    }

    companion object {
        const val UNASSIGNED = "Unassigned"

        /** The home's games folder. */
        const val ROMS = "Roms"

        /** [scanOutsideConsoles]'s source id (its sidecars are read under it; nothing is indexed under it). */
        const val OUTSIDE_SOURCE = "home-outside"

        /**
         * A home's folders [scanOutsideConsoles] does not walk from its root or its `Roms/` (lowercase): its own, the
         * handheld's other card folders (a home at a handheld card's root) and Android's on a card root. Dot folders are
         * never walked.
         */
        val HOME_SKIP = setOf(
            "roms", "bios", "saves", "collections",
            "cheats", "emus", "favorites", "music", "overlays", "recently played", "shaders", "tools", "videos",
            "android", "lost.dir", "dcim", "pictures", "movies", "alarms", "notifications", "podcasts", "ringtones",
            "audiobooks", "recordings",
        )

        /** How long a tree just mounted again gets before a second listing (its provider refreshes roots asynchronously). */
        const val REMOUNT_RETRY_MILLIS = 1_500L

        /** The core whose sets take their names from [ArcadeSets] and whose BIOS sets are not listed. */
        private const val ARCADE_CORE = "fbneo"
        /** The core whose zip/7z sets take their names from [NaomiSets] and whose BIOS archives are not listed. */
        private const val NAOMI_CORE = "flycast"
        private val NO_LOOKUP = FolderLookup(emptyMap(), emptyMap(), emptyMap(), emptyMap(), emptyMap(), emptyMap())
    }
}
