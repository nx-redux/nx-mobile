package com.nxredux.mobile.skin

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** The skin with no touch shortcut set ([withoutEmptyStrip]): no strip band, the screen in the middle of the frame's opening. */
class SkinStripFreeTest {
    private val carbon = skinPack()
    private val free = carbon.withoutEmptyStrip()

    private fun gba(pack: SkinPackManifest, w: Int, h: Int) =
        assertNotNull(SkinChoice.place(pack, w, h, 420, tablet = false, ds = false, picture = 240f to 160f, variant = SkinVariant.GBA))

    @Test
    fun the_screen_takes_the_band_and_nothing_else_moves() {
        for ((w, h) in listOf(1080 to 2520, 2520 to 1080)) {
            val with = gba(carbon, w, h)
            val without = gba(free, w, h)
            val f = assertNotNull(with.spec.frame?.strip?.let { with.spec.frame }, "$w x $h has a strip")
            assertEquals(with.spec.id, without.spec.id, "the same layout")
            assertTrue(without.controls.none { it.spec.id.startsWith("TOUCH_") }, "no strip slots")
            assertTrue(without.pieces.none { it.strip })
            assertEquals(with.pieces.filter { it.piece >= 0 }, without.pieces.filter { it.piece >= 0 }, "the pad as it was")
            fun outline(p: SkinPlacement) = p.pieces.filter { it.piece < 0 && !it.strip }.let { fs ->
                listOf(fs.minOf { it.dst.x }, fs.minOf { it.dst.y }, fs.maxOf { it.dst.x + it.dst.width }, fs.maxOf { it.dst.y + it.dst.height })
            }
            assertEquals(outline(with), outline(without), "the frame where it was")
            assertEquals(with.controls.filter { !it.spec.id.startsWith("TOUCH_") }, without.controls)
            val a = with.glass(GlassScreen.PICTURE)!!.rect
            val b = without.glass(GlassScreen.PICTURE)!!.rect
            assertEquals(a.y, b.y, 0.01f, "top kept")
            val band = (f.h - f.glass.y - f.glass.h - f.hole[3]) * with.k
            assertEquals(a.height + band, b.height, 0.01f, "down to the opening's bottom")
        }
    }

    @Test
    fun only_one_screen_frame_strips_go() {
        var seen = 0
        for ((old, new) in carbon.layouts.zip(free.layouts)) {
            val f = old.frame
            when {
                f?.strip == null || old.variant.swapInStrip -> assertSame(old, new, old.id)
                else -> {
                    seen++
                    val g = new.frame!!.glass
                    assertEquals(null, new.frame.strip, old.id)
                    assertEquals(f.hole[1], g.y, old.id)
                    assertEquals(f.hole[3], f.h - g.y - g.h, "${old.id}: border below as above")
                }
            }
        }
        assertTrue(seen > 100, "$seen layouts")
    }
}
