package com.nxredux.mobile.ui.components

import com.nxredux.mobile.ui.pad.NxButton
import kotlin.test.Test
import kotlin.test.assertEquals

/** An open confirm dialog's pad focus ([DialogFocus]): LEFT and RIGHT light a button, A on Cancel is B. */
class DialogFocusTest {
    @Test fun left_and_right_move_the_light_and_are_taken() {
        assertEquals(1 to null, dialogFocusPress(0, NxButton.RIGHT))
        assertEquals(0 to null, dialogFocusPress(1, NxButton.LEFT))
    }

    @Test fun a_on_cancel_is_b_and_on_the_confirm_a() {
        assertEquals(1 to NxButton.B, dialogFocusPress(1, NxButton.A))
        assertEquals(0 to NxButton.A, dialogFocusPress(0, NxButton.A))
        assertEquals(1 to NxButton.B, dialogFocusPress(1, NxButton.B))
    }

    // The dialog has the focus alone: nothing else reaches the screen under it.
    @Test fun an_open_dialog_takes_every_other_button() {
        assertEquals(0 to null, dialogFocusPress(0, NxButton.L1))
        assertEquals(0 to null, dialogFocusPress(0, NxButton.MENU))
        assertEquals(0 to null, dialogFocusPress(0, NxButton.DOWN))
        assertEquals(0 to null, dialogFocusPress(0, NxButton.UP))
    }

    // Any dialog's text scrolls by the pad with nothing wired by its host: UP and DOWN are its steps, and stay the dialog's.
    @Test fun upAndDownStepTheOpenDialogsTextAndReachNothingUnderIt() {
        val f = DialogFocus()
        val steps = ArrayList<Int>()
        f.opened(scroll = { steps += it })
        assertEquals(null, f.press(NxButton.DOWN))
        assertEquals(null, f.press(NxButton.DOWN))
        assertEquals(null, f.press(NxButton.UP))
        assertEquals(listOf(1, 1, -1), steps)
        assertEquals(0, f.index)                          // the light stays where it was
    }

    // Two dialogs up: the one in front scrolls, the one under it stays where it is until it is in front again.
    @Test fun onlyTheDialogInFrontScrolls() {
        val f = DialogFocus()
        val under = ArrayList<Int>()
        val front = ArrayList<Int>()
        f.opened(scroll = { under += it })
        val over = f.opened(scroll = { front += it })
        f.press(NxButton.DOWN)
        assertEquals(listOf(1), front)
        assertEquals(emptyList(), under)
        f.closed(over)
        f.press(NxButton.UP)
        assertEquals(listOf(-1), under)
    }

    @Test fun an_info_dialogs_one_button_keeps_the_light() {
        assertEquals(0 to null, dialogFocusPress(0, NxButton.RIGHT, count = 1))
        assertEquals(0 to NxButton.A, dialogFocusPress(0, NxButton.A, count = 1))
    }

    @Test fun every_dialog_opens_on_the_confirm_and_none_open_passes_presses() {
        val f = DialogFocus()
        assertEquals(NxButton.RIGHT, f.press(NxButton.RIGHT))   // no dialog: the screen's
        val dialog = f.opened()
        assertEquals(null, f.press(NxButton.RIGHT))
        assertEquals(1, f.index)
        assertEquals(NxButton.B, f.press(NxButton.A))
        f.closed(dialog); f.opened()
        assertEquals(0, f.index)
    }

    // A dialog with a checkbox lets X through to its host, which ticks the box; any other dialog takes X.
    @Test fun xPassesOnlyForADialogWithACheckbox() {
        assertEquals(0 to NxButton.X, dialogFocusPress(0, NxButton.X, check = true))
        assertEquals(0 to null, dialogFocusPress(0, NxButton.X))
        assertEquals(0 to null, dialogFocusPress(0, NxButton.Y, check = true))
    }

    // A dialog over the checkbox one and gone again: X ticks the box once more.
    @Test fun aDialogClosingOverACheckboxGivesXBack() {
        val f = DialogFocus()
        f.opened(check = true)
        val over = f.opened()
        assertEquals(null, f.press(NxButton.X))
        f.closed(over)
        assertEquals(NxButton.X, f.press(NxButton.X))
    }

    // Two dialogs up and the one underneath goes first: the one left keeps its own buttons, checkbox and text.
    @Test fun aDialogClosingUnderAnotherLeavesTheOtherItsOwnButtons() {
        val f = DialogFocus()
        val gone = ArrayList<Int>()
        val under = f.opened(count = 2, scroll = { gone += it })
        f.opened(count = 1, check = true)
        f.closed(under)
        assertEquals(true, f.isOpen)
        assertEquals(null, f.press(NxButton.RIGHT))
        assertEquals(0, f.index)                          // one button: the light stays
        assertEquals(NxButton.X, f.press(NxButton.X))     // its checkbox
        assertEquals(null, f.press(NxButton.DOWN))
        assertEquals(emptyList(), gone)                   // the other's text went with it
    }

    // A tap on the confirm confirms, wherever the pad left the light.
    @Test fun aTappedConfirmIsAEvenWithCancelLit() {
        val f = DialogFocus()
        f.opened()
        f.press(NxButton.RIGHT)
        f.lightConfirm()
        assertEquals(NxButton.A, f.press(NxButton.A))
    }
}
