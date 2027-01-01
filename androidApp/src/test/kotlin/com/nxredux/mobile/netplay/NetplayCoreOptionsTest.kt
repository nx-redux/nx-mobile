package com.nxredux.mobile.netplay

import com.nxredux.mobile.runner.AssetCoreOptionSource
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NetplayCoreOptionsTest {
    /** Keys a core lists only for the games that support them, so the bundled table lacks them. */
    private val PER_GAME_KEYS = setOf("fbneo-hiscores")

    /** A key or value the core does not have would be ignored without a word, and that side would run on its default. */
    @Test fun every_fixed_option_is_one_the_bundled_core_has() {
        val assets = File("src/main/assets")
        val source = AssetCoreOptionSource { File(assets, it).inputStream() }
        val cores = listOf("mupen64plus_next", "pcsx_rearmed", "swanstation", "snes9x", "mednafen_supafaust", "fceumm", "picodrive", "genesis_plus_gx", "fbneo")
        for (core in cores) for (role in NetplayRole.entries) {
            val fixed = NetplayCoreOptions.fixed(core, role)
            assertTrue(core, fixed.isNotEmpty())
            val known = source.table(core)!!.options.associate { it.key to it.values }
            assertEquals(core, emptyMap<String, String>(), fixed.filterNot { (k, v) -> k in PER_GAME_KEYS || v in known[k].orEmpty() })
        }
    }

    @Test fun an_arcade_session_never_writes_one_sides_high_scores_into_the_game() {
        for (role in NetplayRole.entries) assertEquals("disabled", NetplayCoreOptions.fixed("fbneo", role)["fbneo-hiscores"])
    }

    @Test fun only_the_joiner_reads_sega_cd_saves_per_region() {
        val key = "genesis_plus_gx_system_bram"
        val stored = mapOf(key to "per game")
        assertEquals("per game", NetplayCoreOptions.apply("genesis_plus_gx", NetplayRole.HOST, stored)[key])
        assertEquals("per bios", NetplayCoreOptions.apply("genesis_plus_gx", NetplayRole.CLIENT, stored)[key])
    }

    @Test fun a_session_replaces_the_players_values_and_drops_the_per_game_ones() {
        val stored = mapOf("fbneo-cpu-speed-adjust" to "200%", "fbneo-dipswitch-mslug-Difficulty" to "Hard", "fbneo-cheat-0-mslug" to "1", "fbneo-vertical-mode" to "enabled")
        val fixed = NetplayCoreOptions.fixed("fbneo", NetplayRole.HOST)
        assertEquals(fixed + ("fbneo-vertical-mode" to "enabled"), NetplayCoreOptions.apply("fbneo", NetplayRole.HOST, stored))
        // what a save leaves as the player had it
        assertEquals(fixed.keys + "fbneo-dipswitch-mslug-Difficulty" + "fbneo-cheat-0-mslug", NetplayCoreOptions.unsaved("fbneo", NetplayRole.HOST, stored))
    }

    @Test fun a_link_core_keeps_every_option() {
        val stored = mapOf("gambatte_gb_colorization" to "GBC")
        assertEquals(stored, NetplayCoreOptions.apply("gambatte", NetplayRole.HOST, stored))
        assertEquals(emptySet<String>(), NetplayCoreOptions.unsaved("gambatte", NetplayRole.HOST, stored))
    }
}
