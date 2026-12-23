package com.nxredux.mobile.ui.components

import com.nxredux.mobile.ui.LocalSettingsBlock
import com.nxredux.mobile.ui.SetupBottomRow
import com.nxredux.mobile.ui.pad.NxButton
import com.nxredux.mobile.ui.pageContentBottom
import com.nxredux.mobile.ui.theme.LocalNxColors
import com.nxredux.mobile.ui.theme.LocalNxFont
import com.nxredux.mobile.ui.theme.LocalNxFontWeights
import com.nxredux.mobile.ui.theme.NxTextSizes
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.layout.SubcomposeLayout

/**
 * A tool page in the nx-redux shape: grey title, a details block (headline + dim lines), the rows, the hint bar.
 * [headline] false draws every detail line as a caption (dim, one step below the dim lines): a short explanation, not a
 * status.
 */
@Composable
fun NxDetailListBody(
    title: String, details: List<String>, rows: List<NxRow>, selectedIndex: Int, hints: List<Hint>,
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, modifier: Modifier = Modifier, onHint: ((NxButton) -> Unit)? = null,
    headline: Boolean = true,
    rowKind: NxRowKind = NxRowKind.PILL,   // OPTIONS: options rows (label and value) at the list pitch
    rowText: ((TextUnit) -> TextUnit)? = null,   // pill rows: the row label's size from the list label (a row's secondary follows one step below); same pitch
    rowsAtTop: Boolean = false,   // a page without details: rows directly under the title instead of centred in the space
    pinnedBottom: Int = 0,   // pill rows: the last this many are actions in the bottom row with the hints, as setup's buttons ([SetupBottomRow]) (the folder picker)
    quietRows: Boolean = false,   // pill rows: the unlit rows in inkName, the selected row on a grey pill (the accent the actions' alone): the folder picker
    fromLine: Float? = null,   // the title starts this share of the body down and the rows grow under it; a longer page moves up (the folder picker)
    toRow: Boolean = false,   // a Tools page: rows that scroll run down to the hint bar's row ([pageContentBottom]) rather than rest on whole rows
) {
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    val listState = rememberLazyListState()
    // The Settings rows block ([LocalSettingsBlock]): the title its first line, the details under it in the hint grey,
    // the rows from the bottom (the bottom-pinned actions are a whole page's).
    LocalSettingsBlock.current?.let { block ->
        val header: (@Composable () -> Unit)? = if (details.isEmpty()) null else ({
            val size = NxTextSizes.secondary(NxTextSizes.listLabel(NxListPitch))
            Text(
                details.joinToString("\n"), color = colors.hint, fontFamily = font, fontSize = size, lineHeight = size * 1.35f,
                modifier = Modifier.fillMaxWidth().padding(horizontal = nxListInset()).padding(bottom = 6.dp),
            )
        })
        NxRowsBlockPage(block, title, rows, { selectedIndex }, hints, onSelect, onOpen, modifier, onHint, rowKind = rowKind, header = header, listState = listState)
        return
    }
    // Touch only: the hints' icon stand-ins ([HintTouch.Icon]) sit at the title's right.
    val touch = touchOnly()
    val icons: (@Composable () -> Unit)? = if (touch && onHint != null) ({ NxTopIcons(hints.touchIcons(onHint)) }) else null
    BoxWithConstraints(modifier.fillMaxSize()) {
        val bodyHeight = maxHeight
        val inset = nxListInset()   // the list's row-label inset, so title and details line up with the labels
        // Sized from the row labels, not the screen height, so a tall display does not blow the details up.
        val pitch = NxListPitch
        val label = nxListLabelSize(pitch)
        // The headline and lines from the fixed pitch, not this body's: a page under the on-screen pad (a shorter body,
        // fewer and taller rows) words them at the same size as one without it.
        val detailLabel = NxTextSizes.listLabel(NxListPitch)
        val headlineSize = NxTextSizes.headline(detailLabel)
        val dimSize = NxTextSizes.secondary(detailLabel)
        // Rows at the body's pitch, not one fitted to what the details leave, so one detail line more or less never
        // changes the pitch or text size. Rows that fit show whole; more scroll, fading at the edge more is that way
        // ([nxScrollFade]). With details the list starts a fixed gap under them; without, it is centred in the space. An
        // options list that fits is only as tall as its rows.
        val listPitch = bodyHeight / nxRowCountFor(bodyHeight, pitch)   // options rows are list rows
        // An options page with no details lays out its title as the titled lists do ([NxTitledBody]), its rows at the top under it.
        val balanced = rowKind == NxRowKind.OPTIONS && details.isEmpty()
        // Options rows, and any page's rows under details, sit at the top of the list area.
        val underDetails = details.isNotEmpty()
        val listAlign = if (underDetails || rowsAtTop || rowKind == NxRowKind.OPTIONS) Alignment.TopCenter else Alignment.Center
        // A pill list's bottom-pinned actions sit in the bottom row with the hints ([SetupBottomRow]), out of the list
        // area; the list shows the rest.
        val actions = if (rowKind == NxRowKind.PILL) pinnedBottom.coerceIn(0, rows.size) else 0
        val rest = rows.dropLast(actions)
        val barTail = rows.takeLast(actions)
        val listSelected = selectedIndex.takeIf { it < rows.size } ?: -1
        val foot = if (toRow) pageContentBottom() else 0.dp
        // Under details the list keeps a fixed gap from the last detail line.
        val gap = if (underDetails) NxDetailListGap else 0.dp
        val listArea: @Composable (Modifier) -> Unit = { area -> BoxWithConstraints(area, contentAlignment = listAlign) {
            val slack = 2f / LocalDensity.current.density
            val room = maxHeight - gap - foot
            val scrolls = if (rowKind == NxRowKind.OPTIONS) nxOptionsListHeight(rows, listPitch).value > room.value + slack   // its gaps are half rows
                else rest.size > nxWholeRows(room, listPitch, pxSlack = slack)
            val whole = nxWholeRows(room, listPitch, pxSlack = slack)
            // The rows' slot in whole px, the rows' own rounded px, so it rests on whole rows ([nxRowsSlotPx]); an
            // options list that fits takes only its own height.
            val rowsSlot = with(LocalDensity.current) { nxRowsSlotPx(listPitch.roundToPx(), whole).toDp() }
            val optionsHeight = if (rowKind == NxRowKind.OPTIONS && !scrolls) nxOptionsFitHeight(rows, listPitch) else rowsSlot
            // [toRow]: scrolling pill rows take the room down to the hint bar's row, a part row under the fade, so
            // scrolled to its end the last row ends right on it instead of a part row's band above it; from the top, so
            // a centred list does not stop half the bottom inset short.
            val fills = toRow && scrolls && rowKind == NxRowKind.PILL
            val scrollHeight = room.coerceAtLeast(0.dp)
            Column(Modifier.fillMaxWidth().then(if (fills) Modifier.align(Alignment.TopCenter) else Modifier)) {
                if (gap > 0.dp) Spacer(Modifier.height(gap))
                if (rowKind == NxRowKind.OPTIONS) {
                    NxOptionsList(
                        rows, listSelected, onSelect, onOpen, rowHeight = listPitch,
                        modifier = Modifier.fillMaxWidth().height(optionsHeight), listState = listState,
                    )
                } else {
                    NxList(
                        rest, nxScrollingRowsSelection(listSelected, pinned = 0, rest.size), onSelect, onOpen,
                        Modifier.fillMaxWidth().height(if (fills) scrollHeight else rowsSlot).nxScrollFade(listState),
                        listState = listState, rowHeightOverride = listPitch, textSizeOverride = rowText?.invoke(label) ?: label, edgeMargin = 1,
                        restInk = if (quietRows) colors.inkName else null, greyPill = quietRows,
                    )
                }
            }
        } }
        Column(Modifier.fillMaxSize()) {
            if (balanced) NxTitledBody(title, Modifier.weight(1f).fillMaxWidth(), trailing = icons) { listArea(Modifier.fillMaxSize()) }
            else {
                val titleView: @Composable () -> Unit = { NxPageTitle(title, bottom = if (headline) 8.dp else 0.dp, trailing = icons) }   // a caption sits right under the title
                if (fromLine == null) titleView()
                val left: @Composable () -> Unit = {
                    Column(Modifier.padding(horizontal = inset)) {
                        details.forEachIndexed { i, line ->
                            if (i == 0 && headline) {
                                Text(line, color = colors.listText, fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = headlineSize)
                            } else {
                                if (i > 0) Spacer(Modifier.height(2.dp))
                                Text(line, color = colors.hint, fontFamily = LocalNxFontWeights.current, fontWeight = FontWeight.Normal, fontSize = if (headline) dimSize else NxTextSizes.caption(detailLabel))
                            }
                        }
                    }
                    // Touch only: the hints' page buttons ([HintTouch.Button]) sit under the details, left on the text, with
                    // room under them before the list (Artwork's fetch, the achievement download: Pause and Cancel, or Done).
                    val buttons = hints.touchButtons()
                    if (touch && onHint != null && buttons.isNotEmpty()) NxTouchButtons(buttons, onHint, Modifier.padding(start = inset, top = 12.dp, bottom = NxTouchButtonsGap), Alignment.Start)
                }
                if (fromLine != null) {
                    // The title and details from the line, the rows under them; as high as the rows need when they
                    // would not fit below it, at the top at most.
                    val density = LocalDensity.current
                    val listNeed = with(density) { (gap + listPitch * rest.size).roundToPx() }
                    SubcomposeLayout(Modifier.weight(1f).fillMaxWidth()) { c ->
                        val head = subcompose("head") { Column { titleView(); left() } }.map { it.measure(c.copy(minHeight = 0)) }
                        val headH = head.sumOf { it.height }
                        val y = minOf((c.maxHeight * fromLine).toInt(), c.maxHeight - headH - listNeed).coerceAtLeast(0)
                        val listH = (c.maxHeight - y - headH).coerceAtLeast(0)
                        val list = subcompose("list") { listArea(Modifier.fillMaxWidth().height(with(density) { listH.toDp() })) }
                            .map { it.measure(c.copy(minHeight = 0, maxHeight = listH)) }
                        layout(c.maxWidth, c.maxHeight) {
                            head.forEach { it.place(0, y) }
                            list.forEach { it.place(0, y + headH) }
                        }
                    }
                } else {
                    left()
                    listArea(Modifier.weight(1f).fillMaxWidth())
                }
            }
            // The body starts on the page's pill edge: on a framed screen the pad ring would reach under the frame, so
            // the words step in by what is missing (as setup's buttons).
            if (barTail.isNotEmpty()) SetupBottomRow(
                barTail.map { it.label }, rows.size - barTail.size, listSelected, onSelect, onOpen, hints, onHint ?: {},
                start = (NxPadRingRoom * 2 - nxPageInset().pillStart).coerceAtLeast(0.dp),
            ) else NxHintBar(hints, onHint = onHint)
        }
    }
}

/** A detail page's gap between its last detail line and its list. */
private val NxDetailListGap = 8.dp

/** The room under a page's touch buttons, before its list. */
private val NxTouchButtonsGap = 16.dp

/**
 * The scrolling rows' own selection for the body's [listSelected] (-1: none of its rows): -1 while it is above them,
 * [count] while it is below (the actions under them), so the pill leaves and comes back on the side the selection went to.
 */
internal fun nxScrollingRowsSelection(listSelected: Int, pinned: Int, count: Int): Int = when {
    listSelected < pinned -> -1
    listSelected >= pinned + count -> count
    else -> listSelected - pinned
}
