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

    @Test fun oneGameAndOneConsoleReadInTheSingular() {
        assertEquals("1 game ready", homeWelcomeTitle(1))
        assertEquals("12 games ready", homeWelcomeTitle(12))
        assertEquals("game · 1 console", homeAllGamesLine(1, 1))
        assertEquals("games · 1 console", homeAllGamesLine(5, 1))
        assertEquals("games · 3 consoles", homeAllGamesLine(40, 3))
    }

    @Test fun gameTilesTakeSquareArtFirstAndTrimSaveFrame() {
        val sq = game.copy(game = game.game.copy(squareRef = ContentRef("sq.png")))
        val shelf = tilePictures(MainRow.Shelf(sq, HomeShelf.NEW), portrait = false)
        assertEquals(listOf("sq.png", "shot.png", abstractArtFor(sq)), shelf.urls)
        assertNull(shelf.trimmed)
        val pin = tilePictures(MainRow.Pin(sq, "frame.png"), portrait = false)
        assertEquals(listOf("frame.png", "sq.png", "shot.png", abstractArtFor(sq)), pin.urls)
        assertEquals("frame.png", pin.trimmed)
        assertEquals(listOf("sq.png", "shot.png", abstractArtFor(sq)), gameTilePictures(sq, null, portrait = true).urls)
        val withBox2d = sq.copy(game = sq.game.copy(box2dRef = ContentRef("b2.png")))
        assertEquals(listOf("sq.png", "b2.png", "shot.png", abstractArtFor(withBox2d)), gameTilePictures(withBox2d, null, portrait = true).urls)
        assertEquals(listOf("shot.png", abstractArtFor(game)), tilePictures(MainRow.Shelf(game, HomeShelf.NEW), portrait = false).urls)
    }

    @Test fun continueUsesItsResumeFrame() {
        val p = homePictures(MainRow.Continue(game, ResumeInfo(1, "resume.png")), portrait = false)
        assertEquals(listOf("resume.png", "shot.png", abstractArtFor(game)), p.urls)
        assertEquals("resume.png", p.trimmed)
    }
}
