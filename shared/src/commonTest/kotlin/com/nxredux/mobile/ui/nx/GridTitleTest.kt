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

    // The Tools grid's tiles carry no names: the selected tool's name (its lines as one) over its place in the grid.
    @Test fun aToolShowsItsNameAndPlace() {
        assertEquals(
            GridTitle("RetroAchievements", null, "7 / 8"),   // the tool's name, not its tile's two lines
            gridTitle(GridTile.Tool(toolIcon(ToolKind.RETRO_ACHIEVEMENTS), listOf("Retro", "Achievements"), name = "RetroAchievements"), place = "7 / 8"),
        )
    }

    // Nothing selected has nothing to name: no title.
    @Test fun nothingHasNoTitle() {
        assertNull(gridTitle(null))
    }
}
