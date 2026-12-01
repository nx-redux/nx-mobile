package com.nxredux.mobile.ui

import com.nxredux.mobile.achievements.FakeRaStore
import com.nxredux.mobile.achievements.RaController
import com.nxredux.mobile.achievements.RaGamesCache
import com.nxredux.mobile.achievements.RaPaths
import com.nxredux.mobile.achievements.fakePlatform
import com.nxredux.mobile.achievements.setsJson
import com.nxredux.mobile.library.GameEntry
import com.nxredux.mobile.library.IndexedGame
import com.nxredux.mobile.library.IndexedSystem
import com.nxredux.mobile.library.LibraryIndex
import com.nxredux.mobile.library.SystemFolder
import com.nxredux.mobile.library.path
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.scraper.StoredGameInfo
import com.nxredux.mobile.settings.FakeAppSettings
import com.nxredux.mobile.storage.MemoryPrivateFiles
import com.nxredux.mobile.ui.nx.ListSelection
import com.nxredux.mobile.ui.nx.NxButton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** The Details panel's tab as the controller carries it from game to game along a list. */
class RaPanelTabsControllerTest {
    private val gb = SystemFolder("Game Boy", "GB", null, emptyList())
    private val noRa = SystemFolder("Other", "XYZ", null, emptyList())   // a console RetroAchievements lacks

    private fun game(system: SystemFolder, name: String) = Listed(
        system, GameEntry(ContentRef("Home/Roms/$name"), name, name, folder = ContentRef("Home/Roms"), sourceId = "home", relativeDir = "Roms"),
    )

    // B1 and B2: details and a set (both tabs); D: details on a console without RetroAchievements (Details alone).
    private val b1 = game(gb, "B1.gb")
    private val d = game(noRa, "D.xyz")
    private val b2 = game(gb, "B2.gb")
    private val entries = listOf(b1, d, b2)

    @Test fun aDetailsOnlyGameInBetweenLeavesTheChosenTab() = runTest {
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        val settings = FakeAppSettings(ContentRef("Home")).apply { raUsername = "me"; raToken = "t"; menuInfoAchievements = false }
        val store = FakeRaStore()
        val index = LibraryIndex(2, "home", emptyList(), emptyMap(), listOf(IndexedSystem("XYZ", "Other", games = listOf(IndexedGame("home", "Roms", "D.xyz", "r", "f", "D")))))
        val ra = RaController(fakePlatform(store), settings, { index }, scope, now = { 0L })
        val screen = MutableStateFlow<Screen>(Screen.Games(ListSource.Console(gb), entries))
        val selection = MutableStateFlow(ListSelection(0, entries.size))
        val info = StoredGameInfo(synopsis = "Blocks fall.", genre = "Puzzle", year = null, publisher = null, lang = null, ssId = null, fetchedAt = 0)
        val c = RaScreenController(
            scope, screen, selection, MutableStateFlow(null), settings, ScreenLoader(scope), ra,
            RaGamesCache(MemoryPrivateFiles(), scope, UnconfinedTestDispatcher(testScheduler)), {},
            host = object : RaScreenHost {
                override fun showNotice(text: String) {}
                override fun showTools() {}
                override fun openSelected() {}
                override fun refreshResume() {}
                override fun refreshGameInfo() {}
                override fun raSignedIn() = true
                override fun libraryIndex() = index
                override fun openPicker(title: String, labels: List<String>, current: Int, apply: (Int) -> Unit) {}
                override fun storedGameInfo(path: String) = info
                override suspend fun readStoredGameInfo(entry: Listed) = info
                override fun dualMenu() = false
                override fun gameInfo(path: String): GameInfo? = null
            },
        )
        for ((n, e) in listOf(b1, b2).withIndex()) {
            val hash = "${'a' + n}".repeat(32)
            store.put(RaPaths.sets(hash), setsJson(n + 1, achievements = """{"ID":1,"Title":"First","Points":5,"BadgeName":"1"}"""))
            c.raHashes += e.game.path to hash
        }
        fun step(to: Int): RaPanel { selection.value = ListSelection(to, entries.size); c.followRaPanel(); return c.raPanel.value!! }

        // Nothing chosen: every game opens on Details, whatever Layouts → Game info leads with.
        c.openRaPanel()
        assertEquals(PanelTab.DETAILS, c.raPanel.value?.tab)
        assertEquals(PanelTab.DETAILS, step(1).tab)
        assertEquals(PanelTab.DETAILS, step(2).tab)
        // R1 to Achievements on B2: through D, then B1, Achievements again.
        c.onRaPanelButton(c.raPanel.value!!, NxButton.R1)
        assertEquals(PanelTab.ACHIEVEMENTS, c.raPanel.value?.tab)
        assertEquals(PanelTab.DETAILS, step(1).tab)
        assertEquals(PanelTab.ACHIEVEMENTS, step(0).tab)
        // A tap on Details: D, then B2, keep it.
        c.selectRaPanelTab(PanelTab.DETAILS)
        assertEquals(PanelTab.DETAILS, step(1).tab)
        assertEquals(PanelTab.DETAILS, step(2).tab)
    }
}
