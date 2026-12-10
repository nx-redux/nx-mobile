package com.nxredux.mobile.ui.nx

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.nxredux.mobile.ui.InfoLine
import kotlin.math.max
import kotlin.math.min

private const val ROW_SLIDE_MS = 300   // the row's slide and scale, and its caption's glide

/**
 * A horizontal row's animated position, in items, starting at the selection; new [keys] (a new Screen, a new list: a
 * tab switch, even to an equal list) snap it to its selection instead of sliding. Read without subscribing: the
 * selection itself is read only by [NxRow]'s FollowSelection, its items and the caption.
 */
@Composable
internal fun rememberRowPosition(selectedIndex: () -> Int, count: Int, vararg keys: Any?): Animatable<Float, AnimationVector1D> =
    remember(*keys) { Animatable(selectionNow(selectedIndex, count).toFloat()) }

/**
 * A horizontal row (Carousel / Backdrop, orientation Horizontal), the row counterpart of [NxStack]: it slides [pos]
 * (0.3 s, [NxMenuEasing]) to keep the selection centred ([FollowSelection]); a horizontal drag over the band (from
 * [bandTop], [bandH] tall: it covers every drawn item) moves it live by its items' positions ([rowSwipeDelta] on
 * [swipeG]) and, on release, selects the item nearest where it would come to rest ([rowSwipeTarget]). A tap on a side
 * item selects it, a tap on the centre item opens it ([LocalNxTapOpens]), a long press calls [onLongPress].
 * [item] draws item i in the band (BoxScope: the band's); `lit` is whether it is the selection, drawn lit; `at` the shown
 * position (read in layers only); `taps` the row's one [ItemTaps] (with [shownItemTaps]). The items composed are the ones
 * [rowItem] shows and one hidden past each end ([rowComposeWindow]), keyed by recycled slots ([ItemSlots]).
 * [litSelection] non-null (the Carousel): the window spans the selection's too, so an item a slide is heading to is
 * there already, and the selection is lit while it says so; null (Backdrop: the selection shows by its size alone): the
 * window follows the position only and no item is lit, so a step recomposes no item, only the window.
 */
@Composable
internal fun NxRow(
    count: Int, selectedIndex: () -> Int, pos: Animatable<Float, AnimationVector1D>, swipeG: RowGeometry,
    bandTop: Float, bandH: Float,
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?,
    litSelection: (() -> Boolean)? = null,
    reach: Float = ROW_REACH,   // steps out an item is drawn ([rowItem]); a game list Carousel's reaches the screen's edges
    bandShift: () -> Float = { 0f },   // dp the band and its items sit under [bandTop] (read in placement only)
    item: @Composable BoxScope.(i: Int, lit: Boolean, at: () -> Float, taps: ItemTaps) -> Unit,
) {
    FollowSelection(pos, selectedIndex, count, ROW_SLIDE_MS)
    // While a finger drags the row: the position it shows (NaN otherwise, the animated one).
    val dragPos = remember(pos) { mutableFloatStateOf(Float.NaN) }
    val at = rememberShownPosition(pos, dragPos)
    val taps = rememberItemTaps(selectedIndex, count, onSelect, onOpen, onLongPress)

    Box(Modifier.fillMaxWidth().offset { IntOffset(0, (bandTop + bandShift()).dp.roundToPx()) }.height(bandH.dp)
            .horizontalSwipe(
                key = pos, value = pos, live = dragPos, perDp = -1f / rowSwipeStep(swipeG),
                lo = 0f, hi = (count - 1).toFloat(), give = 0.5f, ms = ROW_SLIDE_MS,
                target = { start, drag, velocity ->
                    val i = rowSwipeTarget(start, drag, velocity, count, swipeG)
                    i to i.toFloat()
                },
                onSelect = { taps.swipeSelect(it) },
                toValue = { rowSwipeDelta(it, swipeG) }, slope = { rowSwipeSlope(it, swipeG) },
            )
    ) {
        RowItems(count, selectedIndex, litSelection, at, taps, reach, item)
    }
}

/**
 * The row's items (see [NxRow]). Recomposes only when the window moves, and with [litSelection] when the selection or
 * its lit state does; each item skips unless its lit state or its slot's item changed.
 */
@Composable
private fun BoxScope.RowItems(
    count: Int, selectedIndex: () -> Int, litSelection: (() -> Boolean)?, at: () -> Float, taps: ItemTaps, reach: Float,
    item: @Composable BoxScope.(i: Int, lit: Boolean, at: () -> Float, taps: ItemTaps) -> Unit,
) {
    val atPos by remember(at, count, reach) { derivedStateOf { rowComposeWindow(at(), count, reach) } }
    var sel = -1
    var window = atPos
    if (litSelection != null) {
        val s = selectedIndex().coerceIn(0, count - 1)
        if (litSelection()) sel = s
        val atTarget = rowComposeWindow(s.toFloat(), count, reach)
        window = minOf(atPos.first, atTarget.first)..maxOf(atPos.last, atTarget.last)
    }
    val slots = remember { ItemSlots() }.of(window)
    for (i in window) {
        key(slots.getValue(i)) { item(i, i == sel, at, taps) }
    }
}

/**
 * An item's taps through the row's or stack's [taps], taken only while [shown] says the item is drawn: a composition a
 * frame behind the position (or a window that spans a slide's target) must not let a hidden item take a touch. [shown]
 * is read when the touch lands, so it reads the position and geometry through updated state.
 */
internal fun Modifier.shownItemTaps(i: Int, taps: ItemTaps, hasLongPress: Boolean, shown: () -> Boolean): Modifier =
    pointerInput(i, hasLongPress) {
        detectTapGestures(
            onTap = { if (shown()) taps.tap(i) },
            onLongPress = if (hasLongPress) { _ -> if (shown()) taps.longPress(i) } else null,
        )
    }

/**
 * A row's caption, centred under the selected item: [captionTitle] (up to [nameLines] lines) and its info rows
 * ([carouselCaptionRows]: the achievements with the next goal, then the time, one row each, a row without data left out;
 * [stackRows], a game list's Carousel: one line a row as the vertical stack's, [rowGap] apart and under the name),
 * [below] dp under the selected item's top ([selTop]: its height and the gap). Fitted, then measured as drawn so the row
 * is placed right on the first frame ([GlideCaptionHeight] glides [glide] to it); too long for the width, "Next: <name>"
 * takes the room under the reserve, down to the body's bottom less a margin ([spare]). Only the whole info rows that fit
 * in [maxDrawn] dp with the name show ([captionRowsWithin]), the last ones left out first. [layoutInfo]: the lines the
 * row is placed by instead of those drawn ([com.nxredux.mobile.ui.captionLayoutInfo]: a game list's with Extra info on
 * and one screen, so those settings never move the selected item); past their height the caption draws only the rows that fit
 * the [roomUnder] the item placed for a caption that tall ([captionDrawLimit]). Reads the caption itself (the info only
 * under a title), so a selection step recomposes only this and the items. [captionLine] (a game list's: the page
 * title's line) and [maxRows]: the rows are cut to what the screen keeps room for ([gameCaptionRows]).
 */
@Composable
internal fun RowCaption(
    captionTitle: () -> String?, captionInfo: () -> List<InfoLine>, glide: CaptionGlide,
    nameStyle: TextStyle, nameLines: Int, infoStyle: TextStyle, inset: PageInset, avail: Dp, availPx: Int, spare: Float,
    selTop: () -> Float, below: Float, textColor: Color,
    stackRows: Boolean = false, rowGap: Dp = 0.dp, maxDrawn: Float = Float.POSITIVE_INFINITY,
    captionBadge: () -> String? = { null },   // a pill after the name (the game's badge, [com.nxredux.mobile.library.GameEntry.badge])
    layoutInfo: (() -> List<InfoLine>)? = null,
    roomUnder: (Float) -> Float = { Float.POSITIVE_INFINITY },
    captionLine: (() -> List<InfoLine>)? = null,
    maxRows: Int = Int.MAX_VALUE,
    alignStart: Boolean = false,   // left-aligned from [inset]'s start instead of centred
    bottomAnchored: Boolean = false,   // [selTop] + [below] is where the caption ends, not where it starts
) {
    val title = captionTitle()
    val oneRow = captionOneRow()
    fun rowsOf(info: List<InfoLine>): List<List<InfoLine>> {
        if (oneRow) return listOf(info).filter { title != null && it.isNotEmpty() }   // the Grid name line's one row
        val rows = carouselCaptionRows(title, info, gameList = stackRows)
        return if (title != null && captionLine != null) gameCaptionRows(rows, captionLine(), maxRows) else rows
    }
    val badged = rememberBadgedTitle(title, captionBadge(), textColor, nameStyle, nameLines, availPx)
    val infoRows = if (title != null) rowsOf(captionInfo()) else emptyList()
    val allFitted = rememberFittedCaptionRows(infoRows, infoStyle, 12.dp, avail, spare.dp)
    val (nameOnlyH, rowHs) = rememberCaptionHeights(title, nameStyle, nameLines, allFitted, infoStyle, availPx, badged)
    // The Games tab's console over the name ([LocalCaptionOver]), counted with it.
    val over = LocalGameCaption.current?.over?.invoke()?.takeIf { title != null }
    val overH = if (over != null) rememberCaptionLineHeights(nameStyle, infoStyle).second + rowGap.value else 0f
    val nameH = nameOnlyH + overH
    // The height the row is placed by: the caption's own, or as drawn with [layoutInfo]'s lines, measured the same way.
    val laidRows = if (title != null && layoutInfo != null) rowsOf(layoutInfo()) else infoRows
    val laidFitted = rememberFittedCaptionRows(laidRows, infoStyle, 12.dp, avail, spare.dp)
    val laidHs = rememberCaptionHeights(title, nameStyle, nameLines, laidFitted, infoStyle, availPx, badged).second
    val laid = if (title == null) 0f else captionDrawnHeight(nameH, laidHs.take(captionRowsWithin(nameH, laidHs, rowGap.value, maxDrawn)), rowGap.value)
    val keep = captionRowsWithin(nameH, rowHs, rowGap.value, captionDrawLimit(maxDrawn, laid, roomUnder(laid)))
    val fitted = if (keep < allFitted.size) allFitted.take(keep) else allFitted
    GlideCaptionHeight(glide, laid, ROW_SLIDE_MS)
    if (badged != null) {
        Column(
            Modifier.fillMaxWidth()
                .then(
                    // Bottom-anchored, the caption is placed inside the bounds it reports, not above them: a Text that
                    // ellipsizes clips its drawing, and drawn outside its node's bounds that clip shows nothing.
                    if (bottomAnchored) Modifier.layout { m, c ->
                        val p = m.measure(c.copy(minHeight = 0))
                        val bottom = (selTop() + below).dp.roundToPx()
                        layout(p.width, max(bottom, p.height)) { p.place(0, (bottom - p.height).coerceAtLeast(0)) }
                    } else Modifier.offset { IntOffset(0, (selTop() + below).dp.roundToPx()) },
                )
                .padding(start = inset.start, end = inset.end).wrapContentWidth(if (alignStart) Alignment.Start else Alignment.CenterHorizontally)
                .captionTap(),   // the tap target is the text, not the strip
            horizontalAlignment = if (alignStart) Alignment.Start else Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(rowGap),
        ) {
            over?.let { CaptionOverLine(it, infoStyle) }
            Text(badged.text, color = textColor, maxLines = nameLines, overflow = TextOverflow.Ellipsis, style = nameStyle, inlineContent = badged.inlineContent)
            CaptionFittedRows(fitted, infoStyle, 12.dp)
        }
    }
}

/**
 * How many of a caption's info rows ([rowHs], dp, in order) show under its name ([nameH] dp) within [maxH] dp, each row
 * with [gap] dp before it: whole rows from the first while they fit, the name always drawn.
 */
internal fun captionRowsWithin(nameH: Float, rowHs: List<Float>, gap: Float, maxH: Float): Int {
    var h = nameH
    var n = 0
    for (r in rowHs) {
        h += gap + r
        if (h > maxH) break
        n++
    }
    return n
}

/**
 * The most a caption placed by a caption [laid] dp tall ([RowCaption]'s layoutInfo) may draw, dp: [maxDrawn], and past
 * [laid] only the [room] left under the item placed for it. Half a dp over [laid], so rows whose heights add up to it are
 * never cut by a rounding: placed by its own lines, a caption keeps the rows [maxDrawn] alone keeps.
 */
internal fun captionDrawLimit(maxDrawn: Float, laid: Float, room: Float): Float = min(maxDrawn, max(laid + 0.5f, room))

/** A caption's drawn height, dp: its name ([nameH]), then each of [rowHs] with [gap] before it. */
internal fun captionDrawnHeight(nameH: Float, rowHs: List<Float>, gap: Float): Float = nameH + rowHs.sumOf { (gap + it).toDouble() }.toFloat()
