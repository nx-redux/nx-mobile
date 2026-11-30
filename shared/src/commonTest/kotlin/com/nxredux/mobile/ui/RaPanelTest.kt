package com.nxredux.mobile.ui

import com.nxredux.mobile.achievements.RaAchievement
import com.nxredux.mobile.achievements.RaAchievementState
import com.nxredux.mobile.scraper.StoredGameInfo
import com.nxredux.mobile.ui.nx.NxButton
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RaPanelTest {
    private fun info(genre: String? = null, year: String? = null, publisher: String? = null, synopsis: String? = null) =
        StoredGameInfo(synopsis = synopsis, genre = genre, year = year, publisher = publisher, lang = null, ssId = null, fetchedAt = 0)

    private val details = PanelDetails(facts = "Shooter", synopsis = "Ships fly.")
    private val game = RaPanelContent.Game("h", listOf(RaAchievement(1, "First", "Do it", 5, "b", RaAchievementState.LOCKED, null, null, 0f, 0f, null)), emptyMap())

    private fun panel(content: RaPanelContent, details: PanelDetails?, detailsFirst: Boolean = false) =
        RaPanel("/g.zip", "Game", content, details = details, detailsFirst = detailsFirst)

    @Test
    fun detailsJoinTheFactsAndKeepTheSynopsis() {
        val d = panelDetails(info(genre = "Shoot'em Up", year = "1984", publisher = "Capcom", synopsis = " Ships fly. "))
        assertEquals("Shoot'em Up · 1984 · Capcom", d.facts)
        assertEquals("Ships fly.", d.synopsis)
        assertFalse(d.isEmpty)
    }

    @Test
    fun blankFactsAreLeftOut() {
        assertEquals("1984", panelDetails(info(genre = " ", year = "1984")).facts)
        assertTrue(panelDetails(info(genre = "", year = " ", publisher = "", synopsis = "  ")).isEmpty)
        assertTrue(panelDetails(null).isEmpty)
        assertNull(panelDetails(null).facts)
    }

    @Test
    fun gameInfoDecidesWhichSectionLeads() {
        assertEquals(listOf(PanelSection.ACHIEVEMENTS, PanelSection.DETAILS), panelSections(panel(game, details, detailsFirst = false)))
        assertEquals(listOf(PanelSection.DETAILS, PanelSection.ACHIEVEMENTS), panelSections(panel(game, details, detailsFirst = true)))
    }

    @Test
    fun withoutAchievementsTheDetailsStandAlone() {
        for (c in listOf(RaPanelContent.NoData, RaPanelContent.SignedOut, RaPanelContent.Unrecognised("abc"))) {
            assertEquals(listOf(PanelSection.DETAILS), panelSections(panel(c, details)))
        }
        assertEquals(listOf(PanelSection.DETAILS), panelSections(panel(RaPanelContent.Game("h", emptyList(), emptyMap()), details, detailsFirst = true)))
    }

    @Test
    fun withoutDetailsOnlyTheAchievements() {
        assertEquals(listOf(PanelSection.ACHIEVEMENTS), panelSections(panel(game, PanelDetails(null, null), detailsFirst = true)))
        assertEquals(listOf(PanelSection.ACHIEVEMENTS), panelSections(panel(game, null)))
        assertEquals(emptyList(), panelSections(panel(RaPanelContent.NoData, PanelDetails(null, null))))
        assertEquals(emptyList(), panelSections(panel(RaPanelContent.NoData, null)))
    }

    @Test
    fun theHintNamesWhatLeads() {
        assertEquals("Achievements", panelLabel(detailsFirst = false, hasDetails = true, hasAchievements = true))
        assertEquals("Details", panelLabel(detailsFirst = true, hasDetails = true, hasAchievements = true))
        assertEquals("Details", panelLabel(detailsFirst = false, hasDetails = true, hasAchievements = false))
        // Details lead only when there are any: the panel opens on the achievements.
        assertEquals("Achievements", panelLabel(detailsFirst = true, hasDetails = false, hasAchievements = true))
        // No details and no known set (or its set still downloading): the panel opens on its achievements' message.
        assertEquals("Achievements", panelLabel(detailsFirst = true, hasDetails = false, hasAchievements = false))
        assertEquals("Achievements", panelLabel(detailsFirst = false, hasDetails = false, hasAchievements = false))
    }

    @Test
    fun underDetailsOnlyLoadingDownloadingAndFailedSaySomething() {
        val states = listOf(
            RaPanelContent.Loading, RaPanelContent.Downloading, RaPanelContent.Failed("no connection"),
            RaPanelContent.SignedOut, RaPanelContent.NoData, RaPanelContent.Unrecognised("abc"), RaPanelContent.Unreadable,
            RaPanelContent.Game("h", emptyList(), emptyMap()),
        )
        val withDetails = states.filter { panelShowsNotice(panel(it, details)) }
        assertEquals(listOf(RaPanelContent.Loading, RaPanelContent.Downloading, RaPanelContent.Failed("no connection")), withDetails)
        // Without details, every state says what it did before.
        for (c in states) {
            assertTrue(panelShowsNotice(panel(c, null)), "$c")
            assertTrue(panelShowsNotice(panel(c, PanelDetails(null, null))), "$c")
        }
        // A list of rows needs no word, with details or without.
        assertFalse(panelShowsNotice(panel(game, details)))
        assertFalse(panelShowsNotice(panel(game, null)))
    }

    @Test
    fun thePillFollowsRowsUnderAHeader() {
        // The header (120 px) on screen, scrolled 30 px: row 2 of 50 px rows sits at 120 + 100 - 30.
        assertEquals(190f, com.nxredux.mobile.ui.nx.nxPillRowTopUnderHeader(2f, firstIndex = 0, firstOffset = 30, pitch = 50, headerPx = 120))
        // The header gone: the first item shown is row 3 (item 4), 10 px off the top, so row 5 sits two rows under it.
        assertEquals(90f, com.nxredux.mobile.ui.nx.nxPillRowTopUnderHeader(5f, firstIndex = 4, firstOffset = 10, pitch = 50, headerPx = 0))
    }

    @Test
    fun theRowMarginStopsAtTheHeader() {
        // Row 0 is item 1 under a header: its margin above is not the header, so nothing scrolls up to it.
        val keep = com.nxredux.mobile.ui.nx.nxKeepInViewMargin(
            selected = 1, margin = 1, count = 5, offsetOf = { i -> if (i in 1..3) 300 + (i - 1) * 50 else null }, itemSize = 50,
            viewportStart = 0, viewportEnd = 500, lastVisible = 4, rowHeight = 50, first = 1,
        )
        assertEquals(com.nxredux.mobile.ui.nx.NxKeepInView.None, keep)
    }

    @Test
    fun theXHintNamesThePanel() {
        val hints = gameListHints(true, achievements = true, netplay = false, canOpen = true, resume = false, openLabel = "Open", jump = false, panelLabel = "Details")
        assertEquals("Details", hints.first { it.button == NxButton.X }.label)
    }

    private fun rows(n: Int) = RaPanelContent.Game("h", List(n) { game.achievements[0].copy(id = it) }, emptyMap())

    @Test
    fun aSignsInOnlyWhereThePromptShows() {
        assertEquals(PanelPress.SignIn, panelPress(panel(RaPanelContent.SignedOut, null), NxButton.A))
        assertEquals(PanelPress.SignIn, panelPress(panel(RaPanelContent.SignedOut, PanelDetails(null, null)), NxButton.A))
        // Under details the prompt is hidden: A does nothing.
        assertEquals(PanelPress.None, panelPress(panel(RaPanelContent.SignedOut, details), NxButton.A))
        assertEquals(PanelPress.Detail, panelPress(panel(game, details), NxButton.A))
        assertEquals(PanelPress.None, panelPress(panel(RaPanelContent.NoData, details), NxButton.A))
    }

    @Test
    fun upAndDownWithoutRowsScrollTheDetails() {
        assertEquals(PanelPress.Scroll(PanelScroll.UP), panelPress(panel(RaPanelContent.NoData, details), NxButton.UP))
        assertEquals(PanelPress.Scroll(PanelScroll.DOWN), panelPress(panel(RaPanelContent.NoData, details), NxButton.DOWN))
    }

    @Test
    fun pastTheEndRowsTheListMovesToTheDetails() {
        val lead = panel(rows(3), details, detailsFirst = true)
        assertEquals(PanelPress.Scroll(PanelScroll.TOP), panelPress(lead, NxButton.UP))
        assertEquals(PanelPress.Row(1), panelPress(lead, NxButton.DOWN))
        assertEquals(PanelPress.Row(2), panelPress(lead.copy(row = 2), NxButton.DOWN))   // no details after: stays
        val trail = panel(rows(3), details, detailsFirst = false)
        assertEquals(PanelPress.Row(0), panelPress(trail, NxButton.UP))   // no details before: stays
        assertEquals(PanelPress.Scroll(PanelScroll.END), panelPress(trail.copy(row = 2), NxButton.DOWN))
        assertEquals(PanelPress.Row(1), panelPress(trail.copy(row = 2), NxButton.UP))
        // No details: the rows as before.
        assertEquals(PanelPress.Row(0), panelPress(panel(rows(3), null, detailsFirst = true), NxButton.UP))
        // An achievement's details open: UP / DOWN and A are the controller's (back with B).
        assertEquals(PanelPress.None, panelPress(lead.copy(detail = true), NxButton.UP))
    }

    @Test
    fun twoScreensOfferThePanelOnlyForAGameWithASet() {
        val set = GameInfo(null, null, com.nxredux.mobile.achievements.RaProgress(1, 10, null))
        // One screen: achievements to show (signed in) or details.
        assertTrue(panelOffered(signedIn = true, details = false, dual = false, info = null))
        assertTrue(panelOffered(signedIn = false, details = true, dual = false, info = null))
        assertFalse(panelOffered(signedIn = false, details = false, dual = false, info = null))
        // Two screens: the top screen has the details, so only a set.
        assertFalse(panelOffered(signedIn = false, details = true, dual = true, info = null))
        assertFalse(panelOffered(signedIn = true, details = true, dual = true, info = null))
        assertTrue(panelOffered(signedIn = true, details = false, dual = true, info = set))
    }
}
