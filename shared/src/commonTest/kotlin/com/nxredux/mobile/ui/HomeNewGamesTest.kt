package com.nxredux.mobile.ui

import com.nxredux.mobile.library.GameEntry
import com.nxredux.mobile.library.SystemFolder
import com.nxredux.mobile.runner.ContentRef
import kotlin.test.Test
import kotlin.test.assertEquals

class HomeNewGamesTest {
    private val day = 86_400_000L
    private val now = 100 * day
    private val gb = SystemFolder("Game Boy", "GB", null, emptyList(), null, null, "Game Boy (GB)", false)
    private fun g(name: String, seen: Long? = null, system: SystemFolder = gb) =
        Listed(system, GameEntry(ContentRef("r/$name"), "$name.gb", name, folder = ContentRef("f"), sourceId = "home", relativeDir = "Roms/Game Boy (GB)", firstSeen = seen))
    private fun names(vararg lib: Listed) = homeNewGames(lib.toList(), now).map { it.shown }

    @Test fun newIsLast30DaysNewestFirst() =
        assertEquals(listOf("C", "B", "D", "A"), names(g("Old", now - 31 * day), g("A", now - 2 * day), g("D", now - day), g("B", now - day), g("C", now), g("Null")))

    // A file dated in the future (a wrong clock, a copied file) is not New.
    @Test fun aFutureDateIsNotNew() = assertEquals(listOf("Today"), names(g("Future", now + day), g("Today", now)))

    @Test fun unassignedAndAndroidAreLeftOut() = assertEquals(emptyList(), names(
        g("X", now, SystemFolder("Unassigned", "", null, emptyList(), null, null, "", true)), g("Y", now, SystemFolder("Android", "", null, emptyList(), android = true)),
    ))

    @Test fun theKeptGamesHoldForTheLibraryAndTheDay() {
        var reads = 0
        val cache = HomeNewCache()
        val systems = listOf(gb)
        fun games(of: List<SystemFolder> = systems, at: Long = now, d: Long = now) = cache.games(of, at, d) { reads++; listOf(g("A", now - day)) }.size
        assertEquals(1, games()); assertEquals(1, games(at = now + 1000)); assertEquals(1, reads)
        games(of = listOf(gb)); assertEquals(2, reads)        // a new library
        assertEquals(0, games(at = now + 40 * day, d = now + 40 * day)); assertEquals(3, reads)
        cache.clear(); games(); assertEquals(4, reads)
    }
}
