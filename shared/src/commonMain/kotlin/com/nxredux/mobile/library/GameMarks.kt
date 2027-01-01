package com.nxredux.mobile.library

import com.nxredux.mobile.storage.TabLines

/** What the player said of a game: a [favourite] leads its lists, a [finished] one is off Home until it is played again. */
data class GameMarks(val favourite: Boolean = false, val finished: Boolean = false) {
    val none: Boolean get() = !favourite && !finished

    companion object {
        val NONE = GameMarks()

        private const val FAVOURITE = "favourite"
        private const val FINISHED = "finished"

        /** `marks.txt`: one "<game path><TAB><marks>" per line ([path]), the marks' words with a space between; an unmarked game has no line. */
        fun parse(text: String): Map<String, GameMarks> =
            TabLines.parsePairs(text) { it.trim() }
                .mapValues { (_, words) -> words.split(' ').let { GameMarks(FAVOURITE in it, FINISHED in it) } }
                .filterValues { !it.none }

        fun render(marks: Map<String, GameMarks>): String = TabLines.render(
            marks.filterValues { !it.none }.mapValues { (_, m) -> listOfNotNull(FAVOURITE.takeIf { m.favourite }, FINISHED.takeIf { m.finished }).joinToString(" ") },
        )

        /**
         * [all] with [game]'s set to [marks], on one line: a line kept for a copy hidden behind it goes. Null when its
         * path cannot be stored (a tab or a line break in a file's name).
         */
        fun with(all: Map<String, GameMarks>, game: GameEntry, marks: GameMarks): Map<String, GameMarks>? {
            val path = game.path
            if ('\t' in path || '\n' in path || '\r' in path) return null
            val others = all - game.lines
            return if (marks.none) others else others + (path to marks)
        }
    }
}

/** [this]'s games with the favourites first, each part in the order it had. */
internal fun <T> List<T>.favouritesFirst(marks: (T) -> GameMarks): List<T> =
    if (none { marks(it).favourite }) this else partition { marks(it).favourite }.let { (first, rest) -> first + rest }
