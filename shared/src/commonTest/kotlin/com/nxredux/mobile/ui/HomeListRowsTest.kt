package com.nxredux.mobile.ui

import com.nxredux.mobile.library.GameEntry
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
import kotlin.test.assertNull

class HomeListRowsTest {
    private val gb = SystemFolder("Game Boy", "GB", null, emptyList(), null, null, "Game Boy (GB)", false)
    private fun g(name: String) =
        Listed(gb, GameEntry(ContentRef("r/$name"), "$name.gb", name, folder = ContentRef("f"), sourceId = "home", relativeDir = "Roms/Game Boy (GB)"))
    private val cont = MainRow.Continue(g("Tetris"), ResumeInfo.NONE)
    private val a = g("Advance Wars")
    private val c = g("Bomberman")
    private val t1 = ToolRow(ToolKind.SETTINGS, "Settings", null)

    @Test fun games_carry_their_reason_tag() {
        val rows = homeListRows(listOf(
            cont, MainRow.Pin(a), MainRow.Shelf(c, HomeShelf.NEW, "5m"),
            MainRow.Shelf(a, HomeShelf.MOST_PLAYED, "2h"), MainRow.Shelf(c, HomeShelf.NOT_STARTED),
            MainRow.Shelf(c, HomeShelf.PICK_UP), MainRow.PinnedTool(t1), MainRow.PickAGame,
        ))
        assertEquals(listOf("Continue", null, "New", "2h", "Not started", null, "App", null), rows.map { it.tag })
        assertEquals(cont.entry.game.shownName, rows[0].label)
        val plain = homeListRows(listOf(cont, MainRow.Pin(a), MainRow.PinnedTool(t1)), badges = false)   // Show badge off
        assertEquals(listOf(null, null, null), plain.map { it.tag })
        assertEquals(cont.entry.game.shownName, plain[0].label)
        assertEquals(t1.label, rows[6].label)
        assertNull(rows[2].secondary)
        assertNull(rows[6].secondary)
        assertEquals("Pick a game", rows[7].label)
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
