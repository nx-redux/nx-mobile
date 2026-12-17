package com.nxredux.mobile.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.compose.ui.zIndex
import com.nxredux.mobile.ui.nx.FooterAction
import com.nxredux.mobile.ui.nx.FooterMode
import com.nxredux.mobile.ui.nx.HOME_RING_OUT
import com.nxredux.mobile.ui.nx.ListSelection
import com.nxredux.mobile.ui.nx.LocalFooterMode
import com.nxredux.mobile.ui.nx.LocalLauncherChrome
import com.nxredux.mobile.ui.nx.LocalNxColors
import com.nxredux.mobile.ui.nx.LocalNxFont
import com.nxredux.mobile.ui.nx.LocalPageView
import com.nxredux.mobile.ui.nx.NX_SCROLL_FADE
import com.nxredux.mobile.ui.nx.NxButton
import com.nxredux.mobile.ui.nx.NxSettingPicker
import com.nxredux.mobile.ui.nx.NxTouchButtons
import com.nxredux.mobile.ui.nx.PageView
import com.nxredux.mobile.ui.nx.homeFrame
import com.nxredux.mobile.ui.nx.mainMenuBodyChrome
import com.nxredux.mobile.ui.nx.nxModalText
import com.nxredux.mobile.ui.nx.nxPageInset
import com.nxredux.mobile.ui.nx.nxScrollFade
import com.nxredux.mobile.ui.nx.tabSwipe
import com.nxredux.mobile.widgets.PlacedWidget
import com.nxredux.mobile.widgets.WIDGET_MAX_ROWS
import com.nxredux.mobile.widgets.WidgetHost
import com.nxredux.mobile.widgets.WidgetCell
import com.nxredux.mobile.widgets.cellAt
import com.nxredux.mobile.widgets.flowWidgets
import com.nxredux.mobile.widgets.rowsForDrag
import com.nxredux.mobile.widgets.span
import com.nxredux.mobile.widgets.widgetColumns
import com.nxredux.mobile.widgets.widgetWidths
import com.nxredux.mobile.widgets.widthForSideDrag
import kotlin.math.roundToInt

/** A flow row's height, dp: two rows show under the top row on the 330 dp-high small handheld. */
internal const val WIDGET_ROW_HEIGHT = 110
internal const val WIDGET_GAP = 8

/** One column's width on a page [pageWidthDp] wide (inside its insets): the page less the gaps between [columns], shared. */
internal fun widgetCellWidth(pageWidthDp: Float, columns: Int): Float =
    (pageWidthDp - (columns - 1) * WIDGET_GAP) / columns

/** Where [cell] is drawn on columns [cellWidthDp] wide: its top-left unit's place, its size counting the gaps it spans. */
internal fun widgetBounds(cell: WidgetCell, cellWidthDp: Float): DpRect {
    val left = cell.column * (cellWidthDp + WIDGET_GAP)
    val top = cell.row * (WIDGET_ROW_HEIGHT + WIDGET_GAP).toFloat()
    val width = cell.span * cellWidthDp + (cell.span - 1) * WIDGET_GAP
    val height = (cell.rows * WIDGET_ROW_HEIGHT + (cell.rows - 1) * WIDGET_GAP).toFloat()
    return DpRect(left.dp, top.dp, (left + width).dp, (top + height).dp)
}

/** Home's card corner: a widget is clipped to it and the ring follows it. */
private val WIDGET_CORNER = 8.dp
private val WIDGET_SHAPE = RoundedCornerShape(WIDGET_CORNER)
private const val EDIT_DIM = 0.35f
/** A resize handle's touch target and the dot drawn in it, ringed in the accent's ink to show on any widget. */
private val HANDLE_TOUCH = 44.dp
private val HANDLE_DOT = 18.dp
private val HANDLE_RIM = 2.dp
/**
 * How far a side handle's touch target reaches past the widget's edge: within the narrowest page inset, so at the page's
 * edge the whole target is on screen and inside the flow's clip (its dot still centred on the edge).
 */
private val HANDLE_SIDE_OUT = 18.dp
private val REMOVE_TOUCH = 40.dp
private val REMOVE_DOT = 24.dp
/** A carried widget's lift: a shadow only, as a scale would scale the finger's moves with it. */
private val LIFT = 12.dp
/** How near the page's top or bottom a carried widget's finger scrolls it, and the most it scrolls a frame. */
private val AUTO_SCROLL_EDGE = 56.dp
private val AUTO_SCROLL_STEP = 12.dp
/** Edit's floating Add widget button: a touch button's size, and its gap above the hints row and the flow's last line. */
private val ADD_BUTTON = 56.dp
private val ADD_BUTTON_GAP = 12.dp

/**
 * The main menu's Widgets page ([Screen.Widgets]): no top row, the widgets ([WidgetFlow]) taking its room, a sideways
 * swipe moving between the tabs on them (not in Edit), Edit's Add widget button and menu, and the bottom row's hints.
 */
@Composable
internal fun WidgetsPage(state: AppState, s: Screen.Widgets, selection: State<ListSelection>) {
    val shown = LocalLauncherChrome.current
    val chrome = remember(shown) { mainMenuBodyChrome(shown) }
    CompositionLocalProvider(LocalLauncherChrome provides chrome, LocalFooterMode provides FooterMode.BUTTONS) {
        val hintsRow = widgetsPageHasHintsRow(state.widgetsLocked, s.items.size)
        Box(Modifier.fillMaxSize().tabSwipe(pagedTabs(s) != null && s.edit == null, state::swipeTab)) {
            WidgetFlow(
                state, s, selection,
                Modifier.fillMaxSize().padding(top = menuEdge(), bottom = menuEdge() + if (hintsRow) menuBarHeight() else 0.dp),
            )
            MenuHintsRow(
                state::onButton, showHints = hintsRow && menuRowHintsShown(shown.buttonHints, shown.noBar, s),
                modifier = Modifier.align(Alignment.BottomStart).padding(bottom = menuEdge()), alone = true,
            ) {
                val at = selection.value.index   // A's hint follows the ring's widget
                remember(s, at) { state.widgetHints(s) }
            }
            if (s.edit != null) AddWidgetButton(
                state::tapAddWidget,
                Modifier.align(Alignment.BottomEnd).padding(end = nxPageInset().end, bottom = menuEdge() + menuBarHeight() + ADD_BUTTON_GAP),
            )
            (s.edit as? WidgetEdit.Menu)?.let { m ->
                NxSettingPicker("Widget", WIDGET_MENU, current = -1, cursor = m.item, onPick = state::pickWidgetMenuItem, onDismiss = state::widgetEditDone)
            }
        }
    }
}

/**
 * The widgets where [flowWidgets] flows them (the pad's own blocks), on the page inset, scrolling under the standard
 * fade. Only the page showing draws live widgets; a neighbour draws plain cards in their cells, so each widget has one
 * view. The selected widget wears the ring, kept in view; outside Edit only it takes touches ([widgetTakesTouches]) and
 * a tap off the widgets leaves none selected. A long press anywhere enters Edit (locked, nothing: the touch is the
 * widget's); in Edit a tap off the widgets ends the step it is in, and a long press does nothing. Nothing to show: the
 * Add widget button (in Edit, the floating one). A widget being dragged ([WidgetDrags]) is drawn where the drag has it,
 * above the others, the rest flowing under it.
 */
@Composable
private fun WidgetFlow(state: AppState, s: Screen.Widgets, selection: State<ListSelection>, modifier: Modifier) {
    val editing = s.edit != null
    val inEdit by rememberUpdatedState(editing)
    val locked = state.widgetsLocked   // read again as the page recomposes on its way back from Layouts
    val page = modifier.pointerInput(state, locked) {
        detectTapGestures(onTap = { state.widgetEditDone() }, onLongPress = if (locked) null else { _ -> if (!inEdit) state.longPressWidget(null) })
    }
    BoxWithConstraints(page) {
        val showing = LocalPageView.current == PageView.SHOWING
        val inset = nxPageInset()
        val columns = widgetColumns(maxWidth.value)
        val cellW = widgetCellWidth((maxWidth - inset.start - inset.end).value, columns)
        LaunchedEffect(columns, cellW, showing) { if (showing) state.onWidgetColumns(columns, cellW) }
        val cells = remember(s.items, columns) { flowWidgets(s.items, columns) }
        if (cells.isEmpty()) {
            WidgetsEmpty(state::onButton, button = !editing)
            return@BoxWithConstraints
        }
        val host = state.widgetHost.takeIf { showing }
        val scroll = rememberScrollState()
        val density = LocalDensity.current.density
        val drags = remember(state) { WidgetDrags(state) }
        SideEffect { drags.measure(columns, cellW, density) }
        val dragged = drags.now
        dragged?.let { AutoScroll(drags, it, scroll) }
        val ids = cells.map { s.items[it.index].id }
        Layout(
            content = {
                cells.forEachIndexed { i, c ->
                    key(ids[i]) {
                        val lit by remember(c.index, showing) { derivedStateOf { showing && selection.value.index == c.index } }
                        val open by remember(c.index, showing, s.edit) { derivedStateOf { showing && widgetTakesTouches(s.edit, selection.value.index, c.index) } }
                        val held = dragged?.takeIf { it.id == ids[i] }
                        WidgetBlock(state, host, s.items[c.index], c.index, widgetBounds(c, cellW), lit, open, s.edit, showing, drags, held?.part)
                    }
                }
            },
            modifier = Modifier.fillMaxSize().nxScrollFade(scroll).verticalScroll(scroll)
                .padding(start = inset.start, end = inset.end, top = HOME_RING_OUT.dp, bottom = HOME_RING_OUT.dp),   // the ring's room
        ) { measurables, constraints ->
            val rects = cells.map { widgetBounds(it, cellW) }
            val held = drags.now
            val placeables = measurables.mapIndexed { i, m ->
                val frame = held?.takeIf { it.id == ids[i] }?.let { drags.frame(it) }
                m.measure(
                    if (frame != null) Constraints.fixed(frame.width.roundToInt(), frame.height.roundToInt())
                    else Constraints.fixed(rects[i].width.roundToPx(), rects[i].height.roundToPx()),
                )
            }
            // At least the page's height: a shorter flow would be centred in its minimum. In Edit, room below the last line
            // for its bottom handle's outer half, which the flow's clip would cut, and to scroll both clear of the Add button.
            val editRoom = if (editing) (HANDLE_TOUCH / 2 + ADD_BUTTON_GAP + ADD_BUTTON).roundToPx() else 0
            layout(constraints.maxWidth, maxOf(rects.maxOf { it.bottom }.roundToPx() + editRoom, constraints.minHeight)) {
                placeables.forEachIndexed { i, p ->
                    val at = held?.takeIf { it.id == ids[i] }?.let { drags.place(it) }
                    if (at != null) p.place(at.x.roundToInt(), at.y.roundToInt(), zIndex = 1f)
                    else p.place(rects[i].left.roundToPx(), rects[i].top.roundToPx())
                }
            }
        }
    }
}

/** While a widget is carried ([drag]) near the top or bottom of the page, the page scrolls that way under the finger. */
@Composable
private fun AutoScroll(drags: WidgetDrags, drag: WidgetDrag, scroll: ScrollState) {
    val density = LocalDensity.current
    LaunchedEffect(drag) {
        if (drag.part != DragPart.BODY) return@LaunchedEffect
        val edge = with(density) { AUTO_SCROLL_EDGE.toPx() }
        val most = with(density) { AUTO_SCROLL_STEP.toPx() }
        val top = with(density) { HOME_RING_OUT.dp.toPx() }
        while (true) {
            withFrameNanos { }
            val y = drag.origin.y + drag.grab.y + drag.shift.y + top - scroll.value
            val depth = when {
                y < edge -> y - edge
                y > scroll.viewportSize - edge -> y - (scroll.viewportSize - edge)
                else -> 0f
            }
            if (depth == 0f) continue
            val used = scroll.scrollBy((depth / edge * most).coerceIn(-most, most))
            if (used != 0f) drags.by(Offset(0f, used))
        }
    }
}

/**
 * The flow's cell [index] at [bounds]: widget [item] live through [host] (a plain card without one). [lit]: Home Grid's
 * ring on it, scrolled clear of the fades. Out of Edit the selected widget ([open]) takes its own taps and drags, the
 * others lie under a clear layer whose tap selects them (a drag still scrolls or turns the page); a long press on any
 * selects it in Edit (the same touch dragging it on). In Edit ([edit]) each is dimmed under a veil that takes its taps
 * (selecting it) and, selected, its drags (moving it). The selected widget wears its resize handles and
 * remove button ([WidgetEdit.Handles]), or the handles as marks in the pad's Move and Size. [held]: what a drag of it
 * pulls; the frame then takes the size the drag gives while the widget keeps its own. A neighbour page's cell
 * ([showing] false) takes nothing.
 */
@Composable
private fun WidgetBlock(
    state: AppState, host: WidgetHost?, item: PlacedWidget, index: Int, bounds: DpRect, lit: Boolean, open: Boolean,
    edit: WidgetEdit?, showing: Boolean, drags: WidgetDrags, held: DragPart?,
) {
    val colors = LocalNxColors.current
    val inView = remember { BringIntoViewRequester() }
    val density = LocalDensity.current
    LaunchedEffect(lit, bounds, held) {
        if (!lit || held != null) return@LaunchedEffect   // a drag keeps its own place under the finger
        with(density) {
            val m = (NX_SCROLL_FADE + HOME_RING_OUT.dp).toPx()
            inView.bringIntoView(Rect(-m, -m, bounds.width.toPx() + m, bounds.height.toPx() + m))
        }
    }
    val at by rememberUpdatedState(index)
    val step by rememberUpdatedState(edit)
    val selected by rememberUpdatedState(lit && edit == WidgetEdit.Handles)
    val tap = { state.tapWidget(at) }
    val id = item.id
    Box(
        Modifier.zIndex(if (lit && edit != null) 1f else 0f).bringIntoViewRequester(inView).homeFrame(lit, WIDGET_CORNER, bare = edit == null)
            .then(if (held == DragPart.BODY) Modifier.shadow(LIFT, WIDGET_SHAPE, clip = false) else Modifier)
            .then(
                if (showing) Modifier.longPressOver(id, active = { step == null && !state.widgetsLocked }, onLongPress = { state.longPressWidget(at) }, drags)
                else Modifier,
            )
            .then(if (open) Modifier.keepsTaps() else Modifier),
    ) {
        // Against the frame's fixed edge: a left drag keeps the right one.
        val pin = if (held == DragPart.LEFT) Alignment.TopEnd else Alignment.TopStart
        Box(Modifier.wrapContentSize(pin, unbounded = true).size(bounds.width, bounds.height)) {
            if (host != null) host.Widget(item.id, bounds.width.value, bounds.height.value, Modifier.fillMaxSize().clip(WIDGET_SHAPE))
            else Box(Modifier.fillMaxSize().clip(WIDGET_SHAPE).background(colors.pictureGround))
            if (edit != null) Box(
                Modifier.fillMaxSize().clip(WIDGET_SHAPE).background(colors.background.copy(alpha = EDIT_DIM))   // role: Edit's veil
                    .dragsOf(id, DragPart.BODY, drags) { selected }
                    .pointerInput(id) { detectTapGestures { tap() } },
            )
            else if (showing && !open) Box(Modifier.fillMaxSize().pointerInput(id) { detectTapGestures { tap() } })
        }
        if (!lit || !showing) return@Box
        when (edit) {
            WidgetEdit.Handles -> {
                HANDLES.forEach { part -> EditHandle(part, Modifier.dragsOf(id, part, drags) { selected }) }
                RemoveButton { state.removeWidget(at) }
            }
            WidgetEdit.Move, WidgetEdit.Size -> {
                HANDLES.forEach { part -> EditHandle(part, Modifier) }
            }
            else -> Unit
        }
    }
}

/** What a touch drag in Edit pulls: the widget itself, its left or right edge (width) or its bottom edge (rows). */
private enum class DragPart { BODY, LEFT, RIGHT, BOTTOM }

/** The parts a selected widget's handles pull, in drawing order. */
private val HANDLES = listOf(DragPart.LEFT, DragPart.RIGHT, DragPart.BOTTOM)

/**
 * A touch drag of widget [id], in the flow's space (px): [origin] and [start] its place and size when it was picked up,
 * [grab] the finger's place in it then, [shift] how far the finger has gone since (the page's own scrolling counted).
 * Kept apart from the widget's cell, so a reflow under the finger never moves what it holds. [over]: the widget the
 * carried one's centre was last over, so it takes a place once on entering a cell, not again while it stays.
 */
private class WidgetDrag(val id: Int, val part: DragPart, val origin: Offset, val start: Size, val grab: Offset) {
    var shift by mutableStateOf(Offset.Zero)
    var over: Int? = id
}

/** The Widgets page's touch drags in Edit: the one under way ([now]), and each step of it sent to [state] as it snaps. */
private class WidgetDrags(private val state: AppState) {
    var now by mutableStateOf<WidgetDrag?>(null)
        private set
    private var columns = 2
    private var cellW = 0f
    private var density = 1f

    fun measure(columns: Int, cellW: Float, density: Float) {
        this.columns = columns
        this.cellW = cellW
        this.density = density
    }

    /** The page's widgets as they are now: a drag step can follow the last before the page draws it. */
    private fun items(): List<PlacedWidget> = (state.screen.value as? Screen.Widgets)?.items.orEmpty()

    fun start(id: Int, part: DragPart, grab: Offset) {
        val items = items()
        val at = items.indexOfFirst { it.id == id }
        if (at < 0 || cellW <= 0f) return
        val r = widgetBounds(flowWidgets(items, columns)[at], cellW)
        now = WidgetDrag(id, part, Offset(r.left.value, r.top.value) * density, Size(r.width.value, r.height.value) * density, grab)
    }

    fun by(delta: Offset) {
        val d = now ?: return
        d.shift += delta
        follow(d)
    }

    fun end(id: Int) { if (now?.id == id) now = null }

    /** The frame [d] draws, px: the dragged edge where the finger has it, between the narrowest offered width and the page's edge, one and four rows. */
    fun frame(d: WidgetDrag): Size = when (d.part) {
        DragPart.BODY -> d.start
        DragPart.LEFT, DragPart.RIGHT -> d.start.copy(width = sideDragged(d).coerceAtMost(sideRoom(d)).coerceAtLeast(spanPx(widgetWidths(columns).first().span(columns))))
        DragPart.BOTTOM -> d.start.copy(height = (d.start.height + d.shift.y).coerceIn(rowsPx(1), rowsPx(WIDGET_MAX_ROWS)))
    }

    /** Where [d]'s widget is drawn, px: carried with the finger, or with its fixed edge where it was (a left drag keeps the right). */
    fun place(d: WidgetDrag): Offset = when (d.part) {
        DragPart.BODY -> d.origin + d.shift
        DragPart.LEFT -> d.origin + Offset(d.start.width - frame(d).width, 0f)
        else -> d.origin
    }

    /** A side drag's width from the fixed edge to the finger, px, and the room from that edge to the page's edge on the dragged side. */
    private fun sideDragged(d: WidgetDrag) = d.start.width + if (d.part == DragPart.LEFT) -d.shift.x else d.shift.x
    private fun sideRoom(d: WidgetDrag) = if (d.part == DragPart.LEFT) d.origin.x + d.start.width else spanPx(columns) - d.origin.x

    private fun spanPx(span: Int) = (span * cellW + (span - 1) * WIDGET_GAP) * density
    private fun rowsPx(rows: Int) = (rows * WIDGET_ROW_HEIGHT + (rows - 1) * WIDGET_GAP) * density

    /** [d]'s widget at the size its frame is nearest, or carried into the place of the widget its centre enters. */
    private fun follow(d: WidgetDrag) {
        val items = items()
        val at = items.indexOfFirst { it.id == d.id }
        val w = items.getOrNull(at) ?: return run { now = null }
        val frame = frame(d)
        when (d.part) {
            DragPart.LEFT, DragPart.RIGHT -> {
                val width = widthForSideDrag(sideDragged(d) / density, sideRoom(d) / density, d.start.width / density, columns, cellW, WIDGET_GAP.toFloat())
                state.resizeWidget(at, width, w.rows)
            }
            DragPart.BOTTOM -> state.resizeWidget(at, w.width, rowsForDrag(frame.height / density, WIDGET_ROW_HEIGHT.toFloat(), WIDGET_GAP.toFloat()))
            DragPart.BODY -> {
                val centre = (d.origin + d.shift) / density + Offset(frame.width, frame.height) / (2 * density)
                val cells = flowWidgets(items, columns)
                val under = cellAt(cells, centre.x, centre.y, cellW, WIDGET_ROW_HEIGHT.toFloat(), WIDGET_GAP.toFloat())?.let { items[it].id }
                if (under == d.over) return
                d.over = under
                if (under != null && under != d.id) state.moveWidget(at, items.indexOfFirst { it.id == under })
            }
        }
    }
}

/**
 * A drag of [part] of widget [id] through [drags], while [enabled] at the finger's landing; the landing is taken so no
 * tap under it fires, and past the touch slop the drag is this one's (the page neither scrolls nor taps).
 */
private fun Modifier.dragsOf(id: Int, part: DragPart, drags: WidgetDrags, enabled: () -> Boolean): Modifier = pointerInput(id, part) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        if (!enabled()) return@awaitEachGesture
        if (part != DragPart.BODY) down.consume()
        val slop = awaitTouchSlopOrCancellation(down.id) { change, _ -> change.consume() } ?: return@awaitEachGesture
        drags.start(id, part, down.position)
        try {
            drags.by(slop.position - down.position)
            drag(slop.id) { change -> drags.by(change.positionChange()); change.consume() }
        } finally {
            drags.end(id)
        }
    }
}

/**
 * A long press over a live widget, seen before the widget's own view takes the touch, while [active]: [onLongPress], and
 * the rest of that touch kept from the view (it gets a cancel, so no click lands), a move past the touch slop carrying
 * the widget through [drags]. A finger lifted or moved first leaves the touch to the widget.
 */
private fun Modifier.longPressOver(id: Int, active: () -> Boolean, onLongPress: () -> Unit, drags: WidgetDrags): Modifier = pointerInput(id) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        if (!active()) return@awaitEachGesture
        val ended = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
            var moved = Offset.Zero
            while (true) {
                val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) break
                moved += change.positionChange()
                if (moved.getDistance() > viewConfiguration.touchSlop) break
            }
        }
        if (ended != null) return@awaitEachGesture
        onLongPress()
        var moved = Offset.Zero
        var carrying = false
        try {
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                event.changes.firstOrNull { it.id == down.id && it.pressed }?.let { change ->
                    val step = change.positionChange()
                    if (carrying) drags.by(step)
                    else {
                        moved += step
                        if (moved.getDistance() > viewConfiguration.touchSlop) {
                            carrying = true
                            drags.start(id, DragPart.BODY, down.position)
                            drags.by(moved)
                        }
                    }
                }
                event.changes.forEach { it.consume() }
            } while (event.changes.any { it.pressed })
        } finally {
            drags.end(id)
        }
    }
}

/**
 * A tap's lift on the selected widget used once its view has seen it, so a tap on a part of the widget that takes none
 * never reaches the page as a tap off the widgets; a drag's lift is left alone (the page's scroll ends as usual).
 */
private fun Modifier.keepsTaps(): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        var moved = Offset.Zero
        while (true) {
            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed) {
                if (moved.getDistance() <= viewConfiguration.touchSlop) change.consume()
                break
            }
            moved += change.positionChangeIgnoreConsumed()   // the view's or the scroll's own use of a move still counts
        }
    }
}

/**
 * The resize handle pulling [part] of the selected widget's frame: a small dot centred on that edge, in a touch target
 * ([HANDLE_TOUCH]) reaching past it, [modifier] dragging it. The block isn't clipped, so the outer half takes touches too.
 */
@Composable
private fun BoxScope.EditHandle(part: DragPart, modifier: Modifier) {
    val colors = LocalNxColors.current
    val (at, out, dot) = when (part) {
        DragPart.LEFT -> Triple(Alignment.CenterStart, DpOffset(-HANDLE_SIDE_OUT, 0.dp), DpOffset(HANDLE_SIDE_OUT - HANDLE_TOUCH / 2, 0.dp))
        DragPart.RIGHT -> Triple(Alignment.CenterEnd, DpOffset(HANDLE_SIDE_OUT, 0.dp), DpOffset(HANDLE_TOUCH / 2 - HANDLE_SIDE_OUT, 0.dp))
        else -> Triple(Alignment.BottomCenter, DpOffset(0.dp, HANDLE_TOUCH / 2), DpOffset.Zero)
    }
    Box(Modifier.align(at).offset(out.x, out.y).then(modifier).size(HANDLE_TOUCH), contentAlignment = Alignment.Center) {
        Box(
            Modifier.offset(dot.x, dot.y).size(HANDLE_DOT).clip(CircleShape).background(colors.onAccent).padding(HANDLE_RIM)
                .clip(CircleShape).background(colors.accent),
        )
    }
}

/** The selected widget's remove button: a round ✕ in its top-right corner, clear of every handle's reach even on a one-row widget. */
@Composable
private fun BoxScope.RemoveButton(onTap: () -> Unit) {
    val colors = LocalNxColors.current
    Box(
        Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-8).dp).size(REMOVE_TOUCH).clickable(onClick = onTap),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(REMOVE_DOT).clip(CircleShape).background(colors.accent), contentAlignment = Alignment.Center) {
            Text("✕", color = colors.onAccent, fontFamily = LocalNxFont.current, fontSize = nxModalText(), maxLines = 1)
        }
    }
}

/** Edit's Add widget button: a round `+` in the accent, floating over the flow. */
@Composable
private fun AddWidgetButton(onTap: () -> Unit, modifier: Modifier) {
    val colors = LocalNxColors.current
    Box(modifier.size(ADD_BUTTON).clip(CircleShape).background(colors.accent).clickable(onClick = onTap), contentAlignment = Alignment.Center) {
        Text("+", color = colors.onAccent, fontFamily = LocalNxFont.current, fontWeight = FontWeight.SemiBold, fontSize = nxModalText() * 2, maxLines = 1)
    }
}

/**
 * No widgets: the Add widget button (A's, so a tap and the pad do the same; [button] false in Edit, which has its
 * floating one) over one line saying where widgets come from.
 */
@Composable
private fun WidgetsEmpty(onButton: (NxButton) -> Unit, button: Boolean) {
    val colors = LocalNxColors.current
    Column(Modifier.fillMaxSize().padding(horizontal = 32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        if (button) {
            NxTouchButtons(listOf(FooterAction(NxButton.A, "Add widget", primary = true)), onButton)
            Spacer(Modifier.height(12.dp))
        }
        Text(
            "Add widgets from the apps installed on this device.",
            color = colors.hint, fontFamily = LocalNxFont.current, fontSize = nxModalText(), textAlign = TextAlign.Center,
        )
    }
}
