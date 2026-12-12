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
    // A played game's time is followed by when it was last played.
    @Test fun homeFactsGameSaysWhenPlayed() {
        val day = 86_400_000L
        val played = GameInfo(lastPlayedAt = 10 * day, totalMs = 872 * min, ra = null)
        assertEquals(HomeFacts("Game Boy Advance", "14h 32m", null, played = "Yesterday"), homeFacts(MainRow.Pin(aw), played, stats, signedIn = true, now = 11 * day))
        assertEquals(HomeFacts("Wii U", "14h 32m", null, played = "Yesterday"), homeFacts(MainRow.MostPlayedCard, played, stats, signedIn = true, topConsole = "Wii U", now = 11 * day))
        // No play time: no last-played word either.
        assertEquals(HomeFacts("Game Boy Advance", null, null), homeFacts(MainRow.Pin(aw), GameInfo(10 * day, null, null), stats, signedIn = true, now = 11 * day))
    }
    // The facts line shows whole where it fits its room; else the console alone (a cover screen's narrow top).
    @Test fun homeFactsFallBackToTheConsole() {
        assertEquals(true, homeFactsWhole(fullWidth = 300, room = 300))
        assertEquals(false, homeFactsWhole(fullWidth = 301, room = 300))
    }

    // The names start under the header, the Games tab's height (the icons' room on the Nova); a tablet keeps the icons' room.
    @Test fun homeListTopIsTheGamesTabHeader() {
        val nova = HomeFrame(640f, 480f, false)
        assertEquals(com.nxredux.mobile.ui.gamesTabHeaderHeight(nova), homeListTop(nova, tv = false, iconsRoom = 66f))
        assertEquals(66f, homeListTop(nova, tv = false, iconsRoom = 66f))
        assertEquals(com.nxredux.mobile.ui.gamesTabHeaderHeight(nova), homeListTop(nova, tv = false, iconsRoom = 0f))   // no icons: the header still shows
        assertEquals(66f, homeListTop(HomeFrame(1316f, 823f, false, textScale = 3f), tv = true, iconsRoom = 66f))
    }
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

    // Home's Play time off strips the time out of a reason, never the reason itself.
    @Test fun play_time_off_keeps_the_reason_without_its_time() {
        val now = 22 * 86_400_000L
        val played = GameInfo(lastPlayedAt = now - 21 * 86_400_000L, totalMs = 212 * min, ra = RaProgress(21, 60, null))
        val most = MainRow.Shelf(aw, HomeShelf.MOST_PLAYED)
        val pickUp = MainRow.Shelf(aw, HomeShelf.PICK_UP)
        val off = homeShownGame(played, InfoShown.ALL.copy(playTime = false))
        assertEquals("Most played", homeReason(most, off, stats, now))
        assertEquals("Pick up again", homeReason(pickUp, off, stats, now))
        val on = homeShownGame(played, InfoShown.ALL)
        assertEquals("Most played · 3h 32m", homeReason(most, on, stats, now))
        assertEquals("Last played 3 weeks ago", homeReason(pickUp, on, stats, now))
    }

    // A reason that is no game info shows with every toggle off.
    @Test fun a_continue_reason_shows_whatever_the_toggles() {
        val none = homeShownGame(info, InfoShown.NONE)
        assertEquals("Continue playing", homeReason(MainRow.Continue(aw, ResumeInfo(1, null)), none, stats, 0L))
        assertEquals("Pinned", homeReason(MainRow.Pin(aw), none, stats, 0L))
    }

    // Each toggle takes its own part out of a Home game's info: Achievements its progress, Play time its time and day.
    @Test fun home_game_info_follows_its_toggles() {
        assertEquals(info, homeShownGame(info, InfoShown.ALL))
        assertEquals(info.copy(ra = null), homeShownGame(info, InfoShown.ALL.copy(achievements = false)))
        assertEquals(info.copy(totalMs = null, lastPlayedAt = null), homeShownGame(info, InfoShown.ALL.copy(playTime = false)))
        assertEquals(null, homeShownGame(null, InfoShown.ALL))
    }

    // Home's Page title → Console takes the console out of Home Grid's line; the reason stays.
    @Test fun home_console_hidden_leaves_the_reason() {
        val row = MainRow.Pin(aw)
        assertEquals(HomeFacts("Game Boy Advance", null, null, listOf("Pinned")), homeReasonFacts(row, "Pinned", HomeFacts(null, null, null), null, small = false))
        assertEquals(HomeFacts(null, null, null, listOf("Pinned")), homeReasonFacts(row, "Pinned", HomeFacts(null, null, null), null, small = false, console = false))
    }
}
