package com.nxredux.mobile.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.nxredux.mobile.ui.components.Hint
import com.nxredux.mobile.ui.components.LocalNxTapOpens
import com.nxredux.mobile.ui.components.NX_PILL_PAD
import com.nxredux.mobile.ui.components.NX_SCROLL_FADE
import com.nxredux.mobile.ui.components.NxEmptyState
import com.nxredux.mobile.ui.components.NxKeepSelectedInView
import com.nxredux.mobile.ui.components.NxPageTitle
import com.nxredux.mobile.ui.components.NxScreenScaffold
import com.nxredux.mobile.ui.components.ToolIconOriginal
import com.nxredux.mobile.ui.components.nxListInset
import com.nxredux.mobile.ui.components.nxListLabel
import com.nxredux.mobile.ui.components.nxPageInset
import com.nxredux.mobile.ui.components.nxPillGlide
import com.nxredux.mobile.ui.components.nxPillSize
import com.nxredux.mobile.ui.components.nxPillTopAmong
import com.nxredux.mobile.ui.components.nxPlainTap
import com.nxredux.mobile.ui.components.nxRowCountFor
import com.nxredux.mobile.ui.components.nxScrollFade
import com.nxredux.mobile.ui.components.nxTap
import com.nxredux.mobile.ui.components.nxTileFrame
import com.nxredux.mobile.ui.components.nxTileGround
import com.nxredux.mobile.ui.components.rememberNxPillGlide
import com.nxredux.mobile.ui.games.NX_CARD_CORNER
import com.nxredux.mobile.ui.games.tilePlate
import com.nxredux.mobile.ui.games.toolIcon
import com.nxredux.mobile.ui.layouts.TOOL_TILE_LINE
import com.nxredux.mobile.ui.pad.NxButton
import com.nxredux.mobile.ui.theme.LocalNxColors
import com.nxredux.mobile.ui.theme.LocalNxFont
import com.nxredux.mobile.ui.theme.NxTextSizes
import com.nxredux.mobile.ui.theme.nxHighlight
import com.nxredux.mobile.widgets.WIDGET_GAP
import com.nxredux.mobile.widgets.WidgetCell
import com.nxredux.mobile.widgets.WidgetHost
import com.nxredux.mobile.widgets.WidgetProvider
import com.nxredux.mobile.widgets.widgetColumns
import com.nxredux.mobile.widgets.widgetGridLeft
import com.nxredux.mobile.widgets.widgetOffsetDp
import com.nxredux.mobile.widgets.widgetSpanDp

internal const val WIDGET_PICKER_TITLE = "Add widget"

/** No installed app offers a widget: Add widget's note in place of the list. */
internal val WIDGET_PICKER_EMPTY = ToolAppsEmpty("No widgets", "No installed app offers widgets.", listOf(Hint(NxButton.B, "Back")))

private val PICKER_PANEL_PAD = 8.dp
private const val PICKER_ICON_OF_ROW = 0.6f   // an app row's icon, of the row's height

/** The hints on [item]: an app's row opens it, or closes it when it is the [open] one; a widget is picked. */
internal fun widgetPickerHints(item: PickerItem?, open: Int?): List<Hint> = listOf(
    Hint(NxButton.B, "Back"),
    if (item is PickerItem.App) Hint(NxButton.A, if (item.app == open) "Close" else "Open") else Hint(NxButton.A, "Select"),
)

/**
 * Add widget ([Screen.WidgetPicker]): a row per app that offers widgets, its icon, name and how many it offers; the
 * open app's widgets in a card under its row, on the Widgets page's fixed cells, as many columns as the card holds
 * ([pickerCells], [sizeOf] each one's first size, the columns told through [onColumns]), each its [host]'s preview (the
 * app's icon until it loads, or with none) over its name and size. A tap acts as A on the item ([nxTap]); the d-pad's
 * moves are the controller's.
 */
@Composable
internal fun WidgetPickerScreen(
    s: Screen.WidgetPicker, selectedIndex: Int, host: WidgetHost?, sizeOf: (WidgetProvider) -> Pair<Int, Int>,
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onColumns: (Int) -> Unit, onHint: (NxButton) -> Unit,
) {
    if (s.apps.isEmpty()) {
        NxEmptyState(WIDGET_PICKER_EMPTY.title, WIDGET_PICKER_EMPTY.text, WIDGET_PICKER_EMPTY.hints, onHint)
        return
    }
    val items = remember(s.apps, s.open) { pickerItems(s.apps, s.open) }
    NxScreenScaffold(
        rows = emptyList(), selectedIndex = selectedIndex, showArt = false,
        hints = widgetPickerHints(items.getOrNull(selectedIndex), s.open),
        onSelect = onSelect, onOpen = onOpen, onHint = onHint,
        grid = { m -> PickerBody(s, items, selectedIndex, host, sizeOf, onSelect, onOpen, onColumns, m) },
    )
}

/** The lazy item of app row [row] in the picker's list: the [open] app's card is the item after its row. */
internal fun pickerRowItem(row: Int, open: Int?): Int = row + if (open != null && row > open) 1 else 0

/**
 * The title in the band a titled list page has, then the rows and the open app's card under the standard scroll fade.
 * An app's row is kept in view with what follows it (the open card's top, where it fits); a widget by itself.
 */
@Composable
private fun PickerBody(
    s: Screen.WidgetPicker, items: List<PickerItem>, selectedIndex: Int, host: WidgetHost?, sizeOf: (WidgetProvider) -> Pair<Int, Int>,
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onColumns: (Int) -> Unit, modifier: Modifier,
) {
    val inset = nxPageInset()
    val tapOpens = LocalNxTapOpens.current
    BoxWithConstraints(modifier) {
        val rowHeight = maxHeight / maxOf(2, nxRowCountFor(maxHeight))
        val columns = widgetColumns((maxWidth - inset.start - inset.end - PICKER_PANEL_PAD * 2).value)
        LaunchedEffect(columns) { onColumns(columns) }
        val open = s.open
        val cells = remember(s.apps, open, columns) { open?.let { pickerCells(s.apps[it].widgets, columns, sizeOf) }.orEmpty() }
        val selected = items.getOrNull(selectedIndex)
        // The lazy list holds the rows and, after the open app's, its card.
        val selectedRow = (selected as? PickerItem.App)?.app?.let { pickerRowItem(it, open) } ?: -1
        val state = rememberLazyListState()
        NxKeepSelectedInView(state, selectedRow, s.apps.size + if (open != null) 1 else 0, fade = with(LocalDensity.current) { NX_SCROLL_FADE.roundToPx() })
        // The pill glides between the app rows, as a list's does; a widget is marked by its ring, so the pill is gone
        // while one is selected and back at rest on the row the selection returns to.
        val density = LocalDensity.current
        val onRow = selected is PickerItem.App
        val identity = remember(s.apps, onRow) { s.apps.map { it.id } to onRow }
        val pitch = with(density) { rowHeight.roundToPx() }
        val glide = rememberNxPillGlide(identity, { (selected as? PickerItem.App)?.app ?: 0 }, s.apps.size, maxOf(1, maxOf(2, nxRowCountFor(maxHeight)) - 1))
        val pillStart = with(density) { (inset.start - nxListInset()).coerceAtLeast(0.dp).roundToPx().toFloat() }
        val highlight = nxHighlight()
        // The open app's card is a lazy item between two rows: the rows after it sit one item further on.
        val pill = remember(glide, state, open, pitch, pillStart, highlight) {
            fun item(index: Int) = state.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
            Modifier.nxPillGlide(
                glide, pitch, highlight, pillStart,
                cut = { open?.let { item(it + 1) }?.let { it.offset.toFloat()..(it.offset + it.size).toFloat() } },
            ) { position -> nxPillTopAmong(position, pitch) { row -> item(pickerRowItem(row, open))?.offset?.toFloat() } }
        }
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxWidth().heightIn(min = rowHeight / 2), contentAlignment = Alignment.CenterStart) {
                NxPageTitle(WIDGET_PICKER_TITLE, textStart = inset.start)
            }
            LazyColumn(Modifier.weight(1f).fillMaxWidth().nxScrollFade(state).then(if (onRow) pill else Modifier), state = state) {
                s.apps.forEachIndexed { a, app ->
                    val index = items.indexOf(PickerItem.App(a))
                    item(key = app.id) {
                        // On-pill colours follow the gliding pill.
                        val lit by remember(glide, a, onRow) { derivedStateOf { onRow && a == glide.litIndex } }
                        AppRow(app, lit, rowHeight, inset.start, inset.end, Modifier.nxPillSize(glide, a)) { nxTap(index, index == selectedIndex, tapOpens(index), onSelect, onOpen) }
                    }
                    if (a == open) item(key = "${app.id}/widgets") {
                        val lit = (selected as? PickerItem.Widget)?.widget
                        WidgetCard(app, cells, columns, lit, host, sizeOf, Modifier.padding(start = inset.start, end = inset.end, bottom = WIDGET_GAP.dp)) { w ->
                            val i = index + 1 + w
                            nxTap(i, i == selectedIndex, tapOpens(i), onSelect, onOpen)
                        }
                    }
                }
            }
        }
    }
}

/**
 * An app's row as a list row: its icon and name on the pill while [lit] (the pill itself glides behind the rows;
 * [pillSize] reports its place), how many widgets it offers at the row's end in the hint grey. The name starts on the
 * page inset ([start]), as the title and the card do.
 */
@Composable
private fun AppRow(app: WidgetApp, lit: Boolean, rowHeight: Dp, start: Dp, end: Dp, pillSize: Modifier, onTap: () -> Unit) {
    val colors = LocalNxColors.current
    val listFont = nxListLabel()
    val pill = nxListInset()
    val ink = if (lit) colors.onAccent else colors.listText
    Row(
        Modifier.fillMaxWidth().height(rowHeight).nxPlainTap(onTap = onTap)
            .padding(start = (start - pill).coerceAtLeast(0.dp), end = end),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The slot takes all the room left of the count; the pill inside only wraps its content.
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            Row(
                pillSize.padding(horizontal = pill, vertical = rowHeight * NX_PILL_PAD),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ToolIconOriginal(toolIcon(ToolKind.APP), app.icon, ink, Modifier.size(rowHeight * PICKER_ICON_OF_ROW))
                Spacer(Modifier.width(10.dp))
                Text(app.label, color = ink, fontFamily = LocalNxFont.current, fontWeight = FontWeight.SemiBold, fontSize = listFont, lineHeight = listFont, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        val count = NxTextSizes.secondary(listFont)
        Text("${app.widgets.size}", color = colors.hint, fontFamily = LocalNxFont.current, fontSize = count, lineHeight = count, maxLines = 1, modifier = Modifier.padding(start = 12.dp))
    }
}

/**
 * The open [app]'s widgets in one card under its row, at the columns [cells] give them on a grid of [columns] centred
 * in the card; [lit] ringed. Each stacks under the tile drawn lowest in its columns: a tile's name makes it taller than
 * its rows.
 */
@Composable
private fun WidgetCard(
    app: WidgetApp, cells: List<WidgetCell>, columns: Int, lit: Int?, host: WidgetHost?, sizeOf: (WidgetProvider) -> Pair<Int, Int>,
    modifier: Modifier, onTap: (Int) -> Unit,
) {
    val colors = LocalNxColors.current
    BoxWithConstraints(modifier.fillMaxWidth().clip(RoundedCornerShape(NX_CARD_CORNER.dp)).tilePlate(colors.background, colors.inkEdge).padding(PICKER_PANEL_PAD)) {
        val gridLeft = widgetGridLeft(maxWidth.value, columns)
        Layout(content = { cells.forEach { c -> WidgetTile(app.widgets[c.index], app.icon, c, c.index == lit, host, sizeOf) { onTap(c.index) } } }) { measurables, constraints ->
            val tiles = measurables.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
            val gap = WIDGET_GAP.dp.roundToPx()
            val bottoms = IntArray(columns)
            val tops = cells.mapIndexed { i, c ->
                val top = (c.column until c.column + c.span).maxOf { bottoms[it] }
                for (k in c.column until c.column + c.span) bottoms[k] = top + tiles[i].height + gap
                top
            }
            layout(constraints.maxWidth, ((bottoms.maxOrNull() ?: 0) - gap).coerceAtLeast(0)) {
                cells.forEachIndexed { i, c -> tiles[i].place((gridLeft + widgetOffsetDp(c.column)).dp.roundToPx(), tops[i]) }
            }
        }
    }
}

/**
 * One widget at [cell]: its preview at its own proportions, centred in the cell's rows, over its name and first size.
 * Lit, it is ringed and scrolled clear of the fades.
 */
@Composable
private fun WidgetTile(
    w: WidgetProvider, appIcon: String?, cell: WidgetCell, lit: Boolean, host: WidgetHost?,
    sizeOf: (WidgetProvider) -> Pair<Int, Int>, onTap: () -> Unit,
) {
    val colors = LocalNxColors.current
    val inView = remember { BringIntoViewRequester() }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val fade = with(LocalDensity.current) { NX_SCROLL_FADE.toPx() }
    LaunchedEffect(lit, size) {
        if (lit && size != IntSize.Zero) inView.bringIntoView(Rect(0f, -fade, size.width.toFloat(), size.height + fade))
    }
    val width = widgetSpanDp(cell.span)
    val height = widgetSpanDp(cell.rows)
    Column(
        Modifier.width(width.dp).onSizeChanged { size = it }.bringIntoViewRequester(inView).nxTileFrame(lit, ringGround = colors.background)
            .nxPlainTap(onTap = onTap),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().height(height.dp).nxTileGround(), contentAlignment = Alignment.Center) {
            val preview by produceState<ImageBitmap?>(null, host, w.provider) { value = host?.preview(w.provider) }
            preview?.let { Image(it, contentDescription = null, modifier = Modifier.fillMaxSize().padding(6.dp), contentScale = ContentScale.Fit) }
                ?: ToolIconOriginal(toolIcon(ToolKind.APP), appIcon, colors.listText, Modifier.size(40.dp))
        }
        val (columns, rows) = sizeOf(w)
        val style = TextStyle(fontFamily = LocalNxFont.current, fontSize = NxTextSizes.tileName, lineHeight = NxTextSizes.tileName * TOOL_TILE_LINE, textAlign = TextAlign.Center)
        Text(
            w.label, color = if (lit) colors.accent else colors.listText, maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = style.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.padding(top = 6.dp, start = 4.dp, end = 4.dp),
        )
        Text(widgetSizeText(columns, rows), color = colors.hint, maxLines = 1, style = style.copy(fontSize = NxTextSizes.cardSmall), modifier = Modifier.padding(bottom = 4.dp))
    }
}
