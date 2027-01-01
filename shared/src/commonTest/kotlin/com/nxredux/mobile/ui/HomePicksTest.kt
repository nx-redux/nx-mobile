package com.nxredux.mobile.ui

import com.nxredux.mobile.library.GameEntry
import com.nxredux.mobile.library.GameMarks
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
    // Taken out after the day's order is made, so marking one game does not change the other suggestions.
    @Test fun aFinishedGameAndItsOtherCopiesAreLeftOutAndTheRestKeepTheirOrder() {
        val lib = (1..10).map { g("Game $it") } + g("Game 3 (Europe)")
        val done = lib.map { if (it.game.shownName == "Game 3" && "Europe" !in it.game.fileName) it.copy(game = it.game.copy(marks = GameMarks(finished = true))) else it }
        assertEquals(names(picksOf(lib, 7)) - "Game 3", names(picksOf(done, 7)))
    }
    @Test fun theOrderHoldsForTheDay() {
        val lib = (1..30).map { g("Game $it") }
        assertEquals(picksOf(lib, 7), picksOf(lib.shuffled(), 7))
        assertTrue(picksOf(lib, 7) != picksOf(lib, 8))
    }
    @Test fun aKeptPoolFollowsTheTakenGamesAndTheLibraryAndStaysUntilTheNextDaysIsReady() = runTest {
        val lib = listOf(g("Metroid Fusion (USA)"), g("Golden Sun (USA)")); val systems = listOf(gba)
        val cache = HomePicksCache()
        assertEquals(emptyList(), cache.picks(systems, emptySet()))
        cache.prepare(systems, 1, lib, EmptyCoroutineContext)
        assertTrue(cache.ready(systems, 1)); assertTrue(!cache.ready(systems, 2)); assertTrue(!cache.ready(listOf(gba), 1))
        assertEquals(2, cache.picks(systems, emptySet()).size); assertEquals(1, cache.picks(systems, setOf(lib[0].game.path)).size)
        assertEquals(emptyList(), cache.picks(listOf(gba), emptySet()))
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
