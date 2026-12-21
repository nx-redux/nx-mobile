package com.nxredux.mobile.ui

import com.nxredux.mobile.gametime.GameTimeData
import com.nxredux.mobile.gametime.WindowTotals
import com.nxredux.mobile.gametime.GameTotal
import com.nxredux.mobile.library.GameEntry
import com.nxredux.mobile.library.SystemFolder
import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.settings.MenuStyle
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** Every styled main menu tab on List ([AppStateTest]'s settings fixture); a test sets a tab with `LIST_TABS + mapOf(tab to style)`. */
internal val LIST_TABS = mapOf(MenuCategory.HOME to MenuStyle.GRID, MenuCategory.CONSOLES to MenuStyle.LIST, MenuCategory.COLLECTIONS to MenuStyle.LIST, MenuCategory.TOOLS to MenuStyle.LIST)

/** The consoles on the main menu (every tab). */
internal val Screen.Systems.systems: List<SystemFolder> get() = tabs.flatMap { it.rows }.flatMap { (it as? MainRow.System)?.systems.orEmpty() }   // a merged row: each of its systems

/** The main menu on the Tools tab: its tools. */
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
