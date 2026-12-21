package com.nxredux.mobile.library

import com.nxredux.mobile.storage.Recents
import kotlin.test.Test
import kotlin.test.assertEquals

class LibraryIndexSetArtTest {
    private val dir = "Roms/Game Boy (GB)"
    private val g1 = IndexedGame(Recents.HOME, dir, "Tetris.gb", "Home/$dir/Tetris.gb", "Home/$dir", "Tetris", subtitle = null)

    /** Every art kind round-trips through [ArtRefs]: a kind added to one side but not the other fails here. */
    @Test fun gameWithArtRoundTripsEveryKind() {
        val all = ArtRefs(boxart = "b", box2d = "c", screenshot = "s", wheel = "w", mix = "m", heroShot = true)
        val g = g1.withArt(all)
        assertEquals(all, g.artRefs)
        assertEquals(g1, g.withArt(ArtRefs()))   // other fields kept, every kind cleared (g1 has none)
    }
}
