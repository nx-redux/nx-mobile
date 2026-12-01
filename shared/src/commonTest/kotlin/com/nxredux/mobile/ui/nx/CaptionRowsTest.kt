package com.nxredux.mobile.ui.nx

import com.nxredux.mobile.ui.InfoKind
import com.nxredux.mobile.ui.InfoLine
import kotlin.test.Test
import kotlin.test.assertEquals

class CaptionRowsTest {
    private val time = InfoLine(InfoKind.TIME, "Today, 1m 31s total")
    private val count = InfoLine(InfoKind.ACHIEVEMENTS, "0 of 35")
    private val next = InfoLine(InfoKind.NEXT, "Next: Clear the First Castle Without Taking Damage")

    @Test fun aRowThatFitsStaysOneLine() {
        assertEquals(listOf(CaptionInfoRow(listOf(count, next))), fitCaptionRows(listOf(listOf(count, next)), listOf(300f), 328f, 5))
    }

    @Test fun aRowJustAtTheWidthFits() {
        assertEquals(listOf(CaptionInfoRow(listOf(count, next))), fitCaptionRows(listOf(listOf(count, next)), listOf(328f), 328f, 5))
    }

    // A narrow caption: the count, its next goal right under it, then the play time.
    @Test fun aTooLongCountRowPutsTheNextGoalOnItsOwnTwoLinesAboveTheTime() {
        val rows = statRows(listOf(count, next, time))
        assertEquals(
            listOf(CaptionInfoRow(listOf(count)), CaptionInfoRow(listOf(next), CAPTION_NEXT_LINES), CaptionInfoRow(listOf(time))),
            fitCaptionRows(rows, listOf(500f, 120f), 328f, 5),
        )
    }

    // One row of every segment (the count, the next goal, the time): too wide, the next goal leaves it and the time
    // stays with the count.
    @Test fun aOneRowCaptionKeepsTheTimeWithTheCount() {
        assertEquals(
            listOf(CaptionInfoRow(listOf(count, time)), CaptionInfoRow(listOf(next), 2)),
            fitCaptionRows(listOf(listOf(count, next, time)), listOf(600f), 328f, 3),
        )
    }

    @Test fun theNextGoalTakesOnlyTheSpareRoom() {
        assertEquals(
            listOf(CaptionInfoRow(listOf(count)), CaptionInfoRow(listOf(next), 1)),
            fitCaptionRows(listOf(listOf(count, next)), listOf(500f), 328f, 1),
        )
    }

    @Test fun noSpareRoomKeepsTheRowAndItsEllipsis() {
        assertEquals(listOf(CaptionInfoRow(listOf(count, next))), fitCaptionRows(listOf(listOf(count, next)), listOf(500f), 328f, 0))
    }

    @Test fun aRowWithoutANextGoalNeverSplits() {
        assertEquals(listOf(CaptionInfoRow(listOf(count, time))), fitCaptionRows(listOf(listOf(count, time)), listOf(500f), 328f, 5))
    }

    // The next goal on a row of its own wraps when it is too wide, out of the room left; else one line.
    @Test fun aNextGoalAloneWrapsOnlyWhenTooWide() {
        val next = InfoLine(InfoKind.NEXT, "Next: A Very Long Achievement Name")
        val time = InfoLine(InfoKind.TIME, "Today, 1h total")
        assertEquals(listOf(CaptionInfoRow(listOf(next), 2), CaptionInfoRow(listOf(time))), fitCaptionRows(listOf(listOf(next), listOf(time)), listOf(500f, 100f), 328f, 3))
        assertEquals(listOf(CaptionInfoRow(listOf(next))), fitCaptionRows(listOf(listOf(next)), listOf(500f), 328f, 0))
        assertEquals(listOf(CaptionInfoRow(listOf(next))), fitCaptionRows(listOf(listOf(next)), listOf(200f), 328f, 3))
    }
}
