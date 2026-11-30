package com.nxredux.mobile.ui

import com.nxredux.mobile.achievements.RaAchievement
import com.nxredux.mobile.achievements.RaAchievementState
import com.nxredux.mobile.scraper.StoredGameInfo
import com.nxredux.mobile.ui.nx.synopsisOf

/** What the achievements panel shows for its game ([RaPanel]). */
sealed interface RaPanelContent {
    /** The game's cached achievements are being read. */
    data object Loading : RaPanelContent
    /** No RetroAchievements account: the panel offers the sign-in page. */
    data object SignedOut : RaPanelContent
    /** No game highlighted, or one RetroAchievements has no console for. */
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
}

/**
 * The game panel over a game list (the trophy icon, or X): the highlighted game's details and achievements,
 * following the list's selection. [path] / [title]: the game shown (null: no game highlighted); [row] the highlighted
 * achievement among the [visible] ones; [detail] that one's details open in the panel. [details]: its stored
 * ScreenScraper facts, as the menus hold them; [detailsFirst]: Layouts → Game info is Details, so they lead.
 */
data class RaPanel(
    val path: String?, val title: String, val content: RaPanelContent,
    val row: Int = 0, val detail: Boolean = false,
    val details: PanelDetails? = null, val detailsFirst: Boolean = false,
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

/** The parts of the panel's one scrolling column, in order. */
enum class PanelSection { DETAILS, ACHIEVEMENTS }

/** [p]'s sections: its details (when it has any) and its achievement rows (when it lists any), the one Game info names first. */
internal fun panelSections(p: RaPanel): List<PanelSection> {
    val details = p.details?.isEmpty == false
    val rows = p.visible.isNotEmpty()
    return when {
        details && rows -> if (p.detailsFirst) listOf(PanelSection.DETAILS, PanelSection.ACHIEVEMENTS) else listOf(PanelSection.ACHIEVEMENTS, PanelSection.DETAILS)
        details -> listOf(PanelSection.DETAILS)
        rows -> listOf(PanelSection.ACHIEVEMENTS)
        else -> emptyList()
    }
}

/**
 * Whether the panel says something of [p]'s achievements in place of rows. With details, only while they are on their
 * way or just failed (Loading, Downloading, Failed): signed out, no set or an unknown file leave the details alone.
 * Without details, every state but a list of rows.
 */
internal fun panelShowsNotice(p: RaPanel): Boolean = when (p.content) {
    RaPanelContent.Loading, RaPanelContent.Downloading, is RaPanelContent.Failed -> true
    else -> p.details?.isEmpty != false && p.visible.isEmpty()
}

/** The panel's name on X's hint and the trophy icon: what it opens on ([gameInfoLabel]), Details where they lead or there are no achievements. */
internal fun panelLabel(detailsFirst: Boolean, hasDetails: Boolean, hasAchievements: Boolean): String =
    gameInfoLabel(hasAchievements && !(detailsFirst && hasDetails))

/** A press on the panel that moves its column rather than a row: a step [UP] or [DOWN], or to its [TOP] or [END]. */
enum class PanelScroll { UP, DOWN, TOP, END }
