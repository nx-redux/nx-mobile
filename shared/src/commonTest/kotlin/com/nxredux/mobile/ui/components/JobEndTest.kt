package com.nxredux.mobile.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** What a job's page draws once the job is over. */
class JobEndTest {
    private val last = NxJobProgress("Installing GB (3/41)", 0.07f, "a.cht")

    @Test fun a_good_end_runs_the_last_progress_to_full() {
        assertEquals(NxJobProgress("Installing GB (3/41)", 1f, "a.cht"), jobEndProgress(last, endedWell = true))
    }

    @Test fun a_failure_or_a_cancel_shows_the_result_at_once() {
        assertNull(jobEndProgress(last, endedWell = false))
    }

    @Test fun a_job_with_no_bar_has_nothing_to_run_to_full() {
        assertNull(jobEndProgress(NxJobProgress("Checking for updates…", null), endedWell = true))
    }

    @Test fun nothing_is_kept_without_a_job() {
        assertNull(jobEndProgress(null, endedWell = true))
    }

    @Test fun the_page_is_kept_for_the_bar_s_glide_and_a_moment_more() {
        assertEquals(280, NX_JOB_END_MS)
    }
}
