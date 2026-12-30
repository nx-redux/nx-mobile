package com.nxredux.mobile.ui

import com.nxredux.mobile.library.GameEntry
import com.nxredux.mobile.library.SystemFolder
import com.nxredux.mobile.library.path
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.runner.CoreRegistry
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

class HomePicksTest {
    private val gba = SystemFolder("Game Boy Advance", "GBA", CoreRegistry.forTag("GBA"), emptyList(), null, null, "Game Boy Advance (GBA)", false)
    private fun g(name: String, art: Boolean = false, badge: String? = null, system: SystemFolder = gba) = Listed(
        system, GameEntry(ContentRef("r/$name"), "$name.gba", com.nxredux.mobile.library.Names.plainName(name), folder = ContentRef("f"), sourceId = "home",
            relativeDir = "Roms/${system.tag}", squareRef = ContentRef("a").takeIf { art }, badge = badge),
    )
    private fun names(l: List<Listed>) = l.map { it.game.shownName }

    private fun picksOf(library: List<Listed>, day: Long, taken: Set<String> = emptySet()) = HomePicks(library, day).without(taken)

    @Test fun wellLovedGamesComeFirstAndThoseWithACoverBeforeTheRest() {
        val picks = names(picksOf(listOf(g("Zzz", art = true), g("Metroid Fusion (USA)"), g("Golden Sun (USA)", art = true)), 1))
        assertEquals(listOf("Golden Sun", "Metroid Fusion", "Zzz"), picks)
    }
    @Test fun hacksBetasAndSecondCopiesAreLeftOut() {
        val lib = listOf(g("Metroid Fusion (USA)"), g("Metroid Fusion (Europe)"), g("Kart (Beta)"), g("Mine [T+Eng]"), g("Hacked", badge = "Hack"), g("No core", system = gba.copy(core = null)))
        assertEquals(listOf("Metroid Fusion"), names(picksOf(lib, 1)))
    }
    // No copy of a taken game either: the European one of a played American one.
    @Test fun aTakenGameAndItsOtherCopiesAreLeftOut() {
        val lib = listOf(g("Metroid Fusion (USA)"), g("Metroid Fusion (Europe)", art = true), g("Golden Sun (USA)"), g("Other"))
        assertEquals(listOf("Golden Sun", "Other"), names(picksOf(lib, 1, setOf(lib[0].game.path))))
    }
    @Test fun theOrderHoldsForTheDay() {
        val lib = (1..30).map { g("Game $it") }
        assertEquals(picksOf(lib, 7), picksOf(lib.shuffled(), 7))
        assertTrue(picksOf(lib, 7) != picksOf(lib, 8))
    }
    @Test fun aKeptPoolFollowsTheTakenGamesTheDayAndTheLibrary() = runTest {
        val lib = listOf(g("Metroid Fusion (USA)"), g("Golden Sun (USA)")); val systems = listOf(gba); var built = 0
        val cache = HomePicksCache()
        fun picks(taken: Set<String>, day: Long = 1, of: List<SystemFolder> = systems) = cache.picks(of, day, taken) { built++; lib }.size
        cache.prepare(systems, 1, lib, EmptyCoroutineContext)
        assertEquals(2, picks(emptySet())); assertEquals(1, picks(setOf(lib[0].game.path))); assertEquals(0, built)
        picks(emptySet(), day = 2); assertEquals(1, built)
        picks(emptySet(), day = 2, of = listOf(gba)); assertEquals(2, built)
    }
    @Test fun showOthersTurnsToTheNextOnesAndRound() {
        val lib = (0..4).map { g("$it") }
        assertEquals(listOf("0", "1", "2"), names(picksOnTurn(lib, 0, 3)))
        assertEquals(listOf("3", "4", "0"), names(picksOnTurn(lib, 1, 3)))
        assertEquals(5, picksOnTurn(lib, 9, 6).size)
    }
    @Test fun titlesMatchHoweverASetWritesThem() {
        assertEquals(titleKey("The Legend of Zelda - The Minish Cap"), titleKey("Legend of Zelda, The - The Minish Cap (USA)"))
        assertEquals(titleKey("Pokemon - Emerald Version"), titleKey("Pok\u00E9mon: Emerald Version"))
        assertEquals(titleKey("Kirby & The Amazing Mirror"), titleKey("Kirby and the Amazing Mirror"))
        assertEquals(titleKey("Super Mario Bros."), titleKey("Super Mario Bros"))
    }
    @Test fun everyListedConsoleIsOneOfOurs() {
        for ((tag, titles) in WELL_LOVED) {
            assertEquals(tag, CoreRegistry.consoleTag(tag)); assertTrue(CoreRegistry.consoleOf(tag) != null, tag)
            assertEquals(titles.size, titles.map(::titleKey).toSet().size, "$tag: a title twice")
        }
    }
}
