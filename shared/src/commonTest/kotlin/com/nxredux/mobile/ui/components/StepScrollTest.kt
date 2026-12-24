package com.nxredux.mobile.ui.components

import androidx.compose.foundation.ScrollState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import com.nxredux.mobile.ui.pad.NxButton

/**
 * A step scroll's running target ([stepScrollTarget]): presses add up, and the target stays within the scroll; the
 * Scroll hint ([scrollHintTarget]) steps down from the same target, and back to the top at the end.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class StepScrollTest {
    @Test fun presses_add_up_from_the_running_target() {
        var t = stepScrollTarget(0, 1, 72f, 1000)
        t = stepScrollTarget(t, 1, 72f, 1000)
        t = stepScrollTarget(t, 1, 72f, 1000)
        assertEquals(216, t)
        assertEquals(144, stepScrollTarget(t, -1, 72f, 1000))
    }

    @Test fun the_target_stays_within_the_scroll() {
        assertEquals(1000, stepScrollTarget(980, 1, 72f, 1000))
        assertEquals(0, stepScrollTarget(30, -1, 72f, 1000))
        assertEquals(0, stepScrollTarget(0, 1, 72f, 0))
    }

    @Test fun the_scroll_hint_steps_from_the_running_target() {
        // a press already heading for 144: the hint goes on from there, not from where the animation is
        assertEquals(216, scrollHintTarget(144, 72f, 1000))
        assertEquals(1000, scrollHintTarget(980, 72f, 1000))
    }

    @Test fun the_scroll_hint_wraps_to_the_top_at_the_end() {
        assertEquals(0, scrollHintTarget(1000, 72f, 1000))
        assertEquals(0, scrollHintTarget(0, 72f, 0))
    }

    // The hint is there only while the text scrolls; the bar's pad order then puts the d-pad before B and A.
    @Test fun the_scroll_hint_leads_the_hints_only_while_the_text_scrolls() {
        val back = listOf(Hint(NxButton.B, "Back"), Hint(NxButton.A, "Open"))
        assertEquals(back, back.withScrollHint(false))
        assertEquals(listOf("Scroll", "Back", "Open"), back.withScrollHint(true).inPadOrder().map { it.label })
        assertEquals(NxButton.DOWN, back.withScrollHint(true).first().button)
    }

    @Test fun a_text_not_laid_out_yet_does_not_say_scroll() = runTest {
        assertFalse(StepScroll(ScrollState(0), backgroundScope, 72f).canScroll)
    }

    @Test fun up_and_down_are_steps_and_every_other_button_is_left_to_the_caller() = runTest {
        val presses = ScrollPresses()
        val seen = ArrayList<Int>()
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { presses.steps.collect { seen += it } }
        assertTrue(presses.press(NxButton.DOWN))
        assertTrue(presses.press(NxButton.DOWN))
        assertTrue(presses.press(NxButton.UP))
        assertFalse(presses.press(NxButton.A))
        assertFalse(presses.press(NxButton.LEFT))
        assertEquals(listOf(1, 1, -1), seen)
        job.cancel()
    }
}
