package com.nxredux.mobile.ui.games

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame

/** [nxLitness]'s rule: no animation until the tile's lit state first changes; then one, from where the tile was. */
class LitnessTest {
    @Test fun noAnimationWhileLitStaysAtItsStart() {
        for (start in listOf(true, false)) {
            val held = Litness(start)
            assertNull(held.animationFor(start))
            assertNull(held.animationFor(start))
            assertEquals(if (start) 1f else 0f, held.eased())
        }
    }

    @Test fun theEaseStartsFromTheHeldValue() {
        val wasLit = Litness(start = true)
        assertEquals(1f, assertNotNull(wasLit.animationFor(false)).value)
        val wasNot = Litness(start = false)
        assertEquals(0f, assertNotNull(wasNot.animationFor(true)).value)
        assertEquals(0f, wasNot.eased())   // read through the animation now
    }

    // Lit, then back before the ease ends: the same animation, so the next ease goes on from its value.
    @Test fun anEaseTurnedBackKeepsItsAnimation() {
        val held = Litness(start = false)
        val ease = held.animationFor(true)
        assertSame(ease, held.animationFor(false))
        assertSame(ease, held.animationFor(true))
    }
}
