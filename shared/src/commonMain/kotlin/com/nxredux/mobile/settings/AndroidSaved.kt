package com.nxredux.mobile.settings

import com.nxredux.mobile.scraper.ArtSearch

/**
 * The text form of an Android game's saved rename and art search ([AppSettings.androidNames], [AppSettings.androidSearches]):
 * one app a line, fields split by tabs. A name's tabs and newlines become spaces so it can never break a line or a field.
 * Only the search's name and platform are kept; how strictly it matches is chosen each time.
 */
object AndroidSaved {
    /** [name] on one line with no tab, trimmed. */
    fun cleanName(name: String): String = name.map { if (it == '\t' || it == '\n' || it == '\r') ' ' else it }.joinToString("").trim()

    fun encodeNames(names: Map<String, String>): String =
        names.entries.joinToString("\n") { "${it.key}\t${cleanName(it.value)}" }

    fun decodeNames(text: String): Map<String, String> = buildMap {
        for (line in text.lineSequence()) {
            val at = line.indexOf('\t').takeIf { it > 0 } ?: continue
            val name = cleanName(line.substring(at + 1))
            if (name.isNotEmpty()) put(line.substring(0, at), name)
        }
    }

    fun encodeSearches(searches: Map<String, ArtSearch>): String =
        searches.entries.joinToString("\n") { "${it.key}\t${it.value.platform}\t${cleanName(it.value.name)}" }

    fun decodeSearches(text: String): Map<String, ArtSearch> = buildMap {
        for (line in text.lineSequence()) {
            val first = line.indexOf('\t').takeIf { it > 0 } ?: continue
            val second = line.indexOf('\t', first + 1).takeIf { it > first + 1 } ?: continue
            val name = cleanName(line.substring(second + 1))
            if (name.isNotEmpty()) put(line.substring(0, first), ArtSearch(name, line.substring(first + 1, second)))
        }
    }
}
