package com.nxredux.mobile.ui.nx

import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.DrawableResource
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.foundation.Image
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.first

/**
 * [cycleable]: on an options page ([NxRowKind.OPTIONS]), LEFT/RIGHT change [secondary], so it shows `< value >` while
 * selected. [spacer]: on an options page, half a row of empty space between groups (never selected or tapped).
 * [section]: on an options page, a group's label ("Console settings"), drawn in the hint grey rather than as a row.
 * [tag]: a small pill before the label (List Home's "Continue", a shelf game's shelf name); null on every other row.
 */
data class NxRow(
    val label: String, val enabled: Boolean = true, val secondary: String? = null, val cycleable: Boolean = false,
    val spacer: Boolean = false, val section: Boolean = false, val tag: String? = null,
    /** A leading icon (a file list's folder), in the label's ink: dark on the pill, the list text off it. */
    val icon: DrawableResource? = null,
    /**
     * A small grey name above the row, on its own line in line with the label, never selected or tapped: a menu's group
     * name over the group's first row ([NX_ROW_HEADER_LINE], [NX_ROW_HEADER_GAP]).
     */
    val header: String? = null,
    /** [tag] after the label and its secondary instead of before (a game list's "MATCHED"). */
    val tagAfter: Boolean = false,
    /** Trailing `›` inside the row pill (context-menu items that open a submenu, prompt, or screen). */
    val chevron: Boolean = false,
)

/** Aim for ~this physical row height on any display; the row count follows from the list height. A rich row targets 1.5x this. */
val NxListPitch = 32.5.dp

/** How many rows fit in a given list height at [pitch] ([NxListPitch]; at least 1). */
fun nxRowCountFor(listHeight: Dp, pitch: Dp = NxListPitch): Int = maxOf(1, (listHeight.value / pitch.value).toInt())

/**
 * The pill's horizontal padding and the row-label inset: a fixed physical size, like the row pitch, so lists look the
 * same on every screen and orientation. Tool-page titles and details use it too so they line up with the labels.
 */
fun nxListInset(): Dp = 14.dp

/**
 * The row-label size of a list aiming at [pitch] ([NxListPitch]): 62% of that
 * target, not of the rows the list's height fits, so the text is the same on every screen and orientation. Tool-page
 * details size from it too.
 */
fun nxListLabelSize(pitch: Dp = NxListPitch): TextUnit = NxTextSizes.listLabel(pitch)

/** Bold rows with the white pill, which glides between rows (NX Redux's timing); row count adapts to the list height so rows stay a sane physical size on any screen. */
@Composable
fun NxList(
    rows: List<NxRow>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onOpen: (Int) -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    rowHeightOverride: Dp? = null,
    pillPaddingOverride: Dp? = null,
    textSizeOverride: TextUnit? = null,
    onLongPress: ((Int) -> Unit)? = null,
    endPadOverride: Dp? = null,   // the row's right margin; the scaffold sets it so labels reach 90% of the screen
    outlined: Boolean = false,    // a button row (Continue): a grey ring round the pill's place while unlit ([nxButtonRing])
    edgeMargin: Int = 0,          // rows kept in view past the selection: 1 under a scroll fade
    restInk: Color? = null,       // the unlit rows' label and icon ink (the folder picker's: inkName, its actions inkDim); null the list text
    wordInk: Color? = null,       // a word list (Settings' sections): no pill, regular weight, the selected row's label in this ink
    greyPill: Boolean = false,    // the pill a fixed grey, the lit row's words in the list text: the accent kept for a page's actions (the folder picker)
    scrollFade: Boolean = false,  // the list wears the scroll fade ([nxScrollFade]) and keeps the selection clear of it ([nxKeepRoom])
) = NxList(
    rows, { selectedIndex }, onSelect, onOpen, modifier, listState, rowHeightOverride, pillPaddingOverride, textSizeOverride,
    onLongPress, endPadOverride, outlined, edgeMargin = edgeMargin, restInk = restInk, wordInk = wordInk, greyPill = greyPill,
    scrollFade = scrollFade,
)

/**
 * [NxList] with the selection as a lambda, for scrolling at 120 Hz: it is read only where it shows (the pill's
 * glide, keeping the row in view, each row's selected and lit state), so a selection step recomposes those and the two
 * rows that changed, never the list or the screen around it.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun NxList(
    rows: List<NxRow>,
    selectedIndex: () -> Int,
    onSelect: (Int) -> Unit,
    onOpen: (Int) -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    rowHeightOverride: Dp? = null,
    pillPaddingOverride: Dp? = null,
    textSizeOverride: TextUnit? = null,
    onLongPress: ((Int) -> Unit)? = null,
    endPadOverride: Dp? = null,
    outlined: Boolean = false,
    edgeMargin: Int = 0,   // rows kept in view past the selection ([NxKeepSelectedInView]): 1 under a scroll fade
    restInk: Color? = null,
    wordInk: Color? = null,
    greyPill: Boolean = false,
    scrollFade: Boolean = false,
) {
    val colors = LocalNxColors.current.let { if (greyPill) it.copy(onAccent = it.listText) else it }
    val font = LocalNxFont.current
    val state = listState
    val tapOpens = LocalNxTapOpens.current
    if (!scrollFade) NxKeepSelectedInView(state, selectedIndex, rows.size, edgeMargin)
    val box = if (scrollFade) modifier.nxScrollFade(state) else modifier
    BoxWithConstraints(box) {
        val rowHeight = rowHeightOverride ?: (maxHeight / nxRowCountFor(maxHeight))
        val listFont = textSizeOverride ?: nxListLabel()   // a fixed size: the rows stretch to fill the height, the text does not
        val sidePad = endPadOverride ?: (maxWidth * NX_LIST_END_SHARE)
        val pillPad = pillPaddingOverride ?: nxListInset()
        val density = LocalDensity.current
        val pitch = with(density) { rowHeight.roundToPx() }
        val headed = rememberNxHeadedLayout(rows, rowHeight)
        // Whole rows the box shows, a px of float error forgiven.
        // With names, the rows whose line ends inside it.
        val identity = remember(rows) { nxPillListIdentity(rows) }
        val shown = headed?.let { h -> maxOf(1, h.rowTops.count { it + pitch <= constraints.maxHeight }) } ?: nxWholeRows(maxHeight, rowHeight, pxSlack = 1f / density.density)
        val glide = rememberNxPillGlide(identity, selectedIndex, rows.size, shown)
        val highlight = if (greyPill) colors.main.copy(alpha = NX_GREY_PILL_ALPHA) else nxHighlight()   // role: a list's grey selection pill
        // A word list ([wordInk]) draws no pill: the selected row's ink alone marks it.
        if (scrollFade) {
            // Each item's own height (a named row's takes its name), so a jump to a row off screen lands it whole.
            // Kept while the layout holds, so the keep-in-view below runs again only when the heights change.
            val sizeOf: ((Int) -> Int)? = remember(headed) { headed?.let { h -> { i -> h.itemTops[i + 1] - h.itemTops[i] } } }
            NxKeepSelectedInView(state, selectedIndex, rows.size, fade = with(density) { NX_SCROLL_FADE.roundToPx() }, sizeOf = sizeOf)
        }
        val pill = remember(glide, state, pitch, highlight, wordInk, headed, rows.size) { if (wordInk != null) Modifier.fillMaxSize() else Modifier.fillMaxSize().nxPillGlide(glide, state, pitch, highlight, headed = headed, rows = rows.size) }
        // The rows read the selection through this State, each in its own scope ([NxListRow]): a step recomposes the rows
        // whose selected or lit state changed, not every row on screen.
        val selection = rememberUpdatedState(selectedIndex)
        val style = NxListRowStyle(rowHeight, listFont, sidePad, pillPad, font, colors, outlined, restInk ?: colors.listText, wordInk)
        LazyColumn(
            state = state,
            modifier = pill,
            flingBehavior = rememberNxRowSnapFling(state),
        ) {
            itemsIndexed(rows) { i, row ->
                val selected by remember(i) { derivedStateOf { i == selection.value() } }
                val lit by remember(glide, i, wordInk) { derivedStateOf { wordInk == null && i == glide.litIndex } }   // on-pill colours follow the gliding pill (none without one)
                val header = row.header
                if (header == null || headed == null) NxListRow(row, i, selected, lit, style, sidePad, glide, tapOpens, onSelect, onOpen, onLongPress)
                else Column {
                    with(density) { NxRowHeader(header, headed.namePx.toDp(), headed.gapAbove(i).toDp(), style, sidePad) }
                    NxListRow(row, i, selected, lit, style, sidePad, glide, tapOpens, onSelect, onOpen, onLongPress)
                }
            }
        }
    }
}

/** The share of a list's width kept clear at its rows' end (without an end pad of its own). */
internal const val NX_LIST_END_SHARE = 0.044f

/** A word list's line box as a share of its size, as Settings' section words. */
internal const val NX_WORD_LINE = 1.2f

/** A [NxList]'s grey pill ([NxList]'s greyPill): the list text's grey, faint on black, so its words stay light. */
internal const val NX_GREY_PILL_ALPHA = 0.22f

/** What every row of one [NxList] shares: its pitch, label size, margins, font and colours. */
internal data class NxListRowStyle(
    val rowHeight: Dp, val listFont: TextUnit, val sidePad: Dp, val pillPad: Dp, val font: FontFamily, val colors: NxColors,
    val outlined: Boolean = false,
    val rest: Color = colors.listText,   // an unlit row's label and icon
    val word: Color? = null,             // a word list's selected label ([NxList]'s wordInk): Settings' section words; null: the pill marks it
)

/** One [NxList] row: its tag ([NxRow.tag]), label (and muted secondary), on-pill colours while [lit], scrolling (marquee) while [selected]. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NxListRow(
    row: NxRow, i: Int, selected: Boolean, lit: Boolean, style: NxListRowStyle, endPad: Dp, glide: NxPillGlide,
    tapOpens: (Int) -> Boolean, onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?,
) {
    Box(
        Modifier.fillMaxWidth().height(style.rowHeight)
            .combinedClickable(
                onClick = { nxTap(i, selected, tapOpens(i), onSelect, onOpen) },
                onLongClick = onLongPress?.let { lp -> { lp(i) } },
            )
            .padding(end = endPad),   // flush to the left edge; keep the right margin for landscape (and the top icons clear)
        contentAlignment = Alignment.CenterStart,
    ) {
        // The pill itself is drawn once behind the list (nxPillGlide); the row reports its pill-content size.
        val textModifier = Modifier.onSizeChanged { glide.sizes[i] = it }
            .then(if (style.outlined && !lit) Modifier.nxButtonRing(style.colors) else Modifier)
            .padding(horizontal = style.pillPad, vertical = style.rowHeight * NX_PILL_PAD)
        val tag = row.tag
        val icon = row.icon
        if (tag == null && icon == null && !row.chevron) NxListRowLabel(row, selected, lit, style, textModifier)
        else Row(
            textModifier.then(if (style.word != null && row.chevron) Modifier.fillMaxWidth() else Modifier)
                .alpha(if (row.enabled) 1f else NX_DISABLED_ALPHA),   // role: a disabled row
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) NxRowIcon(icon, lit, style)
            if (tag != null && !row.tagAfter) NxRowTag(tag, lit, style)
            // The pill wraps the icon, the tag, the label and any chevron; the label alone scrolls (marquee) or ellipsizes in what's left.
            NxListRowLabel(row.copy(enabled = true), selected, lit, style, Modifier.weight(1f, fill = style.word != null && row.chevron))
            if (tag != null && row.tagAfter) NxRowTag(tag, lit, style, after = true)
            if (row.chevron) {
                Spacer(Modifier.width(8.dp))
                Text(
                    "›",
                    color = when {
                        lit -> style.colors.onAccent
                        selected && style.word != null -> style.word
                        else -> style.colors.inkDim
                    },
                    fontFamily = style.font, fontWeight = FontWeight.SemiBold,
                    fontSize = style.listFont, lineHeight = style.listFont, maxLines = 1,
                )
            }
        }
    }
}

/**
 * A row's [NxRow.tag] (List Home's "Continue", as the handheld's `home_list_layout.c` tag): 15 sp on a 20 sp line,
 * padded 2 x 8 dp in a round pill, 10 dp before the label ([after]: 10 dp after it). Unlit: the list text at 14% behind
 * the list text; lit: black at 14% over the pill, its text in the on-pill ink.
 */
@Composable
private fun NxRowTag(tag: String, lit: Boolean, style: NxListRowStyle, after: Boolean = false) {
    val colors = style.colors
    val fill = if (lit) Color.Black.copy(alpha = NX_TAG_FILL_ALPHA) else colors.inkFaint   // role: lit, the tag pill on the accent
    Box(
        Modifier.padding(start = if (after) 10.dp else 0.dp, end = if (after) 0.dp else 10.dp).background(fill, RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 2.dp),
    ) {
        Text(
            tag, color = if (lit) colors.onAccent else colors.listText, fontFamily = style.font, fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp.pinned(), lineHeight = 20.sp.pinned(), maxLines = 1,
        )
    }
}

/** A row's [NxRow.icon]: as tall as the label's cap-to-baseline line, 8 dp before it, in its ink. */
@Composable
private fun NxRowIcon(icon: DrawableResource, lit: Boolean, style: NxListRowStyle) {
    val size = with(LocalDensity.current) { style.listFont.toDp() }
    Image(
        painterResource(icon), contentDescription = null, modifier = Modifier.padding(end = 8.dp).size(size),
        colorFilter = ColorFilter.tint(if (lit) style.colors.onAccent else style.rest),
    )
}

/**
 * A [NxRow.header]: [gap] of space, then the name centred in a [line] tall line, starting where the labels start, in
 * the hint grey at [NX_ROW_HEADER_TEXT] of the label size. No click: a tap on it does nothing.
 */
@Composable
private fun NxRowHeader(name: String, line: Dp, gap: Dp, style: NxListRowStyle, endPad: Dp) {
    Box(
        Modifier.fillMaxWidth().padding(top = gap).height(line).padding(start = style.pillPad, end = endPad),
        contentAlignment = Alignment.CenterStart,
    ) {
        val size = style.listFont * NX_ROW_HEADER_TEXT
        Text(
            name, color = style.colors.hint, fontFamily = style.font, fontWeight = FontWeight.SemiBold,
            fontSize = size, lineHeight = size, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

/** A [NxRow.header]'s text as a share of the row label: small enough to read as a caption, not a row. */
internal const val NX_ROW_HEADER_TEXT = 0.65f

/** A [NxRow.header]'s line as a share of the row height. */
internal const val NX_ROW_HEADER_LINE = 0.72f

/** The space above a [NxRow.header] that is not the list's first: it sets the group off from the row above. */
internal val NX_ROW_HEADER_GAP = 8.dp

/** [rows]' [NxHeadedLayout] at [rowHeight], or null when no row carries a [NxRow.header] (an evenly spaced list). */
@Composable
internal fun rememberNxHeadedLayout(rows: List<NxRow>, rowHeight: Dp): NxHeadedLayout? {
    val density = LocalDensity.current
    val gap = NX_ROW_HEADER_GAP
    return remember(rows, rowHeight, density, gap) {
        if (rows.none { it.header != null }) null
        else with(density) { nxHeadedLayout(rows.map { it.header != null }, rowHeight.roundToPx(), (rowHeight * NX_ROW_HEADER_LINE).roundToPx(), gap.roundToPx()) }
    }
}

/**
 * The px [count] rows of [rowPx] take, their names ([headed]) included: the rows' own rounded px, as the lazy list lays
 * them out, so a list sized to it holds them exactly instead of scrolling by the rounding.
 */
internal fun nxListContentPx(count: Int, rowPx: Int, headed: NxHeadedLayout?): Int = headed?.height ?: (rowPx * count)

/** The height [rows] take in an [NxList] of [rowHeight] rows, their [NxRow.header] names included ([nxListContentPx]). */
@Composable
internal fun nxListContentHeight(rows: List<NxRow>, rowHeight: Dp): Dp {
    val headed = rememberNxHeadedLayout(rows, rowHeight)
    return with(LocalDensity.current) { nxListContentPx(rows.size, rowHeight.roundToPx(), headed).toDp() }
}

/** A [NxRowTag]'s fill alpha, lit or not. */
internal const val NX_TAG_FILL_ALPHA = 0.14f

/** A [NxListRow]'s label and muted secondary, scrolling (marquee) while [selected]. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NxListRowLabel(row: NxRow, selected: Boolean, lit: Boolean, style: NxListRowStyle, textModifier: Modifier) {
    val colors = style.colors
    val listFont = style.listFont
    Text(
        text = buildAnnotatedString {
            append(row.label)
            row.secondary?.let {
                append("  ")
                // Secondary text (a folder, a tag, a count) is muted and smaller than the label.
                val muted = when {
                    lit -> colors.onAccentMuted
                    selected && style.word != null -> style.word
                    else -> colors.hint
                }
                withStyle(SpanStyle(color = muted, fontSize = NxTextSizes.secondary(listFont))) { append(it) }
            }
        },
        color = when {
            lit -> colors.onAccent
            selected && style.word != null -> style.word
            else -> style.rest
        },
        // A word list (the in-game menu's words): semibold as every row, a touch tight, on a 1.2 line box with the word
        // centred in it (a box only as tall as the font cuts its descenders).
        fontFamily = style.font, fontWeight = FontWeight.SemiBold, fontSize = listFont,
        lineHeight = if (style.word != null) listFont * NX_WORD_LINE else listFont,
        style = if (style.word != null) TextStyle(lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)) else TextStyle.Default,
        letterSpacing = if (style.word != null) (-0.01).em else TextUnit.Unspecified,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = textModifier.alpha(if (row.enabled) 1f else NX_DISABLED_ALPHA).let { if (selected) it.basicMarquee() else it },   // role: a disabled row
    )
}

/**
 * The fling of every NX list: after any touch scroll (a fling, a slow drag let go, an overscroll at either end) the
 * list comes to rest with a row's top on the viewport's top. Snapping to the start, not Compose's default centre: the
 * list slots hold a whole number of rows, so a start-aligned rest shows only whole rows, while centring a row in an even
 * number of them leaves half a row cut at the top and the bottom.
 */
@Composable
internal fun rememberNxRowSnapFling(state: LazyListState): FlingBehavior = rememberSnapFlingBehavior(state, SnapPosition.Start)

/**
 * The px height of a list slot showing [rows] rows of [rowPx] each (plus an options gap of [gapPx]). The lazy list lays
 * each row out at its own rounded px, so a slot of [rows] x a fractional dp row can come out a px or two off their sum:
 * a start-snapped list ([rememberNxRowSnapFling]) would then rest with that much of a row cut at the bottom, or a sliver
 * of the row above showing at the end. Sized from the rounded row, the slot holds the rows exactly.
 */
internal fun nxRowsSlotPx(rowPx: Int, rows: Int, gapPx: Int = 0): Int = rowPx * rows + gapPx

/** The whole-px row that fits [rows] times in [slotPx] (the under-[rows] px left over goes below the rows). */
internal fun nxFitRowPx(slotPx: Int, rows: Int): Int = slotPx / maxOf(1, rows)

/** A disabled row's opacity. */
internal const val NX_DISABLED_ALPHA = 0.38f

/** The scroll that brings a list's highlighted row into view ([nxKeepInViewScroll]). */
internal sealed interface NxKeepInView {
    data object None : NxKeepInView
    /** Scroll by [px] (the row is partly on screen). */
    data class By(val px: Int) : NxKeepInView
    /** Jump to [index] at [offset] (negative: the row lands that far below the top). */
    data class ToItem(val index: Int, val offset: Int) : NxKeepInView
}

/**
 * The smallest scroll that brings row [selected] fully into view: by its overflow when it is partly visible ([itemOffset]
 * and [itemSize], null when off screen), else a jump that lands it on the last line when it lies past [lastVisible] (one
 * [rowHeight] above the viewport's end) or on the top line when before it.
 */
internal fun nxKeepInViewScroll(
    selected: Int, itemOffset: Int?, itemSize: Int, viewportStart: Int, viewportEnd: Int, lastVisible: Int, rowHeight: Int,
): NxKeepInView {
    if (itemOffset != null) {
        val overflowBottom = itemOffset + itemSize - viewportEnd
        val overflowTop = viewportStart - itemOffset
        return when {
            overflowBottom > 0 -> NxKeepInView.By(overflowBottom)
            overflowTop > 0 -> NxKeepInView.By(-overflowTop)
            else -> NxKeepInView.None
        }
    }
    return if (selected > lastVisible) NxKeepInView.ToItem(selected, -(viewportEnd - viewportStart - rowHeight))
    else NxKeepInView.ToItem(selected, 0)
}

/**
 * [nxKeepInViewScroll] with [margin] rows kept in view past row [selected] on both sides (clamped to the list's [count]
 * rows), so it never rests on the line under a scroll fade while more is that way: the row [margin] below is brought in
 * first, else the row [margin] above. [offsetOf]: a row's offset when it is on screen, null when not; [lastVisible]: the
 * last row on screen.
 */
internal fun nxKeepInViewMargin(
    selected: Int, margin: Int, count: Int, offsetOf: (Int) -> Int?, itemSize: Int, viewportStart: Int, viewportEnd: Int,
    lastVisible: Int, rowHeight: Int,
): NxKeepInView {
    val below = minOf(count - 1, selected + margin)
    val above = maxOf(0, selected - margin)
    val down = nxKeepInViewScroll(below, offsetOf(below), itemSize, viewportStart, viewportEnd, lastVisible, rowHeight)
    if (down is NxKeepInView.By && down.px > 0 || down is NxKeepInView.ToItem && below > lastVisible) return down
    val up = nxKeepInViewScroll(above, offsetOf(above), itemSize, viewportStart, viewportEnd, lastVisible, rowHeight)
    return if (up is NxKeepInView.By && up.px < 0 || up is NxKeepInView.ToItem) up else NxKeepInView.None
}

/**
 * The px kept in view above and below a selected row [itemSize] tall, under a scroll fade [fade] tall: on each side the
 * neighbouring row's laid-out height ([before], [after]) where it is taller than the fade, else the fade. So the
 * selection never rests under the fade and the next row that way shows whole (its far end under the fade). No
 * neighbour (null): 0, the list's end, where no fade shows. When both don't fit the [viewport] around the row, the
 * smaller side keeps its room up to half of what is free and the larger takes the rest.
 */
internal fun nxKeepRoom(itemSize: Int, before: Int?, after: Int?, fade: Int, viewport: Int): Pair<Int, Int> {
    val b = before?.let { maxOf(fade, it) } ?: 0
    val a = after?.let { maxOf(fade, it) } ?: 0
    val free = (viewport - itemSize).coerceAtLeast(0)
    if (b + a <= free) return b to a
    val small = minOf(minOf(b, a), free / 2)
    return if (b <= a) small to free - small else free - small to small
}

/**
 * [nxKeepInViewScroll] keeping [before] px in view above row [selected] and [after] px below it ([nxKeepRoom]), for
 * rows of differing heights, where a row margin can't promise that. The list clamps a scroll past its ends.
 */
internal fun nxKeepInViewEdge(
    selected: Int, itemOffset: Int?, itemSize: Int, before: Int, after: Int, viewportStart: Int, viewportEnd: Int, lastVisible: Int,
): NxKeepInView {
    if (itemOffset != null) return nxKeepInViewScroll(
        selected, itemOffset - before, itemSize + before + after, viewportStart, viewportEnd, lastVisible, itemSize + before + after,
    )
    return if (selected > lastVisible) NxKeepInView.ToItem(selected, -(viewportEnd - viewportStart - itemSize - after))
    else NxKeepInView.ToItem(selected, -before)
}

/** [NxKeepSelectedInView] reading [selectedIndex] in its own scope (only this recomposes on a selection step). */
@Composable
internal fun NxKeepSelectedInView(state: LazyListState, selectedIndex: () -> Int, count: Int, margin: Int = 0, fade: Int = 0, sizeOf: ((Int) -> Int)? = null) =
    NxKeepSelectedInView(state, selectedIndex(), count, margin, fade, sizeOf)

/**
 * Keeps the highlighted row of a lazy list on screen: the smallest scroll that brings it fully into view, or a jump
 * (landing it on the last line when moving down past the visible rows). Shared by [NxList] and [NxRichList]. It waits
 * for the list's first layout of its [count] rows (before that the layout info is empty and the row would land on the
 * top line); the first placement is instant, later moves animate. [margin]: rows kept in view past it on both sides
 * ([nxKeepInViewMargin]; none while the list shows under three rows). [fade]: instead, for rows of differing heights
 * under a fade that many px tall, the fade or the neighbouring row, whichever is taller, kept in view past it on both
 * sides ([nxKeepRoom], [nxKeepInViewEdge]). [sizeOf]: with [fade], each item's px height where the list knows it, for an
 * item not laid out yet (else taken as the list's row); a new one (the heights changed: a text size) keeps it in view again.
 */
@Composable
internal fun NxKeepSelectedInView(state: LazyListState, selectedIndex: Int, count: Int, margin: Int = 0, fade: Int = 0, sizeOf: ((Int) -> Int)? = null) {
    val placed = remember(state) { BooleanArray(1) }   // a plain flag: whether the first placement has happened
    LaunchedEffect(selectedIndex, count, fade, sizeOf) {
        if (selectedIndex !in 0 until count) return@LaunchedEffect   // nothing of this list highlighted (an unfocused pane, the rows under it)
        val layoutInfo = snapshotFlow { state.layoutInfo }
            .first { it.totalItemsCount == count && it.viewportEndOffset > it.viewportStartOffset && it.visibleItemsInfo.isNotEmpty() }
        val item = layoutInfo.visibleItemsInfo.firstOrNull { it.index == selectedIndex }
        // A row, not an options gap, nor a list's footer (a picture under the rows).
        val rowPx = layoutInfo.visibleItemsInfo.filter { it.key != NX_LIST_FOOTER_KEY }.maxOfOrNull { it.size } ?: layoutInfo.visibleItemsInfo.maxOf { it.size }
        val shown = (layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset) / maxOf(1, rowPx)
        val scroll = if (fade > 0) {
            // A neighbour not laid out yet (off screen) is taken as the list's row.
            fun size(i: Int): Int? = if (i in 0 until count) layoutInfo.visibleItemsInfo.firstOrNull { it.index == i }?.size ?: sizeOf?.invoke(i) ?: rowPx else null
            val itemSize = item?.size ?: sizeOf?.invoke(selectedIndex) ?: rowPx
            val viewport = layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset
            val (before, after) = nxKeepRoom(itemSize, size(selectedIndex - 1), size(selectedIndex + 1), fade, viewport)
            nxKeepInViewEdge(
                selectedIndex, item?.offset, itemSize, before, after,
                layoutInfo.viewportStartOffset, layoutInfo.viewportEndOffset, layoutInfo.visibleItemsInfo.last().index,
            )
        } else if (margin > 0 && shown >= 3) nxKeepInViewMargin(
            selectedIndex, margin, count,
            offsetOf = { r -> layoutInfo.visibleItemsInfo.firstOrNull { it.index == r }?.offset },
            itemSize = rowPx, viewportStart = layoutInfo.viewportStartOffset, viewportEnd = layoutInfo.viewportEndOffset,
            lastVisible = layoutInfo.visibleItemsInfo.last().index, rowHeight = rowPx,
        ) else nxKeepInViewScroll(
            selected = selectedIndex,
            itemOffset = item?.offset, itemSize = item?.size ?: 0,
            viewportStart = layoutInfo.viewportStartOffset, viewportEnd = layoutInfo.viewportEndOffset,
            lastVisible = layoutInfo.visibleItemsInfo.last().index,
            rowHeight = rowPx,
        )
        val animate = placed[0]
        placed[0] = true
        when (scroll) {
            NxKeepInView.None -> Unit
            is NxKeepInView.By -> if (animate) state.animateScrollBy(scroll.px.toFloat()) else state.scrollBy(scroll.px.toFloat())
            is NxKeepInView.ToItem ->
                if (animate) state.animateScrollToItem(scroll.index, scroll.offset) else state.scrollToItem(scroll.index, scroll.offset)
        }
    }
}

/** A button's grey ring, [NX_BUTTON_RING] wide round [shape]. Lit, the pill takes its place. */
internal fun Modifier.nxButtonRing(colors: NxColors, shape: Shape = RoundedCornerShape(50)): Modifier =
    border(NX_BUTTON_RING, colors.hint.copy(alpha = 0.6f), shape)   // role: a button's grey ring

/** [nxButtonRing]'s width. */
private val NX_BUTTON_RING = 1.5.dp
