package com.nxredux.mobile.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PictureMemoryTest {
    private val mb = 1L shl 20

    @Test fun a_normal_device_caps_the_picture_cache_at_twenty_megabytes_whatever_its_memory_class() {
        assertEquals(20 * mb, pictureCacheBytes(lowRam = false, memoryClassMb = 256))
        assertEquals(20 * mb, pictureCacheBytes(lowRam = false, memoryClassMb = 512))
    }

    @Test fun a_low_ram_device_caps_it_at_twelve() {
        assertEquals(12 * mb, pictureCacheBytes(lowRam = true, memoryClassMb = 256))
    }

    @Test fun a_small_memory_class_keeps_the_cache_under_its_platform_share() {
        // 64 MB: a fifth is 12.8 MB, under the 20 MB cap; low-RAM, 15% of 48 MB is 7.2 MB, under 12.
        assertEquals(64 * mb / 5, pictureCacheBytes(lowRam = false, memoryClassMb = 64))
        assertEquals(48 * mb * 15 / 100, pictureCacheBytes(lowRam = true, memoryClassMb = 48))
    }

    @Test fun an_unknown_memory_class_takes_the_cap() {
        assertEquals(20 * mb, pictureCacheBytes(lowRam = false, memoryClassMb = 0))
    }

    @Test fun release_all_calls_every_registered_holder() {
        val set = PictureHolderSet()
        val released = mutableListOf<String>()
        set.register("a") { released += "a" }
        set.register("b") { released += "b" }
        set.releaseAll()
        assertEquals(setOf("a", "b"), released.toSet())
    }

    // A layout switch lets go of one holder; the others (pictures still on screen) keep theirs.
    @Test fun release_calls_only_the_named_holder() {
        val set = PictureHolderSet()
        val released = mutableListOf<String>()
        set.register("a") { released += "a" }
        set.register("b") { released += "b" }
        assertTrue(set.release("a"))
        assertEquals(listOf("a"), released)
    }

    @Test fun a_named_holder_that_throws_is_reported_not_rethrown() {
        val set = PictureHolderSet()
        val boom = IllegalStateException("boom")
        set.register("a") { throw boom }
        val reported = mutableListOf<Pair<String, Throwable>>()
        assertTrue(set.release("a") { name, e -> reported += name to e })
        assertEquals(listOf<Pair<String, Throwable>>("a" to boom), reported)
    }

    @Test fun releasing_a_name_never_registered_does_nothing() {
        val set = PictureHolderSet()
        var called = false
        set.register("a") { called = true }
        assertTrue(!set.release("b"))
        assertTrue(!called)
    }

    @Test fun registering_a_name_again_replaces_its_holder() {
        val set = PictureHolderSet()
        val released = mutableListOf<String>()
        set.register("a") { released += "old" }
        set.register("a") { released += "new" }
        set.releaseAll()
        assertEquals(listOf("new"), released)
    }

    @Test fun an_unregistered_holder_is_not_called() {
        val set = PictureHolderSet()
        var called = false
        set.register("a") { called = true }
        set.unregister("a")
        set.releaseAll()
        assertTrue(!called)
    }

    // A holder leaving takes only its own entry: a newer holder registered under its name stays.
    @Test fun unregistering_an_old_holder_keeps_the_newer_one_under_its_name() {
        val set = PictureHolderSet()
        val released = mutableListOf<String>()
        val old: () -> Unit = { released += "old" }
        set.register("a", old)
        set.register("a") { released += "new" }
        set.unregister("a", old)
        set.releaseAll()
        assertEquals(listOf("new"), released)
    }

    @Test fun a_holder_unregisters_its_own_entry() {
        val set = PictureHolderSet()
        var called = false
        val own: () -> Unit = { called = true }
        set.register("a", own)
        set.unregister("a", own)
        set.releaseAll()
        assertTrue(!called)
    }

    @Test fun a_holder_that_throws_does_not_stop_the_others_and_is_reported() {
        val set = PictureHolderSet()
        val released = mutableListOf<String>()
        val failed = mutableListOf<String>()
        set.register("a") { released += "a" }
        set.register("bad") { error("boom") }
        set.register("c") { released += "c" }
        set.releaseAll { name, _ -> failed += name }
        assertEquals(setOf("a", "c"), released.toSet())
        assertEquals(listOf("bad"), failed)
    }

    @Test fun a_holder_may_register_or_unregister_while_the_set_is_releasing() {
        val set = PictureHolderSet()
        val released = mutableListOf<String>()
        set.register("a") {
            released += "a"
            set.unregister("b")
            set.register("late") { released += "late" }
        }
        set.register("b") { released += "b" }
        set.releaseAll()
        // The first pass runs the holders registered when it began, b included; the change lands for the next pass.
        assertEquals(setOf("a", "b"), released.toSet())
        released.clear()
        set.releaseAll()
        assertEquals(setOf("a", "late"), released.toSet())
    }

    @Test fun trim_releases_only_once_every_screen_is_hidden() {
        val set = PictureHolderSet()
        var count = 0
        set.register("a") { count++ }
        set.onTrim(TRIM_RUNNING_MODERATE)
        set.onTrim(TRIM_RUNNING_LOW)
        set.onTrim(TRIM_RUNNING_CRITICAL)
        assertEquals(0, count)
        set.onTrim(TRIM_UI_HIDDEN)
        set.onTrim(TRIM_BACKGROUND)
        assertEquals(2, count)
    }

    @Test fun trim_says_whether_it_released() {
        val set = PictureHolderSet()
        assertEquals(false, set.onTrim(TRIM_RUNNING_CRITICAL))
        assertEquals(true, set.onTrim(TRIM_UI_HIDDEN))
    }

    private companion object {
        // The platform's trim levels (ComponentCallbacks2), as the system sends them.
        const val TRIM_RUNNING_MODERATE = 5
        const val TRIM_RUNNING_LOW = 10
        const val TRIM_RUNNING_CRITICAL = 15
        const val TRIM_UI_HIDDEN = 20
        const val TRIM_BACKGROUND = 40
    }
}
