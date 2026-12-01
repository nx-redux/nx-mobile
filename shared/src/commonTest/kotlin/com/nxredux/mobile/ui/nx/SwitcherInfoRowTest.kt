package com.nxredux.mobile.ui.nx

import com.nxredux.mobile.ui.InfoKind
import com.nxredux.mobile.ui.InfoLine
import kotlin.test.Test
import kotlin.test.assertEquals

class SwitcherInfoRowTest {
    @Test fun infoThatFitsBesideTheHintsExactlyIsOneLine() {
        assertEquals(1, switcherInfoLines(infoWidth = 500f, hintsWidth = 200f, rowWidth = 724f, gap = 24f))
    }

    @Test fun onePixelOverWraps() {
        assertEquals(2, switcherInfoLines(infoWidth = 501f, hintsWidth = 200f, rowWidth = 724f, gap = 24f))
    }

    @Test fun withNoHintsTheWholeRowIsTheInfosAndNoGapIsKept() {
        assertEquals(1, switcherInfoLines(infoWidth = 724f, hintsWidth = 0f, rowWidth = 724f, gap = 24f))
        assertEquals(2, switcherInfoLines(infoWidth = 725f, hintsWidth = 0f, rowWidth = 724f, gap = 24f))
    }

    @Test fun aRowNarrowerThanTheHintsWraps() {
        assertEquals(2, switcherInfoLines(infoWidth = 10f, hintsWidth = 300f, rowWidth = 280f, gap = 24f))
    }

    @Test fun segmentsKeepTheirWordsAndTheTrophyItsCount() {
        val lines = listOf(
            InfoLine(InfoKind.ACHIEVEMENTS, "0 of 132"), InfoLine(InfoKind.NEXT, "Next: Dry Bones Drafting"),
            InfoLine(InfoKind.TIME, "Today, 22m 50s total"),
        )
        assertEquals(
            "[trophy]\u20600\u00A0of\u00A0132\u00A0· Next:\u00A0Dry\u00A0Bones\u00A0Drafting\u00A0· Today,\u00A022m\u00A050s\u00A0total",
            infoAnnotatedString(wholeSegments(lines), INFO_SEPARATOR_KEPT).text,
        )
    }

    @Test fun aReleaseBreaksOnlyBetweenItsYearAndPublisher() {
        val release = listOf(InfoLine(InfoKind.RELEASE, "1998 · Nintendo EAD"))
        assertEquals("1998\u00A0· Nintendo\u00A0EAD", wholeSegments(release).single().text)
    }

    @Test fun genresAreLeftAsPills() {
        val genre = InfoLine(InfoKind.GENRE, "Sports / Soccer")
        assertEquals(genre, wholeSegments(listOf(genre)).single())
    }
}
