package com.nxredux.mobile.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Which slow launches show the menu's loading overlay: the ones with no wait of their own on screen. */
class LaunchWaitTest {
    @Test fun a_game_picked_in_the_menu_shows_it() = assertTrue(launchShowsWait(fromShortcut = false, netplay = false))

    @Test fun a_phone_shortcuts_game_has_its_cover() = assertFalse(launchShowsWait(fromShortcut = true, netplay = false))

    @Test fun a_netplay_game_has_its_sheet() = assertFalse(launchShowsWait(fromShortcut = false, netplay = true))

    @Test fun a_switcher_launch_waits_longer_than_any_other() {
        assertEquals(3_000L, launchWaitMs(fromSwitcher = true))
        assertEquals(300L, launchWaitMs(fromSwitcher = false))
    }
}
