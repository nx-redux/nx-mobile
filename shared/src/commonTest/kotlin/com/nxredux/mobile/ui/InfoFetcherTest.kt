package com.nxredux.mobile.ui

import com.nxredux.mobile.gametime.FixedOffsetCalendar
import com.nxredux.mobile.scraper.ArtChain
import com.nxredux.mobile.scraper.ArtSlot
import com.nxredux.mobile.scraper.GameInfoFiles
import com.nxredux.mobile.scraper.GameInfoStore
import com.nxredux.mobile.scraper.GameMatch
import com.nxredux.mobile.scraper.InfoResult
import com.nxredux.mobile.scraper.JobPause
import com.nxredux.mobile.scraper.LibraryGameRef
import com.nxredux.mobile.scraper.QuietArt
import com.nxredux.mobile.scraper.Scrape
import com.nxredux.mobile.scraper.ScreenScraperSource
import com.nxredux.mobile.scraper.SourceId
import com.nxredux.mobile.scraper.SourceStop
import com.nxredux.mobile.scraper.SsGameInfo
import com.nxredux.mobile.scraper.SsQuota
import com.nxredux.mobile.scraper.StoredGameInfo
import com.nxredux.mobile.scraper.put
import com.nxredux.mobile.storage.MemoryPrivateFiles
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class InfoFetcherTest {
    private class MemoryInfoFiles : GameInfoFiles {
        val texts = HashMap<String, String>()
        var writable = true
        override fun path(ref: LibraryGameRef) = "info/${ref.gamePath}"
        override suspend fun read(ref: LibraryGameRef) = texts[path(ref)]
        override suspend fun write(ref: LibraryGameRef, text: String): Boolean { if (writable) texts[path(ref)] = text; return writable }
    }

    private class Rig(scope: TestScope) {
        val files = MemoryInfoFiles()
        val store = GameInfoStore(files, MemoryPrivateFiles(), StandardTestDispatcher(scope.testScheduler))
        val asked = mutableListOf<String>()
        var answer: suspend (LibraryGameRef) -> InfoResult? = { InfoResult.Found(SsGameInfo("Blocks fall.", null, "1989", null, "en"), "42") }
        var enabled = true
        var runActive = false
        /** The last quota read and when; null: none. */
        var quota: Pair<SsQuota, Long>? = null
        /** Epoch millis: 10:00 on day 0 of a UTC calendar, plus virtual time. */
        var base = 10 * HOUR
        val now = { base + scope.testScheduler.currentTime }
        val fetched = mutableListOf<String>()
        /** The games without their art (the art run's rule); none by default. */
        val artless = HashSet<String>()
        val artAsked = mutableListOf<String>()
        /** The quiet art run: by default it stores the info its lookup brings, as the engine does, and finishes. */
        var artAnswer: suspend (LibraryGameRef) -> QuietArt = { ref -> store.put(ref, StoredGameInfo("Blocks fall.", null, "1989", null, "en", "42", 1L)); QuietArt.DONE }
        val fetcher = InfoFetcher(
            CoroutineScope(StandardTestDispatcher(scope.testScheduler)), store,
            lookup = { ref -> asked += ref.gamePath; answer(ref) },
            wantsArt = { ref, _ -> ref.gamePath in artless },
            fetchArt = { ref, _ -> artAsked += ref.gamePath; artAnswer(ref) },
            enabled = { enabled }, runActive = { runActive }, quotaRead = { quota }, now = now,
            calendar = FixedOffsetCalendar(),
        ).also { f -> scope.backgroundScope.launch(StandardTestDispatcher(scope.testScheduler)) { f.fetched.collect { fetched += it } } }
    }

    private fun game(i: Int) = Scrape.homeGame("Game$i.gb")

    @Test fun only_a_game_rested_on_is_fetched() = runTest {
        val rig = Rig(this)
        for (i in 0 until 20) { rig.fetcher.follow(game(i)); advanceTimeBy(100) }
        advanceUntilIdle()
        assertEquals(listOf(game(19).gamePath), rig.asked)
    }

    @Test fun one_lookup_at_a_time() = runTest {
        val rig = Rig(this)
        var inFlight = 0
        var most = 0
        rig.answer = { inFlight++; most = maxOf(most, inFlight); delay(2_000); inFlight--; InfoResult.Missing }
        rig.fetcher.follow(game(1)); advanceTimeBy(700)   // its lookup starts
        rig.fetcher.follow(game(2)); advanceTimeBy(700)   // rested on while the first is still asking
        advanceUntilIdle()
        assertEquals(listOf(game(1).gamePath, game(2).gamePath), rig.asked)
        assertEquals(1, most)
    }

    @Test fun skipped_while_a_run_is_active() = runTest {
        val rig = Rig(this)
        rig.runActive = true
        rig.fetcher.follow(game(1)); advanceUntilIdle()
        assertTrue(rig.asked.isEmpty())
        rig.runActive = false
        rig.fetcher.follow(game(1)); advanceUntilIdle()   // highlighted again after the run
        assertEquals(listOf(game(1).gamePath), rig.asked)
    }

    @Test fun quota_exhausted_stops_until_the_next_day() = runTest {
        val rig = Rig(this)
        rig.answer = { throw SourceStop(ScreenScraperSource.DAILY_LIMIT) }
        rig.fetcher.follow(game(1)); advanceUntilIdle()
        assertEquals(1, rig.asked.size)
        rig.answer = { InfoResult.Missing }
        rig.base += 13 * HOUR   // 23:00, same day
        rig.fetcher.follow(game(2)); advanceUntilIdle()
        assertEquals(1, rig.asked.size)
        rig.base += HOUR + 1    // just past midnight
        rig.fetcher.follow(game(2)); advanceUntilIdle()
        assertEquals(2, rig.asked.size)

        // A quota read today already at its limit stops it the same way, without asking.
        val other = Rig(this)
        other.quota = SsQuota(20_000, 20_000) to other.now()
        other.fetcher.follow(game(1)); advanceUntilIdle()
        assertTrue(other.asked.isEmpty())
        other.base += 14 * HOUR + 1   // past midnight: yesterday's reading no longer stops it
        other.fetcher.follow(game(1)); advanceUntilIdle()
        assertEquals(1, other.asked.size)
        other.fetcher.follow(game(2)); advanceUntilIdle()
        assertEquals(2, other.asked.size)   // nor re-arms the stop on the next game
    }

    @Test fun unavailable_waits_a_pause_and_refusals_a_day() = runTest {
        val rig = Rig(this)
        rig.answer = { throw SourceStop(ScreenScraperSource.UNAVAILABLE) }
        rig.fetcher.follow(game(1)); advanceUntilIdle()
        rig.answer = { InfoResult.Missing }
        rig.fetcher.follow(game(1)); advanceUntilIdle()
        assertEquals(1, rig.asked.size)
        rig.base += InfoFetcher.RETRY_MS
        rig.fetcher.follow(game(1)); advanceUntilIdle()
        assertEquals(2, rig.asked.size)
        // A refusal that stays (this build refused) waits for the next day, as the daily limit does.
        rig.answer = { throw SourceStop(ScreenScraperSource.BUILD_REFUSED) }
        rig.fetcher.follow(game(2)); advanceUntilIdle()
        rig.answer = { InfoResult.Missing }
        rig.base += InfoFetcher.RETRY_MS
        rig.fetcher.follow(game(3)); advanceUntilIdle()
        assertEquals(3, rig.asked.size)
        rig.base += 14 * HOUR
        rig.fetcher.follow(game(3)); advanceUntilIdle()
        assertEquals(4, rig.asked.size)
    }

    // Found info that can't be written (a read-only folder) is not asked again for each highlight.
    @Test fun unstorable_info_is_not_asked_again() = runTest {
        val rig = Rig(this)
        rig.files.writable = false
        rig.fetcher.follow(game(1)); advanceUntilIdle()
        rig.fetcher.follow(null); rig.fetcher.follow(game(1)); advanceUntilIdle()
        assertEquals(1, rig.asked.size)
        assertTrue(rig.fetched.isEmpty())
    }

    @Test fun failed_lookups_are_not_misses_and_retry_after_a_pause() = runTest {
        for (fail in listOf<suspend (LibraryGameRef) -> InfoResult?>({ InfoResult.Failed }, { throw JobPause("No connection") })) {
            val rig = Rig(this)
            rig.answer = fail
            rig.fetcher.follow(game(1)); advanceUntilIdle()
            assertTrue(!rig.store.isMiss(game(1).gamePath))
            rig.answer = { InfoResult.Missing }
            rig.fetcher.follow(game(1)); advanceUntilIdle()
            assertEquals(1, rig.asked.size)   // paused
            rig.base += InfoFetcher.RETRY_MS
            rig.fetcher.follow(game(1)); advanceUntilIdle()
            assertEquals(2, rig.asked.size)
            assertTrue(rig.store.isMiss(game(1).gamePath))
            rig.fetcher.follow(game(1)); advanceUntilIdle()
            assertEquals(2, rig.asked.size)   // a miss is not asked again
        }
    }

    @Test fun disabled_setting_never_fetches() = runTest {
        val rig = Rig(this)
        rig.enabled = false
        rig.fetcher.follow(game(1)); advanceUntilIdle()
        assertTrue(rig.asked.isEmpty())
        // Turned off during the rest: still nothing.
        rig.enabled = true
        rig.fetcher.follow(game(1)); advanceTimeBy(150); rig.enabled = false; advanceUntilIdle()
        assertTrue(rig.asked.isEmpty())
    }

    @Test fun found_info_is_stored_and_announced() = runTest {
        val rig = Rig(this)
        rig.fetcher.follow(game(1)); advanceUntilIdle()
        assertEquals("Blocks fall.", rig.store.read(game(1))?.synopsis)
        assertEquals("42", rig.store.read(game(1))?.ssId)
        assertEquals(10 * HOUR + InfoFetcher.DEFAULT_REST_MS, rig.store.read(game(1))?.fetchedAt)   // stored when the rest ended
        assertEquals(listOf(game(1).gamePath), rig.fetched)
        rig.fetcher.follow(game(1)); advanceUntilIdle()
        assertEquals(1, rig.asked.size)   // stored: not asked again
    }

    @Test fun an_ids_only_file_is_still_fetched_and_keeps_its_ids() = runTest {
        val rig = Rig(this)
        rig.store.updateMatch(game(1)) { it.picked(SourceId.SGDB, "7") }
        rig.fetcher.follow(game(1)); advanceUntilIdle()
        assertEquals(listOf(game(1).gamePath), rig.asked)
        val stored = rig.store.read(game(1))
        assertEquals("Blocks fall.", stored?.synopsis)
        assertEquals(GameMatch(ssId = "42", sgdbId = "7", sgdbPicked = true), stored?.match)
    }

    @Test fun a_game_without_its_art_gets_the_art_run_instead_of_the_info_lookup() = runTest {
        val rig = Rig(this)
        rig.artless += game(1).gamePath
        rig.fetcher.follow(game(1)); advanceUntilIdle()
        assertEquals(listOf(game(1).gamePath), rig.artAsked)
        assertTrue(rig.asked.isEmpty())   // its info came with the art's lookup
        assertEquals("Blocks fall.", rig.store.read(game(1))?.synopsis)
        assertEquals(listOf(game(1).gamePath), rig.fetched)
    }

    @Test fun a_game_with_its_art_gets_only_the_info_lookup() = runTest {
        val rig = Rig(this)
        rig.fetcher.follow(game(1)); advanceUntilIdle()
        assertTrue(rig.artAsked.isEmpty())
        assertEquals(listOf(game(1).gamePath), rig.asked)
    }

    // When an art run finishes without ScreenScraper facts (e.g. SteamGridDB satisfied Square art), info lookup runs
    // immediately; on a later highlight, neither art nor stored info is asked again.
    @Test fun the_art_run_is_made_once_per_game_then_the_info_rule_applies() = runTest {
        val rig = Rig(this)
        rig.artless += game(1).gamePath
        rig.artAnswer = { QuietArt.DONE }   // finished without info (e.g. SteamGridDB-only art)
        rig.fetcher.follow(game(1)); advanceUntilIdle()
        assertEquals(listOf(game(1).gamePath), rig.artAsked)
        assertEquals(listOf(game(1).gamePath), rig.asked)
        assertEquals("Blocks fall.", rig.store.read(game(1))?.synopsis)
        assertEquals(listOf(game(1).gamePath), rig.fetched)
        rig.fetcher.follow(null); rig.fetcher.follow(game(1)); advanceUntilIdle()
        assertEquals(listOf(game(1).gamePath), rig.artAsked)
        assertEquals(listOf(game(1).gamePath), rig.asked)
        // Not made as a run is live: nothing this rest, the art run is made on a later one.
        rig.artless += game(2).gamePath
        rig.artAnswer = { QuietArt.BUSY }
        rig.fetcher.follow(game(2)); advanceUntilIdle()
        assertEquals(listOf(game(1).gamePath), rig.asked)
        rig.artAnswer = { QuietArt.DONE }
        rig.fetcher.follow(game(3)); rig.fetcher.follow(game(2)); advanceUntilIdle()
        assertEquals(listOf(game(1).gamePath, game(2).gamePath, game(2).gamePath), rig.artAsked)
    }

    // The library has its art by now, or hides it: its info is looked up instead, and the art run is not made again.
    @Test fun an_art_run_not_wanted_falls_through_to_the_info_lookup() = runTest {
        val rig = Rig(this)
        rig.artless += game(1).gamePath
        rig.artAnswer = { QuietArt.NOT_WANTED }
        rig.fetcher.follow(game(1)); advanceUntilIdle()
        assertEquals(listOf(game(1).gamePath), rig.asked)
        rig.fetcher.follow(null); rig.fetcher.follow(game(1)); advanceUntilIdle()
        assertEquals(listOf(game(1).gamePath), rig.artAsked)
    }

    @Test fun no_art_run_while_a_run_is_active_or_the_setting_is_off() = runTest {
        val rig = Rig(this)
        rig.artless += game(1).gamePath
        rig.runActive = true
        rig.fetcher.follow(game(1)); advanceUntilIdle()
        rig.runActive = false
        rig.enabled = false
        rig.fetcher.follow(game(1)); advanceUntilIdle()
        assertTrue(rig.artAsked.isEmpty())
        assertTrue(rig.asked.isEmpty())
    }

    @Test fun rapid_scrolling_makes_one_art_run_for_the_game_rested_on() = runTest {
        val rig = Rig(this)
        for (i in 0 until 20) rig.artless += game(i).gamePath
        for (i in 0 until 20) { rig.fetcher.follow(game(i)); advanceTimeBy(100) }
        advanceUntilIdle()
        assertEquals(listOf(game(19).gamePath), rig.artAsked)
        assertTrue(rig.asked.isEmpty())
    }

    @Test fun the_art_run_stops_as_the_info_lookup_does() = runTest {
        val rig = Rig(this)
        for (i in 1..3) rig.artless += game(i).gamePath
        rig.artAnswer = { throw SourceStop(ScreenScraperSource.DAILY_LIMIT) }
        rig.fetcher.follow(game(1)); advanceUntilIdle()
        rig.artAnswer = { QuietArt.DONE }
        rig.base += 13 * HOUR   // 23:00, same day
        rig.fetcher.follow(game(2)); advanceUntilIdle()
        assertEquals(1, rig.artAsked.size)
        rig.base += HOUR + 1    // just past midnight
        rig.fetcher.follow(game(1)); advanceUntilIdle()
        assertEquals(listOf(game(1).gamePath, game(1).gamePath), rig.artAsked)   // a stopped run is made again
        // ScreenScraper unavailable or no connection: a pause.
        val fails = listOf<suspend (LibraryGameRef) -> QuietArt>({ throw SourceStop(ScreenScraperSource.UNAVAILABLE) }, { throw JobPause("No connection") })
        for ((k, fail) in fails.withIndex()) {
            val g = game(10 + k)
            rig.artless += g.gamePath
            val n = rig.artAsked.size
            rig.artAnswer = fail
            rig.fetcher.follow(g); advanceUntilIdle()
            rig.artAnswer = { QuietArt.DONE }
            rig.fetcher.follow(game(2)); advanceUntilIdle()
            assertEquals(n + 1, rig.artAsked.size)
            rig.base += InfoFetcher.RETRY_MS
            rig.fetcher.follow(g); advanceUntilIdle()
            assertEquals(n + 2, rig.artAsked.size)
        }
    }

    @Test fun idle_delay_is_300ms_and_queues_selected_then_four_neighbors() = runTest {
        val rig = Rig(this)
        val neighbors = listOf(game(6), game(4), game(7), game(3))
        rig.fetcher.follow(game(5), neighbors)
        advanceTimeBy(250)
        assertTrue(rig.asked.isEmpty())
        advanceTimeBy(50)
        advanceUntilIdle()
        assertEquals(
            listOf(game(5), game(6), game(4), game(7), game(3)).map { it.gamePath },
            rig.asked,
        )
    }

    @Test fun neighbors_already_in_flight_or_queued_are_not_fetched_twice() = runTest {
        val rig = Rig(this)
        rig.answer = { delay(1_000); InfoResult.Found(SsGameInfo("Info", null, "1990", null, "en"), "1") }
        // Idle on game 5 -> queues [5, 6, 4, 7, 3]; game 5 enters flight at t=300ms.
        rig.fetcher.follow(game(5), listOf(game(6), game(4), game(7), game(3)))
        advanceTimeBy(400)
        assertTrue(rig.fetcher.isQueued(game(5).gamePath))
        assertTrue(rig.fetcher.isQueued(game(6).gamePath))
        // Move to game 6 while game 5 is still in flight -> window [6, 7, 5, 8, 4]; game 5 is in flight and must not be fetched twice.
        rig.fetcher.follow(game(6), listOf(game(7), game(5), game(8), game(4)))
        advanceUntilIdle()
        assertEquals(
            listOf(game(5), game(6), game(7), game(8), game(4)).map { it.gamePath },
            rig.asked,
        )
        assertEquals(rig.asked.distinct(), rig.asked)
    }

    @Test fun switching_layout_chains_allows_fetching_new_art_for_same_game() = runTest {
        val rig = Rig(this)
        rig.artless += game(1).gamePath
        val listShot = listOf(ArtChain(listOf(ArtSlot.SCREENSHOT)))
        val square = listOf(ArtChain(listOf(ArtSlot.SQUARE, ArtSlot.BOX_2D, ArtSlot.SCREENSHOT)))
        rig.fetcher.follow(game(1), chains = listShot); advanceUntilIdle()
        rig.fetcher.follow(game(1), chains = listShot); advanceUntilIdle()
        assertEquals(1, rig.artAsked.size)
        rig.fetcher.follow(game(1), chains = square); advanceUntilIdle()
        assertEquals(2, rig.artAsked.size)
    }

    private companion object { const val HOUR = 3_600_000L }
}
