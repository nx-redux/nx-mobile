package com.nxredux.mobile.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import com.nxredux.mobile.kids.KidsMode
import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.ui.nx.FooterAction
import com.nxredux.mobile.ui.nx.FooterMode
import com.nxredux.mobile.ui.nx.HOME_RING_OUT
import com.nxredux.mobile.ui.nx.ListSelection
import com.nxredux.mobile.ui.nx.LocalFooterMode
import com.nxredux.mobile.ui.nx.LocalHasTouchscreen
import com.nxredux.mobile.ui.nx.LocalLauncherChrome
import com.nxredux.mobile.ui.nx.LocalNxColors
import com.nxredux.mobile.ui.nx.LocalNxFont
import com.nxredux.mobile.ui.nx.LocalPageView
import com.nxredux.mobile.ui.nx.LocalTopRow
import com.nxredux.mobile.ui.nx.NX_SCROLL_FADE
import com.nxredux.mobile.ui.nx.NxButton
import com.nxredux.mobile.ui.nx.NxSettingPicker
import com.nxredux.mobile.ui.nx.NxTopIcons
import com.nxredux.mobile.ui.nx.NxTouchButtons
import com.nxredux.mobile.ui.nx.PageView
import com.nxredux.mobile.ui.nx.TOP_ICON_INSET
import com.nxredux.mobile.ui.nx.homeFrame
import com.nxredux.mobile.ui.nx.launcherTopActions
import com.nxredux.mobile.ui.nx.mainMenuBodyChrome
import com.nxredux.mobile.ui.nx.nxModalText
import com.nxredux.mobile.ui.nx.nxPageInset
import com.nxredux.mobile.ui.nx.nxScrollFade
import com.nxredux.mobile.ui.nx.pageFixed
import com.nxredux.mobile.ui.nx.tabSwipe
import com.nxredux.mobile.widgets.PlacedWidget
import com.nxredux.mobile.widgets.WidgetHost
import com.nxredux.mobile.widgets.WidgetCell
import com.nxredux.mobile.widgets.widgetColumns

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
private val EDIT_ARROW = 36.dp
/** The Add tile's key beside the widgets' ids, which are never negative. */
private const val ADD_TILE_KEY = -1

/**
 * The main menu's Widgets page ([Screen.Widgets]): the tab row (no word of its own, none lit; with the tab words off
 * its name alone, [pageWords]) and the touch icons, the widgets ([WidgetFlow]) a sideways swipe moves between the tabs
 * on (not in Edit, nor under the hidden-tab menu), Edit's menu, and the bottom row's hints.
 */
@Composable
internal fun WidgetsPage(state: AppState, s: Screen.Widgets, selection: State<ListSelection>) {
    val shown = LocalLauncherChrome.current
    val chrome = remember(shown) { mainMenuBodyChrome(shown) }
    // A pad to move the ring with (a controller or the skin's), read before the body's own footer mode below.
    val pad = LocalFooterMode.current == FooterMode.HINTS
    val touchscreen = LocalHasTouchscreen.current
    val layoutOnly = topIconsLayoutOnly(smallScreen(), heldUpright())
    val onKidsLock = state::kidsParentPressed.takeIf { state.kidsModeState.collectAsState().value is KidsMode.Open }
    // No Search icon: START searches from the game tabs only. Without a touchscreen only the Kids Parent icon, as every tab's.
    val topIcons = if (touchscreen) launcherTopActions(state::onButton, canSearch = false, onKidsLock = onKidsLock, layoutOnly = layoutOnly, toggles = shown.toggles)
        else launcherTopActions(state::onButton, canSearch = false, recent = false, onKidsLock = onKidsLock)
    val bar = s.tabBar
    val tabWords = shown.toggles.tabWords
    val words = remember(bar, tabWords) { pageWords(tabBarWords(bar.categories, bar.index), MenuCategory.WIDGETS.label.uppercase(), bar.index, tabWords) }
    val title = tabBarTitle(bar)
    val topRow = shown.toggles.topRowShown(
        words = title != null || tabWords || shown.toggles.tabName,
        touchscreen = touchscreen, small = layoutOnly, kidsLock = onKidsLock != null, details = false,
    )
    CompositionLocalProvider(LocalLauncherChrome provides chrome, LocalFooterMode provides FooterMode.BUTTONS, LocalTopRow provides topRow) {
        Box(Modifier.fillMaxSize().tabSwipe(pagedTabs(s) != null && s.edit == null && s.menu == null, state::swipeTab)) {
            WidgetFlow(
                state, s, selection, ring = pad || s.edit != null,
                Modifier.fillMaxSize().padding(top = menuEdge() + menuTopRowRoom(), bottom = menuEdge() + menuBarHeight()),
            )
            MenuHintsRow(
                state::onButton, showHints = menuRowHintsShown(shown.buttonHints, shown.noBar, s),
                modifier = Modifier.align(Alignment.BottomStart).padding(bottom = menuEdge()), alone = true,
            ) {
                val at = selection.value.index   // A's hint follows the ring's widget
                remember(s, at) { state.widgetHints(s) }
            }
            MenuTopRow(words.labels, words.selected, { state.selectTab(words.tabOf(it)) }, title, state::openTabMenu.takeIf { bar.hidden.isNotEmpty() }, topIcons.size)
            NxTopIcons(
                topIcons,
                Modifier.align(Alignment.TopEnd).pageFixed()
                    .offset(y = -menuTopLift()).padding(top = MENU_ICONS_TOP).height(MENU_ICONS_ROW).padding(end = nxPageInset().end - TOP_ICON_INSET),
            )
            (s.edit as? WidgetEdit.Menu)?.let { m ->
                NxSettingPicker("Widget", WIDGET_MENU, current = -1, cursor = m.item, onPick = state::pickWidgetMenuItem, onDismiss = { state.editWidget(WidgetAction.DONE) })
            }
        }
    }
}

/**
 * The widgets where [widgetPageCells] flows them (the pad's own blocks), on the page inset, scrolling under the standard
 * fade. Only the page showing draws live widgets; a neighbour draws plain cards in their cells, so each widget has one
 * view. [ring]: the selection's ring shows, its widget kept in view. A long press anywhere enters Edit; in Edit a tap
 * off the widgets ends the step it is in, and a long press does nothing. Nothing to show: the Add widget button.
 */
@Composable
private fun WidgetFlow(state: AppState, s: Screen.Widgets, selection: State<ListSelection>, ring: Boolean, modifier: Modifier) {
    val editing = s.edit != null
    val inEdit by rememberUpdatedState(editing)
    val page = modifier.pointerInput(state) {
        detectTapGestures(onTap = { if (inEdit) state.editWidget(WidgetAction.DONE) }, onLongPress = { if (!inEdit) state.longPressWidget(null) })
    }
    BoxWithConstraints(page) {
        val showing = LocalPageView.current == PageView.SHOWING
        val inset = nxPageInset()
        val columns = widgetColumns(maxWidth.value)
        val cellW = widgetCellWidth((maxWidth - inset.start - inset.end).value, columns)
        LaunchedEffect(columns, cellW, showing) { if (showing) state.onWidgetColumns(columns, cellW) }
        val cells = remember(s.items, columns, editing) { widgetPageCells(s.items, columns, editing) }
        if (cells.isEmpty()) {
            WidgetsEmpty(state::onButton)
            return@BoxWithConstraints
        }
        val host = state.widgetHost.takeIf { showing }
        val lights = ring && showing
        val scroll = rememberScrollState()
        Layout(
            content = {
                cells.forEach { c ->
                    val item = s.items.getOrNull(c.index)
                    key(item?.id ?: ADD_TILE_KEY) {
                        val lit by remember(c.index, lights) { derivedStateOf { lights && selection.value.index == c.index } }
                        WidgetBlock(state, host, item, c.index, widgetBounds(c, cellW), lit, s.edit, showing)
                    }
                }
            },
            modifier = Modifier.fillMaxSize().nxScrollFade(scroll).verticalScroll(scroll)
                .padding(start = inset.start, end = inset.end, top = HOME_RING_OUT.dp, bottom = HOME_RING_OUT.dp),   // the ring's room
        ) { measurables, constraints ->
            val rects = cells.map { widgetBounds(it, cellW) }
            val placeables = measurables.mapIndexed { i, m -> m.measure(Constraints.fixed(rects[i].width.roundToPx(), rects[i].height.roundToPx())) }
            // At least the page's height: a shorter flow is centred in its minimum, so the cells would move with the Add tile.
            layout(constraints.maxWidth, maxOf(rects.maxOf { it.bottom }.roundToPx(), constraints.minHeight)) {
                placeables.forEachIndexed { i, p -> p.place(rects[i].left.roundToPx(), rects[i].top.roundToPx()) }
            }
        }
    }
}

/**
 * The flow's cell [index] at [bounds]: widget [item] live through [host] (a plain card without one), or the Add tile
 * (null). [lit]: Home Grid's ring on it, scrolled clear of the fades. Out of Edit the widget takes its own taps and drags,
 * a long press entering Edit; in Edit ([edit]) it is dimmed under a veil that takes its taps (Browse: its menu; a later
 * step: done), the ring's widget wearing Move's or Size's arrows. A neighbour page's cell ([showing] false) takes nothing.
 */
@Composable
private fun WidgetBlock(state: AppState, host: WidgetHost?, item: PlacedWidget?, index: Int, bounds: DpRect, lit: Boolean, edit: WidgetEdit?, showing: Boolean) {
    val colors = LocalNxColors.current
    val inView = remember { BringIntoViewRequester() }
    val density = LocalDensity.current
    LaunchedEffect(lit, bounds) {
        if (!lit) return@LaunchedEffect
        with(density) {
            val m = (NX_SCROLL_FADE + HOME_RING_OUT.dp).toPx()
            inView.bringIntoView(Rect(-m, -m, bounds.width.toPx() + m, bounds.height.toPx() + m))
        }
    }
    val step by rememberUpdatedState(edit)
    val tap = { if (step == WidgetEdit.Browse) state.tapWidget(index) else state.editWidget(WidgetAction.DONE) }
    Box(
        Modifier.bringIntoViewRequester(inView).homeFrame(lit, WIDGET_CORNER, bare = edit == null)
            .then(if (showing && item != null && edit == null) Modifier.longPressOver(index, state::longPressWidget) else Modifier),
    ) {
        when {
            item == null -> AddTile(Modifier.fillMaxSize().clickable(enabled = showing, onClick = tap))
            host != null -> host.Widget(item.id, bounds.width.value, bounds.height.value, Modifier.fillMaxSize().clip(WIDGET_SHAPE))
            else -> Box(Modifier.fillMaxSize().clip(WIDGET_SHAPE).background(colors.pictureGround))
        }
        if (edit == null || item == null) return@Box
        Box(
            Modifier.fillMaxSize().clip(WIDGET_SHAPE).background(colors.background.copy(alpha = EDIT_DIM))   // role: Edit's veil
                .pointerInput(index) { detectTapGestures { tap() } },
        ) {
            if (!lit) return@Box
            when (edit) {
                WidgetEdit.Move -> {
                    EditArrow("◀", Alignment.CenterStart) { state.editWidget(WidgetAction.MOVE_EARLIER) }
                    EditArrow("▶", Alignment.CenterEnd) { state.editWidget(WidgetAction.MOVE_LATER) }
                }
                WidgetEdit.Size -> {
                    EditArrow("◀", Alignment.CenterStart) { state.editWidget(WidgetAction.NARROWER) }
                    EditArrow("▶", Alignment.CenterEnd) { state.editWidget(WidgetAction.WIDER) }
                    EditArrow("▲", Alignment.TopCenter) { state.editWidget(WidgetAction.SHORTER) }
                    EditArrow("▼", Alignment.BottomCenter) { state.editWidget(WidgetAction.TALLER) }
                }
                else -> Unit
            }
        }
    }
}

/**
 * A long press over a live widget, seen before the widget's own view takes the touch: [onLongPress] with [index], and the
 * rest of that touch kept from the view (it gets a cancel, so no click lands). A finger lifted or moved first leaves the
 * touch to the widget.
 */
private fun Modifier.longPressOver(index: Int, onLongPress: (Int) -> Unit): Modifier = pointerInput(index) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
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
        onLongPress(index)
        do {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            event.changes.forEach { it.consume() }
        } while (event.changes.any { it.pressed })
    }
}

/** Edit's Add tile: a card the size of a one-row Half widget. */
@Composable
private fun AddTile(modifier: Modifier) {
    val colors = LocalNxColors.current
    Box(modifier.clip(WIDGET_SHAPE).background(colors.pictureGround), contentAlignment = Alignment.Center) {
        Text("+ Add widget", color = colors.listText, fontFamily = LocalNxFont.current, fontWeight = FontWeight.SemiBold, fontSize = nxModalText(), maxLines = 1)
    }
}

/** One of Move's or Size's touch arrows on the ring's widget, at [at] in it. */
@Composable
private fun BoxScope.EditArrow(glyph: String, at: Alignment, onTap: () -> Unit) {
    val colors = LocalNxColors.current
    Box(
        Modifier.align(at).padding(4.dp).size(EDIT_ARROW).clip(CircleShape).background(colors.accent).clickable(onClick = onTap),
        contentAlignment = Alignment.Center,
    ) {
        Text(glyph, color = colors.onAccent, fontFamily = LocalNxFont.current, fontSize = nxModalText(), maxLines = 1)
    }
}

/** No widgets: the Add widget button (A's, so a tap and the pad do the same) over one line saying where widgets come from. */
@Composable
private fun WidgetsEmpty(onButton: (NxButton) -> Unit) {
    val colors = LocalNxColors.current
    Column(Modifier.fillMaxSize().padding(horizontal = 32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        NxTouchButtons(listOf(FooterAction(NxButton.A, "Add widget", primary = true)), onButton)
        Spacer(Modifier.height(12.dp))
        Text(
            "Add widgets from the apps installed on this device.",
            color = colors.hint, fontFamily = LocalNxFont.current, fontSize = nxModalText(), textAlign = TextAlign.Center,
        )
    }
}
