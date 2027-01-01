package com.nxredux.mobile.ui.components

import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.DrawableResource
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.nxredux.mobile.library.GameMarks
import com.nxredux.mobile.ui.theme.LocalNxColors
import com.nxredux.mobile.ui.theme.LocalNxFont
import com.nxredux.mobile.ui.theme.NxColors
import com.nxredux.mobile.ui.theme.NxTextSizes
import com.nxredux.mobile.ui.theme.nxHighlight

/**
 * [cycleable]: on an options page ([NxRowKind.OPTIONS]), LEFT/RIGHT change [secondary], so it shows `< value >` while
 * selected. [spacer]: on an options page, half a row of empty space between groups (never selected or tapped).
 * [section]: on an options page, a group's label ("Console settings"), drawn in the hint grey rather than as a row.
 * [tag]: a word in a tag pill ([NxTagPill]) after the label and its secondary (a game's badge, "MATCHED").
 * [state]: [secondary] is where the row's work stands ("Not found"), so a long label is cut before it is.
 */
data class NxRow(
    val label: String, val enabled: Boolean = true, val secondary: String? = null, val cycleable: Boolean = false,
    val spacer: Boolean = false, val section: Boolean = false, val tag: String? = null,
    /** A leading icon (a file list's folder), in the label's ink: dark on the pill, the list text off it. */
    val icon: DrawableResource? = null,
    /** Trailing `›` inside the row pill (context-menu items that open a submenu, prompt, or screen). */
    val chevron: Boolean = false,
    val state: Boolean = false,
    /** A game's marks, glyphs after the label and the [tag]. */
    val marks: GameMarks = GameMarks.NONE,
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

/**
 * Bold rows with the accent pill gliding between them; the row count follows the list height so rows keep a steady
 * physical size.
 */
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
    endPadOverride: Dp? = null,   // the row's end margin; default [NX_LIST_END_SHARE] of the width
    edgeMargin: Int = 0,          // rows kept in view past the selection: 1 under a scroll fade
    restInk: Color? = null,       // the unlit rows' label and icon ink (the folder picker's: inkName); null the list text
    wordInk: Color? = null,       // a word list (the context menu, the in-game menu): no pill, regular weight, the selected row's label in this ink
    greyPill: Boolean = false,    // the pill a fixed grey, the lit row's words in the list text: the accent kept for a page's actions (the folder picker)
    scrollFade: Boolean = false,  // the list wears the scroll fade ([nxScrollFade]) and keeps the selection clear of it ([nxKeepRoom])
) = NxList(
    rows, { selectedIndex }, onSelect, onOpen, modifier, listState, rowHeightOverride, pillPaddingOverride, textSizeOverride,
    onLongPress, endPadOverride, edgeMargin = edgeMargin, restInk = restInk, wordInk = wordInk, greyPill = greyPill,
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
    edgeMargin: Int = 0,   // rows kept in view past the selection ([NxKeepSelectedInView]): 1 under a scroll fade
    restInk: Color? = null,
    wordInk: Color? = null,
    greyPill: Boolean = false,
    scrollFade: Boolean = false,
) {
    val colors = LocalNxColors.current.let { if (greyPill) it.copy(onAccent = it.listText) else it }
    val font = LocalNxFont.current
    val tapOpens = LocalNxTapOpens.current
    if (!scrollFade) NxKeepSelectedInView(listState, selectedIndex, rows.size, edgeMargin)
    val box = if (scrollFade) modifier.nxScrollFade(listState) else modifier
    BoxWithConstraints(box) {
        val rowHeight = rowHeightOverride ?: (maxHeight / nxRowCountFor(maxHeight))
        val listFont = textSizeOverride ?: nxListLabel()   // a fixed size: the rows stretch to fill the height, the text does not
        val sidePad = endPadOverride ?: (maxWidth * NX_LIST_END_SHARE)
        val pillPad = pillPaddingOverride ?: nxListInset()
        val density = LocalDensity.current
        val pitch = with(density) { rowHeight.roundToPx() }
        val identity = remember(rows) { nxPillListIdentity(rows) }
        // Whole rows the box shows, a px of float error forgiven.
        val shown = nxWholeRows(maxHeight, rowHeight, pxSlack = 1f / density.density)
        val highlight = if (greyPill) colors.main.copy(alpha = NX_GREY_PILL_ALPHA) else nxHighlight()   // role: a list's grey selection pill
        val style = NxListRowStyle(rowHeight, listFont, sidePad, pillPad, font, colors, restInk ?: colors.listText, wordInk)
        // A word list ([wordInk]) draws no pill: the selected row's ink alone marks it.
        NxPillLazyList(
            rows, identity, selectedIndex, listState, Modifier.fillMaxSize(), pitch, shown,
            pill = highlight.takeIf { wordInk == null }, pillRows = rows.size,
        ) { i, row, selected, lit, glide ->
            NxListRow(row, i, selected.value, lit.value, style, sidePad, glide, tapOpens, onSelect, onOpen, onLongPress)
        }
        if (scrollFade) NxKeepSelectedInView(listState, selectedIndex, rows.size, fade = with(density) { NX_SCROLL_FADE.roundToPx() })
    }
}

/** The share of a list's width kept clear at its rows' end (without an end pad of its own). */
internal const val NX_LIST_END_SHARE = 0.044f

/** A word list's line box as a share of its size. */
internal const val NX_WORD_LINE = 1.2f

/** A [NxList]'s grey pill ([NxList]'s greyPill): the list text's grey, faint on black, so its words stay light. */
internal const val NX_GREY_PILL_ALPHA = 0.22f

/** What every row of one [NxList] shares: its pitch, label size, margins, font and colours. */
internal data class NxListRowStyle(
    val rowHeight: Dp, val listFont: TextUnit, val sidePad: Dp, val pillPad: Dp, val font: FontFamily, val colors: NxColors,
    val rest: Color = colors.listText,   // an unlit row's label and icon
    val word: Color? = null,             // a word list's selected label ([NxList]'s wordInk); null: the pill marks it
)

/** One [NxList] row: its label (and muted secondary), its tag ([NxRow.tag]) after them, on-pill colours while [lit], scrolling (marquee) while [selected]. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NxListRow(
    row: NxRow, i: Int, selected: Boolean, lit: Boolean, style: NxListRowStyle, endPad: Dp, glide: NxPillGlide,
    tapOpens: (Int) -> Boolean, onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?,
) {
    Box(
        Modifier.fillMaxWidth().height(style.rowHeight)
            .nxRowTap(i, { selected }, tapOpens, onSelect, onOpen, onLongPress)
            .padding(end = endPad),   // flush to the left edge; keep the right margin for landscape (and the top icons clear)
        contentAlignment = Alignment.CenterStart,
    ) {
        // The pill itself is drawn once behind the list (nxPillGlide); the row reports its pill-content size.
        val textModifier = Modifier.nxPillSize(glide, i)
            .padding(horizontal = style.pillPad, vertical = style.rowHeight * NX_PILL_PAD)
        val tail = row.tail
        val icon = row.icon
        if (row.state && row.secondary != null) NxListRowState(row, row.secondary, selected, lit, style, textModifier)
        else if (tail == null && icon == null && !row.chevron) NxListRowLabel(row, selected, lit, style, textModifier)
        else Row(
            textModifier.then(if (style.word != null && row.chevron) Modifier.fillMaxWidth() else Modifier)
                .alpha(if (row.enabled) 1f else NX_DISABLED_ALPHA),   // role: a disabled row
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) NxRowIcon(icon, lit, style)
            // The pill wraps the icon, the label, the tag and any chevron; the label alone scrolls (marquee) or ellipsizes in what's left.
            NxListRowLabel(row.copy(enabled = true), selected, lit, style, Modifier.weight(1f, fill = style.word != null && row.chevron))
            if (tail != null) {
                // A word list's label keeps a whole line of its own ([NxListRowLabel]).
                val tagRow = nxTagRowHeight(style.listFont, LocalDensity.current, if (style.word != null) style.listFont * NX_WORD_LINE else TextUnit.Unspecified)
                Spacer(Modifier.width(nxTagSize(tagRow).gap))
                val ink = when {
                    lit -> style.colors.onAccent
                    selected && style.word != null -> style.word
                    else -> style.rest
                }
                NxNameTailRow(tail, style.listFont, ink) { NxTagPill(it, onAccentPill = lit, colors = style.colors, rowHeight = tagRow) }
            }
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

/** A row's [NxRow.icon]: as tall as the label's cap-to-baseline line, 8 dp before it, in its ink. */
@Composable
private fun NxRowIcon(icon: DrawableResource, lit: Boolean, style: NxListRowStyle) {
    val size = with(LocalDensity.current) { style.listFont.toDp() }
    Image(
        painterResource(icon), contentDescription = null, modifier = Modifier.padding(end = 8.dp).size(size),
        colorFilter = ColorFilter.tint(if (lit) style.colors.onAccent else style.rest),
    )
}

/** A [NxRow.state] row's [state] after its label ([NxLabelAndState]). */
@Composable
private fun NxListRowState(row: NxRow, state: String, selected: Boolean, lit: Boolean, style: NxListRowStyle, modifier: Modifier) =
    NxLabelAndState(
        modifier,
        label = { NxListRowLabel(row.copy(secondary = null), selected, lit, style, it) },
        state = {
            Text(
                state, color = if (lit) style.colors.onAccentMuted else style.colors.hint, fontFamily = style.font, fontWeight = FontWeight.SemiBold,
                fontSize = NxTextSizes.secondary(style.listFont), lineHeight = style.listFont, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = it.alpha(if (row.enabled) 1f else NX_DISABLED_ALPHA),   // role: a disabled row
            )
        },
    )

/** A row's [label] and, on its baseline, its [state] ([NxRow.state]): the label is cut first; a state with a long reason stops at [ROW_STATE_SHARE] of the row. */
@Composable
internal fun NxLabelAndState(modifier: Modifier, label: @Composable (Modifier) -> Unit, state: @Composable (Modifier) -> Unit) {
    Row(modifier) {
        label(Modifier.weight(1f, fill = false).alignByBaseline())
        state(
            Modifier.alignByBaseline().layout { m, c ->
                val p = m.measure(c.copy(maxWidth = (c.maxWidth * ROW_STATE_SHARE).toInt()))
                layout(p.width, p.height) { p.place(0, 0) }
            }.padding(start = 10.dp),
        )
    }
}

/** The most of a row its state takes ([NxLabelAndState]). */
private const val ROW_STATE_SHARE = 0.6f

/** A [NxListRow]'s label and muted secondary, scrolling (marquee) while [selected]. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NxListRowLabel(row: NxRow, selected: Boolean, lit: Boolean, style: NxListRowStyle, textModifier: Modifier) {
    val colors = style.colors
    val listFont = style.listFont
    Text(
        // Secondary text (a folder, a tag, a count) is muted and smaller than the label.
        text = nxRowLabel(
            row,
            muted = when {
                lit -> colors.onAccentMuted
                selected && style.word != null -> style.word
                else -> colors.hint
            },
            listFont,
        ),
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

/** A button's grey ring, [NX_BUTTON_RING] wide round [shape]. Lit, the pill takes its place. */
internal fun Modifier.nxButtonRing(colors: NxColors, shape: Shape = RoundedCornerShape(50)): Modifier =
    border(NX_BUTTON_RING, buttonRingInk(colors), shape)

/** [nxButtonRing] as a stroke, for a button that draws its ring itself ([NxPillButton]). */
internal fun nxButtonRingStroke(colors: NxColors): BorderStroke = BorderStroke(NX_BUTTON_RING, buttonRingInk(colors))

private fun buttonRingInk(colors: NxColors): Color = colors.hint.copy(alpha = 0.6f)   // role: a button's grey ring

/** [nxButtonRing]'s width. */
private val NX_BUTTON_RING = 1.5.dp
