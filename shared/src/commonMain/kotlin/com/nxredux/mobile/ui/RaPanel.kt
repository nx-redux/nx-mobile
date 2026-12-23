package com.nxredux.mobile.ui

import com.nxredux.mobile.achievements.RaAchievement
import com.nxredux.mobile.achievements.RaAchievementState
import com.nxredux.mobile.scraper.StoredGameInfo
import com.nxredux.mobile.ui.pad.NxButton
import com.nxredux.mobile.ui.topscreen.synopsisOf

/** What the Details panel's Achievements tab shows for its game ([RaPanel]). */
sealed interface RaPanelContent {
    /** The game's cached achievements are being read. */
    data object Loading : RaPanelContent
    /** No game highlighted, one RetroAchievements has no console for, or no achievements to show (not signed in). */
    data object NoData : RaPanelContent
    /** The game had no cached data: its achievements are downloading in the background. */
    data object Downloading : RaPanelContent
    /** That download could not finish: [reason] ("no connection"); the panel opened again tries once more. */
    data class Failed(val reason: String) : RaPanelContent
    /** RetroAchievements does not know the game's file ([hash]): not downloaded again, the panel says why. */
    data class Unrecognised(val hash: String) : RaPanelContent
    /** The game's file could not be read to identify it: not tried again this run. */
    data object Unreadable : RaPanelContent
    /** The game's achievements (sorted as Settings says) and its badge listing. */
    data class Game(val hash: String, val achievements: List<RaAchievement>, val badges: Map<String, String>) : RaPanelContent

    /** The achievements are still coming: the tab's line is a wait, with the spinner. */
    val waits: Boolean get() = this == Loading || this == Downloading
}

/**
 * The game panel over a game list (the info icon, or X): the highlighted game's details and achievements, each on its
 * tab ([panelTabs]), following the list's selection. [path] / [title]: the game shown (null: no game highlighted);
 * [row] the highlighted achievement among the [visible] ones; [detail] that one's details open in the panel.
 * [details]: its stored ScreenScraper facts, as the menus hold them; [art]: its stored pictures, for the Details tab's
 * banner. [tab]: the tab open ([panelShownTab]); [chosen]:
 * the tab the player picked (L1 / R1 or a tap), carried from game to game ([panelOnTab]).
 */
data class RaPanel(
    val path: String?, val title: String, val content: RaPanelContent,
    val row: Int = 0, val detail: Boolean = false,
    val details: PanelDetails? = null,
    val art: DetailsArt? = null,
    val tab: PanelTab? = null,
    val chosen: PanelTab? = null,
    val badge: String? = null,
    val console: String? = null,
) {
    /** The rows the panel lists: every achievement of its game. */
    val visible: List<RaAchievement>
        get() = (content as? RaPanelContent.Game)?.achievements.orEmpty()

    /** "12 of 35" (pending counted as unlocked, as the menus' info); null without a game's list. */
    val progress: String?
        get() = (content as? RaPanelContent.Game)?.achievements?.takeIf { it.isNotEmpty() }?.let { all ->
            "${all.count { it.state != RaAchievementState.LOCKED }} of ${all.size}"
        }
}

/** A game's details in the panel: "<genre> · <year> · <publisher>" ([facts]) and its [synopsis], each null without data. */
data class PanelDetails(val facts: String?, val synopsis: String?) {
    val isEmpty: Boolean get() = facts == null && synopsis == null
}

/** [info]'s details for the panel: the facts present, joined by [INFO_SEPARATOR], and its synopsis. */
internal fun panelDetails(info: StoredGameInfo?): PanelDetails = PanelDetails(
    listOfNotNull(info?.genre, info?.year, info?.publisher).map { it.trim() }.filter { it.isNotEmpty() }
        .joinToString(INFO_SEPARATOR).ifEmpty { null },
    synopsisOf(info),
)

/** The panel's details for [info]: none on two screens ([dual]), where the top screen is the details' place. */
internal fun panelDetailsShown(info: StoredGameInfo?, dual: Boolean): PanelDetails? = if (dual) null else panelDetails(info)

/** The panel's tabs, in the tab row's order. */
enum class PanelTab { DETAILS, ACHIEVEMENTS }

/** The keys the tab row names for stepping its tabs: a controller's L1 / R1, the pad skin's L / R, or none. */
enum class PanelShoulders { NONE, CONTROLLER, SKIN }

/**
 * The shoulder keys the tab row shows: a connected [controller]'s; without one the on-screen pad's where a [skin] draws
 * it, under the names on its caps; neither (touch alone): none, the words being the way to switch.
 */
internal fun panelShoulders(controller: Boolean, skin: Boolean): PanelShoulders = when {
    controller -> PanelShoulders.CONTROLLER
    skin -> PanelShoulders.SKIN
    else -> PanelShoulders.NONE
}

/**
 * [p]'s tabs: Details where it has details, Achievements where they have something to show (a set's rows, or its rows on
 * their way or failing to come). Signed out, no set, an unknown or unreadable file leave the details alone; a game
 * without details has the achievements alone, messages and all. One tab: no tab row.
 */
internal fun panelTabs(p: RaPanel): List<PanelTab> {
    if (p.details?.isEmpty != false) return listOf(PanelTab.ACHIEVEMENTS)
    val achievements = when (val c = p.content) {
        RaPanelContent.Loading, RaPanelContent.Downloading, is RaPanelContent.Failed -> true
        is RaPanelContent.Game -> c.achievements.isNotEmpty()
        else -> false
    }
    return if (achievements) listOf(PanelTab.DETAILS, PanelTab.ACHIEVEMENTS) else listOf(PanelTab.DETAILS)
}

/**
 * The tab the panel shows among [tabs]: the [chosen] one where it is there, else its first (Details, the panel's
 * name, where the game has details).
 */
internal fun panelOpeningTab(tabs: List<PanelTab>, chosen: PanelTab?): PanelTab? = chosen?.takeIf { it in tabs } ?: tabs.firstOrNull()

/**
 * [p] on its tab ([panelOpeningTab]) with the player's [chosen] tab carried on. A one-tab game shows its only tab and
 * keeps the choice for the next game with both.
 */
internal fun panelOnTab(p: RaPanel, chosen: PanelTab?): RaPanel =
    p.copy(tab = panelOpeningTab(panelTabs(p), chosen), chosen = chosen)

/**
 * What follows the game's name in the header: its progress ("  0 of 16", unbroken), where the achievements are the
 * panel's only tab; with a tab row the Achievements tab carries it.
 */
internal fun panelHeadingCount(p: RaPanel): String? =
    p.progress?.takeIf { panelTabs(p) == listOf(PanelTab.ACHIEVEMENTS) }?.let { "\u00A0\u00A0" + it.replace(' ', '\u00A0') }

/** The tab [p] shows: its [RaPanel.tab] where it has that tab, else its first. */
internal fun panelShownTab(p: RaPanel): PanelTab {
    val tabs = panelTabs(p)
    return p.tab?.takeIf { it in tabs } ?: tabs.first()
}

/**
 * The panel's name on X's hint, its top icon and the game's menu row: Details, or on two screens ([dual]), where it
 * holds the achievements alone, Achievements.
 */
internal fun panelLabel(dual: Boolean): String = gameInfoLabel(dual)

/**
 * Whether a game list offers the panel on a game: never for an [android] game; else one screen, for achievements to
 * show ([signedIn]) or its [details]; two screens ([dual]: the top screen has the details), only for a game with a set
 * ([info]).
 */
internal fun panelOffered(signedIn: Boolean, details: Boolean, dual: Boolean, android: Boolean, info: GameInfo?): Boolean =
    !android && (if (dual) signedIn && hasRaSet(info) else signedIn || details)

/** What a press does on the open panel (UP, DOWN, A, L1 and R1; the rest are the controller's own). */
internal sealed interface PanelPress {
    data object None : PanelPress
    /** The highlight moves to achievement [row]. */
    data class Row(val row: Int) : PanelPress
    /** The Details tab's text, or an open achievement's details, moves a step ([PanelScroll]). */
    data class Scroll(val to: PanelScroll) : PanelPress
    /** The highlighted achievement's details. */
    data object Detail : PanelPress
    /** The tab row moves to [tab]. */
    data class Tab(val tab: PanelTab) : PanelPress
}

/**
 * [button] on [p]: L1 / R1 the previous / next tab (no wrap, nothing without a tab row). On the Details tab UP / DOWN
 * scroll its text, which stops at its ends by itself. On the Achievements tab UP / DOWN move over the rows and A opens
 * the highlighted one. While an achievement's details are open UP / DOWN scroll them and nothing else does anything:
 * B leaves them first.
 */
internal fun panelPress(p: RaPanel, button: NxButton): PanelPress {
    if (p.detail) return when (button) {
        NxButton.UP -> PanelPress.Scroll(PanelScroll.UP)
        NxButton.DOWN -> PanelPress.Scroll(PanelScroll.DOWN)
        else -> PanelPress.None
    }
    val tabs = panelTabs(p)
    val tab = panelShownTab(p)
    if (button == NxButton.L1 || button == NxButton.R1) {
        val to = tabs.getOrNull(tabs.indexOf(tab) + if (button == NxButton.L1) -1 else 1)
        return if (to == null) PanelPress.None else PanelPress.Tab(to)
    }
    if (tab == PanelTab.DETAILS) return when (button) {
        NxButton.UP -> PanelPress.Scroll(PanelScroll.UP)
        NxButton.DOWN -> PanelPress.Scroll(PanelScroll.DOWN)
        else -> PanelPress.None
    }
    val last = p.visible.size - 1
    return when (button) {
        NxButton.UP -> if (last < 0) PanelPress.None else PanelPress.Row((p.row - 1).coerceIn(0, last))
        NxButton.DOWN -> if (last < 0) PanelPress.None else PanelPress.Row((p.row + 1).coerceIn(0, last))
        NxButton.A -> if (last >= 0) PanelPress.Detail else PanelPress.None
        else -> PanelPress.None
    }
}

/** A press that moves the panel's text (the Details tab's, an achievement's details) by a step. */
enum class PanelScroll { UP, DOWN }
