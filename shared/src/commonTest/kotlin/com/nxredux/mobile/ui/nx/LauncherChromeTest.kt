package com.nxredux.mobile.ui.nx

import kotlin.test.Test
import kotlin.test.assertEquals

class LauncherChromeTest {
    private val touch = FooterMode.BUTTONS
    private val pad = FooterMode.HINTS

    // With a pad: Page title and Button hints follow their settings; the hints hidden take Netplay with them (the
    // game's menu offers it), and Recent and Search become icons.
    @Test fun with_a_pad_page_title_and_button_hints_follow_their_settings() {
        val noBar = LauncherChrome(buttonHints = false, netplayHint = false, topIcons = true)
        assertEquals(noBar.copy(listTitle = false), launcherChromeFor(false, false, pad))
        assertEquals(LauncherChrome(listTitle = false, buttonHints = true), launcherChromeFor(false, true, pad))
        assertEquals(noBar, launcherChromeFor(true, false, pad))
        assertEquals(LauncherChrome(), launcherChromeFor(true, true, pad))
    }

    // Touch only: a game list's title follows Page title; no bar shows, Netplay moves to the game's menu.
    @Test fun touch_only_the_title_follows_page_title_and_no_bar_shows() {
        val noBar = LauncherChrome(buttonHints = false, netplayHint = false, topIcons = true, noBar = true)
        assertEquals(noBar.copy(listTitle = false), launcherChromeFor(false, false, touch))
        assertEquals(noBar, launcherChromeFor(true, false, touch))
        assertEquals(LauncherChrome(listTitle = false, netplayHint = false, topIcons = true, noBar = true), launcherChromeFor(false, true, touch))
        assertEquals(LauncherChrome(netplayHint = false, topIcons = true, noBar = true), launcherChromeFor(true, true, touch))
    }

    // Layouts → Netplay hint hides its hint alone; the bar stays.
    @Test fun the_netplay_row_hides_its_hint_alone() {
        assertEquals(LauncherChrome(netplayHint = false), launcherChromeFor(true, true, pad, netplayHint = false))
    }

    // Extra info is no way round the menu: hidden, it is hidden in every footer mode (touch only included).
    @Test fun extra_info_follows_the_setting_in_every_footer_mode() {
        for (mode in FooterMode.entries) {
            assertEquals(false, launcherChromeFor(true, true, mode, extraInfo = false).extraInfo, mode.name)
            assertEquals(true, launcherChromeFor(false, false, mode, extraInfo = true).extraInfo, mode.name)
        }
    }

    // Touch only, there is no hint bar at all: Netplay leads the game's menu.
    @Test fun touch_only_moves_netplay_to_the_menu() {
        assertEquals(false, launcherChromeFor(true, true, touch).netplayHint)
        assertEquals(true, launcherChromeFor(true, true, pad).netplayHint)
    }

    // [LauncherChrome.emptyBarRoom]: hints Button hints hid with buttons to press; touch only has no hints to hide (the
    // bar's room stays all the same, [com.nxredux.mobile.ui.gameListBody]).
    @Test fun the_empty_bar_room_is_hints_hidden_with_buttons_to_press() {
        assertEquals(false, launcherChromeFor(true, false, touch).emptyBarRoom)
        assertEquals(true, launcherChromeFor(true, false, pad).emptyBarRoom)
        assertEquals(false, launcherChromeFor(true, true, pad).emptyBarRoom)
    }
}
