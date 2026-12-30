package com.nxredux.mobile.ui.games

import com.nxredux.mobile.ui.gameInfoLines
import com.nxredux.mobile.ui.InfoLine
import com.nxredux.mobile.ui.InfoKind
import com.nxredux.mobile.ui.layouts.leftCaptionLine
import com.nxredux.mobile.ui.INFO_SEPARATOR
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
import com.nxredux.mobile.ui.layouts.HomeShelf
import com.nxredux.mobile.ui.layouts.InfoShown
import kotlin.test.Test
import kotlin.test.assertEquals

class HomeTopBlockTest {
    private val gba = SystemFolder("Game Boy Advance", "GBA", null, emptyList(), null, null, "Game Boy Advance (GBA)", false)
    private fun listed(name: String) = Listed(gba, GameEntry(ContentRef("r/$name"), "$name.gba", name, folder = ContentRef("f"), sourceId = "home", relativeDir = "Roms/Game Boy Advance (GBA)"))
    private val aw = listed("Advance Wars")
    private val min = 60_000L
    private val top = GameTotal(1, "Mario Kart 8 (USA)", "WIIU", "Roms/x/mk8.wua", totalMs = 372 * min, plays = 3, lastPlayedAt = 10)
    private val stats = HomeStats(
        playedMs = 1180 * min, unlocks = 12, signedIn = true, top = top, computed = true,
        days = List(24) { if (it % 8 == 7) 0L else 10 * min }, monthDays = 31,
    )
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

    @Test fun homeFactsByRowKind() {
        assertEquals(HomeFacts("Game Boy Advance"), homeFacts(MainRow.Pin(aw), stats, signedIn = true))
        assertEquals(HomeFacts("Wii U"), homeFacts(MainRow.MostPlayedCard, stats, signedIn = true, topConsole = "Wii U"))
        assertEquals(HomeFacts(null, "19h 40m", listOf("12 achievements", "21 of 24 days")), homeFacts(MainRow.MonthCard, stats, signedIn = true))
        assertEquals(HomeFacts(null, "19h 40m", listOf("21 of 24 days")), homeFacts(MainRow.MonthCard, stats, signedIn = false))
        assertEquals(HomeFacts(null, extra = listOf("App")), homeFacts(MainRow.PinnedTool(ToolRow(ToolKind.SETTINGS, "Settings", null)), stats, signedIn = true))
        assertEquals(HomeFacts(null, extra = listOf("Android app")), homeFacts(MainRow.PinnedTool(ToolRow(ToolKind.APP, "Spotify", null, "com.spotify")), stats, signedIn = true))
        assertEquals(HomeFacts(null, extra = listOf("248 games", "12 consoles")), homeFacts(MainRow.AllGames, stats, signedIn = true, games = 248, consoles = 12))
    }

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

    // Carousel Home's one line: the reason with when, never what the card says already.
    @Test fun the_carousels_line_adds_to_the_card() {
        val now = 22 * 86_400_000L
        val played = GameInfo(lastPlayedAt = now - 3 * 86_400_000L, totalMs = 212 * min, ra = RaProgress(21, 60, null))
        fun line(row: MainRow, shown: InfoShown = InfoShown.ALL, of: GameInfo? = played) =
            homeCaptionLine(row, homeShownGame(of, shown), stats, now).joinToString(INFO_SEPARATOR) { it.text }
        val resume = MainRow.Continue(aw, ResumeInfo(1, null))
        val noTime = InfoShown.ALL.copy(playTime = false)
        assertEquals("Continue playing · 3 days ago", line(resume))
        assertEquals("Continue playing", line(resume, noTime))
        assertEquals("3h 32m · 3 days ago", line(MainRow.Pin(aw)))
        assertEquals("Pinned", line(MainRow.Pin(aw), noTime))
        assertEquals("Pinned", line(MainRow.Pin(aw), of = null))
        assertEquals("Last played 3 days ago", line(MainRow.MostPlayedCard))
        assertEquals("21 of 60", line(MainRow.MostPlayedCard, noTime))
        assertEquals("Most played this month", line(MainRow.MostPlayedCard, InfoShown.NONE))
        assertEquals("Last played 3 days ago", line(MainRow.Shelf(aw, HomeShelf.PICK_UP)))
        assertEquals("Not started yet", line(MainRow.Shelf(aw, HomeShelf.NOT_STARTED), of = null))
        // Beside a small screen's cover the reason stands alone.
        assertEquals(listOf("Continue playing"), leftCaptionLine(homeCaptionLine(resume, played, stats, now)).map { it.text })
    }

    @Test fun most_playeds_card_has_the_name_only_where_the_page_has_none() {
        assertEquals(null, homeMostPlayedCardName(stats, names = true))
        assertEquals(homeTopName(MainRow.MostPlayedCard, stats), homeMostPlayedCardName(stats, names = false))
    }

    // A vertical Carousel's reason, without a time; Most played's card and the stat cards say theirs.
    @Test fun the_stacks_reason_is_a_games_own() {
        fun reason(row: MainRow) = homeStackReason(row, stats, 0L)
        assertEquals("Continue playing", reason(MainRow.Continue(aw, ResumeInfo(1, null))))
        assertEquals("Pick up again", reason(MainRow.Shelf(aw, HomeShelf.PICK_UP)))
        assertEquals("Most played", reason(MainRow.Shelf(aw, HomeShelf.MOST_PLAYED)))
        assertEquals("Pinned", reason(MainRow.Pin(aw)))
        assertEquals(null, reason(MainRow.MostPlayedCard))
        assertEquals(null, reason(MainRow.MonthCard))
    }

    @Test fun the_stacks_rows_leave_the_reason_to_the_line_over_the_name() {
        val now = 22 * 86_400_000L
        val played = GameInfo(lastPlayedAt = now - 3 * 86_400_000L, totalMs = 212 * min, ra = null)
        val facts = gameInfoLines(played, now, full = true)
        assertEquals(facts, homeStackInfo(MainRow.Pin(aw), facts, played, stats, now))
        assertEquals(listOf(InfoLine(InfoKind.TIME, "Last played 3 days ago")), homeStackInfo(MainRow.MostPlayedCard, facts, played, stats, now))
        assertEquals(listOf(homeReason(MainRow.MonthCard, null, stats, now)), homeStackInfo(MainRow.MonthCard, emptyList(), null, stats, now).map { it.text })
    }

    @Test fun a_continue_reason_shows_whatever_the_toggles() {
        val none = homeShownGame(info, InfoShown.NONE)
        assertEquals("Continue playing", homeReason(MainRow.Continue(aw, ResumeInfo(1, null)), none, stats, 0L))
        assertEquals("Pinned", homeReason(MainRow.Pin(aw), none, stats, 0L))
    }

    @Test fun home_game_info_follows_its_toggles() {
        assertEquals(info, homeShownGame(info, InfoShown.ALL))
        assertEquals(info.copy(ra = null), homeShownGame(info, InfoShown.ALL.copy(achievements = false)))
        assertEquals(info.copy(totalMs = null, lastPlayedAt = null), homeShownGame(info, InfoShown.ALL.copy(playTime = false)))
        assertEquals(null, homeShownGame(null, InfoShown.ALL))
    }

    @Test fun home_grids_line_says_what_and_why() {
        fun words(row: MainRow, narrow: Boolean = false, console: Boolean = true) =
            homeGridFacts(row, info.copy(totalMs = 11_520_000L), stats, 0L, "Adventure", narrow, console).let { listOfNotNull(it.console) + it.extra }
        val last = MainRow.Continue(aw, ResumeInfo(1, null))
        assertEquals(listOf("Game Boy Advance", "Continue playing", "3h 12m"), words(last))
        assertEquals(listOf("Game Boy Advance", "Continue", "3h 12m"), words(last, narrow = true))
        assertEquals(listOf("Pinned", "3h 12m"), words(MainRow.Pin(aw), console = false))
        val pick = MainRow.Shelf(aw, HomeShelf.TRY)
        assertEquals(listOf("Game Boy Advance", "Adventure", "Try this one"), words(pick))
        assertEquals(listOf("Game Boy Advance", "Try this one"), words(pick, narrow = true))
        assertEquals(listOf("Every console and collection"), words(MainRow.AllGames))
    }

    @Test fun thousands_are_apart() = assertEquals(listOf("7", "999", "1,240", "12,034,567"), listOf(7, 999, 1240, 12034567).map(::grouped))

    @Test fun detailsLineDropsConsoleBeforeTruncatingLongName() {
        assertEquals(DetailsLineFit(200, dropConsole = false), fitDetailsLine(room = 1000, nameWant = 200, fullFactsWant = 400, shortFactsWant = 180, hasConsole = true))
        assertEquals(DetailsLineFit(620, dropConsole = true), fitDetailsLine(room = 1000, nameWant = 620, fullFactsWant = 480, shortFactsWant = 220, hasConsole = true))
        assertEquals(DetailsLineFit(780, dropConsole = true), fitDetailsLine(room = 1000, nameWant = 900, fullFactsWant = 480, shortFactsWant = 220, hasConsole = true))
        assertEquals(DetailsLineFit(850, dropConsole = true), fitDetailsLine(room = 1000, nameWant = 850, fullFactsWant = 250, shortFactsWant = 0, hasConsole = true))
        assertEquals(DetailsLineFit(600, dropConsole = false), fitDetailsLine(room = 1000, nameWant = 700, fullFactsWant = 400, shortFactsWant = 400, hasConsole = false))
    }
}
