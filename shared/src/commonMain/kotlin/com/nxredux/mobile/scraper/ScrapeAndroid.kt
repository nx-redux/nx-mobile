package com.nxredux.mobile.scraper

import com.nxredux.mobile.library.ArtRefs
import com.nxredux.mobile.scraper.ScrapeEngine.Companion.ANDROID_SGDB_SLOTS
import com.nxredux.mobile.scraper.ScrapeEngine.Companion.ANDROID_SS_KINDS
import com.nxredux.mobile.scraper.ScrapeEngine.Companion.HAS_ART
import com.nxredux.mobile.scraper.ScrapeEngine.Companion.MIX_INPUTS
import com.nxredux.mobile.scraper.ScrapeEngine.Companion.MIX_INPUT_MAX
import com.nxredux.mobile.scraper.ScrapeEngine.Companion.NO_SCREENSHOT
import com.nxredux.mobile.scraper.ScrapeEngine.Companion.NO_SOURCE
import com.nxredux.mobile.scraper.ScrapeEngine.Companion.RIDE_ALONG
import com.nxredux.mobile.scraper.ScrapeEngine.Companion.doneReason
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * The boxes and wheel ([ANDROID_SS_KINDS]) an Android app [ref] with the pictures [art] lacks that a fetch would ask
 * for, by the ROM games' switches: the box always ([ArtSlot.BOX_3D] stands for it: a 3D box, else a 2D one), the 2D
 * box while 2D box art is on and the wheel while Wheel is on; each only with a source on for it (ScreenScraper; the
 * wheel SteamGridDB's logos too), not picked or deleted by the user ([picks]) and not remembered as one no source
 * had ([none], [GameInfoStore.sgdbNone]: the box once neither box was had).
 */
internal fun ScrapeEngine.androidWants(
    ref: LibraryGameRef, art: ArtRefs = ref.art, none: Set<ArtSlot> = emptySet(), picks: Set<ArtSlot> = emptySet(),
): Set<ArtSlot> {
    if (!ref.android || androidArt == null) return emptySet()
    val ex = extras()
    val ssOn = ss?.enabled == true
    val logos = sgdbSource?.let { it.enabled && ArtSlot.WHEEL in it.slots } == true
    // A 2D box the user deleted is a pick with no file: only a 3D one can be the box then.
    val noneHad = ArtSlot.BOX_3D in none && (ArtSlot.BOX_2D in none || ArtSlot.BOX_2D in picks)
    return buildSet {
        if (ssOn && ArtSlot.BOX_3D !in picks && art.boxart == null && art.box2d == null && !noneHad) add(ArtSlot.BOX_3D)
        if (ssOn && ex.box2d && ArtSlot.BOX_2D !in picks && art.box2d == null && ArtSlot.BOX_2D !in none) add(ArtSlot.BOX_2D)
        if ((ssOn || logos) && ex.wheel && ArtSlot.WHEEL !in picks && art.wheel == null && ArtSlot.WHEEL !in none) add(ArtSlot.WHEEL)
    }
}

/** [androidWants] for [ref] as its art store has it, with the user's picks and its info file's memory. */
internal suspend fun ScrapeEngine.androidLacks(ref: LibraryGameRef): Set<ArtSlot> {
    val store = androidArt ?: return emptySet()
    val art = guard {
        store.load()
        ArtRefs(
            boxart = store.art(ref.fileName, ArtSlot.BOX_3D)?.value, box2d = store.art(ref.fileName, ArtSlot.BOX_2D)?.value,
            wheel = store.art(ref.fileName, ArtSlot.WHEEL)?.value,
        )
    } ?: return emptySet()
    if (androidWants(ref, art).isEmpty()) return emptySet()
    return androidWants(ref, art, info?.sgdbNone(ref) ?: emptySet(), picked(ref.gamePath))
}

/**
 * The bytes the Android games console's picture of [appId] in [slot] takes when the app wrote it
 * ([AndroidArtStore.appWritten]); 0 for none, one the user put there by hand, or no store.
 */
suspend fun ScrapeEngine.androidArtSize(appId: String, slot: ArtSlot): Long = androidArt?.let { s ->
    guard { if (s.appWritten(appId, slot)) s.size(appId, slot) else 0L }
} ?: 0L

/** The Android games console is rebuilt from its stored pictures ([onAndroidArt]), after [optimizeAndroid]s. */
suspend fun ScrapeEngine.androidArtChanged() = withContext(NonCancellable) { onAndroidArt() }

/**
 * Deletes the Android games console's pictures the app wrote ([AndroidArtStore.appWritten]; and their hero marks):
 * every one ([slots] null), else [appIds]' pictures in [slots]' file slots; then rebuilds the console when any went.
 * Returns how many were deleted. One the user put there by hand is kept.
 */
suspend fun ScrapeEngine.deleteAndroidArt(slots: Set<ArtSlot>? = null, appIds: Collection<String> = emptyList()): Int {
    val store = androidArt ?: return 0
    guard { store.load() }
    val deleted = if (slots == null) guard { store.deleteAll() } ?: 0 else {
        val files = slots.mapTo(HashSet()) { it.fileSlot }.intersect(AndroidArtStore.STORED)
        appIds.sumOf { id -> files.sumOf { slot -> guard { store.deleteWritten(id, slot) } ?: 0 } }
    }
    if (deleted > 0) { disk.diskGeneration++; onAndroidArt() }
    return deleted
}

/**
 * An Android game's pick: [image] fitted to the hit kind's cap, stored in [slot] of [androidArt], its mix built
 * again while Mix is on ([makeAndroidMix], under the same lock), then the console rebuilt ([onAndroidArt]). An
 * empty [ArtRefs] (the console reads the store, not the index); null for a slot the store has none of, or when the
 * image cannot be read or stored.
 */
internal suspend fun ScrapeEngine.writeAndroidPick(ref: LibraryGameRef, slot: ArtSlot, image: ByteArray, option: ArtOption): ArtRefs? {
    val store = androidArt ?: return null
    if (slot !in AndroidArtStore.SLOTS) return null
    val fitted = fitFor(option.slot, image) ?: return null
    pickWrites.withLock {
        guard { store.write(ref.fileName, slot, fitted.bytes) } ?: return null
        if (slot in MIX_INPUTS && androidHave(ref)?.let { it.needMix && it.mixInput } == true) makeAndroidMix(ref, store)
    }
    withContext(NonCancellable) { onAndroidArt() }
    return ArtRefs()
}

/**
 * [ref]'s (an Android game's) pictures as [androidArt] has them: a box always (the boxes it lacks are
 * [androidLacks]'s, against what no source had), landscape art standing in for a missing screenshot as a ROM's does
 * ([ArtHave.of]), the mix needed when [mixMade] and the user has not deleted it (a pick of the mix slot); null
 * without a store or when it cannot be read.
 */
internal suspend fun ScrapeEngine.androidHave(ref: LibraryGameRef): ArtHave? = androidArt?.let { store ->
    val needMix = mixMade() && ArtSlot.MIX !in picked(ref.gamePath)
    guard {
        store.load()
        val art = ArtRefs(
            boxart = store.art(ref.fileName, ArtSlot.BOX_3D)?.value, box2d = store.art(ref.fileName, ArtSlot.BOX_2D)?.value, screenshot = store.art(ref.fileName, ArtSlot.SCREENSHOT)?.value,
            wheel = store.art(ref.fileName, ArtSlot.WHEEL)?.value, mix = store.art(ref.fileName, ArtSlot.MIX)?.value,
            heroShot = store.heroShot(ref.fileName), landscape = store.art(ref.fileName, ArtSlot.LANDSCAPE)?.value,
        )
        ArtHave.of(art, needMix).copy(box = true)
    }
}

/** An Android game with a stored screenshot whose mix is all it lacks: Mix is on, no mix stored, an input there. */
internal suspend fun ScrapeEngine.androidMixOnly(ref: LibraryGameRef): Boolean = androidHave(ref)?.let { it.screenshot && !it.complete } == true

/**
 * Builds [ref]'s (an Android game's) mix when one is needed and missing and it has an input ([androidHave]), under
 * the lock a pick's write takes ([makeAndroidMix] takes none), then rebuilds the console ([onAndroidArt]); true
 * when one was made.
 */
internal suspend fun ScrapeEngine.ensureAndroidMix(ref: LibraryGameRef): Boolean {
    val store = androidArt ?: return false
    val made = pickWrites.withLock {
        androidHave(ref)?.let { it.needMix && !it.mix && it.mixInput } == true && makeAndroidMix(ref, store)
    }
    if (made) withContext(NonCancellable) { onAndroidArt() }
    return made
}

/**
 * Makes and stores [ref]'s (an Android game's) mix ([MixCompositor]) from its stored screenshot (never a hero:
 * [AndroidArtStore.heroShot]), box (3D, else 2D) and wheel ([AndroidArtStore.read]), a missing one left out and one that cannot
 * be decoded (out of memory included) left out with a [warn]. As [makeMix], none without a screenshot or a box.
 * Only while Mix is on ([mixMade]). False, with a [warn] (no paths), when it could not be made or stored. The caller
 * holds [pickWrites] and rebuilds the console after ([onAndroidArt]).
 */
private suspend fun ScrapeEngine.makeAndroidMix(ref: LibraryGameRef, store: AndroidArtStore): Boolean {
    val codec = pixels?.takeIf { extras().mix } ?: return false
    var warned = false
    suspend fun image(slot: ArtSlot): ArgbImage? {
        val bytes = lenient { store.read(ref.fileName, slot) }?.takeIf { it.isNotEmpty() && it.size < MIX_INPUT_MAX } ?: return null
        return lenient { codec.decode(bytes) }
            ?: run { warn("mix: could not decode the ${slot.folder} of an Android game"); warned = true; null }
    }
    val shot = if (guard { store.heroShot(ref.fileName) } != false) null else image(ArtSlot.SCREENSHOT)
    val box = image(ArtSlot.BOX_3D) ?: image(ArtSlot.BOX_2D)
    if (shot == null && box == null) { if (!warned) warn("mix: no screenshot or box for an Android game"); return false }
    val wheel = image(ArtSlot.WHEEL)
    val mix = lenient { MixCompositor.create(shot, box, wheel)?.let { encodeMix(codec, it) } }
    if (mix == null) { warn("mix: could not make it for an Android game"); return false }
    return (guard { store.write(ref.fileName, ArtSlot.MIX, mix.bytes) } != null)
        .also { if (!it) warn("mix: could not save it for an Android game") }
}

/**
 * An Android game: ScreenScraper's lookup ([ScreenScraperSource.androidScreenshot]), then SteamGridDB by the app's
 * label, writing what the app lacks of every kind switched on, as a ROM game's fetch does and from the same sources
 * in the same order: from ScreenScraper's one answer its `ss` screenshot, its box (3D, else 2D), its 2D box and its
 * wheel ([androidWants]); from SteamGridDB the square, landscape, portrait and hero art ([RIDE_ALONG]) and the wheel
 * still missing (its logos). Each kind only while its switch is on, not picked or deleted by the user, and, without
 * [replace], not stored and not remembered as one no source had ([GameInfoStore.sgdbNone]: SteamGridDB's kinds as
 * for a ROM, and the boxes and wheel once ScreenScraper, and for the wheel SteamGridDB too, answered without one). An
 * app lacking only SteamGridDB's kinds asks SteamGridDB alone. The same lookup's screenshots, boxes and wheels are its
 * options ([onOptions]); [wide] also records SteamGridDB's logos and every switched-on kind as options. While Mix is
 * on, the app's mix is built once its kinds are written: again when this run wrote one of its inputs, else when none
 * is stored. A stored hero screenshot is left as it is. A failed store write is this game's error (never the home
 * tree's pause). Null when the source it waits on stopped ([stop]).
 */
internal suspend fun ScrapeEngine.scrapeAndroid(
    ref: LibraryGameRef, stopped: Set<String>, replace: Boolean, wide: Boolean, listed: Map<String, Set<ArtSlot>>,
    downloading: suspend () -> Unit, stop: (ArtSource, SourceStop) -> Unit,
    found: suspend (gamePath: String, options: List<ArtOption>) -> Unit, flush: suspend () -> Unit,
): Pair<ItemStatus, String?>? {
    val store = androidArt ?: return ItemStatus.SKIPPED to NO_SOURCE
    val ss = ss?.takeIf { it.enabled }
    val sg = sgdbSource?.takeIf { it.enabled }
    if (ss == null && sg == null) return ItemStatus.SKIPPED to NO_SOURCE
    val ex = extras()
    val picks = picked(ref.gamePath)
    val none = if (replace || wide) emptySet() else info?.sgdbNone(ref).orEmpty()
    fun stored(k: ArtSlot) = guard { store.art(ref.fileName, k) } != null
    val wantRide = if (sg == null) HashSet() else RIDE_ALONG.filterTo(HashSet()) { k ->
        ex.fetches(k) && k in sg.slots && k !in picks && (replace || !stored(k)) && k !in none
    }
    // Under Replace every kind switched on, as for a ROM game (a picked one excepted).
    val lacks = if (replace) androidWants(ref, ArtRefs(), picks = picks) else androidLacksFrom(ref, none, picks, ::stored)
    // The 2D box picked: the 3D box beside it under Replace, as for a ROM game.
    var want3d = replace && ss != null && ArtSlot.BOX_2D in picks && ArtSlot.BOX_3D !in picks
    var needBox = ArtSlot.BOX_3D in lacks && !want3d
    var want2d = ArtSlot.BOX_2D in lacks
    var wantWheel = ArtSlot.WHEEL in lacks
    val needShot = ArtSlot.SCREENSHOT !in picks && (replace || androidHave(ref)?.screenshot != true)
    val askSs = ss != null && (if (wide) unlisted(ss, ss.slots, listed).isNotEmpty() else needShot || needBox || want2d || want3d || wantWheel)
    if (!wide && !askSs && wantRide.isEmpty() && !(wantWheel && sg != null)) {
        ensureAndroidMix(ref)
        // Its screenshot is lacked, but only ScreenScraper has those.
        return ItemStatus.SKIPPED to (if (needShot && ss == null) NO_SOURCE else HAS_ART)
    }
    val options = ArrayList<ArtOption>()
    /** Per source, the kinds it answered for in this run: their lists are whole ([onOptions]). */
    val complete = HashMap<String, Set<ArtSlot>>()
    var paused: JobPause? = null
    /** ScreenScraper's screenshot result, when it was asked. */
    var result: Pair<ItemStatus, String?>? = null
    /** Records [hits] and reports the options so far ([found]) when they added any. */
    suspend fun record(hits: List<ArtHit>) { if (recordOptions(hits, options)) found(ref.gamePath, options.toList()) }
    val ids = LinkedHashMap<String, String>()
    /** The kinds a source answered for (SteamGridDB's, and [ANDROID_SS_KINDS] once no source left to ask), and those had. */
    val answered = HashSet<ArtSlot>()
    val had = HashSet<ArtSlot>()
    /** ScreenScraper answered without a wheel while one was wanted: SteamGridDB's logos decide whether none is had. */
    var ssNoWheel = false
    var ssStopped = false
    var sgStopped = false
    var offered = false
    var storeFailed = false
    /** Kinds written by this run (the screenshot's own write excepted). */
    val wrote = HashSet<ArtSlot>()
    var shotWrote = false
    /** The sources that wrote a kind, in order (the Done reason). */
    val writers = LinkedHashSet<String>()
    /** Writes [kind] from the first of [hits] that downloads and fits; true when written. */
    suspend fun write(kind: ArtSlot, hits: List<ArtHit>, src: ArtSource): Boolean {
        if (storeFailed || hits.isEmpty()) return false
        if (!offered) { offered = true; downloading(); flush() }
        return when (writeAndroidKind(store, ref, kind, hits)) {
            true -> { wrote += kind; writers += src.shortLabel; true }
            null -> { storeFailed = true; false }
            false -> false
        }
    }
    try {
        if (askSs) {
            if (ss.id in stopped) {
                // The screenshot waits for it; the other kinds still come from SteamGridDB.
                if (needShot) return null
                ssStopped = true
            } else {
                flush()
                val hit = try { ss.androidScreenshot(ref.name, withMatch(ref).match) } catch (e: SourceStop) { stop(ss, e); return null }
                val hits = when (hit) {
                    is AndroidHit.Screenshot -> { hit.gameId?.let { ids[SourceId.SS] = it }; ss.androidHits(hit.medias, hit.gameId) }
                    is AndroidHit.NoScreenshot -> { hit.gameId?.let { ids[SourceId.SS] = it }; ss.androidHits(hit.medias, hit.gameId) }
                    AndroidHit.None, AndroidHit.Unread -> emptyList()
                }
                record(hits)
                fun of(k: ArtSlot) = hits.filter { it.slot == k }
                // Its one answer has every media of the app: a box kind it lacks is one it has none of. An answer
                // that could not be read proves nothing: asked again next time.
                if (hit != AndroidHit.Unread) {
                    complete[ss.id] = ss.slots
                    answered += ArtSlot.BOX_3D; answered += ArtSlot.BOX_2D
                    ssNoWheel = wantWheel && of(ArtSlot.WHEEL).isEmpty()
                }
                for (k in ANDROID_SS_KINDS) if (of(k).isNotEmpty()) had += k
                // As a ROM's box chain: the 3D box, else the 2D one (when the 2D box is not its own download).
                // Under Replace a 2D box written as its box takes the place of the older 3D one, which is drawn first.
                if (needBox && write(ArtSlot.BOX_3D, of(ArtSlot.BOX_3D), ss)) needBox = false
                if (needBox && !want2d && ArtSlot.BOX_2D !in picks && write(ArtSlot.BOX_2D, of(ArtSlot.BOX_2D), ss)) { needBox = false; if (replace) removeStaleAndroid3d(store, ref) }
                if (want3d && write(ArtSlot.BOX_3D, of(ArtSlot.BOX_3D), ss)) want3d = false
                if (want2d && write(ArtSlot.BOX_2D, of(ArtSlot.BOX_2D), ss)) {
                    want2d = false
                    if (needBox) { needBox = false; if (replace) removeStaleAndroid3d(store, ref) }
                }
                if (wantWheel && write(ArtSlot.WHEEL, of(ArtSlot.WHEEL), ss)) wantWheel = false
                result = when {
                    storeFailed -> ItemStatus.ERROR to "Couldn't save the art"
                    hit == AndroidHit.None || hit == AndroidHit.Unread -> ItemStatus.NOT_FOUND to null
                    // Its screenshot had: the kinds written decide, below.
                    !needShot -> null
                    hit is AndroidHit.Screenshot -> writeAndroidShot(store, ref, hit.url, { downloading(); flush() }, ss).also {
                        if (it.first == ItemStatus.DONE && it.second != null) { shotWrote = true; writers += ss.shortLabel }
                    }
                    else -> ItemStatus.NOT_FOUND to "No artwork"
                }
            }
        }
        // The wide pass asks once for every kind offered as an option (its logos too); the kinds lacked are written
        // from that answer.
        val logos = wantWheel && sg != null && ArtSlot.WHEEL in sg.slots
        val sgSlots = when {
            sg == null -> emptySet()
            wide -> unlisted(sg, ANDROID_SGDB_SLOTS.filterTo(HashSet()) { ex.fetches(it) && it in sg.slots }, listed)
            logos -> wantRide + ArtSlot.WHEEL
            else -> wantRide
        }
        if (sg != null && sgSlots.isNotEmpty() && !storeFailed) {
            if (sg.id in stopped) sgStopped = true else try {
                flush()
                val a = sg.findAnswered(withMatch(ref), sgSlots)
                complete[sg.id] = a.answered intersect sgSlots
                a.answered.filterTo(answered) { it in RIDE_ALONG }
                a.hits.mapNotNullTo(had) { h -> h.slot.takeIf { it in RIDE_ALONG || it == ArtSlot.WHEEL } }
                noteIds(a.hits, ids)
                record(a.hits)
                for (k in RIDE_ALONG) if (k in wantRide) write(k, a.hits.filter { it.slot == k }, sg)
                val wheels = a.hits.filter { it.slot == ArtSlot.WHEEL }
                if (wantWheel && write(ArtSlot.WHEEL, wheels, sg)) wantWheel = false
                // No wheel from ScreenScraper (or no ScreenScraper) and none from SteamGridDB: none to ask for again.
                if ((ssNoWheel || ss == null) && ArtSlot.WHEEL in a.answered && wheels.isEmpty()) answered += ArtSlot.WHEEL
            } catch (e: SourceStop) { stop(sg, e); sgStopped = true }
        } else if (ssNoWheel && (sg == null || ArtSlot.WHEEL !in sg.slots)) answered += ArtSlot.WHEEL
    } catch (p: JobPause) { paused = p }
    saveIds(ref, ids)
    if (ArtSlot.WHEEL in had) answered += ArtSlot.WHEEL
    if (!wide) rememberSgdbAnswer(ref, answered, had)
    // Its mix from what it has now: built again when this run wrote one of its inputs, else only when none is stored.
    val inputs = shotWrote || wrote.any { it in MIX_INPUTS }
    val mixed = pickWrites.withLock {
        androidHave(ref)?.let { it.needMix && it.mixInput && (inputs || !it.mix) } == true && makeAndroidMix(ref, store)
    }
    if (shotWrote || wrote.isNotEmpty() || mixed) withContext(NonCancellable) { onAndroidArt() }
    val lists = complete.filterValues { it.isNotEmpty() }
    if (options.isNotEmpty() || lists.isNotEmpty()) withContext(NonCancellable) { onOptions(ref.gamePath, options, lists) }
    paused?.let { throw it }
    if (storeFailed) return ItemStatus.ERROR to "Couldn't save the art"
    val r = result
    if (r?.first == ItemStatus.ERROR) return r
    val reason = writers.joinToString(", ").ifEmpty { null }
    if (r?.first == ItemStatus.DONE) return ItemStatus.DONE to reason
    // Its screenshot had: Done when a source wrote a kind it lacked.
    if (!needShot) return when {
        writers.isNotEmpty() -> ItemStatus.DONE to reason
        r != null -> r
        ssStopped || sgStopped -> null
        else -> ItemStatus.NOT_FOUND to (if (offered) "No artwork" else null)
    }
    // No real screenshot came: landscape art stands in for it, as for a ROM game.
    val landscape = stored(ArtSlot.LANDSCAPE)
    val shot = stored(ArtSlot.SCREENSHOT)
    return when {
        landscape && !shot -> ItemStatus.DONE to doneReason(writers, standInOnly = true)
        writers.isNotEmpty() -> ItemStatus.PARTIAL to NO_SCREENSHOT
        r != null -> r
        sgStopped -> null
        else -> ItemStatus.NOT_FOUND to (if (offered) "No artwork" else null)
    }
}

/**
 * Removes [ref]'s (an Android game's) 3D box the app wrote, unless the user picked it (read under the lock a pick's
 * write takes); one put there by hand stays, as a ROM's does.
 */
private suspend fun ScrapeEngine.removeStaleAndroid3d(store: AndroidArtStore, ref: LibraryGameRef) = pickWrites.withLock {
    if (ArtSlot.BOX_3D !in picked(ref.gamePath)) guard { store.deleteWritten(ref.fileName, ArtSlot.BOX_3D) }
}

/** [androidWants] for [ref] with the pictures [stored] says its art store has. */
private fun ScrapeEngine.androidLacksFrom(ref: LibraryGameRef, none: Set<ArtSlot>, picks: Set<ArtSlot>, stored: (ArtSlot) -> Boolean): Set<ArtSlot> {
    fun ref(k: ArtSlot) = if (stored(k)) "" else null
    return androidWants(ref, ArtRefs(boxart = ref(ArtSlot.BOX_3D), box2d = ref(ArtSlot.BOX_2D), wheel = ref(ArtSlot.WHEEL)), none, picks)
}

/**
 * Writes [ref]'s (an Android game's) [kind] from the first of [hits] that downloads and fits, unless the user picked
 * or deleted the kind meanwhile (read under the lock a pick's write takes). True when one was written, false when
 * none could be had, null when the store could not write it.
 */
private suspend fun ScrapeEngine.writeAndroidKind(store: AndroidArtStore, ref: LibraryGameRef, kind: ArtSlot, hits: List<ArtHit>): Boolean? {
    for (hit in hits) {
        val image = hit.bytes?.takeIf { it.isNotEmpty() } ?: download(hit.url) ?: continue
        val fitted = fitFor(kind, image) ?: continue
        return pickWrites.withLock {
            if (kind in picked(ref.gamePath)) false
            else guard { store.write(ref.fileName, kind, fitted.bytes) }?.let { true }
        }
    }
    return false
}

/**
 * Downloads [url], fits it to the screenshot cap and stores it as [ref]'s screenshot (not a hero); the caller builds
 * its mix and refreshes the console. Done with [ss]'s label when written, Done with none when the user picked a
 * screenshot meanwhile.
 */
private suspend fun ScrapeEngine.writeAndroidShot(
    store: AndroidArtStore, ref: LibraryGameRef, url: String, downloading: suspend () -> Unit, ss: ScreenScraperSource,
): Pair<ItemStatus, String?> {
    downloading()
    val image = download(url) ?: return ItemStatus.ERROR to "Couldn't download the art"
    val fitted = guard { fitter.fit(image, ArtCaps.of(ArtSlot.SCREENSHOT)) } ?: return ItemStatus.ERROR to "Couldn't make the art"
    // A pick made while this game was fetched wins its slot (read under the lock its write takes).
    val wrote = pickWrites.withLock {
        if (ArtSlot.SCREENSHOT in picked(ref.gamePath)) return@withLock false
        guard { store.write(ref.fileName, ArtSlot.SCREENSHOT, fitted.bytes) } ?: return ItemStatus.ERROR to "Couldn't save the art"
        true
    }
    return ItemStatus.DONE to (if (wrote) doneReason(listOf(ss.shortLabel), standInOnly = false) else null)
}
