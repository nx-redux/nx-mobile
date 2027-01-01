package com.nxredux.mobile.library

import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.storage.GameRef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class GameMarksTest {
    private val both = GameMarks(favourite = true, finished = true)
    private fun game(file: String, copies: List<GameRef> = emptyList()) =
        GameEntry(ContentRef(file), file, file, folder = ContentRef("f"), sourceId = "home", relativeDir = "Roms/GBA", hiddenCopies = copies)

    @Test fun marks_come_back_as_written() {
        val marks = mapOf("/Roms/GBA/A.gba" to GameMarks(favourite = true), "/Roms/GBA/B.gba" to GameMarks(finished = true), "/Roms/GBA/C.gba" to both)
        assertEquals("/Roms/GBA/A.gba\tfavourite\n/Roms/GBA/B.gba\tfinished\n/Roms/GBA/C.gba\tfavourite finished\n", GameMarks.render(marks))
        assertEquals(marks, GameMarks.parse(GameMarks.render(marks)))
    }

    @Test fun lines_that_mark_nothing_are_left_out() {
        assertEquals(mapOf("/b" to GameMarks(finished = true)), GameMarks.parse("no tab\n/a\tunknown\n/b\tunknown finished\n"))
        assertEquals("", GameMarks.render(mapOf("/a" to GameMarks.NONE)))
    }

    @Test fun a_games_line_replaces_one_kept_for_its_hidden_copy() {
        val g = game("A.gba", listOf(GameRef("x1", "gba", "A.gba")))
        val old = mapOf("/Extra/x1/gba/A.gba" to GameMarks(favourite = true), "/other" to both)
        assertEquals(mapOf("/other" to both, g.path to both), GameMarks.with(old, g, both))
        assertEquals(mapOf("/other" to both), GameMarks.with(old, g, GameMarks.NONE))
        assertNull(GameMarks.with(old, game("A\tB.gba"), both))
    }

    @Test fun favourites_lead_and_each_part_keeps_its_order() {
        val list = listOf("a" to GameMarks.NONE, "b" to both, "c" to GameMarks(finished = true), "d" to GameMarks(favourite = true))
        assertEquals(listOf("b", "d", "a", "c"), list.favouritesFirst { it.second }.map { it.first })
    }
}
