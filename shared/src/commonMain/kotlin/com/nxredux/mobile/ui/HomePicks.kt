package com.nxredux.mobile.ui

import com.nxredux.mobile.library.GameBadges
import com.nxredux.mobile.library.Names
import com.nxredux.mobile.library.path
import com.nxredux.mobile.library.SystemFolder
import com.nxredux.mobile.runner.CoreRegistry
import kotlin.coroutines.CoroutineContext
import kotlin.random.Random
import kotlinx.coroutines.withContext

/** What makes two games the same one here: their console and title. */
private typealias PickKey = Pair<String, String>

/**
 * The games of [library] Home may suggest on [day], best first: the well-loved ones ([WELL_LOVED]), then the others,
 * each part in the day's order and those with a cover before those without. One per title and console; no hack,
 * translation, prototype, beta, demo, homebrew, Android game or game without a core. It reads every title: built off the
 * main thread ([HomePicksCache.prepare]).
 */
internal class HomePicks(library: List<Listed>, day: Long) {
    private val keys: Map<String, PickKey> = library.associate { it.game.path to (CoreRegistry.consoleTag(it.system.tag) to titleKey(it.game.shownName)) }
    private val best: Map<PickKey, Listed>
    private val finished: Set<PickKey> = library.filter { it.game.marks.finished }.mapTo(HashSet()) { keys.getValue(it.game.path) }

    init {
        val pool = LinkedHashMap<PickKey, Listed>()
        library.filter {
            !it.system.unassigned && !it.system.android && it.system.core != null &&
                it.game.badge !in GameBadges.FIXED && GameBadges.detect(Names.stripExtension(it.game.fileName)) == null
        }.sortedBy { it.game.path }.shuffled(Random(day)).sortedBy { !it.hasCover }
            .forEach { g -> keys.getValue(g.game.path).let { if (it !in pool) pool[it] = g } }
        val (loved, others) = pool.entries.partition { (key, _) -> key.second in LOVED_KEYS[key.first].orEmpty() }
        best = (loved + others).associate { it.key to it.value }
    }

    /** The games but those of [taken] (paths), nor a finished game, nor another copy of either: a played game's other region is not suggested. */
    fun without(taken: Set<String>): List<Listed> {
        val gone = taken.mapNotNullTo(HashSet(finished), keys::get)
        return best.entries.filter { it.key !in gone }.map { it.value }
    }
}

private val Listed.hasCover: Boolean get() = game.squareRef != null || game.box2dRef != null

/** [count] of [picks] on turn [round] of Show others: the next ones each time, round past the end. */
internal fun picksOnTurn(picks: List<Listed>, round: Int, count: Int): List<Listed> =
    if (picks.size <= count) picks else List(count) { picks[(round * count + it) % picks.size] }

/** [HomePicks] kept while the library ([SystemFolder]s, by identity) and the local day hold: Home is rebuilt often. */
internal class HomePicksCache {
    private class Kept(val systems: List<SystemFolder>, val day: Long, val picks: HomePicks)
    private var kept: Kept? = null

    fun ready(systems: List<SystemFolder>, day: Long): Boolean = kept?.let { it.systems === systems && it.day == day } == true

    /** Builds what [picks] needs on [context], unless it is kept. */
    suspend fun prepare(systems: List<SystemFolder>, day: Long, library: List<Listed>, context: CoroutineContext) {
        if (!ready(systems, day)) kept = Kept(systems, day, withContext(context) { HomePicks(library, day) })
    }

    /** The suggestions kept for [systems], another day's too: they stay until that day's are ready. None before the first. */
    fun picks(systems: List<SystemFolder>, taken: Set<String>): List<Listed> =
        kept?.takeIf { it.systems === systems }?.picks?.without(taken).orEmpty()
}

private val ARTICLE_LAST = Regex("^(.*), (The|A|An)\\b(.*)$", RegexOption.IGNORE_CASE)

/** [title] as titles are compared: its brackets, articles' place, accents of "Pokémon", case and punctuation set aside. */
internal fun titleKey(title: String): String {
    val plain = ARTICLE_LAST.replace(Names.plainName(title)) { "${it.groupValues[2]} ${it.groupValues[1]}${it.groupValues[3]}" }
    return plain.lowercase().replace('\u00E9', 'e').replace("&", " and ").filter(Char::isLetterOrDigit).removePrefix("the")
}

private val LOVED_KEYS: Map<String, Set<String>> by lazy { WELL_LOVED.mapValues { (_, titles) -> titles.mapTo(HashSet(), ::titleKey) } }
