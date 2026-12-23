package com.nxredux.mobile.ui.theme

import androidx.compose.animation.core.LinearEasing
import kotlin.test.Test
import kotlin.test.assertEquals

/** The steps' order and what each function gives ([NxMotion]). */
class NxMotionTest {
    @Test fun the_steps_go_from_the_smallest_move_to_the_largest() {
        val steps = listOf(NxMotion.QUICK, NxMotion.GLIDE, NxMotion.SETTLE, NxMotion.TRAVEL, NxMotion.FOLLOW)
        assertEquals(steps.sorted().distinct(), steps)
    }

    @Test fun every_move_is_its_step_on_the_menu_easing() {
        val specs = listOf(
            NxMotion.QUICK to NxMotion.quick<Float>(), NxMotion.GLIDE to NxMotion.glide(), NxMotion.SETTLE to NxMotion.settle(),
            NxMotion.TRAVEL to NxMotion.travel(), NxMotion.FOLLOW to NxMotion.follow(),
        )
        for ((ms, spec) in specs) {
            assertEquals(ms, spec.durationMillis)
            assertEquals(NxMenuEasing, spec.easing)
            assertEquals(0, spec.delay)
        }
    }

    @Test fun a_fade_is_linear() {
        assertEquals(LinearEasing, NxMotion.fade<Float>().easing)
    }
}
