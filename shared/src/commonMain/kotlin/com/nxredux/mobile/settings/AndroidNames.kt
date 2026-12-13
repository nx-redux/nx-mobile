package com.nxredux.mobile.settings

/**
 * The text form of the Android games' renames ([AppSettings.androidNames]): one app a line, its id and name split by a
 * tab. A name's tabs and newlines become spaces so it can never break a line or a field.
 */
object AndroidNames {
    /** [name] on one line with no tab, trimmed. */
    fun clean(name: String): String = name.map { if (it == '\t' || it == '\n' || it == '\r') ' ' else it }.joinToString("").trim()

    fun encode(names: Map<String, String>): String = names.entries.joinToString("\n") { "${it.key}\t${clean(it.value)}" }

    fun decode(text: String): Map<String, String> = buildMap {
        for (line in text.lineSequence()) {
            val at = line.indexOf('\t').takeIf { it > 0 } ?: continue
            val name = clean(line.substring(at + 1))
            if (name.isNotEmpty()) put(line.substring(0, at), name)
        }
    }
}
