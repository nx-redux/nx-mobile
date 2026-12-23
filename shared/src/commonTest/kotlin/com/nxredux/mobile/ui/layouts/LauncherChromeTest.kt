package com.nxredux.mobile.ui.layouts

import com.nxredux.mobile.ui.components.FooterMode
import kotlin.test.Test
import kotlin.test.assertEquals

class LauncherChromeTest {
    private val touch = FooterMode.BUTTONS
    private val pad = FooterMode.HINTS

    // With a pad: Button hints follows its setting; the hints hidden take Netplay with them (the game's menu offers it).
    @Test fun with_a_pad_button_hints_follow_their_setting() {
        assertEquals(LauncherChrome(buttonHints = false, netplayHint = false), launcherChromeFor(false, pad))
        assertEquals(LauncherChrome(), launcherChromeFor(true, pad))
    }

    // Touch only: no bar shows, Netplay moves to the game's menu.
    @Test fun touch_only_no_bar_shows() {
        assertEquals(LauncherChrome(buttonHints = false, netplayHint = false, noBar = true), launcherChromeFor(false, touch))
        assertEquals(LauncherChrome(netplayHint = false, noBar = true), launcherChromeFor(true, touch))
    }

    @Test fun the_netplay_row_hides_its_hint_alone() {
        assertEquals(LauncherChrome(netplayHint = false), launcherChromeFor(true, pad, netplayHint = false))
    }

    @Test fun the_empty_bar_room_is_hints_hidden_with_buttons_to_press() {
        assertEquals(false, launcherChromeFor(false, touch).emptyBarRoom)
        assertEquals(true, launcherChromeFor(false, pad).emptyBarRoom)
        assertEquals(false, launcherChromeFor(true, pad).emptyBarRoom)
    }
}
