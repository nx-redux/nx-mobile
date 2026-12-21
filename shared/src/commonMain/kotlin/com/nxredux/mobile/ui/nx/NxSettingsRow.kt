package com.nxredux.mobile.ui.nx

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.gestures.animateScrollBy
import kotlinx.coroutines.flow.first
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nxredux.mobile.ui.LocalSettingsBlock
import com.nxredux.mobile.ui.SettingsRowsBlock

/*
 * The app's touch settings rows (Settings' value pages, Emulator Settings, Game Settings), drawn as the in-game menu's
 * options rows are, with the same touch row and controls (NxTouchRows.kt); a group label, a spacer, a paragraph, a
 * button and a disabled row are this list's own.
 */

/**
 * The row [NxKeepSelectedInView] keeps clear of the fades: the footer ([footer]) or the selection; a selection with only
 * group labels, spacers or paragraphs above it keeps the list at its top instead, so its first label isn't scrolled
 * under the top fade just to clear the selection.
 */
internal fun nxKeepTarget(rows: List<NxSettingRow>, selected: Int, footer: Boolean): Int = when {
    footer -> rows.size
    selected > 0 && rows.take(selected).all { it.section || it.spacer || it.paragraph } -> 0
    else -> selected
}

/**
 * One touch settings row. [info]: its description line (at most [SETTING_DESC_LINES] on the row); [detail]: a fuller
 * text the info popup shows when [info] is a short line of it. [choices]: every value's label in LEFT / RIGHT order
 * (empty: not a value row), [index] the current one's (-1 none). [value]: a text on the right of a row without choices
 * (a count, a read-only value). [opens]: it opens a page (`›`). [section]: a group's label, grey, never selected;
 * [spacer]: half a row of space between groups. [warning]: the description is a problem, in the warning colour.
 */
data class NxSettingRow(
    val label: String,
    override val info: String = "",
    override val detail: String = "",
    val choices: List<String> = emptyList(),
    val index: Int = -1,
    val value: String? = null,
    val opens: Boolean = false,
    val enabled: Boolean = true,
    val section: Boolean = false,
    val spacer: Boolean = false,
    val warning: Boolean = false,
    /** A button's label on the row's right (Library's Rescan): the row's tap (or A) is its press. */
    val button: String? = null,
    /** Standalone outlined pill button row whose [label] is the button text (Reset to defaults, Clear all, etc.). */
    val pillButton: Boolean = false,
    /** [label] as a plain paragraph (System's licences): the hint colour across the row, wrapping; never selected or tapped. */
    val paragraph: Boolean = false,
    /** Its values as a segmented button however many or long they are (they go under the text when they don't fit beside it). */
    val segmented: Boolean = false,
    /**
     * What A does here when no console menu would guess it (Copy, Install, Reset, Remove): shown on the row, the A glyph
     * and this word at its value's place, while it has the focus and a pad is in use. Null: A does the obvious.
     */
    val action: String? = null,
    /** A colour per value (0xAARRGGBB, [NX_SWATCH_AUTO] for one that follows the accent): circles under the text ([NxSwatches]). */
    val swatches: List<Int>? = null,
    /** An add row (Library's Add ROM folder): a "+" before its name and description, no value. */
    val adds: Boolean = false,
    /**
     * The pad is changing this row ([NxPadA.EDIT]): LEFT / RIGHT step its value until A or B. Drawn with an accent ring
     * round its plate and `<` `>` round its control, so it reads apart from a row only selected.
     */
    val editing: Boolean = false,
    /**
     * A tap on the row's own area (its name, its line) acts as A does ([NxSettingRowTap.OPEN]) though it has a switch:
     * a list of things picked one by one (Kids Mode's Allowed apps), where the whole row is the target.
     */
    val tapActs: Boolean = false,
    /** Its values are on a list page of its own (the in-game shader picker): drawn and pressed as a picker row whatever its [choices]. */
    val opensList: Boolean = false,
    /** The value as the row words it when that says more than its choice's label (the in-game menu's "Auto · 2x now"). */
    val shown: String? = null,
    /** An action as its word alone, on the accent pill while selected ([ActionWordRow]): the in-game options' Reset and Save rows. */
    val word: Boolean = false,
) : NxDescribedRow

/** What A does on a row with a pad ([padA]). */
enum class NxPadA {
    /** Nothing of its own: the screen's A (open, act). */
    NONE,
    /** A switch: A flips it. */
    FLIP,
    /** Many or long values: A opens the picker. */
    PICK,
    /** Segments, swatches or a stepped value: A starts changing it ([NxSettingRow.editing]); LEFT / RIGHT step, A or B stop. */
    EDIT,
}

/** What A does on [this] row with a pad: flip a switch, open a picker, change segments, swatches or a value in place. */
val NxSettingRow.padA: NxPadA get() = when {
    !enabled || choices.size < 2 -> NxPadA.NONE
    control == NxSettingControl.SWITCH -> NxPadA.FLIP
    control == NxSettingControl.PICKER -> NxPadA.PICK
    else -> NxPadA.EDIT
}

/** A's hint on [this] row by [padA]: Toggle, Choose or Change; null when A does nothing of the row's own. */
val NxSettingRow.padAHint: Hint? get() = when (padA) {
    NxPadA.FLIP -> Hint(NxButton.A, "Toggle")
    NxPadA.PICK -> Hint(NxButton.A, "Choose")
    NxPadA.EDIT -> Hint(NxButton.A, "Change")
    NxPadA.NONE -> null
}

/** [this] value row's hints: A's alone ([padAHint]: Toggle, Choose or Change); LEFT / RIGHT step it only after A's Change. */
val NxSettingRow.valueHints: List<Hint> get() = listOfNotNull(padAHint)

/** The hints while a row is being changed ([NxSettingRow.editing]): LEFT / RIGHT change it, A or B are done. */
val NX_EDIT_HINTS: List<Hint> = listOf(Hint(NxButton.LEFT, "Change"), Hint(NxButton.B, "Done"))

val NxSettingRow.control: NxSettingControl get() = when {
    opensList -> NxSettingControl.PICKER
    swatches != null && choices.size >= 2 -> NxSettingControl.SWATCHES
    segmented && choices.size >= 2 -> NxSettingControl.SEGMENTED
    else -> nxSettingControl(choices)
}

/**
 * [this] row as a list [fitsLine] wide draws it: a row made segmented ([NxSettingRow.segmented]) whose choices don't fit
 * even on a line of their own falls back to its values' own control (a picker: "Value ›", a tap opens it).
 */
internal fun NxSettingRow.fittedTo(fitsLine: (List<String>) -> Boolean): NxSettingRow =
    if (segmented && choices.size >= 2 && !fitsLine(choices)) copy(segmented = false) else this

/**
 * The selected row's height for keep-in-view: as laid out now ([measured]), else as last laid out ([last], while it is
 * scrolled out of view), else the most it can take ([estimate]) before it has been laid out at all.
 */
internal fun nxKeepRowPx(measured: Int?, last: Int?, estimate: Int): Int = measured ?: last ?: estimate

/** The choice a switch row's flip sets: the other of its two values. */
val NxSettingRow.flipped: Int get() = 1 - index.coerceIn(0, 1)

/** A touch on a settings row's control or info icon. */
sealed interface NxSettingEvent {
    /** Set row [row]'s value to choice [index] (a segment, the switch). */
    data class Choose(val row: Int, val index: Int) : NxSettingEvent
    data class OpenPicker(val row: Int) : NxSettingEvent
    /** The row's info icon. */
    data class Info(val row: Int) : NxSettingEvent
}

/**
 * Something drawn under a list's last row, scrolling with the rows (a Layouts group's picture): its own width is the
 * list's plus [bleedStart] and [bleedEnd] (negative: inside the list's edges); [height] for that width, and its
 * [content] at it. With a pad it is kept in view while the last row is selected ([nxFooterKeep]).
 */
class NxListFooter(
    val bleedStart: Dp = 0.dp, val bleedEnd: Dp = 0.dp,
    val height: (Dp) -> Dp, val content: @Composable (Dp) -> Unit,
)

/** The footer item's key in a list ([NxListFooter]): not a row, so keep-in-view does not size rows by it. */
internal const val NX_LIST_FOOTER_KEY = "footer"

/** How keep-in-view treats a list's footer for the selected row ([nxFooterKeep]). */
internal enum class NxFooterKeep {
    /** The row alone, as any list. */
    ROW,
    /** The footer item: it fits under the row, so the whole picture comes into view. */
    FOOTER,
    /** The row at the top, its room above kept ([nxFooterKeep]'s above): the footer is too tall to show whole with it, so as much as fits under it. */
    ROW_AT_TOP,
}

/**
 * Keep-in-view for the selected row [selected] of [rows] with a footer [footerPx] tall ([footer] false: none): while
 * the last row that can be selected is selected, the footer item ([NxFooterKeep.FOOTER]) when it, the row
 * ([rowPx]), the room kept above the row ([above], [nxKeepRoom]) and the fade [edge] fit the [viewportPx]; else the row
 * at the top under that room ([NxFooterKeep.ROW_AT_TOP]), so the picture shows as far as fits and the selection never leaves the screen. Any other
 * row: [NxFooterKeep.ROW]. The selection stays on the row.
 */
internal fun nxFooterKeep(
    rows: List<NxSettingRow>, selected: Int, footer: Boolean, footerPx: Int, rowPx: Int, edge: Int, viewportPx: Int, above: Int = edge,
): NxFooterKeep {
    val last = rows.indexOfLast { !it.section && !it.spacer && !it.paragraph }
    if (!footer || selected < 0 || selected != last) return NxFooterKeep.ROW
    return if (footerPx + rowPx + above + edge <= viewportPx) NxFooterKeep.FOOTER else NxFooterKeep.ROW_AT_TOP
}

/** A description as a share of its name. */
internal const val SETTING_DESC_OF_LABEL = 0.9f   // one text-size step ([NxTextSizes.STEP]) over 0.72

/** A Settings row's description size ([SETTING_DESC_OF_LABEL] of its name's), for small text set beside a list's. */
@Composable
internal fun nxDescSize(): TextUnit = nxOptionsLabelSize(nxListLabel()) * SETTING_DESC_OF_LABEL

/** Row [r]'s segments go under its text: an enabled segmented row whose choices don't fit on its right. */
internal fun NxTouchRowSizes.segmentsBelow(r: NxSettingRow): Boolean =
    r.enabled && (r.control == NxSettingControl.SWATCHES || r.control == NxSettingControl.SEGMENTED && !segmentsRight(r.label, r.choices))

/**
 * Row [r]'s height: a spacer half a bare row, a group label half a row and [SECTION_GAP]. A touch row lays out as tall as its text
 * ([NxTouchRowSizes.height]); here, before it has, the most it can take (a description's two lines).
 */
internal fun NxTouchRowSizes.heightOf(r: NxSettingRow): Dp = when {
    r.spacer -> bare * NX_OPTIONS_GAP
    r.section -> row * SECTION_OF_ROW + SECTION_GAP
    else -> height(descLines = if (r.info.isBlank()) 0 else SETTING_DESC_LINES, segmentsBelow = segmentsBelow(r))
}

/** A group label's row as a share of a row, and the room between its label and the first row under it. */
private const val SECTION_OF_ROW = 0.5f
private val SECTION_GAP = 8.dp

/**
 * A titled settings page of touch rows: the [title], an optional [header] under it (a banner, a page's lines), the rows
 * from the top ([NxSettingsList]), the hint bar. [preview]: the two-pane Settings' unfocused page (taps only open it).
 * [footer]: in the Settings rows block only, under the rows, scrolling with them.
 */
@Composable
fun NxSettingsPage(
    title: String?, rows: List<NxSettingRow>, selectedIndex: Int, hints: List<Hint>,
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onEvent: (NxSettingEvent) -> Unit,
    modifier: Modifier = Modifier,
    onTruncated: (String, Boolean) -> Unit = { _, _ -> },
    onHint: ((NxButton) -> Unit)? = null,
    header: (@Composable () -> Unit)? = null,
    preview: Boolean = false,
    footer: NxListFooter? = null,
) {
    // The Settings rows block ([LocalSettingsBlock]): the title its first line, the rows from the top.
    LocalSettingsBlock.current?.let { block ->
        Column(modifier.fillMaxSize()) {
            SettingsRowsBlock(block, title, Modifier.weight(1f), header) {
                NxSettingsList(rows, selectedIndex, onSelect, onOpen, onEvent, Modifier, onTruncated, preview, footer)
            }
            NxHintBar(hints, onHint = onHint)
        }
        return
    }
    Column(modifier.fillMaxSize()) {
        NxTitledBody(title, Modifier.weight(1f).fillMaxWidth(), toFoot = true) {
            Column(Modifier.fillMaxSize()) {
                header?.invoke()
                // The list's end right on the hint bar's row, as the rows block's ([com.nxredux.mobile.ui.pageContentBottom]).
                NxSettingsList(rows, selectedIndex, onSelect, onOpen, onEvent, Modifier.weight(1f).padding(bottom = com.nxredux.mobile.ui.pageContentBottom()), onTruncated, preview)
            }
        }
        NxHintBar(hints, onHint = onHint)
    }
}

/**
 * Touch settings rows ([NxSettingTouchRow]) from the top, as tall as they need up to the room given; past it the list
 * scrolls smoothly under edge fades, the selection kept a row clear of them. One tap, never two ([nxSettingRowTap]): a
 * control (switch, segment, picker value, button) acts at once and focuses its row; a tap on a row's own area focuses a
 * row that has a control, and opens (A) any other (a `›` page, an action). A long press anywhere on a row shows its
 * description ([NxSettingEvent.Info]). Group labels, spacers and paragraphs take none. [rowHeight], [topPad] and
 * [rowTap] are for the in-game options, which fit a paused game's page: its own pitch, its own room above the rows,
 * and its own tap on a row's area (given the row and whether it is selected) in place of [nxSettingRowTap].
 */
@Composable
fun NxSettingsList(
    given: List<NxSettingRow>, selectedIndex: Int,
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onEvent: (NxSettingEvent) -> Unit,
    modifier: Modifier = Modifier,
    onTruncated: (String, Boolean) -> Unit = { _, _ -> },
    preview: Boolean = false,
    footer: NxListFooter? = null,
    listState: LazyListState = rememberLazyListState(),
    rowHeight: Dp = NxListPitch,
    topPad: Dp = 4.dp,
    rowTap: ((Int, Boolean) -> Unit)? = null,
) {
    BoxWithConstraints(modifier.fillMaxWidth().padding(horizontal = NxOptionsSidePad).padding(top = topPad), contentAlignment = Alignment.TopCenter) {
        val sizes = nxTouchRowSizes(rowHeight, maxWidth, SETTING_DESC_OF_LABEL)
        // A forced segmented row too wide for even its own line here: a picker instead.
        val rows = remember(given, sizes.segmentsFitLine) { given.map { it.fittedTo(sizes.segmentsFitLine) } }
        // Rows (a touch row's description one or two lines, a paragraph) are as tall as they lay out: the list is as tall
        // as they and the footer are, up to the room given, where it scrolls.
        val density = LocalDensity.current
        val listWidth = maxWidth
        // The footer's own width: the list's and its bleeds. A bleed past the list's edge widens the lazy list itself by
        // it (the rows padded back in), so the footer is laid out, faded and scrolled inside it rather than clipped.
        val outStart = maxOf(0.dp, footer?.bleedStart ?: 0.dp)
        val outEnd = maxOf(0.dp, footer?.bleedEnd ?: 0.dp)
        val footerWidth = listWidth + (footer?.bleedStart ?: 0.dp) + (footer?.bleedEnd ?: 0.dp)
        val footerHeight = footer?.height?.invoke(footerWidth) ?: 0.dp
        // Rows differ in height (a bare row, a group label, segments under the text): kept clear of the fade, a neighbour
        // whole, in px ([nxKeepRoom]).
        val edgePx = with(density) { NX_SCROLL_FADE.roundToPx() }
        // The selected row's and the list's laid-out heights (before the first layout, the most the row can take and the room).
        val footerPx = with(density) { footerHeight.roundToPx() }
        val estimatePx = with(density) { rows.getOrNull(selectedIndex)?.let { sizes.heightOf(it).roundToPx() } ?: 0 }
        val roomPx = with(density) { maxHeight.roundToPx() }
        val hasFooter = footer != null
        // The selected row's last laid-out height: kept while a touch scroll takes it out of view, so the decision
        // doesn't flip to the two-line estimate and pull the list back.
        val lastRowPx = remember(selectedIndex) { arrayOfNulls<Int>(1) }
        // The row before it, as last laid out (as [lastRowPx]), and the room kept above it ([nxKeepRoom]): the fade, or
        // that row whole where it is taller.
        val lastPrevPx = remember(selectedIndex) { arrayOfNulls<Int>(1) }
        val abovePx = remember(selectedIndex) { IntArray(1) }
        val keep by remember(rows, selectedIndex, hasFooter, footerPx, estimatePx, edgePx, roomPx) {
            derivedStateOf {
                val info = listState.layoutInfo
                val measured = info.visibleItemsInfo.firstOrNull { it.index == selectedIndex && it.key != NX_LIST_FOOTER_KEY }?.size
                if (measured != null) lastRowPx[0] = measured
                val rowPx = nxKeepRowPx(measured, lastRowPx[0], estimatePx)
                val viewport = info.viewportSize.height.takeIf { it > 0 } ?: roomPx
                val prevPx = info.visibleItemsInfo.firstOrNull { it.index == selectedIndex - 1 }?.size
                if (prevPx != null) lastPrevPx[0] = prevPx
                val prev = if (selectedIndex > 0) prevPx ?: lastPrevPx[0] ?: rowPx else null
                abovePx[0] = nxKeepRoom(rowPx, prev, null, edgePx, viewport).first
                nxFooterKeep(rows, selectedIndex, hasFooter, footerPx, rowPx, edgePx, viewport, above = abovePx[0])
            }
        }
        NxKeepSelectedInView(
            listState, nxKeepTarget(rows, selectedIndex, keep == NxFooterKeep.FOOTER), rows.size + (if (footer != null) 1 else 0),
            fade = edgePx,
        )
        // A footer too tall to show whole under the last row: that row at the top with the room above it, the picture
        // below it as far as fits.
        if (keep == NxFooterKeep.ROW_AT_TOP) LaunchedEffect(selectedIndex) {
            snapshotFlow { listState.layoutInfo }.first { it.totalItemsCount > selectedIndex && it.visibleItemsInfo.isNotEmpty() }
            listState.animateScrollToItem(selectedIndex)
            listState.animateScrollBy(-abovePx[0].toFloat())
        }
        val dimUnselected = selectedIndex >= 0 || (preview && nxPadRings())
        LazyColumn(
            // The edges fade by pixel, the next row peeking.
            Modifier.nxBleed(outStart, outEnd).heightIn(max = maxHeight).nxScrollFade(listState),
            state = listState, flingBehavior = rememberNxRowSnapFling(listState),
        ) {
            itemsIndexed(rows) { i, row ->
                val selected = i == selectedIndex
                // Padded back to the list's edges when the lazy list is widened for its footer.
                Box(Modifier.padding(start = outStart, end = outEnd)) {
                    NxSettingTouchRow(
                        row, selected, sizes, index = i,
                        onTap = { if (rowTap != null) rowTap(i, selected) else nxSettingRowTap(row, i, onSelect, onOpen) },
                        onEvent = if (preview) null else onEvent,
                        onButton = { nxTap(i, selected = false, opens = true, onSelect, onOpen) },
                        onTruncated = { info, t -> if (selected) onTruncated(info, t) },
                        dimmed = dimUnselected && !selected,
                        precededByGap = i > 0 && rows[i - 1].spacer,
                    )
                }
            }
            // Under the last row, scrolling with them (a Layouts group's picture); never selected, never row-faded:
            // only the edge mask softens it where an edge cuts it.
            if (footer != null) item(key = NX_LIST_FOOTER_KEY) {
                // From the lazy list's left: the list's own left ([outStart]) less the footer's start bleed.
                Box(Modifier.fillMaxWidth().height(footerHeight).padding(start = outStart - footer.bleedStart)) {
                    footer.content(footerWidth)
                }
            }
        }
    }
}

/**
 * One settings row ([row]) drawn as an [NxSettingsList] row, with no lazy list under it: safe inside a vertically
 * scrolling parent, which measures its children with unbounded height (a lazy list there throws). Taps, events and the
 * fitted segments are the list's.
 */
@Composable
fun NxSettingsSingleRow(
    row: NxSettingRow, selected: Boolean,
    onSelect: () -> Unit, onOpen: () -> Unit, onEvent: (NxSettingEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val itemHeight = NxListPitch
    BoxWithConstraints(modifier.fillMaxWidth().padding(horizontal = NxOptionsSidePad).padding(top = 4.dp), contentAlignment = Alignment.TopCenter) {
        val sizes = nxTouchRowSizes(itemHeight, maxWidth, SETTING_DESC_OF_LABEL)
        val fitted = remember(row, sizes.segmentsFitLine) { row.fittedTo(sizes.segmentsFitLine) }
        NxSettingTouchRow(
            fitted, selected, sizes, index = 0,
            onTap = { nxSettingRowTap(fitted, 0, { onSelect() }, { onOpen() }) },
            onEvent = onEvent, onTruncated = { _, _ -> },
            onButton = { nxTap(0, selected = false, opens = true, { onSelect() }, { onOpen() }) },
        )
    }
}

/**
 * This element [start] wider on its left and [end] on its right than it is given, drawn that far past its slot's edges
 * (a list whose footer runs past the rows). Nothing when both are zero.
 */
private fun Modifier.nxBleed(start: Dp, end: Dp): Modifier =
    if (start <= 0.dp && end <= 0.dp) fillMaxWidth()
    else layout { measurable, constraints ->
        val s = start.roundToPx()
        val w = constraints.maxWidth + s + end.roundToPx()
        val placeable = measurable.measure(constraints.copy(minWidth = w, maxWidth = w))
        layout(constraints.maxWidth, placeable.height) { placeable.place(-s, 0) }
    }

/** What a tap on a settings row's own area (its name and description, not its control) does ([nxSettingRowTap]). */
internal enum class NxSettingRowTap {
    /** The row is selected (its plate, its info icon), nothing changes: its control takes the act. */
    FOCUS,
    /** The row is selected and opened, as A: a `›` page, an action, a row with nothing else to tap. */
    OPEN,
}

/**
 * A tap on [this] row's own area: [NxSettingRowTap.FOCUS] for a row with a control that acts (a switch, segments, a
 * picker value, a button) or a dimmed one; [NxSettingRowTap.OPEN] for every other row, whose whole area is its button.
 */
internal val NxSettingRow.rowTap: NxSettingRowTap get() = when {
    enabled && tapActs -> NxSettingRowTap.OPEN
    !enabled || choices.size >= 2 || button != null -> NxSettingRowTap.FOCUS
    else -> NxSettingRowTap.OPEN
}

/**
 * One tap on row [index]'s own area ([rowTap]): focus selects it ([onSelect]) and nothing more, however often it is
 * tapped; open selects it and opens it ([onOpen]) at once. Never a tap on the selected row to act (no double tap).
 */
internal fun nxSettingRowTap(row: NxSettingRow, index: Int, onSelect: (Int) -> Unit, onOpen: (Int) -> Unit) {
    when (row.rowTap) {
        NxSettingRowTap.FOCUS -> onSelect(index)
        NxSettingRowTap.OPEN -> nxTap(index, selected = false, opens = true, onSelect, onOpen)
    }
}

/**
 * One touch settings row ([NxTouchRow]): the name with the info icon when the description is cut off or has a fuller
 * detail ([hasMoreInfo]), the description under it, and on the right the control ([NxSettingControl]), a value, a button
 * or a page's `›`; a segmented row's segments that don't fit there sit under the text (right-aligned in the Settings rows block). A group label is a
 * grey line, a spacer empty, a paragraph wrapping grey text (MiSans Regular, [LocalNxFontWeights]). [onEvent] null: the
 * controls take no taps and a long press nothing (a preview). [onButton]: a tap on the row's button (selects and
 * presses it). A long press on the row or its control asks for its description ([NxSettingEvent.Info]) when the help
 * circle would show; otherwise it only focuses the row. [onTruncated] hears whether the description fits.
 */
@Composable
private fun NxSettingTouchRow(
    row: NxSettingRow, selected: Boolean, sizes: NxTouchRowSizes, index: Int,
    onTap: () -> Unit, onEvent: ((NxSettingEvent) -> Unit)?, onTruncated: (String, Boolean) -> Unit,
    onButton: () -> Unit,
    dimmed: Boolean = false,
    precededByGap: Boolean = false,
) {
    val colors = LocalNxColors.current
    if (row.spacer) { Spacer(Modifier.fillMaxWidth().height(sizes.heightOf(row))); return }
    if (row.section) {
        val sectionSize = 11.sp.pinned()
        val sectionColor = if (LocalOnPanel.current) colors.sectionHeaderOnPanel else colors.sectionHeader
        Box(Modifier.fillMaxWidth().height(sizes.heightOf(row)).padding(start = NxOptionsInnerPad, end = NxOptionsInnerPad, bottom = SECTION_GAP), contentAlignment = Alignment.BottomStart) {
            Text(
                row.label.uppercase(), color = sectionColor, fontFamily = LocalNxFont.current, fontWeight = FontWeight.SemiBold,
                fontSize = sectionSize, lineHeight = sectionSize, letterSpacing = 1.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        return
    }
    if (row.paragraph) return NxSettingParagraph(row.label, sizes.desc)
    if (row.word) return ActionWordRow(row.label, selected, onTap)
    val choose: ((Int) -> Unit)? = if (row.enabled) onEvent?.let { e -> { k: Int -> e(NxSettingEvent.Choose(index, k)) } } else null
    val info = onEvent?.let { e -> { e(NxSettingEvent.Info(index)) } }
    // A long press opens the help only where the help circle would show (the line cut off, or a fuller text behind
    // it); elsewhere it only focuses the row, so a control never acts on it either.
    var cut by remember(row.info) { mutableStateOf(false) }
    val hold = info?.let { if (row.hasMoreInfo || cut) it else onTap }
    if (row.pillButton) {
        val rowAlpha = when {
            !row.enabled -> NX_DISABLED_ALPHA
            dimmed -> NX_RICH_DIM_ALPHA
            else -> 1f
        }
        Row(
            Modifier.fillMaxWidth()
                .padding(top = if (precededByGap) 4.dp else 20.dp, bottom = TOUCH_ROW_AIR)
                .alpha(rowAlpha),   // role: a disabled or unselected button row
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NxPillButton(
                row.label, NxPillWeight.SECOND, lit = selected, padding = PillRowButtonPad, textSize = sizes.label,
                onLongPress = hold, onClick = onButton.takeIf { onEvent != null && row.enabled } ?: onTap,
            )
        }
        return
    }
    val editing = selected && row.editing
    NxTouchRow(
        row.label, row.info, row.hasMoreInfo, selected, sizes,
        onTap = onTap, onInfo = info, onTruncated = onTruncated,
        enabled = row.enabled, warning = row.warning, onLongPress = hold, onFits = { cut = !it },
        action = row.action.takeIf { row.button == null },
        leading = if (row.adds) { { NxAddGlyph(sizes.label) } } else null,
        editing = editing,
        dimmed = dimmed,
        below = when {
            !sizes.segmentsBelow(row) -> null
            row.control == NxSettingControl.SWATCHES -> { { NxEditArrows(editing, sizes.value) { NxSwatches(row.swatches.orEmpty(), row.index, nxAutoSecondary(), hold, id = row.label, onPick = choose) } } }
            else -> { { NxEditArrows(editing, sizes.value) { NxSegments(row.choices, row.index, sizes.value, hold, id = row.label, onPick = choose) } } }
        },
    ) {
        NxEditArrows(editing, sizes.value) {
            SettingControlView(
                row, selected, sizes, choose, onEvent?.let { e -> { e(NxSettingEvent.OpenPicker(index)) } },
                onButton.takeIf { onEvent != null && row.enabled }, hold,
            )
        }
    }
}

/**
 * Plain text across a list's width (a paragraph row, a page's intro above its rows): the hint colour in MiSans Regular
 * ([LocalNxFontWeights]) at a description's [size], wrapping, on the rows' text edge.
 */
@Composable
internal fun NxSettingParagraph(text: String, size: TextUnit) {
    Text(
        text, color = LocalNxColors.current.hint, fontFamily = LocalNxFontWeights.current, fontWeight = FontWeight.Normal, fontSize = size, lineHeight = size * 1.25f,
        modifier = Modifier.fillMaxWidth().padding(horizontal = NxOptionsInnerPad, vertical = 6.dp),
    )
}

/** Interactive option control (switch, segments, picker, or plain value) shared by Settings and in-game Options rows. */
@Composable
internal fun NxOptionControl(
    control: NxSettingControl,
    label: String,
    choices: List<String>,
    index: Int,
    valueLabel: String,
    valueSize: TextUnit,
    enabled: Boolean,
    onChoose: ((Int) -> Unit)?,
    onOpenPicker: (() -> Unit)?,
    onLongPress: (() -> Unit)? = null,
) {
    when {
        enabled && control == NxSettingControl.SWITCH ->
            NxSwitch(on = index == nxSwitchOnIndex(choices), onClick = onChoose?.let { c -> { c(1 - index.coerceIn(0, 1)) } }, onLongPress = onLongPress, id = label)
        enabled && control == NxSettingControl.SEGMENTED -> NxSegments(choices, index, valueSize, onLongPress, id = label, onPick = onChoose)
        enabled && control == NxSettingControl.PICKER -> NxPickerValue(valueLabel, valueSize, onLongPress, onOpenPicker)
        else -> NxValueText(valueLabel, valueSize, LocalNxColors.current.listText, Modifier.widthIn(max = 180.dp))
    }
}

/** The right side of a row: its control by [NxSettingControl], else its button, or its value and a page's `›`. */
@Composable
private fun SettingControlView(
    row: NxSettingRow, selected: Boolean, sizes: NxTouchRowSizes, choose: ((Int) -> Unit)?, openPicker: (() -> Unit)?,
    onButton: (() -> Unit)?, onLongPress: (() -> Unit)?,
) {
    val colors = LocalNxColors.current
    val current = row.shown ?: row.choices.getOrNull(row.index) ?: row.value
    when {
        row.enabled && (row.control == NxSettingControl.SWITCH || row.control == NxSettingControl.SEGMENTED || row.control == NxSettingControl.PICKER) ->
            NxOptionControl(row.control, row.label, row.choices, row.index, current.orEmpty(), sizes.value, enabled = true, choose, openPicker, onLongPress)
        row.button != null -> NxPillButton(
            row.button, NxPillWeight.SECOND, lit = selected, minHeight = RowButtonHeight, padding = RowButtonPad, textSize = sizes.value,
            onLongPress = onLongPress, onClick = onButton,
        )
        else -> Row(verticalAlignment = Alignment.CenterVertically) {
            if (current != null) NxValueText(current, sizes.value, colors.listText, Modifier.widthIn(max = 180.dp))
            if (row.opens) {
                if (current != null) Spacer(Modifier.width(6.dp))
                NxValueText("›", if (current != null) sizes.value * 1.2f else sizes.label, if (current != null) colors.hint else colors.listText)
            }
        }
    }
}

/** A button row's button ([NxSettingRow.pillButton]): the room round its word. */
private val PillRowButtonPad = PaddingValues(horizontal = 18.dp, vertical = 10.dp)

/** A row's own button ([NxSettingRow.button]): lower than a button that stands alone, so its row grows no taller for it. */
private val RowButtonHeight = 38.dp
private val RowButtonPad = PaddingValues(horizontal = 18.dp, vertical = 8.dp)
