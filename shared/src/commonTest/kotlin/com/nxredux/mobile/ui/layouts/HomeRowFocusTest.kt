package com.nxredux.mobile.ui.layouts

import com.nxredux.mobile.settings.UnselectedArt
import com.nxredux.mobile.ui.MainRow
import com.nxredux.mobile.ui.ToolKind
import com.nxredux.mobile.ui.ToolRow
import com.nxredux.mobile.ui.games.backdropFocusAlpha
import com.nxredux.mobile.ui.games.backdropFocusSaturation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class HomeRowFocusTest {
    private val full = ArtTint(1f, 1f)

    @Test fun rowFocusGreysOtherRowsOnly() {
        assertEquals(full, homeArtTint(UnselectedArt.ROW_FOCUS, selected = false, inFocusRow = true))
        assertEquals(ArtTint(0f, 0.6f), homeArtTint(UnselectedArt.ROW_FOCUS, selected = false, inFocusRow = false))
        assertEquals(full, homeArtTint(UnselectedArt.ROW_FOCUS, selected = true, inFocusRow = false))
    }

    @Test fun greyscaleModeIs45() =
        assertEquals(ArtTint(0f, 0.45f), homeArtTint(UnselectedArt.GREYSCALE, selected = false, inFocusRow = true))

    @Test fun fullColourNeverGreys() =
        assertEquals(full, homeArtTint(UnselectedArt.FULL_COLOUR, selected = false, inFocusRow = false))

    @Test fun storedUnknownReadsRowFocus() {
        assertEquals(UnselectedArt.ROW_FOCUS, UnselectedArt.fromStored(null))
        assertEquals(UnselectedArt.ROW_FOCUS, UnselectedArt.fromStored("SEPIA"))
        assertEquals(UnselectedArt.GREYSCALE, UnselectedArt.fromStored("GREYSCALE"))
    }

    @Test fun backdropUnfocusedDimsParkedItemWithoutDoubleDimmingSides() {
        assertEquals(1f, backdropFocusAlpha(1f, focus = 1f))
        assertEquals(0.5f, backdropFocusAlpha(1f, focus = 0f))
        assertEquals(0.38f, backdropFocusAlpha(0.38f, focus = 0f))
        assertEquals(1f, backdropFocusSaturation(0f, focus = 1f))
        assertEquals(0f, backdropFocusSaturation(0f, focus = 0f))
        assertEquals(0f, backdropFocusSaturation(1f, focus = 1f))
    }

    @Test fun homeCarouselPinnedResolvesStripItemsOnlyOffTv() {
        val tool = MainRow.PinnedTool(ToolRow(ToolKind.ARTWORK, "Artwork", null))
        val rows = listOf(MainRow.AllGames, tool)
        assertNull(homeCarouselPinned(rows, selection = 0, end = 1, tv = false))
        assertEquals(tool, homeCarouselPinned(rows, selection = 1, end = 1, tv = false))
        assertNull(homeCarouselPinned(rows, selection = 1, end = 1, tv = true))
    }
}
