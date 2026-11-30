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

    private fun panel(content: RaPanelContent, details: PanelDetails?) =
        RaPanel("/g.zip", "Game", content, details = details)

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

    private val detailsTab = PanelTab.DETAILS
    private val achievementsTab = PanelTab.ACHIEVEMENTS
    private val both = listOf(PanelTab.DETAILS, PanelTab.ACHIEVEMENTS)

    @Test
    fun withASetOnItsWayOrListedBothTabs() {
        assertEquals(both, panelTabs(panel(game, details)))
        for (c in listOf(RaPanelContent.Loading, RaPanelContent.Downloading, RaPanelContent.Failed("no connection"))) {
            assertEquals(both, panelTabs(panel(c, details)), "$c")
        }
    }

    @Test
    fun nothingToShowUnderAchievementsLeavesTheDetailsAlone() {
        val none = listOf(
            RaPanelContent.SignedOut, RaPanelContent.NoData, RaPanelContent.Unrecognised("abc"), RaPanelContent.Unreadable,
            RaPanelContent.Game("h", emptyList(), emptyMap()),
        )
        for (c in none) assertEquals(listOf(PanelTab.DETAILS), panelTabs(panel(c, details)), "$c")
    }

    @Test
    fun withoutDetailsTheAchievementsAlone() {
        val all = listOf(
            game, RaPanelContent.Loading, RaPanelContent.Downloading, RaPanelContent.Failed("no connection"),
            RaPanelContent.SignedOut, RaPanelContent.NoData, RaPanelContent.Unrecognised("abc"), RaPanelContent.Unreadable,
        )
        for (c in all) {
            assertEquals(listOf(PanelTab.ACHIEVEMENTS), panelTabs(panel(c, null)), "$c")
            assertEquals(listOf(PanelTab.ACHIEVEMENTS), panelTabs(panel(c, PanelDetails(null, null))), "$c")
        }
    }

    @Test
    fun twoScreensHaveTheAchievementsAlone() {
        val stored = info(genre = "Shooter", synopsis = "Ships fly.")
        assertEquals(listOf(PanelTab.ACHIEVEMENTS), panelTabs(panel(game, panelDetailsShown(stored, dual = true))))
        assertEquals(both, panelTabs(panel(game, panelDetailsShown(stored, dual = false))))
    }

    @Test
    fun gameInfoPicksTheFirstTab() {
        assertEquals(detailsTab, panelOpeningTab(both, gameInfoDetails = true, chosen = null))
        assertEquals(achievementsTab, panelOpeningTab(both, gameInfoDetails = false, chosen = null))
        // One tab: that one whatever Game info says.
        assertEquals(detailsTab, panelOpeningTab(listOf(detailsTab), gameInfoDetails = false, chosen = null))
        assertEquals(achievementsTab, panelOpeningTab(listOf(achievementsTab), gameInfoDetails = true, chosen = null))
        assertNull(panelOpeningTab(emptyList(), gameInfoDetails = true, chosen = null))
    }

    @Test
    fun aChosenTabWinsWhereTheGameHasIt() {
        assertEquals(achievementsTab, panelOpeningTab(both, gameInfoDetails = true, chosen = achievementsTab))
        assertEquals(detailsTab, panelOpeningTab(both, gameInfoDetails = false, chosen = detailsTab))
        // Not there: the game's other tab.
        assertEquals(detailsTab, panelOpeningTab(listOf(detailsTab), gameInfoDetails = false, chosen = achievementsTab))
        assertEquals(achievementsTab, panelOpeningTab(listOf(achievementsTab), gameInfoDetails = true, chosen = detailsTab))
    }

    // B: a game with both tabs; D: details alone; A: achievements alone.
    private val bothTabs = panel(game, details)
    private val detailsOnly = panel(RaPanelContent.NoData, details)
    private val achievementsOnly = panel(game, null)

    /** The panel following the list from [first] (on [chosen]) through [games], as the controller carries it. */
    private fun follow(first: RaPanel, chosen: PanelTab?, gameInfoDetails: Boolean, vararg games: RaPanel): List<RaPanel> =
        games.fold(listOf(panelOnTab(first, chosen, gameInfoDetails))) { seen, next -> seen + panelOnTab(next, seen.last().chosen, gameInfoDetails) }

    @Test
    fun aOneTabGameNeitherShowsNorForgetsTheChoice() {
        for (gameInfoDetails in listOf(true, false)) {
            for (chosen in listOf(null, detailsTab, achievementsTab)) {
                val expected = chosen ?: if (gameInfoDetails) detailsTab else achievementsTab
                for (middle in listOf(detailsOnly, achievementsOnly)) {
                    val (b1, m, b2) = follow(bothTabs, chosen, gameInfoDetails, middle, bothTabs)
                    val label = "Game info details=$gameInfoDetails, chosen=$chosen, through ${panelTabs(middle)}"
                    assertEquals(expected, b1.tab, label)
                    assertEquals(panelTabs(middle).single(), m.tab, label)
                    assertEquals(chosen, m.chosen, label)
                    assertEquals(expected, b2.tab, label)
                }
            }
        }
    }

    @Test
    fun detailsReadLateRepickTheTab() {
        for (gameInfoDetails in listOf(true, false)) {
            val opened = panelOnTab(achievementsOnly, chosen = null, gameInfoDetails = gameInfoDetails)
            assertEquals(achievementsTab, opened.tab)
            val read = panelOnTab(opened.copy(details = details), opened.chosen, gameInfoDetails)
            assertEquals(if (gameInfoDetails) detailsTab else achievementsTab, read.tab)
        }
        // A tab chosen meanwhile stays.
        val chosen = panelOnTab(achievementsOnly, chosen = achievementsTab, gameInfoDetails = true)
        assertEquals(achievementsTab, panelOnTab(chosen.copy(details = details), chosen.chosen, gameInfoDetails = true).tab)
    }

    @Test
    fun withoutATabRowTheCountFollowsTheNameUnbracketed() {
        val nb = "\u00A0"
        assertEquals("${nb}${nb}0${nb}of${nb}1", panelHeadingCount(achievementsOnly))
        assertNull(panelHeadingCount(bothTabs))   // the Achievements tab carries it
        assertNull(panelHeadingCount(detailsOnly))
        assertNull(panelHeadingCount(panel(RaPanelContent.Loading, null)))   // no count yet
    }

    @Test
    fun theScrollHintWaitsForARealRange() {
        assertFalse(panelTextScrolls(0))
        assertFalse(panelTextScrolls(Int.MAX_VALUE))   // not measured yet
        assertTrue(panelTextScrolls(1))
        assertTrue(panelTextScrolls(400))
    }

    @Test
    fun theXHintAndIconNameThePanel() {
        assertEquals("Details", panelLabel(dual = false))
        assertEquals("Achievements", panelLabel(dual = true))
        val hints = gameListHints(true, achievements = true, netplay = false, canOpen = true, resume = false, openLabel = "Open", jump = false, panelLabel = panelLabel(dual = false))
        assertEquals("Details", hints.first { it.button == NxButton.X }.label)
    }

    private fun rows(n: Int) = RaPanelContent.Game("h", List(n) { game.achievements[0].copy(id = it) }, emptyMap())

    private fun on(tab: PanelTab, content: RaPanelContent = rows(3), d: PanelDetails? = details) = panel(content, d).copy(tab = tab)

    @Test
    fun shouldersStepTheTabsWithoutWrapping() {
        assertEquals(PanelPress.Tab(achievementsTab), panelPress(on(detailsTab), NxButton.R1))
        assertEquals(PanelPress.None, panelPress(on(detailsTab), NxButton.L1))
        assertEquals(PanelPress.Tab(detailsTab), panelPress(on(achievementsTab), NxButton.L1))
        assertEquals(PanelPress.None, panelPress(on(achievementsTab), NxButton.R1))
    }

    @Test
    fun shouldersDoNothingWithoutATabRowOrOverAnAchievement() {
        // One tab: details alone, achievements alone.
        assertEquals(PanelPress.None, panelPress(on(detailsTab, RaPanelContent.NoData), NxButton.R1))
        assertEquals(PanelPress.None, panelPress(on(achievementsTab, d = null), NxButton.L1))
        assertEquals(PanelPress.None, panelPress(on(achievementsTab, d = null), NxButton.R1))
        // An achievement's details open: B goes back first.
        assertEquals(PanelPress.None, panelPress(on(achievementsTab).copy(detail = true), NxButton.L1))
        assertEquals(PanelPress.None, panelPress(on(detailsTab).copy(detail = true), NxButton.R1))
    }

    @Test
    fun upAndDownScrollTheDetailsTab() {
        for (p in listOf(on(detailsTab), on(detailsTab, RaPanelContent.NoData), on(detailsTab).copy(row = 2))) {
            assertEquals(PanelPress.Scroll(PanelScroll.UP), panelPress(p, NxButton.UP))
            assertEquals(PanelPress.Scroll(PanelScroll.DOWN), panelPress(p, NxButton.DOWN))
        }
    }

    @Test
    fun upAndDownMoveTheAchievementsTabsRows() {
        for (p in listOf(on(achievementsTab), on(achievementsTab, d = null))) {
            assertEquals(PanelPress.Row(0), panelPress(p, NxButton.UP))
            assertEquals(PanelPress.Row(1), panelPress(p, NxButton.DOWN))
            assertEquals(PanelPress.Row(1), panelPress(p.copy(row = 2), NxButton.UP))
            assertEquals(PanelPress.Row(2), panelPress(p.copy(row = 2), NxButton.DOWN))
        }
        // No rows (still loading): nothing to move.
        assertEquals(PanelPress.None, panelPress(on(achievementsTab, RaPanelContent.Loading), NxButton.DOWN))
        // An achievement's details open: UP / DOWN are its own.
        assertEquals(PanelPress.None, panelPress(on(achievementsTab).copy(detail = true), NxButton.DOWN))
    }

    @Test
    fun aOpensAnAchievementOnlyOnItsTab() {
        assertEquals(PanelPress.Detail, panelPress(on(achievementsTab), NxButton.A))
        assertEquals(PanelPress.Detail, panelPress(on(achievementsTab, d = null), NxButton.A))
        assertEquals(PanelPress.None, panelPress(on(detailsTab), NxButton.A))
        assertEquals(PanelPress.None, panelPress(on(detailsTab, RaPanelContent.NoData), NxButton.A))
        assertEquals(PanelPress.None, panelPress(on(achievementsTab, RaPanelContent.Downloading), NxButton.A))
    }

    @Test
    fun aSignsInFromThePromptWithoutDetails() {
        assertEquals(PanelPress.SignIn, panelPress(on(achievementsTab, RaPanelContent.SignedOut, d = null), NxButton.A))
        assertEquals(PanelPress.SignIn, panelPress(on(achievementsTab, RaPanelContent.SignedOut, d = PanelDetails(null, null)), NxButton.A))
        // With details there is no prompt: the details alone.
        assertEquals(PanelPress.None, panelPress(on(detailsTab, RaPanelContent.SignedOut), NxButton.A))
    }

    @Test
    fun theShownTabIsTheOnlyOneWithoutATabRow() {
        assertEquals(detailsTab, panelShownTab(on(achievementsTab, RaPanelContent.NoData)))
        assertEquals(achievementsTab, panelShownTab(on(detailsTab, d = null)))
        assertEquals(achievementsTab, panelShownTab(on(achievementsTab)))
        assertEquals(detailsTab, panelShownTab(panel(game, details)))
    }

    @Test
    fun twoScreensOfferThePanelOnlyForAGameWithASet() {
        val set = GameInfo(null, null, com.nxredux.mobile.achievements.RaProgress(1, 10, null))
        // One screen: achievements to show (signed in) or details.
        assertTrue(panelOffered(signedIn = true, details = false, dual = false, android = false, info = null))
        assertTrue(panelOffered(signedIn = false, details = true, dual = false, android = false, info = null))
        assertFalse(panelOffered(signedIn = false, details = false, dual = false, android = false, info = null))
        // Two screens: the top screen has the details, so only a set.
        assertFalse(panelOffered(signedIn = false, details = true, dual = true, android = false, info = null))
        assertFalse(panelOffered(signedIn = true, details = true, dual = true, android = false, info = null))
        assertTrue(panelOffered(signedIn = true, details = false, dual = true, android = false, info = set))
    }

    @Test
    fun anAndroidGameHasNoPanelWhateverItsDetailsSignInOrScreens() {
        val set = GameInfo(null, null, com.nxredux.mobile.achievements.RaProgress(1, 10, null))
        for (signedIn in listOf(true, false)) for (details in listOf(true, false)) for (dual in listOf(true, false)) {
            assertFalse(panelOffered(signedIn, details, dual, android = true, info = set))
            assertFalse(panelOffered(signedIn, details, dual, android = true, info = null))
        }
    }
}
