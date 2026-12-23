package com.nxredux.mobile.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay

/** A long job's progress as [NxProgressBody] draws it: the status [line], the bar's [fraction] (null: no bar) and the [detail] line. */
internal data class NxJobProgress(val line: String, val fraction: Float?, val detail: String? = null)

/** How long a job that ended well keeps its progress page: the bar's glide to full, then a moment there so it is seen full. */
internal const val NX_JOB_END_MS = NX_PROGRESS_GLIDE_MS + 60

/**
 * What a job's page draws once the job is over: its [last] progress with the bar full, when it [endedWell] and had a
 * bar; else nothing, so a failure, a cancel or a job with no bar shows its result at once.
 */
internal fun jobEndProgress(last: NxJobProgress?, endedWell: Boolean): NxJobProgress? =
    if (endedWell && last?.fraction != null) last.copy(fraction = 1f) else null

/**
 * The progress to draw for a job's [state]: its own ([progress], null when no job runs) while it runs; once it is over
 * and [endedWell] (from the last working state to [state]), the last one with its bar run to full ([jobEndProgress])
 * for [NX_JOB_END_MS], so the bar is seen to finish; then null, the result.
 */
@Composable
internal fun <S : Any> jobProgressShown(state: S, progress: (S) -> NxJobProgress?, endedWell: (before: S, after: S) -> Boolean): NxJobProgress? {
    val live = progress(state)
    var working by remember { mutableStateOf<S?>(null) }   // the last state that had progress
    LaunchedEffect(state) {
        if (live != null) working = state
        else if (working != null) { delay(NX_JOB_END_MS.toLong()); working = null }
    }
    if (live != null) return live
    val before = working ?: return null
    return jobEndProgress(progress(before), endedWell(before, state))
}
