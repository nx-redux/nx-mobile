package com.nxredux.mobile.ui

import com.nxredux.mobile.achievements.RaAchievement
import com.nxredux.mobile.achievements.RaAchievementState
import com.nxredux.mobile.scraper.StoredGameInfo
import com.nxredux.mobile.ui.nx.NxButton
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

/** The panel's details for [info]: none on two screens ([dual]), where the top screen is the details' place. */
internal fun panelDetailsShown(info: StoredGameInfo?, dual: Boolean): PanelDetails? = if (dual) null else panelDetails(info)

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

/**
 * The panel's name on X's hint and the trophy icon: what it opens on ([gameInfoLabel]). Details where the game has them
 * and they lead or it has no achievements; else Achievements (a game without details opens on its achievements or
 * their message).
 */
internal fun panelLabel(detailsFirst: Boolean, hasDetails: Boolean, hasAchievements: Boolean): String =
    gameInfoLabel(!(hasDetails && (detailsFirst || !hasAchievements)))

/**
 * Whether a game list offers the panel on a game: one screen, for achievements to show ([signedIn]) or its
 * [details]; two screens ([dual]: the top screen has the details), only for a game with a set ([info]).
 */
internal fun panelOffered(signedIn: Boolean, details: Boolean, dual: Boolean, info: GameInfo?): Boolean =
    if (dual) signedIn && hasRaSet(info) else signedIn || details

/** What a press does on the open panel (UP, DOWN and A; the rest are the controller's own). */
internal sealed interface PanelPress {
    data object None : PanelPress
    /** The highlight moves to achievement [row]. */
    data class Row(val row: Int) : PanelPress
    /** The list itself moves a step ([PanelScroll]). */
    data class Scroll(val to: PanelScroll) : PanelPress
    /** The highlighted achievement's details. */
    data object Detail : PanelPress
    /** The RetroAchievements page, from the sign-in prompt. */
    data object SignIn : PanelPress
}

/**
 * Whether the panel's details reach past its list's ends: text [above] its top, or [below] its bottom, that the pad
 * scrolls to before it moves the highlight ([panelPress]).
 */
data class PanelBeyond(val above: Boolean, val below: Boolean) {
    companion object { val NONE = PanelBeyond(above = false, below = false) }
}

/**
 * Where the details item lies against the list's viewport ([viewportStart] to [viewportEnd]): [offset] and [size] as
 * laid out, or null while it is scrolled out of view, which a leading one ([lead]) only is above the viewport and a
 * trailing one only below.
 */
internal fun panelBeyond(lead: Boolean, offset: Int?, size: Int, viewportStart: Int, viewportEnd: Int): PanelBeyond =
    if (offset == null) PanelBeyond(above = lead, below = !lead)
    else PanelBeyond(above = offset < viewportStart, below = offset + size > viewportEnd)

/**
 * [button] on [p] (not showing an achievement's details): UP / DOWN move over the rows, but while the details have
 * more text on the side pressed ([beyond]) they step the list through them first: leading details from the first row,
 * trailing ones from the last, or with no rows at all. Past what there is, nothing moves. A opens the highlighted
 * achievement, or signs in from the sign-in prompt where it shows ([panelShowsNotice]: not under details).
 */
internal fun panelPress(p: RaPanel, button: NxButton, beyond: PanelBeyond = PanelBeyond.NONE): PanelPress {
    if (p.detail) return PanelPress.None
    val sections = panelSections(p)
    val rows = PanelSection.ACHIEVEMENTS in sections
    val lead = PanelSection.DETAILS in sections && sections.first() == PanelSection.DETAILS
    val trail = PanelSection.DETAILS in sections && sections.last() == PanelSection.DETAILS
    val last = (p.visible.size - 1).coerceAtLeast(0)
    val up = PanelPress.Scroll(PanelScroll.UP)
    val down = PanelPress.Scroll(PanelScroll.DOWN)
    return when (button) {
        NxButton.UP -> when {
            !rows -> if (beyond.above) up else PanelPress.None
            beyond.above && (trail || p.row == 0) -> up
            p.row == 0 && lead -> PanelPress.None
            else -> PanelPress.Row((p.row - 1).coerceAtLeast(0))
        }
        NxButton.DOWN -> when {
            !rows -> if (beyond.below) down else PanelPress.None
            beyond.below && (lead || p.row == last) -> down
            p.row == last && trail -> PanelPress.None
            else -> PanelPress.Row((p.row + 1).coerceAtMost(last))
        }
        NxButton.A -> when {
            p.content is RaPanelContent.SignedOut && panelShowsNotice(p) -> PanelPress.SignIn
            p.visible.isNotEmpty() -> PanelPress.Detail
            else -> PanelPress.None
        }
        else -> PanelPress.None
    }
}

/** Whether the pad's next UP or DOWN on [p] scrolls its details rather than moving a row: the panel's "Scroll" hint. */
internal fun panelScrollHint(p: RaPanel, beyond: PanelBeyond): Boolean =
    panelPress(p, NxButton.UP, beyond) is PanelPress.Scroll || panelPress(p, NxButton.DOWN, beyond) is PanelPress.Scroll

/** A press on the panel that moves its list by a step rather than a row. */
enum class PanelScroll { UP, DOWN }
