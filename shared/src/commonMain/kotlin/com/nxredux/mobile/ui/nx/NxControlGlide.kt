package com.nxredux.mobile.ui.nx

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap

/** A switch's knob, a segmented button's pill and a swatch's ring change in this: short, as the pad repeats them. */
internal const val NX_CONTROL_GLIDE_MS = 120

/** A segment's place in its track, px: its left edge and its width. */
internal data class SegmentSpan(val left: Float, val width: Float)

/**
 * A segmented button's pill [t] (0 to 1) of the way from [from] to [to]: at [to] with no [from] (at rest, or a glide
 * that started before anything was laid out); null until [to] is laid out.
 */
internal fun segmentPill(from: SegmentSpan?, to: SegmentSpan?, t: Float): SegmentSpan? = when {
    to == null -> null
    from == null -> to
    else -> SegmentSpan(from.left + (to.left - from.left) * t, from.width + (to.width - from.width) * t)
}

/** The segment whose label takes the on-accent ink, [t] of the way from segment [from] to [to]: the one the pill covers most of. */
internal fun segmentLit(from: Int, to: Int, t: Float): Int = if (t < 0.5f) from else to

/**
 * A segmented button's one pill, gliding and stretching between its segments' places ([place], px in the track).
 * It starts at rest on [initial]. [spans]: the places already known, for a glide made anew over segments that stay
 * where they are (nothing lays them out again to report them).
 */
@Stable
internal class SegmentGlide(initial: Int, private val spans: SnapshotStateMap<Int, SegmentSpan> = mutableStateMapOf()) {
    private var to by mutableIntStateOf(initial)
    private var fromIndex by mutableIntStateOf(initial)
    private var from by mutableStateOf<SegmentSpan?>(null)
    private val progress = Animatable(1f)

    /** Segment [index] is laid out at [left], [width] wide. */
    fun place(index: Int, left: Float, width: Float) {
        val span = SegmentSpan(left, width)
        if (spans[index] != span) spans[index] = span
    }

    /** Where the pill is now; null before its segment is laid out. */
    fun pill(): SegmentSpan? = segmentPill(from, spans[to], progress.value)

    /** The segment drawn in the on-accent ink ([segmentLit]). */
    val lit: Int by derivedStateOf { segmentLit(fromIndex, to, progress.value) }

    /** Glides to segment [index]; a move mid-glide starts from where the pill is. */
    suspend fun moveTo(index: Int) {
        if (index == to) return
        val here = pill()
        val wasLit = lit
        from = here
        fromIndex = wasLit
        to = index
        progress.snapTo(0f)
        progress.animateTo(1f, tween(NX_CONTROL_GLIDE_MS, easing = NxMenuEasing))
    }
}
