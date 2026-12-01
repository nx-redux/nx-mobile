package com.nxredux.mobile.ui.nx

import androidx.compose.ui.graphics.Color
import kotlin.test.Test
import kotlin.test.assertEquals

/** A genre tag's colours ([genreTagColors]): solid whatever its line's tint, dimmed only with a line drawn see-through. */
class GenreTagTest {
    private val c = NxColors()

    @Test fun a_tag_is_solid_whatever_its_lines_grey() {
        for (tint in listOf(c.hint, c.listText, c.accent, Color(0xFF237A2E))) {
            assertEquals(GenreTagColors(c.tagFill, c.tagInk, c.tagInk), genreTagColors(c, tint))
        }
    }

    // An unselected Grid tile draws its lines in the ink at an alpha: the tag fades with them.
    @Test fun a_see_through_line_fades_its_tag() {
        val t = genreTagColors(c, c.listText.copy(alpha = 0.4f))
        assertEquals(c.tagFill.copy(alpha = 0.4f), t.fill)
        assertEquals(c.tagInk.copy(alpha = 0.4f), t.outline)
        assertEquals(c.tagInk.copy(alpha = 0.4f), t.word)
    }
}
