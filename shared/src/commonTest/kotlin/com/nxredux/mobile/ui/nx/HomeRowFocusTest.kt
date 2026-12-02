package com.nxredux.mobile.ui.nx

import com.nxredux.mobile.settings.UnselectedArt
import kotlin.test.Test
import kotlin.test.assertEquals

class HomeRowFocusTest {
    private val full = ArtTint(1f, 1f)

    @Test fun rowFocusGreysOtherRowsOnly() {
        assertEquals(full, homeArtTint(UnselectedArt.ROW_FOCUS, selected = false, inFocusRow = true, gameArt = true))
        assertEquals(ArtTint(0f, 0.6f), homeArtTint(UnselectedArt.ROW_FOCUS, selected = false, inFocusRow = false, gameArt = true))
        assertEquals(full, homeArtTint(UnselectedArt.ROW_FOCUS, selected = true, inFocusRow = false, gameArt = true))
    }
    @Test fun toolsAndCardsNeverGrey() {
        for (mode in UnselectedArt.entries) for (row in listOf(true, false))
            assertEquals(full, homeArtTint(mode, selected = false, inFocusRow = row, gameArt = false))
    }
    @Test fun greyscaleModeIs45() =
        assertEquals(ArtTint(0f, 0.45f), homeArtTint(UnselectedArt.GREYSCALE, selected = false, inFocusRow = true, gameArt = true))
    @Test fun fullColourNeverGreys() =
        assertEquals(full, homeArtTint(UnselectedArt.FULL_COLOUR, selected = false, inFocusRow = false, gameArt = true))
    @Test fun storedUnknownReadsRowFocus() {
        assertEquals(UnselectedArt.ROW_FOCUS, UnselectedArt.fromStored(null))
        assertEquals(UnselectedArt.ROW_FOCUS, UnselectedArt.fromStored("SEPIA"))
        assertEquals(UnselectedArt.GREYSCALE, UnselectedArt.fromStored("GREYSCALE"))
    }
}
