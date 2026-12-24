package com.nxredux.mobile.ui.components

import com.nxredux.mobile.ui.pad.NxButton
import kotlin.test.Test
import kotlin.test.assertEquals

class HintsKeptTest {
    private val use = Hint(NxButton.A, "Use")
    private val search = Hint(NxButton.X, "Search again")
    private val wrong = Hint(NxButton.Y, "Wrong game?")
    private val back = Hint(NxButton.B, "Back")
    private val all = listOf(NX_SCROLL_HINT, use, search, wrong, back)

    private fun kept(room: Int) = hintsKept(all, all.associateWith { 100 }, gap = 10, room)

    @Test fun allThatFitShow() = assertEquals(all, kept(540))

    @Test fun backGoesFirst() = assertEquals(listOf(NX_SCROLL_HINT, use, search, wrong), kept(539))

    @Test fun thenScroll() = assertEquals(listOf(use, search, wrong), kept(429))

    @Test fun thenFromTheEnd() {
        assertEquals(listOf(use, search), kept(319))
        assertEquals(listOf(use), kept(209))
        assertEquals(emptyList(), kept(99))
    }

    @Test fun whatActsOrAnswersGoesLast() {
        val type = Hint(NxButton.A, "Type"); val search = Hint(NxButton.START, "Search"); val cancel = Hint(NxButton.B, "Cancel")
        val keys = listOf(type, Hint(NxButton.X, "Delete"), Hint(NxButton.Y, "Space"), search, cancel)
        assertEquals(listOf(type, search, cancel), hintsKept(keys, keys.associateWith { 100 }, gap = 10, room = 320))
    }
}
