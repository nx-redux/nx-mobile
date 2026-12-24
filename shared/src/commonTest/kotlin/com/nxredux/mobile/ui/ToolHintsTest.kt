package com.nxredux.mobile.ui

import com.nxredux.mobile.ui.components.FooterMode
import com.nxredux.mobile.ui.components.hintBarDrawn
import com.nxredux.mobile.ui.components.hintBarShowsHints
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Whether a page's hint bar is drawn, and with its hints. */
class ToolHintsTest {
    // Not drawn means no room either: a pane's bar, kept-height or not, takes nothing.
    @Test fun a_hidden_bar_is_not_drawn_and_keeps_no_room() {
        assertFalse(hintBarDrawn(FooterMode.HINTS, hidden = true, always = false))
        assertTrue(hintBarDrawn(FooterMode.HINTS, hidden = false, always = false))
        assertTrue(hintBarDrawn(FooterMode.HINTS, hidden = true, always = true))   // a pop-up's or Shortcuts' binding bar
    }

    // The keyboard typing into a prompt over the page: the page's bar shows no hints (its room kept, so nothing moves);
    // the keyboard's own bar ([always]) keeps its key hints.
    @Test fun a_bar_under_the_typing_keyboard_shows_no_hints() {
        assertFalse(hintBarShowsHints(typing = true, always = false))
        assertTrue(hintBarShowsHints(typing = true, always = true))
        assertTrue(hintBarShowsHints(typing = false, always = false))
    }

    // Touch only there is no bar whatever the setting: the touch buttons stand in for it.
    @Test fun touch_only_draws_no_bar_either_way() {
        assertFalse(hintBarDrawn(FooterMode.BUTTONS, hidden = false, always = false))
        assertFalse(hintBarDrawn(FooterMode.BUTTONS, hidden = true, always = false))
    }
}
