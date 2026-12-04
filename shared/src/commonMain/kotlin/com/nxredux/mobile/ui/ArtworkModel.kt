package com.nxredux.mobile.ui

import com.nxredux.mobile.scraper.ArtSlot
import com.nxredux.mobile.scraper.FetchResult
import com.nxredux.mobile.scraper.ItemStatus
import com.nxredux.mobile.scraper.KeyResult
import com.nxredux.mobile.scraper.JobPhase
import com.nxredux.mobile.scraper.ResetResult
import com.nxredux.mobile.scraper.OptimizeResult
import com.nxredux.mobile.ui.nx.Hint
import com.nxredux.mobile.ui.nx.NxButton
import com.nxredux.mobile.scraper.ScrapeEngine
import com.nxredux.mobile.scraper.ScrapeItem
import com.nxredux.mobile.scraper.inFlightOrWaiting
import com.nxredux.mobile.scraper.ScrapeState
import com.nxredux.mobile.scraper.ScreenScraperSource
import com.nxredux.mobile.scraper.SignInResult
import com.nxredux.mobile.scraper.SsQuota

/** The Artwork page's rows. */
enum class ArtworkAction { FETCH_MISSING, FETCH_BY_CONSOLE, OPTIMIZE, PROGRESS, SETTINGS }

/** Where a free SteamGridDB API key is made. */
const val SGDB_KEY_URL = "https://www.steamgriddb.com/profile/preferences/api"

/** Where a free ScreenScraper account is made. */
const val SS_SIGNUP_URL = "https://www.screenscraper.fr/membreinscription.php"

/** The Artwork page's key card (while SteamGridDB is offered, no key is set and the card was not dismissed): its title and description. */
internal const val SGDB_TIP_TITLE = "Better art for Grid and Carousel"
internal const val SGDB_TIP_DESCRIPTION = "Add a free SteamGridDB key to fetch it. Get one at steamgriddb.com."
/** The words in the card's text that link to [SGDB_KEY_URL]. */
internal const val SGDB_TIP_LINK = "steamgriddb.com"

/** The key card's buttons, left to right: A presses the lit one. */
internal val SGDB_TIP_BUTTONS = listOf("Add key", "Not now")

data class ArtworkRow(val action: ArtworkAction, val label: String)

/** A main-menu console group on Fetch by console / Reset artwork: its name, its tags and how many of its games lack art. */
data class ArtworkConsole(val name: String, val tags: Set<String>, val missing: Int = 0)

/**
 * Artwork → Settings' rows: Replace existing art, the optional art (2D box, wheel, mix, SteamGridDB's square, landscape
 * and portrait art), the art sources' accounts, Reset artwork; [SECTION] a group's label and [GAP] the space before one,
 * never selected.
 */
enum class ArtworkSettingKind {
    SECTION, GAP, REPLACE, BOX2D, WHEEL, MIX, SQUARE, LANDSCAPE, PORTRAIT, FETCH_INFO,
    SS_LOGIN, SS_LOGOUT, SS_SIGNUP, SGDB_KEY, SGDB_GET, SGDB_REMOVE, CLEAR_CACHE, RESET;

    /** The On/Off rows that step on A / LEFT / RIGHT (when enabled). */
    val toggle: Boolean get() = this in TOGGLES
}

private val TOGGLES = setOf(
    ArtworkSettingKind.REPLACE, ArtworkSettingKind.BOX2D, ArtworkSettingKind.WHEEL, ArtworkSettingKind.MIX,
    ArtworkSettingKind.SQUARE, ArtworkSettingKind.LANDSCAPE, ArtworkSettingKind.PORTRAIT, ArtworkSettingKind.FETCH_INFO,
)

/** [bytes] as "512 B", "2.0 KB" or "12.3 MB" (one decimal from a kilobyte up), for the cache size. */
internal fun formatBytes(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1_048_576 -> { val t = (bytes * 10 + 512) / 1024; "${t / 10}.${t % 10} KB" }
    else -> { val t = (bytes * 10 + 524_288) / 1_048_576; "${t / 10}.${t % 10} MB" }
}

/** [enabled] false: dimmed and A / LEFT / RIGHT do nothing. [hint]: a line under the label saying why it is dimmed. */
data class ArtworkSettingRow(
    val kind: ArtworkSettingKind, val label: String, val secondary: String? = null, val enabled: Boolean = true, val hint: String? = null,
) {
    val selectable: Boolean get() = kind != ArtworkSettingKind.SECTION && kind != ArtworkSettingKind.GAP
}

/**
 * Reset artwork's kinds in row order. SteamGridDB's own kinds ([SGDB_KINDS]) are offered only while they can be on file
 * ([Screen.ArtworkReset.offered]).
 */
internal val RESET_KINDS = listOf(
    ArtSlot.SCREENSHOT, ArtSlot.BOX_3D, ArtSlot.BOX_2D, ArtSlot.WHEEL, ArtSlot.MIX, ArtSlot.SQUARE, ArtSlot.LANDSCAPE, ArtSlot.PORTRAIT,
)

/** The kinds only SteamGridDB fetches. */
internal val SGDB_KINDS = setOf(ArtSlot.SQUARE, ArtSlot.LANDSCAPE, ArtSlot.PORTRAIT)

/** Reset artwork's line: what it deletes, or while an art fetch runs why it can't. */
internal const val RESET_LINE = "Deletes only art this app fetched. Art you added yourself is kept."
internal const val RESET_RUNNING_LINE = "Pause or finish the art fetch first."

/** The confirm's buttons, Delete first ([Screen.ArtworkReset.choice]). */
internal val RESET_CHOICES = listOf("Delete", "Cancel")

internal fun resetKindLabel(k: ArtSlot): String = when (k) {
    ArtSlot.SCREENSHOT, ArtSlot.HERO -> "Screenshot"
    ArtSlot.BOX_3D -> "3D box"
    ArtSlot.BOX_2D, ArtSlot.GRID -> "2D box"
    ArtSlot.WHEEL -> "Wheel"
    ArtSlot.MIX -> "Mix"
    ArtSlot.SQUARE -> "Square"
    ArtSlot.LANDSCAPE -> "Landscape"
    ArtSlot.PORTRAIT -> "Portrait"
}

private fun resetKindNoun(k: ArtSlot): String = when (k) {
    ArtSlot.SCREENSHOT, ArtSlot.HERO -> "screenshots"
    ArtSlot.BOX_3D -> "3D boxes"
    ArtSlot.BOX_2D, ArtSlot.GRID -> "2D boxes"
    ArtSlot.WHEEL -> "wheels"
    ArtSlot.MIX -> "mixes"
    ArtSlot.SQUARE -> "square art"
    ArtSlot.LANDSCAPE -> "landscape art"
    ArtSlot.PORTRAIT -> "portrait art"
}

/** Reset artwork's rows: one per offered kind, a gap, then All art. */
internal sealed interface ResetRow {
    val label: String
    data class Kind(val slot: ArtSlot) : ResetRow { override val label get() = resetKindNoun(slot).replaceFirstChar(Char::uppercaseChar) }
    data object Gap : ResetRow { override val label = "" }
    data object All : ResetRow { override val label = "All art" }
}

internal fun resetRows(s: Screen.ArtworkReset): List<ResetRow> = s.offered.map(ResetRow::Kind) + ResetRow.Gap + ResetRow.All

/** [row]'s bytes, or null while the sizes load (or for the gap). */
internal fun resetBytes(s: Screen.ArtworkReset, row: ResetRow): Long? = when (row) {
    is ResetRow.Kind -> s.sizes?.of(row.slot)
    ResetRow.All -> s.sizes?.all
    ResetRow.Gap -> null
}

/** [row]'s size: "…" while the sizes load, "None" when it has nothing to delete. */
internal fun resetSizeText(s: Screen.ArtworkReset, row: ResetRow): String? {
    if (row == ResetRow.Gap) return null
    val n = resetBytes(s, row) ?: return "…"
    return if (n == 0L) "None" else formatBytes(n)
}

/** [row] can be deleted now: its size is known and not none, and no art fetch runs. */
internal fun resetEnabled(s: Screen.ArtworkReset, row: ResetRow): Boolean =
    row != ResetRow.Gap && !s.running && (resetBytes(s, row) ?: 0L) > 0L

/** The confirm's title: "Delete fetched screenshots?"; All: "Delete all fetched art?". */
internal fun resetConfirmTitle(kind: ArtSlot?): String = if (kind == null) "Delete all fetched art?" else "Delete fetched ${resetKindNoun(kind)}?"

/**
 * The confirm's text: [size] for every console, and for a kind still on in Art to fetch ([stillOn]) that the next
 * fetch would bring it back.
 */
internal fun resetConfirmText(size: String, kind: ArtSlot?, stillOn: Boolean): String {
    val text = "$size for every console. Art you added yourself is kept."
    if (kind == null || !stillOn) return text
    return "$text ${resetKindLabel(kind)} is still on in Art to fetch, so the next fetch brings them back."
}

/** The Artwork page's status lines: the stopped sources' notes, or why the build can't fetch. */
internal fun artworkDetails(available: Boolean, state: ScrapeState): List<String> = buildList {
    if (!available) { add("Artwork fetching isn't available in this build."); return@buildList }
    // No job line (Progress shows it) and no per-source account lines (the Account page has them): here they
    // cost rows on a narrow screen.
    state.notes.values.forEach(::add)
}

internal fun quotaText(q: SsQuota): String = "${groupThousands(q.today)} / ${groupThousands(q.max)}"


/**
 * The Artwork page's rows: [available] false leaves Settings only; Progress once there is a job, or with [progress]
 * (beside a starting one). A paused job is resumed from Progress (Y), so it has no row of its own.
 */
internal fun artworkRows(available: Boolean, state: ScrapeState, replace: Boolean, progress: Boolean = false): List<ArtworkRow> = buildList {
    if (!available) { add(ArtworkRow(ArtworkAction.SETTINGS, "Settings")); return@buildList }
    add(ArtworkRow(ArtworkAction.FETCH_MISSING, if (replace) "Fetch all art" else "Fetch missing art"))
    add(ArtworkRow(ArtworkAction.FETCH_BY_CONSOLE, "Fetch by console"))
    add(ArtworkRow(ArtworkAction.OPTIMIZE, OPTIMIZE_TITLE))
    if (state.phase != JobPhase.IDLE || progress) add(ArtworkRow(ArtworkAction.PROGRESS, "Progress"))
    add(ArtworkRow(ArtworkAction.SETTINGS, "Settings"))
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

/** The notice after Reset artwork; refused while an art fetch ran ([ResetResult.refused]). */
internal fun resetText(r: ResetResult): String =
    if (r.refused) RESET_RUNNING_LINE else if (r.deleted == 1) "Deleted 1 file" else "Deleted ${r.deleted} files"

/** Optimize images: its row and page title, its line, its one row, the confirm's buttons (Optimize first). */
internal const val OPTIMIZE_TITLE = "Optimize images"
internal const val OPTIMIZE_LINE = "Shrinks the art this app downloaded. Art you added yourself is kept."
internal const val OPTIMIZE_ROW = "Art this app downloaded"
internal const val OPTIMIZE_NOTHING = "Nothing to optimize"
internal const val OPTIMIZE_CONFIRM_TITLE = "Optimize images?"
internal val OPTIMIZE_CHOICES = listOf("Optimize", "Cancel")

private fun images(n: Int) = if (n == 1) "1 image" else "$n images"

/** The page's lines: the progress while it runs, why it can't while an art fetch runs, else what it does. */
internal fun optimizeDetails(s: Screen.ArtworkOptimize): List<String> = when {
    s.progress != null -> listOf("Optimizing… ${s.progress.first} / ${s.progress.second}")
    s.fetching -> listOf(RESET_RUNNING_LINE)
    else -> listOf(OPTIMIZE_LINE)
}

/** What it would convert: "…" while counting, [OPTIMIZE_NOTHING], else "120 images · 234.0 MB". */
internal fun optimizeSizeText(s: Screen.ArtworkOptimize): String {
    val plan = s.plan ?: return "…"
    return if (plan.files == 0) OPTIMIZE_NOTHING else "${images(plan.files)} · ${formatBytes(plan.bytes)}"
}

/** A can start it: something to convert, no art fetch running, not running already. */
internal fun optimizeEnabled(s: Screen.ArtworkOptimize): Boolean =
    !s.fetching && s.progress == null && (s.plan?.files ?: 0) > 0

internal fun optimizeConfirmText(s: Screen.ArtworkOptimize): String = "${optimizeSizeText(s)}. Art you added yourself is kept."

/** While it runs only B (stop); otherwise A Optimize and B Back. */
internal fun optimizeHints(s: Screen.ArtworkOptimize): List<Hint> =
    if (s.progress != null) listOf(Hint(NxButton.B, "Stop")) else listOf(Hint(NxButton.A, "Optimize"), Hint(NxButton.B, "Back"))

/** The notice after Optimize images. */
internal fun optimizeResultText(r: OptimizeResult): String {
    if (r.refused) return RESET_RUNNING_LINE
    if (r.converted == 0 && !r.stopped) return "No image got smaller" + (if (r.skipped > 0) " · ${r.skipped} skipped" else "")
    val done = "optimized ${images(r.converted)} · saved ${formatBytes(r.saved)}" + (if (r.skipped > 0) " · ${r.skipped} skipped" else "")
    return if (r.stopped) "Stopped · $done" else done.replaceFirstChar(Char::uppercaseChar)
}
