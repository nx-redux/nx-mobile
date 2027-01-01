package com.nxredux.mobile.ui

import com.nxredux.mobile.ui.games.ellipsizedToFit
import com.nxredux.mobile.achievements.RaProgress
import com.nxredux.mobile.gametime.GameTimeFormat
import com.nxredux.mobile.library.GameEntry
import com.nxredux.mobile.library.path
import com.nxredux.mobile.scraper.StoredGameInfo

/** What the menu shows under a selected game: last played and total time (game time), and RetroAchievements progress. */
data class GameInfo(val lastPlayedAt: Long?, val totalMs: Long?, val ra: RaProgress?, val plays: Long? = null)

/** Whether [info]'s game has achievements: a played homebrew or hack has a pointer folder but no set, so only real data counts. */
internal fun hasRaSet(info: GameInfo?): Boolean = info?.ra?.total?.let { it > 0 } == true

private const val DAY_MS = 86_400_000L

/** "Today", "Yesterday", "N days ago", "Last week", "N weeks ago", "Last month", "N months ago", "Last year", "N years ago". */
internal fun whenText(now: Long, then: Long): String {
    val days = ((now - then).coerceAtLeast(0) / DAY_MS).toInt()
    return when {
        days == 0 -> "Today"
        days == 1 -> "Yesterday"
        days < 7 -> "$days days ago"
        days < 14 -> "Last week"
        days < 30 -> "${days / 7} weeks ago"
        days < 60 -> "Last month"
        days < 365 -> "${days / 30} months ago"
        days < 730 -> "Last year"
        else -> "${days / 365} years ago"
    }
}

/**
 * When the first of [thens] (last-played times) next changes its [whenText] label after [now]: the soonest whole day since
 * its play still ahead (a time ahead of [now] reads "Today" until a day past it). Null with no times.
 */
internal fun nextWhenChange(now: Long, thens: Iterable<Long>): Long? =
    thens.minOfOrNull { then -> if (then > now) then + DAY_MS else then + ((now - then) / DAY_MS + 1) * DAY_MS }

enum class InfoKind { TIME, ACHIEVEMENTS, NEXT, COUNT, GENRE, RELEASE }

/** The segment a caption puts on a row of its own under the rest: the next goal, or the release in its place. */
internal val InfoLine.ownRow: Boolean get() = kind == InfoKind.NEXT || kind == InfoKind.RELEASE

/** Whether the segment is a game's play time or achievement progress (the next goal included), as against its details. */
internal val InfoLine.isStat: Boolean get() = kind == InfoKind.TIME || kind == InfoKind.ACHIEVEMENTS || kind == InfoKind.NEXT

/** Between the info line's segments: a middle dot, a space each side. */
internal const val INFO_SEPARATOR = " · "

/**
 * One segment of the info line (the UI shows the segments on one line, in order); the trophy goes before an
 * [InfoKind.ACHIEVEMENTS] one, the clock before an [InfoKind.TIME] one (the game's whole play time, then when it was last played).
 */
data class InfoLine(val kind: InfoKind, val text: String)

/**
 * The selected game's info segments, each left out without data, in the caption's order: its details (the stored
 * ScreenScraper facts, [meta]: its genre, then "<year> · <publisher>"), its achievements ("n of m", "Next: <title>"),
 * then the play time (its whole play time, Game Tracker's duration, then [whenText] of its last play: "3h 16m ·
 * Yesterday"). A game with no genre and no achievements to show gets [noGenre] ([NO_GENRE] in the menus) so its
 * caption keeps its pill. [full] false (a grid tile): the achievement count without the next goal, no details.
 */
internal fun gameInfoLines(
    info: GameInfo?, now: Long, full: Boolean, meta: StoredGameInfo? = null, noGenre: String? = null,
): List<InfoLine> = buildList {
    val ra = info?.ra?.takeIf { it.total > 0 }
    if (full) {
        (meta?.genre?.trim()?.ifEmpty { null } ?: noGenre?.takeIf { ra == null })?.let { add(InfoLine(InfoKind.GENRE, it)) }
        val release = listOfNotNull(meta?.year?.trim()?.ifEmpty { null }, meta?.publisher?.trim()?.ifEmpty { null }).joinToString(INFO_SEPARATOR)
        if (release.isNotEmpty()) add(InfoLine(InfoKind.RELEASE, release))
    }
    if (ra != null) {
        add(InfoLine(InfoKind.ACHIEVEMENTS, "${ra.unlocked} of ${ra.total}"))
        if (full && ra.next != null) add(InfoLine(InfoKind.NEXT, "Next: ${ra.next}"))
    }
    info?.totalMs?.takeIf { it > 0L }?.let { ms ->
        add(InfoLine(InfoKind.TIME, listOfNotNull(GameTimeFormat.duration(ms), info.lastPlayedAt?.let { whenText(now, it) }).joinToString(INFO_SEPARATOR)))
    }
}

/**
 * The games' stored ScreenScraper facts by path ([AppState.gameMeta]). [shown]: the menus show them, so a game
 * without a genre gets [NO_GENRE].
 */
internal data class GameMeta(val byPath: Map<String, StoredGameInfo> = emptyMap(), val shown: Boolean = false) {
    companion object { val NONE = GameMeta() }
}

/** The genre pill's word for a game with no genre stored (none fetched yet, or ScreenScraper has none: an Android game). */
internal const val NO_GENRE = "Game"

/** A [InfoKind.GENRE] segment's genres ("Sports / Soccer" is two), each drawn as a pill. */
internal fun genreParts(text: String): List<String> = text.split('/', ',').map { it.trim() }.filter { it.isNotEmpty() }

/** Between a genre segment's genres in its text ([genreParts] reads them back). */
internal const val GENRE_JOIN = " / "

/** How many genre pills ([widths] px, in order, [gap] px between) fit [room] px: the first always, cut short itself if it must be. */
internal fun genresThatFit(widths: List<Float>, gap: Float, room: Float): Int {
    var used = 0f
    widths.forEachIndexed { i, w ->
        used += w + if (i > 0) gap else 0f
        if (i > 0 && used > room) return i
    }
    return widths.size
}

/**
 * [genre] as its pill's word where [fits] says what the row holds: whole, else its usual short form, else cut with an
 * ellipsis. A pill is one piece in its line, so one wider than the line would leave the line's ellipsis alone.
 */
internal fun genreToFit(genre: String, fits: (String) -> Boolean): String {
    if (genre.isEmpty() || fits(genre)) return genre
    val short = GENRE_SHORT[genre.lowercase()] ?: genre
    return if (fits(short)) short else ellipsizedToFit(short, short.length - 1, fits)
}

private val GENRE_SHORT = mapOf("role playing game" to "RPG", "role-playing game" to "RPG", "role playing games" to "RPG", "role-playing" to "RPG")

/** [lines] with only the first genre: for a one-line caption that is not fitted to its width. */
internal fun firstGenre(lines: List<InfoLine>): List<InfoLine> =
    lines.map { l -> if (l.kind == InfoKind.GENRE) l.copy(text = genreParts(l.text).firstOrNull() ?: l.text) else l }

/** The game panel's name for its achievements or details tab. */
internal fun gameInfoLabel(achievements: Boolean): String = if (achievements) "Achievements" else "Details"

/**
 * A console row's info line: its games over every tag it merges (SFC and SUPA are one row). The systems are the
 * playable ones with hidden games already dropped, so this is what opening the console lists.
 */
internal fun consoleInfoLines(row: MainRow.System): List<InfoLine> =
    listOf(InfoLine(InfoKind.COUNT, consoleDownloadPlay(row) ?: gamesLabel(row.systems.sumOf { it.gameCount })))

/**
 * What stands in place of a console's game count: the DS or 3DS console a library without its games gets has one row,
 * Download Play, so it is named by that, not "0 games"; null for any other console.
 */
internal fun consoleDownloadPlay(row: MainRow.System): String? = when {
    row.systems.sumOf { it.gameCount } != 0 -> null
    row.systems.any { it.tag == "NDS" } -> com.nxredux.mobile.runner.DsMenu.TITLE
    row.systems.any { it.tag == "3DS" } -> com.nxredux.mobile.runner.N3dsDownloadPlay.TITLE
    else -> null
}

/** A selection's place in the list it is in ("3 / 15"); none for an empty list. */
internal fun placeLabel(index: Int, count: Int): String? = if (count <= 0) null else "${index + 1} / $count"

/**
 * The Game Switcher's line under the game's name, the fullest first, for the first that fits: its [console] and [state]
 * ("Super Nintendo ES · Saved 3 d ago"), the console by its short [tag], then a save's time without its
 * "Saved", then the state alone.
 */
internal fun switcherLines(console: String, tag: String, state: String?): List<String> =
    if (state == null) listOf(console, tag).distinct()
    else listOf(console + INFO_SEPARATOR + state, tag + INFO_SEPARATOR + state, tag + INFO_SEPARATOR + state.removePrefix("Saved ").replaceFirstChar { it.uppercase() }, state).distinct()

/** A game's info segments ([gameInfoLines]) from [gameInfo] and [meta] at [now]; none for no game. [full] false: a grid tile's. */
internal fun gameInfoFor(gameInfo: Map<String, GameInfo>, now: Long, game: GameEntry?, full: Boolean, meta: GameMeta = GameMeta.NONE): List<InfoLine> =
    game?.let { gameInfoLines(gameInfo[it.path], now, full, meta.byPath[it.path], NO_GENRE.takeIf { meta.shown }) }.orEmpty()

/**
 * [lines] as a page's Info group shows them ([shown]): each element off drops its own segments; a count stays. A game
 * whose achievements stood in for its missing genre gets [NO_GENRE] once they are off, so its caption keeps its pill.
 */
internal fun shownInfo(lines: List<InfoLine>, shown: com.nxredux.mobile.ui.layouts.InfoShown): List<InfoLine> {
    val kept = lines.filter {
        when (it.kind) {
            InfoKind.GENRE, InfoKind.RELEASE -> shown.details
            InfoKind.ACHIEVEMENTS, InfoKind.NEXT -> shown.achievements
            InfoKind.TIME -> shown.playTime
            InfoKind.COUNT -> true
        }
    }
    val pillLost = shown.details && !shown.achievements && lines.any { it.kind == InfoKind.ACHIEVEMENTS } && lines.none { it.kind == InfoKind.GENRE }
    if (!pillLost) return kept
    val (counts, facts) = kept.partition { it.kind == InfoKind.COUNT }
    return counts + InfoLine(InfoKind.GENRE, NO_GENRE) + facts
}

/**
 * The lines a game list row places its selected card by ([com.nxredux.mobile.ui.layouts.RowCaption]'s layoutInfo): [game]'s
 * caption with every element on and one screen, from the unfiltered [gameInfo] (achievements as signed in or out
 * now) and the [stored] facts, for the caller to keep to the Info toggles ([shownInfo]); none for no game. Two
 * screens change what the caption draws, never where the card sits.
 */
internal fun captionLayoutInfo(gameInfo: Map<String, GameInfo>, now: Long, game: GameEntry?, stored: Map<String, StoredGameInfo>): List<InfoLine> =
    gameInfoFor(gameInfo, now, game, full = true, GameMeta(stored, shown = true))

/** A main menu row's game (a pin's, a shelf game's or Continue's); null for any other row. */
internal fun MainRow?.game(): GameEntry? = listed()?.game

/** A main menu row's listed game (a pin's, a shelf game's or Continue's); null for any other row. */
internal fun MainRow?.listed(): Listed? = when (this) {
    is MainRow.Pin -> entry
    is MainRow.Shelf -> entry
    is MainRow.Continue -> entry
    else -> null
}
