package com.nxredux.mobile.ui

import com.nxredux.mobile.library.GameEntry
import com.nxredux.mobile.library.GameMarks
import com.nxredux.mobile.library.SystemFolder
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.storage.ResumeInfo
import com.nxredux.mobile.ui.layouts.CaptionPart
import com.nxredux.mobile.ui.layouts.HomeShelf
import com.nxredux.mobile.ui.layouts.homeCaptionParts
import com.nxredux.mobile.ui.layouts.homeListRows
import com.nxredux.mobile.ui.layouts.homeListTopPx
import com.nxredux.mobile.ui.layouts.homeListViewport
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HomeListRowsTest {
    private val gb = SystemFolder("Game Boy", "GB", null, emptyList(), null, null, "Game Boy (GB)", false)
    private fun g(name: String) =
        Listed(gb, GameEntry(ContentRef("r/$name"), "$name.gb", name, folder = ContentRef("f"), sourceId = "home", relativeDir = "Roms/Game Boy (GB)"))
    private val cont = MainRow.Continue(g("Tetris"), ResumeInfo.NONE)
    private val a = g("Advance Wars")
    private val c = g("Bomberman")
    private val t1 = ToolRow(ToolKind.SETTINGS, "Settings", null)

    @Test fun rows_carry_why_they_are_there() {
        val home = listOf(cont, MainRow.Pin(a), MainRow.Shelf(c, HomeShelf.TRY), MainRow.Shelf(a, HomeShelf.NEW), MainRow.PinnedTool(t1), MainRow.ShowOthers, MainRow.AllGames, MainRow.PickAGame)
        val rows = homeListRows(home)
        assertEquals(listOf("Continue", null, "Try this", "New", "App", null, null, null), rows.map { it.tag })
        assertEquals(listOf(cont.entry.game.shownName, a.game.shownName, c.game.shownName, a.game.shownName, t1.label, "Show others", "Browse all games", "Pick a game"), rows.map { it.label })
        assertTrue(rows.all { it.secondary == null })
        // Show badge off: Continue's alone stays.
        val plain = homeListRows(home, badges = false)
        assertEquals(listOf("Continue") + List(home.size - 1) { null }, plain.map { it.tag })
        assertEquals(rows.map { it.label }, plain.map { it.label })
    }

    // A finished game is on Home only once it is played again, so its check is not shown there.
    @Test fun home_shows_a_favourites_heart_and_no_check() {
        val both = a.copy(game = a.game.copy(marks = GameMarks(favourite = true, finished = true)))
        val rows = homeListRows(listOf(MainRow.Continue(both, ResumeInfo.NONE), MainRow.Pin(both), MainRow.Shelf(both, HomeShelf.RECENT)), badges = false)
        assertEquals(List(3) { GameMarks(favourite = true) }, rows.map { it.marks })
    }

    @Test fun the_viewport_holds_whole_rows() {
        assertEquals(6 * 8, homeListViewport(band = 52, total = 200, pitch = 8))
        assertEquals(50, homeListViewport(band = 50, total = 40, pitch = 8))
    }

    @Test fun aListThatFitsEndsOnTheWholeRowsLine() {
        assertEquals(10 + 6 * 8 - 3 * 8, homeListTopPx(start = 10, band = 52, total = 3 * 8, pitch = 8))
        assertEquals(10, homeListTopPx(start = 10, band = 52, total = 200, pitch = 8))
        assertEquals(10, homeListTopPx(start = 10, band = 48, total = 48, pitch = 8))
    }

    @Test fun the_facts_split_values_from_labels() {
        val parts = homeCaptionParts(listOf(
            InfoLine(InfoKind.ACHIEVEMENTS, "0 of 92"), InfoLine(InfoKind.NEXT, "Next: Class Dismissed!"), InfoLine(InfoKind.TIME, "1h 17m"),
        ))
        assertEquals(listOf(
            CaptionPart("", false, trophy = true), CaptionPart("0 of 92", true), CaptionPart(" · ", false),
            CaptionPart("Next: ", false), CaptionPart("Class Dismissed!", true), CaptionPart(" · ", false),
            CaptionPart("", false, clock = true), CaptionPart("1h 17m", true),
        ), parts)
        assertEquals(listOf(CaptionPart("", false, clock = true), CaptionPart("2m 5s", true)), homeCaptionParts(listOf(InfoLine(InfoKind.TIME, "2m 5s"))))
        assertEquals(
            listOf(CaptionPart("", false, clock = true), CaptionPart("2m 5s", true), CaptionPart(" · ", false), CaptionPart("Yesterday", true)),
            homeCaptionParts(listOf(InfoLine(InfoKind.TIME, "2m 5s · Yesterday"))),
        )
    }
}
