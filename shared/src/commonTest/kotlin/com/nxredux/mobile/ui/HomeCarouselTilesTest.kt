package com.nxredux.mobile.ui

import com.nxredux.mobile.library.GameEntry
import com.nxredux.mobile.library.SystemFolder
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.storage.ResumeInfo
import com.nxredux.mobile.ui.nx.HomeShelf
import com.nxredux.mobile.ui.nx.homeCarouselMenu
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HomeCarouselTilesTest {
    private val gb = SystemFolder("Game Boy", "GB", null, emptyList(), null, null, "Game Boy (GB)", false)
    private fun g(name: String) =
        Listed(gb, GameEntry(ContentRef("r/$name"), "$name.gb", name, folder = ContentRef("f"), sourceId = "home", relativeDir = "Roms/Game Boy (GB)"))
    private val a = g("Advance Wars")
    private val t1 = ToolRow(ToolKind.SETTINGS, "Settings", null)

    // Only rows with a menu take a long press: Pick a game doesn't (Grid Home's menu = false).
    @Test fun long_press_only_on_rows_with_a_menu() {
        assertTrue(homeCarouselMenu(MainRow.Continue(a, ResumeInfo.NONE)))
        assertTrue(homeCarouselMenu(MainRow.Pin(a)))
        assertTrue(homeCarouselMenu(MainRow.Shelf(a, HomeShelf.NEW)))
        assertTrue(homeCarouselMenu(MainRow.PinnedTool(t1)))
        assertFalse(homeCarouselMenu(MainRow.PickAGame))
        assertFalse(homeCarouselMenu(null))
    }

    // A hidden tab can be opened from MENU: every row takes a long press, so touch alone reaches the hidden-tab menu.
    @Test fun a_hidden_tab_gives_pick_a_game_a_long_press() {
        assertTrue(homeCarouselMenu(MainRow.PickAGame, tabMenu = true))
        assertTrue(homeCarouselMenu(MainRow.Pin(a), tabMenu = true))
        assertFalse(homeCarouselMenu(null, tabMenu = true))
    }
}
