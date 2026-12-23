package com.nxredux.mobile.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nxredux.mobile.ui.theme.NxColors
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class NxTagPillTest {
    private val colors = NxColors()
    private val at1 = Density(1f, fontScale = 1f)
    private fun near(want: Float, got: Dp) = assertEquals(want, got.value, 0.001f)

    // --- The one size ---

    @Test fun the_one_size_is_10_4_on_a_12_8_line_padded_6_4_by_1_6_so_16_tall_and_9_6_after_its_name() {
        val size = nxTagSize()
        assertEquals(10.4f, size.textSp, 0.001f)
        assertEquals(12.8f, size.lineSp, 0.001f)
        near(6.4f, size.padX)
        near(1.6f, size.padY)
        near(9.6f, size.gap)
        near(16f, size.height)
        near(16f, NX_TAG_HEIGHT)
        assertEquals(1.dp, NX_TAG_OUTLINE)
    }

    @Test fun a_row_as_tall_as_the_pill_or_taller_leaves_the_tag_alone() {
        for (row in listOf(16f, 20f, 26.7f, 53f)) assertEquals(nxTagSize(), nxTagSize(row.dp), "row $row")
    }

    @Test fun a_shorter_row_shrinks_the_whole_tag_to_it() {
        val size = nxTagSize(12.dp)
        near(12f, size.height)
        assertEquals(10.4f * 0.75f, size.textSp, 0.001f)
        assertEquals(12.8f * 0.75f, size.lineSp, 0.001f)
        near(6.4f * 0.75f, size.padX)
        near(1.6f * 0.75f, size.padY)
        near(9.6f * 0.75f, size.gap)
    }

    @Test fun a_tag_never_grows_beside_a_bigger_name() {
        assertEquals(nxTagSize(), nxTagSize(nxTagRowHeight(40.sp, at1)))
        assertEquals(nxTagSize(), nxTagSize(Dp.Unspecified))
    }

    // --- The row a tag sits in ---

    @Test fun a_one_line_text_is_as_tall_as_the_fonts_own_line() {
        near(12f * 1.326f, nxTagRowHeight(12.sp, at1))
        near(16f * 1.326f, nxTagRowHeight(TextStyle(fontSize = 16.sp), at1))
        // A line height the text trims (the default) does not hold a one-line text to it.
        near(12f * 1.326f, nxTagRowHeight(TextStyle(fontSize = 12.sp, lineHeight = 12.sp), at1))
    }

    @Test fun a_style_that_keeps_its_whole_line_is_that_line_tall() {
        near(20f, nxTagRowHeight(16.sp, at1, wholeLine = 20.sp))
        val whole = TextStyle(fontSize = 16.sp, lineHeight = 20.sp, lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None))
        near(20f, nxTagRowHeight(whole, at1))
    }

    @Test fun the_genre_on_a_12_sp_info_line_shrinks_a_hair_and_on_a_14_sp_line_not_at_all() {
        near(12f * 1.326f, nxTagSize(nxTagRowHeight(12.sp, at1)).height)
        assertEquals(nxTagSize(), nxTagSize(nxTagRowHeight(14.sp, at1)))
    }

    // The tag is pinned but the line it sits in follows the system font size: the row is the line as drawn.
    @Test fun a_line_that_follows_the_font_scale_gives_its_drawn_height() {
        val small = Density(1f, fontScale = 0.85f)
        val large = Density(1f, fontScale = 1.3f)
        near(12f * 0.85f * 1.326f, nxTagRowHeight(12.sp, small))
        near(12f * 0.85f * 1.326f, nxTagSize(nxTagRowHeight(12.sp, small)).height)
        near(20f * 0.85f, nxTagRowHeight(16.sp, small, wholeLine = 20.sp))
        assertEquals(nxTagSize(), nxTagSize(nxTagRowHeight(12.sp, large)))
        // A pinned size is the same row at every font scale.
        near(16f * 1.326f, nxTagRowHeight((16f / 0.85f).sp, small))
    }

    // --- Pinned ---

    @Test fun the_word_keeps_its_size_whatever_the_font_scale() {
        for (scale in listOf(0.85f, 1f, 1.3f)) {
            val style = nxTagTextStyle(FontFamily.Default, scale)
            assertEquals(10.4f, style.fontSize.value * scale, 0.001f)
            assertEquals(12.8f, style.lineHeight.value * scale, 0.001f)
        }
        val small = nxTagTextStyle(FontFamily.Default, 1.3f, nxTagSize(12.dp))
        assertEquals(7.8f, small.fontSize.value * 1.3f, 0.001f)
    }

    // --- Colours by kind ---

    @Test fun a_row_tag_is_the_secondary_ink_word_and_outline_alike() {
        val tag = nxTagColors(colors, NxTagKind.LABEL)
        assertEquals(colors.inkDim, tag.word)
        assertEquals(colors.inkDim, tag.outline)
        assertNull(tag.fill)
        assertEquals(Color(0xFFD8D8D8).copy(alpha = 0.38f), tag.word)
    }

    @Test fun on_the_accent_pill_a_row_tag_is_the_on_pill_ink_at_70_percent() {
        val tag = nxTagColors(colors, NxTagKind.LABEL, onAccentPill = true)
        assertEquals(colors.onAccent.copy(alpha = 0.70f), tag.word)
        assertEquals(tag.word, tag.outline)
        assertNull(tag.fill)
    }

    @Test fun a_row_tag_never_takes_the_accent() {
        val red = NxColors(accent = Color.Red)
        assertEquals(nxTagColors(colors, NxTagKind.LABEL), nxTagColors(red, NxTagKind.LABEL))
        assertEquals(nxTagColors(colors, NxTagKind.LABEL, onAccentPill = true), nxTagColors(red, NxTagKind.LABEL, onAccentPill = true))
    }

    @Test fun a_name_badge_is_the_accent_its_outline_at_70_percent() {
        val red = NxColors(accent = Color.Red)
        val tag = nxTagColors(red, NxTagKind.NAME_BADGE)
        assertEquals(Color.Red, tag.word)
        assertEquals(Color.Red.copy(alpha = 0.7f), tag.outline)
        assertNull(tag.fill)
    }

    @Test fun a_genre_is_filled_ink_with_a_black_word_and_no_outline_whatever_the_accent() {
        for (c in listOf(colors, NxColors(accent = Color.Red))) {
            assertEquals(NxTagColors(word = Color(0xFF000000), outline = null, fill = Color(0xFFD8D8D8)), nxTagColors(c, NxTagKind.GENRE))
        }
    }

    // An unselected Grid tile draws its lines in the ink at an alpha: the tag fades with them.
    @Test fun a_see_through_line_fades_its_tag() {
        val genre = nxTagColors(colors, NxTagKind.GENRE, alpha = 0.4f)
        assertEquals(colors.tagFill.copy(alpha = 0.4f), genre.fill)
        assertEquals(colors.tagInk.copy(alpha = 0.4f), genre.word)
        val badge = nxTagColors(colors, NxTagKind.NAME_BADGE, alpha = 0.5f)
        assertEquals(colors.accent.copy(alpha = 0.5f), badge.word)
        val outline = colors.accent.copy(alpha = 0.7f)
        assertEquals(outline.copy(alpha = outline.alpha * 0.5f), badge.outline)
        assertEquals(nxTagColors(colors, NxTagKind.GENRE), nxTagColors(colors, NxTagKind.GENRE, alpha = 1f))
    }

    // --- The word's place ---

    @Test fun the_capitals_sit_in_the_pills_middle_wherever_the_baseline_is() {
        // A 42 px pill, capitals 20 px tall: 11 px over them and 11 under, so the baseline is at 31.
        for (baseline in listOf(24, 27, 30)) {
            val top = nxTagWordTop(height = 42, capitals = 20f, baseline = baseline)
            assertEquals(31, top + baseline, "baseline $baseline")
        }
    }
}
