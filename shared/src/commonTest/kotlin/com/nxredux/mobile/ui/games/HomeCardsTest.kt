package com.nxredux.mobile.ui.games

import com.nxredux.mobile.library.GameEntry
import com.nxredux.mobile.library.SystemFolder
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.storage.ResumeInfo
import com.nxredux.mobile.ui.Listed
import com.nxredux.mobile.ui.MainRow
import com.nxredux.mobile.ui.abstractArtFor
import com.nxredux.mobile.ui.consolesLabel
import com.nxredux.mobile.ui.layouts.HomeShelf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class HomeCardsTest {
    private val gba = SystemFolder("Game Boy Advance", "GBA", null, emptyList(), null, null, "Game Boy Advance (GBA)", false)
    private val game = Listed(gba, GameEntry(ContentRef("r/aw"), "aw.gba", "Advance Wars", folder = ContentRef("f"), sourceId = "home", relativeDir = "Roms/GBA", screenshotRef = ContentRef("shot.png")))

    @Test fun oneGameAndOneConsoleReadInTheSingular() {
        assertEquals("1 game ready", homeWelcomeTitle(1))
        assertEquals("12 games ready", homeWelcomeTitle(12))
        assertEquals("1 console", consolesLabel(1))
        assertEquals("3 consoles", consolesLabel(3))
    }

    @Test fun gameTilesTakeSquareArtFirstAndNeverASaveFrame() {
        val sq = game.copy(game = game.game.copy(squareRef = ContentRef("sq.png")))
        for (row in listOf(MainRow.Shelf(sq, HomeShelf.NEW), MainRow.Pin(sq))) {
            val p = tilePictures(row, portrait = false)
            assertEquals(listOf("sq.png", "shot.png", abstractArtFor(sq)), p.urls)
            assertNull(p.trimmed)
        }
        assertEquals(listOf("sq.png", "shot.png", abstractArtFor(sq)), gameTilePictures(sq, portrait = true).urls)
        val withBox2d = sq.copy(game = sq.game.copy(box2dRef = ContentRef("b2.png")))
        assertEquals(listOf("sq.png", "b2.png", "shot.png", abstractArtFor(withBox2d)), gameTilePictures(withBox2d, portrait = true).urls)
        assertEquals(listOf("shot.png", abstractArtFor(game)), tilePictures(MainRow.Shelf(game, HomeShelf.NEW), portrait = false).urls)
    }

    @Test fun continueUsesItsResumeFrame() {
        val p = homePictures(MainRow.Continue(game, ResumeInfo(1, "resume.png")), portrait = false)
        assertEquals(listOf("resume.png", "shot.png", abstractArtFor(game)), p.urls)
        assertEquals("resume.png", p.trimmed)
    }

    @Test fun continueShowsItsArtForABlackResumeFrame() {
        val p = homePictures(MainRow.Continue(game, ResumeInfo(1, "resume.png", blackPreview = true)), portrait = false)
        assertEquals(listOf("shot.png", abstractArtFor(game)), p.urls)
        assertNull(p.trimmed)
    }
}
