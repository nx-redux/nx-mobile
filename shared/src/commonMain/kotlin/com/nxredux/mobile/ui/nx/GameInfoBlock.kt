package com.nxredux.mobile.ui.nx

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.isSpecified
import com.nxredux.mobile.ui.GENRE_JOIN
import com.nxredux.mobile.ui.firstGenre
import com.nxredux.mobile.ui.genreParts
import com.nxredux.mobile.ui.genresThatFit
import com.nxredux.mobile.ui.INFO_SEPARATOR
import com.nxredux.mobile.ui.InfoKind
import com.nxredux.mobile.ui.ownRow
import com.nxredux.mobile.ui.InfoLine
import com.nxredux.mobile.ui.ToolKind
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
    return clickable(remember { MutableInteractionSource() }, indication = null, onClick = tap)
}

/**
 * The selected item's info on one line (gameInfoLines' segments in order: the achievements with the trophy, the next
 * goal, the time), in grey, joined by [INFO_SEPARATOR], with a shadow so it reads over art (a fade sits behind). One
 * text, the trophy inline, so the whole line ellipsizes at its end and no segment overflows another. [alignEnd]:
 * right-aligned (a List band's). [maxLines] over 1: it wraps between whole segments ([wholeSegments]) before it
 * ellipsizes.
 */
@Composable
private fun GameInfoBlock(lines: List<InfoLine>, alignEnd: Boolean, modifier: Modifier = Modifier, scale: Float = 1f, maxLines: Int = 1) {
    if (lines.isEmpty()) return
    val colors = LocalNxColors.current
    val base = infoStyle()
    val style = base.copy(color = colors.hint, shadow = Shadow(color = colors.background, blurRadius = 6f), fontSize = base.fontSize * scale)
    val wraps = maxLines > 1
    val shown = remember(lines, wraps) { firstGenre(lines).let { if (wraps) wholeSegments(it) else it } }   // not fitted: the first genre
    val info = infoText(shown, colors.hint, icon = ICON * scale, separator = if (wraps) INFO_SEPARATOR_KEPT else INFO_SEPARATOR)
    Text(
        info.text, modifier, style = style, maxLines = maxLines, overflow = TextOverflow.Ellipsis,
        textAlign = if (alignEnd) TextAlign.End else TextAlign.Start, inlineContent = info.inlineContent,
    )
}

internal const val TROPHY = "trophy"   // the inline content id of the achievement segment's icon

/** The inline content id of [genre]'s pill. */
internal fun genreId(genre: String): String = "genre:$genre"

// A genre pill against the line's font size (em): its text, the room each side of it, and its height (under a line's,
// so a pill never grows the line).
private const val GENRE_TEXT = 0.78f
private const val GENRE_PAD = 0.5f
private const val GENRE_HEIGHT = 1.1f
private val GENRE_MEASURE = 100.sp   // the pill text is measured once at this size; its width scales with the font

/** [genre]'s pill width in em of the line's font size: its text at [GENRE_TEXT] and [GENRE_PAD] each side. */
internal fun genrePillEm(measurer: TextMeasurer, density: Density, font: FontFamily, genre: String): Float =
    pillEm(measurer, density, font, genre, GENRE_TEXT, GENRE_PAD)

/** [word]'s pill width in em of the line's font size: its text at [text] em and [pad] em each side. */
private fun pillEm(measurer: TextMeasurer, density: Density, font: FontFamily, word: String, text: Float, pad: Float): Float {
    val w = measurer.measure(word, TextStyle(fontFamily = font, fontWeight = FontWeight.Medium, fontSize = GENRE_MEASURE), maxLines = 1, softWrap = false).size.width
    return w / with(density) { GENRE_MEASURE.toPx() } * text + 2 * pad
}

/** A genre tag's colours ([genreTagColors]): its [fill], its [outline] and its [word]. */
internal data class GenreTagColors(val fill: Color, val outline: Color, val word: Color)

/**
 * A genre tag's colours in a line drawn in [tint]: solid ([NxColors.tagFill], its outline and word [NxColors.tagInk])
 * whatever the line's grey or accent, at the line's own alpha, so a line drawn see-through (an unselected Grid tile's)
 * fades its tag with it.
 */
internal fun genreTagColors(colors: NxColors, tint: Color): GenreTagColors {
    val a = tint.alpha
    if (a >= 1f) return GenreTagColors(colors.tagFill, colors.tagInk, colors.tagInk)
    // role: a genre tag fading with its see-through line
    return GenreTagColors(colors.tagFill.copy(alpha = colors.tagFill.alpha * a), colors.tagInk.copy(alpha = colors.tagInk.alpha * a), colors.tagInk.copy(alpha = colors.tagInk.alpha * a))
}

/** [genre] as a solid tag, inline in the info text: sized in em ([widthEm]), so it follows the line's font size. */
private fun genrePill(genre: String, widthEm: Float, tag: GenreTagColors, font: FontFamily) =
    pill(genre, widthEm, GENRE_TEXT, GENRE_HEIGHT, tag.word, font, outline = tag.outline, fill = tag.fill)

// A caption name's badge ([com.nxredux.mobile.library.GameEntry.badge]) against the name's font size (em): smaller than a genre pill against its
// line, so it reads as a mark on the name rather than a second word.
private const val BADGE_TEXT = 0.5f
private const val BADGE_PAD = 0.4f
private const val BADGE_HEIGHT = 0.8f
private const val BADGE_ID = "badge"

/** A caption's name with its badge as a pill after it: the text, the pill's placeholder (to measure it as drawn) and content. */
internal class BadgedTitle(
    val text: AnnotatedString,
    val placeholders: List<AnnotatedString.Range<Placeholder>>,
    val inlineContent: Map<String, InlineTextContent>,
)

/**
 * [title] with [badge] as an outlined pill in [tint] after it; the plain [title] without a badge, null without a title.
 * The name gives way to the badge: one too long for [maxLines] lines of [style] in [maxWidthPx] is cut short with an
 * ellipsis before the pill, which always shows (it is what tells a pack from its plain ROM of the same name).
 */
@Composable
internal fun rememberBadgedTitle(title: String?, badge: String?, tint: Color, style: TextStyle, maxLines: Int, maxWidthPx: Int): BadgedTitle? {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val font = LocalNxFont.current
    return remember(title, badge, tint, font, density, style, maxLines, maxWidthPx) {
        when {
            title == null -> null
            badge == null -> BadgedTitle(AnnotatedString(title), emptyList(), emptyMap())
            else -> {
                val content = pill(badge, pillEm(measurer, density, font, badge, BADGE_TEXT, BADGE_PAD), BADGE_TEXT, BADGE_HEIGHT, tint, font)
                fun badged(name: String): BadgedTitle {
                    val text = buildAnnotatedString { append(name); append(" "); appendInlineContent(BADGE_ID, badge) }
                    return BadgedTitle(text, listOf(AnnotatedString.Range(content.placeholder, name.length + 1, text.length)), mapOf(BADGE_ID to content))
                }
                val constraints = Constraints(maxWidth = maxWidthPx.coerceAtLeast(0))
                fun fits(b: BadgedTitle) =
                    !measurer.measure(b.text, style, TextOverflow.Clip, maxLines = maxLines, placeholders = b.placeholders, constraints = constraints).hasVisualOverflow
                val whole = badged(title)
                if (maxWidthPx <= 0 || fits(whole)) whole
                else {
                    // With an ellipsis and the pill.
                    badged(ellipsizedToFit(title, title.length - 1) { fits(badged(it)) })
                }
            }
        }
    }
}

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
 * [word] as a pill, inline in a text: [widthEm] by [heightEm] of its font size, the word at [textEm] in [tint], ringed
 * in [outline] (by default a little under the word) over [fill] (none: outlined only).
 */
private fun pill(
    word: String, widthEm: Float, textEm: Float, heightEm: Float, tint: Color, font: FontFamily,
    outline: Color = tint.copy(alpha = 0.7f),   // role: the pill's outline, a little under the text
    fill: Color? = null,
) =
    InlineTextContent(Placeholder(widthEm.em, heightEm.em, PlaceholderVerticalAlign.TextCenter)) {
        val shape = RoundedCornerShape(50)
        val ground = if (fill != null) Modifier.background(fill, shape) else Modifier
        BoxWithConstraints(Modifier.fillMaxSize().then(ground).border(1.dp, outline, shape), contentAlignment = Alignment.Center) {
            val size = with(LocalDensity.current) { (maxHeight * (textEm / heightEm)).toSp() }
            // On its natural line box, which may be taller than the pill: the font's capitals sit at that box's middle, so
            // centring the box centres the word; a line squeezed to the pill's height would sit low.
            Text(
                word, Modifier.wrapContentSize(unbounded = true), color = tint, fontFamily = font, fontWeight = FontWeight.Medium, fontSize = size,
                maxLines = 1, softWrap = false, style = TextStyle(shadow = null),
            )
        }
    }

/**
 * [infoText]'s text: the segments joined by [separator], the trophy's inline content ([TROPHY]) before the
 * achievements; every segment in the Text's own colour. A genre segment is its genres' pills ([genreId]), a space apart.
 */
internal fun infoAnnotatedString(lines: List<InfoLine>, separator: String = INFO_SEPARATOR): AnnotatedString = buildAnnotatedString {
    lines.forEachIndexed { i, line ->
        if (i > 0) append(separator)
        if (line.kind == InfoKind.ACHIEVEMENTS) appendInlineContent(TROPHY, "[trophy]")
        if (line.kind == InfoKind.GENRE) genreParts(line.text).forEachIndexed { j, genre ->
            if (j > 0) append(" ")
            appendInlineContent(genreId(genre), genre)
        } else append(line.text)
    }
}

/** [INFO_SEPARATOR] that breaks only after its dot: a wrapped line never starts with one. */
internal const val INFO_SEPARATOR_KEPT = "\u00A0\u00B7 "

/**
 * [lines] for an info text that wraps: each segment's words held together (no-break spaces), the achievements' count
 * joined to the trophy before it, so a line breaks only between segments (a release's year and publisher are two).
 * Genres stay pills.
 */
internal fun wholeSegments(lines: List<InfoLine>): List<InfoLine> = lines.map { l ->
    if (l.kind == InfoKind.GENRE) l
    else {
        val text = l.text.split(INFO_SEPARATOR).joinToString(INFO_SEPARATOR_KEPT) { it.replace(' ', '\u00A0') }
        l.copy(text = if (l.kind == InfoKind.ACHIEVEMENTS) "\u2060$text" else text)   // a word joiner: no break after the trophy
    }
}

/** An info line as one text: [text] with the trophy as inline content ([inlineContent]), for a Text to draw. */
internal class InfoText(val text: AnnotatedString, val inlineContent: Map<String, InlineTextContent>)

/**
 * The info [lines] (gameInfoLines' segments in order) joined by [separator], the achievement segment led by the
 * trophy ([icon], [tint]) and the 6 dp after it, inline, the next goal in the line's own colour, as the rest: the title
 * above stays the brightest text ([infoAnnotatedString]), a genre as solid tags ([genrePill]). One builder for the List's band, the switcher's, the Grid's
 * selected tile and the Carousel and Backdrop captions.
 */
@Composable
internal fun infoText(lines: List<InfoLine>, tint: Color, icon: Dp = ICON, separator: String = INFO_SEPARATOR): InfoText {
    val density = LocalDensity.current
    // Kept while the colours and sizes are the same (smooth scrolling at 120 Hz): the trophy's inline content is one
    // instance, so a new line re-lays the text out without recomposing the icon.
    val inline = remember(tint, icon, density) {
        val trophy = with(density) {
            InlineTextContent(Placeholder((icon + 6.dp).toSp(), icon.toSp(), PlaceholderVerticalAlign.TextCenter)) {
                Image(painterResource(toolIcon(ToolKind.RETRO_ACHIEVEMENTS)), null, Modifier.size(icon), colorFilter = ColorFilter.tint(tint))
            }
        }
        mapOf(TROPHY to trophy)
    }
    val font = LocalNxFont.current
    val measurer = rememberTextMeasurer()
    val genres = remember(lines) { lines.filter { it.kind == InfoKind.GENRE }.flatMap { genreParts(it.text) } }
    val tag = genreTagColors(LocalNxColors.current, tint)
    val pills = remember(genres, tag, font, density) {
        genres.associate { g -> genreId(g) to genrePill(g, genrePillEm(measurer, density, font, g), tag, font) }
    }
    return remember(lines, inline, pills, separator) { InfoText(infoAnnotatedString(lines, separator), inline + pills) }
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
 * the trophy inline ([infoText]), [fitCaptionRows]-fitted to [avail] (the caption's width):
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
            val trophy = (icon + 6.dp).toPx()   // infoText's placeholder: the icon and the 6 dp after it
            val fontPx = (if (merged.fontSize.isSpecified) merged.fontSize else 14.sp).toPx()
            val space = measurer.measure(" ", merged, maxLines = 1).size.width.toFloat()
            fun plain(row: List<InfoLine>): Float = measurer.measure(row.joinToString(INFO_SEPARATOR) { it.text }, merged, maxLines = 1, softWrap = false).size.width +
                if (row.any { it.kind == InfoKind.ACHIEVEMENTS }) trophy else 0f
            fun pills(genres: List<String>): Float = genres.sumOf { (genrePillEm(measurer, density, font, it) * fontPx).toDouble() }.toFloat() + space * (genres.size - 1).coerceAtLeast(0)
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
        val info = infoText(row.lines, colors.hint, icon = icon)
        Text(
            info.text, color = colors.hint, maxLines = row.maxLines, overflow = TextOverflow.Ellipsis,
            inlineContent = info.inlineContent, style = style,
        )
    }
}

/** The info lines' text style, without colour or shadow (neither changes the line height [infoLineHeight] measures). */
@Composable
private fun infoStyle() = TextStyle(fontFamily = LocalNxFont.current, fontSize = NxTextSizes.gameInfo)

private val ICON = 12.dp   // the achievement segment's trophy

/** The List's info band padding above and below its one line. */
private val BAND_PAD = 4.dp

/** How far the List's info band at most reaches into the hint bar's empty top (12 dp, as on the mockup's 44 dp bar). */
private const val BAND_MAX_OVERLAP = 12f

/** The solid stretch at the bottom of the List band's fill, down to the hint bar's edge. */
private val BAND_SOLID = 2.dp

/**
 * The List's info band, in dp: [height] (the line plus [BAND_PAD] each side), how far its bottom reaches into the hint
 * bar ([overlap]), and what the list keeps clear above the bar ([reserve], the height less the overlap).
 */
internal data class InfoBand(val height: Float, val overlap: Float, val reserve: Float)

/**
 * The List band for a [lineDp] line over a hint bar whose glyph ink starts [inkTopDp] below its top ([NxHintInkTop]):
 * the overlap is [BAND_MAX_OVERLAP], but never past the ink. The app's bar is about 30 dp (the mockup's 44), its ink
 * about 8.25 dp down, so a flat 12 would put the band's text on the glyph discs. [touch] (no bar at all) reaches into
 * nothing: zero overlap, the whole height reserved.
 */
internal fun nxInfoBandGeometry(lineDp: Float, inkTopDp: Float, touch: Boolean = false): InfoBand {
    val height = lineDp + 2 * BAND_PAD.value
    val overlap = if (touch) 0f else minOf(BAND_MAX_OVERLAP, inkTopDp)
    return InfoBand(height, overlap, height - overlap)
}

/**
 * The info band's fade of [ground] over the element's bounds, no horizontal fade and no hard box: [edgeAlpha] held solid
 * over the bottom [hold] (the stop follows the measured height), then fading linearly to nothing at the top edge.
 */
internal fun Modifier.nxVerticalFade(ground: Color, edgeAlpha: Float, hold: Dp): Modifier = drawWithCache {
    val edge = ground.copy(alpha = edgeAlpha)   // role: a fade gradient's stops
    val solid = if (size.height > 0f) (hold.toPx() / size.height).coerceIn(0f, 1f) else 0f
    val brush = Brush.verticalGradient(0f to ground.copy(alpha = 0f), 1f - solid to edge, 1f to edge)   // role: a fade gradient's stops
    onDrawBehind { drawRect(brush) }
}

/**
 * An eased fade of [ground] from [edgeAlpha] at one edge (the bottom, or the top with [fromTop]) to nothing at the
 * other, with no flat stretch: [easedFadeAlpha] over [EASE_STOPS] stops, enough that the linear pieces don't show. It
 * ends at 0 with zero slope, so on a bright picture there is no line where it runs out; a higher [power] stays dark
 * further from the edge (the switcher's title, two lines tall, keeps about 0.75 of the bar at its subtitle's bottom at
 * 3.5; the info band's 2 keeps that at its text's top).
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

/** The room a List band keeps clear at the row labels' start: its text ellipsizes before it. */
private val BAND_LEAD = 69.dp

/**
 * The info line's height: the info style's text (merged into LocalTextStyle, as Text does), or the trophy when taller.
 * Measured, so it follows the font and the text scale.
 */
@Composable
private fun infoLineHeight(): Dp {
    val line = rememberTextMeasurer().measure("0", LocalTextStyle.current.merge(infoStyle()), maxLines = 1).size.height
    return maxOf(with(LocalDensity.current) { line.toDp() }, ICON)
}

/** The least room between the Game Switcher's info and its first hint ([SwitcherInfoRow]). */
internal val SWITCHER_INFO_GAP = 24.dp

/**
 * How many lines the Game Switcher's info takes in its row ([SwitcherInfoRow]), px: 1 where its one-line [infoWidth]
 * fits [rowWidth] less [hintsWidth] and the [gap] before them (no gap with no hints), else 2.
 */
internal fun switcherInfoLines(infoWidth: Float, hintsWidth: Float, rowWidth: Float, gap: Float): Int =
    if (infoWidth <= rowWidth - if (hintsWidth > 0f) hintsWidth + gap else 0f) 1 else 2

private const val SWITCHER_ROW_HINTS = "hints"
private const val SWITCHER_ROW_INFO = "info"

/**
 * The Game Switcher's Full screen bottom row with Button hints shown: the selected game's [lines] on the page inset's
 * start ([nxPageInset]), [hints] (a hint bar with no ground of its own) at the end, [SWITCHER_INFO_GAP] at least
 * between, on the switcher's scrim. One line centred on the hints' line where it fits beside them
 * ([switcherInfoLines]); else up to two lines in the room left of the hints, ellipsized after, the row growing to fit
 * with the hints at its bottom. With info, an eased fade ([nxEasedFade]) from the scrim's alpha reaches
 * [NX_EASED_FADE_REACH] above the row, so the text reads over a bright picture. [rowModifier]: the row's, not the fade's.
 */
@Composable
internal fun SwitcherInfoRow(lines: List<InfoLine>, rowModifier: Modifier, hints: @Composable () -> Unit) {
    val colors = LocalNxColors.current
    val inset = nxPageInset()
    Column(Modifier.fillMaxWidth()) {
        if (lines.isNotEmpty()) Box(Modifier.fillMaxWidth().height(NX_EASED_FADE_REACH).nxEasedFade(colors.background, NX_SWITCHER_BAR_ALPHA))
        Layout(
            content = {
                Box(Modifier.layoutId(SWITCHER_ROW_HINTS)) { hints() }
                if (lines.isNotEmpty()) Box(Modifier.layoutId(SWITCHER_ROW_INFO)) { GameInfoBlock(lines, alignEnd = false, maxLines = 2) }
            },
            modifier = rowModifier.fillMaxWidth().background(colors.scrimSwitcher),
        ) { measurables, c ->
            val width = c.maxWidth
            val start = inset.start.roundToPx()
            val row = (width - start - inset.end.roundToPx()).coerceAtLeast(0)
            val barM = measurables.first { it.layoutId == SWITCHER_ROW_HINTS }
            val infoM = measurables.firstOrNull { it.layoutId == SWITCHER_ROW_INFO }
            // The bar's natural width is its hints' and its side padding (the page inset); touch only it is empty.
            val hintsW = (barM.maxIntrinsicWidth(Constraints.Infinity) - (width - row)).coerceIn(0, row)
            val gap = SWITCHER_INFO_GAP.roundToPx()
            val bar = barM.measure(Constraints.fixedWidth(width))
            val room = when {
                infoM == null -> 0
                switcherInfoLines(infoM.maxIntrinsicWidth(Constraints.Infinity).toFloat(), hintsW.toFloat(), row.toFloat(), gap.toFloat()) == 1 -> row
                else -> (row - hintsW - if (hintsW > 0) gap else 0).coerceAtLeast(0)
            }
            val info = infoM?.measure(Constraints(maxWidth = room))
            val height = maxOf(bar.height, info?.let { it.height + 2 * NX_HINT_BAR_PAD.roundToPx() } ?: 0)
            layout(width, height) {
                bar.placeRelative(0, height - bar.height)
                info?.placeRelative(start, (height - info.height) / 2)
            }
        }
    }
}

/**
 * The List's info band ([InfoBand] [band], fixed just above the hints, its bottom [InfoBand.overlap] inside the bar):
 * the selected item's [lines], one line centred in it ([BAND_PAD] above and below). Its fill is the background, fading
 * linearly in from nothing at the band's top to [NX_HINT_BAR_ALPHA], held solid over the last [BAND_SOLID] down to the
 * bar's edge, and nothing over the bar itself (its own fill shows). The text is right-aligned at the screen gutter
 * (16 dp portrait, 24 dp landscape) and may use all the width back to [BAND_LEAD] past [textStart] (where row labels
 * start: [nxListInset], or the main menu's gutter), ellipsizing only there. "N games" stays the info grey.
 * [shade] false (the main menu's Consoles List) draws no fill at all, neither the fade nor the solid one of
 * [BandGround.NONE]: any [lines] sit on the page as it is. The band's height is unchanged, so rows never move.
 */
@Composable
private fun ListInfoBand(lines: List<InfoLine>, band: InfoBand, textStart: Dp, ground: BandGround, shade: Boolean) {
    val colors = LocalNxColors.current
    val inset = nxPageInset()
    Box(Modifier.fillMaxWidth().height(band.height.dp)) {
        // With no bar under it ([BandGround.NONE]) the fill runs to the band's bottom, held solid from the text's top
        // down, or the text's lower half would sit on the bare page (as NX Redux's infoband.c).
        if (!shade) Unit
        else if (ground == BandGround.NONE) Box(Modifier.fillMaxSize().nxVerticalFade(colors.background, NX_HINT_BAR_ALPHA, hold = band.height.dp - BAND_PAD))
        else Box(Modifier.fillMaxWidth().height((band.height - band.overlap).dp).nxVerticalFade(colors.background, NX_HINT_BAR_ALPHA, hold = BAND_SOLID))
        Row(
            Modifier.fillMaxSize().padding(start = textStart + BAND_LEAD, end = inset.end, top = BAND_PAD, bottom = BAND_PAD),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // The info on its own line in the bar's row instead ([BarInfoLine]): the band stays empty.
            if (ground != BandGround.SHADE_WITH_INFO) Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) { GameInfoBlock(lines, alignEnd = true) }
        }
    }
}

/**
 * What lies under the List band's bottom, in the hint bar's row: [BAR] the hint bar (hints shown), [NONE] nothing
 * (hints hidden, the main menu: no shade), [SHADE_WITH_INFO] the bar's shade alone with the selected game's info moved
 * down into it ([BarInfoLine]; hints hidden, a game list).
 */
internal enum class BandGround { BAR, NONE, SHADE_WITH_INFO }

/**
 * Button hints hidden, a List game list: the selected game's [lines] in the hint bar's empty row (its shade under it),
 * vertically centred, [start] in from either side (the list's names' edge, so it lines up with them and the hint bar).
 */
@Composable
private fun BarInfoLine(lines: List<InfoLine>, start: Dp) {
    Box(Modifier.fillMaxSize().padding(start = start, end = nxPageInset().end), contentAlignment = Alignment.CenterStart) {
        GameInfoBlock(lines, alignEnd = false, Modifier.captionTap(), scale = nxTextScale())   // Appearance → Text size
    }
}

/**
 * Button hints hidden, the Game Switcher's Full screen: the selected game's [lines] in the hint bar's empty row (its
 * scrim laid by the caller), left-aligned on the page inset ([nxPageInset]) and vertically centred.
 */
@Composable
internal fun SwitcherBarInfoLine(lines: List<InfoLine>, modifier: Modifier) {
    val inset = nxPageInset()
    Box(modifier.padding(start = inset.start, end = inset.end), contentAlignment = Alignment.CenterStart) { GameInfoBlock(lines, alignEnd = false) }
}

/**
 * Places the selected item's [info] around a List-style [scaffold] (an NxScreenScaffold), on a one-line band
 * ([nxInfoBandGeometry]) fixed just above the hints, reaching into the bar's empty top (the [NxHintsBand] handed to
 * [scaffold]). The band has one height everywhere, so the list's rows never move;
 * the list ends at the band's [InfoBand.reserve] in both orientations. [info] is read only inside the band, so a new
 * selection's info recomposes the band alone. [textStart]: where the list's row labels start. [ground]: what is under
 * the band's bottom ([BandGround]); with [BandGround.SHADE_WITH_INFO] the info goes
 * to the band's [NxHintsBand.barInfo], drawn in the bar's row.
 * [shade] false (the main menu's Consoles List, decided by its caller) leaves the band unfilled; its
 * geometry and reserve stay the same, so the list's rows keep their places.
 */
@Composable
internal fun GameInfoPlacement(
    info: () -> List<InfoLine>, modifier: Modifier, textStart: Dp = nxListInset(), ground: BandGround = BandGround.BAR, shade: Boolean = true,
    scaffold: @Composable (scaffoldModifier: Modifier, band: NxHintsBand) -> Unit,
) {
    // Touch only, the band reaches into no bar, unless the bar's row is kept for the info ([BandGround.SHADE_WITH_INFO]).
    val geometry = nxInfoBandGeometry(infoLineHeight().value, NxHintInkTop.value, touch = touchOnly() && ground != BandGround.SHADE_WITH_INFO)
    val barInfo: (@Composable () -> Unit)? = if (ground == BandGround.SHADE_WITH_INFO) { { BarInfoLine(info(), textStart) } } else null
    val band = NxHintsBand(reserve = geometry.reserve.dp, overlap = geometry.overlap.dp, barInfo = barInfo) {
        ListInfoBand(info(), geometry, textStart, ground = ground, shade = shade)
    }
    scaffold(modifier, band)
}
