package com.nxredux.mobile.runner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QuitSavingWaitTest {
    private fun wait(chosen: Boolean = true, held: Boolean = true, stateWritten: Boolean = true, since: Long = 0L) =
        quitSavingWaitMs(chosen, held, stateWritten, sinceChosenMs = since, noticeAfterMs = 300L)

    @Test fun aChosenSaveAndQuitWaitsTheWholeTime() = assertEquals(300L, wait())

    @Test fun theTimeAlreadySpentIsTakenOff() = assertEquals(180L, wait(since = 120L))

    @Test fun aWaitAlreadyOverIsZero() {
        assertEquals(0L, wait(since = 300L))
        assertEquals(0L, wait(since = 450L))
    }

    @Test fun aQuitNobodyChoseShowsNothing() = assertNull(wait(chosen = false))

    @Test fun aQuitWithNothingHeldOnScreenShowsNothing() = assertNull(wait(held = false))

    @Test fun aQuitThatWritesNoStateShowsNothing() = assertNull(wait(stateWritten = false))
}
