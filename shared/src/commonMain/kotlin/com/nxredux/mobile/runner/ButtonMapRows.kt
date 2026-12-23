package com.nxredux.mobile.runner

import com.nxredux.mobile.shortcuts.ConsoleHotkeys
import com.nxredux.mobile.shortcuts.KeyLabels
import com.nxredux.mobile.shortcuts.ShortcutBinding
import com.nxredux.mobile.ui.pad.NxButton
import com.nxredux.mobile.ui.pad.PadProfile

/**
 * One Button Mapping row: the job of [job]'s key, named as the console names it. [locked]: a key the console keeps
 * ([ButtonMap.locked]), shown with what it does but not rebound.
 */
data class MapRow(val job: MapKey, val label: String, val locked: Boolean = false)

/**
 * A built-in control the Button Mapping page lists, not rebound: [label] what it does, [binding] its keys, or [fixed] a
 * control the mapping never moves (the N64's right stick).
 */
data class MapCombo(val label: String, val binding: ShortcutBinding?, val fixed: String? = null) {
    /** Its keys as pressed under [map]: a pad key in it is the physical key doing that key's job, as the hotkeys read it. */
    fun keys(map: ButtonMap): String {
        if (binding == null) return fixed.orEmpty()
        val key = MapKey.ofKeyCode(binding.keyCode)?.let { map.keyFor(it).label } ?: KeyLabels.label(ShortcutBinding(null, binding.keyCode))
        val modifier = binding.modifier ?: return key
        return "${KeyLabels.label(ShortcutBinding(null, modifier))} + $key"
    }
}

/**
 * The rows a console's Button Mapping page lists: each key whose job the console's pad draws, labelled as the pad labels
 * the button that key reaches ([PhysicalKeys.toRunner], then [PadProfile]), then the hotkeys a key reaches although the
 * pad leaves its button out. A key that does nothing on the console has no row. Hotkeys and analog triggers are
 * [MapRow.locked]; the built-in combos are listed after the rows ([combos]).
 */
object ButtonMapRows {
    /** N64 buttons by name, as [N64Input] reads each key, in the page's order: the four C buttons together. */
    private val N64_NAMES = linkedMapOf(
        NxButton.A to "A", NxButton.B to "B", NxButton.C_UP to "C-Up", NxButton.Y to "C-Down", NxButton.X to "C-Left",
        NxButton.C_RIGHT to "C-Right", NxButton.L1 to "L", NxButton.R1 to "R", NxButton.L2 to "Z",
    )

    /**
     * The consoles whose pad has stick clicks the core reads: the DualShocks and the Wii U GamePad. Other cores that
     * read the sticks (PSP, N64, Dreamcast, GameCube) have no clicks to read.
     */
    private val STICK_CLICK_TAGS = setOf("PS", "PSX", "PS2", "WIIU")

    /** Jobs a key reaches outside the drawn pad: the DS's and 3DS's hotkeys and the Wii's stick clicks. */
    fun hotkeys(tag: String): Map<MapKey, String> = when (tag.trim().uppercase()) {
        // NdsHotkeys: L2 and L3 swap the screens, R2 toggles stylus mode, R3 touches at the pen.
        "NDS" -> mapOf(MapKey.L2 to "Swap screens", MapKey.R2 to "Stylus", MapKey.L3 to "Swap screens 2", MapKey.R3 to "Touch")
        // Azahar's swap-screens key and its touch at the right-stick cursor.
        "3DS" -> mapOf(MapKey.L3 to "Swap screens", MapKey.R3 to "Touch")
        "WII" -> mapOf(MapKey.L3 to "Recenter", MapKey.R3 to "HOME")
        else -> emptyMap()
    }

    fun rowsFor(tag: String, wiiPad: WiiPad? = null, newControls: Boolean = false): List<MapRow> {
        val t = tag.trim().uppercase()
        if (N64Input.appliesTo(t)) return N64_NAMES.map { (button, name) -> MapRow(MapKey.valueOf(button.name), name) }
        val profile = PadProfile.forTag(t, n3dsNew = newControls, wii = wiiPad)
        val hot = hotkeys(t)
        val locked = ButtonMap.locked(t)
        val pad = MapKey.PHYSICAL.filter { it !in hot }.mapNotNull { job ->
            // Every MapKey has an NxButton of the same name; toRunner only swaps among the face keys.
            val button = NxButton.valueOf(MapKey.ofKeyCode(PhysicalKeys.toRunner(t, job.keyCode))!!.name)
            when {
                // The analog triggers by the console's names (the Dreamcast's pad draws them as L2 / R2).
                ButtonMap.analogTriggers(t) && button == NxButton.L2 -> "L"
                ButtonMap.analogTriggers(t) && button == NxButton.R2 -> "R"
                button == NxButton.L3 || button == NxButton.R3 -> if (t in STICK_CLICK_TAGS) profile.label(button) else null
                profile.isHidden(button) -> null
                else -> profile.label(button)
            }?.let { MapRow(job, it, locked = job in locked) }
        }
        return pad + hot.map { (job, label) -> MapRow(job, label, locked = true) }
    }

    /**
     * [tag]'s built-in controls, shown on the page and never rebound: the N64's right stick, which gives the four C
     * buttons on every pad, then the SELECT chords ([ConsoleHotkeys.claimed]) in their order.
     */
    fun combos(tag: String): List<MapCombo> {
        val t = tag.trim().uppercase()
        val stick = if (N64Input.appliesTo(t)) listOf(MapCombo("C buttons", binding = null, fixed = "Right stick")) else emptyList()
        return stick + ConsoleHotkeys.claimed(t).filter { it.binding.modifier != null }.map { MapCombo(it.action, it.binding) }
    }
}
