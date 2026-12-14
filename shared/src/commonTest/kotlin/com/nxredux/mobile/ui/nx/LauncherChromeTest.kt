package com.nxredux.mobile.ui.nx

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

    // Layouts → Netplay hint hides its hint alone; the bar stays.
    @Test fun the_netplay_row_hides_its_hint_alone() {
        assertEquals(LauncherChrome(netplayHint = false), launcherChromeFor(true, pad, netplayHint = false))
    }

    // The Layouts toggles ride the chrome whatever the footer mode.
    @Test fun toggles_ride_the_chrome_in_every_footer_mode() {
        val toggles = LayoutToggles.ALL.copy(tabWords = false, home = InfoShown.NONE)
        for (mode in FooterMode.entries) assertEquals(toggles, launcherChromeFor(true, mode, toggles = toggles).toggles, mode.name)
    }

    // Touch only, there is no hint bar at all: Netplay leads the game's menu.
    @Test fun touch_only_moves_netplay_to_the_menu() {
        assertEquals(false, launcherChromeFor(true, touch).netplayHint)
        assertEquals(true, launcherChromeFor(true, pad).netplayHint)
    }

    // [LauncherChrome.emptyBarRoom]: Button hints Off with buttons to press hides the bar's hints. Touch only has no
    // hints to hide.
    @Test fun the_empty_bar_room_is_hints_hidden_with_buttons_to_press() {
        assertEquals(false, launcherChromeFor(false, touch).emptyBarRoom)
        assertEquals(true, launcherChromeFor(false, pad).emptyBarRoom)
        assertEquals(false, launcherChromeFor(true, pad).emptyBarRoom)
    }
}
