package com.nxredux.mobile.runner

import org.junit.Assert.assertEquals
import org.junit.Test

class GameTaskReturnTest {
    private val game = "app.GameActivity"
    private val menu = "app.MainActivity"

    @Test fun theGamesOwnTaskIsStartedAgain() {
        assertEquals(GameTaskReturn.START, gameTaskReturn(base = game, top = game, game = game))
        assertEquals(GameTaskReturn.START, gameTaskReturn(base = game, top = "app.Other", game = game))
    }

    @Test fun aGameOnTopOfTheMenusTaskIsMovedToTheFront() =
        assertEquals(GameTaskReturn.MOVE_TO_FRONT, gameTaskReturn(base = menu, top = game, game = game))

    @Test fun aGameOnTopOfAnUnknownBaseIsMovedToTheFront() =
        assertEquals(GameTaskReturn.MOVE_TO_FRONT, gameTaskReturn(base = null, top = game, game = game))

    @Test fun aTaskWithoutTheGameIsLeftAlone() {
        assertEquals(GameTaskReturn.NONE, gameTaskReturn(base = menu, top = menu, game = game))
        assertEquals(GameTaskReturn.NONE, gameTaskReturn(base = null, top = null, game = game))
    }
}
