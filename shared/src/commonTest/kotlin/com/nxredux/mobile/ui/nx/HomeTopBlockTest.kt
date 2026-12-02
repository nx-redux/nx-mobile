package com.nxredux.mobile.ui.nx

import com.nxredux.mobile.achievements.RaProgress
import com.nxredux.mobile.gametime.GameTotal
import com.nxredux.mobile.library.GameEntry
import com.nxredux.mobile.library.SystemFolder
import com.nxredux.mobile.runner.ContentRef
import com.nxredux.mobile.storage.ResumeInfo
import com.nxredux.mobile.ui.GameInfo
import com.nxredux.mobile.ui.HomeStats
import com.nxredux.mobile.ui.Listed
import com.nxredux.mobile.ui.MainRow
import com.nxredux.mobile.ui.ToolKind
import com.nxredux.mobile.ui.ToolRow
import kotlin.test.Test
import kotlin.test.assertEquals

class HomeTopBlockTest {
    private val gba = SystemFolder("Game Boy Advance", "GBA", null, emptyList(), null, null, "Game Boy Advance (GBA)", false)
    private fun listed(name: String) = Listed(gba, GameEntry(ContentRef("r/$name"), "$name.gba", name, folder = ContentRef("f"), sourceId = "home", relativeDir = "Roms/Game Boy Advance (GBA)"))
    private val aw = listed("Advance Wars")
    private val min = 60_000L
    private val top = GameTotal(1, "Mario Kart 8 (USA)", "WIIU", "Roms/x/mk8.wua", totalMs = 372 * min, plays = 3, lastPlayedAt = 10)
    private val stats = HomeStats(playedMs = 1180 * min, unlocks = 12, signedIn = true, top = top, computed = true,
        days = List(24) { if (it % 8 == 7) 0L else 10 * min }, monthDays = 31)
    private val info = GameInfo(lastPlayedAt = 1, totalMs = 872 * min, ra = RaProgress(21, 60, null))

    @Test fun homeKindOfShelves() {
        assertEquals(HomeKind.CONTINUE, homeKindOf(MainRow.Continue(aw, ResumeInfo(1, null))))
        assertEquals(HomeKind.PINNED, homeKindOf(MainRow.Pin(aw)))
        assertEquals(HomeKind.NEW, homeKindOf(MainRow.Shelf(aw, HomeShelf.NEW)))
        assertEquals(HomeKind.NOT_STARTED, homeKindOf(MainRow.Shelf(aw, HomeShelf.NOT_STARTED)))
        assertEquals(HomeKind.MOST_PLAYED, homeKindOf(MainRow.Shelf(aw, HomeShelf.MOST_PLAYED)))
        assertEquals(HomeKind.MOST_PLAYED, homeKindOf(MainRow.MostPlayedCard))
        assertEquals(HomeKind.THIS_MONTH, homeKindOf(MainRow.MonthCard))
        assertEquals(HomeKind.TOOL, homeKindOf(MainRow.AddTool))
        assertEquals(HomeKind.WELCOME, homeKindOf(MainRow.PickAGame))
    }
    @Test fun homeTopNames() {
        assertEquals("Advance Wars", homeTopName(MainRow.Pin(aw), stats))
        assertEquals("This month", homeTopName(MainRow.MonthCard, stats))
        assertEquals("Mario Kart 8", homeTopName(MainRow.MostPlayedCard, stats))
        assertEquals("All games", homeTopName(MainRow.AllGames, stats))
    }
    @Test fun homeFactsGame() =
        assertEquals(HomeFacts("Game Boy Advance", "14h 32m", 21 to 60), homeFacts(MainRow.Pin(aw), info, stats, signedIn = true))
    @Test fun homeFactsNotStarted() =
        assertEquals(HomeFacts("Game Boy Advance", null, null, listOf("Not played yet")), homeFacts(MainRow.Shelf(aw, HomeShelf.NOT_STARTED), null, stats, signedIn = true))
    @Test fun homeFactsSignedOutDropsAchievements() =
        assertEquals(HomeFacts("Game Boy Advance", "14h 32m", null), homeFacts(MainRow.Pin(aw), info, stats, signedIn = false))
    @Test fun homeFactsMonthCard() =
        assertEquals(HomeFacts(null, "19h 40m", null, listOf("12 achievements", "21 of 24 days")), homeFacts(MainRow.MonthCard, null, stats, signedIn = true))
    // Most played's facts are its game's: the console, its total play time, its achievements.
    @Test fun homeFactsMostPlayed() =
        assertEquals(HomeFacts("Wii U", "14h 32m", 21 to 60), homeFacts(MainRow.MostPlayedCard, info, stats, signedIn = true, topConsole = "Wii U"))
    @Test fun homeFactsTool() {
        assertEquals(HomeFacts(null, null, null, listOf("Tool")), homeFacts(MainRow.PinnedTool(ToolRow(ToolKind.SETTINGS, "Settings", null)), null, stats, signedIn = true))
        assertEquals(HomeFacts(null, null, null, listOf("Android app")), homeFacts(MainRow.PinnedTool(ToolRow(ToolKind.APP, "Spotify", null, "com.spotify")), null, stats, signedIn = true))
    }
    @Test fun homeFactsLibrary() =
        assertEquals(HomeFacts(null, null, null, listOf("248 games", "12 consoles")), homeFacts(MainRow.AllGames, null, stats, signedIn = true, games = 248, consoles = 12))
    @Test fun tvLineJoinsConsoleGenreYearPublisher() {
        val stored = com.nxredux.mobile.scraper.StoredGameInfo(null, "Strategy", "2001", "Nintendo", null, null, 0L)
        assertEquals("Game Boy Advance · Strategy · 2001 · Nintendo", homeTvLine("Game Boy Advance", stored))
        assertEquals("Game Boy Advance", homeTvLine("Game Boy Advance", null))
    }
    @Test fun tvStatsForAGame() {
        val day = 86_400_000L
        val played = GameInfo(lastPlayedAt = 10 * day, totalMs = 872 * min, ra = RaProgress(21, 60, null))
        assertEquals(listOf("PLAYED" to "14h 32m", "ACHIEVEMENTS" to "21 of 60", "LAST PLAYED" to "Yesterday"), homeTvStats(played, signedIn = true, now = 11 * day))
        assertEquals(listOf("PLAYED" to "—", "ACHIEVEMENTS" to "—", "LAST PLAYED" to "Never"), homeTvStats(null, signedIn = true, now = 11 * day))
        assertEquals(listOf("PLAYED" to "14h 32m", "LAST PLAYED" to "Yesterday"), homeTvStats(played, signedIn = false, now = 11 * day))
    }
}
