package com.nxredux.mobile.netplay

import com.nxredux.mobile.runner.CoreDescriptor
import com.nxredux.mobile.runner.CoreRegistry
import com.nxredux.mobile.runner.PadMap
import com.nxredux.mobile.runner.SegaPad
import com.nxredux.mobile.runner.SegaPadType

/**
 * The controller a netplay session gives the core on ports 0-1, the same one the handheld plugs in for that core, so a game
 * that probes the pad takes the same path on both devices (a 6-button probe against a 3-button pad desyncs). The core
 * options of a session are [NetplayCoreOptions].
 * Single player never reads this: it keeps Controls → Controller Type ([SegaPadType]). Nor does a Mega Drive / Sega CD /
 * 32X session whose two sides both sent their Controller Type: both play the host's through that same path ([forSession]).
 *
 * The handheld's side is nx-redux `workspace/all/minarch/ma_config_netplay.c` (Config_forceNetplayPads):
 * - picodrive: its 3-button pad.
 * - genesis_plus_gx: RETRO_DEVICE_JOYPAD, the core's auto pad (2B/3B/6B from the cart header).
 * - PlayStation: the DualShock, whose id is each core's own.
 * - N64: the standard pad.
 * - snes9x, supafaust, fceumm, fbneo: null, the launch is unchanged (the core's own standard pad).
 */
object NetplayPads {
    /** [ports]: port -> libretro device; [pad]: what the on-screen pad draws (null = the header's). */
    data class Pad(val ports: Map<Int, Int>, val pad: SegaPad?)

    private fun both(device: Int, pad: SegaPad? = null) = Pad(mapOf(0 to device, 1 to device), pad)

    private val PICODRIVE_3B = both(SegaPadType.MDPAD_3B, SegaPad.THREE)
    private val GPGX_AUTO = both(CoreDescriptor.JOYPAD)
    private val PLAYSTATION = mapOf(
        "pcsx_rearmed" to both(CoreDescriptor.PS_DUALSHOCK),
        "swanstation" to both(CoreDescriptor.SWANSTATION_DUALSHOCK),
    )

    /** tag -> core -> pad. */
    private val table: Map<String, Map<String, Pad>> = mapOf(
        "MD" to mapOf(SegaPadType.PICODRIVE to PICODRIVE_3B, SegaPadType.GPGX to GPGX_AUTO),
        "SEGACD" to mapOf(SegaPadType.PICODRIVE to PICODRIVE_3B, SegaPadType.GPGX to GPGX_AUTO),
        "32X" to mapOf(SegaPadType.PICODRIVE to PICODRIVE_3B),
        "SMS" to mapOf(SegaPadType.PICODRIVE to PICODRIVE_3B, SegaPadType.GPGX to GPGX_AUTO),
        "GG" to mapOf(SegaPadType.PICODRIVE to PICODRIVE_3B, SegaPadType.GPGX to GPGX_AUTO),
        "SG1000" to mapOf(SegaPadType.PICODRIVE to PICODRIVE_3B, SegaPadType.GPGX to GPGX_AUTO),
        "GPGX" to mapOf(SegaPadType.GPGX to GPGX_AUTO, SegaPadType.PICODRIVE to PICODRIVE_3B),
        "N64" to mapOf("mupen64plus_next" to both(CoreDescriptor.JOYPAD)),
        "PS" to PLAYSTATION,
        "PSX" to PLAYSTATION,
    )

    /**
     * The session's pad for [tag] run on [core]; null = nothing to force (the launch's own ports stand). A GPGX_<X> tag
     * reads <X>'s row ([CoreRegistry.baseTag]). [hostPad]: the host's Controller Type both sides play on a Sega pad tag
     * ([PadMap.isSegaPadTag]); the launch's Controller Type path then sets the ports, except genesis_plus_gx on Auto,
     * which still gets the joypad on ports 0-1 here.
     */
    fun forSession(tag: String, core: String?, hostPad: String? = null): Pad? {
        if (hostPad != null && PadMap.isSegaPadTag(tag)) return GPGX_AUTO.takeIf { core == SegaPadType.GPGX && hostPad == SegaPadType.AUTO }
        return core?.let { table[CoreRegistry.baseTag(tag)]?.get(it) }
    }
}
