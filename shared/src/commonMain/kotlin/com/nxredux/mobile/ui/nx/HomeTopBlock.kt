package com.nxredux.mobile.ui.nx

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nxredux.mobile.gametime.GameTimeFormat
import com.nxredux.mobile.scraper.StoredGameInfo
import com.nxredux.mobile.ui.GameInfo
import com.nxredux.mobile.ui.INFO_SEPARATOR
import com.nxredux.mobile.ui.whenText
import com.nxredux.mobile.ui.HomeStats
import com.nxredux.mobile.ui.MainRow
import com.nxredux.mobile.ui.ToolKind
import com.nxredux.mobile.ui.homeStrip
import com.nxredux.mobile.ui.homeStripTitle
import org.jetbrains.compose.resources.painterResource

/** [sp] at Appearance → Text size ([nxTextScale]), as every text on Home. */
@Composable
internal fun homeSp(sp: Float): TextUnit = (sp * nxTextScale()).sp

/** Why a row is on Home: its badge's glyph and its name in the top block. */
enum class HomeKind { CONTINUE, PINNED, MOST_PLAYED, NEW, NOT_STARTED, PICK_UP, THIS_MONTH, ALL_GAMES, TOOL, WELCOME }

/** [row]'s kind on Home; null for a row Home never shows. */
internal fun homeKindOf(row: MainRow): HomeKind? = when (row) {
    is MainRow.Continue -> HomeKind.CONTINUE
    is MainRow.Pin -> HomeKind.PINNED
    is MainRow.Shelf -> when (row.shelf) {
        HomeShelf.NEW -> HomeKind.NEW
        HomeShelf.NOT_STARTED -> HomeKind.NOT_STARTED
        HomeShelf.PICK_UP -> HomeKind.PICK_UP
        HomeShelf.MOST_PLAYED -> HomeKind.MOST_PLAYED
    }
    MainRow.MonthCard -> HomeKind.THIS_MONTH
    MainRow.MostPlayedCard -> HomeKind.MOST_PLAYED
    MainRow.AllGames -> HomeKind.ALL_GAMES
    is MainRow.PinnedTool, is MainRow.MoreTools -> HomeKind.TOOL
    MainRow.PickAGame -> HomeKind.WELCOME
    is MainRow.System, is MainRow.Collection, is MainRow.Tool -> null
}

internal const val HOME_WELCOME = "Welcome to NX Redux"

/** [row]'s name in the top block. */
internal fun homeTopName(row: MainRow, stats: HomeStats): String = when (row) {
    is MainRow.Continue -> row.entry.game.shownName
    is MainRow.Pin -> row.entry.game.shownName
    is MainRow.Shelf -> row.entry.game.shownName
    MainRow.MonthCard -> "This month"
    MainRow.MostPlayedCard -> stats.top?.let { homeStripTitle(it.name) } ?: "Most played"
    MainRow.AllGames -> "All games"
    is MainRow.PinnedTool -> row.row.label
    is MainRow.MoreTools -> "Pinned tools"
    MainRow.PickAGame -> HOME_WELCOME
    is MainRow.System -> row.system.displayName
    is MainRow.Collection -> row.name
    is MainRow.Tool -> row.row.label
}

/**
 * The facts line under the name: the [console], the play [time] (by the clock) and when it was [played] last, the
 * [achievements] earned of all (by the trophy), then [extra] words. Any part may be missing.
 */
data class HomeFacts(
    val console: String?, val time: String?, val achievements: Pair<Int, Int>?, val extra: List<String> = emptyList(), val played: String? = null,
) {
    /** Nothing to show: no console, time, achievements or words. */
    fun isEmpty(): Boolean = console == null && time == null && achievements == null && extra.isEmpty()
}

/**
 * [row]'s facts. A game: its console, its play time with when it was last played ([whenText] at [now]; none without
 * [now]), its achievements (signed in, a set to earn); one never played says so instead. This month: the month's time, achievements and days played. Most played: its game's ([info], its
 * [topConsole]). All games and Welcome: the library's [games] and [consoles]. A pinned tool: what kind it is.
 */
internal fun homeFacts(
    row: MainRow, info: GameInfo?, stats: HomeStats, signedIn: Boolean,
    games: Int = 0, consoles: Int = 0, topConsole: String? = null, now: Long? = null,
): HomeFacts = when (row) {
    is MainRow.Continue, is MainRow.Pin, is MainRow.Shelf -> {
        val entry = when (row) { is MainRow.Continue -> row.entry; is MainRow.Pin -> row.entry; else -> (row as MainRow.Shelf).entry }
        if (row is MainRow.Shelf && row.shelf == HomeShelf.NOT_STARTED) HomeFacts(entry.system.displayName, null, null, listOf("Not played yet"))
        else HomeFacts(
            entry.system.displayName, gameTime(info), info?.ra?.takeIf { signedIn && it.total > 0 }?.let { it.unlocked to it.total },
            played = lastPlayed(info, now),
        )
    }
    MainRow.MonthCard -> HomeFacts(
        null, homeStrip(stats).played, null,
        listOfNotNull(stats.unlocks?.takeIf { signedIn }?.let { "$it achievements" }, "${stats.days.count { it > 0L }} of ${stats.days.size} days"),
    )
    MainRow.MostPlayedCard -> HomeFacts(
        topConsole, gameTime(info), info?.ra?.takeIf { signedIn && it.total > 0 }?.let { it.unlocked to it.total },
        played = lastPlayed(info, now),
    )
    MainRow.AllGames -> HomeFacts(null, null, null, listOf("$games games", "$consoles consoles"))
    MainRow.PickAGame -> HomeFacts(null, null, null, listOf("$games games ready"))
    is MainRow.PinnedTool -> HomeFacts(null, null, null, listOf(if (row.row.appId != null) "Android app" else "Tool"))
    is MainRow.MoreTools -> HomeFacts(null, null, null, listOf("${row.count} more"))
    is MainRow.System, is MainRow.Collection, is MainRow.Tool -> HomeFacts(null, null, null)
}

private fun gameTime(info: GameInfo?): String? = info?.totalMs?.takeIf { it > 0L }?.let(GameTimeFormat::duration)

/**
 * Why [row] is on Home, for Home Grid's name line in place of its details (the Games tab has those): Continue, a pin,
 * a shelf's reason with the one fact that backs it (Most played's play time, when a New game was added, when a Pick
 * up again game was last played, at [now]), the Most played card's (its time is on the card), This month's days
 * played, a pinned tool.
 * Null for the rest (All games, Pick a game, "+N"), which keep their facts.
 */
internal fun homeReason(row: MainRow, info: GameInfo?, stats: HomeStats, now: Long): String? = when (row) {
    is MainRow.Continue -> "Pick up where you left off"
    is MainRow.Pin -> "Pinned"
    is MainRow.Shelf -> when (row.shelf) {
        HomeShelf.MOST_PLAYED -> listOfNotNull("Most played", gameTime(info)).joinToString(INFO_SEPARATOR)
        HomeShelf.NEW -> row.entry.game.firstSeen?.let { "Added " + whenText(now, it).lowerFirst() } ?: HomeShelf.NEW.label
        HomeShelf.NOT_STARTED -> "Not started yet"
        HomeShelf.PICK_UP -> info?.lastPlayedAt?.let { "Last played " + whenText(now, it).lowerFirst() } ?: HomeShelf.PICK_UP.label
    }
    MainRow.MostPlayedCard -> "Most played this month"   // the card shows the month's time
    // The card shows the month's time; its line says how often.
    MainRow.MonthCard -> "Played on ${stats.days.count { it > 0L }} of ${stats.days.size} days"
    is MainRow.PinnedTool -> "Pinned tool"
    else -> null
}

private fun String.lowerFirst(): String = replaceFirstChar { it.lowercase() }

/**
 * Home Grid's facts for [row]: its console (none on a [small] screen) and [homeReason]; a row without a reason keeps
 * its [homeFacts] ([details]).
 */
internal fun homeReasonFacts(row: MainRow, reason: String?, details: HomeFacts, topConsole: String?, small: Boolean): HomeFacts {
    reason ?: return details
    val console = when (row) {
        is MainRow.Continue -> row.entry.system.displayName
        is MainRow.Pin -> row.entry.system.displayName
        is MainRow.Shelf -> row.entry.system.displayName
        MainRow.MostPlayedCard -> topConsole
        else -> null
    }
    return HomeFacts(console.takeIf { !small }, null, null, listOf(reason))
}

/** When a played game ([gameTime]) was last played, at [now]; none for a game with no play time. */
private fun lastPlayed(info: GameInfo?, now: Long?): String? =
    if (gameTime(info) == null || now == null) null else info?.lastPlayedAt?.let { whenText(now, it) }

// The badges' glyphs, 24-unit paths (filled unless [HomeGlyph.stroke]).
private class HomeGlyph(val path: String, val stroke: Boolean = false)

private val GLYPHS = mapOf(
    HomeKind.CONTINUE to HomeGlyph("M8 5.5l11 6.5-11 6.5z"),
    HomeKind.PINNED to HomeGlyph("M12 16v6M8 3h8l-1.5 6 3.5 4H6l3.5-4z", stroke = true),
    HomeKind.MOST_PLAYED to HomeGlyph("M12 22a7 7 0 0 0 7-7c0-5-5-7-6-13-3 3-8 7-8 13a7 7 0 0 0 7 7z"),
    HomeKind.NEW to HomeGlyph("M12 2l2.6 7.4L22 12l-7.4 2.6L12 22l-2.6-7.4L2 12l7.4-2.6z"),
    HomeKind.NOT_STARTED to HomeGlyph("M12 5a7 7 0 1 0 0.01 0z", stroke = true),
    HomeKind.PICK_UP to HomeGlyph("M4 12a8 8 0 1 0 2.4-5.7M4 4v4h4", stroke = true),
    HomeKind.THIS_MONTH to HomeGlyph("M12 3a9 9 0 1 0 0.01 0zM12 7v5l3 2", stroke = true),
    HomeKind.ALL_GAMES to HomeGlyph("M4 4h7v7H4zM13 4h7v7h-7zM4 13h7v7H4zM13 13h7v7h-7z"),
    HomeKind.WELCOME to HomeGlyph("M12 2l2.6 7.4L22 12l-7.4 2.6L12 22l-2.6-7.4L2 12l7.4-2.6z"),
    HomeKind.TOOL to HomeGlyph("M12 5v14M5 12h14", stroke = true),
)

/** A badge's [kind] glyph at [size] in [color] ([HomeKindBadge]; the List's tags draw it too). */
@Composable
internal fun HomeKindGlyph(kind: HomeKind, size: Dp, color: Color, modifier: Modifier = Modifier) {
    val glyph = GLYPHS.getValue(kind)
    val path = remember(glyph) { PathParser().parsePathString(glyph.path).toPath() }
    Canvas(modifier.size(size)) {
        scale(this.size.width / 24f, this.size.height / 24f, pivot = androidx.compose.ui.geometry.Offset.Zero) {
            if (glyph.stroke) drawPath(path, color, style = Stroke(2.6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            else drawPath(path, color)
        }
    }
}

/** Why a row is on Home: the accent disc and its black glyph, [size] across; a pinned tool's own icon instead. */
@Composable
internal fun HomeKindBadge(kind: HomeKind, size: Dp = 26.dp, toolKind: ToolKind? = null, modifier: Modifier = Modifier) {
    Box(modifier.size(size).clip(CircleShape).background(LocalNxColors.current.accent), contentAlignment = Alignment.Center) {
        if (toolKind != null) Image(painterResource(toolIcon(toolKind)), null, Modifier.size(size * 0.55f), colorFilter = ColorFilter.tint(Color.Black))
        else HomeKindGlyph(kind, size * 0.55f, Color.Black)
    }
}

/**
 * The selection's details on one line under the tab words: a small badge ([kind], [toolKind]), the [name] (16 sp,
 * accent, ellipsized first) and its [facts] (12 sp, the console alone where the whole line doesn't fit). [nameOnly]: a
 * small screen, where the badge and facts crowd the name out.
 */
@Composable
internal fun HomeDetailsLine(
    name: String, kind: HomeKind, facts: HomeFacts, modifier: Modifier = Modifier, toolKind: ToolKind? = null, nameOnly: Boolean = false,
    badge: Boolean = true,   // false: Home Grid, whose facts say why the row is there in its place
) {
    val colors = LocalNxColors.current
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!nameOnly && badge) HomeKindBadge(kind, size = 16.dp, toolKind = toolKind)
        Layout(
            content = {
                Text(
                    name, color = colors.accent, fontFamily = LocalNxFont.current, fontWeight = FontWeight.SemiBold, fontSize = homeSp(16f),
                    lineHeight = homeSp(20f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    // The line's spare height split evenly over and under the glyphs, so the name sits in the middle of its line.
                    style = TextStyle(lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)),
                )
                // At the name's size: one line, the name told apart by its accent, not by a smaller line beside it, and
                // parted from it by the separator dot, as the facts' own segments are.
                if (!nameOnly && !facts.isEmpty()) Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        INFO_SEPARATOR, color = colors.hint, fontFamily = LocalNxFont.current, fontWeight = FontWeight.SemiBold, fontSize = homeSp(16f),
                        lineHeight = homeSp(20f), maxLines = 1, softWrap = false,
                        style = TextStyle(lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)),
                    )
                    HomeFactsRow(facts, colors.listText, size = 16f)
                }
            },
        ) { ms, c ->
            // The name takes what it needs, the facts the rest; on a line too short for both, the name keeps at least
            // half and the facts fall back to their short form ([HomeFactsRow]).
            val room = c.maxWidth
            val nameWant = ms[0].maxIntrinsicWidth(c.maxHeight)
            val factsWant = ms.getOrNull(1)?.maxIntrinsicWidth(c.maxHeight) ?: 0
            val nameMax = if (nameWant + factsWant <= room) nameWant else maxOf(room - factsWant, room / 2).coerceAtMost(nameWant)
            val n = ms[0].measure(c.copy(minWidth = 0, maxWidth = nameMax.coerceAtLeast(0)))
            val f = ms.getOrNull(1)?.measure(c.copy(minWidth = 0, maxWidth = (room - n.width).coerceAtLeast(0)))
            val h = maxOf(n.height, f?.height ?: 0)
            layout(n.width + (f?.width ?: 0), h) {
                n.place(0, (h - n.height) / 2)
                f?.place(n.width, (h - f.height) / 2)
            }
        }
    }
}

/**
 * Home Grid's name line on a small screen: the [name] (16 sp on 20, accent) over its [reason] facts (12 sp on 16), each
 * one line, ellipsized; the name alone without a reason.
 */
@Composable
internal fun HomeNameOverReason(name: String, reason: HomeFacts?, modifier: Modifier = Modifier) {
    val colors = LocalNxColors.current
    Column(modifier) {
        Text(
            name, color = colors.accent, fontFamily = LocalNxFont.current, fontWeight = FontWeight.SemiBold, fontSize = homeSp(16f),
            lineHeight = homeSp(20f), maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = TextStyle(lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)),
        )
        if (reason != null) HomeFactsRow(reason, colors.listText)
    }
}

/**
 * Everything to read about the selection, at the top: the badge centred across the [name] (18 sp, accent, one line)
 * and its [facts] line (12 sp; values in the ink, the rest grey). [centred]: the Carousel's tablet face, under the card.
 */
@Composable
internal fun HomeTopBlock(name: String, kind: HomeKind, facts: HomeFacts, modifier: Modifier = Modifier, toolKind: ToolKind? = null) {
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        HomeKindBadge(kind, toolKind = toolKind)
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                name, color = colors.accent, fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = homeSp(18f), lineHeight = homeSp(20f),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            HomeFactsRow(facts, colors.listText)
        }
    }
}

/** Whether the facts line shows whole: its [fullWidth] (px, unbounded) fits its [room]; else the console alone. */
internal fun homeFactsWhole(fullWidth: Int, room: Int): Boolean = fullWidth <= room

/**
 * [facts] on one line ([HomeFactsWords]); where they don't fit their room ([homeFactsWhole]: a cover screen's narrow
 * top, short of its icons), the console alone, or for a reason line ([homeReasonFacts]: words, no time) the reason
 * alone. A line with no console keeps its words, the last ellipsizing.
 */
@Composable
internal fun HomeFactsRow(facts: HomeFacts, ink: Color, size: Float = 12f) {
    if (facts.console == null) return HomeFactsWords(facts, ink, size)
    val short = if (facts.time == null && facts.extra.isNotEmpty()) facts.copy(console = null) else HomeFacts(facts.console, null, null)
    Layout(content = { HomeFactsWords(facts, ink, size); HomeFactsWords(short, ink, size) }) { ms, c ->
        val whole = homeFactsWhole(ms[0].maxIntrinsicWidth(c.maxHeight), c.maxWidth)
        val shown = ms[if (whole) 0 else 1].measure(c.copy(minWidth = 0))
        layout(shown.width, shown.height) { shown.place(0, 0) }
    }
}

/** [facts] on one line, 14 dp apart: the console, the clock and time (then "· <when played>"), the trophy and "n of m", the extra words. */
@Composable
private fun HomeFactsWords(facts: HomeFacts, ink: Color, size: Float) {
    val font = LocalNxFont.current
    @Composable fun word(text: String, color: Color, modifier: Modifier = Modifier) = Text(
        text, color = color, fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = homeSp(size), lineHeight = homeSp(size + 4),
        maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, modifier = modifier,
        style = TextStyle(lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)),
    )
    val grey = LocalNxColors.current.hint
    @Composable fun icon(kind: ToolKind) = Image(painterResource(toolIcon(kind)), null, Modifier.size(size.dp), colorFilter = ColorFilter.tint(grey))
    // A reason line ([homeReasonFacts]: words, no time or achievements): the console and the words parted by the dot,
    // as a caption's segments are.
    if (facts.console != null && facts.time == null && facts.achievements == null && facts.extra.isNotEmpty()) {
        return word((listOf(facts.console) + facts.extra).joinToString(INFO_SEPARATOR), grey)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        facts.console?.let { word(it, grey) }
        facts.time?.let { t ->
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                icon(ToolKind.GAME_TIME)
                Row { word(t, ink); facts.played?.let { word(INFO_SEPARATOR + it, grey) } }
            }
        }
        facts.achievements?.let { (n, m) ->
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) { icon(ToolKind.RETRO_ACHIEVEMENTS); word("$n", ink); word("of $m", grey) }
        }
        // The last words give way first: they ellipsize where the line runs out.
        facts.extra.forEach { word(it, grey, Modifier.weight(1f, fill = false)) }
    }
}

/** The tablet's details line: the [console], then the [stored] genre, year and publisher, those it has. */
internal fun homeTvLine(console: String?, stored: StoredGameInfo?): String =
    listOfNotNull(console, stored?.genre, stored?.year, stored?.publisher).map { it.trim() }.filter { it.isNotEmpty() }.joinToString(" · ")

private const val TV_NONE = "\u2014"

/** The tablet's three big stats for a game ([info] at [now]): played, achievements (signed in), last played. */
internal fun homeTvStats(info: GameInfo?, signedIn: Boolean, now: Long): List<Pair<String, String>> = listOfNotNull(
    "PLAYED" to (info?.totalMs?.takeIf { it > 0L }?.let(GameTimeFormat::duration) ?: TV_NONE),
    ("ACHIEVEMENTS" to (info?.ra?.takeIf { it.total > 0 }?.let { "${it.unlocked} of ${it.total}" } ?: TV_NONE)).takeIf { signedIn },
    "LAST PLAYED" to (info?.lastPlayedAt?.let { whenText(now, it) } ?: "Never"),
)

/** A kind's word over the tablet's name. */
internal val HomeKind.word: String get() = when (this) {
    HomeKind.CONTINUE -> "Continue"
    HomeKind.PINNED -> "Pinned"
    HomeKind.MOST_PLAYED -> "Most played"
    HomeKind.NEW -> "New"
    HomeKind.NOT_STARTED -> "Not started"
    HomeKind.PICK_UP -> "Pick up again"
    HomeKind.THIS_MONTH -> "This month"
    HomeKind.ALL_GAMES -> "All games"
    HomeKind.TOOL -> "Tool"
    HomeKind.WELCOME -> "Welcome"
}
