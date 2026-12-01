package com.nxredux.mobile.ui.nx

import com.nxredux.mobile.ui.GridTile
import com.nxredux.mobile.ui.ToolKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class GridTitleTest {
    // The selected console's or collection's name over its game count, in the page title's place.
    @Test fun aConsoleOrCollectionShowsItsNameAndCount() {
        assertEquals(GridTitle("Game Boy Advance", 74), gridTitle(GridTile.Logo(null, "Game Boy Advance", count = 74)))
        assertEquals(GridTitle("Favourites", 1), gridTitle(GridTile.Collection("Favourites", count = 1)))
    }

    // A console named by words in its count's place carries them to the title.
    @Test fun aConsoleWithWordsForItsCountShowsThem() {
        assertEquals(
            GridTitle("Nintendo DS", 0, "DS Download Play"),
            gridTitle(GridTile.Logo(null, "Nintendo DS", count = 0, countLabel = "DS Download Play")),
        )
    }

    // A count not known yet: the name alone.
    @Test fun anUnknownCountShowsTheNameAlone() {
        assertEquals(GridTitle("RPGs", null), gridTitle(GridTile.Collection("RPGs")))
    }

    // The count's word after its number, as Home's "5 achievements".
    @Test fun theCountsWordFollowsItsNumber() {
        assertEquals(" games", gamesWord(74))
        assertEquals(" game", gamesWord(1))
    }

    // A tool has no count, and nothing selected has nothing to name: no title.
    @Test fun aToolOrNothingHasNoTitle() {
        assertNull(gridTitle(GridTile.Tool(toolIcon(ToolKind.SETTINGS), listOf("Settings"))))
        assertNull(gridTitle(null))
    }
}
