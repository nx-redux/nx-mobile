package com.nxredux.mobile.ui.games

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import com.nxredux.mobile.ui.GENRE_JOIN
import com.nxredux.mobile.ui.INFO_SEPARATOR
import com.nxredux.mobile.ui.InfoKind
import com.nxredux.mobile.ui.InfoLine
import com.nxredux.mobile.ui.ToolKind
import com.nxredux.mobile.ui.components.LocalNxHintBarAlignEnd
import com.nxredux.mobile.ui.components.NX_HINT_BAR_PAD
import com.nxredux.mobile.ui.components.NX_SWITCHER_BAR_ALPHA
import com.nxredux.mobile.ui.components.NxTagKind
import com.nxredux.mobile.ui.components.NxTagPill
import com.nxredux.mobile.ui.components.nxPageInset
import com.nxredux.mobile.ui.components.nxPlainTap
import com.nxredux.mobile.ui.components.nxTagPlaceholder
import com.nxredux.mobile.ui.components.nxTagRowHeight
import com.nxredux.mobile.ui.components.nxTagSize
import com.nxredux.mobile.ui.components.nxTagWidthPx
import com.nxredux.mobile.ui.firstGenre
import com.nxredux.mobile.ui.genreParts
import com.nxredux.mobile.ui.genresThatFit
import com.nxredux.mobile.ui.menuEdge
import com.nxredux.mobile.ui.ownRow
import com.nxredux.mobile.ui.theme.LocalNxColors
import com.nxredux.mobile.ui.theme.LocalNxFont
import com.nxredux.mobile.ui.theme.NxTextSizes
import org.jetbrains.compose.resources.painterResource
import kotlin.math.pow

/**
 * A game list's Details panel toggle ([com.nxredux.mobile.ui.GameListFrame]'s panel icon action): a tap on the selected
 * game's caption (its name and info, [captionTap]) opens or closes the panel too. Null elsewhere: no tap target.
 */
internal val LocalCaptionTap = compositionLocalOf<State<(() -> Unit)?>?> { null }

/**
 * The selected game's caption as a tap target for [LocalCaptionTap], with no ripple; unchanged where none is provided.
 * Read here, so the panel coming or going with the highlighted game recomposes the caption alone.
 */
@Composable
internal fun Modifier.captionTap(): Modifier {
    val tap = LocalCaptionTap.current?.value ?: return this
    return nxPlainTap(onTap = tap)
}

/**
 * The selected item's info on one line (gameInfoLines' segments in order: the achievements with the trophy, the next
 * goal, the time), in grey, joined by [INFO_SEPARATOR], with a shadow so it reads over art (a fade sits behind). One
 * text, its icons inline, so the whole line ellipsizes at its end and no segment overflows another. [alignEnd]:
 * right-aligned.
 */
@Composable
private fun GameInfoBlock(lines: List<InfoLine>, alignEnd: Boolean, modifier: Modifier = Modifier, scale: Float = 1f) {
    if (lines.isEmpty()) return
    val colors = LocalNxColors.current
    val base = infoStyle()
    val style = base.copy(color = colors.hint, shadow = Shadow(color = colors.background, blurRadius = 6f), fontSize = base.fontSize * scale)
    val shown = remember(lines) { firstGenre(lines) }   // not fitted: the first genre
    val info = infoText(shown, colors.hint, style.fontSize, icon = ICON * scale)
    Text(
        info.text, modifier, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis,
        textAlign = if (alignEnd) TextAlign.End else TextAlign.Start, inlineContent = info.inlineContent,
    )
}

internal const val TROPHY = "trophy"   // the inline content id of the achievement segment's icon
internal const val CLOCK = "clock"   // the play time segment's, as Home's facts line

/** The inline content id of [genre]'s pill. */
internal fun genreId(genre: String): String = "genre:$genre"

private const val BADGE_ID = "badge"

/** A caption's name with its badge as a pill after it: the text, the pill's placeholder (to measure it as drawn) and content. */
internal class BadgedTitle(
    val text: AnnotatedString,
    val placeholders: List<AnnotatedString.Range<Placeholder>>,
    val inlineContent: Map<String, InlineTextContent>,
)

/**
 * [title] with [badge] as a tag pill ([NxTagPill] of [kind]: a name badge beside an accent name) after it; the plain [title] without a badge, null without a title.
 * The name gives way to the badge: one too long for [maxLines] lines of [style] in [maxWidthPx] is cut short with an
 * ellipsis before the pill, which always shows (it is what tells a pack from its plain ROM of the same name).
 */
@Composable
internal fun rememberBadgedTitle(
    title: String?, badge: String?, style: TextStyle, maxLines: Int, maxWidthPx: Int, kind: NxTagKind = NxTagKind.NAME_BADGE,
): BadgedTitle? {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val font = LocalNxFont.current
    return remember(title, badge, font, density, style, maxLines, maxWidthPx, kind) {
        when {
            title == null -> null
            badge == null -> BadgedTitle(AnnotatedString(title), emptyList(), emptyMap())
            else -> {
                // The tag's room after the name and a space (where a long name may break), the placeholder's start
                // making up the rest of the tag's gap.
                val row = nxTagRowHeight(style, density)
                val size = nxTagSize(row)
                val space = measurer.measure(" ", style, maxLines = 1).size.width
                val lead = (with(density) { size.gap.roundToPx() } - space).coerceAtLeast(0)
                val pill = nxTagWidthPx(badge, measurer, font, density, size)
                fun content(width: Int) = InlineTextContent(nxTagPlaceholder(width, size, density, PlaceholderVerticalAlign.TextCenter)) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterEnd) { NxTagPill(badge, kind = kind, rowHeight = row) }
                }
                val after = content(pill + lead)
                fun badged(name: String, ownLine: Boolean = false): BadgedTitle {
                    val content = if (ownLine) content(pill) else after
                    val text = buildAnnotatedString { append(name); append(if (ownLine) "\n" else " "); appendInlineContent(BADGE_ID, badge) }
                    return BadgedTitle(text, listOf(AnnotatedString.Range(content.placeholder, name.length + 1, text.length)), mapOf(BADGE_ID to content))
                }
                val constraints = Constraints(maxWidth = maxWidthPx.coerceAtLeast(0))
                fun laidOut(b: BadgedTitle) =
                    measurer.measure(b.text, style, TextOverflow.Clip, maxLines = maxLines, placeholders = b.placeholders, constraints = constraints)
                fun fits(b: BadgedTitle) = !laidOut(b).hasVisualOverflow
                if (maxWidthPx <= 0) badged(title)
                else {
                    val name = if (fits(badged(title))) title else ellipsizedToFit(title, title.length - 1) { fits(badged(it)) }
                    val drawn = badged(name)
                    // A pill wrapped under its name drops the gap, to start where the name does. A line break holds it
                    // there: without the gap it could fit back on the name's line, too close to it.
                    if (laidOut(drawn).startsLine(name.length + 1)) badged(name, ownLine = true) else drawn
                }
            }
        }
    }
}

/** Whether the character at [offset] is the first of a line other than the first. */
private fun TextLayoutResult.startsLine(offset: Int): Boolean =
    getLineForOffset(offset).let { it > 0 && getLineStart(it) == offset }

/**
 * The longest start of [text], [most] characters at most and its end trimmed, that [fits] with an ellipsis after it;
 * the ellipsis alone when none does.
 */
internal fun ellipsizedToFit(text: String, most: Int, fits: (String) -> Boolean): String {
    var lo = 0
    var hi = most
    while (lo < hi) {
        val mid = (lo + hi + 1) / 2
        if (fits(text.take(mid).trimEnd() + "\u2026")) lo = mid else hi = mid - 1
    }
    return text.take(lo).trimEnd() + "\u2026"
}

/**
 * [infoText]'s text: the segments joined by [INFO_SEPARATOR], the trophy's inline content ([TROPHY]) before the
 * achievements, the clock's ([CLOCK]) before the play time; every segment in the Text's own colour. A genre segment is its genres' pills ([genreId]), a space apart.
 */
internal fun infoAnnotatedString(lines: List<InfoLine>): AnnotatedString = buildAnnotatedString {
    lines.forEachIndexed { i, line ->
        if (i > 0) append(INFO_SEPARATOR)
        if (line.kind == InfoKind.ACHIEVEMENTS) appendInlineContent(TROPHY, "[trophy]")
        if (line.kind == InfoKind.TIME) appendInlineContent(CLOCK, "[clock]")
        if (line.kind == InfoKind.GENRE) genreParts(line.text).forEachIndexed { j, genre ->
            if (j > 0) append(" ")
            appendInlineContent(genreId(genre), genre)
        } else append(line.text)
    }
}

/** An info line as one text: [text] with its icons as inline content ([inlineContent]), for a Text to draw. */
internal class InfoText(val text: AnnotatedString, val inlineContent: Map<String, InlineTextContent>)

/**
 * The info [lines] (gameInfoLines' segments in order) joined by [INFO_SEPARATOR], an icon's segment (achievements, play
 * time) led by its icon ([icon], [tint]) and the 6 dp after it, inline, the next goal in the line's own colour, as the
 * rest: the title above stays the brightest text ([infoAnnotatedString]), a genre as solid tags ([NxTagKind.GENRE]) held to the line's height (its font [size]). One
 * builder for the switcher's info, the game list header and the Carousel and Backdrop captions.
 */
@Composable
internal fun infoText(lines: List<InfoLine>, tint: Color, size: TextUnit, icon: Dp = ICON): InfoText {
    val density = LocalDensity.current
    // Kept while the colours and sizes are the same (smooth scrolling at 120 Hz): each icon's inline content is one
    // instance, so a new line re-lays the text out without recomposing the icons.
    val inline = remember(tint, icon, density) {
        fun glyph(kind: ToolKind) = with(density) {
            InlineTextContent(Placeholder((icon + INFO_ICON_GAP).toSp(), icon.toSp(), PlaceholderVerticalAlign.TextCenter)) {
                Image(painterResource(toolIcon(kind)), null, Modifier.size(icon), colorFilter = ColorFilter.tint(tint))
            }
        }
        mapOf(TROPHY to glyph(ToolKind.RETRO_ACHIEVEMENTS), CLOCK to glyph(ToolKind.GAME_TIME))
    }
    val font = LocalNxFont.current
    val measurer = rememberTextMeasurer()
    val genres = remember(lines) { lines.filter { it.kind == InfoKind.GENRE }.flatMap { genreParts(it.text) } }
    val alpha = tint.alpha
    val pills = remember(genres, alpha, font, density, size) {
        val row = nxTagRowHeight(size, density)
        val tag = nxTagSize(row)
        genres.associate { g ->
            val width = nxTagWidthPx(g, measurer, font, density, tag)
            genreId(g) to InlineTextContent(nxTagPlaceholder(width, tag, density, PlaceholderVerticalAlign.TextCenter)) {
                NxTagPill(g, kind = NxTagKind.GENRE, rowHeight = row, alpha = alpha)
            }
        }
    }
    return remember(lines, inline, pills) { InfoText(infoAnnotatedString(lines), inline + pills) }
}

/** A game caption's info row as drawn: its segments, and the most lines it may wrap to before it ellipsizes. */
internal data class CaptionInfoRow(val lines: List<InfoLine>, val maxLines: Int = 1)

/** The most lines the next goal takes once it has a row of its own. */
internal const val CAPTION_NEXT_LINES = 2

/**
 * A game caption's info [rows] fitted to its width (pure: [widths] are each row measured on one line, px, the trophy
 * included, in [rows]' order, against [avail] px). A row that fits stays one line, as does one without a next goal. A
 * row too wide that ends in its next goal splits: the row less the goal on one line ("n of m" with its trophy), then
 * "Next: <name>" alone on up to [CAPTION_NEXT_LINES] lines, fewer if [spareLines] (the info lines of room left under the
 * caption's reserve) runs out. A row that is the next goal alone, too wide, likewise takes up to [CAPTION_NEXT_LINES]
 * lines, its first in the reserve. With no spare line a row stays one line and ellipsizes.
 */
internal fun fitCaptionRows(
    rows: List<List<InfoLine>>, widths: List<Float>, avail: Float, spareLines: Int,
): List<CaptionInfoRow> {
    var spare = spareLines
    return rows.flatMapIndexed { i, row ->
        val next = row.filter { it.ownRow }
        val head = row.filter { !it.ownRow }
        val width = widths.getOrElse(i) { 0f }
        // A next goal on a row of its own ([backdropCaptionRows]) too long for the width wraps onto the room left.
        if (head.isEmpty() && next.isNotEmpty() && width > avail && spare > 0) {
            val more = minOf(CAPTION_NEXT_LINES - 1, spare)
            spare -= more
            return@flatMapIndexed listOf(CaptionInfoRow(row, 1 + more))
        }
        if (width <= avail || next.isEmpty() || head.isEmpty() || spare <= 0) return@flatMapIndexed listOf(CaptionInfoRow(row))
        val lines = minOf(CAPTION_NEXT_LINES, spare)
        spare -= lines
        listOf(CaptionInfoRow(head), CaptionInfoRow(next, lines))
    }
}

/**
 * A game caption's info [rows], centred or as [style] aligns them, in grey with
 * its icons inline ([infoText]), [fitCaptionRows]-fitted to [avail] (the caption's width):
 * a trophy row too long for it puts "Next: <name>" on a line of its own, using only the [spare] height left under the
 * caption's reserve, so the row above never moves.
 * Measured once per row text, width and style.
 */
@Composable
internal fun CaptionInfoRows(rows: List<List<InfoLine>>, style: TextStyle, icon: Dp, avail: Dp, spare: Dp) =
    CaptionFittedRows(rememberFittedCaptionRows(rows, style, icon, avail, spare), style, icon)

/** [CaptionInfoRows]' rows as fitted ([fitCaptionRows]), for a caller that also measures them before drawing. */
@Composable
internal fun rememberFittedCaptionRows(
    rows: List<List<InfoLine>>, style: TextStyle, icon: Dp, avail: Dp, spare: Dp,
): List<CaptionInfoRow> {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val merged = LocalTextStyle.current.merge(style)
    val font = LocalNxFont.current
    return remember(rows, merged, icon, avail, spare, density, font) {
        with(density) {
            val iconW = (icon + INFO_ICON_GAP).toPx()   // infoText's placeholder, before the achievements and before the play time
            val tag = nxTagSize(nxTagRowHeight(infoLineSize(merged), density))
            val space = measurer.measure(" ", merged, maxLines = 1).size.width.toFloat()
            fun plain(row: List<InfoLine>): Float = measurer.measure(row.joinToString(INFO_SEPARATOR) { it.text }, merged, maxLines = 1, softWrap = false).size.width +
                row.count { it.kind == InfoKind.ACHIEVEMENTS || it.kind == InfoKind.TIME } * iconW
            fun pills(genres: List<String>): Float = genres.sumOf { nxTagWidthPx(it, measurer, font, density, tag) }.toFloat() + space * (genres.size - 1).coerceAtLeast(0)
            // A row's genres are pills: only those that fit beside the rest of the row are kept ([genresThatFit]).
            val fitted = rows.map { row ->
                val rest = row.filter { it.kind != InfoKind.GENRE }
                val restW = if (rest.isEmpty()) 0f else plain(rest + InfoLine(InfoKind.COUNT, ""))   // with the separator before the genre
                row.map { l ->
                    if (l.kind != InfoKind.GENRE) l else genreParts(l.text).let { g ->
                        val n = genresThatFit(g.map { pills(listOf(it)) }, space, avail.toPx() - restW)
                        l.copy(text = g.take(n).joinToString(GENRE_JOIN))
                    }
                }
            }
            val widths = fitted.map { row ->
                val genre = row.filter { it.kind == InfoKind.GENRE }
                if (genre.isEmpty()) return@map plain(row)
                val rest = row - genre.toSet()
                (if (rest.isEmpty()) 0f else plain(rest + InfoLine(InfoKind.COUNT, ""))) + pills(genre.flatMap { genreParts(it.text) })
            }
            val lineH = measurer.measure("A", merged, maxLines = 1).size.height.coerceAtLeast(1)
            fitCaptionRows(fitted, widths, avail.toPx(), (spare.toPx() / lineH).toInt())
        }
    }
}

/** [fitted] caption info rows ([rememberFittedCaptionRows]) drawn one under another, as [CaptionInfoRows] draws them. */
@Composable
internal fun CaptionFittedRows(fitted: List<CaptionInfoRow>, style: TextStyle, icon: Dp) {
    val colors = LocalNxColors.current
    for (row in fitted) {
        val info = infoText(row.lines, colors.hint, infoLineSize(LocalTextStyle.current.merge(style)), icon = icon)
        Text(
            info.text, color = colors.hint, maxLines = row.maxLines, overflow = TextOverflow.Ellipsis,
            inlineContent = info.inlineContent, style = style,
        )
    }
}

/** An info line's font size as its genre tags are sized by: [style]'s, or the facts' own where it sets none. */
private fun infoLineSize(style: TextStyle): TextUnit = if (style.fontSize.isSpecified) style.fontSize else NxTextSizes.selectionFacts()

/** The info lines' text style, without colour or shadow. */
@Composable
private fun infoStyle() = TextStyle(fontFamily = LocalNxFont.current, fontSize = NxTextSizes.selectionFacts())

private val ICON = 12.dp   // a segment's icon (the trophy, the clock)
private val INFO_ICON_GAP = 6.dp   // between a segment's icon (the trophy, the clock) and its text

/**
 * An eased fade of [ground] from [edgeAlpha] at one edge (the bottom, or the top with [fromTop]) to nothing at the
 * other, with no flat stretch: [easedFadeAlpha] over [EASE_STOPS] stops, enough that the linear pieces don't show. It
 * ends at 0 with zero slope, so on a bright picture there is no line where it runs out; a higher [power] stays dark
 * further from the edge (the switcher's title, two lines tall, keeps about 0.75 of the bar at its subtitle's bottom at
 * 3.5; the switcher's info fade's 2 keeps that at its text's top).
 */
internal fun Modifier.nxEasedFade(ground: Color, edgeAlpha: Float, fromTop: Boolean = false, power: Float = 2f): Modifier = background(
    Brush.verticalGradient(*Array(EASE_STOPS) { i ->
        val y = i / (EASE_STOPS - 1f)          // 0 at the top
        val t = if (fromTop) y else 1f - y      // 0 at the edge
        y to ground.copy(alpha = easedFadeAlpha(edgeAlpha, t, power))   // role: a fade gradient's stops
    }),
)

/**
 * The eased fade's alpha at [t] (0 at the dark edge, 1 where it has run out): edge × (1 − t^[power])^[EASE_TAIL]. The
 * cubed tail gives it zero slope (and zero curvature) at t = 1, so it meets the picture without a Mach band.
 */
internal fun easedFadeAlpha(edgeAlpha: Float, t: Float, power: Float): Float =
    edgeAlpha * (1f - t.coerceIn(0f, 1f).pow(power)).pow(EASE_TAIL)

internal const val EASE_STOPS = 20
private const val EASE_TAIL = 3f

/** How far the switcher's eased fades reach past their text: above its info line and below its title's subtitle. */
internal val NX_EASED_FADE_REACH: Dp = 64.dp

/** How far the main menu's top band ([nxTopBandFade]) reaches below its tab row (or a game list's title row). */
internal val NX_TOP_BAND_REACH: Dp = 48.dp

/**
 * A top band's ground (the switcher's title, the main menu's tab row): [ground] at [NX_SWITCHER_BAR_ALPHA] at the top
 * edge, eased ([nxEasedFade], power 3.5, dark across two lines) to clear at the bottom. One place, so the two match.
 */
internal fun Modifier.nxTopBandFade(ground: Color): Modifier = nxEasedFade(ground, NX_SWITCHER_BAR_ALPHA, fromTop = true, power = TOP_BAND_POWER)

internal const val TOP_BAND_POWER = 3.5f

/** The least room between the Game Switcher's info and its first hint ([SwitcherInfoRow]). */
internal val SWITCHER_INFO_GAP = 24.dp

/**
 * Whether the Game Switcher's info is shown in its row ([SwitcherInfoRow]), px: its one-line [infoWidth] fits
 * [rowWidth] less [hintsWidth] and the [gap] before them (no gap with no hints). It is never cut or wrapped: a line
 * that does not fit whole is left out.
 */
internal fun switcherInfoFits(infoWidth: Float, hintsWidth: Float, rowWidth: Float, gap: Float): Boolean =
    infoWidth <= rowWidth - if (hintsWidth > 0f) hintsWidth + gap else 0f

private const val SWITCHER_ROW_FADE = "fade"
private const val SWITCHER_ROW_GROUND = "ground"
private const val SWITCHER_ROW_HINTS = "hints"
private const val SWITCHER_ROW_INFO = "info"

/**
 * The Game Switcher's Full screen bottom row: the selected game's [lines] on one line on the page inset's start
 * ([nxPageInset]), centred on the hints' line, [hints] (a hint bar with no ground of its own) at the end,
 * [SWITCHER_INFO_GAP] at least between, on the switcher's scrim. The info shows only where it fits whole
 * ([switcherInfoFits]), so a drawn hint bar's row never grows for it; touch only, with no bar, the row is the info's
 * own, clear of the screen's black edge ([menuEdge]), and there is none without it. With [hintsSeen] off (Button hints hidden)
 * the info has the whole row, at the unseen bar's height; with neither there is no row. With info shown, an eased fade ([nxEasedFade]) from the scrim's alpha reaches
 * [NX_EASED_FADE_REACH] above the row, so the text reads over a bright picture. [rowModifier]: the row's, not the
 * fade's.
 */
@Composable
internal fun SwitcherInfoRow(lines: List<InfoLine>, rowModifier: Modifier, hintsSeen: Boolean = true, hints: @Composable () -> Unit) {
    val colors = LocalNxColors.current
    val inset = nxPageInset()
    val edge = menuEdge()
    Layout(
        content = {
            if (lines.isNotEmpty()) {
                Box(Modifier.layoutId(SWITCHER_ROW_FADE).nxEasedFade(colors.background, NX_SWITCHER_BAR_ALPHA))
                Box(Modifier.layoutId(SWITCHER_ROW_INFO)) { GameInfoBlock(lines, alignEnd = false) }
            }
            Box(rowModifier.layoutId(SWITCHER_ROW_GROUND).background(colors.scrimSwitcher))
            // The info holds the row's start, so the hints keep its end.
            Box(Modifier.layoutId(SWITCHER_ROW_HINTS)) { CompositionLocalProvider(LocalNxHintBarAlignEnd provides true) { hints() } }
        },
        modifier = Modifier.fillMaxWidth(),
    ) { measurables, c ->
        val width = c.maxWidth
        val start = inset.start.roundToPx()
        val row = (width - start - inset.end.roundToPx()).coerceAtLeast(0)
        val barM = measurables.first { it.layoutId == SWITCHER_ROW_HINTS }
        val infoM = measurables.firstOrNull { it.layoutId == SWITCHER_ROW_INFO }
        // The bar's natural width is its hints' and its side padding (the page inset); touch only it is empty.
        val hintsW = if (hintsSeen) (barM.maxIntrinsicWidth(Constraints.Infinity) - (width - row)).coerceIn(0, row) else 0
        val bar = barM.measure(Constraints.fixedWidth(width))
        val fits = infoM != null &&
            switcherInfoFits(infoM.maxIntrinsicWidth(Constraints.Infinity).toFloat(), hintsW.toFloat(), row.toFloat(), SWITCHER_INFO_GAP.toPx())
        val info = if (fits) infoM.measure(Constraints(maxWidth = row)) else null
        val fade = if (fits) measurables.first { it.layoutId == SWITCHER_ROW_FADE }.measure(Constraints.fixed(width, NX_EASED_FADE_REACH.roundToPx())) else null
        // A touch-only screen has no bar: the info's own row then.
        val below = if (bar.height == 0) edge.roundToPx() else 0
        // Nothing seen in it (no hints, and the info doesn't fit): no strip over the picture.
        val height = if (!hintsSeen && info == null) 0 else maxOf(bar.height, info?.let { it.height + 2 * NX_HINT_BAR_PAD.roundToPx() + below } ?: 0)
        val ground = measurables.first { it.layoutId == SWITCHER_ROW_GROUND }.measure(Constraints.fixed(width, height))
        val top = fade?.height ?: 0
        layout(width, top + height) {
            fade?.placeRelative(0, 0)
            ground.placeRelative(0, top)
            bar.placeRelative(0, top + height - bar.height)
            info?.placeRelative(start, top + (height - below - info.height) / 2)
        }
    }
}
