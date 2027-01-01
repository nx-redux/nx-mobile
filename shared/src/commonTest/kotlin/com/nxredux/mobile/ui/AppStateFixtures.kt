package com.nxredux.mobile.ui

import com.nxredux.mobile.library.GameMarks
import com.nxredux.mobile.achievements.FakeRaHasher
import com.nxredux.mobile.achievements.FakeRaHttp
import com.nxredux.mobile.achievements.FakeRaStore
import com.nxredux.mobile.achievements.RaController
import com.nxredux.mobile.gametime.GameTimeData
import com.nxredux.mobile.gametime.WindowTotals
import com.nxredux.mobile.gametime.GameTotal
import com.nxredux.mobile.library.Entry
import com.nxredux.mobile.library.GameEntry
import com.nxredux.mobile.library.RomsSource
import com.nxredux.mobile.library.SystemFolder
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.gpudriver.GpuDriver
import com.nxredux.mobile.gpudriver.GpuDriverStore
import com.nxredux.mobile.gpudriver.PackageCheck
import com.nxredux.mobile.storage.Recent
import com.nxredux.mobile.storage.ResumeInfo
import com.nxredux.mobile.storage.Shortcut
import com.nxredux.mobile.storage.UserDataStore
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.CompletableDeferred

/** Every styled main menu tab on List ([AppStateRig.MemorySettings]); a test sets a tab with `LIST_TABS + mapOf(tab to style)`. */
internal val LIST_TABS = mapOf(MenuCategory.HOME to MenuStyle.GRID, MenuCategory.CONSOLES to MenuStyle.LIST, MenuCategory.COLLECTIONS to MenuStyle.LIST, MenuCategory.TOOLS to MenuStyle.LIST)

/** Settings → Emulation → GPU driver's platform side: [drivers] installed, [reason] its unavailableReason, [next] what Add driver's pick gives. */
internal class FakeGpuDrivers(var drivers: List<GpuDriver> = emptyList(), var reason: String? = null) : GpuDriverStore {
    var next: PackageCheck? = null
    val removed = ArrayList<String>()
    override fun unavailableReason(): String? = reason
    override fun installed(): List<GpuDriver> = drivers
    override suspend fun add(): PackageCheck? = next.also { r -> if (r is PackageCheck.Ok) drivers = (drivers + r.driver).sortedBy { it.name.lowercase() } }
    override fun remove(id: String) { removed += id; drivers = drivers.filter { it.id != id } }
}

internal open class FakeUserData(
    var recents: List<Recent> = emptyList(),
    val resumable: Map<Pair<String, String>, ResumeInfo> = emptyMap(),
    var pins: List<Shortcut> = emptyList(),
    var hidden: List<String> = emptyList(),
    var failWrites: Boolean = false,
    var marks: Map<String, GameMarks> = emptyMap(),
) : UserDataStore {
    override suspend fun readMarks() = marks
    override suspend fun writeMarks(marks: Map<String, GameMarks>): Boolean { if (failWrites) return false; this.marks = marks; return true }
    override suspend fun readRecents() = recents
    override suspend fun writeRecents(list: List<Recent>) { recents = list }
    override suspend fun readPins() = pins
    override suspend fun writePins(list: List<Shortcut>): Boolean { if (failWrites) return false; pins = list; return true }
    override suspend fun readHidden() = hidden
    override suspend fun writeHidden(list: List<String>): Boolean { if (failWrites) return false; hidden = list; return true }
    override suspend fun resumeInfo(tag: String, fileName: String) = resumable[tag to fileName] ?: ResumeInfo.NONE
    override suspend fun hiddenStateShot(tag: String, fileName: String) =
        resumable[tag to fileName]?.takeIf { it.slot == 9 }?.let { "file:///$fileName.9.png" }
}

/** readRecents suspends, so input can arrive while the switcher / a launch is still loading. */
internal class SlowUserData(
    var recents: List<Recent> = emptyList(),
    val resumable: Map<Pair<String, String>, ResumeInfo> = emptyMap(),
) : UserDataStore {
    var reads = 0
    override suspend fun readRecents(): List<Recent> { reads++; delay(100); return recents }
    override suspend fun writeRecents(list: List<Recent>) { recents = list }
    override suspend fun readPins(): List<Shortcut> = emptyList()
    override suspend fun writePins(list: List<Shortcut>) = true
    override suspend fun readHidden(): List<String> = emptyList()
    override suspend fun writeHidden(list: List<String>) = true
    override suspend fun resumeInfo(tag: String, fileName: String) = resumable[tag to fileName] ?: ResumeInfo.NONE
}

/**
 * [src] with "sd/Loose" and "Home" on removable cards: an unmounted card lists as the provider answers for it (no
 * root row, so "Folder no longer exists", as for a deleted folder) and reports itself offline. [looseLag] /
 * [homeLag]: that many more listings fail the same way once mounted (the provider's roots lag the mount) while the
 * card no longer reports offline. [hold]: isOffline waits for it (a slow platform check).
 */
internal class CardSource(private val src: RomsSource, var looseMounted: Boolean = true, var homeMounted: Boolean = true) : RomsSource by src {
    var looseLag = 0
    var homeLag = 0
    var hold: CompletableDeferred<Unit>? = null
    private fun loose(ref: ContentRef) = ref.value.startsWith("sd/Loose")
    private fun home(ref: ContentRef) = ref.value.startsWith("Home")
    private fun out(ref: ContentRef) = (!looseMounted && loose(ref)) || (!homeMounted && home(ref))
    private fun lagging(ref: ContentRef) = (loose(ref) && looseLag > 0) || (home(ref) && homeLag > 0)
    override suspend fun listChildren(dir: ContentRef): List<Entry> {
        if (out(dir)) throw IllegalArgumentException("Folder no longer exists")
        if (lagging(dir)) {
            if (loose(dir)) looseLag-- else homeLag--
            throw IllegalArgumentException("Folder no longer exists")
        }
        return src.listChildren(dir)
    }
    override suspend fun child(dir: ContentRef, name: String): Entry? = if (out(dir) || lagging(dir)) null else src.child(dir, name)
    override suspend fun isOffline(tree: ContentRef): Boolean { hold?.await(); return out(tree) }
}

/** A source whose listings wait on [gate] while [hold] is set: a rescan held mid-scan. */
internal class HeldSource(private val inner: RomsSource) : RomsSource by inner {
    var hold = false
    val gate = CompletableDeferred<Unit>()
    override suspend fun listChildren(dir: ContentRef): List<Entry> { if (hold) gate.await(); return inner.listChildren(dir) }
}

internal class RaFixture(val state: AppState, val store: FakeRaStore, val http: FakeRaHttp, val controller: RaController, val hasher: FakeRaHasher = FakeRaHasher())

/** Game time answering the stats reads from [window] and [paths]; [gate] holds each window read until completed. */
internal class HomeGameTime(var window: WindowTotals = WindowTotals(0L, null), var paths: Set<String> = emptySet()) : GameTimeData by NoGameTime {
    var windowCalls = 0
    val windows = ArrayList<Pair<Long, Long>>()
    var gate: CompletableDeferred<Unit>? = null
    override suspend fun window(sinceMs: Long, nowMs: Long): WindowTotals { windowCalls++; windows += sinceMs to nowMs; gate?.await(); return window }
    /** The Game Tracker page opened from a Home pin reads its list: empty, so the page loads without an error. */
    override suspend fun totals(): List<GameTotal> = emptyList()
    override suspend fun playedPaths(sinceMs: Long, nowMs: Long): Set<String> = paths
}

/** The consoles on the main menu (every tab). */
internal val Screen.Systems.systems: List<SystemFolder> get() = tabs.flatMap { it.rows }.flatMap { (it as? MainRow.System)?.systems.orEmpty() }   // a merged row: each of its systems

/** The main menu on the Apps tab: its tools. */
internal fun Screen.toolRows(): List<ToolRow> =
    assertIs<Screen.Systems>(this).also { assertEquals(MenuCategory.TOOLS, it.category) }.rows.map { (it as MainRow.Tool).row }

/** The main menu on the Collections tab: its names. */
internal fun Screen.collectionNames(): List<String> =
    assertIs<Screen.Systems>(this).also { assertEquals(MenuCategory.COLLECTIONS, it.category) }.rows.map { (it as MainRow.Collection).name }

/** On the main menu: shows the Consoles tab (a tap on it). */
internal fun AppState.onConsoles() {
    selectTab(assertIs<Screen.Systems>(screen.value).tabs.indexOfFirst { it.category == MenuCategory.CONSOLES })
    assertEquals(MenuCategory.CONSOLES, assertIs<Screen.Systems>(screen.value).category)
}

/** On the main menu: shows the Collections tab (a tap on it) and returns its names. */
internal fun AppState.openCollectionsTab(): List<String> {
    selectTab(assertIs<Screen.Systems>(screen.value).tabs.indexOfFirst { it.category == MenuCategory.COLLECTIONS })
    return screen.value.collectionNames()
}
internal val Screen.Games.games: List<GameEntry> get() = entries.map { it.game }
internal val Screen.Games.system: SystemFolder get() = (source as ListSource.Console).system

/** Game time that only answers the reads the menu makes (empty); every other call is a test bug. */
internal object NoGameTime : GameTimeData {
    override suspend fun totals(): List<GameTotal> = error("unused")
    override suspend fun grandTotal(): Long = error("unused")
    override suspend fun members(target: Long): List<GameTotal> = error("unused")
    override suspend fun sessions(target: Long): com.nxredux.mobile.gametime.GameSessions = error("unused")
    override suspend fun mergeCandidates(target: Long): List<GameTotal> = error("unused")
    override suspend fun merge(from: Long, into: Long, name: String): Unit = error("unused")
    override suspend fun unmerge(gameId: Long): Unit = error("unused")
    override suspend fun delete(target: Long): Unit = error("unused")
    override suspend fun byPath(): Map<String, GameTotal> = emptyMap()
    override suspend fun window(sinceMs: Long, nowMs: Long): WindowTotals = WindowTotals(0L, null)
    override suspend fun playedPaths(sinceMs: Long, nowMs: Long): Set<String> = emptySet()
    override suspend fun renamePaths(map: Map<String, String>): Unit = error("unused")
}
