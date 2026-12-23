package com.nxredux.mobile.ui.components

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.first

/** The scroll that brings a list's highlighted row into view ([nxKeepInViewScroll]). */
internal sealed interface NxKeepInView {
    data object None : NxKeepInView
    /** Scroll by [px] (the row is partly on screen). */
    data class By(val px: Int) : NxKeepInView
    /** Jump to [index] at [offset] (negative: the row lands that far below the top). */
    data class ToItem(val index: Int, val offset: Int) : NxKeepInView
    /** Scroll by [px], its fraction kept (a grid placed in float px). [atOnce]: never animated (a jump of over a screen). */
    data class Px(val px: Float, val atOnce: Boolean) : NxKeepInView
}

/**
 * The smallest scroll that brings row [selected] fully into view: by its overflow when it is partly visible ([itemOffset]
 * and [itemSize], null when off screen), else a jump that lands it on the last line when it lies past [lastVisible] (one
 * [rowHeight] above the viewport's end) or on the top line when before it.
 */
internal fun nxKeepInViewScroll(
    selected: Int, itemOffset: Int?, itemSize: Int, viewportStart: Int, viewportEnd: Int, lastVisible: Int, rowHeight: Int,
): NxKeepInView {
    if (itemOffset != null) {
        val overflowBottom = itemOffset + itemSize - viewportEnd
        val overflowTop = viewportStart - itemOffset
        return when {
            overflowBottom > 0 -> NxKeepInView.By(overflowBottom)
            overflowTop > 0 -> NxKeepInView.By(-overflowTop)
            else -> NxKeepInView.None
        }
    }
    return if (selected > lastVisible) NxKeepInView.ToItem(selected, -(viewportEnd - viewportStart - rowHeight))
    else NxKeepInView.ToItem(selected, 0)
}

/**
 * [nxKeepInViewScroll] with [margin] rows kept in view past row [selected] on both sides (clamped to the list's [count]
 * rows), so it never rests on the line under a scroll fade while more is that way: the row [margin] below is brought in
 * first, else the row [margin] above. [offsetOf]: a row's offset when it is on screen, null when not; [lastVisible]: the
 * last row on screen.
 */
internal fun nxKeepInViewMargin(
    selected: Int, margin: Int, count: Int, offsetOf: (Int) -> Int?, itemSize: Int, viewportStart: Int, viewportEnd: Int,
    lastVisible: Int, rowHeight: Int,
): NxKeepInView {
    val below = minOf(count - 1, selected + margin)
    val above = maxOf(0, selected - margin)
    val down = nxKeepInViewScroll(below, offsetOf(below), itemSize, viewportStart, viewportEnd, lastVisible, rowHeight)
    if (down is NxKeepInView.By && down.px > 0 || down is NxKeepInView.ToItem && below > lastVisible) return down
    val up = nxKeepInViewScroll(above, offsetOf(above), itemSize, viewportStart, viewportEnd, lastVisible, rowHeight)
    return if (up is NxKeepInView.By && up.px < 0 || up is NxKeepInView.ToItem) up else NxKeepInView.None
}

/**
 * The px kept in view above and below a selected row [itemSize] tall, under a scroll fade [fade] tall: on each side the
 * neighbouring row's laid-out height ([before], [after]) where it is taller than the fade, else the fade. So the
 * selection never rests under the fade and the next row that way shows whole (its far end under the fade). No
 * neighbour (null): 0, the list's end, where no fade shows. When both don't fit the [viewport] around the row, the
 * smaller side keeps its room up to half of what is free and the larger takes the rest.
 */
internal fun nxKeepRoom(itemSize: Int, before: Int?, after: Int?, fade: Int, viewport: Int): Pair<Int, Int> {
    val b = before?.let { maxOf(fade, it) } ?: 0
    val a = after?.let { maxOf(fade, it) } ?: 0
    val free = (viewport - itemSize).coerceAtLeast(0)
    if (b + a <= free) return b to a
    val small = minOf(minOf(b, a), free / 2)
    return if (b <= a) small to free - small else free - small to small
}

/**
 * [nxKeepInViewScroll] keeping [before] px in view above row [selected] and [after] px below it ([nxKeepRoom]), for
 * rows of differing heights, where a row margin can't promise that. The list clamps a scroll past its ends.
 */
internal fun nxKeepInViewEdge(
    selected: Int, itemOffset: Int?, itemSize: Int, before: Int, after: Int, viewportStart: Int, viewportEnd: Int, lastVisible: Int,
): NxKeepInView {
    if (itemOffset != null) return nxKeepInViewScroll(
        selected, itemOffset - before, itemSize + before + after, viewportStart, viewportEnd, lastVisible, itemSize + before + after,
    )
    return if (selected > lastVisible) NxKeepInView.ToItem(selected, -(viewportEnd - viewportStart - itemSize - after))
    else NxKeepInView.ToItem(selected, -before)
}

/** A laid-out item as [nxKeepInViewPlan] reads it: its [index], [offset] and [size], px; [footer]: a list's footer, not a row. */
internal class NxKeepItem(val index: Int, val offset: Int, val size: Int, val footer: Boolean = false)

/**
 * The scroll that keeps row [selected] of a list of [count] rows in view, from the [items] laid out in a viewport from
 * [viewportStart] to [viewportEnd]: the smallest that brings it fully in, or a jump (landing it on the last line when
 * moving down past the visible rows). [margin]: rows kept in view past it on both sides ([nxKeepInViewMargin]; none
 * while the list shows under three rows). [fade]: instead, for rows of differing heights under a fade that many px
 * tall, the fade or the neighbouring row, whichever is taller, kept in view past it on both sides ([nxKeepRoom],
 * [nxKeepInViewEdge]).
 */
internal fun nxKeepInViewPlan(
    selected: Int, count: Int, margin: Int, fade: Int, items: List<NxKeepItem>, viewportStart: Int, viewportEnd: Int,
): NxKeepInView {
    val item = items.firstOrNull { it.index == selected }
    // A row, not an options gap, nor a list's footer (a picture under the rows).
    val rowPx = items.filter { !it.footer }.maxOfOrNull { it.size } ?: items.maxOf { it.size }
    val shown = (viewportEnd - viewportStart) / maxOf(1, rowPx)
    return if (fade > 0) {
        // A neighbour not laid out yet (off screen) is taken as the list's row.
        fun size(i: Int): Int? = if (i in 0 until count) items.firstOrNull { it.index == i }?.size ?: rowPx else null
        val itemSize = item?.size ?: rowPx
        val viewport = viewportEnd - viewportStart
        val (before, after) = nxKeepRoom(itemSize, size(selected - 1), size(selected + 1), fade, viewport)
        nxKeepInViewEdge(selected, item?.offset, itemSize, before, after, viewportStart, viewportEnd, items.last().index)
    } else if (margin > 0 && shown >= 3) nxKeepInViewMargin(
        selected, margin, count,
        offsetOf = { r -> items.firstOrNull { it.index == r }?.offset },
        itemSize = rowPx, viewportStart = viewportStart, viewportEnd = viewportEnd,
        lastVisible = items.last().index, rowHeight = rowPx,
    ) else nxKeepInViewScroll(
        selected = selected,
        itemOffset = item?.offset, itemSize = item?.size ?: 0,
        viewportStart = viewportStart, viewportEnd = viewportEnd,
        lastVisible = items.last().index,
        rowHeight = rowPx,
    )
}

/**
 * Whether a keep-in-view [scroll] is animated: not one marked at once, and not a list's first placement ([placed]
 * false) where that one snaps ([firstSnaps]), so a page opens on its row instead of travelling to it.
 */
internal fun nxKeepInViewAnimates(firstSnaps: Boolean, placed: Boolean, scroll: NxKeepInView): Boolean =
    !(scroll is NxKeepInView.Px && scroll.atOnce) && (placed || !firstSnaps)

/**
 * A lazy list's layout once it holds its [count] items with one on screen (before that the layout info is empty and a
 * row would land on the top line). [viewport]: its viewport must have a height too.
 */
internal suspend fun LazyListState.nxLaidOut(count: Int, viewport: Boolean = true): LazyListLayoutInfo =
    snapshotFlow { layoutInfo }
        .first { it.totalItemsCount == count && (!viewport || it.viewportEndOffset > it.viewportStartOffset) && it.visibleItemsInfo.isNotEmpty() }

/**
 * Keeps a selection in view in [state] (a lazy list or grid): on each change of [keys] it takes the list's [layout]
 * (null: nothing to keep, or no layout to read), asks [plan] for the scroll (null: the list can't say where it is, and
 * the pass is not a placement) and makes it, animated or at once ([nxKeepInViewAnimates]). [firstSnaps]: the first
 * placement in [state] is made at once.
 */
@Composable
internal fun <L : Any> NxKeepInViewEffect(
    state: ScrollableState, vararg keys: Any?, firstSnaps: Boolean = true, layout: suspend () -> L?, plan: (L) -> NxKeepInView?,
) {
    val placed = remember(state) { BooleanArray(1) }   // a plain flag: whether the first placement has happened
    LaunchedEffect(*keys) {
        val scroll = plan(layout() ?: return@LaunchedEffect) ?: return@LaunchedEffect
        val animate = nxKeepInViewAnimates(firstSnaps, placed[0], scroll)
        placed[0] = true
        when (scroll) {
            NxKeepInView.None -> Unit
            is NxKeepInView.By -> if (animate) state.animateScrollBy(scroll.px.toFloat()) else state.scrollBy(scroll.px.toFloat())
            is NxKeepInView.Px -> if (animate) state.animateScrollBy(scroll.px) else state.scrollBy(scroll.px)
            is NxKeepInView.ToItem -> when (state) {
                is LazyListState ->
                    if (animate) state.animateScrollToItem(scroll.index, scroll.offset) else state.scrollToItem(scroll.index, scroll.offset)
                is LazyGridState ->
                    if (animate) state.animateScrollToItem(scroll.index, scroll.offset) else state.scrollToItem(scroll.index, scroll.offset)
                else -> Unit
            }
        }
    }
}

/** [NxKeepSelectedInView] reading [selectedIndex] in its own scope (only this recomposes on a selection step). */
@Composable
internal fun NxKeepSelectedInView(state: LazyListState, selectedIndex: () -> Int, count: Int, margin: Int = 0, fade: Int = 0) =
    NxKeepSelectedInView(state, selectedIndex(), count, margin, fade)

/**
 * Keeps the highlighted row of a lazy list on screen ([nxKeepInViewPlan]). It waits for the list's first layout of its
 * [count] rows; the first placement is instant, later moves animate. A selection that is not one of the rows (an
 * unfocused pane, the rows under it) is left alone.
 */
@Composable
internal fun NxKeepSelectedInView(state: LazyListState, selectedIndex: Int, count: Int, margin: Int = 0, fade: Int = 0) {
    NxKeepInViewEffect(
        state, selectedIndex, count, fade,
        layout = { if (selectedIndex !in 0 until count) null else state.nxLaidOut(count) },
    ) { info ->
        nxKeepInViewPlan(
            selectedIndex, count, margin, fade,
            info.visibleItemsInfo.map { NxKeepItem(it.index, it.offset, it.size, footer = it.key == NX_LIST_FOOTER_KEY) },
            info.viewportStartOffset, info.viewportEndOffset,
        )
    }
}
