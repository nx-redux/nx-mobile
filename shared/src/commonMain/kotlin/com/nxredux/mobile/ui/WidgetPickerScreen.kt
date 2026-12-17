package com.nxredux.mobile.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.ui.unit.sp
import com.nxredux.mobile.ui.nx.Hint
import com.nxredux.mobile.ui.nx.LocalNxColors
import com.nxredux.mobile.ui.nx.LocalNxFont
import com.nxredux.mobile.ui.nx.LocalNxTapOpens
import com.nxredux.mobile.ui.nx.NX_PILL_PAD
import com.nxredux.mobile.ui.nx.NX_SCROLL_FADE
import com.nxredux.mobile.ui.nx.NX_TILE_CORNER
import com.nxredux.mobile.ui.nx.NxButton
import com.nxredux.mobile.ui.nx.NxEmptyState
import com.nxredux.mobile.ui.nx.NxKeepSelectedInView
import com.nxredux.mobile.ui.nx.NxPageTitle
import com.nxredux.mobile.ui.nx.NxScreenScaffold
import com.nxredux.mobile.ui.nx.NxTextSizes
import com.nxredux.mobile.ui.nx.TOOL_TILE_LINE
import com.nxredux.mobile.ui.nx.TOOL_TILE_NAME_SP
import com.nxredux.mobile.ui.nx.ToolIconOriginal
import com.nxredux.mobile.ui.nx.homeFrame
import com.nxredux.mobile.ui.nx.nxHighlight
import com.nxredux.mobile.ui.nx.nxListInset
import com.nxredux.mobile.ui.nx.nxListLabel
import com.nxredux.mobile.ui.nx.nxPageInset
import com.nxredux.mobile.ui.nx.nxRowCountFor
import com.nxredux.mobile.ui.nx.nxScrollFade
import com.nxredux.mobile.ui.nx.nxTap
import com.nxredux.mobile.ui.nx.tilePlate
import com.nxredux.mobile.ui.nx.toolIcon
import com.nxredux.mobile.widgets.WidgetCell
import com.nxredux.mobile.widgets.WidgetHost
import com.nxredux.mobile.widgets.WidgetProvider
import com.nxredux.mobile.widgets.WidgetWidth
import com.nxredux.mobile.widgets.widgetColumns

internal const val WIDGET_PICKER_TITLE = "Add widget"

/** No installed app offers a widget: Add widget's note in place of the list. */
internal val WIDGET_PICKER_EMPTY = ToolAppsEmpty("No widgets", "No installed app offers widgets.", listOf(Hint(NxButton.B, "Back")))

/** A row of the open app's panel, dp: under the Widgets page's, so a preview two rows tall leaves its app's row in view. */
private const val PICKER_ROW_HEIGHT = 96
private const val PICKER_GAP = 8
private val PICKER_PANEL_PAD = 8.dp
private val PICKER_PREVIEW_CORNER = 8.dp
private const val PICKER_ICON_OF_ROW = 0.6f   // an app row's icon, of the row's height

/** The hints on [item]: an app's row opens it, or closes it when it is the [open] one; a widget is picked. */
internal fun widgetPickerHints(item: PickerItem?, open: Int?): List<Hint> = listOf(
    Hint(NxButton.B, "Back"),
    if (item is PickerItem.App) Hint(NxButton.A, if (item.app == open) "Close" else "Open") else Hint(NxButton.A, "Select"),
)

/**
 * Add widget ([Screen.WidgetPicker]): a row per app that offers widgets, its icon, name and how many it offers; the open
 * app's widgets in a card under its row, placed as the Widgets page would place them ([pickerCells], [sizeOf] each one's
 * first size, the columns told through [onColumns]), each its [host]'s preview (the app's icon until it loads, or with
 * none) over its name and size. A tap acts as A on the item ([nxTap]); the d-pad's moves are the controller's.
 */
@Composable
internal fun WidgetPickerScreen(
    s: Screen.WidgetPicker, selectedIndex: Int, host: WidgetHost?, sizeOf: (WidgetProvider) -> Pair<WidgetWidth, Int>,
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

/**
 * The title in the band a titled list page has, then the rows and the open app's card under the standard scroll fade.
 * An app's row is kept in view with what follows it (the open card's top, where it fits); a widget by itself.
 */
@Composable
private fun PickerBody(
    s: Screen.WidgetPicker, items: List<PickerItem>, selectedIndex: Int, host: WidgetHost?, sizeOf: (WidgetProvider) -> Pair<WidgetWidth, Int>,
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onColumns: (Int) -> Unit, modifier: Modifier,
) {
    val inset = nxPageInset()
    val tapOpens = LocalNxTapOpens.current
    BoxWithConstraints(modifier) {
        val rowHeight = maxHeight / maxOf(2, nxRowCountFor(maxHeight))
        val columns = widgetColumns(maxWidth.value)
        LaunchedEffect(columns) { onColumns(columns) }
        val open = s.open
        val cells = remember(s.apps, open, columns) { open?.let { pickerCells(s.apps[it].widgets, columns, sizeOf) }.orEmpty() }
        val selected = items.getOrNull(selectedIndex)
        // The lazy list holds the rows and, after the open app's, its card.
        val selectedRow = (selected as? PickerItem.App)?.app?.let { a -> a + if (open != null && a > open) 1 else 0 } ?: -1
        val state = rememberLazyListState()
        NxKeepSelectedInView(state, selectedRow, s.apps.size + if (open != null) 1 else 0, fade = with(LocalDensity.current) { NX_SCROLL_FADE.roundToPx() })
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxWidth().heightIn(min = rowHeight / 2), contentAlignment = Alignment.CenterStart) {
                NxPageTitle(WIDGET_PICKER_TITLE, textStart = inset.start)
            }
            LazyColumn(Modifier.weight(1f).fillMaxWidth().nxScrollFade(state), state = state) {
                s.apps.forEachIndexed { a, app ->
                    val index = items.indexOf(PickerItem.App(a))
                    item(key = app.id) {
                        AppRow(app, index == selectedIndex, rowHeight, inset.start, inset.end) { nxTap(index, index == selectedIndex, tapOpens(index), onSelect, onOpen) }
                    }
                    if (a == open) item(key = "${app.id}/widgets") {
                        val lit = (selected as? PickerItem.Widget)?.widget
                        WidgetCard(app, cells, columns, lit, host, sizeOf, Modifier.padding(start = inset.start, end = inset.end, bottom = PICKER_GAP.dp)) { w ->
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
 * An app's row as a list row: its icon and name in the pill while [selected], how many widgets it offers at the row's
 * end in the hint grey. The name starts on the page inset ([start]), as the title and the card do.
 */
@Composable
private fun AppRow(app: WidgetApp, selected: Boolean, rowHeight: Dp, start: Dp, end: Dp, onTap: () -> Unit) {
    val colors = LocalNxColors.current
    val listFont = nxListLabel()
    val pill = nxListInset()
    val ink = if (selected) colors.onAccent else colors.listText
    Row(
        Modifier.fillMaxWidth().height(rowHeight).clickable(remember { MutableInteractionSource() }, indication = null, onClick = onTap)
            .padding(start = (start - pill).coerceAtLeast(0.dp), end = end),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The slot takes all the room left of the count; the pill inside only wraps its content.
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            Row(
                Modifier.then(if (selected) Modifier.background(nxHighlight(), RoundedCornerShape(50)) else Modifier)
                    .padding(horizontal = pill, vertical = rowHeight * NX_PILL_PAD),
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
 * The open [app]'s widgets in one card under its row, at the columns [cells] give them on [columns] columns; [lit] ringed.
 * Each stacks under the tile drawn lowest in its columns: a tile's name makes it taller than its rows.
 */
@Composable
private fun WidgetCard(
    app: WidgetApp, cells: List<WidgetCell>, columns: Int, lit: Int?, host: WidgetHost?, sizeOf: (WidgetProvider) -> Pair<WidgetWidth, Int>,
    modifier: Modifier, onTap: (Int) -> Unit,
) {
    val colors = LocalNxColors.current
    BoxWithConstraints(modifier.fillMaxWidth().clip(RoundedCornerShape(NX_TILE_CORNER.dp)).tilePlate(colors.background, colors.inkEdge).padding(PICKER_PANEL_PAD)) {
        val cellW = (maxWidth.value - (columns - 1) * PICKER_GAP) / columns
        Layout(content = { cells.forEach { c -> WidgetTile(app.widgets[c.index], app.icon, c, cellW, c.index == lit, host, sizeOf) { onTap(c.index) } } }) { measurables, constraints ->
            val tiles = measurables.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
            val gap = PICKER_GAP.dp.roundToPx()
            val bottoms = IntArray(columns)
            val tops = cells.mapIndexed { i, c ->
                val top = (c.column until c.column + c.span).maxOf { bottoms[it] }
                for (k in c.column until c.column + c.span) bottoms[k] = top + tiles[i].height + gap
                top
            }
            layout(constraints.maxWidth, ((bottoms.maxOrNull() ?: 0) - gap).coerceAtLeast(0)) {
                cells.forEachIndexed { i, c -> tiles[i].place((c.column * (cellW + PICKER_GAP)).dp.roundToPx(), tops[i]) }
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
    w: WidgetProvider, appIcon: String?, cell: WidgetCell, cellW: Float, lit: Boolean, host: WidgetHost?,
    sizeOf: (WidgetProvider) -> Pair<WidgetWidth, Int>, onTap: () -> Unit,
) {
    val colors = LocalNxColors.current
    val inView = remember { BringIntoViewRequester() }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val fade = with(LocalDensity.current) { NX_SCROLL_FADE.toPx() }
    LaunchedEffect(lit, size) {
        if (lit && size != IntSize.Zero) inView.bringIntoView(Rect(0f, -fade, size.width.toFloat(), size.height + fade))
    }
    val width = cell.span * cellW + (cell.span - 1) * PICKER_GAP
    val height = cell.rows * PICKER_ROW_HEIGHT + (cell.rows - 1) * PICKER_GAP
    Column(
        Modifier.width(width.dp).onSizeChanged { size = it }.bringIntoViewRequester(inView).homeFrame(lit, PICKER_PREVIEW_CORNER, colors.background)
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onTap),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().height(height.dp).clip(RoundedCornerShape(PICKER_PREVIEW_CORNER)).background(colors.pictureGround), contentAlignment = Alignment.Center) {
            val preview by produceState<ImageBitmap?>(null, host, w.provider) { value = host?.preview(w.provider) }
            preview?.let { Image(it, contentDescription = null, modifier = Modifier.fillMaxSize().padding(6.dp), contentScale = ContentScale.Fit) }
                ?: ToolIconOriginal(toolIcon(ToolKind.APP), appIcon, colors.listText, Modifier.size(40.dp))
        }
        val (firstWidth, rows) = sizeOf(w)
        val style = TextStyle(fontFamily = LocalNxFont.current, fontSize = TOOL_TILE_NAME_SP.sp, lineHeight = (TOOL_TILE_NAME_SP * TOOL_TILE_LINE).sp, textAlign = TextAlign.Center)
        Text(
            w.label, color = if (lit) colors.accent else colors.listText, maxLines = 1, overflow = TextOverflow.Ellipsis,
            style = style.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.padding(top = 6.dp, start = 4.dp, end = 4.dp),
        )
        Text(widgetSizeText(firstWidth, rows), color = colors.hint, maxLines = 1, style = style, modifier = Modifier.padding(bottom = 4.dp))
    }
}
