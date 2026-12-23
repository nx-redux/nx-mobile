package com.nxredux.mobile.ui

import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.settings.ImportResult
import com.nxredux.mobile.settings.ImportSource
import com.nxredux.mobile.settings.SaveTransfer
import com.nxredux.mobile.settings.SaveTransferRules
import com.nxredux.mobile.settings.TransferReport
import com.nxredux.mobile.storage.ImportSummary
import com.nxredux.mobile.storage.RetroArchFolders
import com.nxredux.mobile.storage.SaveFormat
import com.nxredux.mobile.storage.SkipReason
import com.nxredux.mobile.storage.SkippedFile
import com.nxredux.mobile.storage.StateFormat
import com.nxredux.mobile.ui.pad.NxButton
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

/** The Saves page, Import saves and Import BIOS, in Settings and in first setup. */
@OptIn(ExperimentalCoroutinesApi::class)
class AppStateImportTest : AppStateRig() {
    // Settings → Library → Saves, NX Redux's three save-naming settings with its labels and defaults.
    @Test fun saves_page_cycles_the_handheld_formats() = runTest {
        val settings = MemorySettings(ContentRef("Home"))
        val state = state(settings)
        state.load()
        state.openSettings(SettingsSection.LIBRARY)
        val lib = assertIs<Screen.Settings>(state.screen.value)
        state.select(lib.rows.indexOfFirst { it.kind == SettingsKind.SAVES })
        state.onButton(NxButton.A)
        fun page() = assertIs<Screen.Settings>(state.screen.value)
        assertEquals(SettingsSection.SAVES, page().section)
        assertEquals(
            listOf(
                Triple(SettingsKind.SAVE_FORMAT, "Save format", "Retroarch (uncompressed)"),
                Triple(SettingsKind.STATE_FORMAT, "Save state format", "Retroarch (uncompressed)"),
                Triple(SettingsKind.EXTRACTED_NAME, "Use extracted file name", "Off"),
                Triple(SettingsKind.EXPORT_SAVES, "Export saves", null),
                Triple(SettingsKind.IMPORT_SAVES, "Import saves", null),
            ),
            page().rows.map { Triple(it.kind, it.label, it.secondary) },
        )
        state.padStep(NxButton.RIGHT)                                // Save format: RIGHT steps forward
        assertEquals(SaveFormat.GENERIC, settings.saveFormat)
        state.padStep(NxButton.RIGHT)                                // wraps to MinUI
        assertEquals(SaveFormat.MINUI, settings.saveFormat)
        assertEquals("MinUI", page().rows[0].secondary)
        state.onButton(NxButton.DOWN); state.padStep(NxButton.LEFT)  // Save state format: back one
        assertEquals(StateFormat.RETROARCH_COMPRESSED, settings.stateFormat)
        state.onButton(NxButton.DOWN); state.onButton(NxButton.A)     // Use extracted file name
        assertEquals(true, settings.useExtractedFileName)
        assertEquals("On", page().rows[2].secondary)
        state.onButton(NxButton.B)                                    // back on Library's Saves row
        assertEquals(SettingsSection.LIBRARY, page().section)
        assertEquals(SettingsKind.SAVES, page().rows[state.selection.value.index].kind)
    }

    // Library's Saves group: after ROM folders, before Games; Emulators does not list it; B from Saves lands on it.
    @Test fun saves_is_a_library_row_and_b_from_it_returns_to_its_row() = runTest {
        val st = state(MemorySettings(ContentRef("Home")), data = FakeUserData(hidden = listOf(mario)))   // a hidden game: its row follows
        st.load()
        st.openSettings(SettingsSection.LIBRARY)
        val rows = assertIs<Screen.Settings>(st.screen.value).rows
        val at = rowIndex(st, SettingsKind.SAVES)
        assertEquals(SettingsRow(SettingsKind.SAVES, "Saves"), rows[at])
        assertEquals(SettingsKind.ADD_EXTRA, rows[at - 1].kind)                      // after Add ROM folder (no All files access here)
        assertTrue(rows.subList(at + 1, rows.size).all { it.kind == SettingsKind.UNASSIGNED || it.kind == SettingsKind.HIDDEN })   // then the game lists
        assertEquals(SettingsKind.HIDDEN, rows.last().kind)
        val touch = settingsTouchRow(rows[at], null, SettingsSection.LIBRARY)
        assertTrue(touch.opens)
        assertEquals("", touch.info)                                                    // compact: its text behind the info icon
        assertEquals("Save file formats, and export or import your saves", touch.detail)
        st.openSettings(SettingsSection.EMULATORS)
        assertTrue(assertIs<Screen.Settings>(st.screen.value).rows.none { it.kind == SettingsKind.SAVES })
        st.openSettings(SettingsSection.LIBRARY)
        st.select(at); st.onButton(NxButton.A)
        assertEquals(SettingsSection.SAVES, assertIs<Screen.Settings>(st.screen.value).section)
        st.onButton(NxButton.B)
        assertEquals(SettingsSection.LIBRARY, assertIs<Screen.Settings>(st.screen.value).section)
        assertEquals(at, st.selection.value.index)
        st.onButton(NxButton.B)
        assertIs<Screen.SettingsMenu>(st.screen.value)
        assertEquals(0, st.selection.value.index)                    // the menu on Library
    }

    private class RecordingTransfer(private val result: ImportResult = ImportResult.Done(ImportSummary(saves = 1))) : SaveTransfer {
        val calls = mutableListOf<String>()
        override var importing = false
        override fun exportSaves(report: TransferReport) { calls += "export"; report("Exported 1 save and 0 states (0.0 MB)", true) }
        override fun importSaves(source: ImportSource, progress: (String) -> Unit, done: (ImportResult) -> Unit) { calls += "import $source"; done(result) }
    }

    /** Reports progress at once and keeps the result for the test to deliver ([finish]). */
    private class SlowTransfer : SaveTransfer {
        override var importing = false
        private var pending: ((ImportResult) -> Unit)? = null
        override fun exportSaves(report: TransferReport) = Unit
        override fun importSaves(source: ImportSource, progress: (String) -> Unit, done: (ImportResult) -> Unit) { importing = true; pending = done; progress("Working…") }
        fun finish(result: ImportResult) { importing = false; pending!!(result) }
    }

    @Test fun the_progress_notice_stays_until_the_summary_replaces_it() = runTest {
        val transfer = SlowTransfer()
        val st = state(MemorySettings(ContentRef("Home")), saveTransfer = transfer)
        st.load()
        st.openSettings(SettingsSection.IMPORT_SAVES)
        st.onButton(NxButton.A)                                             // From a folder
        assertEquals("Working…", st.notice.value)
        advanceTimeBy(60_000); runCurrent()
        assertEquals("Working…", st.notice.value)                          // no timeout
        st.onButton(NxButton.DOWN)
        assertEquals("Working…", st.notice.value)                          // nor does a press clear it
        transfer.finish(ImportResult.Done(ImportSummary(saves = 1)))
        assertNull(st.notice.value)                                         // the results page replaces it
        assertEquals(SettingsSection.IMPORT_RESULT, assertIs<Screen.Settings>(st.screen.value).section)
    }

    @Test fun a_game_does_not_start_while_an_import_runs() = runTest {
        val transfer = RecordingTransfer().apply { importing = true }
        val runner = RecordingRunner()
        val st = state(MemorySettings(ContentRef("Home")), runner = runner, saveTransfer = transfer)
        st.load()
        val systems = assertIs<Screen.Systems>(st.screen.value)
        st.openSystem(systems.systems.first { it.tag == "NDS" })
        val game = assertIs<Screen.Games>(st.screen.value).games[0]
        st.play(game)
        assertEquals(emptyList(), runner.launched)
        assertEquals("Importing saves… please wait", st.notice.value)
        transfer.importing = false
        st.play(game)
        assertEquals(1, runner.launched.size)
    }

    @Test fun import_and_launch_refusals() {
        assertEquals("Close the running game first, then import.", SaveTransferRules.importRefusal(gameScreenAlive = true))
        assertNull(SaveTransferRules.importRefusal(gameScreenAlive = false))
        assertEquals("Importing saves… please wait", SaveTransferRules.launchRefusal(importing = true))
        assertNull(SaveTransferRules.launchRefusal(importing = false))
    }

    // Saves live only inside the app; Export and Import are on the Saves page.
    @Test fun saves_page_has_export_import_and_the_note() = runTest {
        val transfer = RecordingTransfer()
        val st = state(MemorySettings(ContentRef("Home")), saveTransfer = transfer)
        st.load()
        st.openSettings(SettingsSection.SAVES)
        val rows = assertIs<Screen.Settings>(st.screen.value).rows
        assertEquals(
            listOf("Save format", "Save state format", "Use extracted file name", "Export saves", "Import saves"),
            rows.map { it.label },
        )
        // The note is the page's banner, under its title, not a row.
        assertEquals("Saves are stored inside the app. Export them before uninstalling or clearing app data.", assertIs<Screen.Settings>(st.screen.value).banner)
        st.select(rows.indexOfFirst { it.kind == SettingsKind.EXPORT_SAVES }); st.onButton(NxButton.A)
        assertEquals(listOf("export"), transfer.calls)
        assertEquals("Exported 1 save and 0 states (0.0 MB)", st.notice.value)
    }

    private class FakeBiosIntake(var result: com.nxredux.mobile.bios.BiosIntakeResult = com.nxredux.mobile.bios.BiosIntakeResult.Message("No BIOS found")) : com.nxredux.mobile.bios.BiosIntake {
        val calls = mutableListOf<com.nxredux.mobile.bios.BiosSource>()
        override val running = false
        override fun import(source: com.nxredux.mobile.bios.BiosSource, progress: (String) -> Unit, done: (com.nxredux.mobile.bios.BiosIntakeResult) -> Unit) { calls += source; progress("Working…"); done(result) }
    }

    private fun biosDone(): com.nxredux.mobile.bios.BiosIntakeResult {
        val plan = com.nxredux.mobile.bios.BiosIntakePlan(
            listOf(com.nxredux.mobile.bios.BiosWrite("gb_bios.bin", "GB", "gb_bios.bin", com.nxredux.mobile.bios.BiosOutcome.VERIFIED, bootChange = true)), emptyList(), 2,
        )
        return com.nxredux.mobile.bios.BiosIntakeResult.Done(com.nxredux.mobile.bios.BiosIntakeSummary(plan, emptyList()))
    }

    @Test fun library_has_import_bios_after_saves() = runTest {
        val st = state(MemorySettings(ContentRef("Home")), biosIntake = FakeBiosIntake())
        st.load()
        st.openSettings(SettingsSection.LIBRARY)
        val kinds = assertIs<Screen.Settings>(st.screen.value).rows.map { it.kind }
        assertEquals(kinds.indexOf(SettingsKind.SAVES) + 1, kinds.indexOf(SettingsKind.IMPORT_BIOS))
        val plain = state(MemorySettings(ContentRef("Home")))
        plain.load()
        plain.openSettings(SettingsSection.LIBRARY)
        assertFalse(assertIs<Screen.Settings>(plain.screen.value).rows.any { it.kind == SettingsKind.IMPORT_BIOS })
    }

    @Test fun import_bios_row_info() {
        assertEquals(
            "Copy BIOS in from a folder, files or a zip. You can also put them in Bios/ yourself.",
            settingsInfo(SettingsRow(SettingsKind.IMPORT_BIOS, "Import BIOS")).detail,
        )
    }

    @Test fun import_bios_page_has_four_sources() = runTest {
        val intake = FakeBiosIntake(biosDone())
        val st = state(MemorySettings(ContentRef("Home")), biosIntake = intake)
        st.load()
        fun page() = assertIs<Screen.Settings>(st.screen.value)
        st.openSettings(SettingsSection.IMPORT_BIOS)
        assertEquals(listOf("From a folder", "From files", "From a zip file", "From RetroArch"), page().rows.map { it.label })
        for ((i, source) in com.nxredux.mobile.bios.BiosSource.entries.withIndex()) {
            st.openSettings(SettingsSection.IMPORT_BIOS)
            st.select(i); st.onButton(NxButton.A)
            assertEquals(source, intake.calls.last())
            assertIs<Screen.BiosImportResult>(st.screen.value)
        }
    }

    @Test fun import_bios_done_shows_the_result_page_and_done_returns_to_library() = runTest {
        val st = state(MemorySettings(ContentRef("Home")), biosIntake = FakeBiosIntake(biosDone()))
        st.load()
        st.openSettings(SettingsSection.LIBRARY)
        st.select(assertIs<Screen.Settings>(st.screen.value).rows.indexOfFirst { it.kind == SettingsKind.IMPORT_BIOS }); st.onButton(NxButton.A)
        assertEquals(SettingsSection.IMPORT_BIOS, assertIs<Screen.Settings>(st.screen.value).section)
        st.onButton(NxButton.A)                                             // From a folder
        val page = assertIs<Screen.BiosImportResult>(st.screen.value)
        assertNull(st.notice.value)
        assertEquals("Imported 1 BIOS", page.summary.headline())
        assertEquals(listOf("Game Boy: gb_bios.bin (verified, changes boot)", "", "2 other files skipped. Anything skipped can still go in Bios/<CONSOLE>/ by hand."), page.summary.lines())
        assertEquals(0, st.selection.value.index)                          // Done, the page's one button, has the highlight
        st.onButton(NxButton.DOWN)
        assertEquals(0, st.selection.value.index)                          // nothing else to select
        st.onButton(NxButton.A)                                             // Done
        val back = assertIs<Screen.Settings>(st.screen.value)
        assertEquals(SettingsSection.LIBRARY, back.section)
        assertEquals(SettingsKind.IMPORT_BIOS, back.rows[st.selection.value.index].kind)
    }

    @Test fun b_on_the_bios_result_page_returns_to_library() = runTest {
        val st = state(MemorySettings(ContentRef("Home")), biosIntake = FakeBiosIntake(biosDone()))
        st.load()
        st.openSettings(SettingsSection.IMPORT_BIOS); st.onButton(NxButton.A)
        assertIs<Screen.BiosImportResult>(st.screen.value)
        st.onButton(NxButton.B)
        assertEquals(SettingsSection.LIBRARY, assertIs<Screen.Settings>(st.screen.value).section)
    }

    @Test fun import_bios_message_is_a_notice() = runTest {
        val st = state(MemorySettings(ContentRef("Home")), biosIntake = FakeBiosIntake())
        st.load()
        st.openSettings(SettingsSection.IMPORT_BIOS)
        st.onButton(NxButton.A)
        assertEquals("No BIOS found", st.notice.value)
        assertEquals(SettingsSection.IMPORT_BIOS, assertIs<Screen.Settings>(st.screen.value).section)
    }

    @Test fun import_bios_done_rereads_bios_badges() = runTest {
        var missing = true
        val facts = object : TopFactsPlatform {
            override suspend fun biosMissing(tag: String) = BiosMissing.REQUIRED.takeIf { tag == "GB" && missing }
        }
        val st = state(MemorySettings(ContentRef("Home")), src = bigSource(), topFacts = facts, biosIntake = FakeBiosIntake(biosDone())).also { it.load(); it.onDualMenu(true); advanceUntilIdle() }
        st.openConsolesTab(); advanceUntilIdle()
        st.selectConsole("GB"); advanceUntilIdle()
        assertEquals(BiosMissing.REQUIRED, st.topStats.value?.bios)
        missing = false
        st.openSettings(SettingsSection.IMPORT_BIOS); st.onButton(NxButton.A); advanceUntilIdle()
        repeat(6) { if (st.screen.value !is Screen.Systems) { st.onButton(NxButton.B); advanceUntilIdle() } }
        st.openConsolesTab(); advanceUntilIdle()
        st.selectConsole("GBA"); advanceUntilIdle()
        st.selectConsole("GB"); advanceUntilIdle()
        assertNull(st.topStats.value?.bios)
    }

    @Test fun import_page_has_three_sources() = runTest {
        val transfer = RecordingTransfer()
        val st = state(MemorySettings(ContentRef("Home")), saveTransfer = transfer)
        st.load()
        st.openSettings(SettingsSection.IMPORT_SAVES)
        fun page() = assertIs<Screen.Settings>(st.screen.value)
        assertEquals(listOf("From a folder", "From a zip file", "From RetroArch"), page().rows.map { it.label })
        assertEquals(listOf(SettingsKind.IMPORT_FOLDER, SettingsKind.IMPORT_ZIP, SettingsKind.IMPORT_RETROARCH), page().rows.map { it.kind })
        for ((i, source) in listOf("FOLDER", "ZIP", "RETROARCH").withIndex()) {
            st.openSettings(SettingsSection.IMPORT_SAVES)
            st.select(i); st.onButton(NxButton.A)
            assertEquals("import $source", transfer.calls.last())
            assertEquals(SettingsSection.IMPORT_RESULT, page().section)
        }
    }

    @Test fun import_done_opens_results() = runTest {
        val summary = ImportSummary(saves = 1, skipped = listOf(SkippedFile("Zelda.srm", SkipReason.NO_GAME)))
        val st = state(MemorySettings(ContentRef("Home")), saveTransfer = RecordingTransfer(ImportResult.Done(summary)))
        st.load()
        st.openSettings(SettingsSection.IMPORT_SAVES)
        st.onButton(NxButton.A)
        val page = assertIs<Screen.Settings>(st.screen.value)
        assertEquals(SettingsSection.IMPORT_RESULT, page.section)
        assertEquals(
            listOf(
                Triple(SettingsKind.INFO, "Imported 1 save and 0 states", null),
                Triple(SettingsKind.INFO, "1 skipped", null),
                Triple(SettingsKind.INFO, "Zelda.srm", "no matching game"),
                Triple(SettingsKind.IMPORT_DONE, "Done", null),
            ),
            page.rows.map { Triple(it.kind, it.label, it.secondary) },
        )
        assertEquals(0, st.selection.value.index)
        assertNull(st.notice.value)
    }

    @Test fun import_results_with_states_carry_the_states_note() = runTest {
        val summary = ImportSummary(states = 1, stateEmulators = setOf("mGBA"))
        val st = state(MemorySettings(ContentRef("Home")), saveTransfer = RecordingTransfer(ImportResult.Done(summary)))
        st.load()
        st.openSettings(SettingsSection.IMPORT_SAVES)
        st.onButton(NxButton.A)
        assertEquals(summary.statesNote(), assertIs<Screen.Settings>(st.screen.value).details)
        val onboarding = atImportStep(RecordingTransfer(ImportResult.Done(summary)))
        onboarding.select(0); onboarding.onButton(NxButton.A)
        assertEquals(listOf("Bring your saves") + summary.lines() + summary.statesNote(), assertIs<Screen.Onboarding>(onboarding.screen.value).details)
    }

    @Test fun import_results_ambiguous_reason_names_the_consoles() = runTest {
        val skipped = SkippedFile("Pokemon.srm", SkipReason.AMBIGUOUS, "Game Boy and Game Boy Advance")
        val st = state(MemorySettings(ContentRef("Home")), saveTransfer = RecordingTransfer(ImportResult.Done(ImportSummary(skipped = listOf(skipped)))))
        st.load()
        st.openSettings(SettingsSection.IMPORT_SAVES)
        st.onButton(NxButton.A)
        val row = assertIs<Screen.Settings>(st.screen.value).rows.first { it.label == "Pokemon.srm" }
        assertEquals("matches Game Boy and Game Boy Advance", row.secondary)
        assertEquals("Pokemon.srm: matches Game Boy and Game Boy Advance", skipped.text())
    }

    @Test fun import_results_done_and_back_go_to_saves() = runTest {
        val st = state(MemorySettings(ContentRef("Home")), saveTransfer = RecordingTransfer())
        st.load()
        fun page() = assertIs<Screen.Settings>(st.screen.value)
        st.openSettings(SettingsSection.IMPORT_SAVES)
        st.onButton(NxButton.A)
        assertEquals(SettingsSection.IMPORT_RESULT, page().section)
        st.select(page().rows.indexOfFirst { it.kind == SettingsKind.IMPORT_DONE }); st.onButton(NxButton.A)   // Done
        assertEquals(SettingsSection.SAVES, page().section)
        assertEquals(SettingsKind.IMPORT_SAVES, page().rows[st.selection.value.index].kind)
        st.openSettings(SettingsSection.IMPORT_SAVES)
        st.onButton(NxButton.A)
        assertEquals(SettingsSection.IMPORT_RESULT, page().section)
        assertEquals(0, st.selection.value.index)                                           // a fresh page starts at the top
        st.onButton(NxButton.B)                                                              // B: Saves too, not Import saves
        assertEquals(SettingsSection.SAVES, page().section)
        assertEquals(SettingsKind.IMPORT_SAVES, page().rows[st.selection.value.index].kind)
    }

    @Test fun an_import_message_shows_as_the_notice() = runTest {
        val st = state(MemorySettings(ContentRef("Home")), saveTransfer = RecordingTransfer(ImportResult.Message("Failed: boom")))
        st.load()
        st.openSettings(SettingsSection.IMPORT_SAVES)
        st.onButton(NxButton.A)
        assertEquals("Failed: boom", st.notice.value)
    }

    @Test fun retroarch_not_found_message() = runTest {
        val transfer = RecordingTransfer(ImportResult.Message(RetroArchFolders.NOT_FOUND))
        val st = state(MemorySettings(ContentRef("Home")), saveTransfer = transfer)
        st.load()
        st.openSettings(SettingsSection.IMPORT_SAVES)
        st.select(2); st.onButton(NxButton.A)                                                // From RetroArch
        assertEquals(listOf("import RETROARCH"), transfer.calls)
        assertEquals(RetroArchFolders.NOT_FOUND, st.notice.value)
        assertEquals(SettingsSection.IMPORT_SAVES, assertIs<Screen.Settings>(st.screen.value).section)
    }

    // A Settings import that ends with Import saves still shown opens the results; ended anywhere else, it is a notice.
    @Test fun a_settings_import_ending_on_import_saves_opens_the_results() = runTest {
        val transfer = SlowTransfer()
        val st = state(MemorySettings(ContentRef("Home")), saveTransfer = transfer)
        st.load()
        st.openSettings(SettingsSection.IMPORT_SAVES)
        st.onButton(NxButton.A)
        transfer.finish(ImportResult.Done(ImportSummary(saves = 1)))
        assertEquals(SettingsSection.IMPORT_RESULT, assertIs<Screen.Settings>(st.screen.value).section)
        assertNull(st.notice.value)
    }

    @Test fun a_settings_import_ending_elsewhere_shows_its_summary_as_a_notice() = runTest {
        val transfer = SlowTransfer()
        val st = state(MemorySettings(ContentRef("Home")), saveTransfer = transfer)
        st.load()
        st.openSettings(SettingsSection.IMPORT_SAVES)
        st.onButton(NxButton.A)
        st.openSettings(SettingsSection.APPEARANCE)                                          // left while it runs
        transfer.finish(ImportResult.Done(ImportSummary(saves = 1, skipped = listOf(SkippedFile("Zelda.srm", SkipReason.NO_GAME)))))
        assertEquals(SettingsSection.APPEARANCE, assertIs<Screen.Settings>(st.screen.value).section)
        assertEquals("Imported 1 save and 0 states; 1 skipped", st.notice.value)
    }

    /** Onboarding resumed at Bring your saves (no handheld answer: Artwork is next). */
    private fun TestScope.atImportStep(transfer: SaveTransfer?): AppState {
        val settings = MemorySettings(ContentRef("Home")).apply { onboardingDone = false; onboardingStep = OnboardingStep.IMPORT_SAVES.name }
        return state(settings, saveTransfer = transfer).also { it.load() }
    }

    @Test fun onboarding_import_page_offers_the_three_sources_and_skip() = runTest {
        val st = atImportStep(RecordingTransfer())
        val page = assertIs<Screen.Onboarding>(st.screen.value)
        assertEquals(OnboardingStep.IMPORT_SAVES, page.step)
        assertEquals(listOf("Bring your saves", "Copy battery saves and save states from another app. Nothing is moved or deleted."), page.details)
        assertEquals(listOf("From a folder", "From a zip file", "From RetroArch", "Skip"), page.rows.map { it.label })
    }

    @Test fun onboarding_import_shows_results_then_continue() = runTest {
        val summary = ImportSummary(saves = 1, skipped = listOf(SkippedFile("Zelda.srm", SkipReason.NO_GAME)))
        val transfer = RecordingTransfer(ImportResult.Done(summary))
        val st = atImportStep(transfer)
        st.select(0); st.onButton(NxButton.A)                                                // From a folder
        assertEquals(listOf("import FOLDER"), transfer.calls)
        val page = assertIs<Screen.Onboarding>(st.screen.value)
        assertEquals(OnboardingStep.IMPORT_SAVES, page.step)                                 // never the Settings results page
        assertEquals(listOf("Bring your saves", "Imported 1 save and 0 states", "1 skipped"), page.details)
        assertEquals(listOf("Zelda.srm: no matching game", "Continue"), page.rows.map { it.label })
        st.select(0); st.onButton(NxButton.A)                                                // a skipped file: inert
        assertEquals(OnboardingStep.IMPORT_SAVES, assertIs<Screen.Onboarding>(st.screen.value).step)
        st.select(1); st.onButton(NxButton.A)                                                // Continue
        assertEquals(OnboardingStep.ARTWORK, assertIs<Screen.Onboarding>(st.screen.value).step)
        st.onButton(NxButton.B)                                                              // back: the step shows fresh
        assertEquals(listOf("From a folder", "From a zip file", "From RetroArch", "Skip"), assertIs<Screen.Onboarding>(st.screen.value).rows.map { it.label })
    }

    @Test fun onboarding_import_skip() = runTest {
        val transfer = RecordingTransfer()
        val st = atImportStep(transfer)
        st.select(3); st.onButton(NxButton.A)                                                // Skip
        assertEquals(emptyList(), transfer.calls)
        assertEquals(OnboardingStep.ARTWORK, assertIs<Screen.Onboarding>(st.screen.value).step)
    }

    @Test fun onboarding_import_progress_shows_on_the_step_and_rows_wait() = runTest {
        val transfer = SlowTransfer()
        val st = atImportStep(transfer)
        st.select(1); st.onButton(NxButton.A)                                                // From a zip file
        var page = assertIs<Screen.Onboarding>(st.screen.value)
        assertEquals("Working…", page.details.last())
        assertNull(st.notice.value)                                                          // no sticky Settings notice
        st.select(3); st.onButton(NxButton.A)                                                // Skip: inert while it runs
        assertEquals(OnboardingStep.IMPORT_SAVES, assertIs<Screen.Onboarding>(st.screen.value).step)
        transfer.finish(ImportResult.Done(ImportSummary(saves = 2)))
        page = assertIs<Screen.Onboarding>(st.screen.value)
        assertEquals(listOf("Bring your saves", "Imported 2 saves and 0 states"), page.details)
        assertEquals(listOf("Continue"), page.rows.map { it.label })
    }

    @Test fun onboarding_import_message_keeps_the_sources() = runTest {
        val st = atImportStep(RecordingTransfer(ImportResult.Message(RetroArchFolders.NOT_FOUND)))
        st.select(2); st.onButton(NxButton.A)                                                // From RetroArch
        val page = assertIs<Screen.Onboarding>(st.screen.value)
        assertEquals(listOf("Bring your saves", RetroArchFolders.NOT_FOUND), page.details)
        assertEquals(listOf("From a folder", "From a zip file", "From RetroArch", "Skip"), page.rows.map { it.label })
        st.select(3); st.onButton(NxButton.A)
        assertEquals(OnboardingStep.ARTWORK, assertIs<Screen.Onboarding>(st.screen.value).step)
    }

    @Test fun onboarding_import_without_a_transfer_only_skips() = runTest {
        val st = atImportStep(null)
        st.select(0); st.onButton(NxButton.A)
        assertEquals(OnboardingStep.IMPORT_SAVES, assertIs<Screen.Onboarding>(st.screen.value).step)
        st.select(3); st.onButton(NxButton.A)
        assertEquals(OnboardingStep.ARTWORK, assertIs<Screen.Onboarding>(st.screen.value).step)
    }
}
