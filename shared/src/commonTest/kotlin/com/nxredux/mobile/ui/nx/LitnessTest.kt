package com.nxredux.mobile.ui.nx

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** [nxLitness]'s start: a tile reads its first state's colour, with no animation held until [Litness.anim] is set. */
class LitnessTest {
    @Test fun aTileComposedLitStartsAtFullColourWithNoAnimation() {
        val held = Litness(start = true)
        assertNull(held.anim)
        assertEquals(1f, held.still())
        assertEquals(1f, held.eased())
    }

    @Test fun aTileComposedUnlitStartsGreyWithNoAnimation() {
        val held = Litness(start = false)
        assertNull(held.anim)
        assertEquals(0f, held.still())
        assertEquals(0f, held.eased())
    }
}
