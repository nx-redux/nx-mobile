package com.nxredux.mobile.ui

import com.nxredux.mobile.achievements.FakeRaHttp
import com.nxredux.mobile.achievements.FakeRaStore
import com.nxredux.mobile.achievements.RaController
import com.nxredux.mobile.achievements.RaResponse
import com.nxredux.mobile.achievements.fakePlatform
import com.nxredux.mobile.gametime.GameTimeData
import com.nxredux.mobile.library.Entry
import com.nxredux.mobile.library.FakeRomsSource
import com.nxredux.mobile.library.RomsSource
import com.nxredux.mobile.library.path
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.settings.AccentPreset
import com.nxredux.mobile.settings.CarouselArt
import com.nxredux.mobile.settings.ExtraFolder
import com.nxredux.mobile.settings.GridArt
import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.settings.MenuOrientation
import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.settings.MenuStyles
import com.nxredux.mobile.settings.PadTheme
import com.nxredux.mobile.settings.VerticalListAlignment
import com.nxredux.mobile.storage.FakeAllFilesAccess
import com.nxredux.mobile.storage.FakeNotificationAccess
import com.nxredux.mobile.storage.Recent
import com.nxredux.mobile.storage.Recents
import com.nxredux.mobile.storage.SaveFormat
import com.nxredux.mobile.storage.Shortcut
import com.nxredux.mobile.storage.StateFormat
import com.nxredux.mobile.ui.components.ListSelection
import com.nxredux.mobile.ui.components.NxSettingEvent
import com.nxredux.mobile.ui.pad.NxButton
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CompletableDeferred

/** First setup: the welcome, the folder and permission steps, the home folder's page, Customise and its pages, sign-in, and the last page. */
@OptIn(ExperimentalCoroutinesApi::class)
class AppStateOnboardingTest : AppStateRig() {
    // An install that already has a home folder decided onboarding before it existed: it reads as done, never the welcome.
    @Test fun an_existing_install_with_a_home_counts_onboarding_as_done() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { onboardingDone = null }
        val state = state(settings)
        state.load()
        assertEquals(true, settings.onboardingDone)
        assertIs<Screen.Systems>(state.screen.value)
    }

    // A fresh install (no home) decides it is not done.
    @Test fun a_fresh_install_has_onboarding_to_do() = runTest {
        val settings = freshInstall()
        state(settings).load()
        assertEquals(false, settings.onboardingDone)
    }

    @Test fun a_fresh_install_opens_on_the_welcome_then_the_folder_steps() = runTest {
        val settings = freshInstall()
        val state = state(settings)
        state.load()
        val s = assertIs<Screen.Onboarding>(state.screen.value)
        assertEquals(OnboardingStep.WELCOME, s.step)
        state.getStarted()                                         // Get started
        assertIs<Screen.PickFolder>(state.screen.value)
    }

    @Test fun after_the_folder_steps_onboarding_continues_at_the_handheld_and_done_lands_on_home() = runTest {
        val settings = freshInstall()
        val state = state(settings)
        state.load(); state.getStarted()                           // welcome → pick folder
        state.setHomePast(ContentRef("Home"))
        state.skipFirstExtra()
        assertEquals(OnboardingStep.HANDHELD, assertIs<Screen.Onboarding>(state.screen.value).step)
        var guard = 0
        while ((state.screen.value as? Screen.Onboarding)?.step != OnboardingStep.DONE && guard++ < 30) {
            state.select((state.screen.value as Screen.Onboarding).rows.lastIndex); state.onButton(NxButton.A)   // the no / later choice, or Continue
        }
        assertEquals(OnboardingStep.DONE, assertIs<Screen.Onboarding>(state.screen.value).step)
        state.onButton(NxButton.A)                                         // Start
        assertEquals(true, settings.onboardingDone)
        assertNull(settings.onboardingStep)
        val home = assertIs<Screen.Systems>(state.screen.value)
        assertEquals(MenuCategory.HOME, home.category)
    }

    // A built-in second screen (a dual-screen handheld's): setup asks which screen is the bottom one right after the
    // welcome, before the folder steps. The main screen's button stores main, the second screen's stores second, Skip stores nothing.
    @Test fun a_built_in_second_screen_adds_the_bottom_screen_step_after_the_welcome() = runTest {
        for (pick in listOf("main", "second", "skip")) {
            val settings = freshInstall()
            val state = state(settings, builtInSecond = { true })
            state.load(); state.getStarted()
            val s = assertIs<Screen.Onboarding>(state.screen.value)
            assertEquals(OnboardingStep.BOTTOM_SCREEN, s.step)
            assertTrue(s.title.startsWith("Setup · Step 1/"), s.title)
            assertTrue(s.canGoBack)
            assertEquals(listOf("This is the bottom screen", "Skip"), s.rows.map { it.label })
            state.onButton(NxButton.B)                                         // back to the welcome, and on again
            assertEquals(OnboardingStep.WELCOME, assertIs<Screen.Onboarding>(state.screen.value).step, pick)
            state.getStarted()
            when (pick) {
                "main" -> { state.select(0); state.onButton(NxButton.A) }
                "second" -> state.onboardingBottomScreenOnSecond()
                else -> { state.select(1); state.onButton(NxButton.A) }
            }
            assertEquals(if (pick == "skip") "auto" else pick, settings.bottomScreen.value, pick)
            assertIs<Screen.PickFolder>(state.screen.value)
            assertTrue(state.setupChrome().first.startsWith("Setup · Step 2/"), pick)   // the folder steps count after it
            state.onButton(NxButton.B)                                         // the first folder step goes back to it
            assertEquals(OnboardingStep.BOTTOM_SCREEN, assertIs<Screen.Onboarding>(state.screen.value).step, pick)
            state.select(1); state.onButton(NxButton.A)
            state.setHomePast(ContentRef("Home")); state.skipFirstExtra()
            assertEquals(OnboardingStep.HANDHELD, assertIs<Screen.Onboarding>(state.screen.value).step, pick)
            state.onButton(NxButton.B)                                         // the folder steps, not the bottom screen
            assertIs<Screen.AddFirstExtra>(state.screen.value)
        }
    }

    @Test fun without_a_built_in_second_screen_the_step_is_left_out() = runTest {
        val settings = freshInstall()
        val state = state(settings)
        state.load(); state.getStarted(); state.setHomePast(ContentRef("Home")); state.skipFirstExtra()
        assertEquals(OnboardingStep.HANDHELD, assertIs<Screen.Onboarding>(state.screen.value).step)
        state.onboardingBottomScreenOnSecond()                                 // a stray tap: not on the step, nothing stored
        assertEquals("auto", settings.bottomScreen.value)
        assertEquals(OnboardingStep.HANDHELD, assertIs<Screen.Onboarding>(state.screen.value).step)
    }

    // B walks a first run back one page at a time: the handheld question → the ROMs folder → the home folder pick → the
    // welcome; going forward again comes back to the handheld question.
    @Test fun b_on_the_handheld_step_goes_back_through_the_folder_steps_to_the_welcome() = runTest {
        val settings = freshInstall()
        val state = state(settings)
        state.load(); state.getStarted(); state.setHomePast(ContentRef("Home")); state.skipFirstExtra()
        assertEquals(true, assertIs<Screen.Onboarding>(state.screen.value).canGoBack)
        state.onButton(NxButton.B)
        assertIs<Screen.AddFirstExtra>(state.screen.value)
        assertEquals(false, state.menuPadShown())
        state.onButton(NxButton.B)
        assertEquals(Recents.HOME, assertIs<Screen.FolderSummary>(state.screen.value).extraId)   // the home's page
        state.onButton(NxButton.B)
        assertIs<Screen.PickFolder>(state.screen.value)
        state.onButton(NxButton.B)
        assertEquals(OnboardingStep.WELCOME, assertIs<Screen.Onboarding>(state.screen.value).step)
        state.getStarted()
        assertIs<Screen.PickFolder>(state.screen.value)
        state.setHomePast(ContentRef("Home"))
        state.select(1); state.onButton(NxButton.A)                        // Skip
        assertEquals(OnboardingStep.HANDHELD, assertIs<Screen.Onboarding>(state.screen.value).step)
    }

    // The folder steps are setup pages too: numbered with the rest ("Setup · Step n/m", m the steps the
    // answers so far make: the home's page joins it once the scan found games), choices as rows.
    @Test fun the_folder_steps_are_numbered_with_the_rest_of_setup() = runTest {
        val settings = freshInstall()
        val state = state(settings, allFiles = FakeAllFilesAccess(declared = true, isGranted = false))
        state.load(); state.getStarted()
        assertIs<Screen.PermissionsStep>(state.screen.value)
        assertEquals("Setup · Step 1/10" to true, state.setupChrome())
        state.select(1); state.onButton(NxButton.A)                        // Skip
        assertIs<Screen.PickFolder>(state.screen.value)
        assertEquals("Setup · Step 2/10" to true, state.setupChrome())
        state.setHome(ContentRef("Home"))
        assertIs<Screen.FolderSummary>(state.screen.value)                 // the home's games: its page
        assertEquals("Setup · Step 3/11" to true, state.setupChrome())
        state.onButton(NxButton.A)                                         // Continue
        assertIs<Screen.AddFirstExtra>(state.screen.value)
        assertEquals("Setup · Step 4/11" to true, state.setupChrome())
        assertEquals(ListSelection(0, 2), state.selection.value)
        state.select(1); state.onButton(NxButton.A)                        // Skip
        assertEquals("Setup · Step 5/11", assertIs<Screen.Onboarding>(state.screen.value).title)
        state.onButton(NxButton.B); state.onButton(NxButton.B); state.onButton(NxButton.B)
        assertIs<Screen.PickFolder>(state.screen.value)
        state.onButton(NxButton.B)
        assertIs<Screen.PermissionsStep>(state.screen.value)                  // still not granted: its step again
    }

    // Without an All files step (access granted, or not declared) the home folder pick is the first step.
    @Test fun without_the_all_files_step_the_home_pick_is_step_one() = runTest {
        val state = state(freshInstall())
        state.load(); state.getStarted()
        assertEquals("Setup · Step 1/9" to true, state.setupChrome())
        state.onButton(NxButton.B)
        assertEquals(OnboardingStep.WELCOME, assertIs<Screen.Onboarding>(state.screen.value).step)
    }

    // Once setup is done, B on the home folder pick (a lost home) does not reopen the welcome.
    @Test fun b_on_the_home_folder_pick_after_setup_does_not_reopen_the_welcome() = runTest {
        val settings = MemorySettings().apply { onboardingDone = true }
        val state = state(settings)
        state.load()
        assertIs<Screen.PickFolder>(state.screen.value)
        state.onButton(NxButton.B)
        assertIs<Screen.PickFolder>(state.screen.value)
    }

    @Test fun a_killed_app_resumes_onboarding_at_the_saved_step() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { onboardingDone = false; onboardingStep = "ACCENT" }
        val state = state(settings)
        state.load()
        assertEquals(OnboardingStep.ACCENT, assertIs<Screen.Onboarding>(state.screen.value).step)
    }

    // The welcome is the name, the pitch and one Get started: setup is not skippable.
    @Test fun the_welcome_is_the_name_the_pitch_and_one_get_started() = runTest {
        val state = state(freshInstall())
        state.load()
        val s = assertIs<Screen.Onboarding>(state.screen.value)
        assertEquals(listOf("NX Redux", "Ready when you are."), s.details)
        assertEquals(listOf("Get started"), s.rows.map { it.label })
        assertEquals(false, s.canGoBack)
    }

    // Get started goes straight to the folder steps (the home pick is step 1), and B from there comes back to the welcome.
    @Test fun get_started_goes_straight_to_the_folder_steps() = runTest {
        val state = state(freshInstall())
        state.load(); state.getStarted()
        assertIs<Screen.PickFolder>(state.screen.value)
        assertEquals("Setup · Step 1/9" to true, state.setupChrome())
        state.onButton(NxButton.B)
        assertEquals(OnboardingStep.WELCOME, assertIs<Screen.Onboarding>(state.screen.value).step)
    }

    // Two buttons side by side (the customise question's answers): LEFT takes the first, RIGHT the second, as UP / DOWN.
    @Test fun left_and_right_move_between_two_buttons_side_by_side() = runTest {
        val (state, _) = atOnboardingStep(OnboardingStep.CUSTOMISE)
        assertEquals(2, setupButtons(assertNotNull(assertIs<Screen.Onboarding>(state.screen.value).touchRows), button = true))
        assertEquals(0, state.selection.value.index)
        state.onButton(NxButton.RIGHT)
        assertEquals(1, state.selection.value.index)
        state.onButton(NxButton.RIGHT)
        assertEquals(1, state.selection.value.index)                        // no wrap past the second
        state.onButton(NxButton.LEFT)
        assertEquals(0, state.selection.value.index)
    }

    // The menu pad stays hidden through the welcome, the folder steps and onboarding up to its own step.
    @Test fun the_menu_pad_is_hidden_until_onboarding_asks_about_it() = runTest {
        val settings = freshInstall().apply { padSkin = true }
        val state = state(settings)
        state.load()
        assertEquals(false, state.menuPadShown())                          // welcome
        state.getStarted()
        assertIs<Screen.PickFolder>(state.screen.value)
        assertEquals(false, state.menuPadShown())
        state.setHomePast(ContentRef("Home")); state.skipFirstExtra()
        assertEquals(OnboardingStep.HANDHELD, assertIs<Screen.Onboarding>(state.screen.value).step)
        assertEquals(false, state.menuPadShown())
    }

    // Use the defaults never reaches the pad page: the pad stays hidden through the rest of setup, then the menu has it.
    @Test fun skipping_customise_keeps_the_menu_pad_hidden_until_the_menu() = runTest {
        val (state, settings) = atCustomise(yes = false)
        state.select(1); state.onButton(NxButton.A)                         // Use the defaults
        assertEquals(true, settings.padSkin)
        stepUntil({ step(state) == OnboardingStep.DONE }) { assertEquals(false, state.menuPadShown()); state.select(state.selection.value.count - 1); state.onButton(NxButton.A) }
        assertEquals(false, state.menuPadShown())
        state.onButton(NxButton.A)
        assertIs<Screen.Systems>(state.screen.value)
        assertEquals(true, state.menuPadShown())
    }

    /** First setup up to "Add a ROMs folder?", then sd/Loose added: its summary page. */
    private fun TestScope.atFolderSummary(): Pair<AppState, MemorySettings> {
        val settings = freshInstall()
        val state = state(settings)
        state.load(); state.getStarted()
        state.setHomePast(ContentRef("Home"))
        assertIs<Screen.AddFirstExtra>(state.screen.value)
        state.addExtra(ContentRef("sd/Loose"))
        return state to settings
    }

    // --- The home folder's own page: what it holds, and its games outside Roms moved in (On by default) ---

    @Test fun a_home_with_games_shows_its_count_and_moves_the_outside_ones_by_default() = runTest {
        val src = messyHome()
        val state = state(freshInstall(), src = src)
        state.load(); state.getStarted()                           // welcome → pick
        state.setHome(ContentRef("M")); advanceUntilIdle()
        val s = assertIs<Screen.FolderSummary>(state.screen.value)
        assertEquals(Recents.HOME, s.extraId)
        assertEquals(listOf("Found 2 games in M", "Game Boy (1)", "Game Boy Advance (1)", "", "1 of them is not in a console folder."), folderSummaryDetails(s))
        assertEquals(SummaryRowKind.MOVE to "On", folderSummaryRows(s).first().let { it.kind to it.row.secondary })
        assertEquals("Setup · Step 2/10", state.setupChrome().first)
        state.select(state.selection.value.count - 1); state.onButton(NxButton.A)   // Continue: the move
        state.onButton(NxButton.A); advanceUntilIdle()   // the move's confirmation: Move
        assertTrue("Kirby.gba" in src.listChildren(ContentRef("M/Roms/Game Boy Advance (GBA)")).map { it.name })
        assertEquals(listOf("notes.txt"), src.listChildren(ContentRef("M/Games")).map { it.name })   // unrecognised: stays
        assertTrue("Moved 1 into M/Roms" in folderSummaryDetails(assertIs<Screen.FolderSummary>(state.screen.value)))
        state.select(state.selection.value.count - 1); state.onButton(NxButton.A)
        assertIs<Screen.AddFirstExtra>(state.screen.value)
        assertEquals("Setup · Step 3/10", state.setupChrome().first)
    }

    @Test fun a_home_whose_games_are_all_in_roms_has_no_move_row() = runTest {
        val state = state(freshInstall())
        state.load(); state.getStarted()
        state.setHome(ContentRef("Home")); advanceUntilIdle()
        val s = assertIs<Screen.FolderSummary>(state.screen.value)
        assertEquals(listOf(SummaryRowKind.CONTINUE), folderSummaryRows(s).map { it.kind })
        state.onButton(NxButton.A)
        assertIs<Screen.AddFirstExtra>(state.screen.value)
    }

    @Test fun an_empty_home_skips_the_page() = runTest {
        val state = state(freshInstall(), src = FakeRomsSource(dirs = mapOf("E" to emptyList())))
        state.load(); state.getStarted()
        state.setHome(ContentRef("E")); advanceUntilIdle()
        assertIs<Screen.AddFirstExtra>(state.screen.value)
        assertEquals("Setup · Step 2/9", state.setupChrome().first)
    }

    @Test fun b_walks_from_the_home_page_to_the_pick_and_from_the_extra_offer_back_to_it() = runTest {
        val state = state(freshInstall(), src = messyHome())
        state.load(); state.getStarted()
        state.setHome(ContentRef("M")); advanceUntilIdle()
        state.onButton(NxButton.B)
        assertEquals(Screen.PickFolder(), state.screen.value)
        state.setHome(ContentRef("M")); advanceUntilIdle()
        state.select(0); state.onButton(NxButton.A)                         // Move off
        state.select(state.selection.value.count - 1); state.onButton(NxButton.A)
        assertIs<Screen.AddFirstExtra>(state.screen.value)
        state.onButton(NxButton.B)
        assertEquals(Recents.HOME, assertIs<Screen.FolderSummary>(state.screen.value).extraId)
    }

    // A console split over two Roms folders (the handheld's GBA and MGBA) is merged by the home page's move, and every
    // line naming a moved game (a collection, a Recent, a pin, a hidden game) follows it.
    @Test fun the_home_page_merges_a_split_console_and_the_lines_follow() = runTest {
        val gba = "S/Roms/Game Boy Advance (GBA)"; val mgba = "S/Roms/Game Boy Advance (MGBA)"
        val src = FakeRomsSource(
            dirs = mapOf(
                "S" to listOf("Roms", "Collections"), "S/Roms" to listOf("Game Boy Advance (GBA)", "Game Boy Advance (MGBA)"),
                gba to listOf("A.gba"), mgba to listOf("K.gba"), "S/Collections" to listOf("Favs.txt"),
            ),
            texts = mapOf("S/Collections/Favs.txt" to "/Roms/Game Boy Advance (MGBA)/K.gba\n/Roms/Game Boy Advance (GBA)/A.gba\n"),
            bytes = mapOf("$mgba/K.gba" to ByteArray(4)),
        )
        val old = "/Roms/Game Boy Advance (MGBA)/K.gba"; val new = "/Roms/Game Boy Advance (GBA)/K.gba"
        val data = FakeUserData(recents = listOf(Recent(old)), pins = listOf(Shortcut(old, "Kirby")), hidden = listOf(old))
        val state = state(freshInstall(), src = src, data = data)
        state.load(); state.getStarted()
        state.setHome(ContentRef("S")); advanceUntilIdle()
        val s = assertIs<Screen.FolderSummary>(state.screen.value)
        assertTrue("1 console has more than one folder; they are merged into one." in folderSummaryDetails(s))
        assertEquals(SummaryRowKind.MOVE to "On", folderSummaryRows(s).first().let { it.kind to it.row.secondary })
        state.select(folderSummaryRows(s).lastIndex); state.onButton(NxButton.A)
        state.onButton(NxButton.A); advanceUntilIdle()   // the move's confirmation: Move
        assertEquals(setOf("A.gba", "K.gba"), src.listChildren(ContentRef(gba)).map { it.name }.toSet())
        assertTrue("Game Boy Advance (MGBA)" !in src.listChildren(ContentRef("S/Roms")).map { it.name })   // emptied: gone
        assertEquals(listOf(Recent(new)), data.recents)
        assertEquals(listOf(Shortcut(new, "Kirby")), data.pins)
        assertEquals(listOf(new), data.hidden)
        assertEquals("$new\n/Roms/Game Boy Advance (GBA)/A.gba\n", src.readText(ContentRef("S/Collections/Favs.txt")))
    }

    // Play time is keyed by the game's path too: the merge moves it with the game.
    @Test fun the_home_page_merge_moves_the_play_time_of_moved_games() = runTest {
        val gba = "S/Roms/Game Boy Advance (GBA)"; val mgba = "S/Roms/Game Boy Advance (MGBA)"
        val src = FakeRomsSource(
            dirs = mapOf("S" to listOf("Roms"), "S/Roms" to listOf("Game Boy Advance (GBA)", "Game Boy Advance (MGBA)"),
                gba to listOf("A.gba"), mgba to listOf("K.gba")),
            bytes = mapOf("$mgba/K.gba" to ByteArray(4)),
        )
        val renamed = mutableMapOf<String, String>()
        val gameTime = object : GameTimeData by NoGameTime {
            override suspend fun renamePaths(map: Map<String, String>) { renamed += map }
        }
        val state = state(freshInstall(), src = src, gameTime = gameTime)
        state.load(); state.getStarted()
        state.setHome(ContentRef("S")); advanceUntilIdle()
        val s = assertIs<Screen.FolderSummary>(state.screen.value)
        state.select(folderSummaryRows(s).lastIndex); state.onButton(NxButton.A)
        state.onButton(NxButton.A); advanceUntilIdle()   // the move's confirmation: Move
        assertEquals(mapOf("/Roms/Game Boy Advance (MGBA)/K.gba" to "/Roms/Game Boy Advance (GBA)/K.gba"), renamed)
    }

    // A long merge rewrites the lines of the games already moved every few seconds, so a process killed mid-merge does not
    // leave every moved game's Recents, pins and collection lines at the old paths.
    @Test fun a_merge_still_running_has_already_rewritten_the_lines_of_moved_games() = runTest {
        val gba = "S/Roms/Game Boy Advance (GBA)"; val mgba = "S/Roms/Game Boy Advance (MGBA)"
        val base = FakeRomsSource(
            dirs = mapOf("S" to listOf("Roms"), "S/Roms" to listOf("Game Boy Advance (GBA)", "Game Boy Advance (MGBA)"),
                gba to listOf("A.gba"), mgba to listOf("K.gba", "L.gba")),
            bytes = mapOf("$mgba/K.gba" to ByteArray(4), "$mgba/L.gba" to ByteArray(4)),
        )
        val stuck = kotlinx.coroutines.CompletableDeferred<Unit>()
        val src = object : RomsSource by base {
            override suspend fun moveFile(fromDir: ContentRef, name: String, toDir: ContentRef): Boolean {
                if (name == "L.gba") stuck.await()                            // the second game never finishes moving
                return base.moveFile(fromDir, name, toDir)
            }
        }
        val old = "/Roms/Game Boy Advance (MGBA)/K.gba"
        val data = FakeUserData(recents = listOf(Recent(old)))
        val state = state(freshInstall(), src = src, data = data)
        state.load(); state.getStarted()
        state.setHome(ContentRef("S")); advanceUntilIdle()
        val s = assertIs<Screen.FolderSummary>(state.screen.value)
        state.select(folderSummaryRows(s).lastIndex); state.onButton(NxButton.A)
        state.onButton(NxButton.A)   // the move's confirmation: Move
        advanceTimeBy(6_000); runCurrent()
        assertEquals(listOf(Recent("/Roms/Game Boy Advance (GBA)/K.gba")), data.recents)
        stuck.complete(Unit); advanceUntilIdle()
    }

    @Test fun adding_a_folder_in_setup_shows_its_summary() = runTest {
        val (state, _) = atFolderSummary()
        val s = assertIs<Screen.FolderSummary>(state.screen.value)
        assertEquals(3, s.summary.games)
        assertEquals(2, s.summary.unassigned)                              // thing.chd and v.img: nothing recognised
        assertEquals(listOf("Game Boy Advance" to 1), s.summary.byConsole)
        assertTrue("2 games need a console. Find them in Settings → Library → Unassigned games." in folderSummaryDetails(s))
        assertEquals("Setup · Step 4/11" to true, state.setupChrome())
        assertEquals(   // a line per console, then a blank line before what follows
            listOf("Found 3 games in ${s.name}", "Game Boy Advance (1)", "", "2 games need a console. Find them in Settings → Library → Unassigned games."),
            folderSummaryDetails(s),
        )
        // Only read: no Move, Continue alone (and selected).
        assertEquals(listOf(SummaryRowKind.CONTINUE), folderSummaryRows(s).map { it.kind })
        assertEquals(ListSelection(0, 1), state.selection.value)
        assertEquals(false, state.menuPadShown())
    }

    // Continue goes on, the folder exactly as it was: an extra folder is only read.
    @Test fun continue_goes_on_and_leaves_the_folder_as_it_was() = runTest {
        val (state, settings) = atFolderSummary()
        val before = source.listChildren(ContentRef("sd/Loose")).map { it.name }
        state.onButton(NxButton.A)                                                                                      // Continue
        assertEquals(OnboardingStep.HANDHELD, assertIs<Screen.Onboarding>(state.screen.value).step)
        assertEquals("Setup · Step 5/11", assertIs<Screen.Onboarding>(state.screen.value).title)
        assertEquals(listOf(ContentRef("sd/Loose")), settings.extraFolders.map { it.ref })
        assertEquals(before, source.listChildren(ContentRef("sd/Loose")).map { it.name })
        assertTrue("Kirby.gba" in before)
    }

    @Test fun b_on_the_summary_goes_back_to_the_roms_folder_step() = runTest {
        val (state, _) = atFolderSummary()
        state.onButton(NxButton.B)
        assertIs<Screen.AddFirstExtra>(state.screen.value)
    }

    /** A home already picked, onboarding resumed at [step] (HANDHELD for the handheld's own steps: answer Yes from there). */
    private fun TestScope.atOnboardingStep(step: OnboardingStep): Pair<AppState, MemorySettings> {
        val settings = MemorySettings(ContentRef("Home")).apply { onboardingDone = false; onboardingStep = step.name }
        val state = state(settings)
        state.load()
        return state to settings
    }

    // The count always shows its total, as the answers so far make it: a yes to customising adds the layout pages.
    @Test fun the_step_total_grows_with_a_yes_to_customising() = runTest {
        fun total(st: AppState) = assertIs<Screen.Onboarding>(st.screen.value).title.substringAfter("/").toInt()
        val (defaults, _) = atOnboardingStep(OnboardingStep.CUSTOMISE)
        val before = total(defaults)
        defaults.select(1); defaults.onButton(NxButton.A)                  // Use the defaults
        assertEquals(OnboardingStep.ACCENT, assertIs<Screen.Onboarding>(defaults.screen.value).step)
        assertEquals(before, total(defaults))
        val (custom, _) = atOnboardingStep(OnboardingStep.CUSTOMISE)
        custom.select(0); custom.onButton(NxButton.A)                      // Yes, customise
        assertTrue(total(custom) > before)                                 // the layout pages counted now
    }

    // Every page past the welcome is Settings' touch rows: a layout page's layout row as Settings' (a tap on a choice
    // sets the layout in place); a question's answers plain rows.
    @Test fun every_onboarding_page_is_settings_touch_rows() = runTest {
        val (state, settings) = atOnboardingStep(OnboardingStep.TAB_CONSOLES)
        val rows = assertNotNull(assertIs<Screen.Onboarding>(state.screen.value).touchRows)
        val styles = com.nxredux.mobile.settings.MenuStyles.MAIN_MENU_STYLES
        assertEquals(styles.map(::menuStyleLabel), rows[0].choices)
        val other = styles.indices.first { it != rows[0].index }
        state.onboardingSettingEvent(com.nxredux.mobile.ui.components.NxSettingEvent.Choose(0, other))
        assertEquals(styles[other], com.nxredux.mobile.settings.MenuStyles.styleOf(settings.menuStyles, MenuCategory.CONSOLES))
        assertEquals(other, assertNotNull(assertIs<Screen.Onboarding>(state.screen.value).touchRows)[0].index)
        val (customise, _) = atOnboardingStep(OnboardingStep.CUSTOMISE)
        val answers = assertNotNull(assertIs<Screen.Onboarding>(customise.screen.value).touchRows)
        assertEquals(listOf("Yes, customise", "Use the defaults"), answers.map { it.label })
        assertTrue(answers.all { it.choices.isEmpty() })
    }

    // RetroAchievements comes right after artwork (its download runs while the layout is picked): no menu pad there yet.
    @Test fun retroachievements_follows_artwork_before_the_menu_pad_step() = runTest {
        val (state, settings) = atOnboardingStep(OnboardingStep.ARTWORK)
        settings.padSkin = true
        state.select(1); state.onButton(NxButton.A)                       // Later
        assertEquals(OnboardingStep.RA_SIGN_IN, assertIs<Screen.Onboarding>(state.screen.value).step)
        assertEquals(false, state.menuPadShown())
    }

    @Test fun yes_on_the_handheld_step_shows_its_formats_and_they_are_saved() = runTest {
        val (state, settings) = atOnboardingStep(OnboardingStep.HANDHELD)
        state.select(0); state.onButton(NxButton.A)
        assertEquals(OnboardingStep.SAVE_FORMATS, assertIs<Screen.Onboarding>(state.screen.value).step)
        state.select(0); state.padStep(NxButton.RIGHT)
        assertEquals(SaveFormat.DEFAULT.step(1), settings.saveFormat)
        assertEquals(SaveFormat.DEFAULT.step(1).label, assertIs<Screen.Onboarding>(state.screen.value).rows[0].secondary)
        state.select(1); state.padStep(NxButton.LEFT)
        assertEquals(StateFormat.DEFAULT.step(-1), settings.stateFormat)
        state.select(2); state.onButton(NxButton.A)
        assertEquals(true, settings.useExtractedFileName)
        assertEquals(2, state.selection.value.index)                       // a value change keeps the row
        state.select(3); state.onButton(NxButton.A)
        assertEquals(OnboardingStep.IMPORT_SAVES, assertIs<Screen.Onboarding>(state.screen.value).step)
        state.select(3); state.onButton(NxButton.A)                        // Skip
        assertEquals(OnboardingStep.SYNC_OFFER, assertIs<Screen.Onboarding>(state.screen.value).step)
    }

    @Test fun no_on_the_handheld_step_goes_to_import_then_artwork() = runTest {
        val (state, _) = atOnboardingStep(OnboardingStep.HANDHELD)
        state.select(1); state.onButton(NxButton.A)
        assertEquals(OnboardingStep.IMPORT_SAVES, assertIs<Screen.Onboarding>(state.screen.value).step)
        assertEquals("Skip", assertIs<Screen.Onboarding>(state.screen.value).rows[state.selection.value.index].label)   // opens on Skip
        state.onButton(NxButton.A)
        assertEquals(OnboardingStep.ARTWORK, assertIs<Screen.Onboarding>(state.screen.value).step)
    }

    @Test fun the_accent_page_steps_both_accents_in_place_then_continues() = runTest {
        val (state, settings) = atOnboardingStep(OnboardingStep.ACCENT)
        val rows = assertIs<Screen.Onboarding>(state.screen.value).rows
        assertEquals(listOf("Accent", "Secondary accent", "Continue"), rows.map { it.label })
        assertEquals(0, state.selection.value.index)
        val before = state.screen.value
        state.padStep(NxButton.RIGHT)
        assertEquals(AccentPreset.DEFAULT.step(1), settings.accent)
        assertNotEquals(before, state.screen.value)                         // a new screen, so App re-reads the colours
        assertEquals(settings.accent, assertIs<Screen.Onboarding>(state.screen.value).accent)
        assertEquals(settings.accent.label, assertIs<Screen.Onboarding>(state.screen.value).rows[0].secondary)
        state.padStep(NxButton.LEFT)
        assertEquals(AccentPreset.DEFAULT, settings.accent)
        val secondary = settings.secondaryAccent
        state.onButton(NxButton.DOWN)
        state.padStep(NxButton.RIGHT)
        assertEquals(secondary.step(1), settings.secondaryAccent)
        assertEquals(OnboardingStep.ACCENT, assertIs<Screen.Onboarding>(state.screen.value).step)   // a value row stays on the page
        state.onButton(NxButton.DOWN)
        state.onButton(NxButton.A)                                          // Continue
        assertEquals(OnboardingStep.DONE, assertIs<Screen.Onboarding>(state.screen.value).step)
        assertEquals(secondary.step(1), settings.secondaryAccent)
    }

    @Test fun start_on_the_last_page_finishes_setup_as_press_start_does() = runTest {
        val (state, settings) = atOnboardingStep(OnboardingStep.DONE)
        assertEquals("Press Start", assertIs<Screen.Onboarding>(state.screen.value).rows.single().label)
        state.onButton(NxButton.START)
        assertEquals(true, settings.onboardingDone)
        assertIs<Screen.Systems>(state.screen.value)
    }

    @Test fun setups_last_page_hands_over_to_home_in_its_own_motion_once() = runTest {
        val (state, _) = atOnboardingStep(OnboardingStep.DONE)
        assertEquals(NavStep(), state.nav.value)                         // setup's own pages swap in place
        state.onButton(NxButton.START)
        assertIs<Screen.Systems>(state.screen.value)
        assertEquals(NavStep(1, NavMotion.SETUP_DONE), state.nav.value)
        state.onButton(NxButton.R1); state.onButton(NxButton.L1)         // away from Home and back: no second handover
        assertEquals(1, state.nav.value.seq)
    }

    /** Onboarding at "Customise the layout?" on a device in [portrait] with or without a [controller]; Yes when [yes]. */
    private fun TestScope.atCustomise(portrait: Boolean = true, controller: Boolean = false, yes: Boolean = true): Pair<AppState, MemorySettings> {
        val (state, settings) = atOnboardingStep(OnboardingStep.CUSTOMISE)
        state.onPadContext(portrait, controller)
        assertEquals(OnboardingStep.CUSTOMISE, assertIs<Screen.Onboarding>(state.screen.value).step)
        if (yes) {
            state.select(0); state.onButton(NxButton.A)
        }
        return state to settings
    }

    private fun step(state: AppState) = assertIs<Screen.Onboarding>(state.screen.value).step

    /** A on each step's last row (its way on) until the setup shows [to]. */
    private fun advanceOnboardingTo(state: AppState, to: OnboardingStep) =
        stepUntil({ step(state) == to }) { state.select(state.selection.value.count - 1); state.onButton(NxButton.A) }

    // an app killed on a customise page resumes on it (portrait, no controller: the pad pages apply).
    @Test fun a_kill_on_the_pad_page_resumes_on_it() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { onboardingDone = false; onboardingStep = OnboardingStep.PAD.name }
        val state = state(settings)
        state.load()
        assertEquals(OnboardingStep.PAD, step(state))
    }

    // The handheld answer outlives a kill: its steps after the save import still come.
    @Test fun a_kill_keeps_the_handheld_answer() = runTest {
        val settings = MemorySettings(ContentRef("Home")).apply { onboardingDone = false; onboardingStep = OnboardingStep.HANDHELD.name }
        val before = state(settings)
        before.load()
        before.select(0); before.onButton(NxButton.A)                       // Yes, I have one
        settings.onboardingStep = OnboardingStep.IMPORT_SAVES.name
        val state = state(settings)
        state.load()
        assertEquals(OnboardingStep.IMPORT_SAVES, step(state))
        state.select(state.selection.value.count - 1); state.onButton(NxButton.A)   // Skip
        assertEquals(OnboardingStep.SYNC_OFFER, step(state))
    }

    // "Use the defaults" writes nothing, even over values an earlier run chose.
    @Test fun customise_no_goes_to_accent_and_writes_nothing() = runTest {
        val (state, settings) = atCustomise(yes = false)
        settings.menuTabName = false; settings.gameListStyle = MenuStyle.CAROUSEL; settings.carouselArt = CarouselArt.WHEEL; settings.padSkin = false
        state.select(1); state.onButton(NxButton.A)                         // Use the defaults
        assertEquals(OnboardingStep.ACCENT, step(state))
        assertEquals(false, settings.menuTabName); assertEquals(MenuStyle.CAROUSEL, settings.gameListStyle); assertEquals(CarouselArt.WHEEL, settings.carouselArt); assertEquals(false, settings.padSkin)
    }

    @Test fun customise_walks_its_pages_and_writes_each() = runTest {
        val (state, settings) = atCustomise()
        assertEquals(OnboardingStep.PAD, step(state))
        state.select(1); repeat(2) { state.padStep(NxButton.RIGHT) }   // the theme row: NX Carbon → NX Onyx → NX Obsidian
        state.select(2); state.onButton(NxButton.A)                         // Continue (the pad Show, as it is)
        val tabs = listOf(OnboardingStep.TAB_HOME to MenuCategory.HOME, OnboardingStep.TAB_CONSOLES to MenuCategory.CONSOLES,
            OnboardingStep.TAB_COLLECTIONS to MenuCategory.COLLECTIONS, OnboardingStep.TAB_TOOLS to MenuCategory.TOOLS)
        for ((st, c) in tabs) {
            assertEquals(st, step(state))
            state.select(0)
            repeat(10) { if (MenuStyles.styleOf(settings.menuStyles, c) != MenuStyle.LIST) state.padStep(NxButton.RIGHT) }   // the layout row steps
            state.select(state.selection.value.count - 1); state.onButton(NxButton.A)   // Continue
        }
        assertEquals(OnboardingStep.GAME_LISTS, step(state))
        state.select(0)
        repeat(10) { if (settings.gameListStyle != MenuStyle.CAROUSEL) state.padStep(NxButton.RIGHT) }
        state.select(state.selection.value.count - 1); state.onButton(NxButton.A)   // Continue
        assertEquals(OnboardingStep.ACCENT, step(state))
        assertEquals(true, settings.padSkin); assertEquals(PadTheme.NX_OBSIDIAN, settings.padTheme)
        assertEquals(com.nxredux.mobile.settings.InfoToggles.DEFAULT_TITLE_HIDDEN, settings.titleHidden); assertTrue(settings.menuTabName)   // left as they were
        for ((_, c) in tabs) assertEquals(MenuStyle.LIST, MenuStyles.styleOf(settings.menuStyles, c))
        assertEquals(MenuStyle.BACKDROP, MenuStyles.drawnGameListStyle(settings.gameListStyle, settings.carouselArt))
    }

    // The pad row flips in place (A or a tap) so the pad can be compared; off, its theme row goes. Only Continue goes on.
    @Test fun the_pad_page_flips_in_place_and_off_drops_the_theme() = runTest {
        val (state, settings) = atCustomise()
        assertEquals(listOf("Pad skin" to "On", "Pad theme" to "NX Carbon", "Continue" to null), assertIs<Screen.Onboarding>(state.screen.value).rows.map { it.label to it.secondary })
        assertEquals(true, state.menuPadShown())
        val total = assertIs<Screen.Onboarding>(state.screen.value).title
        state.select(0); state.onButton(NxButton.A)                         // Off: the skin goes at once, the page stays
        assertEquals(OnboardingStep.PAD, step(state))
        assertEquals(false, settings.padSkin); assertEquals(false, state.menuPadShown())
        assertEquals(total, assertIs<Screen.Onboarding>(state.screen.value).title)   // no page comes or goes with it
        state.padStep(NxButton.RIGHT)                                      // and back
        assertEquals(true, settings.padSkin)
        state.padStep(NxButton.LEFT)
        assertEquals(false, settings.padSkin)
        assertEquals(listOf("Pad skin", "Continue"), assertIs<Screen.Onboarding>(state.screen.value).rows.map { it.label })   // no pad: no theme row
        state.select(1); state.onButton(NxButton.A)                         // Continue
        assertEquals(OnboardingStep.TAB_HOME, step(state))
    }

    // The theme is a second row on the pad page: it steps in place too.
    @Test fun the_pad_theme_row_steps_in_place() = runTest {
        val (state, settings) = atCustomise()
        val before = state.screen.value
        state.select(1); state.padStep(NxButton.RIGHT)                      // NX Carbon → NX Onyx, the page stays
        assertEquals(PadTheme.NX_ONYX, settings.padTheme)
        assertEquals(OnboardingStep.PAD, step(state))
        assertNotEquals(before, state.screen.value)                        // republished: App re-reads the theme
        state.padStep(NxButton.LEFT)
        assertEquals(PadTheme.NX_CARBON, settings.padTheme)
    }

    // A phone with no controller, set up in landscape, still gets the pad page: it uses the pad when held upright.
    @Test fun a_phone_without_a_controller_gets_the_pad_page_in_landscape_too() = runTest {
        val (state, _) = atCustomise(portrait = false)
        assertEquals(OnboardingStep.PAD, step(state))
        assertEquals("Turn your phone upright to see the pad.", assertIs<Screen.Onboarding>(state.screen.value).details.last())
        state.onPadContext(portrait = true, controller = false)            // turned upright: the pad shows, the line goes
        assertTrue("Turn your phone upright to see the pad." !in assertIs<Screen.Onboarding>(state.screen.value).details)
    }

    // A controller connected on the pad page (or a resumed pad step with one): the menu shows no pad, and the page says why.
    @Test fun the_pad_page_with_a_controller_says_to_disconnect_it() = runTest {
        val (state, _) = atCustomise()
        assertEquals(OnboardingStep.PAD, step(state))
        val line = "Disconnect your controller to see the pad."
        assertTrue(line !in assertIs<Screen.Onboarding>(state.screen.value).details)
        state.onPadContext(portrait = true, controller = true)
        assertEquals(OnboardingStep.PAD, step(state))
        assertEquals(line, assertIs<Screen.Onboarding>(state.screen.value).details.last())
        state.onPadContext(portrait = true, controller = false)            // disconnected: the pad shows, the line goes
        assertTrue(line !in assertIs<Screen.Onboarding>(state.screen.value).details)
    }

    // The pad shows from its own page on while it is on; turned off there it is gone for the rest of setup and after.
    @Test fun the_menu_pad_follows_the_pad_page_through_setup() = runTest {
        val (state, settings) = atCustomise()
        assertEquals(true, settings.padSkin)
        assertEquals(true, state.menuPadShown())                           // PAD
        state.select(2); state.onButton(NxButton.A)                         // Continue, the pad on
        assertEquals(OnboardingStep.TAB_HOME, step(state))
        assertEquals(true, state.menuPadShown())
        state.onButton(NxButton.B)                                          // back to PAD: off
        state.select(0); state.onButton(NxButton.A)
        assertEquals(false, settings.padSkin)
        state.select(state.selection.value.count - 1); state.onButton(NxButton.A)
        stepUntil({ step(state) == OnboardingStep.DONE }) { assertEquals(false, state.menuPadShown()); state.select(state.selection.value.count - 1); state.onButton(NxButton.A) }
        state.onButton(NxButton.A)
        assertIs<Screen.Systems>(state.screen.value)
        assertEquals(false, state.menuPadShown())                          // the menu: the choice
    }

    // A layout page: the layout row above one picture of it. A then LEFT / RIGHT step the layout in place (applied at once,
    // the picture following); only Continue goes on.
    @Test fun a_layout_page_steps_its_layout_in_place_and_continue_goes_on() = runTest {
        val (state, settings) = atCustomise(controller = true)
        assertEquals(OnboardingStep.TAB_HOME, step(state))
        val page = assertIs<Screen.Onboarding>(state.screen.value)
        assertEquals(listOf("Layout" to "Grid", "Continue" to null), page.rows.map { it.label to it.secondary })   // the layout alone, named without the tab
        assertEquals(LayoutShot.Tab(MenuCategory.HOME, MenuStyle.GRID), page.shot)
        state.padStep(NxButton.RIGHT)                                      // Grid -> Carousel
        assertEquals(MenuStyle.CAROUSEL, settings.menuStyles[MenuCategory.HOME])
        assertEquals(LayoutShot.Tab(MenuCategory.HOME, MenuStyle.CAROUSEL), assertIs<Screen.Onboarding>(state.screen.value).shot)
        state.padStep(NxButton.RIGHT)                                      // the next one, the page stays
        assertEquals(MenuStyle.MINIMAL, settings.menuStyles[MenuCategory.HOME])
        assertEquals(OnboardingStep.TAB_HOME, step(state))
        state.padStep(NxButton.LEFT)                                       // back to Carousel
        assertEquals(MenuStyle.CAROUSEL, settings.menuStyles[MenuCategory.HOME])
        assertEquals(listOf("Layout", "Orientation", "Continue"), assertIs<Screen.Onboarding>(state.screen.value).rows.map { it.label })
        state.onButton(NxButton.DOWN); state.onButton(NxButton.DOWN); state.onButton(NxButton.A)   // past Orientation (Home's Carousel turns): Continue
        assertEquals(OnboardingStep.TAB_CONSOLES, step(state))
    }

    // On a layout page's last row the d-pad scrolls the picture under the rows first: DOWN while more of it is below,
    // UP while the row is scrolled out of view; then the selection moves as usual.
    @Test fun a_layout_pages_last_row_steps_through_its_picture_first() = runTest {
        val (state, _) = atCustomise(controller = true)
        assertEquals(OnboardingStep.TAB_HOME, step(state))
        val last = assertIs<Screen.Onboarding>(state.screen.value).rows.lastIndex - 1   // Layout (Grid: no Orientation)
        state.select(last)
        state.onOnboardingPictureView(PictureView(more = true))
        state.onButton(NxButton.DOWN)
        assertEquals(last, state.selection.value.index)                   // the picture stepped, the row kept
        state.onOnboardingPictureView(PictureView(more = false, past = true))
        state.onButton(NxButton.DOWN)
        assertEquals(last + 1, state.selection.value.index)               // its end in view: on to Continue
        state.onButton(NxButton.UP)
        assertEquals(last, state.selection.value.index)
        state.onButton(NxButton.UP)
        assertEquals(last, state.selection.value.index)                   // the row scrolled out: the picture steps back first
        state.onOnboardingPictureView(PictureView())
        state.onButton(NxButton.UP)
        assertEquals(if (last > 0) last - 1 else last + 1, state.selection.value.index)   // the row in view: up as usual (wrapping)
    }

    // Home's Carousel stands on end on either side in onboarding too: the row names the side, and stepping the layout
    // puts the side back with the orientation.
    @Test fun onboarding_home_orientation_names_its_side() = runTest {
        val (state, settings) = atCustomise(controller = true)
        assertEquals(OnboardingStep.TAB_HOME, step(state))
        state.padStep(NxButton.RIGHT)                                      // Grid -> Carousel
        fun orientation() = assertIs<Screen.Onboarding>(state.screen.value).rows.first { it.label == "Orientation" }
        assertEquals("Horizontal", orientation().secondary)
        state.select(assertIs<Screen.Onboarding>(state.screen.value).rows.indexOf(orientation()))
        state.padStep(NxButton.RIGHT); assertEquals("Vertical left", orientation().secondary)
        state.padStep(NxButton.RIGHT); assertEquals("Vertical right", orientation().secondary)
        assertEquals(VerticalListAlignment.RIGHT, settings.homeCarouselAlignment)
        assertEquals(LayoutShot.Tab(MenuCategory.HOME, MenuStyle.CAROUSEL, vertical = true, right = true), assertIs<Screen.Onboarding>(state.screen.value).shot)   // its own picture
        state.select(0); state.padStep(NxButton.RIGHT); state.padStep(NxButton.LEFT)   // the layout stepped away and back
        assertEquals(VerticalListAlignment.DEFAULT, settings.homeCarouselAlignment)
        assertEquals("Horizontal", orientation().secondary)
    }

    // A tab's page: its orientation row while it is a Carousel, the picture standing on end with Vertical.
    @Test fun a_tab_layout_page_offers_the_carousels_orientation() = runTest {
        val (state, settings) = atCustomise(controller = true)
        advanceOnboardingTo(state, OnboardingStep.TAB_CONSOLES)
        state.select(0)
        repeat(10) { if (MenuStyles.styleOf(settings.menuStyles, MenuCategory.CONSOLES) != MenuStyle.LIST) state.padStep(NxButton.RIGHT) }
        assertEquals(listOf("Layout", "Continue"), assertIs<Screen.Onboarding>(state.screen.value).rows.map { it.label })   // List: no orientation
        repeat(10) { if (MenuStyles.styleOf(settings.menuStyles, MenuCategory.CONSOLES) != MenuStyle.CAROUSEL) state.padStep(NxButton.RIGHT) }
        assertEquals(listOf("Layout" to "Carousel", "Orientation" to "Horizontal", "Continue" to null), assertIs<Screen.Onboarding>(state.screen.value).rows.map { it.label to it.secondary })
        state.select(1); state.padStep(NxButton.RIGHT)
        assertEquals(MenuOrientation.VERTICAL, settings.menuOrientations[MenuCategory.CONSOLES])
        assertEquals(LayoutShot.Tab(MenuCategory.CONSOLES, MenuStyle.CAROUSEL, vertical = true), assertIs<Screen.Onboarding>(state.screen.value).shot)
        assertEquals(1, state.selection.value.index)                       // the row stays selected
    }

    // The game lists' page: orientation for a Carousel, alignment once it stands on end; the picture follows.
    @Test fun the_game_lists_page_offers_orientation_and_alignment() = runTest {
        val (state, settings) = atCustomise(controller = true)
        advanceOnboardingTo(state, OnboardingStep.GAME_LISTS)
        state.select(0)
        repeat(10) { if (settings.gameListStyle != MenuStyle.CAROUSEL) state.padStep(NxButton.RIGHT) }   // the default 3D box art draws it as the Backdrop row
        assertEquals(listOf("Layout", "Orientation", "Art type", "Continue"), assertIs<Screen.Onboarding>(state.screen.value).rows.map { it.label })
        state.select(1); state.padStep(NxButton.RIGHT)                    // Vertical left: no row of its own for the side
        assertEquals(listOf("Layout", "Orientation", "Art type", "Continue"), assertIs<Screen.Onboarding>(state.screen.value).rows.map { it.label })
        assertEquals("Vertical left", assertIs<Screen.Onboarding>(state.screen.value).rows[1].secondary)
        state.padStep(NxButton.RIGHT)                                       // Vertical right
        assertEquals(VerticalListAlignment.RIGHT, settings.gameListVerticalAlignment)
        assertEquals(LayoutShot.Games(MenuStyle.BACKDROP, vertical = true, right = true), assertIs<Screen.Onboarding>(state.screen.value).shot)
    }

    // The game lists' page under Grid: its art type row, stepping the Grid's own setting.
    @Test fun the_game_lists_page_offers_the_grids_art_type() = runTest {
        val (state, settings) = atCustomise(controller = true)
        settings.gameListStyle = MenuStyle.GRID
        advanceOnboardingTo(state, OnboardingStep.GAME_LISTS)
        val rows = { assertIs<Screen.Onboarding>(state.screen.value).rows }
        assertEquals(listOf("Layout" to "Grid", "Art type" to "Square art", "Continue" to null), rows().map { it.label to it.secondary })
        state.select(1); state.padStep(NxButton.RIGHT)
        assertEquals(GridArt.LANDSCAPE, settings.gameListGridArt)
        assertEquals("Landscape art", rows()[1].secondary)
        assertEquals(CarouselArt.DEFAULT, settings.carouselArt)
    }

    // A game list Carousel offers its orientation whatever its art type: cards and cut-outs both turn.
    @Test fun the_game_lists_page_offers_orientation_for_every_carousel_art() = runTest {
        for (art in CarouselArt.entries) {
            val (state, settings) = atCustomise(controller = true)
            settings.gameListStyle = MenuStyle.CAROUSEL; settings.carouselArt = art
            advanceOnboardingTo(state, OnboardingStep.GAME_LISTS)
            assertTrue("Orientation" in assertIs<Screen.Onboarding>(state.screen.value).rows.map { it.label }, "$art")
        }
    }

    @Test fun the_game_lists_page_steps_its_art_type_row() = runTest {
        val (state, settings) = atCustomise(controller = true)
        settings.gameListStyle = MenuStyle.CAROUSEL
        advanceOnboardingTo(state, OnboardingStep.GAME_LISTS)
        fun rowOf(label: String) = assertIs<Screen.Onboarding>(state.screen.value).rows.indexOfFirst { it.label == label }
        assertEquals(CarouselArt.BOX3D, settings.carouselArt)
        state.select(rowOf("Art type")); state.padStep(NxButton.RIGHT)
        assertEquals(CarouselArt.BOX2D, settings.carouselArt)
        state.padStep(NxButton.LEFT); state.padStep(NxButton.LEFT)
        assertEquals(CarouselArt.PORTRAIT, settings.carouselArt)   // wraps
        assertEquals("Portrait art", assertIs<Screen.Onboarding>(state.screen.value).rows[rowOf("Art type")].secondary)
        assertEquals(LayoutShot.Games(MenuStyle.CAROUSEL, carouselArt = CarouselArt.PORTRAIT), assertIs<Screen.Onboarding>(state.screen.value).shot)
    }

    @Test fun the_game_lists_page_steps_through_four_layouts() = runTest {
        val (state, settings) = atCustomise(controller = true)
        advanceOnboardingTo(state, OnboardingStep.GAME_LISTS)
        val page = assertIs<Screen.Onboarding>(state.screen.value)
        assertEquals("Layout", page.rows[0].label)
        val seen = mutableSetOf<MenuStyle>()
        state.select(0)
        repeat(MenuStyles.GAME_LIST_STYLES.size) { state.padStep(NxButton.RIGHT); seen += settings.gameListStyle }
        assertEquals(MenuStyles.GAME_LIST_STYLES.toSet(), seen)
        assertEquals(LayoutShot.Games(settings.gameListStyle), assertIs<Screen.Onboarding>(state.screen.value).shot)
    }

    // Only the layout's own rows: the Games tab and the Backdrop stay in Settings.
    @Test fun the_game_lists_onboarding_page_has_only_the_layout_rows() = runTest {
        val (state, _) = atCustomise(controller = true)
        advanceOnboardingTo(state, OnboardingStep.GAME_LISTS)
        val page = assertIs<Screen.Onboarding>(state.screen.value)
        assertEquals("How a console's or a collection's games lay out.", page.details.last())
        assertTrue("A tab that lists every game from every console." !in page.details)
        assertTrue(page.rows.none { it.label == "Games tab" || it.label == "Backdrop" })
    }

    @Test fun skipping_customise_leaves_the_games_tab_shown() = runTest {
        val (state, settings) = atCustomise(yes = false)
        state.select(1); state.onButton(NxButton.A)         // Use the defaults
        assertEquals(OnboardingStep.ACCENT, step(state))
        assertTrue(settings.showGamesTab)
    }

    // B from the first customise page goes back to the question.
    @Test fun b_from_the_first_customise_page_returns_to_the_question() = runTest {
        val (state, _) = atCustomise()
        assertEquals(OnboardingStep.PAD, step(state))
        state.onButton(NxButton.B)
        assertEquals(OnboardingStep.CUSTOMISE, step(state))
    }

    // each page opens on the value in use.
    @Test fun customise_pages_open_on_the_current_values() = runTest {
        val (state, settings) = atCustomise(yes = false)
        settings.padSkin = false; settings.padTheme = PadTheme.NX_EMBER; settings.titleHidden = com.nxredux.mobile.settings.InfoToggles.titleHiddenAfterPageTitle(false); settings.menuTabName = false
        settings.menuStyles = MenuCategory.entries.associateWith { MenuStyle.LIST }; settings.gameListStyle = MenuStyle.CAROUSEL; settings.carouselArt = CarouselArt.SQUARE
        state.select(0); state.onButton(NxButton.A)                         // Yes
        assertEquals("Off", assertIs<Screen.Onboarding>(state.screen.value).rows[0].secondary)   // PAD shows the value in use
        state.select(0); state.onButton(NxButton.A)                         // On
        assertEquals("NX Ember", assertIs<Screen.Onboarding>(state.screen.value).rows[1].secondary)
        state.select(2); state.onButton(NxButton.A)                         // Continue
        assertEquals("List", assertIs<Screen.Onboarding>(state.screen.value).rows[0].secondary)   // HOME on List
        repeat(4) { state.select(state.selection.value.count - 1); state.onButton(NxButton.A) }   // each tab's Continue
        assertEquals(OnboardingStep.GAME_LISTS, step(state))
        assertEquals("Carousel", assertIs<Screen.Onboarding>(state.screen.value).rows[0].secondary)
    }

    // A failed sign-in with a token already kept (signed in before) stays on the step with its error.
    @Test fun onboarding_sign_in_failure_with_an_old_token_still_stays() = runTest {
        val f = raOnboarding(); val state = f.state
        (state.settings as MemorySettings).raToken = "old"
        f.http.on("login2", body = """{"Success":false,"Error":"Bad password"}""")
        state.select(0); state.onButton(NxButton.A)
        state.onboardingDraftUser("me"); state.onboardingDraftPassword("wrong"); state.onButton(NxButton.A)
        advanceUntilIdle()
        if (state.error.value != null) state.onButton(NxButton.A)
        val s = assertIs<Screen.Onboarding>(state.screen.value)
        assertEquals(OnboardingStep.RA_SIGN_IN, s.step)
        assertTrue(s.details.any { "Bad password" in it }, "${s.details}")
    }

    // First setup's in-app folder picker is before onboarding asks about the menu pad: no pad there either.
    @Test fun the_menu_pad_stays_hidden_in_first_setups_folder_picker() = runTest {
        val settings = MemorySettings().apply { allFilesAsked = true; onboardingDone = null; padSkin = true }
        val st = state(settings, fileSource(), allFiles = FakeAllFilesAccess(isGranted = true), localFiles = localFiles())
        st.load()
        st.getStarted()                                   // Get started
        assertEquals(false, st.menuPadShown())
        st.setHomePast(fileHome)                          // on to the ROMs folder offer
        st.select(0); st.onButton(NxButton.A)             // Add folder
        assertIs<Screen.FilePicker>(st.screen.value)
        assertEquals(false, st.menuPadShown())
        pickRow(st, "Loose")                              // one storage: the picker opens in it
        assertEquals(false, st.menuPadShown())
    }

    // --- All files access ---

    // First setup's All files step: B goes back to the welcome, its Skip row on to the home pick.
    @Test fun b_on_the_all_files_step_goes_back_to_the_welcome_and_skip_goes_on() = runTest {
        val access = FakeAllFilesAccess(declared = true, isGranted = false)
        val settings = MemorySettings().apply { onboardingDone = null }
        val st = state(settings, allFiles = access)
        st.load()
        st.getStarted()                             // Get started
        assertIs<Screen.PermissionsStep>(st.screen.value)
        st.onButton(NxButton.B)
        assertEquals(OnboardingStep.WELCOME, assertIs<Screen.Onboarding>(st.screen.value).step)
        assertFalse(settings.allFilesAsked)
        st.getStarted()
        assertIs<Screen.PermissionsStep>(st.screen.value)
        assertTrue(st.back())                               // the system back likewise
        assertEquals(OnboardingStep.WELCOME, assertIs<Screen.Onboarding>(st.screen.value).step)
        st.getStarted()
        st.select(1); st.onButton(NxButton.A)               // Skip
        assertTrue(settings.allFilesAsked)
        assertIs<Screen.PickFolder>(st.screen.value)
        assertEquals(0, access.opened)
    }

    // The Permissions page: a row per permission this device uses, with its status; a row asks, Continue goes on.
    @Test fun first_setup_asks_for_its_permissions_once_before_the_home_pick() = runTest {
        val access = FakeAllFilesAccess(declared = true, isGranted = false)
        val settings = MemorySettings()
        val picker = RecordingPicker()
        val st = state(settings, picker = picker, allFiles = access)
        st.load()
        assertEquals(Screen.PermissionsStep(allFiles = false, notifications = null), st.screen.value)
        assertEquals(ListSelection(0, 2), st.selection.value)         // All files access, Continue
        st.onButton(NxButton.A)                                         // All files access: Android's page
        assertEquals(1, access.opened)
        assertFalse(settings.allFilesAsked)
        st.onAllFilesAccessChanged()                                    // back, not granted: the page stays
        assertEquals(Screen.PermissionsStep(allFiles = false, notifications = null), st.screen.value)
        access.isGranted = true
        st.onAllFilesAccessChanged()                                    // granted: its row says so
        assertEquals(Screen.PermissionsStep(allFiles = true, notifications = null), st.screen.value)
        st.select(1); st.onButton(NxButton.A)                           // Continue
        assertTrue(settings.allFilesAsked)
        assertIs<Screen.PickFolder>(st.screen.value)
        val again = state(settings, allFiles = FakeAllFilesAccess(declared = true, isGranted = false))
        again.load()
        assertIs<Screen.PickFolder>(again.screen.value)                 // asked once
    }

    @Test fun notifications_are_asked_on_the_same_page() = runTest {
        val notifications = FakeNotificationAccess(isGranted = false)
        val settings = MemorySettings()
        val st = state(settings, allFiles = FakeAllFilesAccess(declared = true, isGranted = true), notifications = notifications)
        st.load()
        assertEquals(Screen.PermissionsStep(allFiles = true, notifications = false), st.screen.value)
        st.select(1); st.onButton(NxButton.A)                           // Notifications
        assertEquals(1, notifications.requests)
        notifications.isGranted = true
        st.onAllFilesAccessChanged()
        assertEquals(Screen.PermissionsStep(allFiles = true, notifications = true), st.screen.value)
        assertEquals(3, st.selection.value.count)
    }

    @Test fun no_permissions_page_when_everything_is_granted() = runTest {
        val st = state(MemorySettings(), allFiles = FakeAllFilesAccess(declared = true, isGranted = true), notifications = FakeNotificationAccess(isGranted = true))
        st.load()
        assertIs<Screen.PickFolder>(st.screen.value)
    }

    @Test fun skip_or_back_goes_on_to_the_home_pick_at_once() = runTest {
        val access = FakeAllFilesAccess(declared = true, isGranted = false)
        val settings = MemorySettings()
        val st = state(settings, allFiles = access)
        st.load()
        st.onButton(NxButton.B)
        assertIs<Screen.PickFolder>(st.screen.value)
        assertTrue(settings.allFilesAsked)
        assertEquals(0, access.opened)
        val other = state(MemorySettings(), allFiles = access)
        other.load()
        assertTrue(other.back())
        assertIs<Screen.PickFolder>(other.screen.value)
    }

    @Test fun no_step_where_the_permission_is_not_declared_or_already_granted() = runTest {
        for (access in listOf(FakeAllFilesAccess(declared = false), FakeAllFilesAccess(declared = true, isGranted = true), null)) {
            val st = state(MemorySettings(), allFiles = access)
            st.load()
            assertIs<Screen.PickFolder>(st.screen.value, "$access")
        }
    }

    @Test fun first_home_pick_offers_an_extra_folder_then_skip_lands_on_systems() = runTest {
        val state = state(MemorySettings())
        state.load()
        state.setHomePast(ContentRef("Home"))
        assertIs<Screen.AddFirstExtra>(state.screen.value)
        state.onButton(NxButton.B)
        assertIs<Screen.Systems>(state.screen.value)
    }

    @Test fun a_on_the_offer_opens_the_extra_picker_and_a_good_pick_lands_on_systems_with_its_consoles() = runTest {
        val settings = MemorySettings()
        val picker = RecordingPicker()
        val state = state(settings, picker = picker)
        state.load()
        state.setHomePast(ContentRef("Home"))
        state.onButton(NxButton.A)
        assertEquals(1, picker.extraPicks)
        assertIs<Screen.AddFirstExtra>(state.screen.value)
        state.addExtra(ContentRef("sd/Loose"))
        state.select(state.selection.value.count - 1); state.onButton(NxButton.A)                                         // the summary's Continue
        val systems = assertIs<Screen.Systems>(state.screen.value)
        assertEquals(2, systems.systems.first { it.tag == "GBA" }.gameCount)   // Mario (home) + Kirby (the extra)
        assertTrue(systems.systems.none { it.unassigned })
    }

    @Test fun an_overlapping_first_extra_keeps_the_offer_with_an_error() = runTest {
        val settings = MemorySettings()
        val state = state(settings)
        state.load()
        state.setHomePast(ContentRef("Home"))
        state.addExtra(ContentRef("Home"))
        assertEquals("That folder is your home folder.", state.error.value)
        assertIs<Screen.AddFirstExtra>(state.screen.value)
        assertEquals(emptyList<ExtraFolder>(), settings.extraFolders)
    }

    @Test fun a_home_repick_from_settings_does_not_offer_an_extra() = runTest {
        val src = FakeRomsSource(dirs = mapOf("Home" to emptyList(), "Home2" to emptyList()))
        val state = state(MemorySettings(ContentRef("Home")), src)
        state.load()
        state.setHomePast(ContentRef("Home2"))
        assertIs<Screen.Systems>(state.screen.value)
    }

    @Test fun a_roms_folder_mispick_does_not_offer_an_extra() = runTest {
        val settings = MemorySettings()
        val state = state(settings)
        state.load()
        state.setHomePast(ContentRef("Home/Roms"))
        assertIs<Screen.PickFolder>(state.screen.value)
        assertTrue(state.error.value!!.contains("Pick its parent"))
        assertNull(settings.treeRef)
    }

    @Test fun back_on_the_offer_skips() = runTest {
        val state = state(MemorySettings())
        state.load()
        state.setHomePast(ContentRef("Home"))
        assertIs<Screen.AddFirstExtra>(state.screen.value)
        assertTrue(state.back())
        assertIs<Screen.Systems>(state.screen.value)
    }

    @Test fun a_retry_after_a_failed_first_load_still_offers_an_extra() = runTest {
        var failing = true
        val flaky = object : RomsSource by source {
            override suspend fun listChildren(dir: ContentRef): List<Entry> = if (failing) throw IllegalStateException("boom") else source.listChildren(dir)
        }
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings, flaky)
        state.load()                                   // transient failure: the tree is kept, the picker shows
        assertIs<Screen.PickFolder>(state.screen.value)
        assertEquals(ContentRef("Home"), settings.treeRef)
        state.dismissError()
        failing = false
        state.setHomePast(ContentRef("Home"))
        assertIs<Screen.AddFirstExtra>(state.screen.value)
    }

    @Test fun adding_an_extra_from_the_first_setup_offer_lands_on_systems_after_its_summary() = runTest {
        val state = state(MemorySettings())
        state.load()
        state.setHomePast(ContentRef("Home"))
        assertIs<Screen.AddFirstExtra>(state.screen.value)
        state.addExtra(ContentRef("sd/Loose"))
        assertIs<Screen.FolderSummary>(state.screen.value)
        state.select(state.selection.value.count - 1); state.onButton(NxButton.A)                                         // Continue
        assertIs<Screen.Systems>(state.screen.value)
    }

    /** An RA fixture with onboarding to do, resumed at RetroAchievements sign-in. */
    private fun TestScope.raOnboarding(): RaFixture {
        val store = FakeRaStore(); val http = FakeRaHttp()
        val settings = MemorySettings(ContentRef("Home")).apply { onboardingDone = false; onboardingStep = OnboardingStep.RA_SIGN_IN.name }
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        val controller = RaController(fakePlatform(store, http), settings, { null }, scope, now = { 0L })
        return RaFixture(AppState(AppDeps(settings, source, RecordingRunner(), RecordingPicker(), achievements = controller, compute = UnconfinedTestDispatcher(testScheduler)), scope).also { it.load() }, store, http, controller)
    }

    // a rotation or a controller while the sign-in prompt is open keeps the prompt and what was typed.
    @Test fun a_device_change_keeps_the_sign_in_prompt_and_its_typing() = runTest {
        val f = raOnboarding(); val state = f.state
        state.select(0); state.onButton(NxButton.A)
        state.onboardingDraftUser("someone")
        state.onPadContext(portrait = false, controller = true)
        val s = assertIs<Screen.Onboarding>(state.screen.value)
        assertTrue(s.prompt)
        assertEquals("someone", s.draftUser)
    }

    // Onboarding's sign-in: a failed one stays with the error; a good one goes on to the download offer, which starts it.
    @Test fun onboarding_sign_in_failure_stays_and_success_offers_the_download() = runTest {
        val f = raOnboarding(); val state = f.state
        assertEquals(OnboardingStep.RA_SIGN_IN, assertIs<Screen.Onboarding>(state.screen.value).step)
        f.http.on("login2", body = """{"Success":false,"Error":"Bad password"}""")
        state.select(0); state.onButton(NxButton.A)
        assertTrue(assertIs<Screen.Onboarding>(state.screen.value).prompt)
        state.onboardingDraftUser("me"); state.onboardingDraftPassword("wrong"); state.onButton(NxButton.A)
        advanceUntilIdle()
        if (state.error.value != null) state.onButton(NxButton.A)          // the failure's own message, dismissed
        val failed = assertIs<Screen.Onboarding>(state.screen.value)
        assertEquals(OnboardingStep.RA_SIGN_IN, failed.step)
        assertFalse(failed.prompt)
        assertTrue(failed.details.any { "Bad password" in it }, "${failed.details}")
        f.http.on("login2", body = """{"Success":true,"User":"Me","Token":"tok","Score":1,"SoftcoreScore":5}""")
        state.select(0); state.onButton(NxButton.A)
        state.onboardingDraftUser("me"); state.onboardingDraftPassword("right"); state.onButton(NxButton.A)
        advanceUntilIdle()
        val offer = assertIs<Screen.Onboarding>(state.screen.value)
        assertEquals(OnboardingStep.RA_DOWNLOAD, offer.step)
        assertEquals(listOf("Download now", "Skip"), offer.rows.map { it.label })
    }

    // The setup sign-in prompt is a text box: the d-pad goes to its fields (DOWN to the password), not to the page.
    @Test fun the_onboarding_sign_in_prompt_takes_the_d_pad_as_text_entry() = runTest {
        val state = raOnboarding().state
        assertFalse(state.textEntryOpen)
        state.select(0); state.onButton(NxButton.A)
        assertTrue(state.textEntryOpen)
        state.onButton(NxButton.B)
        assertFalse(state.textEntryOpen)
    }

    // A sign-in still running when the user skips on still counts: once it succeeds, the download offer follows.
    @Test fun a_sign_in_that_ends_after_skip_still_offers_the_download() = runTest {
        val f = raOnboarding(); val state = f.state
        val answer = kotlinx.coroutines.CompletableDeferred<Unit>()
        f.http.responders["login2"] = { answer.await(); com.nxredux.mobile.achievements.RaResponse(200, """{"Success":true,"User":"Me","Token":"tok","Score":1,"SoftcoreScore":5}""") }
        state.select(0); state.onButton(NxButton.A)
        state.onboardingDraftUser("me"); state.onboardingDraftPassword("right"); state.onButton(NxButton.A)
        runCurrent()
        state.select(1); state.onButton(NxButton.A)                          // Skip while it signs in
        val next = assertIs<Screen.Onboarding>(state.screen.value).step
        assertTrue(next != OnboardingStep.RA_SIGN_IN && next != OnboardingStep.RA_DOWNLOAD)
        answer.complete(Unit); advanceUntilIdle()
        assertEquals(next, assertIs<Screen.Onboarding>(state.screen.value).step)   // the page stays
        state.onButton(NxButton.B)                                           // the download offer is a step now
        assertEquals(OnboardingStep.RA_DOWNLOAD, assertIs<Screen.Onboarding>(state.screen.value).step)
    }

    @Test fun onboarding_b_closes_the_sign_in_prompt() = runTest {
        val state = raOnboarding().state
        state.select(0); state.onButton(NxButton.A)
        state.onButton(NxButton.B)
        val s = assertIs<Screen.Onboarding>(state.screen.value)
        assertFalse(s.prompt); assertEquals(OnboardingStep.RA_SIGN_IN, s.step)
    }

    // A restart during first setup's folder steps comes back to them (the home page, then the ROMs-folder offer), not
    // straight on to the onboarding steps.
    @Test fun a_restart_during_the_folder_steps_resumes_them() = runTest {
        val settings = freshInstall()
        val src = messyHome()
        val first = state(settings, src = src)
        first.load(); first.onButton(NxButton.A)
        first.setHome(ContentRef("M")); advanceUntilIdle()
        assertIs<Screen.FolderSummary>(first.screen.value)
        val again = state(settings, src = src)                             // the app killed and opened again
        again.load(); advanceUntilIdle()
        assertEquals(Recents.HOME, assertIs<Screen.FolderSummary>(again.screen.value).extraId)
        again.select(0); again.onButton(NxButton.A)                         // Move off
        again.select(again.selection.value.count - 1); again.onButton(NxButton.A); advanceUntilIdle()
        assertIs<Screen.AddFirstExtra>(again.screen.value)
    }
}
