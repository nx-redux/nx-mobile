package com.nxredux.mobile.ui.games

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CutOutAspectCacheTest {
    // The cache keeps the newest [max] shapes: the oldest measured goes first, and measuring one again makes it newest.
    @Test fun keeps_the_newest_up_to_its_bound() {
        val c = CutOutAspectCache(max = 3)
        for (i in 0 until 3) c.put("r$i", 1f + i)
        c.put("r0", 1f)   // measured again: now the newest
        c.put("r3", 4f)
        assertEquals(3, c.size)
        assertNull(c["r1"])
        assertEquals(1f, c["r0"])
        assertEquals(4f, c["r3"])
        for (i in 10 until 100) c.put("r$i", 1f)
        assertEquals(3, c.size)
    }

    // Only a new or changed shape needs writing; a broken one is never kept.
    @Test fun reports_changes_and_skips_bad_shapes() {
        val c = CutOutAspectCache()
        assertTrue(c.put("a", 0.8f))
        assertFalse(c.put("a", 0.8f))
        assertTrue(c.put("a", 0.9f))
        assertFalse(c.put("b", 0f))
        assertFalse(c.put("b", Float.NaN))
        assertFalse(c.put("b", Float.POSITIVE_INFINITY))
        assertFalse(c.put("x\ny", 1f))
        assertEquals(1, c.size)
    }

    // The file round-trips (refs with spaces kept whole); broken lines are skipped; shapes measured before the file
    // was read are newer and win; a file longer than the bound keeps its newest lines.
    @Test fun file_round_trip_and_merge() {
        val a = CutOutAspectCache()
        a.put("/roms/My Game (USA).png?v=12", 0.75f)
        a.put("b?v=3", 2.5f)
        val b = CutOutAspectCache()
        b.put("b?v=3", 1.5f)
        b.load(a.encode() + "junk\n0.5\nnot-a-number ref\n")
        assertEquals(0.75f, b["/roms/My Game (USA).png?v=12"])
        assertEquals(1.5f, b["b?v=3"])
        assertEquals(2, b.size)
        val small = CutOutAspectCache(max = 2)
        small.load((0 until 5).joinToString("") { "1.0 r$it\n" })
        assertEquals(2, small.size)
        assertNull(small["r2"])
        assertEquals(1f, small["r4"])
    }
}
