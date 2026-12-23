package com.nxredux.mobile.ui

import com.nxredux.mobile.achievements.RaGamesCache
import com.nxredux.mobile.library.GameEntry
import com.nxredux.mobile.library.SystemFolder
import com.nxredux.mobile.library.path
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.scraper.StoredGameInfo
import com.nxredux.mobile.settings.FakeAppSettings
import com.nxredux.mobile.storage.MemoryPrivateFiles
import com.nxredux.mobile.ui.components.ListSelection
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * Signed out, the open Details panel following the selection onto a game whose stored details the menus have not read
 * yet: it reads them before deciding, keeping the panel as it is meanwhile.
 */
class RaPanelUnreadDetailsTest {
    private val gb = SystemFolder("Game Boy", "GB", null, emptyList())
    private fun game(name: String) = Listed(
        gb, GameEntry(ContentRef("Home/Roms/$name"), name, name, folder = ContentRef("Home/Roms"), sourceId = "home", relativeDir = "Roms"),
    )

    private val a = game("A.gb")   // details already in memory: the panel opens on it
    private val b = game("B.gb")
    private val c = game("C.gb")
    private val entries = listOf(a, b, c)
    private val facts = StoredGameInfo(synopsis = "Blocks fall.", genre = "Puzzle", year = null, publisher = null, lang = null, ssId = null, fetchedAt = 0)

    private class Rig(val ra: RaScreenController, val selection: MutableStateFlow<ListSelection>, val reads: MutableMap<String, CompletableDeferred<StoredGameInfo?>>)

    private fun TestScope.rig(): Rig {
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        val settings = FakeAppSettings(ContentRef("Home")).apply { raUsername = "me"; raToken = null }   // signed out, the name kept
        val screen = MutableStateFlow<Screen>(Screen.Games(ListSource.Console(gb), entries))
        val selection = MutableStateFlow(ListSelection(0, entries.size))
        val reads = HashMap<String, CompletableDeferred<StoredGameInfo?>>()
        val ra = RaScreenController(
            scope, screen, selection, MutableStateFlow(null), settings, ScreenLoader(scope), null,
            RaGamesCache(MemoryPrivateFiles(), scope, UnconfinedTestDispatcher(testScheduler)), {},
            host = object : RaScreenHost {
                override fun showNotice(text: String) {}
                override fun showTools() {}
                override fun openSelected() {}
                override fun refreshResume() {}
                override fun refreshGameInfo() {}
                override fun raSignedIn() = false
                override fun libraryIndex() = null
                override fun openPicker(title: String, labels: List<String>, current: Int, apply: (Int) -> Unit) {}
                override fun storedGameInfo(path: String) = facts.takeIf { path == a.game.path }
                override suspend fun readStoredGameInfo(entry: Listed) = CompletableDeferred<StoredGameInfo?>().also { reads[entry.game.path] = it }.await()
                override fun dualMenu() = false
                override fun gameInfo(path: String): GameInfo? = null
            },
        )
        ra.openRaPanel()
        assertEquals(a.game.path, assertNotNull(ra.raPanel.value).path)
        return Rig(ra, selection, reads)
    }

    private fun Rig.select(i: Int) { selection.value = ListSelection(i, entries.size); ra.followRaPanel() }

    @Test fun anUnreadGameWithDetailsShowsThemOnceRead() = runTest {
        val r = rig()
        r.select(1)
        assertEquals(a.game.path, r.ra.raPanel.value?.path)   // as it was while B's details are read
        r.reads.getValue(b.game.path).complete(facts)
        val p = assertNotNull(r.ra.raPanel.value)
        assertEquals(b.game.path, p.path)
        assertEquals(listOf(PanelTab.DETAILS), panelTabs(p))
        assertEquals(RaPanelContent.NoData, p.content)
    }

    @Test fun anUnreadGameWithoutDetailsClosesThePanelOnceRead() = runTest {
        val r = rig()
        r.select(1)
        assertNotNull(r.ra.raPanel.value)
        r.reads.getValue(b.game.path).complete(null)
        assertNull(r.ra.raPanel.value)
    }

    @Test fun aReadTheSelectionMovedOnFromChangesNothing() = runTest {
        val r = rig()
        r.select(1)
        r.select(2)                                            // on to C before B's read lands
        r.reads.getValue(b.game.path).complete(null)          // B has none, but the panel follows C now: no close
        assertEquals(a.game.path, r.ra.raPanel.value?.path)
        r.reads.getValue(c.game.path).complete(facts)
        assertEquals(c.game.path, r.ra.raPanel.value?.path)
        r.select(1)
        r.select(0)                                            // back on A (details in memory) before B's read lands
        assertEquals(a.game.path, r.ra.raPanel.value?.path)
        r.reads.getValue(b.game.path).complete(facts)          // B has details, but the selection left it
        assertEquals(a.game.path, r.ra.raPanel.value?.path)
    }
}
