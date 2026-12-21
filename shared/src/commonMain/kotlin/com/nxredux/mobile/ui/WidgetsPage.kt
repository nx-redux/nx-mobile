package com.nxredux.mobile.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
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
import com.nxredux.mobile.ui.nx.NxMenuEasing
import com.nxredux.mobile.ui.nx.NxOverlayExit
import com.nxredux.mobile.ui.nx.NxSettingPicker
import com.nxredux.mobile.ui.nx.NxTouchButtons
import com.nxredux.mobile.ui.nx.PageView
import com.nxredux.mobile.ui.nx.homeFrame
import com.nxredux.mobile.ui.nx.mainMenuBodyChrome
import com.nxredux.mobile.ui.nx.nxModalText
import com.nxredux.mobile.ui.nx.nxPageInset
import com.nxredux.mobile.ui.nx.overlayShown
import com.nxredux.mobile.ui.nx.nxScrollFade
import com.nxredux.mobile.ui.nx.tabSwipe
import com.nxredux.mobile.ui.nx.nxPress
import com.nxredux.mobile.widgets.PlacedWidget
import com.nxredux.mobile.widgets.WidgetHost
import com.nxredux.mobile.widgets.WidgetCell
import com.nxredux.mobile.widgets.flowWidgets
import com.nxredux.mobile.widgets.widgetColumns
import com.nxredux.mobile.widgets.widgetGridLeft
import com.nxredux.mobile.widgets.widgetOffsetDp
import com.nxredux.mobile.widgets.widgetSpanDp
import kotlin.math.roundToInt

/** Where [cell] is drawn in the grid's own space (its left edge at 0): its top-left cell's place, its size counting the gaps it spans. */
internal fun widgetBounds(cell: WidgetCell): DpRect {
    val left = widgetOffsetDp(cell.column)
    val top = widgetOffsetDp(cell.row)
    return DpRect(left.dp, top.dp, (left + widgetSpanDp(cell.span)).dp, (top + widgetSpanDp(cell.rows)).dp)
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
 * How far a side handle's touch target reaches past the widget's edge: within the narrowest page inset, so at the
 * page's edge the whole target is on screen and inside the flow's clip (its dot still centred on the edge).
 */
private val HANDLE_SIDE_OUT = 18.dp
private val REMOVE_TOUCH = 40.dp
private val REMOVE_DOT = 24.dp
/** A carried widget's lift: a shadow only, as a scale would scale the finger's moves with it. */
private val LIFT = 12.dp
/** A block's glide to a new cell when the flow changes under it. */
private const val REFLOW_MS = 200

/** How far from its cell a block is drawn, px: on its way there from [spot]; none while a drag places it ([held]). */
internal fun widgetGlideShift(spot: Offset, cell: Offset, held: Boolean): Offset = if (held) Offset.Zero else spot - cell

/** Edit's floating Add widget button: a touch button's size, and its gap above the hints row and the lowest widget. */
private val ADD_BUTTON = 56.dp
private val ADD_BUTTON_GAP = 12.dp
private const val EDIT_ENTER_MS = 150
private const val EDIT_EXIT_MS = 120
/** How far Edit's Add widget button rises into place as it fades in. */
private val ADD_RISE = 6.dp

/** Edit's fade when the page is first drawn: whole on a page that opens in Edit, so nothing fades in then. */
internal fun widgetEditFadeStart(editing: Boolean): Float = if (editing) 1f else 0f

/** A control's strength at Edit's fade [t] (0 to 1, linear in time): eased, where the veil under it fades plainly. */
internal fun widgetControlFade(t: Float): Float = NxMenuEasing.transform(t.coerceIn(0f, 1f))

/**
 * Edit as the page draws it: [drawn] the step shown, the last one while Edit fades out ([leaving]); [at] its
 * strength, 0 to 1 and linear in time, for whoever draws with it.
 */
@Stable
private class EditFade(val drawn: WidgetEdit?, val leaving: Boolean, val at: () -> Float)

/** [edit]'s [EditFade]: in over [EDIT_ENTER_MS], out over [EDIT_EXIT_MS] with the step it left kept drawn. */
@Composable
private fun rememberEditFade(edit: WidgetEdit?): EditFade {
    var kept by remember { mutableStateOf(edit) }
    val fade = remember { Animatable(widgetEditFadeStart(edit != null)) }
    LaunchedEffect(edit) { if (edit != null) kept = edit }
    LaunchedEffect(edit != null) {
        if (edit != null) fade.animateTo(1f, tween(EDIT_ENTER_MS, easing = LinearEasing))
        else if (kept != null) {
            fade.animateTo(0f, tween(EDIT_EXIT_MS, easing = LinearEasing))
            kept = null
        }
    }
    val shown = overlayShown(edit, kept)
    return remember(shown, fade) { EditFade(shown?.first, shown?.second == true) { fade.value } }
}

/**
 * The main menu's Widgets page ([Screen.Widgets]): no top row, the widgets ([WidgetFlow]) taking its room, a sideways
 * swipe moving between the tabs on them (not in Edit), Edit's Add widget button and menu, and the bottom row's hints.
 * Edit's veil and controls fade in and out with it ([EditFade]).
 */
@Composable
internal fun WidgetsPage(state: AppState, s: Screen.Widgets, selection: State<ListSelection>) {
    val shown = LocalLauncherChrome.current
    val chrome = remember(shown) { mainMenuBodyChrome(shown) }
    CompositionLocalProvider(LocalLauncherChrome provides chrome, LocalFooterMode provides FooterMode.BUTTONS) {
        val editFade = rememberEditFade(s.edit)
        val showHints = widgetsPageHasHintsRow(state.widgetsLocked, s.items.size) && menuRowHintsShown(shown.buttonHints, shown.noBar, s)
        val barRoom = if (showHints) menuBarHeight() else 0.dp   // none reserved where no hints are drawn
        Box(Modifier.fillMaxSize().tabSwipe(pagedTabs(s) != null && s.edit == null, state::swipeTab)) {
            WidgetFlow(
                state, s, selection, editFade,
                Modifier.fillMaxSize().padding(top = menuEdge(), bottom = menuEdge() + barRoom),
            )
            MenuHintsRow(
                state::onButton, showHints = showHints,
                modifier = Modifier.align(Alignment.BottomStart).padding(bottom = menuEdge()), alone = true,
            ) {
                val at = selection.value.index   // A's hint follows the ring's widget
                remember(s, at) { state.widgetHints(s) }
            }
            if (editFade.drawn != null) AddWidgetButton(
                if (editFade.leaving) null else state::tapAddWidget, editFade.at,
                Modifier.align(Alignment.BottomEnd).padding(end = nxPageInset().end, bottom = menuEdge() + barRoom + ADD_BUTTON_GAP),
            )
            NxOverlayExit(s.edit as? WidgetEdit.Menu) { m ->
                NxSettingPicker("Widget", WIDGET_MENU, current = -1, cursor = m.item, onPick = state::pickWidgetMenuItem, onDismiss = state::widgetEditDone)
            }
        }
    }
}

/**
 * The widgets where [flowWidgets] flows them (the pad's own blocks) on a grid of fixed cells centred inside the page
 * inset, as many columns as fit ([widgetColumns]), scrolling under the standard fade. The page draws live widgets
 * wherever it is composed, a neighbour of the tab showing too, so a swipe uncovers them built ([TabPager] keeps one
 * composition of it, so each widget has one view). The selected widget wears the ring, kept in view; outside Edit only
 * it takes touches ([widgetTakesTouches]) and a tap off the widgets leaves none selected. A long press anywhere enters
 * Edit (locked, nothing: the touch is the widget's); in Edit a tap off the widgets ends the step it is in, and a long
 * press does nothing. Nothing to show: the Add widget button (in Edit, the floating one). A widget being dragged
 * ([WidgetDrags]) is drawn where the drag has it, above the others, the rest gliding to their cells under it; let go,
 * it settles into its own.
 */
@Composable
private fun WidgetFlow(state: AppState, s: Screen.Widgets, selection: State<ListSelection>, fade: EditFade, modifier: Modifier) {
    val editing = s.edit != null
    val inEdit by rememberUpdatedState(editing)
    val locked = state.widgetsLocked   // read again as the page recomposes on its way back from Layouts
    val page = modifier.pointerInput(state, locked) {
        detectTapGestures(onTap = { state.widgetEditDone() }, onLongPress = if (locked) null else { _ -> if (!inEdit) state.longPressWidget(null) })
    }
    BoxWithConstraints(page) {
        val showing = LocalPageView.current == PageView.SHOWING
        val inset = nxPageInset()
        val flowW = (maxWidth - inset.start - inset.end).value
        val columns = widgetColumns(flowW)
        val gridLeft = widgetGridLeft(flowW, columns)
        LaunchedEffect(columns, showing) { if (showing) state.onWidgetColumns(columns) }
        val cells = remember(s.items, columns) { flowWidgets(s.items, columns) }
        if (cells.isEmpty()) {
            WidgetsEmpty(state::onButton, button = !editing)
            return@BoxWithConstraints
        }
        val host = state.widgetHost
        val scroll = rememberScrollState()
        val density = LocalDensity.current.density
        val scope = rememberCoroutineScope()
        val drags = remember(state) { WidgetDrags(state, scope) }
        SideEffect { drags.measure(columns, flowW, gridLeft, density) }
        val dragged = drags.now
        dragged?.let { AutoScroll(drags, it, scroll) }
        val ids = cells.map { s.items[it.index].id }
        val rects = remember(cells) { cells.map(::widgetBounds) }
        Layout(
            content = {
                cells.forEachIndexed { i, c ->
                    key(ids[i]) {
                        val lit by remember(c.index, showing) { derivedStateOf { showing && selection.value.index == c.index } }
                        val open by remember(c.index, showing, s.edit) { derivedStateOf { showing && widgetTakesTouches(s.edit, selection.value.index, c.index) } }
                        WidgetBlock(state, host, s.items[c.index], c.index, rects[i], lit, open, s.edit, fade.drawn, fade.at, showing, drags, drags.partOf(ids[i]), columns)
                    }
                }
            },
            modifier = Modifier.fillMaxSize().nxScrollFade(scroll).verticalScroll(scroll)
                .padding(start = inset.start, end = inset.end, top = HOME_RING_OUT.dp, bottom = HOME_RING_OUT.dp),   // the ring's room
        ) { measurables, constraints ->
            val left = gridLeft.dp.roundToPx()
            val placeables = measurables.mapIndexed { i, m ->
                val frame = drags.frameOf(ids[i])
                m.measure(
                    if (frame != null) Constraints.fixed(frame.width.roundToInt(), frame.height.roundToInt())
                    else Constraints.fixed(rects[i].width.roundToPx(), rects[i].height.roundToPx()),
                )
            }
            // At least the page's height: a shorter flow would be centred in its minimum. In Edit, room below the lowest widget
            // for its bottom handle's outer half, which the flow's clip would cut, and to scroll both clear of the Add button.
            val editRoom = if (editing) (HANDLE_TOUCH / 2 + ADD_BUTTON_GAP + ADD_BUTTON).roundToPx() else 0
            layout(constraints.maxWidth, maxOf(rects.maxOf { it.bottom }.roundToPx() + editRoom, constraints.minHeight)) {
                placeables.forEachIndexed { i, p ->
                    val at = drags.placeOf(ids[i])
                    if (at != null) p.place(left + at.x.roundToInt(), at.y.roundToInt(), zIndex = 1f)
                    else p.place(left + rects[i].left.roundToPx(), rects[i].top.roundToPx())
                }
            }
        }
    }
}

/**
 * The flow's cell [index] at [bounds]: widget [item] live through [host]. [lit]: Home Grid's ring on it, scrolled clear
 * of the fades. Out of Edit the selected widget ([open]) takes its own taps and drags, the others lie under a clear
 * layer whose tap selects them (a drag still scrolls or turns the page); a long press on any selects it in Edit (the
 * same touch dragging it on). In Edit ([edit]) each is dimmed under a veil that takes its taps (selecting it) and,
 * selected, its drags (moving it). The selected widget wears its resize handles and remove button
 * ([WidgetEdit.Handles]), or the handles as marks in the pad's Move and Size. The veil and these are drawn for
 * [drawnEdit] at [editFade]'s strength, which outlasts [edit] by Edit's fade out: they take nothing then. [held]: what
 * a drag of it pulls, or pulled until it has settled in its cell; the frame then takes the size the drag gives while
 * the widget keeps its own. Its cell changed under it, it glides there from where it was drawn; on a new [grid] (the
 * column count) it starts in place. A neighbour page's cell ([showing] false) takes nothing.
 */
@Composable
private fun WidgetBlock(
    state: AppState, host: WidgetHost?, item: PlacedWidget, index: Int, bounds: DpRect, lit: Boolean, open: Boolean,
    edit: WidgetEdit?, drawnEdit: WidgetEdit?, editFade: () -> Float, showing: Boolean, drags: WidgetDrags, held: DragPart?,
    grid: Int,
) {
    val colors = LocalNxColors.current
    val veil = colors.background
    val inView = remember { BringIntoViewRequester() }
    val density = LocalDensity.current
    val cell = remember(bounds, density) { with(density) { Offset(bounds.left.toPx(), bounds.top.toPx()) } }
    val spot = remember(grid, density) { Animatable(cell, Offset.VectorConverter) }
    LaunchedEffect(spot, cell, held != null) {
        // Out of its cell the drag places it: the glide waits at the cell for it.
        if (held != null) spot.snapTo(cell) else spot.animateTo(cell, tween(REFLOW_MS, easing = NxMenuEasing))
    }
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
    // The layout's box sits at the cell, which is what the page scrolls into view; the block in it is drawn on its way there.
    Box(Modifier.zIndex(if (lit && edit != null) 1f else 0f).bringIntoViewRequester(inView)) {
        Box(
            Modifier.fillMaxSize()
                .graphicsLayer {
                    val shift = widgetGlideShift(spot.value, cell, held != null)
                    translationX = shift.x
                    translationY = shift.y
                }
                .homeFrame(lit, WIDGET_CORNER, bare = edit == null)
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
                host?.Widget(item.id, bounds.width.value, bounds.height.value, Modifier.fillMaxSize().clip(WIDGET_SHAPE))
                // Drawn apart from its touches: the veil fades out after Edit has ended, and takes nothing then.
                if (drawnEdit != null) Box(
                    Modifier.fillMaxSize().clip(WIDGET_SHAPE).drawBehind { drawRect(veil.copy(alpha = EDIT_DIM * editFade())) },   // role: Edit's veil
                )
                if (edit != null) Box(
                    Modifier.fillMaxSize()
                        .dragsOf(id, DragPart.BODY, drags) { selected }
                        .pointerInput(id) { detectTapGestures { tap() } },
                )
                else if (showing && !open) Box(Modifier.fillMaxSize().pointerInput(id) { detectTapGestures { tap() } })
            }
            if (!lit || !showing) return@Box
            val fading = Modifier.graphicsLayer { alpha = widgetControlFade(editFade()) }
            when (drawnEdit) {
                WidgetEdit.Handles -> {
                    // Drawn only once Edit has ended: a handle fading out pulls nothing.
                    HANDLES.forEach { part -> EditHandle(part, if (edit != null) fading.dragsOf(id, part, drags) { selected } else fading) }
                    RemoveButton(fading, if (edit != null) ({ state.removeWidget(at) }) else null)
                }
                WidgetEdit.Move, WidgetEdit.Size -> {
                    HANDLES.forEach { part -> EditHandle(part, fading) }
                }
                else -> Unit
            }
        }
    }
}

/** The parts a selected widget's handles pull, in drawing order. */
private val HANDLES = listOf(DragPart.LEFT, DragPart.RIGHT, DragPart.BOTTOM)

/**
 * The resize handle pulling [part] of the selected widget's frame: a small dot centred on that edge, in a touch target
 * ([HANDLE_TOUCH]) reaching past it, [modifier] dragging it. The block isn't clipped, so the outer half takes touches
 * too.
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

/** The selected widget's remove button: a round ✕ in its top-right corner, clear of every handle's reach even on a one-row widget. [onTap] null: drawn only. */
@Composable
private fun BoxScope.RemoveButton(modifier: Modifier, onTap: (() -> Unit)?) {
    val colors = LocalNxColors.current
    Box(
        Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-8).dp).then(modifier).size(REMOVE_TOUCH)
            .then(if (onTap != null) Modifier.nxPress(onTap) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(REMOVE_DOT).clip(CircleShape).background(colors.accent), contentAlignment = Alignment.Center) {
            Text("✕", color = colors.onAccent, fontFamily = LocalNxFont.current, fontSize = nxModalText(), maxLines = 1)
        }
    }
}

/** Edit's Add widget button: a round `+` in the accent, floating over the flow, fading and rising in with Edit ([fade]); [onTap] null: drawn only. */
@Composable
private fun AddWidgetButton(onTap: (() -> Unit)?, fade: () -> Float, modifier: Modifier) {
    val colors = LocalNxColors.current
    val rise = with(LocalDensity.current) { ADD_RISE.toPx() }
    Box(
        modifier.size(ADD_BUTTON)
            .graphicsLayer {
                val shown = widgetControlFade(fade())
                alpha = shown
                translationY = (1f - shown) * rise
            }
            .clip(CircleShape).then(if (onTap != null) Modifier.nxPress(onTap) else Modifier).background(colors.accent),
        contentAlignment = Alignment.Center,
    ) {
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
