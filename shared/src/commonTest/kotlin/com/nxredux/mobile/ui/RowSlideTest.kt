package com.nxredux.mobile.ui

import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import com.nxredux.mobile.options.PxRect
import com.nxredux.mobile.ui.games.SwitcherRow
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

    @Test fun a_swipes_step_that_was_not_taken_comes_back() = runTest {
        val slide = RowSlide(0)
        following(slide)
        backgroundScope.launch(clock) { slide.at.snapTo(1f) }
        runCurrent()
        slide.steps++
        Snapshot.sendApplyNotifications(); runCurrent()
        assertEquals(0f, frames(slide, 60).last())
    }

    /** A swipe either way, from a row at rest and from one still sliding. */
    @Test fun a_swipes_step_moves_nothing_on_screen() = runTest {
        val row = SwitcherRow(PxRect(0f, 0f, 1000f, 500f), 4, density = 1f)
        for ((from, drag, to) in listOf(Triple(1f, -200f, 2), Triple(1f, 200f, 0), Triple(1.4f, -90f, 3), Triple(1.6f, 90f, 1))) {
            val slide = RowSlide(1)
            slide.at.snapTo(from)
            slide.drag.snapTo(drag)
            val before = row.position(slide.at.value, slide.drag.value)
            slide.drag.snapTo(slide.dragOn(to, row.step))
            slide.at.snapTo(to.toFloat())
            assertEquals(before, row.position(slide.at.value, slide.drag.value), 0.001f)
        }
    }
}
