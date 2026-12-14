package com.nxredux.mobile.ui

import com.nxredux.mobile.library.GameEntry
import com.nxredux.mobile.library.SystemFolder
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.storage.ResumeInfo
import com.nxredux.mobile.ui.nx.HomeShelf
import com.nxredux.mobile.ui.nx.CaptionPart
import com.nxredux.mobile.ui.nx.homeCaptionParts
import com.nxredux.mobile.ui.nx.homeListAnchorUniform
import com.nxredux.mobile.ui.nx.homeListRows
import com.nxredux.mobile.ui.nx.homeMinimalRows
import com.nxredux.mobile.ui.nx.homeListScrollUniform
import com.nxredux.mobile.ui.nx.homeListViewport
import com.nxredux.mobile.ui.nx.homeListTopPx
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

    // A game wears why it is on Home: Continue, New or Not started; Pick up again, a pin or a tool, none.
    @Test fun games_carry_their_reason_tag() {
        val rows = homeListRows(listOf(cont, MainRow.Pin(a), MainRow.Shelf(c, HomeShelf.NEW), MainRow.PinnedTool(t1)))
        assertEquals("Continue", rows[0].tag); assertEquals(cont.entry.game.shownName, rows[0].label)
        assertNull(rows[1].tag)
        assertEquals(a.game.shownName, rows[1].label)
        assertEquals(c.game.shownName, rows[2].label)
        assertEquals("New", rows[2].tag); assertNull(rows[2].secondary)
        assertEquals("Not started", homeListRows(listOf(MainRow.Shelf(c, HomeShelf.NOT_STARTED))).single().tag)
        assertNull(homeListRows(listOf(MainRow.Shelf(c, HomeShelf.PICK_UP))).single().tag)
        assertEquals(t1.label, rows[3].label)
        assertNull(rows[3].secondary)
        assertEquals("Pick a game", homeListRows(listOf(MainRow.PickAGame)).single().label)
    }

    // The selection moves freely; with [margin] 2 rows past it the list scrolls only when it reaches the third row from an edge.
    @Test fun scrolls_only_when_the_margin_rows_would_leave_the_view() {
        // 20 rows of 10 px, a 60 px viewport (six rows)
        assertEquals(0, homeListScrollUniform(20, 10, selected = 3, viewport = 60, current = 0, margin = 2))   // rows 0-5 show: 3 is free
        assertEquals(10, homeListScrollUniform(20, 10, selected = 4, viewport = 60, current = 0, margin = 2))  // 4 is third from the bottom
        assertEquals(30, homeListScrollUniform(20, 10, selected = 5, viewport = 60, current = 40, margin = 2)) // third from the top going up
        assertEquals(140, homeListScrollUniform(20, 10, selected = 19, viewport = 60, current = 0, margin = 2)) // the end: no scroll past it
        assertEquals(0, homeListScrollUniform(3, 10, selected = 2, viewport = 60, current = 0, margin = 2)) // fits: never scrolls
    }

    // Past the selection the row beyond it shows, and at least [clear] px either way.
    @Test fun keeps_a_row_and_the_fade_clear_past_the_selection() {
        // 30 px rows, a 120 px viewport (four rows), a 20 px fade
        assertEquals(0, homeListScrollUniform(20, 30, selected = 2, viewport = 120, current = 0, margin = 1, clear = 20))   // row 3 shows below it
        assertEquals(30, homeListScrollUniform(20, 30, selected = 3, viewport = 120, current = 0, margin = 1, clear = 20))  // second from the bottom
        assertEquals(60, homeListScrollUniform(20, 30, selected = 3, viewport = 120, current = 90, margin = 1, clear = 20)) // second from the top
        // At the content's ends no fade shows: nothing to keep clear past them.
        assertEquals(480, homeListScrollUniform(20, 30, selected = 19, viewport = 120, current = 0, margin = 1, clear = 20))
        assertEquals(0, homeListScrollUniform(20, 30, selected = 0, viewport = 120, current = 0, margin = 1, clear = 20))
    }

    // Whole rows at rest; the whole band while the list fits it.
    @Test fun the_viewport_holds_whole_rows() {
        assertEquals(6 * 8, homeListViewport(band = 52, total = 200, pitch = 8))
        assertEquals(50, homeListViewport(band = 50, total = 40, pitch = 8))
        assertEquals(2 to 5, homeListAnchorUniform(4, 10, 25))
    }

    // Every List's rows on one set of lines: a list that fits ends where a longer one's whole rows end (the band's whole
    // rows, not its very bottom), so a short tab's rows line up with a scrolling tab's. A longer list starts at the top.
    @Test fun aListThatFitsEndsOnTheWholeRowsLine() {
        assertEquals(10 + 6 * 8 - 3 * 8, homeListTopPx(start = 10, band = 52, total = 3 * 8, pitch = 8))   // 3 rows: their bottom on 6 rows' line
        assertEquals(10, homeListTopPx(start = 10, band = 52, total = 200, pitch = 8))                       // scrolls: from the top
        assertEquals(10, homeListTopPx(start = 10, band = 48, total = 48, pitch = 8))                        // exactly full
    }

    // The facts line reads as the stats: values apart from their labels, the trophy before the count, the clock before
    // the play time.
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
        // The play time then when it was played: the dot between them in the label grey.
        assertEquals(
            listOf(CaptionPart("", false, clock = true), CaptionPart("2m 5s", true), CaptionPart(" · ", false), CaptionPart("Yesterday", true)),
            homeCaptionParts(listOf(InfoLine(InfoKind.TIME, "2m 5s · Yesterday"))),
        )
    }

    // Minimal Home: only Continue keeps its tag; every other name stands alone.
    // Minimal tags its names as List does: why each game is on Home.
    @Test fun minimal_names_carry_list_homes_tags() {
        val rows = homeMinimalRows(listOf(cont, MainRow.Pin(a), MainRow.Shelf(c, HomeShelf.NEW), MainRow.Shelf(a, HomeShelf.MOST_PLAYED, "2h")))
        assertEquals(listOf("Continue", null, "New", "2h"), rows.map { it.tag })
    }

    // List Home's tags say why a game is there; a Most played game's is its play time, so the shelf reads apart from the pins.
    @Test fun most_played_shows_its_play_time() {
        val rows = homeListRows(listOf(MainRow.Shelf(a, HomeShelf.MOST_PLAYED, "2h"), MainRow.Shelf(c, HomeShelf.NEW, "5m"), MainRow.Shelf(a, HomeShelf.NOT_STARTED)))
        assertEquals(listOf("2h", "New", "Not started"), rows.map { it.tag })
    }
}
