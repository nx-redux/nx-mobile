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
    // Game tiles (Home Grid's and Home Carousel's pins and shelves, Games Grid) take square art before the screenshot, as
    // the game list's tiles do; a save frame still comes first, and Continue and the big cards keep their own pictures.
    @Test fun gameTilesTakeSquareArtFirst() {
        val sq = game.copy(game = game.game.copy(squareRef = ContentRef("sq.png")))
        assertEquals(listOf("sq.png", "shot.png", abstractArtFor(sq)), tilePictures(MainRow.Shelf(sq, HomeShelf.NEW), portrait = false).urls)
        assertEquals(listOf("frame.png", "sq.png", "shot.png", abstractArtFor(sq)), tilePictures(MainRow.Pin(sq, "frame.png"), portrait = false).urls)
        assertEquals(listOf("sq.png", "shot.png", abstractArtFor(sq)), gameTilePictures(sq, null, portrait = true).urls)
        assertEquals(listOf("shot.png", abstractArtFor(game)), tilePictures(MainRow.Shelf(game, HomeShelf.NEW), portrait = false).urls)
        assertEquals("resume.png", tilePictures(MainRow.Continue(sq, ResumeInfo(1, "resume.png")), portrait = false).urls.first())
        assertEquals(listOf("shot.png", abstractArtFor(sq)), homePictures(MainRow.Shelf(sq, HomeShelf.NEW), portrait = false).urls)
    }
    @Test fun continueUsesItsResumeFrame() {
        val p = homePictures(MainRow.Continue(game, ResumeInfo(1, "resume.png")), portrait = false)
        assertEquals("resume.png", p.urls.first()); assertEquals("resume.png", p.trimmed)
    }
}
