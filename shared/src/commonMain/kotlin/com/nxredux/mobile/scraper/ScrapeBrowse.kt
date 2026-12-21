package com.nxredux.mobile.scraper

import com.nxredux.mobile.library.ArtRefs
import com.nxredux.mobile.library.of
import com.nxredux.mobile.scraper.ScrapeEngine.BrowseScrapeResult
import com.nxredux.mobile.scraper.ScrapeEngine.Companion.RIDE_ALONG
import com.nxredux.mobile.scraper.ScrapeEngine.Companion.indexArt
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** True when [this] already holds a file that counts for [slot] during browse fetching. */
internal fun ArtRefs.hasBrowseSlot(slot: ArtSlot): Boolean = when (slot) {
    ArtSlot.SCREENSHOT -> screenshot != null && !heroShot
    ArtSlot.HERO -> hero != null || (screenshot != null && heroShot)
    else -> of(slot) != null
}

/** True when [chain] still has a fetchable slot missing from [art] before any already-present slot in [chain]. */
internal fun ScrapeEngine.chainNeedsFetch(
    art: ArtRefs, chain: ArtChain, known: List<ArtSource>, picks: Set<ArtSlot> = emptySet(), sgdbNone: Set<ArtSlot> = emptySet(),
): Boolean {
    if (chain.satisfiedBy.any { art.hasBrowseSlot(it) }) return false
    for (slot in chain.slots) {
        if (art.hasBrowseSlot(slot)) return false
        if (slot.fileSlot in picks) continue
        if (slot in RIDE_ALONG && slot in sgdbNone) continue
        if (known.any { slot in it.slots }) return true
    }
    return false
}

/** True when any chain in [chains] still needs fetching for [ref]. */
internal fun ScrapeEngine.wantsBrowseArt(
    ref: LibraryGameRef, chains: List<ArtChain>, picks: Set<ArtSlot> = emptySet(), sgdbNone: Set<ArtSlot> = emptySet(),
): Boolean {
    if (ref.android || chains.isEmpty()) return false
    val known = sourcesFor(ref)
    if (known.isEmpty()) return false
    return chains.any { chainNeedsFetch(ref.art, it, known, picks, sgdbNone) }
}

/**
 * Layout-scoped single-game browse fetch: walks each [ArtChain] in [chains] in priority order, trying only the
 * highest-priority missing slot first and falling back down the chain only when unavailable. Stops a chain as soon
 * as one slot is already present or written, never downloading unrelated kinds. ScreenScraper's `oneAnswer` reply
 * is cached within this call (0 extra API calls on fallback) and its game info is saved alongside the art.
 */
internal suspend fun ScrapeEngine.scrapeBrowse(ref: LibraryGameRef, chains: List<ArtChain>): BrowseScrapeResult {
    if (ref.android || chains.isEmpty()) return BrowseScrapeResult(ran = false)
    val known = sourcesFor(ref)
    if (known.isEmpty()) return BrowseScrapeResult(ran = false)
    val target = ArtPaths.targetOrNull(ref) ?: return BrowseScrapeResult(ran = false)
    val ls = disk.Listings()
    val before = disk.artOnDisk(ref, target, ls)
    val initialArt = indexArt(ref, before, before)
    val picksAtStart = picked(ref.gamePath)
    var picks = picksAtStart
    val wantsAnyRide = chains.any { c -> c.slots.any { it in RIDE_ALONG } }
    val sgdbNone = if (wantsAnyRide) info?.sgdbNone(ref).orEmpty() else emptySet()
    if (chains.none { chainNeedsFetch(initialArt, it, known, picks, sgdbNone) }) {
        return BrowseScrapeResult(ran = false)
    }

    val stopped = HashSet<String>()
    var ssStop: String? = null
    var offline = false
    var storageFailed = false
    var attempted = false
    var askedAny = false
    val wrote = HashSet<ArtSlot>()
    val ids = LinkedHashMap<String, String>()
    val sgAnswered = HashSet<ArtSlot>()
    val sgHad = HashSet<ArtSlot>()
    val complete = HashMap<String, MutableSet<ArtSlot>>()
    val options = ArrayList<ArtOption>()
    var artInfo: InfoResult? = null
    var matched: LibraryGameRef? = null
    var ssHits: List<ArtHit>? = null
    val otherHits = HashMap<Pair<String, ArtSlot>, List<ArtHit>>()

    fun hasNow(slot: ArtSlot): Boolean = slot.fileSlot in wrote || initialArt.hasBrowseSlot(slot)

    suspend fun askSlot(src: ArtSource, slot: ArtSlot): List<ArtHit> {
        if (src is ScreenScraperSource) {
            val cached = ssHits
            if (cached != null) return cached.filter { it.slot.fileSlot == slot.fileSlot }
            askedAny = true
            val r = matched ?: withMatch(ref).also { matched = it }
            val allSlots = src.slots
            val (hits, infoResult) = src.findWithInfo(r, allSlots)
            infoResult?.let { if (artInfo !is InfoResult.Found) artInfo = it }
            if (infoResult != null && infoResult !is InfoResult.Failed) {
                complete.getOrPut(src.id) { HashSet() } += allSlots
            }
            noteIds(hits, ids)
            recordOptions(hits, options)
            ssHits = hits
            return hits.filter { it.slot.fileSlot == slot.fileSlot }
        }
        val key = src.id to slot
        otherHits[key]?.let { return it }
        askedAny = true
        val r = matched ?: withMatch(ref).also { matched = it }
        val a = src.findAnswered(r, setOf(slot))
        if (src.id == SourceId.SGDB) {
            a.answered.filterTo(sgAnswered) { it in RIDE_ALONG }
            a.hits.mapNotNullTo(sgHad) { h -> h.slot.takeIf { it in RIDE_ALONG } }
        }
        complete.getOrPut(src.id) { HashSet() } += a.answered intersect setOf(slot)
        noteIds(a.hits, ids)
        recordOptions(a.hits, options)
        val matching = a.hits.filter { it.slot.fileSlot == slot.fileSlot }
        otherHits[key] = matching
        return matching
    }

    suspend fun writeFirst(hits: List<ArtHit>): Boolean {
        for (hit in hits) {
            val nowPicks = picked(ref.gamePath)
            picks = nowPicks
            if (hit.slot.fileSlot in nowPicks) return false
            val image = hit.bytes?.takeIf { it.isNotEmpty() } ?: download(hit.url) ?: continue
            val fitted = fitFor(hit.slot, image) ?: continue
            attempted = true
            val written = pickWrites.withLock {
                if (hit.slot.fileSlot in picked(ref.gamePath)) return false
                disk.writeSlot(target, hit.slot, fitted, hit.origin, replace = false, ls)
            }
            if (written) {
                wrote += hit.slot.fileSlot
                return true
            }
            storageFailed = true
            return false
        }
        return false
    }

    try {
        for (chain in chains) {
            if (storageFailed) break
            if (chain.satisfiedBy.any(::hasNow)) continue
            for (slot in chain.slots) {
                if (storageFailed) break
                if (hasNow(slot)) break
                picks = picked(ref.gamePath)
                if (slot.fileSlot in picks) continue
                if (slot in RIDE_ALONG && slot in sgdbNone) continue
                var filled = false
                for (src in known) {
                    if (storageFailed || slot !in src.slots || src.id in stopped) continue
                    val hits = try {
                        askSlot(src, slot)
                    } catch (e: SourceStop) {
                        stopped += src.id
                        if (src is ScreenScraperSource) ssStop = e.note
                        continue
                    }
                    if (hits.isNotEmpty() && writeFirst(hits)) {
                        filled = true
                        break
                    }
                }
                if (filled) break
            }
        }
    } catch (_: JobPause) {
        offline = true
    }

    saveIds(ref, ids)
    rememberSgdbAnswer(ref, sgAnswered, sgHad)
    artInfo?.let { keepInfo(ref, it) }
    val lists = complete.filterValues { it.isNotEmpty() }
    if (options.isNotEmpty() || lists.isNotEmpty()) withContext(NonCancellable) { onOptions(ref.gamePath, options, lists) }
    if (attempted) withContext(NonCancellable) {
        pickWrites.withLock {
            val now = picked(ref.gamePath)
            val art = indexArt(ref, before, disk.artOnDisk(ref, target, if (now != picksAtStart) disk.Listings() else ls), picked = now - picksAtStart)
            onArt(ref.gamePath, art)
        }
        onSharedArt(ref, before)
    }
    return BrowseScrapeResult(ran = attempted || askedAny, ssStop = ssStop, quota = ss?.lastQuota, offline = offline)
}
