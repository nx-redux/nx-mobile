package com.nxredux.mobile.ui

import com.nxredux.mobile.achievements.RaAchievement
import com.nxredux.mobile.achievements.RaAchievementState
import com.nxredux.mobile.scraper.StoredGameInfo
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
        assertEquals("Details", hints.first { it.button == com.nxredux.mobile.ui.nx.NxButton.X }.label)
    }
}
