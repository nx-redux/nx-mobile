package com.nxredux.mobile.ui.nx

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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

enum class HomeKind { CONTINUE, PINNED, MOST_PLAYED, NEW, NOT_STARTED, PICK_UP, THIS_MONTH, ALL_GAMES, TOOL, WELCOME }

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

internal fun homeTopName(row: MainRow, stats: HomeStats): String = when (row) {
    is MainRow.Continue -> row.entry.game.shownName
    is MainRow.Pin -> row.entry.game.shownName
    is MainRow.Shelf -> row.entry.game.shownName
    MainRow.MonthCard -> "This month"
    MainRow.MostPlayedCard -> stats.top?.let { homeStripTitle(it.name) } ?: "Most played"
    MainRow.AllGames -> "All games"
    is MainRow.PinnedTool -> row.row.label
    is MainRow.MoreTools -> "Pinned apps"
    MainRow.PickAGame -> HOME_WELCOME
    is MainRow.System -> row.system.displayName
    is MainRow.Collection -> row.name
    is MainRow.Tool -> row.row.label
}

data class HomeFacts(
    val console: String?, val time: String?, val achievements: Pair<Int, Int>?, val extra: List<String> = emptyList(), val played: String? = null,
) {
    fun isEmpty(): Boolean = console == null && time == null && achievements == null && extra.isEmpty()
}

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
    is MainRow.PinnedTool -> HomeFacts(null, null, null, listOf(if (row.row.appId != null) "Android app" else "App"))
    is MainRow.MoreTools -> HomeFacts(null, null, null, listOf("${row.count} more"))
    is MainRow.System, is MainRow.Collection, is MainRow.Tool -> HomeFacts(null, null, null)
}

private fun gameTime(info: GameInfo?): String? = info?.totalMs?.takeIf { it > 0L }?.let(GameTimeFormat::duration)

internal fun homeReason(row: MainRow, info: GameInfo?, stats: HomeStats, now: Long): String? = when (row) {
    is MainRow.Continue -> "Continue playing"
    is MainRow.Pin -> "Pinned"
    is MainRow.Shelf -> when (row.shelf) {
        HomeShelf.MOST_PLAYED -> listOfNotNull("Most played", gameTime(info)).joinToString(INFO_SEPARATOR)
        HomeShelf.NEW -> row.entry.game.firstSeen?.let { "Added " + whenText(now, it).lowerFirst() } ?: HomeShelf.NEW.label
        HomeShelf.NOT_STARTED -> "Not started yet"
        HomeShelf.PICK_UP -> info?.lastPlayedAt?.let { "Last played " + whenText(now, it).lowerFirst() } ?: HomeShelf.PICK_UP.label
    }
    MainRow.MostPlayedCard -> "Most played this month"
    MainRow.MonthCard -> "Played on ${stats.days.count { it > 0L }} of ${stats.days.size} days"
    is MainRow.PinnedTool -> "Pinned app"
    else -> null
}

private fun String.lowerFirst(): String = replaceFirstChar { it.lowercase() }

internal fun homeShownGame(info: GameInfo?, shown: InfoShown): GameInfo? = info?.let {
    it.copy(
        ra = it.ra.takeIf { shown.achievements },
        totalMs = it.totalMs.takeIf { shown.playTime }, lastPlayedAt = it.lastPlayedAt.takeIf { shown.playTime },
    )
}

internal fun homeReasonFacts(row: MainRow, reason: String?, details: HomeFacts, topConsole: String?, small: Boolean, console: Boolean = true): HomeFacts {
    reason ?: return details
    val name = when (row) {
        is MainRow.Continue -> row.entry.system.displayName
        is MainRow.Pin -> row.entry.system.displayName
        is MainRow.Shelf -> row.entry.system.displayName
        MainRow.MostPlayedCard -> topConsole
        else -> null
    }
    return HomeFacts(name.takeIf { !small && console }, null, null, listOf(reason))
}

private fun lastPlayed(info: GameInfo?, now: Long?): String? =
    if (gameTime(info) == null || now == null) null else info?.lastPlayedAt?.let { whenText(now, it) }

// 24-unit SVG paths (filled unless stroke = true).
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

@Composable
internal fun HomeKindBadge(kind: HomeKind, size: Dp = 26.dp, toolKind: ToolKind? = null, modifier: Modifier = Modifier) {
    Box(modifier.size(size).clip(CircleShape).background(LocalNxColors.current.accent), contentAlignment = Alignment.Center) {
        if (toolKind != null) Image(painterResource(toolIcon(toolKind)), null, Modifier.size(size * 0.55f), colorFilter = ColorFilter.tint(Color.Black))
        else HomeKindGlyph(kind, size * 0.55f, Color.Black)
    }
}

@Composable
internal fun Modifier.homeNameLine(u: HomeUnits, start: Dp, end: Dp): Modifier =
    fillMaxWidth().offset(y = homeDetailsTop(u).dp).height(homeDetailsHeight(u).dp).pageFixed().padding(bottom = HOME_NAME_PAD.dp, start = start, end = end)

@Composable
internal fun HomeNameText(
    text: String, color: Color, modifier: Modifier = Modifier, softWrap: Boolean = true, overflow: TextOverflow = TextOverflow.Ellipsis,
) = Text(
    text, color = color, fontFamily = LocalNxFont.current, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 20.sp,
    maxLines = 1, softWrap = softWrap, overflow = overflow, modifier = modifier,
    style = CENTRED_LINES,
)

private val CENTRED_LINES = TextStyle(lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None))

@Composable
internal fun HomeDetailsLine(
    name: String, facts: HomeFacts, modifier: Modifier = Modifier,
    shown: TitleShown = TitleShown.ALL,
) {
    val colors = LocalNxColors.current
    Layout(
        modifier = modifier,
        content = {
            if (shown.name) HomeNameText(name, colors.accent) else Box(Modifier)
            if (!facts.isEmpty() && shown.count) Row(verticalAlignment = Alignment.CenterVertically) {
                if (shown.name) HomeNameText(INFO_SEPARATOR, colors.hint, softWrap = false, overflow = TextOverflow.Clip)
                HomeFactsRow(facts, colors.listText, size = 16f)
            }
        },
    ) { ms, c ->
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

@Composable
internal fun HomeNameOverReason(name: String, reason: HomeFacts?, modifier: Modifier = Modifier, nameShown: Boolean = true) {
    val colors = LocalNxColors.current
    Column(modifier) {
        if (nameShown) HomeNameText(name, colors.accent)
        if (reason != null) HomeFactsRow(reason, colors.listText)
    }
}

internal fun homeFactsWhole(fullWidth: Int, room: Int): Boolean = fullWidth <= room

/** Falls back to console-only (or reason-only for reason lines) when the full facts row overflows. */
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

@Composable
private fun HomeFactsWords(facts: HomeFacts, ink: Color, size: Float) {
    val font = LocalNxFont.current
    @Composable fun word(text: String, color: Color, modifier: Modifier = Modifier) = Text(
        text, color = color, fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = size.sp, lineHeight = (size + 4).sp,
        maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, modifier = modifier, style = CENTRED_LINES,
    )
    val grey = LocalNxColors.current.hint
    @Composable fun icon(kind: ToolKind) = Image(painterResource(toolIcon(kind)), null, Modifier.size(size.dp), colorFilter = ColorFilter.tint(grey))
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
        facts.extra.forEach { word(it, grey, Modifier.weight(1f, fill = false)) }
    }
}

internal fun homeTvLine(console: String?, stored: StoredGameInfo?): String =
    listOfNotNull(console, stored?.genre, stored?.year, stored?.publisher).map { it.trim() }.filter { it.isNotEmpty() }.joinToString(" · ")

private const val TV_NONE = "\u2014"

internal fun homeTvStats(info: GameInfo?, signedIn: Boolean, now: Long): List<Pair<String, String>> = listOfNotNull(
    "PLAYED" to (info?.totalMs?.takeIf { it > 0L }?.let(GameTimeFormat::duration) ?: TV_NONE),
    ("ACHIEVEMENTS" to (info?.ra?.takeIf { it.total > 0 }?.let { "${it.unlocked} of ${it.total}" } ?: TV_NONE)).takeIf { signedIn },
    "LAST PLAYED" to (info?.lastPlayedAt?.let { whenText(now, it) } ?: "Never"),
)

internal val HomeKind.word: String get() = when (this) {
    HomeKind.CONTINUE -> "Continue"
    HomeKind.PINNED -> "Pinned"
    HomeKind.MOST_PLAYED -> "Most played"
    HomeKind.NEW -> "New"
    HomeKind.NOT_STARTED -> "Not started"
    HomeKind.PICK_UP -> "Pick up again"
    HomeKind.THIS_MONTH -> "This month"
    HomeKind.ALL_GAMES -> "All games"
    HomeKind.TOOL -> "App"
    HomeKind.WELCOME -> "Welcome"
}
