package com.nxredux.mobile.ui

import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import com.nxredux.mobile.ui.components.swipeSettleSpec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class RowSlideTest {
    private val clock = BroadcastFrameClock()
    private var time = 0L
    private var index by mutableIntStateOf(0)

    private fun TestScope.following(slide: RowSlide) {
        backgroundScope.launch(clock) { slide.follow { index } }
        runCurrent()
    }

    private fun TestScope.go(to: Int) { index = to; Snapshot.sendApplyNotifications(); runCurrent() }

    /** Where the row is after each of [n] frames. */
    private fun TestScope.frames(slide: RowSlide, n: Int): List<Float> = List(n) {
        time += 16_000_000L
        clock.sendFrame(time)
        runCurrent()
        slide.at.value
    }

    @Test fun a_step_ends_on_its_card_without_passing_it() = runTest {
        val slide = RowSlide(0)
        following(slide)
        go(1)
        val at = frames(slide, 60)
        assertEquals(at.sorted(), at)
        assertEquals(1f, at.last())
    }

    @Test fun a_press_during_a_step_carries_on_at_the_rows_speed() = runTest {
        val slide = RowSlide(0)
        following(slide)
        go(1)
        val before = frames(slide, 6)
        val speed = before[5] - before[4]
        go(2)
        val after = frames(slide, 60)
        val next = after[0] - before.last()   // not a frame's rest between the two
        assertTrue(next > speed * 0.8f && next < speed * 2f, "$speed then $next")
        assertEquals(after.sorted(), after)
        assertEquals(2f, after.last())
    }

    /** The release is heading for the card already: the selection's own move must not restart it from rest. */
    @Test fun a_swipes_release_keeps_its_speed_as_the_selection_follows() = runTest {
        val slide = RowSlide(0)
        following(slide)
        backgroundScope.launch(clock) { slide.at.animateTo(3f, swipeSettleSpec(8f, 0.0005f), 12f) }
        val before = frames(slide, 4)
        go(3)
        val after = frames(slide, 120)
        assertTrue(after[0] - before[3] > (before[3] - before[2]) * 0.8f)
        assertEquals(after.sorted(), after)
        assertEquals(3f, after.last())
    }

    @Test fun a_held_row_shows_where_the_finger_has_it() {
        val slide = RowSlide(2)
        assertEquals(2f, slide.shown())
        slide.held.floatValue = 1.4f
        assertEquals(1.4f, slide.shown())
    }
}
