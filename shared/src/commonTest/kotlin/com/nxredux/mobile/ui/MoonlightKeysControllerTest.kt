package com.nxredux.mobile.ui

import com.nxredux.mobile.moonlight.DEFAULT_PAD_BUTTONS
import com.nxredux.mobile.moonlight.PadButton
import com.nxredux.mobile.moonlight.PadButtons
import com.nxredux.mobile.ui.nx.ListSelection
import com.nxredux.mobile.ui.nx.NxButton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MoonlightKeysControllerTest {
    private class Pad(initial: List<PadButton>) : PadButtons {
        override val buttons = MutableStateFlow(initial)
        override fun set(buttons: List<PadButton>) { this.buttons.value = buttons }
        override fun reset() { buttons.value = DEFAULT_PAD_BUTTONS }
    }

    private class Rig(initial: List<PadButton>) {
        val pad = Pad(initial)
        val screen = MutableStateFlow<Screen>(Screen.Systems(emptyList()))
        val selection = MutableStateFlow(ListSelection(0, 0))
        val error = MutableStateFlow<String?>(null)
        val notices = mutableListOf<String>()
        var left = 0
        val c = MoonlightKeysController(screen, selection, error, { notices += it }, pad).also { it.open { left++ } }
        val page: Screen.MoonlightKeys get() = screen.value as Screen.MoonlightKeys
        fun press(vararg b: NxButton) = b.forEach { c.onButton(screen.value, it) }
        fun type(text: String) = c.draft(text)
        val labels get() = pad.buttons.value.map { it.label }
    }

    private val three = listOf(PadButton("a", "A", "a"), PadButton("b", "B", "Ctrl+B"), PadButton("c", "C", "c"))

    @Test fun listsTheButtonsThenAddAndBackLeaves() {
        val r = Rig(three)
        assertEquals(4, r.selection.value.count)
        r.press(NxButton.B)
        assertEquals(1, r.left)
    }

    @Test fun addingAsksForALabelThenKeysAndSaves() {
        val r = Rig(three)
        r.press(NxButton.X)
        assertEquals("Button label", (r.page.modal as MoonlightKeysModal.Edit).title)
        r.type("Copy all"); r.press(NxButton.A)
        assertEquals("Keys or macro", (r.page.modal as MoonlightKeysModal.Edit).title)
        r.type("Ctrl+A, Ctrl+C"); r.press(NxButton.A)
        assertNull(r.page.modal)
        assertEquals(listOf("A", "B", "C", "Copy all"), r.labels)
        assertEquals("Ctrl+A, Ctrl+C", r.pad.buttons.value.last().script)
        assertEquals(3, r.selection.value.index)
        assertEquals(listOf("Saved Copy all"), r.notices)
    }

    @Test fun aBadScriptStaysOpenWithTheReasonAndNothingSaves() {
        val r = Rig(three)
        r.press(NxButton.X)
        r.type("X"); r.press(NxButton.A)
        r.type("Ctrl+nope"); r.press(NxButton.A)
        assertEquals("Unknown key “nope”", r.error.value)
        assertIs<MoonlightKeysModal.Edit>(r.page.modal)
        assertEquals(3, r.pad.buttons.value.size)
    }

    @Test fun anEmptyLabelIsRefusedAndBOnTheScriptReturnsToTheLabel() {
        val r = Rig(three)
        r.press(NxButton.X)
        r.press(NxButton.A)
        assertEquals("Give the button a name", r.error.value)
        r.type("Z"); r.press(NxButton.A)
        r.press(NxButton.B)
        val edit = r.page.modal as MoonlightKeysModal.Edit
        assertEquals(MoonlightKeysModal.Edit.Field.LABEL, edit.step)
        assertEquals("Z", edit.label)
        r.press(NxButton.B)
        assertNull(r.page.modal)
        assertEquals(0, r.left)
    }

    @Test fun editingKeepsTheIdAndPosition() {
        val r = Rig(three)
        r.press(NxButton.DOWN, NxButton.A)
        assertEquals("B", (r.page.modal as MoonlightKeysModal.Edit).draft)
        r.type("Bold"); r.press(NxButton.A)
        r.type("Ctrl+B, Ctrl+I"); r.press(NxButton.A)
        assertEquals(PadButton("b", "Bold", "Ctrl+B, Ctrl+I"), r.pad.buttons.value[1])
        assertEquals(3, r.pad.buttons.value.size)
    }

    @Test fun movingAndDeletingFollowTheRowsMenu() {
        val r = Rig(three)
        r.press(NxButton.DOWN, NxButton.MENU)
        val menu = r.page.modal as MoonlightKeysModal.Menu
        assertEquals(listOf(MoonlightKeysAction.EDIT, MoonlightKeysAction.MOVE_UP, MoonlightKeysAction.MOVE_DOWN, MoonlightKeysAction.DELETE, MoonlightKeysAction.HELP), menu.actions)
        r.c.selectModal(menu.actions.indexOf(MoonlightKeysAction.MOVE_UP)); r.press(NxButton.A)
        assertEquals(listOf("B", "A", "C"), r.labels)
        assertEquals(0, r.selection.value.index)
        r.press(NxButton.MENU)
        r.c.selectModal((r.page.modal as MoonlightKeysModal.Menu).actions.indexOf(MoonlightKeysAction.DELETE)); r.press(NxButton.A)
        assertIs<MoonlightKeysModal.Confirm>(r.page.modal)
        r.press(NxButton.A)
        assertEquals(listOf("A", "C"), r.labels)
        assertTrue(r.notices.last().startsWith("Deleted"))
    }

    @Test fun theFirstRowCannotMoveUpAndTheAddRowOffersAddHelpAndReset() {
        assertEquals(listOf(MoonlightKeysAction.EDIT, MoonlightKeysAction.MOVE_DOWN, MoonlightKeysAction.DELETE, MoonlightKeysAction.HELP), moonlightKeysActions(0, 3))
        assertEquals(listOf(MoonlightKeysAction.ADD, MoonlightKeysAction.HELP, MoonlightKeysAction.RESET), moonlightKeysActions(3, 3))
    }

    @Test fun resetBringsTheDefaultsBackAfterAsking() {
        val r = Rig(three)
        r.press(NxButton.DOWN, NxButton.DOWN, NxButton.DOWN, NxButton.MENU)
        r.c.selectModal(2); r.press(NxButton.A)
        assertEquals(MoonlightKeysConfirm.RESET, (r.page.modal as MoonlightKeysModal.Confirm).what)
        r.press(NxButton.B)
        assertEquals(three, r.pad.buttons.value)
        r.press(NxButton.MENU); r.c.selectModal(2); r.press(NxButton.A); r.press(NxButton.A)
        assertEquals(DEFAULT_PAD_BUTTONS, r.pad.buttons.value)
    }

    @Test fun noMoreThanTheMostButtons() {
        val full = (1..PadButton.MAX_BUTTONS).map { PadButton("i$it", "B$it", "a") }
        val r = Rig(full)
        r.press(NxButton.X); r.type("New"); r.press(NxButton.A); r.type("b"); r.press(NxButton.A)
        assertEquals("At most ${PadButton.MAX_BUTTONS} buttons", r.error.value)
        assertEquals(PadButton.MAX_BUTTONS, r.pad.buttons.value.size)
    }

    @Test fun anInvalidSavedScriptShowsItsReasonOnTheRow() {
        assertEquals("Unknown key “x1”", moonlightKeysLine(PadButton("z", "Z", "x1")).text)
        assertEquals("Ctrl+C", moonlightKeysLine(PadButton("z", "Z", "Ctrl+C")).text)
    }
}
