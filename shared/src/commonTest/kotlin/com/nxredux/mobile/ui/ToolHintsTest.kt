package com.nxredux.mobile.ui

import com.nxredux.mobile.achievements.RaAchievement
import com.nxredux.mobile.achievements.RaAchievementState
import com.nxredux.mobile.achievements.RaGameView
import com.nxredux.mobile.gametime.GameSessions
import com.nxredux.mobile.gametime.GameTotal
import com.nxredux.mobile.library.GameEntry
import com.nxredux.mobile.library.SystemFolder
import com.nxredux.mobile.options.EmulatorPage
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.scraper.ScrapeState
import com.nxredux.mobile.ui.nx.FooterMode
import com.nxredux.mobile.ui.nx.hintBarDrawn
import com.nxredux.mobile.ui.nx.hintBarShowsHints
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Layouts → Button hints on Settings and every page reached from the Tools tab, in one pane or two. */
class ToolHintsTest {
    private val raGame = RaGameView("h", 1, "G", null, 0, 1, 0)
    private val achievement = RaAchievement(1, "A", "", 5, "", RaAchievementState.LOCKED, null, null, 0f, 0f, null)
    private val emulatorPage = EmulatorPage("GBA", "gpsp", "gpSP", emptyList(), emptyList(), forGame = false, gameFileExists = false)
    private val gba = SystemFolder("Game Boy Advance", "GBA", null, emptyList())
    private val listed = Listed(gba, GameEntry(ContentRef("r/a.gba"), "a.gba", "A", folder = ContentRef("r"), sourceId = "home", relativeDir = "Roms/GBA"))

    private val toolPages: List<Screen> = listOf(
        // NX Settings: the pages the tools follow.
        Screen.SettingsMenu(SettingsSection.entries),
        Screen.Settings(SettingsSection.APPEARANCE, emptyList()),
        Screen.EmulatorList(emptyList()),
        Screen.EmulatorConsoles("gpsp", "gpSP", listOf("GBA")),
        Screen.EmulatorOptions(emulatorPage, emptyList()),
        // RetroAchievements and its Achievements browser, Settings, Profile and download page.
        Screen.RetroAchievements,
        Screen.RaConsoles(emptyList()), Screen.RaGames("GB", emptyList()), Screen.RaGame(raGame, emptyList()),
        Screen.RaAchievement(raGame, achievement),
        Screen.RaSettings(emptyList()), Screen.RaSettings(emptyList(), signingIn = true),
        Screen.RaProfile, Screen.RaDownload(),
        // Game Tracker and a game's sessions.
        Screen.GameTime(emptyList(), 0L),
        Screen.GameTimeSessions(GameTotal(1, "Tetris", "GB", "/Roms/GB/Tetris.gb", 60_000, 2, 0), GameSessions(emptyList())),
        // Artwork & Metadata.
        Screen.Artwork(emptyList(), emptyList()), Screen.ArtworkConsoles(emptyList()), Screen.ArtworkSettings(emptyList()),
        Screen.ArtworkReset(emptyList()), Screen.ArtworkProgress(ScrapeState()),
        Screen.CheatDb(), Screen.DeviceSync,
        // All Apps: the drawer and the Android games picker.
        Screen.ToolApps(emptyList(), AppPick.TOOLS), Screen.ToolApps(emptyList(), AppPick.GAMES),
    )

    private val otherPages: List<Screen> = listOf(
        Screen.Systems(emptyList()), Screen.Games(ListSource.AllGames, emptyList()), Screen.Loading, Screen.KidsHome,
        // A game's own Game Settings is a modal: its footer is its own.
        Screen.EmulatorOptions(emulatorPage.copy(forGame = true), emptyList(), game = listed),
    )

    @Test fun every_tool_page_hides_its_hint_bar_with_button_hints_hidden() {
        for (s in toolPages) assertTrue(pageHintBarHidden(s, buttonHints = false), "$s")
    }

    @Test fun every_tool_page_keeps_its_hint_bar_with_button_hints_shown() {
        for (s in toolPages) assertFalse(pageHintBarHidden(s, buttonHints = true), "$s")
    }

    @Test fun the_launcher_pages_and_the_game_settings_modal_keep_their_own_rule() {
        for (s in otherPages) {
            assertFalse(pageHintBarHidden(s, buttonHints = false), "$s")
            assertFalse(pageHintBarHidden(s, buttonHints = true), "$s")
        }
    }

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
