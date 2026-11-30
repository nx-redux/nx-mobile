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
    fun theColumnKeepsTheRowInViewARowClear() {
        // A 500 px view, 50 px rows, a row's margin: row at 600 scrolls so its bottom and the margin end the view.
        assertEquals(200, panelScrollFor(scroll = 0, viewport = 500, rowTop = 600, rowPx = 50, margin = 50))
        // Already in view: no move.
        assertEquals(100, panelScrollFor(scroll = 100, viewport = 500, rowTop = 300, rowPx = 50, margin = 50))
        // Above the view: its top less the margin, never past the column's top.
        assertEquals(150, panelScrollFor(scroll = 400, viewport = 500, rowTop = 200, rowPx = 50, margin = 50))
        assertEquals(0, panelScrollFor(scroll = 400, viewport = 500, rowTop = 20, rowPx = 50, margin = 50))
    }

    @Test
    fun theXHintNamesThePanel() {
        val hints = gameListHints(true, achievements = true, netplay = false, canOpen = true, resume = false, openLabel = "Open", jump = false, panelLabel = "Details")
        assertEquals("Details", hints.first { it.button == com.nxredux.mobile.ui.nx.NxButton.X }.label)
    }
}
