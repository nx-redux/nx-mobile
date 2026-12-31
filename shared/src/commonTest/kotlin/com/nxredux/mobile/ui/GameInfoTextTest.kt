package com.nxredux.mobile.ui

import com.nxredux.mobile.achievements.RaProgress
import com.nxredux.mobile.library.GameEntry
import com.nxredux.mobile.library.SystemFolder
import com.nxredux.mobile.library.path
import com.nxredux.mobile.runner.ContentRef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GameInfoTextTest {
    private val day = 86_400_000L
    private val now = 1_000 * day

    @Test fun whenIsRelative() {
        assertEquals("Today", whenText(now, now - 3_600_000))
        assertEquals("Yesterday", whenText(now, now - day))
        assertEquals("2 days ago", whenText(now, now - 2 * day))
        assertEquals("6 days ago", whenText(now, now - 6 * day))
        assertEquals("Last week", whenText(now, now - 7 * day))
        assertEquals("2 weeks ago", whenText(now, now - 14 * day))
        assertEquals("Last month", whenText(now, now - 30 * day))
        assertEquals("3 months ago", whenText(now, now - 95 * day))
        assertEquals("Last year", whenText(now, now - 365 * day))
        assertEquals("2 years ago", whenText(now, now - 800 * day))
        assertEquals("Today", whenText(now, now + day))   // a clock step back is not "in the future"
    }

    @Test fun theNextLabelChangeIsTheEarliestWholeDaySincePlay() {
        assertEquals(now - 3_600_000 + day, nextWhenChange(now, listOf(now - 3_600_000)))                 // "Today" turns "Yesterday"
        assertEquals(now - 3 * day + 4 * day, nextWhenChange(now, listOf(now - 3 * day)))                 // exactly on a boundary: the next one
        assertEquals(now - 2 * day + 3 * day - 1, nextWhenChange(now, listOf(now - 10 * day, now - 2 * day - 1)))   // the soonest game
        assertEquals(now + day + day, nextWhenChange(now, listOf(now + day)))                             // a future time stays "Today" a day past it
        assertEquals(null, nextWhenChange(now, emptyList()))
    }

    @Test fun timeUsesTheGameTrackerFormatSoShortSessionsShow() {
        // 1 min 31 s must not round to "0.0 h": the menu shows what Game Tracker shows.
        assertEquals(listOf("1m 31s · Today"), gameInfoLines(GameInfo(now, 91_000, null), now, full = true).map { it.text })
        assertEquals(listOf("12h 24m · Today"), gameInfoLines(GameInfo(now, (12.4 * 3_600_000).toLong(), null), now, full = true).map { it.text })
    }

    // The time is the game's whole play time (the clock drawn before it), then when it was last played.
    @Test fun theTimeIsThePlayTimeThenWhenPlayed() {
        assertEquals(InfoLine(InfoKind.TIME, "18s · Today"), gameInfoLines(GameInfo(now, 18_000, null), now, full = true).single())
        assertEquals("17h 11m · Yesterday", gameInfoLines(GameInfo(now - day, (17 * 60 + 11) * 60_000L, null), now, full = true).single().text)
        assertEquals("3h 16m", gameInfoLines(GameInfo(null, (3 * 60 + 16) * 60_000L, null), now, full = true).single().text)   // no last play: the time alone
        assertEquals(emptyList(), gameInfoLines(GameInfo(now, null, null), now, full = true))   // last played, no time: nothing
        assertEquals(emptyList(), gameInfoLines(GameInfo(now, 0L, null), now, full = true))
    }

    // Game info picks what comes first; the play time is always last.
    @Test fun segmentsAreWhatIsKnownInOrder() {
        val ra = RaProgress(0, 35, "That Was Easy")
        val both = GameInfo(now, 91_000, ra)
        assertEquals(
            listOf(InfoLine(InfoKind.ACHIEVEMENTS, "0 of 35"), InfoLine(InfoKind.NEXT, "Next: That Was Easy"), InfoLine(InfoKind.TIME, "1m 31s · Today")),
            gameInfoLines(both, now, full = true),
        )
        assertEquals(listOf("0 of 35", "1m 31s · Today"), gameInfoLines(both, now, full = false).map { it.text })   // a grid tile: no next goal
        assertEquals(listOf("0 of 35", "Next: That Was Easy"), gameInfoLines(GameInfo(null, null, ra), now, full = true).map { it.text })
        assertEquals(listOf("39 of 39"), gameInfoLines(GameInfo(null, null, RaProgress(39, 39, null)), now, full = true).map { it.text })
        assertEquals(emptyList(), gameInfoLines(GameInfo(null, null, RaProgress(0, 0, null)), now, full = true))   // no set: nothing to earn
        assertEquals(emptyList(), gameInfoLines(null, now, full = true))
        assertEquals(emptyList(), gameInfoLines(GameInfo(null, null, null), now, full = true))
    }

    // A genre segment is drawn as pills: its genres apart, as many as fit the line (the first always), one where nothing is fitted.
    @Test fun a_genre_segment_splits_into_the_genres_that_fit() {
        assertEquals(listOf("Sports", "Soccer"), genreParts("Sports / Soccer"))
        assertEquals(listOf("Action"), genreParts(" Action "))
        assertEquals(listOf("Platform", "Shooter"), genreParts("Platform, Shooter,"))
        assertEquals(2, genresThatFit(listOf(60f, 50f, 40f), gap = 4f, room = 120f))   // 60 + 4 + 50 fits, the third does not
        assertEquals(3, genresThatFit(listOf(60f, 50f, 40f), gap = 4f, room = 158f))
        assertEquals(1, genresThatFit(listOf(60f, 50f), gap = 4f, room = 10f))        // the first stays, cut short by the line
        assertEquals(0, genresThatFit(emptyList(), gap = 4f, room = 100f))
        val time = InfoLine(InfoKind.TIME, "1m")
        assertEquals(listOf(time, InfoLine(InfoKind.GENRE, "Sports")), firstGenre(listOf(time, InfoLine(InfoKind.GENRE, "Sports / Soccer"))))
    }

    // A caption holds the details, then the achievements, then the play time: both kinds when the game has them.
    @Test fun a_caption_holds_details_then_achievements_then_time() {
        val now = 1_000_000_000_000L
        val meta = com.nxredux.mobile.scraper.StoredGameInfo(synopsis = null, genre = "Action", year = "1989", publisher = "Nintendo", lang = null, ssId = null, fetchedAt = 0)
        val ra = RaProgress(0, 35, "That Was Easy")
        assertEquals(
            listOf(InfoKind.GENRE, InfoKind.RELEASE, InfoKind.ACHIEVEMENTS, InfoKind.NEXT, InfoKind.TIME),
            gameInfoLines(GameInfo(now, 91_000, ra), now, full = true, meta).map { it.kind },
        )
        assertEquals(listOf("Action", "1989 · Nintendo", "1m 31s · Today"), gameInfoLines(GameInfo(now, 91_000, null), now, full = true, meta).map { it.text })
        assertEquals(listOf("Action", "1989 · Nintendo"), gameInfoLines(GameInfo(null, null, RaProgress(0, 0, null)), now, full = true, meta).map { it.text })   // no set
        assertEquals(listOf(InfoKind.GENRE, InfoKind.RELEASE), gameInfoLines(null, now, full = true, meta).map { it.kind })   // never played
        // No genre stored and no achievements: the stand-in word keeps the pill; with achievements it is not needed.
        assertEquals(listOf("Game", "1989"), gameInfoLines(null, now, full = true, meta.copy(genre = " ", publisher = null), noGenre = NO_GENRE).map { it.text })
        assertEquals(listOf("Game"), gameInfoLines(null, now, full = true, null, noGenre = NO_GENRE).map { it.text })
        assertEquals(listOf("0 of 35", "Next: That Was Easy"), gameInfoLines(GameInfo(null, null, ra), now, full = true, null, noGenre = NO_GENRE).map { it.text })
        assertEquals(emptyList(), gameInfoLines(null, now, full = true, null))   // nothing known, no stand-in asked: no pill
        assertEquals(listOf("0 of 35"), gameInfoLines(GameInfo(null, null, ra), now, full = false, meta).map { it.text })   // a grid tile keeps its count
        assertEquals(emptyList(), gameInfoLines(null, now, full = false, meta))
    }

    @Test fun theSwitchersLineGivesUpTheConsolesNameThenItsTag() {
        assertEquals(listOf("Nintendo DS · Saved 3 d ago", "NDS · Saved 3 d ago", "NDS · 3 d ago", "Saved 3 d ago"), switcherLines("Nintendo DS", "NDS", "Saved 3 d ago"))
        assertEquals("NDS · Just now", switcherLines("Nintendo DS", "NDS", "Saved just now")[2])
        assertEquals(listOf("Nintendo DS · Playing now", "NDS · Playing now", "Playing now"), switcherLines("Nintendo DS", "NDS", "Playing now"))
        assertEquals(listOf("Nintendo DS", "NDS"), switcherLines("Nintendo DS", "NDS", null))
    }

    @Test fun placeLabelCountsFromOneAndHidesForNoRows() {
        assertEquals("3 / 15", placeLabel(2, 15))
        assertEquals("1 / 1", placeLabel(0, 1))
        assertEquals(null, placeLabel(0, 0))
    }

    private fun system(tag: String, games: Int) = SystemFolder("Super Nintendo ES", tag, null,
        List(games) { GameEntry(ContentRef("$tag/$it"), "$it.sfc", "$it", folder = ContentRef(tag), sourceId = "home", relativeDir = "") })

    @Test fun aConsoleRowCountsTheGamesOfEveryTag() {
        // SFC and SUPA are one row; opening it lists both tags' games.
        assertEquals(listOf(InfoLine(InfoKind.COUNT, "24 games")), consoleInfoLines(MainRow.System(listOf(system("SFC", 20), system("SUPA", 4)))))
        assertEquals(listOf(InfoLine(InfoKind.COUNT, "1 game")), consoleInfoLines(MainRow.System(system("SFC", 1))))
    }

    // Each Info toggle drops its own lines from a caption; a console's or collection's count is no game info and stays.
    @Test fun each_toggle_drops_its_own_lines() {
        val all = listOf(
            InfoLine(InfoKind.GENRE, "Action"), InfoLine(InfoKind.RELEASE, "1989"), InfoLine(InfoKind.ACHIEVEMENTS, "3 of 10"),
            InfoLine(InfoKind.NEXT, "Next: First"), InfoLine(InfoKind.TIME, "1h"),
        )
        val on = com.nxredux.mobile.ui.layouts.InfoShown.ALL
        fun kinds(shown: com.nxredux.mobile.ui.layouts.InfoShown) = shownInfo(all, shown).map { it.kind }
        assertEquals(all.map { it.kind }, kinds(on))
        assertEquals(listOf(InfoKind.ACHIEVEMENTS, InfoKind.NEXT, InfoKind.TIME), kinds(on.copy(details = false)))
        assertEquals(listOf(InfoKind.GENRE, InfoKind.RELEASE, InfoKind.TIME), kinds(on.copy(achievements = false)))
        assertEquals(listOf(InfoKind.GENRE, InfoKind.RELEASE, InfoKind.ACHIEVEMENTS, InfoKind.NEXT), kinds(on.copy(playTime = false)))
        assertEquals(all.map { it.kind }, kinds(on.copy(description = false)))   // the synopsis is no info line
        assertEquals(emptyList(), kinds(com.nxredux.mobile.ui.layouts.InfoShown.NONE))
        val count = listOf(InfoLine(InfoKind.COUNT, "2 games"))
        assertEquals(count, shownInfo(count, com.nxredux.mobile.ui.layouts.InfoShown.NONE))
    }

    // A game with a set and no genre shows its achievements in the pill's place: with them off, the pill is back.
    @Test fun a_game_without_a_genre_keeps_a_pill_with_achievements_off() {
        val on = com.nxredux.mobile.ui.layouts.InfoShown.ALL
        val lines = listOf(InfoLine(InfoKind.COUNT, "Recently played")) +
            gameInfoLines(GameInfo(now, 91_000, RaProgress(0, 35, "That Was Easy")), now, full = true, null, noGenre = NO_GENRE)
        assertEquals(listOf("Recently played", "Game", "1m 31s · Today"), shownInfo(lines, on.copy(achievements = false)).map { it.text })
        assertEquals(listOf("Recently played", "0 of 35", "Next: That Was Easy", "1m 31s · Today"), shownInfo(lines, on).map { it.text })
        assertEquals(listOf("Recently played", "1m 31s · Today"), shownInfo(lines, on.copy(achievements = false, details = false)).map { it.text })
    }

    // A pill wider than its row would leave only the row's ellipsis: a short form, else the word cut inside its pill.
    @Test fun aGenreTooWideForItsRowIsShortened() {
        assertEquals("Role Playing Game", genreToFit("Role Playing Game") { it.length <= 17 })
        assertEquals("RPG", genreToFit("Role Playing Game") { it.length <= 12 })
        val cut = genreToFit("Miscellaneous") { it.length <= 8 }
        assertTrue(cut.length <= 8 && cut.startsWith("Misc") && cut.endsWith("\u2026"), cut)
        assertEquals("", genreToFit("") { false })
    }
}
