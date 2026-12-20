package com.nxredux.mobile.runner

import com.nxredux.mobile.options.OverlayResolver
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** Overlays ([Overlays]): bundled sets on the private root, plus user sets in the home's `Overlays/<TAG>/`. */
class OverlaysTest {
    private val base = Files.createTempDirectory("overlays").toFile()
    private val private = File(base, "private")
    private val home = File(base, "home")
    private val roots = Overlays.Roots(private, home)

    @After fun cleanUp() { base.deleteRecursively() }

    private fun touch(root: File, rel: String) = File(File(root, Overlays.DIR), rel).apply { parentFile!!.mkdirs(); writeBytes(byteArrayOf(0)) }

    @Test fun home_overlays_are_discovered_alongside_bundled_sets_and_override_same_name() {
        touch(private, "GBA/768p/Aspect.png")
        touch(private, "GBA/768p/Native.png")
        touch(home, "GBA/Custom.png")
        touch(home, "GBA/768p/Native.png")
        touch(home, "GBA/720p/Wide.png")
        touch(home, "GBA/._hidden.png")
        touch(home, "GBA/readme.txt")

        val sets = Overlays.sets(roots, "GBA")
        assertEquals(listOf("Aspect.png", "Custom.png", "Native.png", "Wide.png"), OverlayResolver.names(sets))

        val aspect = OverlayResolver.resolve("GBA", sets, "Aspect.png", wide = false)!!
        assertEquals(File(private, "Overlays/GBA/768p/Aspect.png"), Overlays.file(roots, aspect))

        val native = OverlayResolver.resolve("GBA", sets, "Native.png", wide = false)!!
        assertEquals(File(home, "Overlays/GBA/768p/Native.png"), Overlays.file(roots, native))

        val custom = OverlayResolver.resolve("GBA", sets, "Custom.png", wide = true)!!
        assertEquals(File(home, "Overlays/GBA/Custom.png"), Overlays.file(roots, custom))
    }

    @Test fun private_only_roots_skip_user_lookup() {
        touch(private, "GBA/768p/Aspect.png")
        assertEquals(Overlays.Roots(private, null), Overlays.Roots.of(private, private))
        assertEquals(Overlays.Roots(private, home), Overlays.Roots.of(private, home))
        val userOnly = OverlayResolver.resolve("GBA", Overlays.sets(roots.copy(user = home), "GBA").copy(userFlat = listOf("Custom.png")), "Custom.png", wide = false)!!
        assertNull(Overlays.file(Overlays.Roots(private, null), userOnly))
    }

    @Test fun setsForName_checks_only_the_requested_overlay_across_both_roots() {
        touch(private, "GBA/768p/Aspect.png")
        touch(private, "GBA/768p/Native.png")
        touch(home, "GBA/720p/Native.png")
        touch(home, "GBA/Custom.png")

        val sets = Overlays.setsForName(roots, "GBA", "Native.png")
        assertEquals(listOf("Native.png"), OverlayResolver.names(sets))
        assertEquals(listOf("Native.png"), sets.p768)
        assertEquals(listOf("Native.png"), sets.userP720)
        assertEquals(emptyList<String>(), sets.userFlat)
    }
}
