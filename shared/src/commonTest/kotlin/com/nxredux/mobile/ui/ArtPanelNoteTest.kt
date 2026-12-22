package com.nxredux.mobile.ui

import com.nxredux.mobile.scraper.ArtOption
import com.nxredux.mobile.scraper.ArtSlot
import com.nxredux.mobile.scraper.SourceId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The message the art panel says beside the game's name. */
class ArtPanelNoteTest {
    private fun tile(id: String) = ArtTile(ArtOption(ArtSlot.BOX_2D, "https://m/$id", SourceId.SS, gameId = "g", assetId = id), "", null, false)

    private fun panel(message: String?, tiles: Int = 1, phase: ArtPanelPhase = ArtPanelPhase.READY, searching: Boolean = false, tabs: Boolean = true) = ArtPanel(
        gamePath = "/g.gb", title = "Game", phase = phase,
        tabs = if (tabs) listOf(ArtTab(ArtSlot.BOX_2D, "2D box", null, List(tiles) { tile("b$it") })) else emptyList(),
        tab = 0, focus = 0, currentKeys = emptyMap(), message = message, searching = searching,
    )

    @Test fun a_ready_tab_says_its_message() {
        assertEquals("No connection", artPanelNote(panel("No connection")))
    }

    @Test fun nothing_to_say_is_no_line() {
        assertNull(artPanelNote(panel(null)))
    }

    @Test fun still_looking_is_the_spinner_tiles_to_say() {
        assertNull(artPanelNote(panel(ArtPanelController.STILL_LOOKING, searching = true)))
    }

    @Test fun a_tab_still_looked_for_says_nothing() {
        assertNull(artPanelNote(panel("No connection", tiles = 0, searching = true)))
        assertNull(artPanelNote(panel("No connection", phase = ArtPanelPhase.LOADING)))
    }

    @Test fun an_empty_tab_whose_search_ended_says_its_message() {
        assertEquals("No connection", artPanelNote(panel("No connection", tiles = 0)))
    }

    @Test fun a_panel_without_its_kinds_says_nothing() {
        assertNull(artPanelNote(panel("No connection", tabs = false)))
    }

    // Before its tabs: fetching and looking are waits with the spinner, "None found" once ready is not.
    @Test fun only_a_panel_still_fetching_or_looking_waits() {
        assertTrue(ArtPanelPhase.FETCHING.waits)
        assertTrue(ArtPanelPhase.LOADING.waits)
        assertFalse(ArtPanelPhase.READY.waits)
    }
}
