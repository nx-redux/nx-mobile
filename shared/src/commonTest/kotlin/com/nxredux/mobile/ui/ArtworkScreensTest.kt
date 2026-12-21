package com.nxredux.mobile.ui

import androidx.compose.ui.graphics.ImageBitmap
import com.nxredux.mobile.library.FakeRomsSource
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.launcher.AppLauncher
import com.nxredux.mobile.launcher.InstalledApp
import com.nxredux.mobile.scraper.ArtSlot
import com.nxredux.mobile.settings.BackdropArt
import com.nxredux.mobile.settings.CarouselArt
import com.nxredux.mobile.settings.GridArt
import com.nxredux.mobile.settings.FakeAppSettings
import com.nxredux.mobile.settings.GameListArt
import com.nxredux.mobile.scraper.ArtworkController
import com.nxredux.mobile.scraper.SgdbFixtures
import com.nxredux.mobile.scraper.FakeArtStore
import com.nxredux.mobile.scraper.FakeFitter
import com.nxredux.mobile.scraper.FakeHasher
import com.nxredux.mobile.scraper.FakeHttp
import com.nxredux.mobile.scraper.FakePixels
import com.nxredux.mobile.scraper.FakeRunner
import com.nxredux.mobile.scraper.HttpResult
import com.nxredux.mobile.scraper.ItemStatus
import com.nxredux.mobile.scraper.JobPhase
import com.nxredux.mobile.scraper.ResetResult
import com.nxredux.mobile.scraper.OptimizePlan
import com.nxredux.mobile.scraper.OptimizeResult
import com.nxredux.mobile.scraper.WebpFitter
import com.nxredux.mobile.scraper.ScrapeItem
import com.nxredux.mobile.scraper.ScrapeState
import com.nxredux.mobile.scraper.Scrape
import com.nxredux.mobile.scraper.ssEngine
import com.nxredux.mobile.scraper.ScraperCredentials
import com.nxredux.mobile.settings.ExtraFolder
import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.storage.MemoryPrivateFiles
import com.nxredux.mobile.storage.PrivateFiles
import com.nxredux.mobile.ui.nx.Hint
import com.nxredux.mobile.ui.nx.HintTouch
import com.nxredux.mobile.ui.nx.NxButton
import com.nxredux.mobile.ui.nx.NxSettingEvent
import com.nxredux.mobile.ui.nx.NxSettingRow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ArtworkScreensTest {
    private class Settings : FakeAppSettings(ContentRef("Home")) {
        override var onboardingDone: Boolean? = true
        override var onboardingStep: String? = null
        override var artBox2d = false
        override var artWheel = false
        override var artMix = false
        override var artSquare = true
        override var artLandscape = true
        override var artPortrait = true
        override var artHero = true
        override var artWheelMigrated = false
        override var fetchGameInfo = true
    }

    /** As on Android: the login lives in the settings. */
    private class Credentials(private val s: Settings, dev: String) : ScraperCredentials {
        override val devId = dev
        override val devPassword = dev
        override var user: String?
            get() = s.ssUsername.ifEmpty { null }
            set(v) { s.ssUsername = v ?: "" }
        override var password: String?
            get() = s.ssPassword
            set(v) { s.ssPassword = v }
        override var sgdbKey: String?
            get() = s.sgdbApiKey
            set(v) { s.sgdbApiKey = v }
    }

    /** The installed [apps] (no icons, nothing starts). */
    private class Launcher(private val apps: List<InstalledApp>) : AppLauncher {
        override suspend fun installedApps() = apps
        override fun label(id: String) = apps.firstOrNull { it.id == id }?.label
        override suspend fun icon(id: String): ImageBitmap? = null
        override fun launch(id: String) = false
        override fun isHome() = false
        override fun setHome(on: Boolean) {}
    }

    private class Rig(val state: AppState, val http: FakeHttp, val settings: Settings, val notices: MutableList<String>, val opened: MutableList<String> = ArrayList(), val source: FakeRomsSource? = null)

    /**
     * GB (Tetris, Zelda with a mix), GBA (Mario), MD (Sonic); [available] false = a build without dev credentials;
     * [unassigned] adds an extra folder whose loose 7z lands in Unassigned.
     */
    private fun TestScope.rig(
        available: Boolean = true, artwork: Boolean = true, files: PrivateFiles = MemoryPrivateFiles(), unassigned: Boolean = false,
        apps: List<InstalledApp>? = null, artStore: FakeArtStore? = null, consoleApps: List<String> = emptyList(),
        arcade: com.nxredux.mobile.library.ArcadeSets? = null, onHost: (com.nxredux.mobile.scraper.ArtworkHost) -> Unit = {},
        sgdb: Boolean = false, libretro: Boolean = false,
        onboardingAt: OnboardingStep? = null,   // onboarding to do, resumed at this step
        optionCache: com.nxredux.mobile.scraper.ArtOptionCache = com.nxredux.mobile.scraper.ArtOptionCache.NONE,
        store: com.nxredux.mobile.storage.MemoryLibraryIndexStore = com.nxredux.mobile.storage.MemoryLibraryIndexStore(),
        mixEngine: Boolean = false,   // the engine reads Settings' Mix and has a codec, as the app's
        info: Boolean = false,   // the engine keeps game info (in [files])
        stored: Settings.() -> Unit = {},   // settings as an earlier version left them, before the first load
        media: Map<String, ByteArray> = emptyMap(),   // more art files in GB's .media, by "<slot>/<file>"
        fitter: com.nxredux.mobile.scraper.ImageFitter = FakeFitter(),
        zeldaShot: Boolean = true,   // Zelda's hand-placed screenshot
        unmounted: Boolean = false,   // the extra folder's volume is out
        ownKeyboard: Boolean = false,   // the NX keyboard types prompts, as on a handheld
    ): Rig {
        val fake = FakeRomsSource(
            dirs = mapOf(
                "Home" to listOf("Roms"),
                "Home/Roms" to listOf("Game Boy (GB)", "Game Boy Advance (GBA)", "Sega Genesis (MD)") + listOfNotNull(arcade?.let { "Arcade (FBN)" }),
                "Home/Roms/Arcade (FBN)" to listOf("sf2.zip"),
                "sd/Loose" to listOf("Mystery.7z"),
                "Home/Roms/Game Boy (GB)" to listOf("Tetris.gb", "Zelda.gb", ".media"),
                "Home/Roms/Game Boy (GB)/.media" to listOf("Tetris.png", "box2d", "screenshot") + media.keys.map { it.substringBefore('/') }.distinct(),   // Tetris's NX Redux mix is not art
                "Home/Roms/Game Boy (GB)/.media/box2d" to listOf("Zelda.jpg"),
                "Home/Roms/Game Boy (GB)/.media/screenshot" to listOfNotNull("Zelda.jpg".takeIf { zeldaShot }),     // a box and a screenshot: Zelda has art
                "Home/Roms/Game Boy Advance (GBA)" to listOf("Mario.gba"),
                "Home/Roms/Sega Genesis (MD)" to listOf("Sonic.md"),
            ) + media.keys.groupBy({ "Home/Roms/Game Boy (GB)/.media/" + it.substringBefore('/') }, { it.substringAfter('/') }),
            bytes = media.mapKeys { "Home/Roms/Game Boy (GB)/.media/${it.key}" },
        )
        val source: com.nxredux.mobile.library.RomsSource = if (!unmounted) fake else object : com.nxredux.mobile.library.RomsSource by fake {
            override suspend fun listChildren(dir: ContentRef) = if (dir.value == "sd/Loose") throw IllegalArgumentException("gone") else fake.listChildren(dir)
            override suspend fun isOffline(tree: ContentRef) = tree.value == "sd/Loose"
        }
        val settings = Settings().apply {
            if (unassigned) extraFolders = listOf(ExtraFolder("x1", ContentRef("sd/Loose")))
            androidConsoleApps = consoleApps; androidGamesAsked = true
            if (onboardingAt != null) { onboardingDone = false; onboardingStep = onboardingAt.name }
            stored()
        }
        val http = FakeHttp().apply { clock = { testScheduler.currentTime } }
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        val factory: ((com.nxredux.mobile.scraper.ArtworkHost) -> ArtworkController)? = if (!artwork) null else { host ->
            onHost(host)
            ArtworkController(
                host,
                { auth, onArt, onWritten, onAndroidArt, logged, onOptions, picked ->
                    val now = { testScheduler.currentTime }
                    val more = listOfNotNull(
                        if (libretro) com.nxredux.mobile.scraper.LibretroThumbnails(http, now) { delay(it) } else null,
                        if (sgdb) com.nxredux.mobile.scraper.SteamGridDbSource(http, { settings.sgdbApiKey }, now) { delay(it) } else null,
                    )
                    ssEngine(
                        http, fitter, FakeHasher(), source, ContentRef("Home"), auth, { testScheduler.currentTime }, { delay(it) }, onArt, onWritten, artStore, onAndroidArt, more, logged, onOptions, picked,
                        extras = { com.nxredux.mobile.scraper.ArtExtras(box2d = settings.artBox2d, mix = mixEngine && settings.artMix) }, pixels = if (mixEngine) FakePixels() else null,
                        infoFiles = if (info) files else null,
                    )
                },
                Credentials(settings, if (available) "DEV" else ""), FakeRunner(), scope, optionCache = optionCache,
            )
        }
        val opened = ArrayList<String>()
        val state = AppState(
            AppDeps(
                settings, source, NoopRunner, NoopFolderPicker, artwork = factory, privateFiles = files, indexStore = store,
                launcher = apps?.let(::Launcher), androidArtStore = artStore, compute = UnconfinedTestDispatcher(testScheduler),
                arcadeSets = { arcade ?: com.nxredux.mobile.library.ArcadeSets.EMPTY }, openUrl = { opened += it },
                ownKeyboard = ownKeyboard,
            ),
            scope,
        )
        val notices = ArrayList<String>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { state.notice.collect { it?.let(notices::add) } }
        state.load()
        advanceUntilIdle()
        return Rig(state, http, settings, notices, opened, fake)
    }

    private fun AppState.openArtwork() {
        openTools()
        val rows = assertIs<Screen.Systems>(screen.value).also { assertEquals(MenuCategory.TOOLS, it.category) }.rows.map { (it as MainRow.Tool).row }
        select(rows.indexOfFirst { it.kind == ToolKind.ARTWORK }); openSelected()
    }

    /** Apps → Artwork → Settings. */
    private fun AppState.openArtSettings() {
        openArtwork()
        pick(ArtworkAction.SETTINGS)
    }

    /** The Artwork Settings page's Reset artwork row, pressed. */
    private fun AppState.openReset() = pickRow("Reset artwork", assertIs<Screen.ArtworkSettings>(screen.value).rows.map { it.label })

    private fun AppState.resetScreen() = assertIs<Screen.ArtworkReset>(screen.value)

    /** Reset artwork's row labelled [label], pressed. */
    private fun AppState.resetRow(label: String) = pickRow(label, resetRows(resetScreen()).map { it.label })

    /** Reset artwork's [label] row (All art by default) pressed once its sizes are in: its confirm open. */
    private fun TestScope.confirmReset(state: AppState, label: String = "All art") {
        advanceUntilIdle()
        state.resetRow(label)
        assertTrue(state.resetScreen().confirm)
    }

    private fun AppState.pick(action: ArtworkAction) {
        val rows = assertIs<Screen.Artwork>(screen.value).rows
        val at = rows.indexOfFirst { it.action == action }; assertTrue(at >= 0, "no $action in $rows")
        select(at); onButton(NxButton.A)
    }

    private fun AppState.pickRow(label: String, labels: List<String>) {
        val at = labels.indexOf(label); assertTrue(at >= 0, "no $label in $labels")
        select(at); onButton(NxButton.A)
    }

    // Onboarding's artwork step: Fetch now starts the job in the background and goes on to the layout.
    @Test fun onboarding_fetch_now_starts_the_artwork_job_and_moves_on() = runTest {
        val r = rig(onboardingAt = OnboardingStep.ARTWORK)
        val s = assertIs<Screen.Onboarding>(r.state.screen.value)
        // The source's account above the two buttons; the page opens on Fetch now.
        // The sign-up link names its source and site; Fetch now and Skip are the page's two buttons, Fetch now the main one.
        assertEquals(listOf("ScreenScraper" to "Sign in", "Create a ScreenScraper account" to "screenscraper.fr", "Fetch now" to null, "Skip" to null), s.rows.map { it.label to it.secondary })
        assertEquals(2, setupButtons(assertNotNull(s.touchRows), button = true))
        assertEquals(2, r.state.selection.value.index)
        assertTrue(s.details.any { "4 games" in it }, "${s.details}")
        assertTrue(s.details.any { "Signing in is optional" in it }, "${s.details}")   // anonymous fetches still run
        r.state.onButton(NxButton.A)
        assertEquals(OnboardingStep.RA_SIGN_IN, assertIs<Screen.Onboarding>(r.state.screen.value).step)
        advanceUntilIdle()
        assertTrue(r.http.calls.isNotEmpty())                           // the fetch ran
    }

    @Test fun onboarding_artwork_without_a_source_only_continues() = runTest {
        val r = rig(available = false, onboardingAt = OnboardingStep.ARTWORK)
        val s = assertIs<Screen.Onboarding>(r.state.screen.value)
        assertEquals(listOf("Skip"), s.rows.map { it.label })   // nothing to fetch from, no account to set here: Skip alone
        r.state.onButton(NxButton.A)
        assertEquals(OnboardingStep.RA_SIGN_IN, assertIs<Screen.Onboarding>(r.state.screen.value).step)
        assertTrue(r.http.calls.isEmpty())
    }

    // The ScreenScraper row opens its sign-in over the step (the name typed in, the password kept out of the row); B closes it.
    @Test fun onboarding_artwork_screenscraper_row_opens_its_sign_in() = runTest {
        val r = rig(onboardingAt = OnboardingStep.ARTWORK)
        r.state.select(0); r.state.onButton(NxButton.A)
        assertTrue(assertIs<Screen.Onboarding>(r.state.screen.value).artSignIn)
        r.state.onboardingDraftUser("player")
        assertEquals("player", assertIs<Screen.Onboarding>(r.state.screen.value).draftUser)
        r.state.onButton(NxButton.B)
        val s = assertIs<Screen.Onboarding>(r.state.screen.value)
        assertEquals(false, s.artSignIn)
        assertEquals(OnboardingStep.ARTWORK, s.step)
    }

    @Test fun tools_shows_artwork_only_with_a_controller_and_opens_with_the_counts() = runTest {
        val without = rig(artwork = false)
        without.state.openTools()
        assertTrue(assertIs<Screen.Systems>(without.state.screen.value).also { assertEquals(MenuCategory.TOOLS, it.category) }.rows.map { (it as MainRow.Tool).row }.none { it.kind == ToolKind.ARTWORK })

        val r = rig()
        r.state.openArtwork()
        val page = assertIs<Screen.Artwork>(r.state.screen.value)
        assertEquals(emptyList(), page.details)
        assertEquals(
            listOf(ArtworkAction.FETCH_MISSING, ArtworkAction.FETCH_BY_CONSOLE, ArtworkAction.SETTINGS),
            page.rows.map { it.action },
        )
        r.state.onButton(NxButton.B)
        assertIs<Screen.Systems>(r.state.screen.value).also { assertEquals(MenuCategory.TOOLS, it.category) }
    }

    // The page's words (the Settings-style block): the job's phases change them, Resume comes with a pause and goes.
    @Test fun the_page_words_follow_the_job_and_resume_comes_and_goes() = runTest {
        val r = rig()
        r.http.latency = 5_000
        fun words() = assertIs<Screen.Artwork>(r.state.screen.value).rows.map { it.label }
        r.state.openArtwork()
        assertEquals(listOf("Fetch missing details", "Fetch by console", "Settings"), words())
        r.state.onButton(NxButton.B)
        r.settings.artReplaceExisting = true
        r.state.openArtwork()
        assertEquals("Fetch all details", words().first())
        r.settings.artReplaceExisting = false
        r.state.onButton(NxButton.B); r.state.openArtwork()

        r.state.pick(ArtworkAction.FETCH_MISSING)
        r.state.onButton(NxButton.B)
        assertEquals(listOf("Fetch missing details", "Fetch by console", "Progress", "Settings"), words())

        r.state.pick(ArtworkAction.PROGRESS)
        r.state.onButton(NxButton.Y); runCurrent()
        val job = assertIs<Screen.ArtworkProgress>(r.state.screen.value).job
        assertEquals(JobPhase.PAUSED, job.phase)
        r.state.onButton(NxButton.B)
        // Paused: no row of its own; Progress resumes it (Y).
        assertEquals(listOf("Fetch missing details", "Fetch by console", "Progress", "Settings"), words())

        r.state.pick(ArtworkAction.PROGRESS)
        r.state.onButton(NxButton.Y); runCurrent()
        assertEquals(JobPhase.RUNNING, assertIs<Screen.ArtworkProgress>(r.state.screen.value).job.phase)
        r.state.onButton(NxButton.B)
        advanceUntilIdle()
        r.state.pick(ArtworkAction.PROGRESS)
        assertEquals(JobPhase.DONE, assertIs<Screen.ArtworkProgress>(r.state.screen.value).job.phase)
        r.state.onButton(NxButton.A); runCurrent()   // Done clears it
        assertEquals(listOf("Fetch missing details", "Fetch by console", "Settings"), words())
    }

    // The status lines at the top of the page are its details: no job line (Progress shows it), no counts, no source credit.
    @Test fun the_page_status_lines_are_the_details() = runTest {
        val r = rig()
        r.http.latency = 5_000
        fun lines() = assertIs<Screen.Artwork>(r.state.screen.value).details
        r.state.openArtwork()
        assertEquals(emptyList(), lines())

        r.state.pick(ArtworkAction.FETCH_MISSING)
        assertEquals(JobPhase.RUNNING, assertIs<Screen.ArtworkProgress>(r.state.screen.value).job.phase)
        r.state.onButton(NxButton.B)
        assertEquals(emptyList(), lines())
        assertTrue(assertIs<Screen.Artwork>(r.state.screen.value).rows.any { it.action == ArtworkAction.PROGRESS })

        r.state.pick(ArtworkAction.PROGRESS)
        r.state.onButton(NxButton.Y); runCurrent()
        assertEquals(JobPhase.PAUSED, assertIs<Screen.ArtworkProgress>(r.state.screen.value).job.phase)
        r.state.onButton(NxButton.B)
        assertEquals(emptyList(), lines())

        val off = rig(available = false)
        off.state.openArtwork()
        val page = assertIs<Screen.Artwork>(off.state.screen.value)
        assertEquals(listOf("Artwork fetching isn't available in this build."), page.details)
        assertEquals(listOf("Settings"), page.rows.map { it.label })
    }

    // A tap on a word selects and opens it at once (Settings' rule); B comes back to it, then to Tools.
    @Test fun a_tap_on_a_word_opens_it_and_b_goes_back_to_tools() = runTest {
        val r = rig()
        r.state.openArtwork()
        val at = assertIs<Screen.Artwork>(r.state.screen.value).rows.indexOfFirst { it.action == ArtworkAction.FETCH_BY_CONSOLE }
        r.state.select(at); r.state.openSelected()
        assertIs<Screen.ArtworkConsoles>(r.state.screen.value)
        r.state.onButton(NxButton.B)
        val page = assertIs<Screen.Artwork>(r.state.screen.value)
        assertEquals(ArtworkAction.FETCH_BY_CONSOLE, page.rows[r.state.selection.value.index].action)
        r.state.onButton(NxButton.B)
        assertEquals(MenuCategory.TOOLS, assertIs<Screen.Systems>(r.state.screen.value).category)
    }

    @Test fun the_counts_leave_out_unassigned_games() = runTest {
        val r = rig(unassigned = true)
        r.state.openArtwork()
        assertEquals(3, r.missing())   // the Unassigned game is in no console's count
    }

    private val moved = "extra_art_moved.txt"
    private suspend fun PrivateFiles.marker() = read(moved).orEmpty()

    /** Settings → Library → Rescan, pressed. */
    private fun TestScope.userRescan(state: AppState) {
        state.openSettings(SettingsSection.LIBRARY)
        val rows = assertIs<Screen.Settings>(state.screen.value).rows
        state.select(rows.indexOfFirst { it.kind == SettingsKind.RESCAN })
        state.onButton(NxButton.A)
        advanceUntilIdle()
    }

    @Test fun the_startup_scan_moves_no_art() = runTest {
        val files = MemoryPrivateFiles()
        rig(unassigned = true, files = files)
        assertEquals("", files.marker())
    }

    @Test fun a_rescan_the_user_starts_moves_a_listed_extras_art_home() = runTest {
        val files = MemoryPrivateFiles()
        val r = rig(unassigned = true, files = files)
        userRescan(r.state)
        assertEquals("Home|x1\n", files.marker())
    }

    @Test fun a_rescan_the_user_starts_leaves_an_offline_extras_art_where_it_is() = runTest {
        val files = MemoryPrivateFiles()
        val r = rig(unassigned = true, files = files, unmounted = true)
        userRescan(r.state)
        assertEquals("", files.marker())
    }

    @Test fun starting_on_the_stored_library_moves_nothing_until_a_fetch_starts() = runTest {
        val store = com.nxredux.mobile.storage.MemoryLibraryIndexStore()
        rig(unassigned = true, store = store)   // the first start scans and stores the index
        val files = MemoryPrivateFiles()
        val r = rig(unassigned = true, store = store, files = files)
        assertEquals("", files.marker())
        r.state.openArtwork()
        assertEquals("", files.marker())
        r.state.pick(ArtworkAction.FETCH_MISSING)
        advanceUntilIdle()
        assertEquals("Home|x1\n", files.marker())
    }

    @Test fun a_done_extra_costs_no_listing() = runTest {
        var host: com.nxredux.mobile.scraper.ArtworkHost? = null
        val r = rig(unassigned = true, onHost = { host = it })
        userRescan(r.state)
        val before = r.source!!.listings
        host!!.moveExtraArt()
        assertEquals(before, r.source.listings)
    }

    /** Fetch by console's missing counts summed (the page shows no counts), back on the page after. */
    private fun Rig.missing(): Int {
        state.pick(ArtworkAction.FETCH_BY_CONSOLE)
        val n = assertIs<Screen.ArtworkConsoles>(state.screen.value).rows.sumOf { it.missing }
        state.onButton(NxButton.B)
        assertIs<Screen.Artwork>(state.screen.value)
        return n
    }

    /** A page host with one Game Boy game. */
    private class OneGameHost : ArtworkScreenHost {
        var games = listOf(
            com.nxredux.mobile.scraper.LibraryGameRef("/gb/Tetris.gb", "GB", "Tetris", "Tetris.gb", ContentRef("t"), "", "", folderGame = false, have = com.nxredux.mobile.scraper.ArtHave()),
        )
        override fun showNotice(text: String) {}
        override fun showTools() {}
        override fun games(): List<com.nxredux.mobile.scraper.LibraryGameRef> = games
        override fun gamesInputs(): List<Any?> = listOf(Unit)
        override fun consoles(): List<Pair<String, Set<String>>> = emptyList()
    }

    @Test fun reset_texts_name_the_kind_and_its_size() {
        assertEquals("Delete fetched screenshots?", resetConfirmTitle(ArtSlot.SCREENSHOT))
        assertEquals("Delete fetched square art?", resetConfirmTitle(ArtSlot.SQUARE))
        assertEquals("Delete fetched landscape art?", resetConfirmTitle(ArtSlot.LANDSCAPE))
        assertEquals("Delete fetched portrait art?", resetConfirmTitle(ArtSlot.PORTRAIT))
        assertEquals("Delete all fetched art?", resetConfirmTitle(null))
        assertEquals("212 MB for every console. Art you added yourself is kept.", resetConfirmText("212 MB", ArtSlot.SCREENSHOT, stillOn = false))
        assertEquals(
            "41 MB for every console. Art you added yourself is kept. Wheel is still on in Art to fetch, so the next fetch brings them back.",
            resetConfirmText("41 MB", ArtSlot.WHEEL, stillOn = true),
        )
        assertEquals("554 MB for every console. Art you added yourself is kept.", resetConfirmText("554 MB", null, stillOn = false))
        assertEquals(listOf("Delete", "Cancel"), RESET_CHOICES)
        assertEquals("Deleted 1 file", resetText(ResetResult(1)))
        assertEquals("Deleted 4 files", resetText(ResetResult(4)))
        assertEquals("Pause or finish the fetch first.", resetText(ResetResult(0, refused = true)))
    }

    /** A rig whose Tetris has a fetched screenshot and 2D box (2D box art on), on Reset artwork with its sizes loading. */
    private fun TestScope.resetRig(): Rig {
        val r = rig()
        r.settings.artBox2d = true
        r.http.on("romnom=Tetris.gb", Scrape.found("ss" to "https://m/t-ss.png", "box-2D" to "https://m/t-box.png"))
        r.http.on("https://m/", Scrape.OK_PNG)
        r.state.openArtwork()
        r.state.pick(ArtworkAction.FETCH_MISSING)
        advanceUntilIdle()
        r.state.onButton(NxButton.B)
        r.state.pick(ArtworkAction.SETTINGS)
        r.state.openReset()
        return r
    }

    private fun AppState.resetSizes() = resetScreen().let { s -> resetRows(s).associate { it.label to resetSizeText(s, it) } }

    @Test fun reset_lists_steamgriddbs_kinds_after_square_while_its_key_is_set() = runTest {
        val r = rig(sgdb = true)
        r.settings.sgdbApiKey = "K"
        r.state.openArtwork()
        r.state.pick(ArtworkAction.SETTINGS)
        r.state.openReset()
        assertEquals(
            listOf("Screenshots", "3D boxes", "2D boxes", "Wheels", "Mixes", "Square art", "Landscape art", "Portrait art", "Hero art", "", "All art"),
            resetRows(r.state.resetScreen()).map { it.label },
        )
    }

    @Test fun reset_lists_each_kind_with_its_size() = runTest {
        val r = resetRig()
        // No SteamGridDB key and no square art on file: Square is not offered. No Consoles row: every reset is for all consoles.
        assertEquals(listOf("Screenshots", "3D boxes", "2D boxes", "Wheels", "Mixes", "", "All art"), resetRows(r.state.resetScreen()).map { it.label })
        assertEquals("Deletes only art this app fetched. Art you added yourself is kept.", RESET_LINE)
        // Before the sizes are in: "…", and nothing to confirm.
        val loading = Screen.ArtworkReset(sizes = null)
        assertEquals("…", resetSizeText(loading, ResetRow.Kind(ArtSlot.SCREENSHOT)))
        assertEquals("…", resetSizeText(loading, ResetRow.All))
        assertFalse(resetEnabled(loading, ResetRow.All))
        advanceUntilIdle()
        val sizes = r.state.resetSizes()
        assertEquals("1 B", sizes["Screenshots"]); assertEquals("1 B", sizes["2D boxes"])
        assertEquals("None", sizes["3D boxes"]); assertEquals("None", sizes["Wheels"]); assertEquals("None", sizes["Mixes"])
        assertTrue(sizes.getValue("All art")!! != "None" && sizes.getValue("All art") != "…")
        val s = r.state.resetScreen()
        assertFalse(resetEnabled(s, ResetRow.Kind(ArtSlot.BOX_3D)))                         // None: dimmed, A does nothing
        r.state.resetRow("3D boxes")
        assertFalse(r.state.resetScreen().confirm)
        assertTrue(resetEnabled(s, ResetRow.Kind(ArtSlot.SCREENSHOT)))
        // The pad skips the gap.
        r.state.select(resetRows(s).indexOf(ResetRow.Kind(ArtSlot.MIX)))
        r.state.onButton(NxButton.DOWN)
        assertEquals(ResetRow.All, resetRows(s)[r.state.selection.value.index])
    }

    @Test fun reset_deletes_only_the_kind_for_every_console() = runTest {
        val r = resetRig()
        confirmReset(r.state, "Screenshots")
        val s = r.state.resetScreen()
        assertEquals("Delete fetched screenshots?", resetConfirmTitle(s.kind))
        assertEquals("1 B for every console. Art you added yourself is kept.", resetConfirmText(resetSizeText(s, ResetRow.Kind(ArtSlot.SCREENSHOT))!!, s.kind, s.stillOn))
        r.state.onButton(NxButton.A)
        advanceUntilIdle()
        assertTrue("Deleted 1 file" in r.notices, "${r.notices}")
        assertIs<Screen.ArtworkReset>(r.state.screen.value)                                  // stays on Reset, its sizes read again
        assertEquals("None", r.state.resetSizes()["Screenshots"])
        assertEquals("1 B", r.state.resetSizes()["2D boxes"])                                // the other kind stays
        // Cancel closes the confirm, deleting nothing.
        confirmReset(r.state, "2D boxes")
        r.state.onButton(NxButton.RIGHT)
        r.state.onButton(NxButton.A)
        advanceUntilIdle()
        assertFalse(r.state.resetScreen().confirm)
        assertEquals("1 B", r.state.resetSizes()["2D boxes"])
    }

    @Test fun reset_says_when_a_kind_is_still_on_in_art_to_fetch() = runTest {
        val r = resetRig()
        confirmReset(r.state, "2D boxes")
        val s = r.state.resetScreen()
        assertTrue(s.stillOn)
        assertEquals(
            "1 B for every console. Art you added yourself is kept. 2D box is still on in Art to fetch, so the next fetch brings them back.",
            resetConfirmText(resetSizeText(s, ResetRow.Kind(ArtSlot.BOX_2D))!!, s.kind, s.stillOn),
        )
        r.state.onButton(NxButton.A)                                                         // Delete: the setting stays on
        advanceUntilIdle()
        assertTrue(r.settings.artBox2d)
        assertEquals("None", r.state.resetSizes()["2D boxes"])

        // All art: no kind still on to mention.
        confirmReset(r.state)
        assertEquals("Delete all fetched art?", resetConfirmTitle(r.state.resetScreen().kind))
        assertFalse(r.state.resetScreen().stillOn)
        r.state.onButton(NxButton.A)
        advanceUntilIdle()
        assertEquals("None", r.state.resetSizes()["All art"])
    }

    @Test fun reset_is_off_while_art_is_being_fetched() = runTest {
        val r = rig()
        r.http.latency = 5_000
        r.http.on("romnom=Tetris.gb", Scrape.found("ss" to "https://m/t-ss.png"))
        r.http.on("https://m/", Scrape.OK_PNG)
        r.state.openArtwork()
        r.state.pick(ArtworkAction.FETCH_MISSING)
        runCurrent()
        assertEquals(JobPhase.RUNNING, assertIs<Screen.ArtworkProgress>(r.state.screen.value).job.phase)
        r.state.onButton(NxButton.Y); runCurrent()                                          // paused: Reset works
        r.state.onButton(NxButton.B)
        r.state.pick(ArtworkAction.SETTINGS)
        r.state.openReset()
        runCurrent()
        assertFalse(r.state.resetScreen().running)

        r.state.onButton(NxButton.B); r.state.onButton(NxButton.B)
        r.state.pick(ArtworkAction.PROGRESS); r.state.onButton(NxButton.Y); runCurrent()     // running again
        r.state.onButton(NxButton.B)
        r.state.pick(ArtworkAction.SETTINGS)
        r.state.openReset()
        runCurrent()
        val running = r.state.resetScreen()
        assertTrue(running.running)
        assertTrue(resetRows(running).none { resetEnabled(running, it) })                     // every row dimmed
        r.state.resetRow("All art")
        assertFalse(r.state.resetScreen().confirm)
        advanceUntilIdle()                                                                    // the fetch ends: the rows come back live
        assertFalse(r.state.resetScreen().running)
    }

    @Test fun an_unavailable_build_keeps_only_art_settings() = runTest {
        val r = rig(available = false)
        r.state.openArtwork()
        val page = assertIs<Screen.Artwork>(r.state.screen.value)
        assertEquals(listOf(ArtworkAction.SETTINGS), page.rows.map { it.action })
        assertTrue("Artwork fetching isn't available in this build." in page.details)
        r.state.pick(ArtworkAction.SETTINGS)
        assertEquals(listOf(ArtworkSettingKind.CLEAR_CACHE, ArtworkSettingKind.RESET), assertIs<Screen.ArtworkSettings>(r.state.screen.value).rows.map { it.kind })
    }

    @Test fun arcade_games_reach_the_scraper_with_their_dat_title() = runTest {
        var host: com.nxredux.mobile.scraper.ArtworkHost? = null
        val sets = com.nxredux.mobile.library.ArcadeSets.parse("sf2\tStreet Fighter II: The World Warrior (World 910522)\t\t\t0\n")
        rig(arcade = sets, onHost = { host = it })
        advanceUntilIdle()                                     // the scan reads the set table on deps.compute, the test scheduler
        val games = assertNotNull(host).libraryGames()
        assertEquals("Street Fighter II: The World Warrior (World 910522)", games.single { it.tag == "FBN" }.datTitle)
        assertNull(games.single { it.fileName == "Tetris.gb" }.datTitle)
    }

    private fun storedBoxes(store: com.nxredux.mobile.storage.MemoryLibraryIndexStore): Set<String> =
        assertNotNull(com.nxredux.mobile.library.LibraryIndexCodec.decode(assertNotNull(store.text))).systems.flatMap { it.games }.mapNotNull { it.boxart }.toSet()

    // Art results reach the index at once but are written and shown in batches: a Reset or a fetch of thousands of games
    // would otherwise rewrite the whole index file and rebuild the menu once per game.
    @Test fun art_results_are_written_once_they_stop_coming_and_none_is_lost() = runTest {
        var host: com.nxredux.mobile.scraper.ArtworkHost? = null
        val store = com.nxredux.mobile.storage.MemoryLibraryIndexStore()
        rig(onHost = { host = it }, store = store)
        val h = assertNotNull(host)
        val games = h.allLibraryGames()
        val writes = store.writes
        val boxes = HashSet<String>()
        repeat(5) { round ->
            games.forEachIndexed { i, g -> h.applyArt(g.gamePath, com.nxredux.mobile.library.ArtRefs(boxart = "r$round-$i.png")) }
        }
        games.indices.mapTo(boxes) { "r4-$it.png" }
        assertEquals(writes, store.writes)                                                  // 20 results, nothing written yet
        assertTrue(h.allLibraryGames().all { it.art.boxart in boxes }, "${h.allLibraryGames().map { it.art }}")   // but in memory at once
        advanceUntilIdle()                                                                  // they stopped coming: one write for all
        assertEquals(writes + 1, store.writes)
        assertEquals(boxes, storedBoxes(store))
    }

    @Test fun art_results_that_keep_coming_are_still_written_now_and_then_and_at_the_jobs_end() = runTest {
        var host: com.nxredux.mobile.scraper.ArtworkHost? = null
        val store = com.nxredux.mobile.storage.MemoryLibraryIndexStore()
        rig(onHost = { host = it }, store = store)
        val h = assertNotNull(host)
        val games = h.allLibraryGames()
        val writes = store.writes
        repeat(40) { i ->
            h.applyArt(games[i % games.size].gamePath, com.nxredux.mobile.library.ArtRefs(boxart = "b$i.png"))
            advanceTimeBy(1_000)   // one a second: never a quiet pause
        }
        assertTrue(store.writes - writes in 1..4, "${store.writes - writes} writes for 40 results")
        h.flushArt()                                                                        // the job's end
        assertEquals((36 until 40).map { "b$it.png" }.toSet(), storedBoxes(store))
    }

    @Test fun a_scan_meanwhile_writes_the_waiting_art_with_its_index() = runTest {
        var host: com.nxredux.mobile.scraper.ArtworkHost? = null
        val store = com.nxredux.mobile.storage.MemoryLibraryIndexStore()
        val r = rig(onHost = { host = it }, store = store)
        val h = assertNotNull(host)
        h.applyArt(h.allLibraryGames().first().gamePath, com.nxredux.mobile.library.ArtRefs(boxart = "x.png"))
        val writes = store.writes
        r.state.rescan()
        advanceUntilIdle()
        assertEquals(writes + 1, store.writes)   // the scan's write; the waiting art is not written over it afterwards
    }

    @Test fun art_lands_on_its_own_game_only_and_still_does_after_a_rescan() = runTest {
        var host: com.nxredux.mobile.scraper.ArtworkHost? = null
        val r = rig(onHost = { host = it })
        val h = assertNotNull(host)
        val games = h.allLibraryGames()
        assertTrue(games.size >= 2)
        h.applyArt(games.last().gamePath, com.nxredux.mobile.library.ArtRefs(boxart = "last.png"))
        h.applyArt("not/a/game.gb", com.nxredux.mobile.library.ArtRefs(boxart = "none.png"))
        assertEquals(mapOf(games.last().gamePath to "last.png"), h.allLibraryGames().filter { it.art.boxart in setOf("last.png", "none.png") }.associate { it.gamePath to it.art.boxart })
        r.state.rescan()
        advanceUntilIdle()
        h.applyArt(games.first().gamePath, com.nxredux.mobile.library.ArtRefs(boxart = "first.png"))
        val after = h.allLibraryGames().associate { it.gamePath to it.art.boxart }
        assertEquals("first.png", after[games.first().gamePath])
        assertEquals(1, after.values.count { it == "first.png" })
    }

    @Test fun fetch_by_console_starts_that_console_and_shows_progress() = runTest {
        val r = rig()
        r.http.latency = 5_000
        r.state.openArtwork()
        r.state.pick(ArtworkAction.FETCH_BY_CONSOLE)
        val consoles = assertIs<Screen.ArtworkConsoles>(r.state.screen.value).rows
        assertEquals(listOf("Game Boy" to 1, "Game Boy Advance" to 1, "Sega Genesis" to 1), consoles.map { it.name to it.missing })
        r.state.pickRow("Game Boy", consoles.map { it.name })
        val progress = assertIs<Screen.ArtworkProgress>(r.state.screen.value)
        assertEquals(JobPhase.RUNNING, progress.job.phase)
        assertEquals(listOf("Tetris" to "GB"), progress.job.items.map { it.name to it.tag })   // Zelda has its mix already
        advanceUntilIdle()
        assertEquals(JobPhase.DONE, assertIs<Screen.ArtworkProgress>(r.state.screen.value).job.phase)
    }

    @Test fun a_game_lacking_only_its_info_is_counted_fetched_by_console_and_then_has_its_details() = runTest {
        val png = byteArrayOf(1)
        val r = rig(info = true, media = mapOf("box2d/Tetris.png" to png, "screenshot/Tetris.png" to png, "box2d/Zelda.jpg" to png, "screenshot/Zelda.jpg" to png))
        r.state.openArtwork()
        advanceUntilIdle()
        r.state.pick(ArtworkAction.FETCH_BY_CONSOLE)
        val consoles = assertIs<Screen.ArtworkConsoles>(r.state.screen.value).rows
        assertEquals(2, consoles.first { it.name == "Game Boy" }.missing)   // both have their art, neither its info
        r.state.pickRow("Game Boy", consoles.map { it.name })
        advanceUntilIdle()
        val job = assertIs<Screen.ArtworkProgress>(r.state.screen.value).job
        assertEquals(listOf(ItemStatus.NOT_FOUND, ItemStatus.NOT_FOUND), job.items.map { it.status })   // ScreenScraper doesn't know them
        assertEquals(0, r.http.calls.count { !it.contains("jeuInfos") }, "${r.http.calls}")
        r.state.onButton(NxButton.B)
        r.state.pick(ArtworkAction.FETCH_BY_CONSOLE)
        val after = assertIs<Screen.ArtworkConsoles>(r.state.screen.value).rows
        assertEquals(0, after.first { it.name == "Game Boy" }.missing)   // their misses are remembered
        r.state.pickRow("Game Boy", after.map { it.name })
        assertTrue("Every Game Boy game has its details" in r.notices, "${r.notices}")
    }

    @Test fun progress_pauses_resumes_cancels_after_asking_and_goes_back() = runTest {
        val r = rig()
        r.http.latency = 5_000
        r.state.openArtwork()
        r.state.pick(ArtworkAction.FETCH_MISSING)
        assertEquals(3, assertIs<Screen.ArtworkProgress>(r.state.screen.value).job.total)

        r.state.onButton(NxButton.Y); runCurrent()
        assertEquals(JobPhase.PAUSED, assertIs<Screen.ArtworkProgress>(r.state.screen.value).job.phase)
        assertTrue(progressHeader(assertIs<Screen.ArtworkProgress>(r.state.screen.value).job).endsWith("paused"))
        r.state.onButton(NxButton.Y); runCurrent()
        assertEquals(JobPhase.RUNNING, assertIs<Screen.ArtworkProgress>(r.state.screen.value).job.phase)

        r.state.onButton(NxButton.X)
        assertTrue(assertIs<Screen.ArtworkProgress>(r.state.screen.value).confirmCancel)
        r.state.onButton(NxButton.B)   // no: the job runs on
        assertFalse(assertIs<Screen.ArtworkProgress>(r.state.screen.value).confirmCancel)
        assertEquals(JobPhase.RUNNING, assertIs<Screen.ArtworkProgress>(r.state.screen.value).job.phase)
        r.state.onButton(NxButton.X); r.state.onButton(NxButton.A); runCurrent()
        assertEquals(JobPhase.CANCELLED, assertIs<Screen.ArtworkProgress>(r.state.screen.value).job.phase)

        r.state.onButton(NxButton.B)
        val page = assertIs<Screen.Artwork>(r.state.screen.value)
        assertEquals(ArtworkAction.PROGRESS, page.rows[r.state.selection.value.index].action)
    }

    // Done's clear waits on storage: a player who left Artwork meanwhile stays where they went.
    @Test fun done_does_not_pull_the_player_back_into_artwork_after_they_left() = runTest {
        val memory = MemoryPrivateFiles()
        var slow: kotlinx.coroutines.CompletableDeferred<Unit>? = null
        val r = rig(files = object : PrivateFiles by memory {
            override suspend fun write(name: String, text: String) { slow?.await(); memory.write(name, text) }
        })
        r.state.openArtwork()
        r.state.pick(ArtworkAction.FETCH_MISSING); advanceUntilIdle()
        assertEquals(JobPhase.DONE, assertIs<Screen.ArtworkProgress>(r.state.screen.value).job.phase)
        val write = kotlinx.coroutines.CompletableDeferred<Unit>().also { slow = it }
        r.state.onButton(NxButton.A)
        r.state.onButton(NxButton.B)
        r.state.onButton(NxButton.B)
        val left = r.state.screen.value
        assertTrue(left !is Screen.Artwork && left !is Screen.ArtworkProgress)
        write.complete(Unit); advanceUntilIdle()
        assertEquals(left::class, r.state.screen.value::class)
    }

    // A finished fetch's page offers Done: A clears the job, back on the Artwork page with no Progress row.
    @Test fun done_clears_a_finished_fetch_and_its_progress_row() = runTest {
        val r = rig()
        r.state.openArtwork()
        r.state.pick(ArtworkAction.FETCH_MISSING); advanceUntilIdle()
        assertEquals(JobPhase.DONE, assertIs<Screen.ArtworkProgress>(r.state.screen.value).job.phase)
        assertEquals(Hint(NxButton.A, "Done", HintTouch.Button(primary = true)), artworkProgressHints(JobPhase.DONE).first())
        r.state.onButton(NxButton.A); runCurrent()
        val page = assertIs<Screen.Artwork>(r.state.screen.value)
        assertTrue(page.rows.none { it.action == ArtworkAction.PROGRESS })
    }
    // A done game leaves the list as it finishes (the summary counts it); an ended fetch clears its list to a summary:
    // only the games that need a look (not found, errors) stay.
    @Test fun an_ended_fetch_lists_only_the_games_to_look_at_and_sums_up() {
        fun item(name: String, st: ItemStatus) = ScrapeItem("p/$name", "GB", name, st)
        val items = listOf(item("A", ItemStatus.DONE), item("B", ItemStatus.PARTIAL), item("C", ItemStatus.NOT_FOUND), item("D", ItemStatus.ERROR), item("E", ItemStatus.WAITING), item("F", ItemStatus.SKIPPED))
        val running = ScrapeState(JobPhase.RUNNING, items)
        assertEquals(items - items[0], artworkProgressRows(running))       // running: every game but the done ones
        assertEquals(items - items[0], artworkProgressRows(running.copy(phase = JobPhase.PAUSED)))
        val cancelled = running.copy(phase = JobPhase.CANCELLED)
        assertEquals(listOf("C", "D"), artworkProgressRows(cancelled).map { it.name })
        assertEquals("1 fetched · 1 partial · 1 not found · 1 error · 1 skipped · 1 not fetched", artworkSummary(cancelled))
        assertEquals("1 fetched", artworkSummary(ScrapeState(JobPhase.DONE, listOf(item("A", ItemStatus.DONE)))))
    }
    @Test fun a_running_fetch_has_no_done() {
        assertTrue(artworkProgressHints(JobPhase.RUNNING).none { it.label == "Done" })
        assertTrue(artworkProgressHints(JobPhase.PAUSED).none { it.label == "Done" })
    }

    @Test fun account_sgdb_key_is_saved_only_when_valid_and_can_be_removed() = runTest {
        val r = rig(sgdb = true)
        r.state.openArtSettings()
        val account = assertIs<Screen.ArtworkSettings>(r.state.screen.value)
        assertEquals(listOf(ArtworkSettingKind.REPLACE, ArtworkSettingKind.BOX2D, ArtworkSettingKind.WHEEL, ArtworkSettingKind.MIX, ArtworkSettingKind.SQUARE, ArtworkSettingKind.LANDSCAPE, ArtworkSettingKind.PORTRAIT, ArtworkSettingKind.HERO, ArtworkSettingKind.FETCH_INFO, ArtworkSettingKind.SS_LOGIN, ArtworkSettingKind.SS_SIGNUP, ArtworkSettingKind.SGDB_KEY, ArtworkSettingKind.SGDB_GET, ArtworkSettingKind.CLEAR_CACHE, ArtworkSettingKind.OPTIMIZE, ArtworkSettingKind.RESET), account.rows.filter { it.selectable }.map { it.kind })
        // One group per account, each sign-up link under its own row, then Storage.
        assertEquals(listOf("Art to fetch", "ScreenScraper account", "SteamGridDB account", "Storage"), account.rows.filter { it.kind == ArtworkSettingKind.SECTION }.map { it.label })
        val keyRow = account.rows.indexOfFirst { it.kind == ArtworkSettingKind.SGDB_KEY }
        assertEquals(ArtworkSettingKind.SECTION to "SteamGridDB account", account.rows[keyRow - 1].let { it.kind to it.label })
        assertEquals(ArtworkSettingKind.SGDB_GET, account.rows[keyRow + 1].kind)
        assertEquals("Not set", account.rows[keyRow].secondary)

        r.http.on("search/autocomplete/tetris", HttpResult(401, null))
        r.state.select(keyRow); r.state.onButton(NxButton.A)
        assertTrue(assertIs<Screen.ArtworkSettings>(r.state.screen.value).editingKey)
        assertTrue(r.state.textEntryOpen)
        r.state.artworkDraftKey("WRONGKEY")
        assertFalse("WRONGKEY" in r.state.screen.value.toString())
        r.state.onButton(NxButton.A)
        advanceTimeBy(200)
        assertEquals("Checking key…", r.state.loadingMessage.value)
        advanceUntilIdle()
        assertEquals("SteamGridDB rejected this key", r.state.error.value)
        assertNull(r.settings.sgdbApiKey)
        assertFalse(assertIs<Screen.ArtworkSettings>(r.state.screen.value).editingKey)
        r.state.dismissError()

        r.http.set("search/autocomplete/tetris", HttpResult(200, "{\"success\":true,\"data\":[]}".encodeToByteArray()))
        r.state.onButton(NxButton.A)
        r.state.artworkDraftKey(" GOODKEY ")
        r.state.onButton(NxButton.A)
        advanceUntilIdle()
        assertNull(r.state.error.value)
        assertTrue("SteamGridDB key saved" in r.notices)
        assertEquals("GOODKEY", r.settings.sgdbApiKey)
        val saved = assertIs<Screen.ArtworkSettings>(r.state.screen.value)
        assertTrue(saved.rows.none { it.kind == ArtworkSettingKind.SGDB_KEY })
        assertEquals("Remove SteamGridDB key", saved.rows.single { it.kind == ArtworkSettingKind.SGDB_REMOVE }.label)
        assertEquals(ArtworkSettingKind.SGDB_REMOVE, saved.rows[r.state.selection.value.index].kind)

        r.state.select(saved.rows.indexOfFirst { it.kind == ArtworkSettingKind.SGDB_REMOVE }); r.state.onButton(NxButton.A)
        assertNull(r.settings.sgdbApiKey)
        assertTrue("SteamGridDB key removed" in r.notices)
        val removedSgdb = assertIs<Screen.ArtworkSettings>(r.state.screen.value)
        assertEquals(listOf(ArtworkSettingKind.SGDB_KEY, ArtworkSettingKind.SGDB_GET), removedSgdb.rows.filter { it.kind == ArtworkSettingKind.SGDB_KEY || it.kind == ArtworkSettingKind.SGDB_GET }.map { it.kind })   // Get a key back under the key row
        assertEquals("Not set", removedSgdb.rows.single { it.kind == ArtworkSettingKind.SGDB_KEY }.secondary)
        assertEquals(ArtworkSettingKind.SGDB_KEY, removedSgdb.rows[r.state.selection.value.index].kind)
        // B closes the prompt without a check.
        r.state.onButton(NxButton.A); r.state.artworkDraftKey("X"); r.state.onButton(NxButton.B)
        assertFalse(assertIs<Screen.ArtworkSettings>(r.state.screen.value).editingKey)
        assertNull(r.settings.sgdbApiKey)
    }

    @Test fun onboarding_recommends_a_key_while_none_is_set() = runTest {
        val r = rig(sgdb = true, onboardingAt = OnboardingStep.ARTWORK)
        val page = assertIs<Screen.Onboarding>(r.state.screen.value)
        val rows = page.rows
        // The row's value stays short ("Add"); the recommendation is in the page's lines, where it has room.
        assertEquals("Add", rows.single { it.label == "SteamGridDB key" }.secondary)
        assertTrue(page.details.any { "A free SteamGridDB key adds square art for Grid and Carousel." in it }, "${page.details}")
        assertTrue(rows.any { it.label == "Get a SteamGridDB key" })
    }

    @Test fun create_an_account_opens_screenscrapers_sign_up_while_signed_out() = runTest {
        val onboarding = rig(onboardingAt = OnboardingStep.ARTWORK)
        val rows = assertIs<Screen.Onboarding>(onboarding.state.screen.value).rows
        assertEquals(rows.indexOfFirst { it.label == "ScreenScraper" } + 1, rows.indexOfFirst { it.label == "Create a ScreenScraper account" })
        onboarding.state.select(rows.indexOfFirst { it.label == "Create a ScreenScraper account" }); onboarding.state.onButton(NxButton.A)
        assertEquals(listOf(SS_SIGNUP_URL), onboarding.opened)
        assertEquals("https://www.screenscraper.fr/membreinscription.php", SS_SIGNUP_URL)

        val r = rig()
        r.state.openArtSettings()
        val page = assertIs<Screen.ArtworkSettings>(r.state.screen.value)
        val at = page.rows.indexOfFirst { it.kind == ArtworkSettingKind.SS_SIGNUP }
        assertEquals(ArtworkSettingKind.SS_LOGIN, page.rows[at - 1].kind)
        assertEquals("Create an account", page.rows[at].label)
        r.state.select(at); r.state.onButton(NxButton.A)
        assertEquals(listOf(SS_SIGNUP_URL), r.opened)

        val signedIn = rig(onboardingAt = OnboardingStep.ARTWORK, stored = { ssUsername = "me"; ssPassword = "secret" })
        assertTrue(assertIs<Screen.Onboarding>(signedIn.state.screen.value).rows.none { it.label == "Create a ScreenScraper account" })
        val settingsSignedIn = rig(stored = { ssUsername = "me"; ssPassword = "secret" })
        settingsSignedIn.state.openArtSettings()
        assertTrue(assertIs<Screen.ArtworkSettings>(settingsSignedIn.state.screen.value).rows.none { it.kind == ArtworkSettingKind.SS_SIGNUP })
    }

    @Test fun get_a_key_opens_the_site() = runTest {
        val onboarding = rig(sgdb = true, onboardingAt = OnboardingStep.ARTWORK)
        val rows = assertIs<Screen.Onboarding>(onboarding.state.screen.value).rows
        onboarding.state.select(rows.indexOfFirst { it.label == "Get a SteamGridDB key" }); onboarding.state.onButton(NxButton.A)
        assertEquals(listOf(SGDB_KEY_URL), onboarding.opened)
        assertEquals("https://www.steamgriddb.com/profile/preferences/api", SGDB_KEY_URL)

        val r = rig(sgdb = true)
        r.state.openArtSettings()
        val at = assertIs<Screen.ArtworkSettings>(r.state.screen.value).rows.indexOfFirst { it.kind == ArtworkSettingKind.SGDB_GET }
        r.state.select(at); r.state.onButton(NxButton.A)
        assertEquals(listOf(SGDB_KEY_URL), r.opened)
    }

    @Test fun the_key_card_shows_above_the_normal_rows_until_not_now() = runTest {
        val r = rig(sgdb = true)
        r.state.openArtwork()
        val page = assertIs<Screen.Artwork>(r.state.screen.value)
        assertTrue(page.tip)
        assertEquals(-1, page.tipFocus)                                                   // the page opens on its rows
        assertEquals(listOf("Fetch missing details", "Fetch by console", "Settings"), page.rows.map { it.label })
        assertTrue(page.details.none { "SteamGridDB" in it })
        assertEquals(ArtworkAction.FETCH_MISSING, page.rows[r.state.selection.value.index].action)
        assertEquals(SETTINGS_ROOT_HINTS, artworkPageHints(page))
        assertEquals("Better art for Grid and Carousel", SGDB_TIP_TITLE)
        assertEquals("Add a free SteamGridDB key to fetch it. Get one at steamgriddb.com.", SGDB_TIP_DESCRIPTION)
        assertTrue(SGDB_TIP_LINK in SGDB_TIP_DESCRIPTION)                                // the link is in the text it marks

        r.state.onButton(NxButton.UP)                                                    // into the card, on Add key
        assertEquals(0, assertIs<Screen.Artwork>(r.state.screen.value).tipFocus)
        assertEquals(Hint(NxButton.A, "Add key"), artworkPageHints(assertIs(r.state.screen.value)).first())
        r.state.onButton(NxButton.RIGHT)
        assertEquals(1, assertIs<Screen.Artwork>(r.state.screen.value).tipFocus)
        assertEquals(Hint(NxButton.A, "Not now"), artworkPageHints(assertIs(r.state.screen.value)).first())
        r.state.onButton(NxButton.LEFT)
        assertEquals(0, assertIs<Screen.Artwork>(r.state.screen.value).tipFocus)
        r.state.onButton(NxButton.RIGHT)
        r.state.onButton(NxButton.A)                                                     // Not now

        assertTrue(r.settings.sgdbTipHidden)
        val after = assertIs<Screen.Artwork>(r.state.screen.value)
        assertFalse(after.tip)
        assertEquals(-1, after.tipFocus)
        assertEquals(page.rows, after.rows)
        assertEquals(0, r.state.selection.value.index)
        r.state.onButton(NxButton.UP)                                                    // no card: UP wraps as before
        assertEquals(-1, assertIs<Screen.Artwork>(r.state.screen.value).tipFocus)
    }

    @Test fun add_key_on_the_card_opens_the_key_prompt() = runTest {
        val r = rig(sgdb = true)
        r.state.openArtwork()
        r.state.onButton(NxButton.UP)
        r.state.onButton(NxButton.A)
        assertTrue(assertIs<Screen.ArtworkSettings>(r.state.screen.value).editingKey)
        assertFalse(r.settings.sgdbTipHidden)
    }

    @Test fun down_or_b_leave_the_card_for_the_first_row() = runTest {
        val r = rig(sgdb = true)
        r.state.openArtwork()
        r.state.onButton(NxButton.UP)
        r.state.onButton(NxButton.DOWN)
        assertEquals(-1, assertIs<Screen.Artwork>(r.state.screen.value).tipFocus)
        assertEquals(0, r.state.selection.value.index)
        r.state.onButton(NxButton.UP)
        r.state.onButton(NxButton.RIGHT)
        r.state.onButton(NxButton.B)                                                     // the card's B: back to the rows, not to Tools
        assertEquals(-1, assertIs<Screen.Artwork>(r.state.screen.value).tipFocus)
        assertEquals(0, r.state.selection.value.index)
        r.state.onButton(NxButton.B)                                                     // the rows' B: Tools
        assertIs<Screen.Systems>(r.state.screen.value)
    }

    @Test fun the_key_cards_taps_press_its_buttons_and_open_its_link() = runTest {
        val r = rig(sgdb = true)
        r.state.openArtwork()
        r.state.artworkTipLink()
        assertEquals(listOf(SGDB_KEY_URL), r.opened)
        assertIs<Screen.Artwork>(r.state.screen.value)
        r.state.artworkTipTap(0)
        assertTrue(assertIs<Screen.ArtworkSettings>(r.state.screen.value).editingKey)
        r.state.onButton(NxButton.B); r.state.onButton(NxButton.B)
        r.state.artworkTipTap(1)
        assertTrue(r.settings.sgdbTipHidden)
        assertFalse(assertIs<Screen.Artwork>(r.state.screen.value).tip)
    }

    @Test fun a_word_tap_while_the_card_has_the_pad_opens_the_word() = runTest {
        val r = rig(sgdb = true)
        r.state.openArtwork()
        r.state.onButton(NxButton.UP)
        val at = assertIs<Screen.Artwork>(r.state.screen.value).rows.indexOfFirst { it.action == ArtworkAction.SETTINGS }
        r.state.artworkWordTap(at)
        assertIs<Screen.ArtworkSettings>(r.state.screen.value)
        assertFalse(r.settings.sgdbTipHidden)
    }

    @Test fun no_recommendation_once_a_key_is_set() = runTest {
        val r = rig(sgdb = true)
        r.settings.sgdbApiKey = "KEY"
        r.state.openArtwork()
        val page = assertIs<Screen.Artwork>(r.state.screen.value)
        assertFalse(page.tip)
        assertTrue(page.details.none { "SteamGridDB" in it })
        r.state.pick(ArtworkAction.SETTINGS)
        assertTrue(assertIs<Screen.ArtworkSettings>(r.state.screen.value).rows.none { it.kind == ArtworkSettingKind.SGDB_GET })
        val onboarding = rig(sgdb = true, onboardingAt = OnboardingStep.ARTWORK, stored = { sgdbApiKey = "KEY" })
        val rows = assertIs<Screen.Onboarding>(onboarding.state.screen.value).rows
        assertEquals("Set", rows.single { it.label == "SteamGridDB key" }.secondary)
        assertTrue(rows.none { it.label == "Get a SteamGridDB key" })
    }

    @Test fun account_rows_name_no_thegamesdb() = runTest {
        val r = rig(sgdb = true)
        r.state.openArtSettings()
        val rows = assertIs<Screen.ArtworkSettings>(r.state.screen.value).rows
        assertTrue(rows.none { "TheGamesDB" in it.label })
        val onboarding = rig(sgdb = true, onboardingAt = OnboardingStep.ARTWORK)
        assertTrue(assertIs<Screen.Onboarding>(onboarding.state.screen.value).rows.none { "TheGamesDB" in it.label })
    }

    @Test fun account_sign_in_stores_the_login_or_shows_the_error() = runTest {
        val r = rig()
        r.state.openArtSettings()
        val account = assertIs<Screen.ArtworkSettings>(r.state.screen.value)
        assertEquals(listOf(ArtworkSettingKind.REPLACE, ArtworkSettingKind.BOX2D, ArtworkSettingKind.WHEEL, ArtworkSettingKind.MIX, ArtworkSettingKind.FETCH_INFO, ArtworkSettingKind.SS_LOGIN, ArtworkSettingKind.SS_SIGNUP, ArtworkSettingKind.CLEAR_CACHE, ArtworkSettingKind.OPTIMIZE, ArtworkSettingKind.RESET), account.rows.filter { it.selectable }.map { it.kind })

        r.http.on("ssuserInfos", Scrape.json("""{"response":{}}"""))   // an answer without a user: a bad login
        r.state.select(8); r.state.onButton(NxButton.A)   // ScreenScraper login, under Replace existing art and the optional art
        assertTrue(r.state.textEntryOpen)
        r.state.artworkDraftUser("me"); r.state.artworkDraftPassword("secret")
        assertFalse("secret" in r.state.screen.value.toString())
        r.state.onButton(NxButton.A)
        advanceUntilIdle()
        assertEquals("ScreenScraper sign-in failed", r.state.error.value)
        val failed = assertIs<Screen.ArtworkSettings>(r.state.screen.value)
        assertFalse(failed.signingIn); assertEquals("", failed.draftUser); assertEquals("", failed.draftPassword)
        assertEquals("", r.settings.ssUsername); assertNull(r.settings.ssPassword)
        r.state.dismissError()

        r.http.set("ssuserInfos", Scrape.quota(5, 100))
        r.state.onButton(NxButton.A)
        r.state.artworkDraftUser(" me "); r.state.artworkDraftPassword("secret")
        r.state.onButton(NxButton.A)
        advanceTimeBy(200)
        assertEquals("Signing in…", r.state.loadingMessage.value)
        advanceUntilIdle()
        assertNull(r.state.error.value)
        assertTrue("Signed in" in r.notices)
        assertEquals("me", r.settings.ssUsername); assertEquals("secret", r.settings.ssPassword)
        val signedIn = assertIs<Screen.ArtworkSettings>(r.state.screen.value)
        // Signed in, the one row is logout with today's requests; the name is not shown.
        assertEquals("ScreenScraper logout" to "5 / 100 today", signedIn.rows.single { it.kind == ArtworkSettingKind.SS_LOGOUT }.let { it.label to it.secondary })
        assertTrue(signedIn.rows.none { it.kind == ArtworkSettingKind.SS_LOGIN || it.kind == ArtworkSettingKind.SS_SIGNUP })   // no sign-up link once signed in
        r.state.onButton(NxButton.B)
        r.state.pick(ArtworkAction.SETTINGS)

        r.state.select(signedIn.rows.indexOfFirst { it.kind == ArtworkSettingKind.SS_LOGOUT })
        r.state.onButton(NxButton.A)   // Logout asks first
        assertTrue(assertIs<Screen.ArtworkSettings>(r.state.screen.value).confirmLogout)
        r.state.onButton(NxButton.A)   // yes: the row turns back into login, the highlight stays on it
        assertEquals(ArtworkSettingKind.SS_LOGIN, assertIs<Screen.ArtworkSettings>(r.state.screen.value).rows[8].kind)
        assertEquals(8, r.state.selection.value.index)
        assertEquals("", r.settings.ssUsername)

    }

    @Test fun logout_is_dimmed_while_art_downloads_and_asks_first() = runTest {
        val r = rig()
        r.settings.ssUsername = "me"; r.settings.ssPassword = "secret"
        r.http.latency = 5_000
        r.state.openArtwork()
        r.state.pick(ArtworkAction.FETCH_MISSING)
        assertEquals(JobPhase.RUNNING, assertIs<Screen.ArtworkProgress>(r.state.screen.value).job.phase)
        r.state.onButton(NxButton.B)
        r.state.pick(ArtworkAction.SETTINGS)
        fun page() = assertIs<Screen.ArtworkSettings>(r.state.screen.value)
        fun logout() = page().rows.single { it.kind == ArtworkSettingKind.SS_LOGOUT }
        assertFalse(logout().enabled)
        r.state.select(page().rows.indexOf(logout())); r.state.onButton(NxButton.A)
        assertFalse(page().confirmLogout)   // dimmed: A does nothing

        advanceUntilIdle()   // the fetch ends: the row follows
        assertTrue(logout().enabled)
        r.state.onButton(NxButton.A)
        assertTrue(page().confirmLogout)
        r.state.onButton(NxButton.B)   // no: still signed in
        assertFalse(page().confirmLogout)
        assertEquals("me", r.settings.ssUsername)
        r.state.onButton(NxButton.A); r.state.onButton(NxButton.A)
        assertEquals("", r.settings.ssUsername)
        assertTrue("Signed out" in r.notices)
    }

    // Two columns, as Settings: RIGHT opens the highlighted word's page (never starts a fetch), LEFT goes back a level.
    @Test fun left_and_right_move_between_the_columns_on_a_split_window() = runTest {
        val r = rig()
        r.state.onSettingsSplit(true)
        r.state.openArtwork()
        fun page() = assertIs<Screen.Artwork>(r.state.screen.value)
        fun at(a: ArtworkAction) = page().rows.indexOfFirst { it.action == a }
        r.state.select(at(ArtworkAction.FETCH_MISSING)); r.state.onButton(NxButton.RIGHT)
        assertIs<Screen.Artwork>(r.state.screen.value)
        r.state.select(at(ArtworkAction.SETTINGS)); r.state.onButton(NxButton.RIGHT)
        val settingsPage = assertIs<Screen.ArtworkSettings>(r.state.screen.value)
        r.state.select(settingsPage.rows.indexOfFirst { it.kind == ArtworkSettingKind.RESET }); r.state.onButton(NxButton.RIGHT)
        assertIs<Screen.ArtworkReset>(r.state.screen.value)
        r.state.onButton(NxButton.LEFT)
        assertIs<Screen.ArtworkSettings>(r.state.screen.value)
        r.state.onButton(NxButton.LEFT)
        assertIs<Screen.Artwork>(r.state.screen.value)
        r.state.select(at(ArtworkAction.FETCH_BY_CONSOLE)); r.state.onButton(NxButton.RIGHT)
        assertIs<Screen.ArtworkConsoles>(r.state.screen.value)
        r.state.onButton(NxButton.LEFT)
        assertIs<Screen.Artwork>(r.state.screen.value)

        r.state.onSettingsSplit(false)   // one page at a time: LEFT / RIGHT do nothing on the page
        r.state.select(at(ArtworkAction.SETTINGS)); r.state.onButton(NxButton.RIGHT)
        assertIs<Screen.Artwork>(r.state.screen.value)
    }

    @Test fun steamgriddb_key_removal_is_dimmed_while_art_downloads() = runTest {
        val r = rig(sgdb = true)
        r.settings.ssUsername = "me"; r.settings.ssPassword = "secret"
        r.settings.sgdbApiKey = "K"
        r.http.latency = 5_000
        r.state.openArtwork()
        r.state.pick(ArtworkAction.FETCH_MISSING)
        assertEquals(JobPhase.RUNNING, assertIs<Screen.ArtworkProgress>(r.state.screen.value).job.phase)
        r.state.onButton(NxButton.B)
        r.state.pick(ArtworkAction.SETTINGS)
        fun page() = assertIs<Screen.ArtworkSettings>(r.state.screen.value)
        fun remove() = page().rows.single { it.kind == ArtworkSettingKind.SGDB_REMOVE }
        assertFalse(remove().enabled)
        r.state.select(page().rows.indexOf(remove())); r.state.onButton(NxButton.A)
        assertEquals("K", r.settings.sgdbApiKey)   // dimmed: A does nothing

        advanceUntilIdle()   // the fetch ends: the row follows
        assertTrue(remove().enabled)
        r.state.onButton(NxButton.A)
        assertEquals("", r.settings.sgdbApiKey.orEmpty())
    }

    @Test fun clear_row_sits_above_reset_with_size() = runTest {
        val cache = com.nxredux.mobile.scraper.FakeOptionCache().apply { files["a"] = ByteArray(1_500_000) }
        val r = rig(optionCache = cache)
        r.state.openArtSettings()
        val rows = assertIs<Screen.ArtworkSettings>(r.state.screen.value).rows
        val i = rows.indexOfFirst { it.kind == ArtworkSettingKind.CLEAR_CACHE }
        assertTrue(i >= 0)
        assertEquals("Clear unused images" to "1.4 MB", rows[i].let { it.label to it.secondary })
        assertEquals(listOf(ArtworkSettingKind.OPTIMIZE, ArtworkSettingKind.RESET), listOf(rows[i + 1].kind, rows[i + 2].kind))
        assertEquals("0 B", formatBytes(0)); assertEquals("512 B", formatBytes(512)); assertEquals("2.0 KB", formatBytes(2048))
    }

    @Test fun clear_confirm_delete_calls_clear_and_shows_notice() = runTest {
        val cache = com.nxredux.mobile.scraper.FakeOptionCache().apply { files["a"] = ByteArray(2 * 1_048_576) }
        val r = rig(optionCache = cache)
        r.state.openArtSettings()
        fun page() = assertIs<Screen.ArtworkSettings>(r.state.screen.value)
        r.state.select(page().rows.indexOfFirst { it.kind == ArtworkSettingKind.CLEAR_CACHE })
        r.state.onButton(NxButton.A)
        assertTrue(page().confirmClearCache)
        r.state.onButton(NxButton.A)
        advanceUntilIdle()
        assertFalse(page().confirmClearCache)
        assertTrue(cache.files.isEmpty())
        assertTrue("Cleared 2.0 MB" in r.notices)
        assertEquals("0 B", page().rows.single { it.kind == ArtworkSettingKind.CLEAR_CACHE }.secondary)
    }

    @Test fun clear_confirm_cancel_keeps_cache() = runTest {
        val cache = com.nxredux.mobile.scraper.FakeOptionCache().apply { files["a"] = ByteArray(100) }
        val r = rig(optionCache = cache)
        r.state.openArtSettings()
        fun page() = assertIs<Screen.ArtworkSettings>(r.state.screen.value)
        r.state.select(page().rows.indexOfFirst { it.kind == ArtworkSettingKind.CLEAR_CACHE })
        r.state.onButton(NxButton.A)
        assertTrue(page().confirmClearCache)
        r.state.onButton(NxButton.B)
        advanceUntilIdle()
        assertFalse(page().confirmClearCache)
        assertEquals(1, cache.files.size)
        assertTrue(r.notices.none { it.startsWith("Cleared") })
    }

    @Test fun replace_toggles() = runTest {
        val r = rig()
        r.state.openArtSettings()
        fun rows() = assertIs<Screen.ArtworkSettings>(r.state.screen.value).rows
        assertEquals(listOf(ArtworkSettingKind.REPLACE, ArtworkSettingKind.BOX2D, ArtworkSettingKind.WHEEL, ArtworkSettingKind.MIX, ArtworkSettingKind.FETCH_INFO, ArtworkSettingKind.SS_LOGIN, ArtworkSettingKind.SS_SIGNUP, ArtworkSettingKind.CLEAR_CACHE, ArtworkSettingKind.OPTIMIZE, ArtworkSettingKind.RESET), rows().filter { it.selectable }.map { it.kind })
        assertEquals(ArtworkSettingKind.REPLACE, rows()[r.state.selection.value.index].kind)   // opens past the group label
        assertEquals("Off", rows()[1].secondary)
        r.state.onButton(NxButton.A)
        assertTrue(r.settings.artReplaceExisting); assertEquals("On", rows()[1].secondary)
        r.state.settingEvent(NxSettingEvent.Choose(1, 0)); assertFalse(r.settings.artReplaceExisting)   // the switch's tap
        r.state.settingEvent(NxSettingEvent.Choose(1, 0)); assertFalse(r.settings.artReplaceExisting)   // already Off: stays
        r.state.onButton(NxButton.A)
        r.state.onButton(NxButton.B)
        assertEquals("Fetch all details", assertIs<Screen.Artwork>(r.state.screen.value).rows.first { it.action == ArtworkAction.FETCH_MISSING }.label)
    }

    @Test fun generate_mix_users_keep_their_wheel_once() = runTest {
        // Mix does not fetch wheels by itself, so the first load turns Wheel on for those with Mix on.
        val r = rig(stored = { artMix = true; artWheel = false })
        assertTrue(r.settings.artWheel); assertTrue(r.settings.artWheelMigrated)
        // Done once: Wheel turned off stays off on the next launch.
        r.settings.artWheel = false
        r.state.load(); advanceUntilIdle()
        assertFalse(r.settings.artWheel)
    }

    @Test fun without_generate_mix_the_wheel_is_left_alone() = runTest {
        val r = rig(stored = { artMix = false; artWheel = false })
        assertFalse(r.settings.artWheel); assertTrue(r.settings.artWheelMigrated)
        // Turning Mix on afterwards does not bring the wheel back on a later launch.
        r.settings.artMix = true
        r.state.load(); advanceUntilIdle()
        assertFalse(r.settings.artWheel)
    }

    // The top screen's details: the highlighted game's info is looked up once the highlight rests, then shown.
    @Test fun details_show_fetched_info() = runTest {
        val r = rig(info = true)
        r.http.on("romnom=Mario.gba", com.nxredux.mobile.scraper.Scrape.json(
            """{"response":{"jeu":{"id":"7","synopsis":[{"langue":"en","text":"A plumber."}],"dates":[{"region":"us","text":"2001-06-11"}],"medias":[]}}}""",
        ))
        r.state.onDualMenu(true); advanceUntilIdle()
        r.state.openConsole("GBA")
        runCurrent()
        assertEquals("Mario.gba", r.state.topDetails.value?.entry?.game?.fileName)
        assertNull(r.state.topDetails.value?.scraped)
        assertEquals(0, r.http.count("jeuInfos"))   // nothing asked before the rest
        advanceUntilIdle()
        assertEquals("A plumber.", r.state.topDetails.value?.scraped?.synopsis)
        assertEquals("2001", r.state.topDetails.value?.scraped?.year)
        assertEquals(1, r.http.count("jeuInfos"))
    }

    @Test fun a_screenscraper_game_pick_shows_the_picked_games_info() = runTest {
        val r = rig(info = true)
        r.http.on("gameid=9", com.nxredux.mobile.scraper.Scrape.json(
            """{"response":{"jeu":{"id":"9","synopsis":[{"langue":"en","text":"A kart race."}],"dates":[{"region":"us","text":"2001-08-27"}],"medias":[]}}}""",
        ))
        r.http.on("jeuRecherche", com.nxredux.mobile.scraper.Scrape.json(
            """{"response":{"jeux":[{"id":"9","noms":[{"region":"us","text":"Mario Kart"}],"medias":[]}]}}""",
        ))
        r.http.on("romnom=Mario.gba", com.nxredux.mobile.scraper.Scrape.json(
            """{"response":{"jeu":{"id":"7","synopsis":[{"langue":"en","text":"A plumber."}],"dates":[{"region":"us","text":"2001-06-11"}],"medias":[]}}}""",
        ))
        r.state.onDualMenu(true); advanceUntilIdle()
        r.state.openConsole("GBA")
        advanceUntilIdle()
        assertEquals("A plumber.", r.state.topDetails.value?.scraped?.synopsis)
        r.state.onButton(NxButton.MENU)
        pickArtMenuItem(r.state)
        advanceUntilIdle()
        r.state.onButton(NxButton.Y)
        advanceUntilIdle()
        assertEquals("9", assertNotNull(r.state.artPanel.value?.gamePick).choices.single().id)
        r.state.onButton(NxButton.A)
        advanceUntilIdle()
        assertEquals("A kart race.", r.state.topDetails.value?.scraped?.synopsis)
        assertEquals("A kart race.", r.state.gameMeta.value.values.single().synopsis)
    }

    @Test fun search_another_name_types_on_the_nx_keyboard() = runTest {
        val r = rig(info = true, ownKeyboard = true)
        r.http.on("jeuRecherche", com.nxredux.mobile.scraper.Scrape.json(
            """{"response":{"jeux":[{"id":"9","noms":[{"region":"us","text":"Mario Kart"}],"medias":[]}]}}""",
        ))
        r.state.openConsole("GBA")
        advanceUntilIdle()
        r.state.onButton(NxButton.MENU)
        pickArtMenuItem(r.state)
        advanceUntilIdle()
        r.state.onButton(NxButton.Y)
        advanceUntilIdle()
        assertEquals(1, assertNotNull(r.state.artPanel.value?.gamePick).choices.size)
        r.state.onButton(NxButton.Y)                                               // Search another name…
        val entry = assertNotNull(r.state.textEntry.value)
        assertEquals("Search another name", entry.fields.single().label)
        assertTrue(r.state.textEntryOpen)                                          // the hint bars step aside, the second screen's keyboard can open
        val searches = r.http.count("jeuRecherche")
        r.state.keyboardType(" 2")
        r.state.onButton(NxButton.START)                                           // the keyboard's Done
        advanceUntilIdle()
        assertNull(r.state.artNameDraft.value)
        assertNull(r.state.textEntry.value)
        assertFalse(r.state.textEntryOpen)
        assertNotNull(assertNotNull(r.state.artPanel.value?.gamePick).consoles)    // Which console?, on the pad
        r.state.onButton(NxButton.DOWN)
        r.state.onButton(NxButton.UP)
        r.state.onButton(NxButton.A)                                               // the game's own console
        advanceUntilIdle()
        assertEquals(searches + 1, r.http.count("jeuRecherche"))
        assertTrue(r.http.calls.last { it.contains("jeuRecherche") }.contains("systemeid=12"))
        r.state.onButton(NxButton.UP)                                              // the d-pad moves in the list again
        r.state.onButton(NxButton.DOWN)
        assertEquals(1, assertNotNull(r.state.artPanel.value?.gamePick).focus)
    }

    // One screen, no top details: the highlighted game of a game list is still looked up once the highlight rests, and
    // its facts land in the game list's meta (a Carousel's caption, a Grid tile's details).
    @Test fun a_game_lists_highlight_is_looked_up_on_one_screen_too() = runTest {
        val r = rig(info = true)
        r.http.on("romnom=Mario.gba", com.nxredux.mobile.scraper.Scrape.json(
            """{"response":{"jeu":{"id":"7","synopsis":[{"langue":"en","text":"A plumber."}],"dates":[{"region":"us","text":"2001-06-11"}],"medias":[]}}}""",
        ))
        r.state.openConsole("GBA")
        runCurrent()
        assertNull(r.state.topDetails.value)                                   // no second screen
        assertEquals(0, r.http.count("jeuInfos"))                              // nothing asked before the rest
        advanceUntilIdle()
        assertEquals(1, r.http.count("jeuInfos"))
        assertEquals("2001", r.state.gameMeta.value.values.single().year)
    }

    @Test fun fetch_game_info_row_turns_the_highlight_fetch_off() = runTest {
        val r = rig(info = true)
        r.state.openArtSettings()
        fun rows() = assertIs<Screen.ArtworkSettings>(r.state.screen.value).rows
        val at = rows().indexOfFirst { it.kind == ArtworkSettingKind.FETCH_INFO }
        assertEquals(ArtworkSettingRow(ArtworkSettingKind.FETCH_INFO, "Fetch while browsing", "On"), rows()[at])
        assertEquals(
            "Download a game's missing artwork and look up its synopsis, genre, release year and publisher on ScreenScraper when it's highlighted on the top screen.",
            artworkSettingTouchRow(rows()[at]).detail,
        )
        r.state.select(at); r.state.onButton(NxButton.A)
        assertFalse(r.settings.fetchGameInfo)
        assertEquals("Off", rows()[at].secondary)
        // Off: a highlighted game is never looked up.
        val off = rig(info = true, stored = { fetchGameInfo = false })
        off.http.on("romnom=Mario.gba", com.nxredux.mobile.scraper.Scrape.json("""{"response":{"jeu":{"id":"7","synopsis":[{"langue":"en","text":"A plumber."}]}}}"""))
        off.state.onDualMenu(true); advanceUntilIdle()
        off.state.openConsole("GBA")
        advanceUntilIdle()
        assertEquals("Mario.gba", off.state.topDetails.value?.entry?.game?.fileName)
        assertEquals(0, off.http.count("jeuInfos"))
    }

    @Test fun extras_toggle_and_mix_leaves_the_wheel_free() = runTest {
        val r = rig()
        r.state.openArtwork()
        assertEquals(3, r.missing())
        r.state.pick(ArtworkAction.SETTINGS)
        fun rows() = assertIs<Screen.ArtworkSettings>(r.state.screen.value).rows
        fun row(k: ArtworkSettingKind) = rows().first { it.kind == k }
        fun on(k: ArtworkSettingKind) { r.state.select(rows().indexOfFirst { it.kind == k }) }
        assertEquals(listOf("Art to fetch", "Replace existing art", "2D box art", "Wheel", "Mix"), rows().take(5).map { it.label })
        assertEquals(listOf("Off", "Off", "Off"), listOf(ArtworkSettingKind.BOX2D, ArtworkSettingKind.WHEEL, ArtworkSettingKind.MIX).map { row(it).secondary })
        on(ArtworkSettingKind.BOX2D); r.state.padStep(NxButton.RIGHT)
        assertTrue(r.settings.artBox2d); assertEquals("On", row(ArtworkSettingKind.BOX2D).secondary)
        on(ArtworkSettingKind.WHEEL); r.state.onButton(NxButton.A)
        assertTrue(r.settings.artWheel); assertEquals("On", row(ArtworkSettingKind.WHEEL).secondary)
        r.state.padStep(NxButton.LEFT)
        assertFalse(r.settings.artWheel)
        on(ArtworkSettingKind.MIX); r.state.onButton(NxButton.A)
        assertTrue(r.settings.artMix)
        // The mix does not force the wheel: its row stays free, Off, and A on it flips the setting.
        assertEquals(ArtworkSettingRow(ArtworkSettingKind.WHEEL, "Wheel", "Off"), row(ArtworkSettingKind.WHEEL))
        assertTrue(row(ArtworkSettingKind.WHEEL).enabled)
        assertEquals(NxSettingRow("Wheel", info = "", detail = "Also fetch the game's logo", choices = listOf("Off", "On"), index = 0), artworkSettingTouchRow(row(ArtworkSettingKind.WHEEL)))
        assertEquals(listOf("Off", "On"), artworkSettingTouchRow(row(ArtworkSettingKind.MIX)).choices)
        on(ArtworkSettingKind.WHEEL); r.state.onButton(NxButton.A)
        assertTrue(r.settings.artWheel)
        // With Mix on, a game has art only with its mix: Zelda (a box and a background, no mix) is missing again.
        r.state.onButton(NxButton.B)
        assertEquals(4, r.missing())
        r.state.pick(ArtworkAction.SETTINGS)
        on(ArtworkSettingKind.MIX); r.state.onButton(NxButton.A)
        assertFalse(r.settings.artMix); assertEquals(ArtworkSettingRow(ArtworkSettingKind.WHEEL, "Wheel", "On"), row(ArtworkSettingKind.WHEEL))
    }

    @Test fun steamgriddb_kinds_are_dimmed_with_a_hint_until_a_key_is_set() = runTest {
        val r = rig(sgdb = true)
        r.state.openArtSettings()
        fun rows() = assertIs<Screen.ArtworkSettings>(r.state.screen.value).rows
        fun row(k: ArtworkSettingKind) = rows().first { it.kind == k }
        fun at(k: ArtworkSettingKind) = rows().indexOfFirst { it.kind == k }
        val kinds = listOf(ArtworkSettingKind.SQUARE, ArtworkSettingKind.LANDSCAPE, ArtworkSettingKind.PORTRAIT, ArtworkSettingKind.HERO)
        assertEquals(
            listOf("Art to fetch", "Replace existing art", "2D box art", "Wheel", "Mix", "Square art", "Landscape art", "Portrait art", "Hero art", "Fetch while browsing"),
            rows().take(10).map { it.label },
        )
        assertEquals(listOf("On", "On", "On", "On"), kinds.map { row(it).secondary })
        for (k in kinds) {
            assertFalse(row(k).enabled)
            assertEquals("Needs a SteamGridDB key", row(k).hint)
            val touch = artworkSettingTouchRow(row(k))
            assertEquals("Needs a SteamGridDB key", touch.info)
            assertFalse(touch.enabled)
        }
        assertEquals(listOf(Hint(NxButton.B, "Back")), artworkSettingsHints(row(ArtworkSettingKind.PORTRAIT), artworkSettingTouchRow(row(ArtworkSettingKind.PORTRAIT)), info = false))
        // Dimmed: neither A nor the switch's tap flips it.
        r.state.select(at(ArtworkSettingKind.PORTRAIT)); r.state.onButton(NxButton.A)
        assertTrue(r.settings.artPortrait)
        r.state.settingEvent(NxSettingEvent.Choose(at(ArtworkSettingKind.SQUARE), 0))
        assertTrue(r.settings.artSquare)

        r.settings.sgdbApiKey = "K"
        r.state.onButton(NxButton.B); r.state.pick(ArtworkAction.SETTINGS)
        for (k in kinds) {
            assertTrue(row(k).enabled); assertNull(row(k).hint)
            assertEquals("", artworkSettingTouchRow(row(k)).info)
            assertEquals(listOf("Off", "On"), artworkSettingTouchRow(row(k)).choices)
        }
        r.state.select(at(ArtworkSettingKind.PORTRAIT)); r.state.onButton(NxButton.A)
        assertFalse(r.settings.artPortrait); assertEquals("Off", row(ArtworkSettingKind.PORTRAIT).secondary)
        r.state.select(at(ArtworkSettingKind.SQUARE)); r.state.onButton(NxButton.A)
        assertFalse(r.settings.artSquare); assertEquals("Off", row(ArtworkSettingKind.SQUARE).secondary)
        r.state.settingEvent(NxSettingEvent.Choose(at(ArtworkSettingKind.LANDSCAPE), 0))
        assertFalse(r.settings.artLandscape)
        r.state.select(at(ArtworkSettingKind.HERO)); r.state.onButton(NxButton.A)
        assertFalse(r.settings.artHero); assertEquals("Off", row(ArtworkSettingKind.HERO).secondary)
    }

    @Test fun no_steamgriddb_kind_rows_in_a_build_without_steamgriddb() = runTest {
        val r = rig()
        r.state.openArtSettings()
        val rows = assertIs<Screen.ArtworkSettings>(r.state.screen.value).rows
        assertTrue(rows.none { it.kind == ArtworkSettingKind.SQUARE || it.kind == ArtworkSettingKind.LANDSCAPE || it.kind == ArtworkSettingKind.PORTRAIT || it.kind == ArtworkSettingKind.HERO })
    }

    @Test fun reset_names_a_steamgriddb_kind_still_on_only_while_a_key_is_set() {
        val s = Settings().apply { artSquare = true; artLandscape = false; artPortrait = true; artHero = false }
        assertFalse(artFetchedOn(ArtSlot.HERO, s, sgdbKeySet = true))
        assertTrue(artFetchedOn(ArtSlot.HERO, Settings(), sgdbKeySet = true))
        assertFalse(artFetchedOn(ArtSlot.HERO, Settings(), sgdbKeySet = false))
        assertTrue(artFetchedOn(ArtSlot.SQUARE, s, sgdbKeySet = true))
        assertFalse(artFetchedOn(ArtSlot.LANDSCAPE, s, sgdbKeySet = true))
        assertTrue(artFetchedOn(ArtSlot.PORTRAIT, s, sgdbKeySet = true))
        assertFalse(artFetchedOn(ArtSlot.SQUARE, s, sgdbKeySet = false))
        assertFalse(artFetchedOn(ArtSlot.PORTRAIT, s, sgdbKeySet = false))
        assertFalse(artFetchedOn(ArtSlot.SCREENSHOT, s, sgdbKeySet = true))
        assertFalse(artFetchedOn(null, s, sgdbKeySet = true))
        assertEquals(
            "1 B for every console. Art you added yourself is kept. Square is still on in Art to fetch, so the next fetch brings them back.",
            resetConfirmText("1 B", ArtSlot.SQUARE, stillOn = artFetchedOn(ArtSlot.SQUARE, s, sgdbKeySet = true)),
        )
    }

    /** Every write fails, as on a full disk. */
    private class FullDisk : PrivateFiles {
        override suspend fun read(name: String): String? = null
        override suspend fun write(name: String, text: String) = throw IllegalStateException("disk full")
    }

    @Test fun a_failing_store_shows_an_error_instead_of_crashing() = runTest {
        val r = rig(files = FullDisk())
        r.http.on("romnom=Tetris.gb", Scrape.found("ss" to "https://m/t-ss.png"))
        r.http.on("https://m/", Scrape.OK_PNG)
        r.state.openArtSettings()
        r.state.openReset()
        advanceUntilIdle()
        // The log can't be read: nothing to delete, every row None, and no crash.
        assertEquals("None", resetSizeText(r.state.resetScreen(), ResetRow.All))
        assertNull(r.state.error.value)
        r.state.onButton(NxButton.B)

        r.state.openTools()
        r.state.openConsole("GB")
        r.state.onButton(NxButton.MENU)
        pickArtMenuItem(r.state, ContextKind.FETCH_ART)
        advanceUntilIdle()
        assertNull(r.state.error.value)                                                    // the art panel says so itself
        assertEquals("Couldn't read the pictures", assertNotNull(r.state.artPanel.value).message)
        assertEquals(ArtPanelPhase.READY, r.state.artPanel.value!!.phase)
        assertFalse(r.state.loading.value)
    }

    @Test fun reset_asks_first_then_reports_the_count() = runTest {
        val r = rig()
        r.http.on("romnom=Tetris.gb", Scrape.found("ss" to "https://m/t-ss.png", "box-2D" to "https://m/t-box.png"))
        r.http.on("https://m/", Scrape.OK_PNG)
        r.state.openArtwork()
        r.state.pick(ArtworkAction.FETCH_MISSING)
        advanceUntilIdle()
        r.state.onButton(NxButton.B)
        assertEquals(2, r.missing())

        r.state.pick(ArtworkAction.SETTINGS)
        r.state.openReset()
        confirmReset(r.state)
        r.state.onButton(NxButton.A)
        advanceUntilIdle()
        assertTrue("Deleted 2 files" in r.notices, "${r.notices}")
        assertIs<Screen.ArtworkReset>(r.state.screen.value)
        r.state.onButton(NxButton.B); r.state.onButton(NxButton.B)
        assertEquals(3, r.missing())   // Zelda's own art stays
    }

    // The wide stage: the word lit on the left is the open page's (Reset is under Settings); on the root, the selection.
    @Test fun the_stage_word_is_lit_for_the_open_page() = runTest {
        val r = rig()
        r.http.latency = 5_000
        r.state.openArtwork()
        assertNull(r.state.artworkWord(r.state.screen.value))                              // the root: the highlight is the word
        r.state.pick(ArtworkAction.FETCH_BY_CONSOLE)
        assertEquals(ArtworkAction.FETCH_BY_CONSOLE, r.state.artworkWord(r.state.screen.value))
        r.state.onButton(NxButton.B)
        r.state.pick(ArtworkAction.SETTINGS)
        assertEquals(ArtworkAction.SETTINGS, r.state.artworkWord(r.state.screen.value))
        // The words beside Settings are the page as it stands (its rows), not a stale copy.
        assertEquals(listOf("Fetch missing details", "Fetch by console", "Settings"), r.state.artworkStagePage(r.state.screen.value).rows.map { it.label })
        r.state.openReset()
        assertEquals(ArtworkAction.SETTINGS, r.state.artworkWord(assertIs<Screen.ArtworkReset>(r.state.screen.value)))
        r.state.onButton(NxButton.B); r.state.onButton(NxButton.B)
        r.state.pick(ArtworkAction.FETCH_MISSING)
        assertEquals(ArtworkAction.PROGRESS, r.state.artworkWord(assertIs<Screen.ArtworkProgress>(r.state.screen.value)))
        assertTrue(r.state.artworkStagePage(r.state.screen.value).rows.any { it.action == ArtworkAction.PROGRESS })
    }

    // On the root the right frame previews the highlighted word's page; Fetch missing details has none.
    @Test fun the_root_previews_the_highlighted_word() = runTest {
        val r = rig()
        r.http.latency = 5_000
        r.state.openArtwork()
        val consoles = assertIs<Screen.ArtworkConsoles>(r.state.artworkPreview(ArtworkAction.FETCH_BY_CONSOLE))
        val settings = assertIs<Screen.ArtworkSettings>(r.state.artworkPreview(ArtworkAction.SETTINGS))
        assertNull(r.state.artworkPreview(ArtworkAction.FETCH_MISSING))
        r.state.pick(ArtworkAction.FETCH_BY_CONSOLE)
        assertEquals(assertIs<Screen.ArtworkConsoles>(r.state.screen.value).rows, consoles.rows)
        r.state.onButton(NxButton.B)
        r.state.pick(ArtworkAction.SETTINGS)
        assertEquals(assertIs<Screen.ArtworkSettings>(r.state.screen.value).rows, settings.rows)
        r.state.onButton(NxButton.B)
        r.state.pick(ArtworkAction.FETCH_MISSING)
        val job = assertIs<Screen.ArtworkProgress>(r.state.screen.value).job
        r.state.onButton(NxButton.B)
        assertEquals(job, assertIs<Screen.ArtworkProgress>(r.state.artworkPreview(ArtworkAction.PROGRESS)).job)
    }

    // A tap on the preview: the first opens that page on the row (as Settings' preview), the second acts on it.
    @Test fun a_preview_tap_opens_that_page_on_the_row_and_a_second_tap_acts() = runTest {
        val r = rig()
        r.state.openArtwork()
        fun pageAt(action: ArtworkAction) = assertIs<Screen.Artwork>(r.state.screen.value).rows.indexOfFirst { it.action == action }
        r.state.select(pageAt(ArtworkAction.SETTINGS))
        val preview = assertIs<Screen.ArtworkSettings>(r.state.artworkPreview(ArtworkAction.SETTINGS))
        val replace = preview.rows.indexOfFirst { it.kind == ArtworkSettingKind.REPLACE }
        r.state.artworkPreviewTap(replace)
        val settings = assertIs<Screen.ArtworkSettings>(r.state.screen.value)
        assertEquals(ArtworkSettingKind.REPLACE, settings.rows[r.state.selection.value.index].kind)
        assertFalse(r.settings.artReplaceExisting)                                          // opened, not acted on
        r.state.artworkPreviewTap(replace)
        assertTrue(r.settings.artReplaceExisting)                                           // the second tap: A there
        r.state.onButton(NxButton.B)                                                        // B: the page, on Settings
        assertEquals(ArtworkAction.SETTINGS, assertIs<Screen.Artwork>(r.state.screen.value).rows[r.state.selection.value.index].action)
        r.state.select(pageAt(ArtworkAction.FETCH_BY_CONSOLE))
        r.state.artworkPreviewTap(1)
        assertIs<Screen.ArtworkConsoles>(r.state.screen.value)
        assertEquals(1, r.state.selection.value.index)
    }

    @Test fun a_word_tap_from_a_page_opens_that_word_in_place() = runTest {
        val r = rig()
        r.state.openArtSettings()
        /** A tap on the stage's word [action], as drawn beside the page open now. */
        fun tapWord(action: ArtworkAction) {
            val at = r.state.artworkStagePage(r.state.screen.value).rows.indexOfFirst { it.action == action }
            assertTrue(at >= 0, "no $action")
            r.state.artworkWordTap(at)
        }
        tapWord(ArtworkAction.FETCH_BY_CONSOLE)                                             // Fetch by console in Settings' place
        assertIs<Screen.ArtworkConsoles>(r.state.screen.value)
        r.state.select(1)
        tapWord(ArtworkAction.FETCH_BY_CONSOLE)                                             // the lit word: already open, nothing
        assertIs<Screen.ArtworkConsoles>(r.state.screen.value); assertEquals(1, r.state.selection.value.index)
        tapWord(ArtworkAction.SETTINGS)
        val settings = assertIs<Screen.ArtworkSettings>(r.state.screen.value)
        r.state.onButton(NxButton.B)                                                        // B from there: the page, on Settings
        assertEquals(ArtworkAction.SETTINGS, assertIs<Screen.Artwork>(r.state.screen.value).rows[r.state.selection.value.index].action)
        r.state.pick(ArtworkAction.SETTINGS)
        r.state.pickRow("Reset artwork", settings.rows.map { it.label })
        tapWord(ArtworkAction.SETTINGS)                                                     // from Reset: back to the Settings rows, on Reset
        assertEquals(ArtworkSettingKind.RESET, assertIs<Screen.ArtworkSettings>(r.state.screen.value).rows[r.state.selection.value.index].kind)
        // An open dialog takes the taps: the words do nothing under it.
        fun settingsPage() = assertIs<Screen.ArtworkSettings>(r.state.screen.value)
        r.state.select(settingsPage().rows.indexOfFirst { it.kind == ArtworkSettingKind.CLEAR_CACHE }); r.state.onButton(NxButton.A)
        tapWord(ArtworkAction.FETCH_BY_CONSOLE)
        assertTrue(settingsPage().confirmClearCache)
        r.state.onButton(NxButton.B)                                                        // Settings
        // A word that starts a job: one tap, one job, Progress on the right.
        r.http.latency = 5_000
        tapWord(ArtworkAction.FETCH_MISSING)
        val progress = assertIs<Screen.ArtworkProgress>(r.state.screen.value)
        assertEquals(JobPhase.RUNNING, progress.job.phase)
        assertEquals(3, progress.job.total)
        r.state.onButton(NxButton.X)                                                        // the cancel dialog blocks the words
        tapWord(ArtworkAction.SETTINGS)
        assertTrue(assertIs<Screen.ArtworkProgress>(r.state.screen.value).confirmCancel)
        r.state.onButton(NxButton.B)
        // Pausing adds no word: the words drawn stay where they were.
        val drawn = r.state.artworkStagePage(r.state.screen.value).rows
        r.state.onButton(NxButton.Y); runCurrent()
        assertEquals(drawn, r.state.artworkStagePage(r.state.screen.value).rows)
        r.state.onButton(NxButton.Y); runCurrent()
        assertEquals(JobPhase.RUNNING, assertIs<Screen.ArtworkProgress>(r.state.screen.value).job.phase)
    }

    @Test fun the_context_menu_fetch_art_opens_the_panel_fetches_then_lists_the_options() = runTest {
        val r = rig()
        r.settings.artBox2d = true   // the 2D box tab shows
        r.http.latency = 500
        r.http.on("romnom=Tetris.gb", Scrape.found("ss" to "https://m/t-ss.png", "box-2D" to "https://m/t-box.png"))
        r.http.on("https://m/", Scrape.OK_PNG)
        val gb = assertIs<Screen.Systems>(r.state.screen.value).tabs.flatMap { it.rows }.firstNotNullOf { (it as? MainRow.System)?.systems?.firstOrNull { s -> s.tag == "GB" } }
        r.state.openSystem(gb)
        r.state.onButton(NxButton.MENU)
        val kinds = assertNotNull(assertIs<Screen.Games>(r.state.screen.value).menu).items.map { it.kind }
        assertTrue(ContextKind.FETCH_ART in kinds)
        pickArtMenuItem(r.state, ContextKind.FETCH_ART)
        advanceTimeBy(300)
        assertFalse(r.state.loading.value)                                                 // no loading overlay: the panel
        assertNull(assertIs<Screen.Games>(r.state.screen.value).menu)
        assertEquals(ArtPanelPhase.FETCHING, assertNotNull(r.state.artPanel.value).phase)
        assertEquals("Tetris", r.state.artPanel.value!!.title)
        advanceUntilIdle()
        val p = assertNotNull(r.state.artPanel.value)
        assertEquals(ArtPanelPhase.READY, p.phase)
        assertEquals(listOf("ScreenScraper · us"), p.tiles.map { it.label })   // the Screenshot tab's
        assertEquals(listOf(ArtSlot.SCREENSHOT, ArtSlot.BOX_2D), p.tabs.filter { it.tiles.isNotEmpty() }.map { it.slot })
        assertEquals(p.tiles[0].option.key, p.currentKeys[ArtSlot.SCREENSHOT])                                   // the fetched screenshot is the one in use
        val games = assertIs<Screen.Games>(r.state.screen.value)
        assertEquals(ContentRef("Home/Roms/Game Boy (GB)/.media/screenshot/Tetris.png"), games.entries.first { it.game.fileName == "Tetris.gb" }.game.screenshotRef)
        r.state.onButton(NxButton.B)                                                       // B closes the panel, the list stays
        assertNull(r.state.artPanel.value)
        assertIs<Screen.Games>(r.state.screen.value)
        r.state.onButton(NxButton.MENU)                                                    // the game has art now: Change art
        val after = assertNotNull(assertIs<Screen.Games>(r.state.screen.value).menu).items.map { it.kind }
        assertTrue(ContextKind.CHANGE_ART in after && ContextKind.FETCH_ART !in after, "$after")
        pickArtMenuItem(r.state, ContextKind.CHANGE_ART)
        advanceUntilIdle()
        assertEquals(ArtPanelPhase.READY, assertNotNull(r.state.artPanel.value).phase)   // the saved list: no search
        assertEquals(2, r.state.artPanel.value!!.tabs.sumOf { it.tiles.size })
        assertNull(r.state.artPanel.value!!.message)
        r.state.back()                                                                      // the system back closes it too
        assertNull(r.state.artPanel.value)
        assertIs<Screen.Games>(r.state.screen.value)
        r.state.onButton(NxButton.MENU)
        pickArtMenuItem(r.state, ContextKind.CHANGE_ART)
        advanceUntilIdle()
        r.state.back(); r.state.back()                                                      // the panel, then the list: it closes off the list
        r.state.openSystem(gb)
        assertNull(r.state.artPanel.value)
    }

    @Test fun a_box_pick_in_the_panel_leaves_layouts_and_shows_the_file_in_use() = runTest {
        val r = rig()
        r.settings.artBox2d = true
        r.http.on("romnom=Tetris.gb", Scrape.found("ss" to "https://m/t-ss.png", "box-2D" to "https://m/t-box.png"))
        r.http.on("https://m/", Scrape.OK_PNG)
        r.state.openConsole("GB")
        r.state.onButton(NxButton.MENU)
        pickArtMenuItem(r.state, ContextKind.FETCH_ART)
        advanceUntilIdle()
        assertEquals(ArtLayout(BackdropArt.BOX3D, GameListArt.SCREENSHOT, CarouselArt.BOX3D, true, GridArt.DEFAULT), r.state.artLayout.value)
        r.state.artPanelTab(r.state.artPanel.value!!.tabs.indexOfFirst { it.slot == ArtSlot.BOX_2D })
        r.state.artPanelTap(0)
        advanceUntilIdle()
        val p = assertNotNull(r.state.artPanel.value)
        assertEquals(p.tiles[0].option.key, p.currentKeys[ArtSlot.BOX_2D])
        assertEquals(ArtLayout(BackdropArt.BOX3D, GameListArt.SCREENSHOT, CarouselArt.BOX3D, true, GridArt.DEFAULT), r.state.artLayout.value)   // no question, no switch
        assertEquals(CarouselArt.BOX3D, r.state.settings.carouselArt)
        val games = assertIs<Screen.Games>(r.state.screen.value)
        assertEquals(games.entries.first { it.game.fileName == "Tetris.gb" }.game.box2dRef, p.current!!.inUse)
        assertNotNull(p.current!!.inUse)
    }

    /** Steps an already-open context menu to Fetch art / Change art (across tabs when tabbed) and presses A. */
    private fun pickArtMenuItem(state: AppState, kind: ContextKind? = null) {
        val menu = assertNotNull(assertIs<Screen.Games>(state.screen.value).menu)
        val at = menu.items.indexOfFirst { if (kind != null) it.kind == kind else it.kind == ContextKind.FETCH_ART || it.kind == ContextKind.CHANGE_ART }
        assertTrue(at >= 0, "no art item in ${menu.items.map { it.kind }}")
        val tabs = contextMenuTabs(menu.items)
        if (tabs.size > 1) {
            val targetTab = tabs.indexOfFirst { at in it.indices }
            val startTab = tabs.indexOfFirst { menu.index in it.indices }.coerceAtLeast(0)
            repeat((targetTab - startTab + tabs.size) % tabs.size) { state.onButton(NxButton.RIGHT) }
            val inTab = tabs[targetTab].indices
            val startLocal = inTab.indexOf(assertIs<Screen.Games>(state.screen.value).menu!!.index)
            val targetLocal = inTab.indexOf(at)
            repeat((targetLocal - startLocal + inTab.size) % inTab.size) { state.onButton(NxButton.DOWN) }
        } else {
            repeat((at - menu.index + menu.items.size) % menu.items.size) { state.onButton(NxButton.DOWN) }
        }
        state.onButton(NxButton.A)
    }

    /** Opens GB, puts the row on [file] and MENU; the art item the menu offers (none, Fetch art or Change art). */
    private fun Rig.artItem(file: String): ContextKind? {
        state.openConsole("GB")
        state.select(assertIs<Screen.Games>(state.screen.value).entries.indexOfFirst { it.game.fileName == file })
        state.onButton(NxButton.MENU)
        val kinds = assertNotNull(assertIs<Screen.Games>(state.screen.value).menu).items.map { it.kind }
        return kinds.firstOrNull { it == ContextKind.FETCH_ART || it == ContextKind.CHANGE_ART }
    }

    @Test fun fetch_art_for_a_game_without_art_change_art_once_it_has_any() = runTest {
        assertEquals(ContextKind.FETCH_ART, rig().artItem("Tetris.gb"))     // no art at all (its .media root png is not art)
        assertEquals(ContextKind.CHANGE_ART, rig().artItem("Zelda.gb"))     // a box and a background
    }

    @Test fun replace_existing_and_generate_mix_no_longer_bring_fetch_art_back() = runTest {
        val replace = rig(); replace.settings.artReplaceExisting = true
        assertEquals(ContextKind.CHANGE_ART, replace.artItem("Zelda.gb"))
        val mix = rig(); mix.settings.artMix = true
        assertEquals(ContextKind.CHANGE_ART, mix.artItem("Zelda.gb"))      // no mix, yet it has art
    }

    @Test fun no_fetch_art_without_credentials_or_for_excluded_tags() = runTest {
        val r = rig(available = false)
        r.state.openConsole("GB")
        r.state.onButton(NxButton.MENU)
        assertTrue(ContextKind.FETCH_ART !in assertNotNull(assertIs<Screen.Games>(r.state.screen.value).menu).items.map { it.kind })
    }

    @Test fun android_is_an_artwork_console_and_its_fetch_fills_the_console() = runTest {
        val store = FakeArtStore()
        val pgo = InstalledApp("com.nianticlabs.pokemongo/com.unity.Main", "Pokémon GO", game = true)
        val r = rig(apps = listOf(pgo, InstalledApp("com.other/.Main", "Notes")), artStore = store, consoleApps = listOf(pgo.id))
        r.http.on("jeuInfos", Scrape.found("ss" to "https://m/pgo-ss.png", "wheel" to "https://m/pgo-wheel.png"))
        r.http.on("https://m/", Scrape.OK_PNG)
        assertNull(assertNotNull(r.state.androidConsole).games.single().screenshotRef)

        r.state.openArtwork()
        assertEquals(emptyList(), assertIs<Screen.Artwork>(r.state.screen.value).details)
        r.state.pick(ArtworkAction.FETCH_BY_CONSOLE)
        val consoles = assertIs<Screen.ArtworkConsoles>(r.state.screen.value).rows
        assertEquals(listOf("Android" to 1, "Game Boy" to 1, "Game Boy Advance" to 1, "Sega Genesis" to 1), consoles.map { it.name to it.missing })
        r.state.pickRow("Android", consoles.map { it.name })
        advanceUntilIdle()
        val job = assertIs<Screen.ArtworkProgress>(r.state.screen.value).job
        assertEquals(JobPhase.DONE, job.phase)
        assertEquals(listOf("Pokémon GO" to ItemStatus.DONE), job.items.map { it.name to it.status })
        assertEquals(listOf(pgo.id), store.files.keys.toList())
        assertTrue(r.http.calls.none { it.contains("wheel") })

        val shot = ContentRef("file:///art/com.nianticlabs.pokemongo.png")
        assertEquals(shot, assertNotNull(r.state.androidConsole).games.single().screenshotRef)
        r.state.onButton(NxButton.B); r.state.onButton(NxButton.B)   // Progress -> Artwork -> Tools
        val android = assertIs<Screen.Systems>(r.state.screen.value).tabs.flatMap { it.rows }.filterIsInstance<MainRow.System>().map { it.system }.single { it.android }
        assertEquals(shot, android.games.single().screenshotRef)

        r.state.openArtwork()
        assertEquals(4, r.missing())   // the app still lacks a box: this rig keeps no info file to remember ScreenScraper had none
        r.state.pick(ArtworkAction.SETTINGS)
        r.state.openReset()
        // The Android games' stored screenshots count among Screenshots, and go with them.
        confirmReset(r.state, "Screenshots")
        r.state.onButton(NxButton.A)
        advanceUntilIdle()
        assertTrue("Deleted 1 file" in r.notices, "${r.notices}")
        assertIs<Screen.ArtworkReset>(r.state.screen.value)
        assertTrue(store.files.isEmpty())
        assertNull(assertNotNull(r.state.androidConsole).games.single().screenshotRef)   // the tile falls back to the app icon
        r.state.onButton(NxButton.B); r.state.onButton(NxButton.B)
        assertEquals(4, r.missing())   // Zelda's own art stays
    }

    @Test fun an_android_game_gets_fetch_art_and_change_art_with_every_section() = runTest {
        val store = FakeArtStore()
        val tetris = InstalledApp("com.tetris.app/.Main", "Tetris", game = true)
        val r = rig(apps = listOf(tetris), artStore = store, consoleApps = listOf(tetris.id), sgdb = true)
        r.settings.sgdbApiKey = "K"
        r.http.on("jeuInfos", Scrape.found("ss" to "https://m/t-ss.png", "wheel" to "https://m/t-wheel.png", "box-2D" to "https://m/t-box.png"))
        r.http.on("https://m/", Scrape.OK_PNG)
        r.http.on("search/autocomplete/", Scrape.json(SgdbFixtures.autocomplete))
        r.http.on("grids/game/", Scrape.json(SgdbFixtures.grids))
        r.http.on("cdn2.steamgriddb.com", Scrape.OK_PNG)
        fun console() = assertIs<Screen.Systems>(r.state.screen.value).tabs.flatMap { it.rows }.filterIsInstance<MainRow.System>().map { it.system }.single { it.android }
        r.state.openSystem(console())
        r.state.onButton(NxButton.MENU)
        val kinds = assertNotNull(assertIs<Screen.Games>(r.state.screen.value).menu).items.map { it.kind }
        assertEquals(listOf(ContextKind.PIN, ContextKind.RENAME, ContextKind.FETCH_ART), kinds)
        repeat(kinds.indexOf(ContextKind.FETCH_ART)) { r.state.onButton(NxButton.DOWN) }
        r.state.onButton(NxButton.A)
        advanceUntilIdle()
        val p = assertNotNull(r.state.artPanel.value)
        assertEquals(ArtPanelPhase.READY, p.phase)
        assertEquals(listOf(tetris.id), store.files.keys.toList())                          // the fetch wrote the screenshot
        val slots = p.tabs.flatMap { it.tiles }.map { it.option.slot }.toSet()
        assertTrue(setOf(ArtSlot.SCREENSHOT, ArtSlot.BOX_2D, ArtSlot.SQUARE, ArtSlot.LANDSCAPE, ArtSlot.PORTRAIT).all { it in slots }, "$slots")
        assertTrue(ArtSlot.BOX_3D !in slots && ArtSlot.HERO !in slots, "$slots")
        assertTrue(p.tabs.single { it.slot == ArtSlot.LANDSCAPE }.tiles.any { it.option.slot == ArtSlot.LANDSCAPE })
        // The fetch wrote its SteamGridDB kinds to their own slots, and the console shows them as a ROM game's.
        val game = assertNotNull(r.state.androidConsole).games.single()
        assertEquals(ContentRef("file:///art/com.tetris.app.landscape.png"), game.landscapeRef)
        assertEquals(ContentRef("file:///art/com.tetris.app.square.png"), game.squareRef)
        assertEquals(ContentRef("file:///art/com.tetris.app.portrait.png"), game.portraitRef)
        assertFalse(store.heroShot(tetris.id))
        assertNotNull(store.art(tetris.id, ArtSlot.BOX_2D))                                  // its box: ScreenScraper's 2D one
        r.state.artPanelTab(p.tabs.indexOfFirst { it.slot == ArtSlot.BOX_2D })
        r.state.artPanelTap(0)
        advanceUntilIdle()
        assertNotNull(store.art(tetris.id, ArtSlot.BOX_2D))
        assertEquals(ContentRef("file:///art/com.tetris.app.box2d.png"), assertNotNull(r.state.androidConsole).games.single().box2dRef)
    }

    @Test fun android_mix_shows_as_the_consoles_mix_and_counts_as_missing_until_built() = runTest {
        val store = FakeArtStore()
        val pgo = InstalledApp("com.nianticlabs.pokemongo/com.unity.Main", "Pokémon GO", game = true)
        store.files[pgo.id] = byteArrayOf(7); store.others[pgo.id to ArtSlot.BOX_2D] = byteArrayOf(5)
        val r = rig(apps = listOf(pgo), artStore = store, consoleApps = listOf(pgo.id), mixEngine = true)
        r.settings.artMix = true
        assertNull(assertNotNull(r.state.androidConsole).games.single().mixRef)

        r.state.openArtwork()
        r.state.pick(ArtworkAction.FETCH_BY_CONSOLE)
        val consoles = assertIs<Screen.ArtworkConsoles>(r.state.screen.value).rows
        assertEquals(1, consoles.single { it.name == "Android" }.missing)                      // a screenshot, no mix: missing
        r.state.onButton(NxButton.B)
        r.state.pick(ArtworkAction.FETCH_MISSING)
        advanceUntilIdle()
        val job = assertIs<Screen.ArtworkProgress>(r.state.screen.value).job
        assertEquals(ItemStatus.DONE, job.items.single { it.name == pgo.label }.status)
        assertTrue(r.http.calls.none { it.contains("systemeid=63") }, "${r.http.calls}")        // built locally: no lookup
        assertEquals(ContentRef("file:///art/com.nianticlabs.pokemongo.mix.png"), assertNotNull(r.state.androidConsole).games.single().mixRef)
    }

    @Test fun reset_all_deletes_the_android_screenshots_too() = runTest {
        val store = FakeArtStore()
        val pgo = InstalledApp("com.nianticlabs.pokemongo/com.unity.Main", "Pokémon GO", game = true)
        val r = rig(apps = listOf(pgo), artStore = store, consoleApps = listOf(pgo.id))
        r.http.on("jeuInfos", Scrape.found("ss" to "https://m/pgo-ss.png"))   // every missing game matches
        r.http.on("https://m/", Scrape.OK_PNG)
        r.state.openArtwork()
        r.state.pick(ArtworkAction.FETCH_MISSING)
        advanceUntilIdle()
        assertEquals(listOf(pgo.id), store.files.keys.toList())
        r.state.onButton(NxButton.B)

        r.state.pick(ArtworkAction.SETTINGS)
        r.state.openReset()
        confirmReset(r.state)
        r.state.onButton(NxButton.A)
        advanceUntilIdle()
        assertTrue(store.files.isEmpty())
        assertNull(assertNotNull(r.state.androidConsole).games.single().screenshotRef)
        assertTrue("Deleted 4 files" in r.notices, "${r.notices}")   // three ROM games' screenshot (no mix), and the Android screenshot
    }

    @Test fun no_android_artwork_console_when_the_console_has_no_games() = runTest {
        val r = rig(apps = listOf(InstalledApp("g/G", "Game", game = true)), artStore = FakeArtStore())   // detected, never added
        r.state.openArtwork()
        r.state.pick(ArtworkAction.FETCH_BY_CONSOLE)
        assertEquals(listOf("Game Boy", "Game Boy Advance", "Sega Genesis"), assertIs<Screen.ArtworkConsoles>(r.state.screen.value).rows.map { it.name })
    }

    @Test fun detailsLeaveAccountStatusToAccount() {
        // Sign-in, quota and keys are on the Settings page; no counts, no source credit: an idle page has no lines.
        val state = com.nxredux.mobile.scraper.ScrapeState(quota = com.nxredux.mobile.scraper.SsQuota(1234, 20000))
        assertEquals(emptyList(), artworkDetails(true, state))
        assertEquals(listOf("Artwork fetching isn't available in this build."), artworkDetails(false, state))
    }

    @Test fun stoppedSourceNoteShown() {
        val state = com.nxredux.mobile.scraper.ScrapeState(
            JobPhase.RUNNING, List(4) { com.nxredux.mobile.scraper.ScrapeItem("/g$it", "GB", "g$it") },
            notes = mapOf("libretro" to "libretro: monthly limit reached"),
        )
        assertEquals(listOf("libretro: monthly limit reached"), artworkDetails(true, state))
    }

    @Test fun noScreenScraperBuildStillFetches() = runTest {
        val r = rig(available = false, libretro = true)
        val png = HttpResult(200, byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 1))   // libretro keeps only an image answer
        r.http.on("Named_Boxarts", png)
        r.http.on("Named_Snaps", png)
        r.state.openArtwork()
        val page = assertIs<Screen.Artwork>(r.state.screen.value)
        assertEquals(
            listOf(ArtworkAction.FETCH_MISSING, ArtworkAction.FETCH_BY_CONSOLE, ArtworkAction.SETTINGS),
            page.rows.map { it.action },
        )
        r.state.pick(ArtworkAction.SETTINGS)
        assertTrue(assertIs<Screen.ArtworkSettings>(r.state.screen.value).rows.none { it.kind == ArtworkSettingKind.SS_LOGIN || it.kind == ArtworkSettingKind.SS_LOGOUT })
        r.state.onButton(NxButton.B)
        r.state.pick(ArtworkAction.FETCH_BY_CONSOLE)
        r.state.pickRow("Game Boy", assertIs<Screen.ArtworkConsoles>(r.state.screen.value).rows.map { it.name })
        advanceUntilIdle()
        val job = assertIs<Screen.ArtworkProgress>(r.state.screen.value).job
        assertEquals(JobPhase.DONE, job.phase)
        assertEquals(listOf("Done · libretro"), job.items.map { itemStatusText(it.status, it.reason) })
    }

    @Test fun progressReasonNamesSources() {
        assertEquals("Done · ScreenScraper, libretro", itemStatusText(ItemStatus.DONE, "ScreenScraper, libretro"))
        assertEquals("Done · SteamGridDB · no screenshot", itemStatusText(ItemStatus.DONE, "SteamGridDB · no screenshot"))
        assertEquals("Done", itemStatusText(ItemStatus.DONE, null))
        assertEquals("Partial · no screenshot", itemStatusText(ItemStatus.PARTIAL, "no screenshot"))
        assertEquals("Not found", itemStatusText(ItemStatus.NOT_FOUND, "No artwork"))
        assertEquals("ScreenScraper, libretro · no screenshot", com.nxredux.mobile.scraper.ScrapeEngine.doneReason(listOf("ScreenScraper", "libretro"), standInOnly = true))
        assertNull(com.nxredux.mobile.scraper.ScrapeEngine.doneReason(emptyList(), standInOnly = false))
    }

    @Test fun progress_and_notice_texts() {
        assertEquals("Error: timeout", itemStatusText(com.nxredux.mobile.scraper.ItemStatus.ERROR, "timeout"))
        assertEquals("No art found", fetchResultText(com.nxredux.mobile.scraper.FetchResult(com.nxredux.mobile.scraper.ItemStatus.NOT_FOUND)))
        assertEquals("Daily limit", fetchResultText(com.nxredux.mobile.scraper.FetchResult(com.nxredux.mobile.scraper.ItemStatus.ERROR, "Daily limit")))
        val running = com.nxredux.mobile.scraper.ScrapeState(
            JobPhase.RUNNING, List(80) { com.nxredux.mobile.scraper.ScrapeItem("/g$it", "GB", "g$it") },
        )
        assertEquals("0 / 80 · ~2 min left", progressHeader(running))
        assertEquals("1,234 / 20,000", quotaText(com.nxredux.mobile.scraper.SsQuota(1234, 20000)))
        assertEquals("0", groupThousands(0)); assertEquals("999", groupThousands(999)); assertEquals("1,000,000", groupThousands(1_000_000))
    }

    @Test fun the_settings_highlight_stays_on_its_row_when_the_rows_change() = runTest {
        val r = rig(sgdb = true)
        r.settings.sgdbApiKey = "SG"
        r.state.openArtSettings()
        advanceUntilIdle()
        fun rows() = assertIs<Screen.ArtworkSettings>(r.state.screen.value).rows
        fun lit() = rows()[r.state.selection.value.index].kind
        // Removing SteamGridDB's key drops its Remove row: the highlight lands on its key row, not Reset.
        r.state.select(rows().indexOfFirst { it.kind == ArtworkSettingKind.SGDB_REMOVE }); r.state.onButton(NxButton.A)
        assertEquals(ArtworkSettingKind.SGDB_KEY, lit())
        // A row that stays keeps the highlight through a rebuild.
        r.state.select(rows().indexOfFirst { it.kind == ArtworkSettingKind.REPLACE }); r.state.onButton(NxButton.A)
        assertEquals(ArtworkSettingKind.REPLACE, lit())
    }

    @Test fun the_cancel_dialog_closes_when_the_fetch_ends() = runTest {
        val r = rig()
        r.http.latency = 5_000
        r.state.openArtwork()
        r.state.pick(ArtworkAction.FETCH_MISSING)
        r.state.onButton(NxButton.X)
        assertTrue(assertIs<Screen.ArtworkProgress>(r.state.screen.value).confirmCancel)
        advanceUntilIdle()   // the job ends under the dialog
        val done = assertIs<Screen.ArtworkProgress>(r.state.screen.value)
        assertEquals(JobPhase.DONE, done.job.phase)
        assertFalse(done.confirmCancel)
    }

    @Test fun login_is_dimmed_while_art_downloads_and_an_offline_login_is_not_kept() = runTest {
        val r = rig()
        r.http.latency = 5_000
        r.state.openArtwork()
        r.state.pick(ArtworkAction.FETCH_MISSING)
        r.state.onButton(NxButton.B)
        r.state.pick(ArtworkAction.SETTINGS)
        fun page() = assertIs<Screen.ArtworkSettings>(r.state.screen.value)
        fun login() = page().rows.single { it.kind == ArtworkSettingKind.SS_LOGIN }
        assertFalse(login().enabled)
        r.state.select(page().rows.indexOf(login())); r.state.onButton(NxButton.A)
        assertFalse(page().signingIn)   // dimmed: A does nothing
        advanceUntilIdle()
        assertTrue(login().enabled)

        r.http.latency = 0
        r.http.on("ssuserInfos", HttpResult(-1, null))   // no connection
        r.state.onButton(NxButton.A)
        r.state.artworkDraftUser("me"); r.state.artworkDraftPassword("secret")
        r.state.onButton(NxButton.A)
        advanceUntilIdle()
        assertEquals("No connection", r.state.error.value)
        assertEquals("", r.settings.ssUsername); assertNull(r.settings.ssPassword)
        assertTrue(page().rows.any { it.kind == ArtworkSettingKind.SS_LOGIN })
    }

    @Test fun progress_opens_on_the_new_fetch_and_the_stage_lights_progress() = runTest {
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        val settings = Settings()
        val http = FakeHttp()
        val source = FakeRomsSource(dirs = emptyMap())
        val host = OneGameHost()
        val artHost = object : com.nxredux.mobile.scraper.ArtworkHost {
            override suspend fun libraryGames(): List<com.nxredux.mobile.scraper.LibraryGameRef> { delay(100); return host.games }   // a slow library read
            override suspend fun allLibraryGames() = libraryGames()
            override suspend fun applyArt(gamePath: String, art: com.nxredux.mobile.library.ArtRefs) {}
            override suspend fun readPrivate(name: String): String? = null
            override suspend fun writePrivate(name: String, text: String) {}
        }
        val controller = ArtworkController(
            artHost,
            { auth, onArt, onWritten, onAndroidArt, logged, _, _ ->
                ssEngine(http, FakeFitter(), FakeHasher(), source, ContentRef("Home"), auth, { 0L }, { delay(it) }, onArt, onWritten, null, onAndroidArt, emptyList(), logged)
            },
            Credentials(settings, "DEV"), FakeRunner(), scope,
        )
        val screen = kotlinx.coroutines.flow.MutableStateFlow<Screen>(Screen.Loading)
        val selection = kotlinx.coroutines.flow.MutableStateFlow(com.nxredux.mobile.ui.nx.ListSelection(0, 0))
        val screens = ArtworkScreenController(
            scope, screen, selection, kotlinx.coroutines.flow.MutableStateFlow(null), settings, ScreenLoader(scope), controller, host, {},
        )
        scope.launch { controller.state.collect { screens.onState(it) } }
        screens.open(); advanceUntilIdle()
        fun fetchMissing() {
            val page = assertIs<Screen.Artwork>(screen.value)
            selection.value = com.nxredux.mobile.ui.nx.ListSelection(page.rows.indexOfFirst { it.action == ArtworkAction.FETCH_MISSING }, page.rows.size)
            screens.onButton(page, NxButton.A)
        }
        /** The stage's lit word beside the open page, checked to be among its words. */
        fun parentRow(): ArtworkAction {
            val word = assertNotNull(screens.wordOf(screen.value))
            assertTrue(screens.stagePage(screen.value).rows.any { it.action == word })
            return word
        }
        // No job yet: Progress opens starting, with Progress lit beside it (not row 0).
        fetchMissing()
        val starting = assertIs<Screen.ArtworkProgress>(screen.value)
        assertTrue(starting.starting)
        assertTrue(starting.job.items.isEmpty())
        assertEquals("Starting fetch…", progressHeader(starting.job, starting.starting))
        assertEquals(ArtworkAction.PROGRESS, parentRow())
        advanceUntilIdle()
        val first = assertIs<Screen.ArtworkProgress>(screen.value)
        assertFalse(first.starting)
        assertTrue(first.job.phase != JobPhase.IDLE)
        assertEquals(listOf("Tetris"), first.job.items.map { it.name })
        // A finished job: the next fetch never shows the last one's items.
        screens.onButton(first, NxButton.B)
        host.games = host.games + host.games.single().copy(gamePath = "/gb/Zelda.gb", name = "Zelda", fileName = "Zelda.gb")
        fetchMissing()
        val again = assertIs<Screen.ArtworkProgress>(screen.value)
        assertTrue(again.starting); assertTrue(again.job.items.isEmpty())
        assertEquals(ArtworkAction.PROGRESS, parentRow())
        advanceUntilIdle()
        assertEquals(listOf("Tetris", "Zelda"), assertIs<Screen.ArtworkProgress>(screen.value).job.items.map { it.name })
    }

    @Test fun the_stage_words_follow_a_running_fetch() = runTest {
        val r = rig()
        r.http.latency = 5_000
        r.http.on("romnom=Tetris.gb", Scrape.found("ss" to "https://m/t-ss.png", "box-2D" to "https://m/t-box.png"))
        r.http.on("https://m/", Scrape.OK_PNG)
        r.state.openArtwork()
        fun gbMissing() = assertIs<Screen.ArtworkConsoles>(r.state.artworkPreview(ArtworkAction.FETCH_BY_CONSOLE)).rows.first { it.name == "Game Boy" }.missing
        assertEquals(1, gbMissing())
        r.state.pick(ArtworkAction.FETCH_MISSING)
        r.state.onButton(NxButton.B)
        r.state.pick(ArtworkAction.FETCH_BY_CONSOLE)
        val job = assertNotNull(r.state.artworkJob)
        val before = job.value
        fun words() = r.state.artworkStagePage(r.state.screen.value)
        assertTrue(words().rows.any { it.action == ArtworkAction.PROGRESS }, "${words().rows}")   // the words gain Progress
        assertEquals(emptyList(), words().details)                                       // no job line: Progress shows it
        advanceUntilIdle()   // the fetch runs to the end beside Fetch by console
        assertTrue(job.value !== before)   // the stage's key moved on, so its words are drawn again
        assertEquals(emptyList(), words().details)
        // Fetch by console's own counts follow too: Tetris got its art; so does the root's preview of it.
        val consoles = assertIs<Screen.ArtworkConsoles>(r.state.screen.value).rows
        assertEquals(listOf("Game Boy" to 0, "Game Boy Advance" to 1, "Sega Genesis" to 1), consoles.map { it.name to it.missing })
        r.state.onButton(NxButton.B)
        assertEquals(0, gbMissing())
    }

    // The root's preview of Fetch by console counts the library again only when its key moves: the key holds while
    // nothing it counts changed, and moves when a fetch changed a count.
    @Test fun the_consoles_preview_key_moves_when_a_fetch_changes_a_count() = runTest {
        val r = rig()
        r.http.latency = 5_000
        r.http.on("romnom=Tetris.gb", Scrape.found("ss" to "https://m/t-ss.png", "box-2D" to "https://m/t-box.png"))
        r.http.on("https://m/", Scrape.OK_PNG)
        r.state.openArtwork()
        advanceUntilIdle()
        fun gbMissing() = assertIs<Screen.ArtworkConsoles>(r.state.artworkPreview(ArtworkAction.FETCH_BY_CONSOLE)).rows.first { it.name == "Game Boy" }.missing
        val before = r.state.artworkConsolesKey()
        assertEquals(1, gbMissing())
        assertEquals(before, r.state.artworkConsolesKey())
        r.state.pick(ArtworkAction.FETCH_MISSING)
        advanceUntilIdle()
        assertEquals(0, gbMissing())
        assertNotEquals(before, r.state.artworkConsolesKey())
    }

    // --- Optimize images ---

    /** Tetris's logged square and portrait (PNG and JPEG, as fetched before WebP), with a fitter that shrinks them. */
    private fun TestScope.optimizeRig(fitter: WebpFitter = WebpFitter(), onHost: (com.nxredux.mobile.scraper.ArtworkHost) -> Unit = {}): Rig {
        val files = MemoryPrivateFiles()
        files.files[ArtworkController.LOG_FILE] =
            "Roms/Game Boy (GB)/.media/square/Tetris.png\tsteamgriddb\t5\t6\nRoms/Game Boy (GB)/.media/portrait/Tetris.jpg\tsteamgriddb\t5\t7\n"
        return rig(
            files = files, fitter = fitter, onHost = onHost, zeldaShot = false,
            media = mapOf("square/Tetris.png" to WebpFitter.bigPng(1), "portrait/Tetris.jpg" to WebpFitter.bigPng(2)),
        )
    }

    private fun AppState.artSettings() = assertIs<Screen.ArtworkSettings>(screen.value)
    private fun AppState.optimizeRow() = artSettings().rows.single { it.kind == ArtworkSettingKind.OPTIMIZE }
    private fun AppState.selectOptimize() = select(artSettings().rows.indexOfFirst { it.kind == ArtworkSettingKind.OPTIMIZE })
    private fun optimizeHints(row: ArtworkSettingRow) = artworkSettingsHints(row, artworkSettingTouchRow(row), info = false)

    @Test fun optimize_texts_no_longer_say_only_the_apps_art() = runTest {
        val r = optimizeRig()
        r.state.openArtSettings()
        advanceUntilIdle()
        val info = artworkSettingInfo(r.state.optimizeRow()).detail
        assertTrue(info.startsWith("Resize art and save it as WebP."), info)
        assertFalse("downloaded" in info || "added yourself" in info, info)
        assertEquals("1.5 MB. Pictures are resized and saved as WebP.", optimizeConfirmText("1.5 MB"))
    }

    @Test fun optimize_images_is_in_settings_storage_between_clear_and_reset_not_on_the_artwork_page() = runTest {
        val r = optimizeRig()
        r.state.openArtwork()
        assertEquals(
            listOf(ArtworkAction.FETCH_MISSING, ArtworkAction.FETCH_BY_CONSOLE, ArtworkAction.SETTINGS),
            assertIs<Screen.Artwork>(r.state.screen.value).rows.map { it.action },
        )
        r.state.pick(ArtworkAction.SETTINGS)
        val rows = r.state.artSettings().rows
        val storage = rows.indexOfFirst { it.kind == ArtworkSettingKind.SECTION && it.label == "Storage" }
        assertEquals(listOf("Clear unused images", "Optimize images", "Reset artwork"), rows.drop(storage + 1).map { it.label })
        advanceUntilIdle()
        assertEquals("2 B", r.state.optimizeRow().secondary)
        assertTrue(r.state.optimizeRow().enabled)
        assertEquals(listOf(Hint(NxButton.B, "Back"), Hint(NxButton.A, "Select")), optimizeHints(r.state.optimizeRow()))
    }

    @Test fun the_artwork_page_counts_what_optimize_would_convert_only_once_settings_is_previewed() = runTest {
        val r = optimizeRig()
        r.state.openArtwork()
        advanceUntilIdle()
        assertNull(assertIs<Screen.Artwork>(r.state.screen.value).optimize)
        r.state.artworkPreview(ArtworkAction.SETTINGS)
        advanceUntilIdle()
        assertEquals(2, assertIs<Screen.Artwork>(r.state.screen.value).optimize?.files)
    }

    @Test fun optimize_asks_in_a_dialog_on_settings_then_converts_and_reports_what_it_saved() = runTest {
        var host: com.nxredux.mobile.scraper.ArtworkHost? = null
        val r = optimizeRig(onHost = { host = it })
        r.state.openArtSettings()
        advanceUntilIdle()
        r.state.selectOptimize(); r.state.onButton(NxButton.A)
        assertTrue(r.state.artSettings().confirmOptimize)
        assertTrue(r.state.artSettings().dialogOpen)
        assertEquals("Optimize images?", OPTIMIZE_CONFIRM_TITLE)
        assertEquals("2 B. Pictures are resized and saved as WebP.", optimizeConfirmText(r.state.optimizeRow().secondary.orEmpty()))
        r.state.onButton(NxButton.B)                                         // Cancel
        advanceUntilIdle()
        assertFalse(r.state.artSettings().confirmOptimize)
        assertEquals("2 B", r.state.optimizeRow().secondary)
        assertTrue(r.notices.none { it.startsWith("Optimized") })
        r.state.onButton(NxButton.A); r.state.onButton(NxButton.A)       // Optimize
        assertFalse(r.state.artSettings().confirmOptimize)
        advanceUntilIdle()
        assertTrue("Optimized 2 images · saved 56 B" in r.notices, "${r.notices}")
        assertEquals("Nothing to optimize", r.state.optimizeRow().secondary)
        assertFalse(r.state.optimizeRow().enabled)
        r.state.onButton(NxButton.A)
        assertFalse(r.state.artSettings().confirmOptimize)                  // nothing to do: A does nothing
        // The library shows the new files without a rescan.
        val tetris = assertNotNull(host).allLibraryGames().first { it.fileName == "Tetris.gb" }.art
        assertEquals("Home/Roms/Game Boy (GB)/.media/square/Tetris.webp", tetris.square)
        assertEquals("Home/Roms/Game Boy (GB)/.media/portrait/Tetris.webp", tetris.portrait)
    }

    @Test fun optimize_shows_its_progress_on_the_row_and_a_stops_it_after_the_current_image() = runTest {
        val fitter = WebpFitter().apply { wait = 1_000 }
        val r = optimizeRig(fitter)
        r.state.openArtSettings()
        advanceUntilIdle()
        r.state.selectOptimize(); r.state.onButton(NxButton.A); r.state.onButton(NxButton.A)
        runCurrent()
        assertEquals("Optimizing… 0 / 2", r.state.optimizeRow().secondary)
        assertTrue(r.state.optimizeRow().enabled)
        assertEquals(listOf(Hint(NxButton.B, "Back"), Hint(NxButton.A, "Stop")), optimizeHints(r.state.optimizeRow()))
        val seen = ArrayList<String>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            r.state.screen.collect { s ->
                (s as? Screen.ArtworkSettings)?.rows?.single { it.kind == ArtworkSettingKind.OPTIMIZE }?.secondary
                    ?.takeIf { it.startsWith("Optimizing") && seen.lastOrNull() != it }?.let(seen::add)
            }
        }
        advanceTimeBy(500); runCurrent()
        r.state.onButton(NxButton.A)                                         // during the first image
        assertFalse(r.state.optimizeRow().enabled)                          // asked once: dimmed until it stops
        r.state.onButton(NxButton.A)
        assertFalse(r.state.artSettings().confirmOptimize)
        advanceUntilIdle()
        assertEquals(listOf("Optimizing… 0 / 2", "Optimizing… 1 / 2"), seen)
        assertTrue(r.notices.any { it.startsWith("Stopped · optimized 1 image · saved 28 B") }, "${r.notices}")
        assertEquals("1 B", r.state.optimizeRow().secondary)
        assertTrue(r.state.optimizeRow().enabled)
    }

    @Test fun optimize_carries_on_when_settings_is_left() = runTest {
        val fitter = WebpFitter().apply { wait = 1_000 }
        val r = optimizeRig(fitter)
        r.state.openArtSettings()
        advanceUntilIdle()
        r.state.selectOptimize(); r.state.onButton(NxButton.A); r.state.onButton(NxButton.A)
        runCurrent()
        r.state.onButton(NxButton.B)
        assertIs<Screen.Artwork>(r.state.screen.value)
        r.state.pick(ArtworkAction.SETTINGS)
        runCurrent()
        assertTrue(r.state.optimizeRow().secondary.orEmpty().startsWith("Optimizing… "), r.state.optimizeRow().secondary)
        r.state.onButton(NxButton.B)
        advanceUntilIdle()
        assertTrue("Optimized 2 images · saved 56 B" in r.notices, "${r.notices}")
        r.state.pick(ArtworkAction.SETTINGS)
        advanceUntilIdle()
        assertEquals("Nothing to optimize", r.state.optimizeRow().secondary)
    }

    @Test fun nothing_to_optimize_dims_the_row_and_a_does_nothing() = runTest {
        val r = rig(zeldaShot = false)
        r.state.openArtSettings()
        advanceUntilIdle()
        assertEquals("Nothing to optimize", r.state.optimizeRow().secondary)
        assertFalse(r.state.optimizeRow().enabled)
        assertEquals(listOf(Hint(NxButton.B, "Back")), optimizeHints(r.state.optimizeRow()))
        r.state.selectOptimize(); r.state.onButton(NxButton.A)
        assertFalse(r.state.artSettings().confirmOptimize)
        assertEquals("…", optimizeRowText(null, null))                      // still counting
        assertEquals("512 B", optimizeRowText(OptimizePlan(1, 512), null))
        assertEquals("Optimizing… 3 / 7", optimizeRowText(OptimizePlan(7, 512), 3 to 7))
        assertEquals("2 Mix pictures", optimizeRowText(OptimizePlan(2, 0, trims = 2), null))   // only Mixes to trim
        assertEquals("512 B", optimizeRowText(OptimizePlan(3, 512, trims = 2), null))
        assertEquals("2 Mix pictures lose their clear edges.", optimizeConfirmText("2 Mix pictures"))
        assertEquals("1 Mix picture loses its clear edges.", optimizeConfirmText(optimizeRowText(OptimizePlan(1, 0, trims = 1), null)))
    }

    @Test fun optimize_is_dimmed_while_art_is_being_fetched() = runTest {
        val r = optimizeRig()
        r.http.latency = 5_000
        r.http.on("romnom=", Scrape.found("ss" to "https://m/t-ss.png"))
        r.http.on("https://m/", Scrape.OK_PNG)
        r.state.openArtwork()
        r.state.pick(ArtworkAction.FETCH_MISSING)
        runCurrent()
        r.state.onButton(NxButton.B)
        r.state.pick(ArtworkAction.SETTINGS)
        runCurrent()
        val row = r.state.optimizeRow()
        assertEquals("2 B", row.secondary)
        assertFalse(row.enabled)
        assertEquals(RESET_RUNNING_LINE, row.hint)
        assertEquals(RESET_RUNNING_LINE, artworkSettingTouchRow(row).info)
        r.state.selectOptimize(); r.state.onButton(NxButton.A)
        assertFalse(r.state.artSettings().confirmOptimize)
        advanceUntilIdle()                                                   // the fetch ends: it can run
        assertTrue(r.state.optimizeRow().enabled)
        assertNull(r.state.optimizeRow().hint)
    }

    @Test fun optimize_result_texts() {
        assertEquals("Optimized 1 image · saved 2.0 KB", optimizeResultText(OptimizeResult(1, 2048)))
        assertEquals("Optimized 3 images · saved 1.0 MB · 2 skipped", optimizeResultText(OptimizeResult(3, 1_048_576, skipped = 2)))
        assertEquals("No image got smaller", optimizeResultText(OptimizeResult(0, 0)))
        assertEquals("Stopped · optimized 1 image · saved 28 B", optimizeResultText(OptimizeResult(1, 28, stopped = true)))
        assertEquals(RESET_RUNNING_LINE, optimizeResultText(OptimizeResult(0, 0, refused = true)))
    }

    @Test fun optimize_works_in_settings_right_column_on_the_split_stage() = runTest {
        val r = optimizeRig()
        r.state.onSettingsSplit(true)
        r.state.openArtwork()
        advanceUntilIdle()
        // Settings' preview beside the words carries the count.
        val preview = assertIs<Screen.ArtworkSettings>(r.state.artworkPreview(ArtworkAction.SETTINGS))
        assertEquals("2 B", preview.rows.single { it.kind == ArtworkSettingKind.OPTIMIZE }.secondary)
        val at = assertIs<Screen.Artwork>(r.state.screen.value).rows.indexOfFirst { it.action == ArtworkAction.SETTINGS }
        r.state.select(at); r.state.onButton(NxButton.RIGHT)
        r.state.artSettings()
        advanceUntilIdle()
        r.state.selectOptimize(); r.state.onButton(NxButton.A)
        assertTrue(r.state.artSettings().confirmOptimize)
        r.state.onButton(NxButton.B)
        assertFalse(r.state.artSettings().confirmOptimize)
        r.state.onButton(NxButton.LEFT)
        assertEquals(ArtworkAction.SETTINGS, assertIs<Screen.Artwork>(r.state.screen.value).rows[r.state.selection.value.index].action)
    }
}
