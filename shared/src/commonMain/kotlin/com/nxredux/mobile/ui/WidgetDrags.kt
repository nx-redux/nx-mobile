package com.nxredux.mobile.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import com.nxredux.mobile.ui.nx.HOME_RING_OUT
import com.nxredux.mobile.widgets.PlacedWidget
import com.nxredux.mobile.widgets.WIDGET_MAX_ROWS
import com.nxredux.mobile.widgets.cellAt
import com.nxredux.mobile.widgets.columnsForDrag
import com.nxredux.mobile.widgets.flowWidgets
import com.nxredux.mobile.widgets.rowsForDrag
import com.nxredux.mobile.widgets.widgetSpanDp

/** How near the page's top or bottom a carried widget's finger scrolls it, and the most it scrolls a frame. */
private val AUTO_SCROLL_EDGE = 56.dp
private val AUTO_SCROLL_STEP = 12.dp

/** While a widget is carried ([drag]) near the top or bottom of the page, the page scrolls that way under the finger. */
@Composable
internal fun AutoScroll(drags: WidgetDrags, drag: WidgetDrag, scroll: ScrollState) {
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

/** What a touch drag in Edit pulls: the widget itself, its left or right edge (width) or its bottom edge (rows). */
internal enum class DragPart { BODY, LEFT, RIGHT, BOTTOM }

/**
 * A touch drag of widget [id], in the grid's space (px): [origin] and [start] its place and size when it was picked up,
 * [grab] the finger's place in it then, [shift] how far the finger has gone since (the page's own scrolling counted).
 * Kept apart from the widget's cell, so a reflow under the finger never moves what it holds. [over]: the widget the
 * carried one's centre was last over, so it takes a place once on entering a cell, not again while it stays.
 */
internal class WidgetDrag(val id: Int, val part: DragPart, val origin: Offset, val start: Size, val grab: Offset) {
    var shift by mutableStateOf(Offset.Zero)
    var over: Int? = id
}

/** The Widgets page's touch drags in Edit: the one under way ([now]), and each step of it sent to [state] as it snaps. */
internal class WidgetDrags(private val state: AppState) {
    var now by mutableStateOf<WidgetDrag?>(null)
        private set
    private var columns = 2
    private var pageW = 0f   // the flow's width inside the page inset, dp
    private var gridLeft = 0f   // the centred grid's left edge in it, dp
    private var density = 1f

    fun measure(columns: Int, pageW: Float, gridLeft: Float, density: Float) {
        this.columns = columns
        this.pageW = pageW
        this.gridLeft = gridLeft
        this.density = density
    }

    /** The page's widgets as they are now: a drag step can follow the last before the page draws it. */
    private fun items(): List<PlacedWidget> = (state.screen.value as? Screen.Widgets)?.items.orEmpty()

    fun start(id: Int, part: DragPart, grab: Offset) {
        val items = items()
        val at = items.indexOfFirst { it.id == id }
        if (at < 0 || pageW <= 0f) return
        val r = widgetBounds(flowWidgets(items, columns)[at])
        now = WidgetDrag(id, part, Offset(r.left.value, r.top.value) * density, Size(r.width.value, r.height.value) * density, grab)
    }

    fun by(delta: Offset) {
        val d = now ?: return
        d.shift += delta
        follow(d)
    }

    fun end(id: Int) { if (now?.id == id) now = null }

    /** The frame [d] draws, px: the dragged edge where the finger has it, between one cell and the page's edge, one and [WIDGET_MAX_ROWS] rows. */
    fun frame(d: WidgetDrag): Size = when (d.part) {
        DragPart.BODY -> d.start
        DragPart.LEFT, DragPart.RIGHT -> d.start.copy(width = sideDragged(d).coerceAtMost(sideRoom(d)).coerceAtLeast(cellsPx(1)))
        DragPart.BOTTOM -> d.start.copy(height = (d.start.height + d.shift.y).coerceIn(cellsPx(1), cellsPx(WIDGET_MAX_ROWS)))
    }

    /** Where [d]'s widget is drawn, px: carried with the finger, or with its fixed edge where it was (a left drag keeps the right). */
    fun place(d: WidgetDrag): Offset = when (d.part) {
        DragPart.BODY -> d.origin + d.shift
        DragPart.LEFT -> d.origin + Offset(d.start.width - frame(d).width, 0f)
        else -> d.origin
    }

    /**
     * A side drag's width from the fixed edge to the finger, px, and the room from that edge to the page's edge on the
     * dragged side: past the centred grid's edge, so the widest the grid holds from there is reached
     * ([columnsForDrag]).
     */
    private fun sideDragged(d: WidgetDrag) = d.start.width + if (d.part == DragPart.LEFT) -d.shift.x else d.shift.x
    private fun sideRoom(d: WidgetDrag) =
        if (d.part == DragPart.LEFT) d.origin.x + d.start.width + gridLeft * density else (pageW - gridLeft) * density - d.origin.x

    private fun cellsPx(cells: Int) = widgetSpanDp(cells) * density

    /** [d]'s widget at the size its frame is nearest, or carried into the place of the widget its centre enters. */
    private fun follow(d: WidgetDrag) {
        val items = items()
        val at = items.indexOfFirst { it.id == d.id }
        val w = items.getOrNull(at) ?: return run { now = null }
        val frame = frame(d)
        when (d.part) {
            DragPart.LEFT, DragPart.RIGHT -> state.resizeWidget(at, columnsForDrag(frame.width / density, columns), w.rows)
            DragPart.BOTTOM -> state.resizeWidget(at, w.columns, rowsForDrag(frame.height / density))
            DragPart.BODY -> {
                val centre = (d.origin + d.shift) / density + Offset(frame.width, frame.height) / (2 * density)
                val cells = flowWidgets(items, columns)
                val under = cellAt(cells, centre.x, centre.y)?.let { items[it].id }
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
internal fun Modifier.dragsOf(id: Int, part: DragPart, drags: WidgetDrags, enabled: () -> Boolean): Modifier = pointerInput(id, part) {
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
 * A long press over a live widget, seen before the widget's own view takes the touch, while [active]: [onLongPress],
 * and the rest of that touch kept from the view (it gets a cancel, so no click lands), a move past the touch slop
 * carrying the widget through [drags]. A finger lifted or moved first leaves the touch to the widget.
 */
internal fun Modifier.longPressOver(id: Int, active: () -> Boolean, onLongPress: () -> Unit, drags: WidgetDrags): Modifier = pointerInput(id) {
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
internal fun Modifier.keepsTaps(): Modifier = pointerInput(Unit) {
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
