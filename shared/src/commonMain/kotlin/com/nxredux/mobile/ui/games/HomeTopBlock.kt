package com.nxredux.mobile.ui.games

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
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
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nxredux.mobile.gametime.GameTimeFormat
import com.nxredux.mobile.scraper.StoredGameInfo
import com.nxredux.mobile.ui.GameInfo
import com.nxredux.mobile.ui.HomeStats
import com.nxredux.mobile.ui.HomeView
import com.nxredux.mobile.ui.INFO_SEPARATOR
import com.nxredux.mobile.ui.InfoKind
import com.nxredux.mobile.ui.InfoLine
import com.nxredux.mobile.ui.MainRow
import com.nxredux.mobile.ui.ToolKind
import com.nxredux.mobile.ui.components.NxTagKind
import com.nxredux.mobile.ui.components.NxTagPill
import com.nxredux.mobile.ui.components.nxTagRowHeight
import com.nxredux.mobile.ui.components.nxTagSize
import com.nxredux.mobile.ui.consolesLabel
import com.nxredux.mobile.ui.gameInfoLines
import com.nxredux.mobile.ui.gamesLabel
import com.nxredux.mobile.ui.homeStrip
import com.nxredux.mobile.ui.homeStripTitle
import com.nxredux.mobile.ui.layouts.HomeShelf
import com.nxredux.mobile.ui.layouts.HomeUnits
import com.nxredux.mobile.ui.layouts.InfoShown
import com.nxredux.mobile.ui.layouts.TitleShown
import com.nxredux.mobile.ui.layouts.homeDetailsHeight
import com.nxredux.mobile.ui.layouts.homeDetailsTop
import com.nxredux.mobile.ui.layouts.homeNamePad
import com.nxredux.mobile.ui.listed
import com.nxredux.mobile.ui.theme.LocalNxColors
import com.nxredux.mobile.ui.theme.LocalNxFont
import com.nxredux.mobile.ui.theme.NxTextSizes
import com.nxredux.mobile.ui.theme.nxSelectionBlockFacts
import com.nxredux.mobile.ui.theme.nxSelectionName
import com.nxredux.mobile.ui.whenText
import org.jetbrains.compose.resources.painterResource

enum class HomeKind { CONTINUE, PINNED, MOST_PLAYED, NEW, NOT_STARTED, PICK_UP, THIS_MONTH, ALL_GAMES, TOOL, WELCOME, TRY, OTHERS, RECENT }

internal fun homeKindOf(row: MainRow): HomeKind? = when (row) {
    is MainRow.Continue -> HomeKind.CONTINUE
    is MainRow.Pin -> HomeKind.PINNED
    is MainRow.Shelf -> when (row.shelf) {
        HomeShelf.NEW -> HomeKind.NEW
        HomeShelf.NOT_STARTED -> HomeKind.NOT_STARTED
        HomeShelf.PICK_UP -> HomeKind.PICK_UP
        HomeShelf.MOST_PLAYED -> HomeKind.MOST_PLAYED
        HomeShelf.TRY -> HomeKind.TRY
        HomeShelf.RECENT -> HomeKind.RECENT
    }
    MainRow.MonthCard -> HomeKind.THIS_MONTH
    MainRow.MostPlayedCard -> HomeKind.MOST_PLAYED
    MainRow.AllGames -> HomeKind.ALL_GAMES
    MainRow.ShowOthers -> HomeKind.OTHERS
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
    MainRow.ShowOthers -> SHOW_OTHERS
    is MainRow.PinnedTool -> row.row.label
    is MainRow.MoreTools -> "Pinned apps"
    MainRow.PickAGame -> HOME_WELCOME
    is MainRow.System -> row.system.displayName
    is MainRow.Collection -> row.name
    is MainRow.Tool -> row.row.label
}

internal fun homeTopBadge(row: MainRow, view: HomeView): String? =
    row.listed()?.game?.badge ?: view.top?.game?.badge.takeIf { row == MainRow.MostPlayedCard }

data class HomeFacts(
    val console: String?, val time: String? = null, val extra: List<String> = emptyList(),
) {
    fun isEmpty(): Boolean = console == null && time == null && extra.isEmpty()
}

internal fun homeFacts(
    row: MainRow, stats: HomeStats, signedIn: Boolean,
    games: Int = 0, consoles: Int = 0, topConsole: String? = null,
): HomeFacts = when (row) {
    is MainRow.Continue -> HomeFacts(row.entry.system.displayName)
    is MainRow.Pin -> HomeFacts(row.entry.system.displayName)
    is MainRow.Shelf -> HomeFacts(row.entry.system.displayName)
    MainRow.MonthCard -> HomeFacts(
        null, homeStrip(stats).played,
        listOfNotNull(stats.unlocks?.takeIf { signedIn }?.let { "$it achievements" }, "${stats.days.count { it > 0L }} of ${stats.days.size} days"),
    )
    MainRow.MostPlayedCard -> HomeFacts(topConsole)
    MainRow.AllGames -> HomeFacts(null, extra = listOf(gamesLabel(games), consolesLabel(consoles)))
    MainRow.ShowOthers -> HomeFacts(null, extra = listOf(SHOW_OTHERS_LINE))
    MainRow.PickAGame -> HomeFacts(null, extra = listOf(homeWelcomeTitle(games)))
    is MainRow.PinnedTool -> HomeFacts(null, extra = listOf(if (row.row.appId != null) "Android app" else "App"))
    is MainRow.MoreTools -> HomeFacts(null, extra = listOf(homeMoreLabel(row.count)))
    is MainRow.System, is MainRow.Collection, is MainRow.Tool -> HomeFacts(null)
}

internal const val BROWSE_ALL_GAMES = "Browse all games"
internal const val SHOW_OTHERS = "Show others"
private const val SHOW_OTHERS_LINE = "Other games to start with"

/** The name on Home Grid's details of [row]. */
internal fun homeGridName(row: MainRow, stats: HomeStats): String =
    if (row == MainRow.AllGames) BROWSE_ALL_GAMES else homeTopName(row, stats)

/**
 * Home Grid's line under the name: a game's console, a suggestion's [genre], why it is here ([homeReason]) and its play
 * time. [narrow]: an upright screen, in fewer words.
 */
internal fun homeGridFacts(row: MainRow, info: GameInfo?, stats: HomeStats, now: Long, genre: String?, narrow: Boolean, console: Boolean = true): HomeFacts {
    val words = when (row) {
        is MainRow.Continue -> listOfNotNull(if (narrow) "Continue" else "Continue playing", gameTime(info))
        is MainRow.Pin -> listOfNotNull("Pinned", gameTime(info))
        is MainRow.Shelf ->
            if (row.shelf == HomeShelf.TRY) listOfNotNull(genre.takeIf { !narrow }, homeReason(row, info, stats, now))
            else listOfNotNull(homeReason(row, info, stats, now), gameTime(info).takeIf { !narrow })
        MainRow.AllGames -> listOf("Every console and collection")
        MainRow.ShowOthers -> listOf(SHOW_OTHERS_LINE)
        else -> return homeReason(row, info, stats, now)?.let { HomeFacts(null, extra = listOf(it)) } ?: homeFacts(row, stats, signedIn = false)
    }
    return HomeFacts(row.listed()?.system?.displayName?.takeIf { console }, extra = words)
}

/** The first of a [stored] game's genres ("Action / Adventure"). */
internal fun firstGenre(stored: StoredGameInfo?): String? = stored?.genre?.split('/', ',')?.first()?.trim()?.ifEmpty { null }

/** [n] with its thousands apart ("1,240"). */
internal fun grouped(n: Int): String = n.toString().reversed().chunked(3).joinToString(",").reversed()

internal fun groupedGames(n: Int): String = if (n == 1) gamesLabel(1) else "${grouped(n)} games"

/** What "+N" stands for: the [count] pinned tools past the last place. */
internal fun homeMoreLabel(count: Int): String = "$count more"

private fun gameTime(info: GameInfo?): String? = info?.totalMs?.takeIf { it > 0L }?.let(GameTimeFormat::duration)

internal fun homeReason(row: MainRow, info: GameInfo?, stats: HomeStats, now: Long): String? = when (row) {
    is MainRow.Continue -> "Continue playing"
    is MainRow.Pin -> "Pinned"
    is MainRow.Shelf -> when (row.shelf) {
        HomeShelf.MOST_PLAYED -> listOfNotNull("Most played", gameTime(info)).joinToString(INFO_SEPARATOR)
        HomeShelf.NEW -> row.entry.game.firstSeen?.let { "Added " + whenText(now, it).lowerFirst() } ?: HomeShelf.NEW.label
        HomeShelf.NOT_STARTED -> "Not started yet"
        HomeShelf.PICK_UP -> info?.lastPlayedAt?.let { "Last played " + whenText(now, it).lowerFirst() } ?: HomeShelf.PICK_UP.label
        HomeShelf.TRY -> "Try this one"
        HomeShelf.RECENT -> info?.lastPlayedAt?.let { "Last played " + whenText(now, it).lowerFirst() } ?: "Played recently"
    }
    MainRow.MostPlayedCard -> "Most played this month"
    MainRow.MonthCard -> "Played on ${stats.days.count { it > 0L }} of ${stats.days.size} days"
    is MainRow.PinnedTool -> "Pinned app"
    else -> null
}

/**
 * Carousel Home's one line under the name: why the game is here with when or how long it was played, never what its
 * card says already (Most played's title and month's time). [info] as the settings show it ([homeShownGame]).
 */
internal fun homeCaptionLine(row: MainRow, info: GameInfo?, stats: HomeStats, now: Long): List<InfoLine> {
    val played = info?.lastPlayedAt?.let { whenText(now, it).lowerFirst() }
    fun facts(vararg kinds: InfoKind) = gameInfoLines(info, now, full = true).filter { it.kind in kinds }
    val reason = homeReason(row, info, stats, now)?.takeIf { it.isNotEmpty() }?.let { listOf(InfoLine(InfoKind.COUNT, it)) }.orEmpty()
    return when (row) {
        is MainRow.Continue -> reason + listOfNotNull(played?.let { InfoLine(InfoKind.COUNT, it) })
        is MainRow.Pin -> facts(InfoKind.TIME).ifEmpty { reason }
        MainRow.MostPlayedCard ->
            if (played != null) listOf(InfoLine(InfoKind.COUNT, "Last played $played"))
            else facts(InfoKind.ACHIEVEMENTS, InfoKind.NEXT).ifEmpty { reason }
        else -> reason
    }
}

/**
 * The name on Most played's card: none where the page [names] the selected item (the Grid's name line, the Carousel's
 * caption), so only with Page title's Name off and on two screens, where the top screen has the names.
 */
internal fun homeMostPlayedCardName(stats: HomeStats, names: Boolean): String? =
    if (names) null else homeTopName(MainRow.MostPlayedCard, stats)

/**
 * Why a game is on a vertical Carousel Home, without a time (the play time's row has it); null for Most played, whose
 * card says it, and for a card with no game, which has its own under the name.
 */
internal fun homeStackReason(row: MainRow, stats: HomeStats, now: Long): String? =
    if (row is MainRow.Continue || row is MainRow.Pin || row is MainRow.Shelf) homeReason(row, null, stats, now)?.ifEmpty { null } else null

/**
 * A vertical Carousel Home's rows under the name: a game's [facts], or the reason of a card with no game. Most played's
 * card has the month's time, so its play time row says only when.
 */
internal fun homeStackInfo(row: MainRow, facts: List<InfoLine>, info: GameInfo?, stats: HomeStats, now: Long): List<InfoLine> = when (row) {
    is MainRow.Continue, is MainRow.Pin, is MainRow.Shelf -> facts
    MainRow.MostPlayedCard -> facts.mapNotNull { l ->
        if (l.kind != InfoKind.TIME) l else info?.lastPlayedAt?.let { l.copy(text = "Last played " + whenText(now, it).lowerFirst()) }
    }
    else -> homeReason(row, info, stats, now)?.let { listOf(InfoLine(InfoKind.COUNT, it)) }.orEmpty()
}

private fun String.lowerFirst(): String = replaceFirstChar { it.lowercase() }

internal fun homeShownGame(info: GameInfo?, shown: InfoShown): GameInfo? = info?.let {
    it.copy(
        ra = it.ra.takeIf { shown.achievements },
        totalMs = it.totalMs.takeIf { shown.playTime }, lastPlayedAt = it.lastPlayedAt.takeIf { shown.playTime },
    )
}

// 24-unit SVG paths (filled unless stroke = true).
private class HomeGlyph(val path: String, val stroke: Boolean = false)

private val GLYPHS = mapOf(
    HomeKind.CONTINUE to HomeGlyph("M8 5.5l11 6.5-11 6.5z"),
    HomeKind.PINNED to HomeGlyph("M12 16v6M8 3h8l-1.5 6 3.5 4H6l3.5-4z", stroke = true),
    HomeKind.MOST_PLAYED to HomeGlyph("M12 22a7 7 0 0 0 7-7c0-5-5-7-6-13-3 3-8 7-8 13a7 7 0 0 0 7 7z"),
    HomeKind.NEW to HomeGlyph("M12 2l2.6 7.4L22 12l-7.4 2.6L12 22l-2.6-7.4L2 12l7.4-2.6z"),
    HomeKind.NOT_STARTED to HomeGlyph("M12 5a7 7 0 1 0 0.01 0z", stroke = true),
    HomeKind.PICK_UP to HomeGlyph("M4 12a8 8 0 1 0 2.4-5.7M4 4v4h4", stroke = true),
    HomeKind.RECENT to HomeGlyph("M4 12a8 8 0 1 0 2.4-5.7M4 4v4h4", stroke = true),
    HomeKind.THIS_MONTH to HomeGlyph("M12 3a9 9 0 1 0 0.01 0zM12 7v5l3 2", stroke = true),
    HomeKind.ALL_GAMES to HomeGlyph("M4 4h7v7H4zM13 4h7v7h-7zM4 13h7v7H4zM13 13h7v7h-7z"),
    HomeKind.WELCOME to HomeGlyph("M12 2l2.6 7.4L22 12l-7.4 2.6L12 22l-2.6-7.4L2 12l7.4-2.6z"),
    HomeKind.TOOL to HomeGlyph("M12 5v14M5 12h14", stroke = true),
    HomeKind.TRY to HomeGlyph("M12 2l2.6 7.4L22 12l-7.4 2.6L12 22l-2.6-7.4L2 12l7.4-2.6z"),
    HomeKind.OTHERS to HomeGlyph("M3 6h4l10 12h4M3 18h4l3-3.6M14 9.6l3-3.6h4M18 3l3 3-3 3M18 15l3 3-3 3", stroke = true),
)

@Composable
internal fun HomeKindGlyph(kind: HomeKind, size: Dp, color: Color, modifier: Modifier = Modifier) =
    HomeGlyphIcon(GLYPHS.getValue(kind), size, color, modifier)

/** Books on a shelf: Browse all games. */
private val SHELF_GLYPH = HomeGlyph("M4 4v16M9 4v16M14 4.6l5.4 15M2.5 20h19", stroke = true)

/** The icon of Home Grid's Browse all games or Show others ([row]). */
@Composable
internal fun HomeActionGlyph(row: MainRow, size: Dp, color: Color, modifier: Modifier = Modifier) =
    HomeGlyphIcon(if (row == MainRow.AllGames) SHELF_GLYPH else GLYPHS.getValue(HomeKind.OTHERS), size, color, modifier, stroke = 2f)

@Composable
private fun HomeGlyphIcon(glyph: HomeGlyph, size: Dp, color: Color, modifier: Modifier = Modifier, stroke: Float = 2.6f) {
    val path = remember(glyph) { PathParser().parsePathString(glyph.path).toPath() }
    Canvas(modifier.size(size)) {
        scale(this.size.width / 24f, this.size.height / 24f, pivot = androidx.compose.ui.geometry.Offset.Zero) {
            if (glyph.stroke) drawPath(path, color, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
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

internal fun Modifier.homeNameLine(u: HomeUnits, start: Dp, end: Dp): Modifier =
    fillMaxWidth().offset(y = homeDetailsTop(u).dp).height(homeDetailsHeight(u).dp).padding(bottom = homeNamePad(u).dp, start = start, end = end)

/** The selection's name on a name line, in the accent, with its [badge] after it: one row ([homeNameRowPx]) at any size. */
@Composable
internal fun HomeNameText(text: String, modifier: Modifier = Modifier, badge: String? = null) {
    val color = LocalNxColors.current.accent
    val size = nxSelectionName()
    if (badge == null) {
        HomeNameLineText(text, color, size, modifier)
    } else {
        Row(modifier, verticalAlignment = Alignment.CenterVertically) {
            HomeNameLineText(text, color, size, Modifier.weight(1f, fill = false))
            val tagRow = nxTagRowHeight(size, LocalDensity.current, wholeLine = HOME_NAME_LINE)   // [CENTRED_LINES] keeps the line whole
            Spacer(Modifier.width(nxTagSize(tagRow).gap))
            NxTagPill(badge, kind = NxTagKind.NAME_BADGE, rowHeight = tagRow)
        }
    }
}

/** The grey words that follow the name on its line (a separator, the place): the selection's facts, never cut. */
@Composable
internal fun HomeNameLineWord(text: String) =
    HomeNameLineText(text, LocalNxColors.current.hint, NxTextSizes.selectionFacts(), softWrap = false, overflow = TextOverflow.Clip)

@Composable
private fun HomeNameLineText(
    text: String, color: Color, size: TextUnit, modifier: Modifier = Modifier, softWrap: Boolean = true, overflow: TextOverflow = TextOverflow.Ellipsis,
) {
    val style = homeNameLineStyle(size)
    Text(text, color = color, maxLines = 1, softWrap = softWrap, overflow = overflow, modifier = modifier.heldToRow(homeNameRowPx()), style = style)
}

@Composable
private fun homeNameLineStyle(size: TextUnit): TextStyle = CENTRED_LINES.copy(
    fontFamily = LocalNxFont.current, fontWeight = FontWeight.SemiBold, fontSize = size, lineHeight = HOME_NAME_LINE,
)

/**
 * The name line's row, px: what a line of [HOME_NAME_ROW_TEXT] measures in the line's style. An untrimmed line is never
 * drawn shorter than the font's own, so that, not [HOME_NAME_LINE], is the row the fixed band holds; measured, not
 * computed, so it is the text engine's own rounding.
 */
@Composable
private fun homeNameRowPx(): Int {
    val measurer = rememberTextMeasurer()
    val style = homeNameLineStyle(HOME_NAME_ROW_TEXT)
    return remember(measurer, style, LocalDensity.current) { measurer.measure("A", style, maxLines = 1).size.height }
}

/**
 * A one-line text takes exactly [row] px, drawn centred on it: a larger name's taller line adds nothing to the band,
 * and every text of the line, whatever its size, is centred by the same rounding.
 */
private fun Modifier.heldToRow(row: Int): Modifier = layout { measurable, c ->
    val text = measurable.measure(c.copy(minHeight = 0, maxHeight = Constraints.Infinity))
    layout(text.width, row) { text.place(0, (row - text.height) / 2) }
}

/**
 * The text size whose line is the name line's row: the band and everything under it are placed round that row, so it
 * stays this line's whatever sizes the name and the facts beside it are drawn at.
 */
private val HOME_NAME_ROW_TEXT = 16.sp
/** The line height the name line's texts ask for, whatever the name's size; the row they take is [homeNameRowPx]. */
private val HOME_NAME_LINE = 20.sp

private val CENTRED_LINES = TextStyle(lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None))

internal data class DetailsLineFit(val nameMax: Int, val dropConsole: Boolean)

internal fun fitDetailsLine(
    room: Int, nameWant: Int, fullFactsWant: Int, shortFactsWant: Int, hasConsole: Boolean,
): DetailsLineFit {
    if (nameWant + fullFactsWant <= room) return DetailsLineFit(nameWant.coerceIn(0, room), dropConsole = false)
    val factsWant = if (hasConsole) shortFactsWant else fullFactsWant
    val nameMax = if (nameWant + factsWant <= room) nameWant else maxOf(room - factsWant, room / 2).coerceAtMost(nameWant)
    return DetailsLineFit(nameMax.coerceIn(0, room), dropConsole = hasConsole)
}

@Composable
internal fun HomeDetailsLine(
    name: String, facts: HomeFacts, modifier: Modifier = Modifier,
    shown: TitleShown = TitleShown.ALL,
    badge: String? = null,
) {
    val colors = LocalNxColors.current
    val showFacts = !facts.isEmpty() && shown.count
    val hasConsole = showFacts && facts.console != null
    val shortFacts = if (hasConsole) facts.copy(console = null) else facts
    @Composable
    fun factsSlot(value: HomeFacts) {
        if (value.isEmpty()) Box(Modifier)
        else Row(verticalAlignment = Alignment.CenterVertically) {
            if (shown.name) HomeNameLineWord(INFO_SEPARATOR)
            HomeFactsWords(value, colors.listText, NxTextSizes.selectionFacts(), Modifier.heldToRow(homeNameRowPx()))
        }
    }
    Layout(
        modifier = modifier,
        content = {
            if (shown.name) HomeNameText(name, badge = badge) else Box(Modifier)
            if (showFacts) factsSlot(facts)
            if (hasConsole) factsSlot(shortFacts)
        },
    ) { ms, c ->
        val room = c.maxWidth
        val nameWant = ms[0].maxIntrinsicWidth(c.maxHeight)
        val fullFactsWant = if (showFacts) ms[1].maxIntrinsicWidth(c.maxHeight) else 0
        val shortFactsWant = if (hasConsole) ms[2].maxIntrinsicWidth(c.maxHeight) else fullFactsWant
        val fit = fitDetailsLine(room, nameWant, fullFactsWant, shortFactsWant, hasConsole)
        val n = ms[0].measure(c.copy(minWidth = 0, maxWidth = fit.nameMax))
        val factsMeasurable = when {
            !showFacts -> null
            fit.dropConsole -> ms[2].takeUnless { shortFacts.isEmpty() }
            else -> ms[1]
        }
        val f = factsMeasurable?.measure(c.copy(minWidth = 0, maxWidth = (room - n.width).coerceAtLeast(0)))
        val h = maxOf(n.height, f?.height ?: 0)
        layout(n.width + (f?.width ?: 0), h) {
            n.place(0, (h - n.height) / 2)
            f?.place(n.width, (h - f.height) / 2)
        }
    }
}

@Composable
internal fun HomeNameOverReason(name: String, reason: HomeFacts?, modifier: Modifier = Modifier, nameShown: Boolean = true, badge: String? = null) {
    val colors = LocalNxColors.current
    Column(modifier) {
        if (nameShown) HomeNameText(name, badge = badge)
        if (reason != null) HomeFactsRow(reason, colors.listText, nxSelectionBlockFacts())
    }
}

/** Falls back to console-only (or reason-only for reason lines) when the full facts row overflows. */
@Composable
internal fun HomeFactsRow(facts: HomeFacts, ink: Color, size: TextUnit) {
    if (facts.console == null) return HomeFactsWords(facts, ink, size)
    val short = if (facts.time == null && facts.extra.isNotEmpty()) facts.copy(console = null) else HomeFacts(facts.console)
    Layout(content = { HomeFactsWords(facts, ink, size); HomeFactsWords(short, ink, size) }) { ms, c ->
        val whole = ms[0].maxIntrinsicWidth(c.maxHeight) <= c.maxWidth
        val shown = ms[if (whole) 0 else 1].measure(c.copy(minWidth = 0))
        layout(shown.width, shown.height) { shown.place(0, 0) }
    }
}

@Composable
private fun HomeFactsWords(facts: HomeFacts, ink: Color, size: TextUnit, modifier: Modifier = Modifier) {
    val font = LocalNxFont.current
    @Composable fun word(text: String, color: Color, wordModifier: Modifier = Modifier) = Text(
        text, color = color, fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = size, lineHeight = (size.value + 4).sp,
        maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, modifier = wordModifier, style = CENTRED_LINES,
    )
    val grey = LocalNxColors.current.hint
    @Composable fun icon(kind: ToolKind) = Image(painterResource(toolIcon(kind)), null, Modifier.size(size.value.dp), colorFilter = ColorFilter.tint(grey))
    if (facts.console != null && facts.time == null && facts.extra.isNotEmpty()) {
        return word((listOf(facts.console) + facts.extra).joinToString(INFO_SEPARATOR), grey, modifier)
    }
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        facts.console?.let { word(it, grey) }
        facts.time?.let { t ->
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                icon(ToolKind.GAME_TIME)
                word(t, ink)
            }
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
    HomeKind.TRY -> "Try this"
    HomeKind.OTHERS -> SHOW_OTHERS
    HomeKind.RECENT -> HomeShelf.RECENT.label
}
