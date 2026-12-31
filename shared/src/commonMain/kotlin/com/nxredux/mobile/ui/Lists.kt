package com.nxredux.mobile.ui

import com.nxredux.mobile.library.GameEntry
import com.nxredux.mobile.library.SystemFolder
import com.nxredux.mobile.library.matches
import com.nxredux.mobile.library.path
import com.nxredux.mobile.runner.CoreRegistry
import com.nxredux.mobile.storage.GamePath
import com.nxredux.mobile.storage.GameRef
import com.nxredux.mobile.storage.ResumeInfo
import com.nxredux.mobile.ui.layouts.HomeShelf

/** What a game list shows: one console, the recents file, one collection, the hidden games, or a search's matches. */
sealed interface ListSource {
    /**
     * A console: every playable system sharing one display name ("Super Nintendo ES" over SFC and SUPA, as NX Redux
     * collates sibling folders), or Unassigned alone. Each row still launches under its own tag.
     */
    data class Console(val systems: List<SystemFolder>) : ListSource {
        constructor(system: SystemFolder) : this(listOf(system))
        /** The first system: its display name is the console's, its unassigned flag the list's. */
        val system: SystemFolder get() = systems.first()
    }
    data object Recent : ListSource
    data class Collection(val name: String) : ListSource
    data object Hidden : ListSource
    /** START's search: every playable game matching [query] ([GameSearch]), across consoles. */
    data class Search(val query: String) : ListSource
    /** START's (or the Search icon's) search inside a game list: [parent]'s games matching [query]; B goes back to [parent]. */
    data class Filtered(val parent: ListSource, val query: String) : ListSource
    /** The Games tab: every playable game of every console, Android games included ([AllGames]). */
    data object AllGames : ListSource
}

val ListSource.title: String
    get() = when (this) {
        is ListSource.Console -> system.displayName
        ListSource.Recent -> "Recently Played"
        is ListSource.Collection -> name
        ListSource.Hidden -> "Hidden games"
        is ListSource.Search -> "Search: $query"
        is ListSource.Filtered -> "${parent.title}: $query"
        ListSource.AllGames -> "Games"
    }

/** The list a [ListSource.Filtered] search was made in; any other source itself. */
val ListSource.base: ListSource get() = (this as? ListSource.Filtered)?.parent ?: this

/** A list START (or the Search icon) searches: inside it, or START's own results every game again; not Hidden. */
val ListSource.searchable: Boolean get() = base != ListSource.Hidden && base != ListSource.AllGames

/**
 * A game with the system it launches under: mixed lists (recents, collections, hidden, a merged console) need it per row.
 * [label]: the row's text when it differs from the game's shown name (a name shared across a merged console's tags).
 */
data class Listed(val system: SystemFolder, val game: GameEntry, val label: String? = null) {
    val shown: String get() = label ?: game.shownName
}

/**
 * A Home game row's picture: its hidden save state's frame, the one Save & Quit (or a quit's auto save) writes
 * ([com.nxredux.mobile.storage.UserDataStore.hiddenStateShot]); null without one. Not part of the row's equality: Home
 * finds a remembered row by it, and a new save must not make the same game a different row.
 */
interface HomeShot { val shot: String? }

/** One item of a main menu tab ([MenuTab]). */
sealed interface MainRow {
    /** A pinned game (Home's Pinned rows): A launches it. Its picture: [shot] ([HomeShot]). */
    data class Pin(val entry: Listed) : MainRow, HomeShot {
        override var shot: String? = null; private set
        constructor(entry: Listed, shot: String?) : this(entry) { this.shot = shot }
    }
    /**
     * Home on the large face: a game on a discovery shelf ([HomeShelf]); A launches it, as a pin. [tag]: its own badge
     * (Most played: its play time; Pick up again: when it was last played), else none. [lead]: the suggestion in
     * Continue's place, which Home opens on.
     */
    data class Shelf(val entry: Listed, val shelf: HomeShelf, val tag: String? = null, val lead: Boolean = false) : MainRow, HomeShot {
        override var shot: String? = null; private set
        constructor(entry: Listed, shelf: HomeShelf, tag: String?, shot: String?) : this(entry, shelf, tag) { this.shot = shot }
    }
    /** One console row: the systems of one display name, in library order (see [ListSource.Console]). */
    data class System(val systems: List<SystemFolder>) : MainRow {
        constructor(system: SystemFolder) : this(listOf(system))
        val system: SystemFolder get() = systems.first()
    }
    /** A collection (Collections tab): A opens its list. */
    data class Collection(val name: String, val count: Int? = null, val previews: List<String> = emptyList()) : MainRow   // count: the games its list shows; null when its file would not read; previews: its first games' pictures ([previewPictures])
    /** A tool (Apps tab): A opens it. */
    data class Tool(val row: ToolRow) : MainRow
    /** Home: the last played game (resumable or not). */
    data class Continue(val entry: Listed, val resume: ResumeInfo) : MainRow, HomeShot {
        override var shot: String? = null; private set
        constructor(entry: Listed, resume: ResumeInfo, shot: String?) : this(entry, resume) { this.shot = shot }
    }
    /** Home: a pinned tool. */
    data class PinnedTool(val row: ToolRow) : MainRow
    /** Home, fresh install: "Pick a game" (opens Consoles). */
    data object PickAGame : MainRow
    /** Home: the month's play time card; A opens Game Tracker. */
    data object MonthCard : MainRow
    /** Home Grid and Carousel before a game is played: A swaps the suggestions for others. */
    data object ShowOthers : MainRow
    /** Carousel Home's card of the whole library, Home Grid's Browse all games; A opens the Games tab. */
    data object AllGames : MainRow
    /** Home's tools' group or a tablet's dock: the [count] pinned tools past its last place; A opens the Pinned tools sheet. */
    data class MoreTools(val count: Int) : MainRow
}

/** Whose background a console row shows: the system on its console's default tag (SFC over SUPA), else the first. */
internal val MainRow.System.backdrop: SystemFolder
    get() = systems.firstOrNull { CoreRegistry.consoleOf(it.tag)?.defaultTag == it.tag } ?: system

/** [path]'s game in [systems] as a list opens it: the first system with a core that holds it; null when none does. */
internal fun resolveIn(systems: List<SystemFolder>, path: String): Listed? {
    val ref = GamePath.split(path) ?: return null
    return systems.firstNotNullOfOrNull { s -> if (s.core == null) null else s.games.firstOrNull { it.matches(ref) }?.let { Listed(s, it) } }
        // A line for an extra copy the scan hid behind a home game opens that game.
        ?: systems.firstNotNullOfOrNull { s -> if (s.core == null) null else s.games.firstOrNull { ref in it.hiddenCopies }?.let { Listed(s, it) } }
}

/**
 * [paths] resolved ([resolveIn]) with each game once, at its first line's place: Recents and pins, where a
 * hidden copy's line and its home game's line both open the same game.
 */
internal fun resolveDistinct(systems: List<SystemFolder>, paths: List<String>): List<Listed> =
    paths.mapNotNull { resolveIn(systems, it) }.distinctBy { it.game.path }

/** Every game [resolveIn] can find in [systems], by its path's ref (the first system winning, as there): one pass, then lookups. */
internal fun playableLookup(systems: List<SystemFolder>): Map<GameRef, Listed> = HashMap<GameRef, Listed>().also { map ->
    systems.forEach { s -> if (s.core != null) s.games.forEach { g -> map.getOrPut(GameRef(g.sourceId, g.relativeDir, g.fileName)) { Listed(s, g) } } }
    // Then the hidden copies' refs ([resolveIn]'s fallback): a listed game's own ref always wins.
    systems.forEach { s -> if (s.core != null) s.games.forEach { g -> g.hiddenCopies.forEach { r -> map.getOrPut(r) { Listed(s, g) } } } }
}

/** [path]'s game in [lookup] ([playableLookup]): what [resolveIn] over the same systems gives, in one lookup. */
internal fun resolveIn(lookup: Map<GameRef, Listed>, path: String): Listed? = GamePath.split(path)?.let(lookup::get)

/** [resolveDistinct] through [lookup] ([playableLookup]). */
internal fun resolveDistinct(lookup: Map<GameRef, Listed>, paths: List<String>): List<Listed> =
    paths.mapNotNull { resolveIn(lookup, it) }.distinctBy { it.game.path }

/**
 * Every game in [systems] by its ref, the first system holding it winning, coreless ones and Unassigned included and no
 * hidden copies: what Hidden's lines resolve against (every hidden game can be unhidden).
 */
internal fun gameLookup(systems: List<SystemFolder>): Map<GameRef, Listed> = HashMap<GameRef, Listed>().also { map ->
    systems.forEach { s -> s.games.forEach { g -> map.getOrPut(GameRef(g.sourceId, g.relativeDir, g.fileName)) { Listed(s, g) } } }
}

/** How many of a collection's [lines] resolve in [lookup] ([playableLookup]): the games its opened list shows. */
internal fun resolvedCount(lines: List<String>, lookup: Map<GameRef, Listed>): Int = lines.count { l -> GamePath.split(l)?.let(lookup::containsKey) == true }

/** A collection's first [max] [lines] that resolve in [lookup], in order: the games its Grid tile shows ([previewPictures]). */
internal fun resolvedPreviews(lines: List<String>, lookup: Map<GameRef, Listed>, max: Int = COLLECTION_PREVIEWS): List<String> =
    lines.filter { l -> GamePath.split(l)?.let(lookup::containsKey) == true }.take(max)

/** The pictures of a collection's first games ([resolvedPreviews]) as the library has them now: each its square art, else its screenshot, else its abstract picture. */
internal fun previewPictures(lines: List<String>, lookup: Map<GameRef, Listed>): List<String> =
    lines.mapNotNull { l -> resolveIn(lookup, l) }.mapNotNull { e -> com.nxredux.mobile.ui.games.gameTilePictures(e, null, portrait = false).urls.firstOrNull() }

/** How many of a collection's first games its Grid tile shows. */
internal const val COLLECTION_PREVIEWS = 2
