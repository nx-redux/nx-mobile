package com.nxredux.mobile.ui

import com.nxredux.mobile.scraper.ArtSlot
import com.nxredux.mobile.scraper.FetchResult
import com.nxredux.mobile.scraper.ItemStatus
import com.nxredux.mobile.scraper.KeyResult
import com.nxredux.mobile.scraper.JobPhase
import com.nxredux.mobile.scraper.ResetResult
import com.nxredux.mobile.scraper.ScrapeEngine
import com.nxredux.mobile.scraper.ScrapeItem
import com.nxredux.mobile.scraper.inFlightOrWaiting
import com.nxredux.mobile.scraper.ScrapeState
import com.nxredux.mobile.scraper.ScreenScraperSource
import com.nxredux.mobile.scraper.SignInResult
import com.nxredux.mobile.scraper.SsQuota

/** The Artwork page's rows. */
enum class ArtworkAction { TIP_ADD_KEY, TIP_NOT_NOW, RESUME, FETCH_MISSING, FETCH_BY_CONSOLE, PROGRESS, SETTINGS }

/** Where a free SteamGridDB API key is made. */
const val SGDB_KEY_URL = "https://www.steamgriddb.com/profile/preferences/api"

/** The Artwork page's tip while SteamGridDB is offered, no key is set and the tip was not dismissed. */
internal const val SGDB_TIP_TEXT = "Better art for Grid and Carousel: add a free SteamGridDB key."

data class ArtworkRow(val action: ArtworkAction, val label: String)

/** A main-menu console group on Fetch by console / Reset artwork: its name, its tags and how many of its games lack art. */
data class ArtworkConsole(val name: String, val tags: Set<String>, val missing: Int = 0)

/** Whose API key the Settings key prompt edits. */

/**
 * Artwork → Settings' rows: Replace existing art, the optional art (2D box, wheel, mix), the art sources' accounts, Reset
 * artwork; [SECTION] a group's label and [GAP] the space before one, never selected.
 */
enum class ArtworkSettingKind {
    SECTION, GAP, REPLACE, BOX2D, WHEEL, MIX, FETCH_INFO, SS_LOGIN, SS_LOGOUT, SGDB_KEY, SGDB_GET, SGDB_REMOVE, CLEAR_CACHE, RESET;

    /** The On/Off rows that step on A / LEFT / RIGHT (when enabled). */
    val toggle: Boolean get() = this == REPLACE || this == BOX2D || this == WHEEL || this == MIX || this == FETCH_INFO
}

/** [bytes] as "512 B", "2.0 KB" or "12.3 MB" (one decimal from a kilobyte up), for the cache size. */
internal fun formatBytes(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1_048_576 -> { val t = (bytes * 10 + 512) / 1024; "${t / 10}.${t % 10} KB" }
    else -> { val t = (bytes * 10 + 524_288) / 1_048_576; "${t / 10}.${t % 10} MB" }
}

/** [enabled] false: dimmed and A / LEFT / RIGHT do nothing. */
data class ArtworkSettingRow(val kind: ArtworkSettingKind, val label: String, val secondary: String? = null, val enabled: Boolean = true) {
    val selectable: Boolean get() = kind != ArtworkSettingKind.SECTION && kind != ArtworkSettingKind.GAP
}

/** What Reset artwork deletes: every logged file ([tags] null) or a console's. */
data class ResetScope(val label: String, val tags: Set<String>?)

/** Reset artwork's kinds in row order. Square is offered only while it can be on file ([Screen.ArtworkReset.offered]). */
internal val RESET_KINDS = listOf(ArtSlot.SCREENSHOT, ArtSlot.BOX_3D, ArtSlot.BOX_2D, ArtSlot.WHEEL, ArtSlot.MIX, ArtSlot.SQUARE)

internal const val RESET_DELETE_ROW = "Delete fetched art ›"

/** The confirm's buttons when a chosen kind is still on in Art to fetch. */
internal val RESET_TURN_OFF_CHOICES = listOf("Delete", "Delete and turn off")

internal fun resetKindLabel(k: ArtSlot): String = when (k) {
    ArtSlot.SCREENSHOT, ArtSlot.HERO -> "Screenshot"
    ArtSlot.BOX_3D -> "3D box"
    ArtSlot.BOX_2D, ArtSlot.GRID -> "2D box"
    ArtSlot.WHEEL -> "Wheel"
    ArtSlot.MIX -> "Mix"
    ArtSlot.SQUARE -> "Square"
}

private fun resetKindNoun(k: ArtSlot): String = when (k) {
    ArtSlot.SCREENSHOT, ArtSlot.HERO -> "screenshots"
    ArtSlot.BOX_3D -> "3D boxes"
    ArtSlot.BOX_2D, ArtSlot.GRID -> "2D boxes"
    ArtSlot.WHEEL -> "wheels"
    ArtSlot.MIX -> "mixes"
    ArtSlot.SQUARE -> "square art"
}

/** "a", "a and b", "a, b and c". */
private fun joinAnd(items: List<String>): String =
    if (items.size < 2) items.joinToString() else items.dropLast(1).joinToString(", ") + " and " + items.last()

/** Reset artwork's rows: the console scope, All kinds, one row per offered kind, then the delete. */
internal sealed interface ResetRow {
    val label: String
    data object Consoles : ResetRow { override val label = "Consoles" }
    data object AllKinds : ResetRow { override val label = "All kinds" }
    data class Kind(val slot: ArtSlot) : ResetRow { override val label get() = resetKindLabel(slot) }
    data object Delete : ResetRow { override val label = RESET_DELETE_ROW }
}

internal fun resetRows(s: Screen.ArtworkReset): List<ResetRow> =
    listOf(ResetRow.Consoles, ResetRow.AllKinds) + s.offered.map(ResetRow::Kind) + ResetRow.Delete

/**
 * Reset's confirm: what goes ([kinds] empty: all art) and where ("every console" for All), and the chosen kinds
 * [stillOn] in Art to fetch, which the next fetch would bring back.
 */
internal fun resetConfirmText(scope: ResetScope, kinds: Set<ArtSlot>, stillOn: List<ArtSlot>): String {
    val what = if (kinds.isEmpty()) "art" else joinAnd(RESET_KINDS.filter { it in kinds }.map(::resetKindNoun))
    val where = if (scope.tags == null) "every console" else scope.label
    val text = "Delete fetched $what for $where? Art you added yourself is kept."
    if (stillOn.isEmpty()) return text
    val names = stillOn.mapIndexed { i, k -> resetKindLabel(k).let { if (i == 0) it else it.replaceFirstChar(Char::lowercaseChar) } }
    val verb = if (stillOn.size == 1) "is" else "are"
    return "$text ${joinAnd(names)} $verb still on in Art to fetch, so the next fetch brings them back."
}

/** The Artwork page's status lines: the job and stopped sources' notes (none while idle), or why the build can't fetch. */
internal fun artworkDetails(available: Boolean, state: ScrapeState, tip: Boolean = false): List<String> = buildList {
    if (!available) { add("Artwork fetching isn't available in this build."); return@buildList }
    if (tip) add(SGDB_TIP_TEXT)
    // No per-source account lines (sign-in, quota, keys): the Account page has them, and here they cost rows on a narrow screen.
    when (state.phase) {
        JobPhase.RUNNING -> add("Fetching ${state.done} / ${state.total} …")
        JobPhase.PAUSED -> add("Paused at ${state.done} / ${state.total}")
        else -> Unit
    }
    state.notes.values.forEach(::add)   // each stopped source's note
}

internal fun quotaText(q: SsQuota): String = "${groupThousands(q.today)} / ${groupThousands(q.max)}"


/** The Artwork page's rows: [available] false leaves Settings only; Progress once there is a job, or with [progress] (beside a starting one). */
internal fun artworkRows(available: Boolean, state: ScrapeState, replace: Boolean, progress: Boolean = false, tip: Boolean = false): List<ArtworkRow> = buildList {
    if (!available) { add(ArtworkRow(ArtworkAction.SETTINGS, "Settings")); return@buildList }
    if (state.phase == JobPhase.PAUSED && state.items.any { it.status == ItemStatus.WAITING }) {
        add(ArtworkRow(ArtworkAction.RESUME, "Resume art fetch (${state.done}/${state.total})"))
    }
    add(ArtworkRow(ArtworkAction.FETCH_MISSING, if (replace) "Fetch all art" else "Fetch missing art"))
    add(ArtworkRow(ArtworkAction.FETCH_BY_CONSOLE, "Fetch by console"))
    if (state.phase != JobPhase.IDLE || progress) add(ArtworkRow(ArtworkAction.PROGRESS, "Progress"))
    add(ArtworkRow(ArtworkAction.SETTINGS, "Settings"))
    // Last, so the fetch rows keep their place whether or not the tip shows.
    if (tip) {
        add(ArtworkRow(ArtworkAction.TIP_ADD_KEY, "Add key"))
        add(ArtworkRow(ArtworkAction.TIP_NOT_NOW, "Not now"))
    }
}

/** Seconds per game for the time-left estimate (the 1.2 s pacing plus the downloads). */
private const val SECONDS_PER_GAME = 1.5

/** Progress's header: "d / t · ~M min left", or the phase when the job is not running; [starting]: its job is not there yet. */
internal fun progressHeader(state: ScrapeState, starting: Boolean = false): String {
    if (starting) return "Starting art fetch…"
    val count = "${state.done} / ${state.total}"
    return when (state.phase) {
        JobPhase.RUNNING -> {
            val left = state.total - state.done
            val minutes = ((left * SECONDS_PER_GAME + 59) / 60).toInt().coerceAtLeast(1)
            "$count · ~$minutes min left"
        }
        JobPhase.PAUSED -> "$count · paused" + (state.pauseReason?.let { ": $it" } ?: "")
        JobPhase.DONE -> "$count · done"
        JobPhase.CANCELLED -> "$count · cancelled"
        JobPhase.IDLE -> "No art fetch"
    }
}

/**
 * The progress page's rows: while the job runs or is paused, every game not yet done (a done game leaves the list, the
 * summary counts it); once it has ended only those to look at (not found, errors).
 */
internal fun artworkProgressRows(state: ScrapeState): List<ScrapeItem> =
    if (state.phase == JobPhase.DONE || state.phase == JobPhase.CANCELLED) state.items.filter { it.status == ItemStatus.NOT_FOUND || it.status == ItemStatus.ERROR }
    else state.items.filter { it.status != ItemStatus.DONE }

/** The progress page's second line: what the games came to, "12 fetched · 2 partial · 3 not found · 20 not fetched" (none left out). */
internal fun artworkSummary(state: ScrapeState): String {
    fun n(st: ItemStatus) = state.items.count { it.status == st }
    return listOf(
        n(ItemStatus.DONE) to "fetched", n(ItemStatus.PARTIAL) to "partial", n(ItemStatus.NOT_FOUND) to "not found",
        n(ItemStatus.ERROR) to (if (n(ItemStatus.ERROR) == 1) "error" else "errors"), n(ItemStatus.SKIPPED) to "skipped",
        state.items.count { it.status.inFlightOrWaiting && state.phase == JobPhase.CANCELLED } to "not fetched",
    ).filter { it.first > 0 }.joinToString(" · ") { "${it.first} ${it.second}" }
}

internal fun itemStatusText(status: ItemStatus, reason: String?): String = when (status) {
    ItemStatus.WAITING -> "Waiting"
    ItemStatus.SEARCHING -> "Searching"
    ItemStatus.DOWNLOADING -> "Downloading"
    ItemStatus.DONE -> "Done" + (reason?.let { " · $it" } ?: "")       // the sources, "· no screenshot" for a hero
    ItemStatus.PARTIAL -> "Partial" + (reason?.let { " · $it" } ?: "")  // what is missing
    ItemStatus.NOT_FOUND -> "Not found"
    ItemStatus.ERROR -> "Error" + (reason?.let { ": $it" } ?: "")
    ItemStatus.SKIPPED -> "Skipped" + (reason?.let { ": $it" } ?: "")
}

/** The notice after the context menu's Fetch art. */
internal fun fetchResultText(r: FetchResult): String = when (r.status) {
    ItemStatus.DONE -> "Art fetched"
    ItemStatus.PARTIAL -> "Art fetched" + (r.reason?.let { " ($it)" } ?: "")
    ItemStatus.NOT_FOUND -> "No art found" + (r.reason?.let { " ($it)" } ?: "")
    ItemStatus.SKIPPED -> if (r.reason == ScrapeEngine.HAS_ART) "Already has art (Replace existing art is off)" else r.reason ?: "Couldn't fetch art"
    else -> r.reason ?: "Couldn't fetch art"
}

internal fun signInText(r: SignInResult): String = when (r) {
    SignInResult.OK -> "Signed in"
    SignInResult.BAD_LOGIN -> "ScreenScraper sign-in failed"
    SignInResult.OFFLINE -> "No connection"
    SignInResult.UNAVAILABLE -> ScreenScraperSource.UNAVAILABLE
    SignInResult.BUILD_REFUSED -> ScreenScraperSource.BUILD_REFUSED
}

/** The notice (OK) or error after a SteamGridDB key check; the key is saved only on OK. */
internal fun keyResultText(r: KeyResult): String = when (r) {
    KeyResult.OK -> "SteamGridDB key saved"
    KeyResult.BAD_KEY -> "SteamGridDB rejected this key"
    KeyResult.OFFLINE -> "No connection · key not saved"
    KeyResult.UNAVAILABLE -> "SteamGridDB is unavailable right now · key not saved"
}

/** The notice after Reset artwork, noting when it paused a running fetch of the same games ([ResetResult.pausedJob]). */
internal fun resetText(r: ResetResult): String =
    (if (r.deleted == 1) "Deleted 1 file" else "Deleted ${r.deleted} files") + (if (r.pausedJob) " · art fetch paused" else "")
