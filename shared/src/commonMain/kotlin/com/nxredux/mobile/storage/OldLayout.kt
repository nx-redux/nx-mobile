package com.nxredux.mobile.storage

import com.nxredux.mobile.library.GameRename
import com.nxredux.mobile.runner.Console
import com.nxredux.mobile.runner.CoreRegistry

/**
 * The data layout before folders went by console: a state folder and a settings folder per emulator tag (`MGBA-mgba`,
 * and one `GPGX-genesis_plus_gx` state folder for five Sega consoles), slot pictures and last-used-slot markers apart in
 * `.userdata/shared/.minui/<TAG>/`, and the recents and pins in `.minui/` itself. [current] is where such a path lives
 * now ([NxPaths]): for the move a data root gets once, an import of an older export or card, and an older backup's
 * settings.
 */
object OldLayout {
    const val SHARED = ".userdata/shared"
    const val MINUI = ".minui"
    const val SETTINGS = ".userdata/${NxPaths.PLATFORM}"

    /**
     * [path] (data-root-relative) in today's layout: itself when it already is there. Null for a `.minui` file with no
     * place now (a tag this phone has no emulator for, a file of the handheld's own). [games] (console tag → ROM file
     * names, [SharedSaves.gamesByConsole]) tells a file of a folder several consoles shared its console
     * ([sharedConsole]); asked only for such a file.
     */
    fun current(path: String, games: () -> Map<String, Set<String>>): String? {
        val s = path.split('/')
        if (s.size < 4 || s[0] != ".userdata") return path
        return when {
            s[1] == "shared" && s[2] == MINUI -> when {
                s.size > 4 -> stateFolder(s[3], null, s[4], games)?.let { "$SHARED/$it/${s.drop(4).joinToString("/")}" }
                s[3] == "recent.txt" -> NxPaths.RECENTS
                s[3] == "shortcuts.txt" -> NxPaths.SHORTCUTS
                else -> null
            }
            s[1] == "shared" -> renamed(s, games, shared = true)
            s[1] == NxPaths.PLATFORM -> renamed(s, games, shared = false)
            else -> path
        }
    }

    /** True for a `<TAG>-<core>` folder name that today's layout spells another way: its files have to move. */
    fun isOldFolder(name: String): Boolean {
        val tag = name.substringBefore('-', "").uppercase()
        return tag.isNotEmpty() && CoreRegistry.consoleOf(tag)?.let { it.defaultTag != tag } == true
    }

    /** [s], a path inside a `<TAG>-<core>` folder, with the folder as today's layout names it. */
    private fun renamed(s: List<String>, games: () -> Map<String, Set<String>>, shared: Boolean): String {
        val path = s.joinToString("/")
        val dash = s[2].indexOf('-')
        if (dash <= 0) return path
        val tag = s[2].substring(0, dash)
        val core = s[2].substring(dash + 1)
        // Only the handheld's layout gave several consoles one folder: a settings folder was always one phone tag's.
        val folder = (if (shared) stateFolder(tag, core, s[3], games) else CoreRegistry.consoleOf(tag)?.let { "${it.defaultTag}-$core" })
            ?: return path
        return if (folder == s[2]) path else "${s[0]}/${s[1]}/$folder/${s.drop(3).joinToString("/")}"
    }

    /**
     * The state folder of [tag]'s console on [coreId] (null: the tag's own emulator), for the file [name]; null for a tag
     * with no console here.
     */
    private fun stateFolder(tag: String, coreId: String?, name: String, games: () -> Map<String, Set<String>>): String? {
        val t = tag.uppercase()
        val core = coreId ?: CoreRegistry.forTag(t)?.id ?: return null
        val console = if (t in CoreRegistry.SHARED_HANDHELD_TAGS) sharedConsole(t, name, games()) else CoreRegistry.consoleOf(t)?.defaultTag
        return console?.let { "$it-$core" }
    }

    /** The consoles whose files the handheld tag [tag] kept in one folder. */
    private fun served(tag: String): List<Console> = CoreRegistry.consoles.filter { c -> c.tags.any { CoreRegistry.handheldTag(it) == tag } }

    /**
     * The console of [name], a file of a folder the consoles of [tag] shared (`GPGX`): the one whose game it is named
     * after, by the most of the name a game's own covers ([named]: `Sonic.md.txt` is `Sonic.md`'s, not `Sonic.sms`'s
     * through the stem they share), else the one that owns the ROM extension in the name (`Sonic.sms.st0`: a state
     * named after an archive's inner file matches no game), else [tag]'s own (Sega Genesis), so every file gets a place.
     */
    private fun sharedConsole(tag: String, name: String, games: Map<String, Set<String>>): String {
        val served = served(tag)
        val hits = served.mapNotNull { c -> games[c.defaultTag].orEmpty().mapNotNull { named(name, it) }.maxOrNull()?.let { c to it } }
        val most = hits.maxOfOrNull { it.second }
        hits.singleOrNull { it.second == most }?.let { return it.first.defaultTag }
        val byExtension = served.singleOrNull { c -> c.extensions.any { name.contains(".$it.", ignoreCase = true) } }
        return (byExtension ?: CoreRegistry.consoleOf(tag) ?: served.first()).defaultTag
    }

    /** How many characters of [name] are the game [rom]'s name (its full file name, else its stem, as [GameRename.renamed]); null: not its file. */
    private fun named(name: String, rom: String): Int? {
        if (name == rom || name.startsWith("$rom.")) return rom.length
        val stem = minarchStem(rom)
        return stem.length.takeIf { name == stem || name.startsWith("$stem.") }
    }

    /**
     * The games the pictures and markers of `.minui/<tag>/` ([names]) are of, by console, for a [tag] several consoles
     * shared; empty for any other. Their names hold the ROM's extension, which a state named as RetroArch names it
     * does not: they place such a state when the library does not list its game (the home's card out at the last scan,
     * a reinstall), and it then lands beside its own marker.
     */
    fun gamesOfMarkers(tag: String, names: List<String>): Map<String, Set<String>> {
        val t = tag.uppercase()
        if (t !in CoreRegistry.SHARED_HANDHELD_TAGS) return emptyMap()
        val served = served(t)
        val out = HashMap<String, MutableSet<String>>()
        for (name in names) {
            val rom = MARKER.matchEntire(name)?.groupValues?.get(1) ?: continue
            val console = served.singleOrNull { c -> c.extensions.any { rom.endsWith(".$it", ignoreCase = true) } } ?: continue
            out.getOrPut(console.defaultTag) { HashSet() } += rom
        }
        return out
    }

    /** `<rom>.txt` (the last-used slot) or `<rom>.<slot>.bmp` (a slot's picture). */
    private val MARKER = Regex("""(.+?)(?:\.\d+\.bmp|\.txt)""")
}
