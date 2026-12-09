package com.nxredux.mobile.ui.nx

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.nxredux.mobile.ui.InfoLine
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.getValue
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import com.nxredux.mobile.ui.INFO_SEPARATOR
import com.nxredux.mobile.ui.InfoKind
import com.nxredux.mobile.ui.firstGenre
import com.nxredux.mobile.ui.genreParts

/*
 * A main menu List's rows (List Home, and the Consoles, Collections and Tools tabs in the List style): one continuous
 * list, every row one line at the same pitch. Every name starts [nxListInset] inside the selected pill's edge, the
 * pill's edge on the gutter. Unselected names are the ink at 70% ([NxColors.inkName]); the selected row is the only accent thing: the accent pill,
 * black text. A row's tag sits after its name (a Home game's reason, [homeListRows]: Continue, New or Not started; a
 * console's tag where two share a name). On Home the selected game's facts (Extra info) are a line under the stats
 * ([HomeFactsLine]). A list shorter than its band sits on the band's bottom; a longer one fills it, the selection moving freely until it reaches the second
 * row from an edge ([homeListScrollUniform]), the edges fading where more is that way ([nxScrollFade]).
 */

/** The facts line's crossfade ([HomeFactsLine]). */
private const val HOME_LIST_CAPTION_MS = 120

/** List Home's row pitch at Large text (Appearance → Text size scales it). */
private val HOME_LIST_PITCH = 36.dp

/** List Home's row pitch at the text size in use. */
@Composable
internal fun homeListPitch(): Dp = nxOptionsRowHeight(HOME_LIST_PITCH, LocalNxOptionText.current)

/** The tag's gap after its name. */
private val HOME_LIST_TAG_GAP = 12.dp

/** The selected row's tag: the pill's text colour at these. */
private const val HOME_LIST_TEXT_ON_PILL = 0.70f   // role: List Home's tag word on the accent

/**
 * The scroll (px from the content's top) that keeps [margin] rows past row [selected] in view, and at least [clear] px
 * past it either way (rows can be shorter than a fade), from the [current] scroll: unchanged while they show, else the
 * least move that brings them in; centred when the [viewport] (the list's px) is too short for that. Over [count] rows
 * all [pitch] px tall, by arithmetic. Clamped to the content, where no fade shows.
 */
internal fun homeListScrollUniform(count: Int, pitch: Int, selected: Int, viewport: Int, current: Int, margin: Int, clear: Int = 0): Int {
    if (count <= 0) return 0
    val max = (count * pitch - viewport).coerceAtLeast(0)
    val last = minOf(selected + maxOf(margin, 0), count - 1)
    val first = maxOf(selected - maxOf(margin, 0), 0)
    val lo = maxOf((last + 1) * pitch, (selected + 1) * pitch + clear) - viewport
    val hi = minOf(first * pitch, selected * pitch - clear)
    val s = if (lo <= hi) current.coerceIn(lo, hi) else selected * pitch - (viewport - pitch) / 2
    return s.coerceIn(0, max)
}

/** The row and px into it at scroll [s] over [count] rows all [pitch] px tall. */
internal fun homeListAnchorUniform(count: Int, pitch: Int, s: Int): Pair<Int, Int> {
    if (count <= 0) return 0 to 0
    val i = (s / maxOf(1, pitch)).coerceIn(0, count - 1)
    return i to (s - i * pitch)
}

/**
 * The list's top, px, in a band from [start] [band] px tall: a list that fits ([total]) ends on the band's last whole
 * [pitch] row, where a longer list's whole rows end, so every List's rows share one set of lines; a longer one starts at [start].
 */
internal fun homeListTopPx(start: Int, band: Int, total: Int, pitch: Int): Int =
    if (total <= band) start + (band / maxOf(1, pitch)) * pitch - total else start

/**
 * How far an untitled list reaches over its rows' top ([MainListBody]'s riseAbove), px: the whole [pitch] rows of
 * [want] that fit above [top], so its top edge is a row line and the scroll fade lies over the row there, as at the bottom.
 */
internal fun homeListRise(want: Int, top: Int, pitch: Int): Int =
    if (pitch <= 0) 0 else (minOf(want, top).coerceAtLeast(0) / pitch) * pitch

/** The list's px in a [band] px tall: the whole band while the content ([total]) fits it, else whole [pitch] rows, so none is cut at rest. */
internal fun homeListViewport(band: Int, total: Int, pitch: Int): Int =
    if (total <= band) band else (band / maxOf(1, pitch)) * pitch

/**
 * A List's rows ([names]: labels and tags) from [top] and [gapRows] row pitches of room under it (half a row under
 * the title's room: [titledListTop]; the fade parts them) down to the box's bottom; the rows' text on the page inset ([nxPageInset]), the pill [nxListInset] outside it. Taps select, a tap on the
 * selected row opens ([nxTap]).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MainListBody(
    names: List<NxRow>, selection: () -> Int, top: Dp,
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?, modifier: Modifier = Modifier,
    gapRows: Float = 0f,
    endRoom: Dp = 0.dp,   // room kept clear on the right (a game list's boxed List art): the names stop short of it
    onPageRows: ((Int) -> Unit)? = null,   // told the whole rows it shows (a game list pages LEFT / RIGHT by them)
    lit: () -> Boolean = { true },   // false: the selection stays in place without its pill (Home's tools strip has it)
    riseAbove: Dp = 0.dp,   // room over [top] the rows scroll on up into before they fade (an untitled tab's, to the page's top); they rest where they were
    contentArea: Boolean = false,   // Home's content area: a list that fits starts at [top], and a longer one fills the band to its end, its last row cut by the fade
    onMore: ((above: Boolean, below: Boolean) -> Unit)? = null,   // told whether rows lie above and below the band; given, the list draws no fades of its own (Home's overlay fades)
) {
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    val density = LocalDensity.current
    val tapOpens = LocalNxTapOpens.current
    val nameSize = nxListLabel()
    val infoSize = nxDescSize()   // a Settings row's description size
    val basePitch = homeListPitch()
    val pill = basePitch * (1 - 2 * NX_PILL_PAD)   // the pill's height, whatever the rows stretch to
    val pitchPx = with(density) { basePitch.roundToPx() }
    val inset = nxPageInset()   // the names on it, the pill's edges outside it
    val state = rememberLazyListState()
    val nameStyle = remember(font, nameSize) { TextStyle(fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = nameSize, lineHeight = nameSize) }
    BoxWithConstraints(modifier.fillMaxSize()) {
        val start = top + basePitch * gapRows
        val band = (constraints.maxHeight - with(density) { start.roundToPx() }).coerceAtLeast(pitchPx)
        // Every row its own pitch: a list longer than the band shows the whole rows that fit, never stretched apart.
        val pitch = with(density) { pitchPx.toDp() }
        val total = names.size * pitchPx
        val viewport = if (contentArea) band else homeListViewport(band, total, pitchPx)
        if (onPageRows != null) {
            val report by rememberUpdatedState(onPageRows)
            val whole = maxOf(1, band / maxOf(1, pitchPx))
            LaunchedEffect(whole) { report(whole) }
        }
        // The selection kept clear of the fade, a row beyond it in view: it moves freely until the second row from an edge.
        MainListFollow(state, selection, names.size, pitchPx, viewport, with(density) { NX_SCROLL_FADE.roundToPx() })
        if (onMore != null) {
            val report by rememberUpdatedState(onMore)
            LaunchedEffect(state) { snapshotFlow { state.canScrollBackward to state.canScrollForward }.collect { (a, b) -> report(a, b) } }
        }
        // A list that fits ends on the band's last whole row, the list just its rows tall (the pill counts rows from the
        // list's top, so no empty room above them); a longer one fills it, from right under its top ([homeListTopPx]).
        val fits = total <= band
        // One pill behind the rows, gliding from row to row as the other lists' does ([nxPillGlide]); a row's text takes
        // the on-pill colours while the pill covers it the most ([NxPillGlide.litIndex]).
        val identity = remember(names) { nxPillListIdentity(names) }
        val glide = rememberNxPillGlide(identity, selection, names.size, maxOf(1, viewport / maxOf(1, pitchPx)))
        val pillStart = with(density) { inset.pillStart.toPx() }
        // The rows read the selection through this State, each in its own scope: a step recomposes the row left and the
        // row reached, not every row on screen.
        val selectionState = rememberUpdatedState(selection)
        val shownState = rememberUpdatedState(lit())
        val shown = shownState.value
        // [riseAbove]: the list reaches that much higher, its rows padded down to where they were, so the rows above the
        // shown ones scroll on up into it and fade at its top.
        val startPx = with(density) { start.roundToPx() }
        val riseTop = if (contentArea) startPx else homeListTopPx(startPx, band, total, pitchPx)
        // Whole rows only, as the band's bottom: its top on a row line, the scroll fade over the row there.
        val rise = homeListRise(with(density) { riseAbove.roundToPx() }, riseTop, pitchPx)
        LazyColumn(
            Modifier.align(Alignment.TopStart).padding(top = with(density) { (riseTop - rise).toDp() })
                .fillMaxWidth().height(with(density) { ((if (fits) total else viewport) + rise).toDp() }).nxScrollFade(state, strong = true, start = onMore == null, end = onMore == null)
                .then(if (shown) Modifier.nxPillGlide(glide, state, pitchPx, colors.accent, start = pillStart, topPad = rise.toFloat()) else Modifier),
            state = state, verticalArrangement = Arrangement.Bottom, flingBehavior = rememberNxRowSnapFling(state),
            contentPadding = PaddingValues(top = with(density) { rise.toDp() }),
        ) {
            itemsIndexed(names) { r, name ->
                // Unlit (Home's strip has the selection), the row in its place is not the selection: a tap selects it.
                val selected by remember(r) { derivedStateOf { r == selectionState.value() && shownState.value } }
                val lit by remember(glide, r) { derivedStateOf { r == glide.litIndex && shownState.value } }
                Box(
                    Modifier.fillMaxWidth().height(pitch)
                        .combinedClickable(
                            remember { MutableInteractionSource() }, indication = null,
                            onClick = { nxTap(r, selected, tapOpens(r), onSelect, onOpen) },
                            onLongClick = onLongPress?.let { lp -> { lp(r) } },
                        )
                        .padding(start = inset.pillStart, end = maxOf(inset.pillEnd, endRoom), top = (pitch - pill) / 2, bottom = (pitch - pill) / 2),
                ) {
                    Box(
                        Modifier.fillMaxHeight().onSizeChanged { glide.sizes[r] = it }.padding(horizontal = nxListInset()),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        NameAndTag(
                            name = {
                                // A game list's subtitle or tag line after the name, muted and smaller ([NxRow.secondary]).
                                val label = name.secondary?.let { sec ->
                                    buildAnnotatedString {
                                        append(name.label); append("  ")
                                        withStyle(SpanStyle(color = if (lit) colors.onAccentMuted else colors.hint, fontSize = NxTextSizes.secondary(nameSize))) { append(sec) }
                                    }
                                } ?: AnnotatedString(name.label)
                                Text(
                                    label, color = if (lit) colors.onAccent else colors.inkName, style = nameStyle,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis, onTextLayout = it,
                                    modifier = if (selected) Modifier.basicMarquee() else Modifier,
                                )
                            },
                            tag = name.tag?.let { t -> { HomeListTag(t, lit, infoSize, font) } },
                        )
                    }
                }
            }
        }
    }
}

/**
 * Keeps [MainListBody]'s selection clear of the fade, a row beyond it in view, scrolling [state] over [count] rows
 * [pitchPx] tall in a [viewport] px window. Its own scope, so reading [selection] for the scroll recomposes this and
 * not the list around it. The first placement is instant, later moves animate.
 */
@Composable
private fun MainListFollow(state: LazyListState, selection: () -> Int, count: Int, pitchPx: Int, viewport: Int, clearPx: Int) {
    val sel = selection()
    val placed = remember(state) { BooleanArray(1) }
    LaunchedEffect(sel, count, pitchPx, viewport, clearPx) {
        if (sel !in 0 until count) return@LaunchedEffect
        snapshotFlow { state.layoutInfo }.first { it.totalItemsCount == count && it.visibleItemsInfo.isNotEmpty() }
        val current = state.firstVisibleItemIndex * pitchPx + state.firstVisibleItemScrollOffset
        val target = homeListScrollUniform(count, pitchPx, sel, viewport, current, margin = 1, clear = clearPx)
        val (index, offset) = homeListAnchorUniform(count, pitchPx, target)
        val animate = placed[0]
        placed[0] = true
        if (target != current) { if (animate) state.animateScrollToItem(index, offset) else state.scrollToItem(index, offset) }
    }
}

/**
 * [name] (a Text reporting its layout) with [tag] [HOME_LIST_TAG_GAP] after its visible end: the tag is measured
 * first and the name ellipsizes in what is left, so the tag follows the last letter (or the ellipsis), never a fixed x.
 */
@Composable
private fun NameAndTag(name: @Composable ((TextLayoutResult) -> Unit) -> Unit, tag: (@Composable () -> Unit)?) {
    val end = remember { FloatArray(1) }
    Layout(content = { name { end[0] = it.getLineRight(0) }; tag?.invoke() }) { ms, c ->
        val gap = HOME_LIST_TAG_GAP.roundToPx()
        val t = ms.getOrNull(1)?.measure(c.copy(minWidth = 0))
        val room = (c.maxWidth - (t?.let { it.width + gap } ?: 0)).coerceAtLeast(0)
        val n = ms[0].measure(c.copy(minWidth = 0, maxWidth = room))
        val nameEnd = kotlin.math.ceil(end[0]).toInt().coerceIn(0, n.width)
        val w = if (t != null) nameEnd + gap + t.width else n.width
        val h = maxOf(n.height, t?.height ?: 0)
        layout(w, h) {
            n.place(0, (h - n.height) / 2)
            t?.place(nameEnd + gap, (h - t.height) / 2)
        }
    }
}

/**
 * A game's reason tag, [HOME_LIST_TAG_GAP] after its name: its word in a thin outlined pill, no fill, the outline and
 * the word in inkDim; on the accent pill, both dark.
 */
@Composable
private fun HomeListTag(tag: String, selected: Boolean, size: TextUnit, font: androidx.compose.ui.text.font.FontFamily) {
    val colors = LocalNxColors.current
    val ink = if (selected) colors.onAccent.copy(alpha = HOME_LIST_TEXT_ON_PILL) else colors.inkDim   // role: the tag word on the accent
    Text(
        tag, color = ink, fontFamily = font, fontWeight = FontWeight.Medium, fontSize = size, lineHeight = size * 1.3f, maxLines = 1,
        modifier = Modifier.border(HOME_LIST_TAG_LINE, ink, RoundedCornerShape(percent = 50)).padding(horizontal = HOME_LIST_TAG_PAD_X, vertical = HOME_LIST_TAG_PAD_Y),
    )
}

private val HOME_LIST_TAG_LINE = 1.dp
private val HOME_LIST_TAG_PAD_X = 8.dp
private val HOME_LIST_TAG_PAD_Y = 1.dp

/** One run of List Home's facts line ([homeCaptionParts]): a value, a label (a separator too), the trophy, the clock or a [genre] pill. */
internal data class CaptionPart(val text: String, val value: Boolean, val trophy: Boolean = false, val genre: Boolean = false, val clock: Boolean = false)

/**
 * The facts [lines] as the top stats read: values (the play time, "0 of 92", the next goal's name) apart from their
 * labels ("Next:"), the trophy before the count, the clock before the play time, segments parted by the separator dot.
 */
internal fun homeCaptionParts(lines: List<InfoLine>): List<CaptionPart> = buildList {
    lines.forEachIndexed { i, line ->
        if (i > 0) add(CaptionPart(INFO_SEPARATOR, value = false))
        when (line.kind) {
            InfoKind.TIME -> {
                add(CaptionPart("", value = false, clock = true))
                line.text.split(INFO_SEPARATOR).forEachIndexed { j, t ->
                    if (j > 0) add(CaptionPart(INFO_SEPARATOR, value = false))
                    add(CaptionPart(t, value = true))
                }
            }
            InfoKind.ACHIEVEMENTS -> { add(CaptionPart("", value = false, trophy = true)); add(CaptionPart(line.text, value = true)) }
            InfoKind.COUNT, InfoKind.RELEASE -> add(CaptionPart(line.text, value = true))
            InfoKind.GENRE -> genreParts(line.text).forEachIndexed { j, g ->
                if (j > 0) add(CaptionPart(" ", value = false))
                add(CaptionPart(g, value = true, genre = true))
            }
            InfoKind.NEXT -> {
                val name = line.text.removePrefix(NEXT_PREFIX)
                if (name != line.text) add(CaptionPart(NEXT_PREFIX, value = false))
                add(CaptionPart(name, value = true))
            }
        }
    }
}

private const val NEXT_PREFIX = "Next: "

/**
 * The selected game's facts: one line in [modifier]'s box at [size], left-aligned, as the stats above it read (values
 * in the ink, labels, the dot and the trophy in their grey: [homeCaptionParts]), ellipsized; a new selection's
 * crossfades in over [HOME_LIST_CAPTION_MS]. Never moves; an app or a tool leaves it empty.
 */
@Composable
internal fun HomeFactsLine(lines: List<InfoLine>, size: TextUnit, modifier: Modifier) {
    val colors = LocalNxColors.current
    val label = colors.hint
    val icon = with(LocalDensity.current) { size.toDp() }
    // One line, not fitted to its width: the first genre alone.
    Crossfade(remember(lines) { firstGenre(lines) }, modifier, animationSpec = tween(HOME_LIST_CAPTION_MS), label = "facts") { shown ->
        val info = infoText(shown, label, icon)   // per shown lines: the outgoing line keeps its own genre pill
        val text = remember(shown, colors) {
            buildAnnotatedString {
                homeCaptionParts(shown).forEach { p ->
                    if (p.trophy) appendInlineContent(TROPHY, "[trophy]")
                    else if (p.clock) appendInlineContent(CLOCK, "[clock]")
                    else if (p.genre) appendInlineContent(genreId(p.text), p.text)
                    else withStyle(SpanStyle(color = if (p.value) colors.listText else label)) { append(p.text) }
                }
            }
        }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
            Text(
                text, color = label, fontFamily = LocalNxFont.current, fontWeight = FontWeight.SemiBold, fontSize = size, lineHeight = size,
                maxLines = 1, overflow = TextOverflow.Ellipsis, inlineContent = info.inlineContent,
            )
        }
    }
}
