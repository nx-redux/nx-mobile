package com.nxredux.mobile.ui

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.nxredux.mobile.achievements.RaGameView
import com.nxredux.mobile.library.GameEntry
import com.nxredux.mobile.library.SystemFolder
import com.nxredux.mobile.options.EmulatorPage
import com.nxredux.mobile.runner.ContentRef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Settings splits into categories | options on a wide landscape window. */
class SettingsSplitTest {
    @Test fun wideLandscapeWindowsSplit() {
        assertTrue(settingsSplit(DpSize(840.dp, 360.dp)))   // Flip, 21:9
        assertTrue(settingsSplit(DpSize(960.dp, 432.dp)))   // 20:9 phone
        assertTrue(settingsSplit(DpSize(751.dp, 475.dp)))
        assertTrue(settingsSplit(DpSize(933.dp, 704.dp)))   // the unfolded Fold, landscape
    }

    @Test fun portraitAndNarrowWindowsKeepOnePage() {
        assertFalse(settingsSplit(DpSize(360.dp, 840.dp)))
        assertFalse(settingsSplit(DpSize(704.dp, 933.dp)))  // the Fold, portrait
        assertFalse(settingsSplit(DpSize(560.dp, 360.dp)))  // landscape but under 600 dp wide
        assertFalse(settingsSplit(DpSize(620.dp, 520.dp)))  // barely landscape
        assertFalse(settingsSplit(DpSize.Zero))             // not measured yet
    }

    @Test fun theMenuIsTheLeftPaneAndEveryPageTheRight() {
        assertEquals(SettingsPane.LEFT, settingsPane(Screen.SettingsMenu(SettingsSection.entries)))
        assertEquals(SettingsPane.RIGHT, settingsPane(Screen.Settings(SettingsSection.APPEARANCE, emptyList())))
        assertEquals(SettingsPane.RIGHT, settingsPane(Screen.Settings(SettingsSection.MAIN_MENU, emptyList())))
        assertEquals(SettingsPane.RIGHT, settingsPane(Screen.EmulatorList(emptyList())))
        assertEquals(SettingsPane.RIGHT, settingsPane(Screen.EmulatorConsoles("gpsp", "gpSP", listOf("GBA"))))
        val page = EmulatorPage("GBA", "gpsp", "gpSP", emptyList(), emptyList(), forGame = false, gameFileExists = false)
        assertEquals(SettingsPane.RIGHT, settingsPane(Screen.EmulatorOptions(page, emptyList())))
        // A game's own Game Settings (from its menu) is drawn whole: it is not under a category.
        val gba = SystemFolder("Game Boy Advance", "GBA", null, emptyList())
        val game = Listed(gba, GameEntry(ContentRef("r/a.gba"), "a.gba", "A", folder = ContentRef("r"), sourceId = "home", relativeDir = "Roms/GBA"))
        assertNull(settingsPane(Screen.EmulatorOptions(page, emptyList(), game = game)))
        assertNull(settingsPane(Screen.Systems(emptyList())))
        assertNull(settingsPane(Screen.RaSettings(emptyList())))   // a Tools page, not a Settings category
        assertNull(settingsPane(Screen.Loading))
    }

    @Test fun aGamesOwnSettingsIsAModalAndNeverAPane() {
        val gba = SystemFolder("Game Boy Advance", "GBA", null, emptyList())
        val game = Listed(gba, GameEntry(ContentRef("r/a.gba"), "a.gba", "A", folder = ContentRef("r"), sourceId = "home", relativeDir = "Roms/GBA"))
        val page = EmulatorPage("GBA", "gpsp", "gpSP", emptyList(), emptyList(), forGame = true, gameFileExists = false)
        val gameSettings = Screen.EmulatorOptions(page, emptyList(), game = game)
        val consoleWide = Screen.EmulatorOptions(page.copy(forGame = false), emptyList())
        assertTrue(gameSettingsModal(gameSettings))
        assertTrue(gameSettingsModal(gameSettings.copy(category = "video")))   // its sub-pages open inside the modal
        assertFalse(gameSettingsModal(consoleWide))
        assertFalse(gameSettingsModal(Screen.Settings(SettingsSection.APPEARANCE, emptyList())))
        val wide = DpSize(933.dp, 704.dp)
        assertFalse(settingsSplitView(wide, gameSettings))                     // drawn the same on every window
        assertTrue(settingsSplitView(wide, consoleWide))                       // an emulator's own page: the right pane
        assertTrue(settingsSplitView(wide, Screen.SettingsMenu(SettingsSection.entries)))
        assertFalse(settingsSplitView(DpSize(704.dp, 933.dp), consoleWide))    // portrait: one page
        assertFalse(settingsSplitView(wide, Screen.Systems(emptyList())))
    }

    @Test fun theRetroAchievementsLevelsSitBesideTheirParentOnTheSameWindows() {
        val ra = Screen.RaSettings(emptyList())
        val game = RaGameView("h", 1, "G", null, 0, 1, 0)
        val achievement = com.nxredux.mobile.achievements.RaAchievement(1, "A", "", 5, "", com.nxredux.mobile.achievements.RaAchievementState.LOCKED, null, null, 0f, 0f, null)
        val levels = listOf(ra, ra.copy(signingIn = true), Screen.RaConsoles(emptyList()), Screen.RaGames("GB", emptyList()), Screen.RaGame(game, emptyList()), Screen.RaAchievement(game, achievement))
        for (s in levels) {
            assertTrue(raSplitView(DpSize(933.dp, 704.dp), s))          // the unfolded Fold, landscape
            assertTrue(raSplitView(DpSize(840.dp, 360.dp), s))
            assertFalse(raSplitView(DpSize(704.dp, 933.dp), s))         // portrait: one page
            assertFalse(raSplitView(DpSize(560.dp, 360.dp), s))         // the cover screen and narrow windows
            assertTrue(twoPaneView(DpSize(933.dp, 704.dp), s))
            assertFalse(twoPaneView(DpSize(560.dp, 360.dp), s))
        }
        assertFalse(raSplitView(DpSize(933.dp, 704.dp), Screen.RetroAchievements))   // the page is drawn whole
        assertFalse(raSplitView(DpSize(933.dp, 704.dp), Screen.Settings(SettingsSection.SYSTEM, emptyList())))
        assertTrue(twoPaneView(DpSize(933.dp, 704.dp), Screen.Settings(SettingsSection.SYSTEM, emptyList())))
        assertFalse(twoPaneView(DpSize(933.dp, 704.dp), Screen.RetroAchievements))
        // The page's row the left pane highlights: Settings beside the settings, Achievements beside the consoles.
        assertEquals(RaAction.SETTINGS, RaAction.entries[raPageRow(ra)!!])
        assertEquals(RaAction.ACHIEVEMENTS, RaAction.entries[raPageRow(Screen.RaConsoles(emptyList()))!!])
        assertNull(raPageRow(Screen.RaGames("GB", emptyList())))
        assertNull(raPageRow(Screen.RaGame(game, emptyList())))
    }

    @Test fun aGamesSessionsSitBesideTheTrackerOnTheSameWindows() {
        val game = com.nxredux.mobile.gametime.GameTotal(1, "Tetris", "GB", "/Roms/GB/Tetris.gb", 60_000, 2, 0)
        val s = Screen.GameTimeSessions(game, com.nxredux.mobile.gametime.GameSessions(emptyList()))
        assertTrue(gameTimeSplitView(DpSize(933.dp, 704.dp), s)); assertTrue(twoPaneView(DpSize(933.dp, 704.dp), s))
        assertFalse(gameTimeSplitView(DpSize(704.dp, 933.dp), s))           // portrait: one page
        assertFalse(gameTimeSplitView(DpSize(560.dp, 360.dp), s))           // narrow: one page
        assertFalse(gameTimeSplitView(DpSize(933.dp, 704.dp), Screen.GameTime(emptyList(), 0L)))   // the list is drawn whole, no preview
    }

    @Test fun theArtworkPagesSitOnSettingsStageOnTheSameWindows() {
        val settings = Screen.ArtworkSettings(emptyList())
        val pages = listOf(
            Screen.Artwork(emptyList(), emptyList()),
            Screen.ArtworkConsoles(emptyList()), Screen.ArtworkProgress(com.nxredux.mobile.scraper.ScrapeState()), settings,
            settings.copy(signingIn = true), settings.copy(confirmOptimize = true), Screen.ArtworkReset(emptyList()),
        )
        for (s in pages) {
            assertTrue(artworkSplitView(DpSize(933.dp, 704.dp), s))      // the unfolded Fold, landscape
            assertTrue(artworkSplitView(DpSize(840.dp, 360.dp), s))
            assertFalse(artworkSplitView(DpSize(704.dp, 933.dp), s))     // portrait: one page
            assertFalse(artworkSplitView(DpSize(560.dp, 360.dp), s))     // the cover screen and narrow windows
            assertFalse(twoPaneView(DpSize(933.dp, 704.dp), s))          // Settings' background: no centred watermark to move
        }
        assertFalse(artworkSplitView(DpSize(933.dp, 704.dp), Screen.RetroAchievements))
    }

    @Test fun theWatermarkCentresOnTheRightPaneWhenSplit() {
        assertEquals(0f, settingsMarkShift(split = false))
        assertEquals(0.175f, settingsMarkShift(split = true), 1e-6f)   // 0.35 + 0.65 / 2 - 0.5 of the width
    }

    // The app drawer is a tool (Apps → App Drawer), never a Settings pane.
    @Test fun theAppDrawerIsNoSettingsPage() {
        val drawer = Screen.ToolApps(emptyList())
        assertNull(settingsPane(drawer))
        assertNull(settingsCategoryOf(drawer))
    }

    @Test fun eachPageBelongsToItsTopCategory() {
        assertEquals(SettingsSection.MAIN_MENU, settingsCategoryOf(Screen.Settings(SettingsSection.MAIN_MENU, emptyList())))   // its own category
        assertEquals(SettingsSection.LIBRARY, settingsCategoryOf(Screen.Settings(SettingsSection.LIBRARY, emptyList())))
        assertEquals(SettingsSection.EMULATORS, settingsCategoryOf(Screen.Settings(SettingsSection.DEFAULT_EMULATORS, emptyList())))
        assertEquals(SettingsSection.EMULATORS, settingsCategoryOf(Screen.Settings(SettingsSection.EMULATORS, emptyList())))
        assertEquals(SettingsSection.SYSTEM, settingsCategoryOf(Screen.Settings(SettingsSection.SYSTEM, emptyList())))
        assertEquals(SettingsSection.EMULATORS, settingsCategoryOf(Screen.EmulatorList(emptyList())))
        assertEquals(SettingsSection.EMULATORS, settingsCategoryOf(Screen.EmulatorConsoles("gpsp", "gpSP", emptyList())))
        assertNull(settingsCategoryOf(Screen.SettingsMenu(SettingsSection.entries)))
        assertEquals(SettingsSection.LIBRARY, settingsCategoryOf(Screen.Settings(SettingsSection.SAVES, emptyList())))   // Saves under Library
        assertEquals(listOf(SettingsSection.LIBRARY, SettingsSection.EMULATORS, SettingsSection.APPEARANCE, SettingsSection.MAIN_MENU, SettingsSection.CONTROLS, SettingsSection.SYSTEM), settingsCategories())   // System last
        assertEquals(listOf(SettingsSection.LIBRARY, SettingsSection.EMULATORS, SettingsSection.APPEARANCE, SettingsSection.MAIN_MENU, SettingsSection.CONTROLS, SettingsSection.SECOND_SCREEN, SettingsSection.SYSTEM), settingsCategories(secondScreen = true))
    }

    @Test fun theRetroAchievementsLeftPaneIsAsWideAsItsWordsNeed() {
        // Short words: the pane keeps its share of the width.
        assertEquals(640.dp * SETTINGS_SPLIT_LEFT, raSplitLeftWidth(640.dp, sectionRight = 180.dp, gutter = 24.dp))
        // The Nova's bottom screen: the user name and "Achievements" need more than the share, so the pane widens to them.
        assertEquals(260.dp + 24.dp, raSplitLeftWidth(640.dp, sectionRight = 260.dp, gutter = 24.dp))
        // A very long name: the list keeps the rows pane's least width.
        assertEquals(640.dp - SETTINGS_FRAME_MIN, raSplitLeftWidth(640.dp, sectionRight = 400.dp, gutter = 24.dp))
        // Never under the share, even where the least width cannot be kept.
        assertEquals(400.dp * SETTINGS_SPLIT_LEFT, raSplitLeftWidth(400.dp, sectionRight = 300.dp, gutter = 24.dp))
    }

    @Test fun theRetroAchievementsLeftShareIsOfTheWholeStage() {
        // No line between the panes: the share of the whole stage gives the left pane every dp of its width.
        val share = raSplitLeftShare(640.dp, sectionRight = 260.dp, gutter = 24.dp)
        assertEquals((260f + 24f) / 640f, share, 1e-5f)
        assertEquals(SETTINGS_SPLIT_LEFT, raSplitLeftShare(0.dp, sectionRight = 260.dp, gutter = 24.dp))   // not measured yet
    }

    // Settings' own tablet check, from the window it is drawn in: the unfolded Fold and a tablet are tablets; the Fold's
    // cover and a phone either way are not.
    @Test fun settings_tablet_follows_the_window() {
        assertTrue(settingsTablet(DpSize(933.dp, 704.dp), 44.dp, inSkin = false))
        assertTrue(settingsTablet(DpSize(1280.dp, 800.dp), 44.dp, inSkin = false))
        assertTrue(settingsTablet(DpSize(800.dp, 1280.dp), 44.dp, inSkin = false))
        assertFalse(settingsTablet(DpSize(904.dp, 412.dp), 44.dp, inSkin = false))
        assertFalse(settingsTablet(DpSize(412.dp, 904.dp), 44.dp, inSkin = false))
    }

    // Home measures its body, under the top row: a window that is only a tablet's with the row counted in is none.
    @Test fun settings_tablet_leaves_the_top_row_out() {
        assertFalse(settingsTablet(DpSize(771.dp, 832.dp), 44.dp, inSkin = false))
        assertTrue(settingsTablet(DpSize(771.dp, 844.dp), 44.dp, inSkin = false))
        assertFalse(settingsTablet(DpSize(933.dp, 640.dp), 44.dp, inSkin = false))
        assertTrue(settingsTablet(DpSize(933.dp, 640.dp), 35.dp, inSkin = false))
        assertFalse(settingsTablet(DpSize(960.dp, 600.dp), 44.dp, inSkin = false))
        assertTrue(settingsTablet(DpSize(960.dp, 600.dp), 0.dp, inSkin = false))   // Home has no top row
    }

    /** A tablet's menu skin leaves a glass of tablet size, where Home keeps the handheld layout. */
    @Test fun a_skins_glass_is_never_a_tablet() {
        assertTrue(settingsTablet(DpSize(889.dp, 754.dp), 35.dp, inSkin = false))
        assertFalse(settingsTablet(DpSize(889.dp, 754.dp), 35.dp, inSkin = true))
    }
}
