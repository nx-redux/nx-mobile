package com.nxredux.mobile.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import com.nxredux.mobile.ui.nx.HOME_RING_OUT
import com.nxredux.mobile.ui.nx.NxMenuEasing
import com.nxredux.mobile.ui.nx.swipeSettleVelocity
import com.nxredux.mobile.widgets.PlacedWidget
import com.nxredux.mobile.widgets.WIDGET_MAX_ROWS
import com.nxredux.mobile.widgets.cellAt
import com.nxredux.mobile.widgets.columnsForDrag
import com.nxredux.mobile.widgets.flowWidgets
import com.nxredux.mobile.widgets.rowsForDrag
import com.nxredux.mobile.widgets.widgetSpanDp
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** How near the page's top or bottom a carried widget's finger scrolls it, and the most it scrolls a frame. */
private val AUTO_SCROLL_EDGE = 56.dp
private val AUTO_SCROLL_STEP = 12.dp

/** The drop spring's frequency (rad/s): the square root of its stiffness ([Spring.StiffnessMediumLow], 400). */
private const val DROP_OMEGA = 20f
private val DROP_SPRING = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow, visibilityThreshold = Offset(1f, 1f))
private const val RESIZE_SETTLE_MS = 160

/** Whether a release at [from] × [fromSize] has anywhere to go: not within half a pixel of its cell ([to] × [toSize]). */
internal fun widgetSettles(from: Offset, fromSize: Size, to: Offset, toSize: Size): Boolean =
    (from - to).getDistance() > 0.5f || abs(fromSize.width - toSize.width) > 0.5f || abs(fromSize.height - toSize.height) > 0.5f

/**
 * The speed (px/s) a carried widget's settle from [from] to [to] starts with: the finger's, each axis held so the
 * spring cannot pass the cell ([swipeSettleVelocity]).
 */
internal fun widgetDropVelocity(from: Offset, to: Offset, velocity: Offset): Offset =
    Offset(swipeSettleVelocity(from.x, to.x, velocity.x, DROP_OMEGA), swipeSettleVelocity(from.y, to.y, velocity.y, DROP_OMEGA))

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
 * [finger] and [speed]: the finger's own travel and speed, the page's scrolling left out, for the settle a release
 * starts.
 */
internal class WidgetDrag(val id: Int, val part: DragPart, val origin: Offset, val start: Size, val grab: Offset) {
    var shift by mutableStateOf(Offset.Zero)
    var over: Int? = id
    var finger = Offset.Zero
    val speed = VelocityTracker()
}

/**
 * Widget [id] after a finger let go of its [part]: on its way from the place and size the finger gave it ([from],
 * [fromSize]) to its cell's ([to], [toSize]), px in the grid's space. A carried widget travels on a spring ([spot]);
 * a resized frame eases along [sized], 0 to 1.
 */
internal class WidgetRest(val id: Int, val part: DragPart, val from: Offset, val fromSize: Size, val to: Offset, val toSize: Size) {
    val spot = Animatable(from, Offset.VectorConverter)
    val sized = Animatable(0f)
    var job: Job? = null
    val place: Offset get() = if (part == DragPart.BODY) spot.value else lerp(from, to, sized.value)
    val size: Size get() = if (part == DragPart.BODY) toSize else lerp(fromSize, toSize, sized.value)
}

/**
 * The Widgets page's touch drags in Edit: the one under way ([now]), and each step of it sent to [state] as it snaps.
 * A release hands the widget to [rest], which takes it to its cell.
 */
internal class WidgetDrags(private val state: AppState, private val scope: CoroutineScope) {
    var now by mutableStateOf<WidgetDrag?>(null)
        private set
    /** The widget on its way to its cell after a release; null once it is there. */
    var rest by mutableStateOf<WidgetRest?>(null)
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
        // A carried widget caught again before it has landed is taken from where it is.
        val caught = rest?.takeIf { it.id == id && it.part == DragPart.BODY }?.place
        rest?.job?.cancel()
        rest = null
        now = WidgetDrag(id, part, caught ?: (Offset(r.left.value, r.top.value) * density), Size(r.width.value, r.height.value) * density, grab)
    }

    /** [delta] more of the drag. [uptimeMillis]: when the finger made it; null when the page scrolled under a still finger. */
    fun by(delta: Offset, uptimeMillis: Long? = null) {
        val d = now ?: return
        d.shift += delta
        if (uptimeMillis != null) {
            d.finger += delta
            d.speed.addPosition(uptimeMillis, d.finger)
        }
        follow(d)
    }

    fun end(id: Int) {
        val d = now?.takeIf { it.id == id } ?: return
        now = null
        settle(d)
    }

    /** [d] let go: its widget goes from where the finger had it to its cell, a carried one at the finger's speed. */
    private fun settle(d: WidgetDrag) {
        val items = items()
        val at = items.indexOfFirst { it.id == d.id }
        if (at < 0 || pageW <= 0f) return
        val r = widgetBounds(flowWidgets(items, columns)[at])
        val to = Offset(r.left.value, r.top.value) * density
        val toSize = Size(r.width.value, r.height.value) * density
        val from = place(d)
        val fromSize = frame(d)
        if (!widgetSettles(from, fromSize, to, toSize)) return
        val landing = WidgetRest(d.id, d.part, from, fromSize, to, toSize)
        rest = landing
        landing.job = scope.launch {
            try {
                if (d.part == DragPart.BODY) {
                    val speed = d.speed.calculateVelocity()
                    landing.spot.animateTo(to, DROP_SPRING, widgetDropVelocity(from, to, Offset(speed.x, speed.y)))
                } else landing.sized.animateTo(1f, tween(RESIZE_SETTLE_MS, easing = NxMenuEasing))
            } finally {
                if (rest === landing) rest = null
            }
        }
    }

    /** What holds widget [id] out of its cell, a finger or the settle after one: the part it has; null in its cell. */
    fun partOf(id: Int): DragPart? = now?.takeIf { it.id == id }?.part ?: rest?.takeIf { it.id == id }?.part

    /** Widget [id]'s frame while it is out of its cell, px; null in it. */
    fun frameOf(id: Int): Size? = now?.takeIf { it.id == id }?.let(::frame) ?: rest?.takeIf { it.id == id }?.size

    /** Widget [id]'s place while it is out of its cell, px; null in it. */
    fun placeOf(id: Int): Offset? = now?.takeIf { it.id == id }?.let(::place) ?: rest?.takeIf { it.id == id }?.place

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
            drags.by(slop.position - down.position, slop.uptimeMillis)
            drag(slop.id) { change -> drags.by(change.positionChange(), change.uptimeMillis); change.consume() }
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
                    if (carrying) drags.by(step, change.uptimeMillis)
                    else {
                        moved += step
                        if (moved.getDistance() > viewConfiguration.touchSlop) {
                            carrying = true
                            drags.start(id, DragPart.BODY, down.position)
                            drags.by(moved, change.uptimeMillis)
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
