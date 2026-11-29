package com.nxredux.mobile.cheats

import com.nxredux.mobile.options.ConfigSource
import com.nxredux.mobile.options.FrontendOptions

/**
 * A named group in the running game's patch files (PS2 groups, Dolphin's `[OnFrame]` patches). [bootOnly]: some of its lines only
 * apply when the game boots. [defaultOn]: the core lists it as on until the player chooses.
 */
data class Ps2PatchGroup(val name: String, val bootOnly: Boolean, val defaultOn: Boolean = false)

/** The core's list file: the running game's [crc] and its [groups]. */
data class Ps2PatchList(val crc: String, val groups: List<Ps2PatchGroup>)

/**
 * The Patches tab's data (PS2; Dolphin lists its `[OnFrame]` patches the same way, [DolphinPatches]). The core lists the game's named patch groups in [LIST_FILE] beside the game's memory card
 * once it knows the game's CRC (cores/patches/armsx2/0012) and takes `patch:<name>` codes through the cheat calls.
 */
object Ps2Patches {
    const val LIST_FILE = "nx-patches.txt"
    const val WIDESCREEN = "Widescreen 16:9"
    const val NO_INTERLACING = "No-Interlacing"
    const val CODE_PREFIX = "patch:"
    const val WIDESCREEN_OPTION = "armsx2_widescreen_patches"
    const val NO_INTERLACING_OPTION = "armsx2_no_interlacing_patches"
    /** The core options the Patches tab replaced: locked off, their stored values kept ([initialEnabled]). */
    val RETIRED_OPTIONS = setOf(WIDESCREEN_OPTION, NO_INTERLACING_OPTION)

    /** The core's card folder is `<saves>/<title of the file it opens>`: an archive's unpacked [innerName], else [romFileName]. */
    fun listPath(savesDir: String, romFileName: String, innerName: String? = null): String =
        "$savesDir/${(innerName ?: romFileName).substringBeforeLast('.')}/$LIST_FILE"

    /** A save's running values without the retired options: their stored lines stay as written ([initialEnabled]'s default). */
    fun withoutRetired(running: List<Pair<String, String>>): List<Pair<String, String>> = running.filter { it.first !in RETIRED_OPTIONS }

    /** A list file, or null when it is not one (the core writes the `crc=` line first, groups or not). */
    fun parseList(text: String): Ps2PatchList? {
        val lines = text.lines()
        val crc = lines.firstOrNull()?.takeIf { it.startsWith("crc=") }?.removePrefix("crc=")?.trim() ?: return null
        return Ps2PatchList(crc, lines.drop(1).mapNotNull { line ->
            val tab = line.indexOf('\t')
            if (tab < 0) return@mapNotNull null
            val name = line.substring(tab + 1)
            if (name.isEmpty()) return@mapNotNull null
            val flags = line.substring(0, tab).split(',')
            Ps2PatchGroup(name, bootOnly = "boot" in flags, defaultOn = "on" in flags)
        })
    }

    /** The groups in a list file ([parseList]). */
    fun parse(text: String): List<Ps2PatchGroup>? = parseList(text)?.groups

    /** What turns one group on or off in the core: the switch sends this alone, so no other group's lines run again. */
    fun code(name: String): String = CODE_PREFIX + name

    /**
     * How long until the list file is looked at again. It is watched all session: the first list comes once the game's
     * own code starts (minutes on a slow disc boot), and a disc change or a second program rewrites it.
     */
    fun pollDelayMs(listed: Boolean): Long = if (listed) 5_000L else 2_000L

    /**
     * The game's saved choice; without one, the retired Widescreen / No-Interlacing options' stored values
     * ([rawCoreValues], read before the resolve drops the now-locked keys) stay a default.
     */
    fun initialEnabled(saved: List<String>?, rawCoreValues: Map<String, String>?): Set<String> {
        if (saved != null) return saved.toSet()
        return buildSet {
            if (rawCoreValues?.get(WIDESCREEN_OPTION) == "enabled") add(WIDESCREEN)
            if (rawCoreValues?.get(NO_INTERLACING_OPTION) == "enabled") add(NO_INTERLACING)
        }
    }

    /**
     * The retired options' stored values, a game file overriding only the lines it has. Unlike the resolve, which uses
     * one file or the other: a game file without these lines should still get the console's "on".
     */
    fun layered(console: Map<String, String>?, game: Map<String, String>?): Map<String, String>? =
        if (console == null && game == null) null else console.orEmpty() + game.orEmpty()

    /** The saved set, only from the game file (a console file never carries it). */
    fun savedFrom(values: Map<String, String>, source: ConfigSource): List<String>? =
        if (source == ConfigSource.GAME) values[FrontendOptions.PATCHES]?.let(CheatSet::decode) else null
}

/**
 * The running game's patch switches. [groups]: null until the core has listed them. [sessionOn]: on at some point since
 * the last boot, so its writes may still be in memory. [bootPending]: boot-only groups turned on since then. [crc]: the
 * listed game's. [explicit]: the choice is the player's (or saved); when false, the list's [Ps2PatchGroup.defaultOn]s
 * decide, with Dolphin's saved changes on top. [resetNotes]: whether rows say a Reset is needed (a core that applies them
 * live has none).
 *
 * Dolphin ([savesChanges]) saves only the player's changes from its [defaults], so a default-on fix a later Dolphin adds
 * or renames still comes on: the names turned on, and the default-on ones turned off ([savedOff], saved with
 * [OFF_PREFIX]). [defaults] are the session's first list: the core starts with none of the app's states, while later
 * lists show what the app sent.
 */
data class Ps2PatchSet(
    val groups: List<Ps2PatchGroup>?,
    val enabled: Set<String>,
    val sessionOn: Set<String>,
    val bootPending: Set<String>,
    val crc: String? = null,
    val explicit: Boolean = true,
    val resetNotes: Boolean = true,
    val savesChanges: Boolean = false,
    val defaults: Set<String>? = null,
    val savedOff: Set<String> = emptySet(),
) {
    /**
     * The core's [list]. Another game than the one listed (a disc change, a second program) booted with what is on: its
     * notes start over, and the names it shares stay on.
     */
    fun withList(list: Ps2PatchList): Ps2PatchSet {
        val booted = groups != null && crc != null && list.crc != crc
        val listDefaults = list.groups.filter { it.defaultOn }.map { it.name }.toSet()
        val listed = (if (booted) copy(sessionOn = enabled, bootPending = emptySet()) else this).withGroups(list.groups)
        // A name sent before the list may already show as on, so it is not taken as a default: it stays saved as on.
        val next = listed.copy(crc = list.crc, defaults = defaults ?: (listDefaults - listed.enabled).takeIf { savesChanges })
        if (explicit) return next
        val wanted = listDefaults + next.enabled - next.savedOff
        return next.copy(enabled = wanted, sessionOn = wanted, explicit = true)
    }

    /** Saved names come back normalised ([CheatSet.normalise]): they are matched to the listed names that way. */
    fun withGroups(groups: List<Ps2PatchGroup>): Ps2PatchSet {
        val listed = groups.associateBy { CheatSet.normalise(it.name) }
        fun canon(names: Set<String>) = names.map { listed[CheatSet.normalise(it)]?.name ?: it }.toSet()
        return copy(groups = groups, enabled = canon(enabled), sessionOn = canon(sessionOn), savedOff = canon(savedOff))
    }

    fun isOn(name: String): Boolean = name in enabled

    fun toggle(name: String, on: Boolean): Ps2PatchSet =
        if (on) {
            val boot = groups?.any { it.name == name && it.bootOnly } == true
            copy(enabled = enabled + name, sessionOn = sessionOn + name, bootPending = if (boot) bootPending + name else bootPending, explicit = true)
        } else {
            copy(enabled = enabled - name, bootPending = bootPending - name, explicit = true)
        }

    fun afterReset(): Ps2PatchSet = copy(sessionOn = enabled, bootPending = emptySet())

    fun note(name: String): String = when {
        !resetNotes -> ""
        name in bootPending -> TAKES_EFFECT
        name !in enabled && name in sessionOn -> FULLY_OFF
        else -> ""
    }

    fun needsReset(): Boolean = groups.orEmpty().any { note(it.name).isNotEmpty() }

    /** What the core receives; before the list is known, every enabled name (the core ignores names it does not have). */
    fun codes(): List<String> {
        val listed = groups?.map { it.name }?.toSet()
        return enabled.filter { listed == null || it in listed }.sorted().map(Ps2Patches::code)
    }

    /** Every listed group with its wanted state (Dolphin gets them all, so a default-on patch can be switched off); empty before the list. */
    fun states(): List<Pair<String, Boolean>> = groups.orEmpty().map { it.name to isOn(it.name) }

    /**
     * What Save Changes writes. Dolphin: its changes from [defaults], and null before the list, when they are not known
     * yet, so the stored line stays. A saved name today's list lacks stays saved: a later Dolphin may bring it back.
     */
    fun savedKeys(): List<String>? {
        if (!savesChanges) return enabled.map(CheatSet::normalise).sorted()
        val defaults = defaults ?: return null
        val listed = groups.orEmpty().map { it.name }.toSet()
        val off = defaults - enabled + savedOff.filter { it !in listed }
        return (enabled - defaults).map(CheatSet::normalise).sorted() + off.map { OFF_PREFIX + CheatSet.normalise(it) }.sorted()
    }

    companion object {
        const val TAKES_EFFECT = "Takes effect after Reset"
        const val FULLY_OFF = "Fully off after Reset"
        const val OFF_PREFIX = "!"
        val EMPTY = Ps2PatchSet(null, emptySet(), emptySet(), emptySet())

        fun start(enabled: Set<String>): Ps2PatchSet = Ps2PatchSet(null, enabled, enabled, emptySet())

        /**
         * Dolphin's set from its saved changes ([savedKeys]); none saved means its defaults. Until the list arrives only
         * the saved "on" names are enabled: the core already has its defaults on. No Reset notes: it applies them live.
         */
        fun dolphin(saved: List<String>?): Ps2PatchSet {
            val (off, on) = saved.orEmpty().partition { it.startsWith(OFF_PREFIX) }
            return Ps2PatchSet(null, on.toSet(), on.toSet(), emptySet(), explicit = false, resetNotes = false, savesChanges = true,
                savedOff = off.map { it.removePrefix(OFF_PREFIX) }.toSet())
        }

        /** The core's list arrived: the codes change when it renamed a saved name (normalised), so they go again. */
        fun resendAfterList(before: Ps2PatchSet, after: Ps2PatchSet): Boolean = before.codes() != after.codes()
    }
}
