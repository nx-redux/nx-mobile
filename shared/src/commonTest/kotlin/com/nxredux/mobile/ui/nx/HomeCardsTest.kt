package com.nxredux.mobile.ui.nx

import com.nxredux.mobile.library.GameEntry
import com.nxredux.mobile.library.SystemFolder
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.storage.ResumeInfo
import com.nxredux.mobile.ui.Listed
import com.nxredux.mobile.ui.MainRow
import com.nxredux.mobile.ui.abstractArtFor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class HomeCardsTest {
    private val gba = SystemFolder("Game Boy Advance", "GBA", null, emptyList(), null, null, "Game Boy Advance (GBA)", false)
    private val game = Listed(gba, GameEntry(ContentRef("r/aw"), "aw.gba", "Advance Wars", folder = ContentRef("f"), sourceId = "home", relativeDir = "Roms/GBA", screenshotRef = ContentRef("shot.png")))

    @Test fun pinWithASaveFrameTrimsItFirst() {
        val p = homePictures(MainRow.Pin(game, "frame.png"), portrait = false)
        assertEquals(listOf("frame.png", "shot.png", abstractArtFor(game)), p.urls)
        assertEquals("frame.png", p.trimmed)
    }
    @Test fun shelfWithoutFrameStartsOnItsScreenshot() {
        val p = homePictures(MainRow.Shelf(game, HomeShelf.NEW), portrait = false)
        assertEquals(listOf("shot.png", abstractArtFor(game)), p.urls)
        assertNull(p.trimmed)
    }
    @Test fun continueUsesItsResumeFrame() {
        val p = homePictures(MainRow.Continue(game, ResumeInfo(1, "resume.png")), portrait = false)
        assertEquals("resume.png", p.urls.first()); assertEquals("resume.png", p.trimmed)
    }
}
