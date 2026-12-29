package com.nxredux.mobile.runner

import org.junit.Assert.assertEquals
import org.junit.Test

class SwitcherSaveTest {
    private fun step(written: Boolean, opening: Boolean = true, quitting: Boolean = false) = afterSwitcherSave(written, opening, quitting)

    @Test fun aSavedGameCloses() = assertEquals(SwitcherSaveStep.CLOSE, step(written = true))

    @Test fun aGameWhoseSaveFailedStays() = assertEquals(SwitcherSaveStep.STAY, step(written = false))

    @Test fun aGameLeftMeanwhileIsNeitherClosedNorPlayedOn() {
        assertEquals(SwitcherSaveStep.NOTHING, step(written = true, opening = false))
        assertEquals(SwitcherSaveStep.NOTHING, step(written = false, opening = false))
    }

    @Test fun aQuitBegunMeanwhileGoesItsOwnWay() {
        assertEquals(SwitcherSaveStep.NOTHING, step(written = true, quitting = true))
        assertEquals(SwitcherSaveStep.NOTHING, step(written = false, quitting = true))
    }
}
