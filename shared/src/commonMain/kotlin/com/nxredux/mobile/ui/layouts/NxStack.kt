package com.nxredux.mobile.ui.layouts

import kotlin.math.min
import kotlin.math.floor
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.nxredux.mobile.settings.VerticalListAlignment
import com.nxredux.mobile.ui.INFO_SEPARATOR
import com.nxredux.mobile.ui.components.LocalCarouselWhole
import com.nxredux.mobile.ui.InfoKind
import com.nxredux.mobile.ui.InfoLine
import com.nxredux.mobile.ui.components.FollowSelection
import com.nxredux.mobile.ui.components.ItemSlots
import com.nxredux.mobile.ui.components.ItemTaps
import com.nxredux.mobile.ui.components.axisSwipe
import com.nxredux.mobile.ui.components.nxEdgeFades
import com.nxredux.mobile.ui.components.rememberItemTaps
import com.nxredux.mobile.ui.components.rememberShownPosition
import com.nxredux.mobile.ui.components.rowSwipeDelta
import com.nxredux.mobile.ui.components.rowSwipeSlope
import com.nxredux.mobile.ui.components.rowSwipeStep
import com.nxredux.mobile.ui.components.rowSwipeTarget
import com.nxredux.mobile.ui.components.selectionNow
import com.nxredux.mobile.ui.games.CaptionFittedRows
import com.nxredux.mobile.ui.games.CaptionInfoRow
import com.nxredux.mobile.ui.games.CaptionInfoRows
import com.nxredux.mobile.ui.games.backdropFocusAlpha
import com.nxredux.mobile.ui.games.captionTap
import com.nxredux.mobile.ui.games.rememberBadgedTitle
import com.nxredux.mobile.ui.isStat
import com.nxredux.mobile.ui.smallScreen
import com.nxredux.mobile.ui.theme.LocalNxColors
import com.nxredux.mobile.ui.theme.LocalNxFont
import com.nxredux.mobile.ui.theme.NxTextSizes
import com.nxredux.mobile.ui.theme.nxSelectionName

/**
 * A vertical stack (Carousel / Backdrop, orientation Vertical): the horizontal row stood on end ([stackItem] on
 * [StackGeometry.asRow]). The selection full size with its centre at ([StackGeometry.centreX], [StackGeometry.centreY]),
 * the others above and below it, smaller and receding as [style]'s row does, out past both edges ([stackSteps]). It slides ([NxMotion.FOLLOW],
 * [NxMenuEasing]) to keep the selection there; a vertical drag moves it live by its items' positions ([rowSwipeDelta])
 * and, on release, settles on the item nearest where it would rest ([rowSwipeTarget]), the same as the row's on X.
 * A tap on a neighbour selects it, a tap on the selection opens it ([LocalNxTapOpens]), a long press calls [onLongPress].
 * The body is clipped (the caller centres [g] in the whole body); its top and bottom fade out over [NX_SCROLL_FADE], each
 * only while an item lies beyond the selection that way (the items alone: the picture behind a Backdrop is the
 * caller's, so it stays whole).
 * [item] draws item i in its slot ([StackGeometry.slotW] × [StackGeometry.slotH]; `distance` is i − the animated
 * position, read at draw time); [overlay] draws over the stack in body coordinates (a count, a caption), inside the clip
 * and the fade. [layoutKey] / [dataKey]: a new Screen or a new list snaps the stack to its selection instead of sliding.
 * [marks]: the items are the main menu's marks, drawn past their slot unclipped when dimmed ([itemCompositing]).
 * [reach]: each item's drawn extent (the main menu's consoles, [StackReach]): the items are placed by what they draw
 * ([stackReachDy]), the same gap between every pair, instead of by their slots.
 * [sideAlpha]: each item's opacity by its distance in place of [stackItem]'s (the main menu's Consoles and Collections,
 * [mainMenuSideAlpha]).
 */
@Composable
internal fun NxStack(
    count: Int, selectedIndex: () -> Int, g: StackGeometry, style: RowStyle,
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?,
    layoutKey: Any?, dataKey: Any?,
    modifier: Modifier = Modifier,
    marks: Boolean = false,
    reach: ((Int) -> StackReach)? = null,
    sideAlpha: ((distance: Float) -> Float)? = null,
    overSlot: (Int) -> Boolean = { false },   // item i draws past its slot: dimmed per draw, as [marks], so it is not cut
    focus: () -> Float = { 1f },
    item: @Composable BoxScope.(i: Int, selected: Boolean, distance: () -> Float) -> Unit,
    overlay: @Composable BoxScope.() -> Unit = {},
) {
    if (count <= 0 || g.slotW <= 1f || g.slotH <= 1f) return
    // The selection is read only by FollowSelection and the item loop ([StackItems]): a step recomposes those and the
    // two items whose lit state changed, not the stack.
    val pos = remember(layoutKey, dataKey) { Animatable(selectionNow(selectedIndex, count).toFloat()) }
    FollowSelection(pos, selectedIndex, count)
    // While a finger drags the stack: the position it shows (NaN otherwise, the animated one).
    val dragPos = remember(pos) { mutableFloatStateOf(Float.NaN) }
    val at = rememberShownPosition(pos, dragPos)
    val taps = rememberItemTaps(selectedIndex, count, onSelect, onOpen, onLongPress)
    val hasLongPress = onLongPress != null
    val geometry by rememberUpdatedState(g)
    val row = g.asRow()
    val density = LocalDensity.current
    var bodyH by remember { mutableFloatStateOf(0f) }   // dp: how far the stack lays out ([stackSteps])

    Box(
        modifier.fillMaxSize().onSizeChanged { bodyH = with(density) { it.height.toDp().value } }.clipToBounds()
            .nxEdgeFades(vertical = true, start = { at() > 0f }, end = { at() < count - 1 })
            .axisSwipe(
                vertical = true, key = pos, value = pos, live = dragPos, perDp = -1f / rowSwipeStep(row),
                lo = 0f, hi = (count - 1).toFloat(), give = 0.5f,
                target = { start, drag, velocity ->
                    val i = rowSwipeTarget(start, drag, velocity, count, geometry.asRow())
                    i to i.toFloat()
                },
                onSelect = { taps.swipeSelect(it) },
                toValue = { rowSwipeDelta(it, geometry.asRow()) }, slope = { rowSwipeSlope(it, geometry.asRow()) },
            ),
    ) {
        StackItems(count, selectedIndex, at, g, style, marks, overSlot, reach, sideAlpha, focus, taps, hasLongPress, bodyH, item)
        Box(Modifier.fillMaxSize()) { overlay() }   // in body coordinates
    }
}

/**
 * The stack's items: the ones stackItem shows and one more hidden at each end ([rowComposeWindow]; an item hidden takes
 * no touch), each lit when it is the selection, keyed by recycled slots ([ItemSlots]) so a step re-fills the slot
 * leaving at one end with the item coming in at the other. Recomposes when the selection or the window moves; each
 * [StackItem] skips unless its lit state or its item changed.
 */
@Composable
private fun StackItems(
    count: Int, selectedIndex: () -> Int, at: () -> Float, g: StackGeometry, style: RowStyle, marks: Boolean,
    overSlot: (Int) -> Boolean,
    reach: ((Int) -> StackReach)?, sideAlpha: ((distance: Float) -> Float)?, focus: () -> Float, taps: ItemTaps, hasLongPress: Boolean,
    bodyH: Float,
    item: @Composable BoxScope.(i: Int, selected: Boolean, distance: () -> Float) -> Unit,
) {
    val sel = selectedIndex().coerceIn(0, count - 1)
    val steps by remember(at, count, g, style, reach, bodyH) { derivedStateOf { stackSteps(at(), count, g, style, reach, bodyH) } }
    val window by remember(at, count) { derivedStateOf { rowComposeWindow(at(), count, steps) } }
    val slots = remember { ItemSlots() }.of(window)
    for (i in window) {
        key(slots.getValue(i)) { StackItem(i, i == sel, count, g, style, marks || overSlot(i), reach, sideAlpha, focus, at, { steps }, taps, hasLongPress, item) }
    }
}

/** One stack item in its slot, placed, scaled and faded by its distance from the shown position (read in its layer). */
@Composable
private fun StackItem(
    i: Int, selected: Boolean, count: Int, g: StackGeometry, style: RowStyle, marks: Boolean,
    reach: ((Int) -> StackReach)?, sideAlpha: ((distance: Float) -> Float)?, focus: () -> Float, at: () -> Float, steps: () -> Float,
    taps: ItemTaps, hasLongPress: Boolean,
    item: @Composable BoxScope.(i: Int, selected: Boolean, distance: () -> Float) -> Unit,
) {
    val geometry by rememberUpdatedState(g)
    val shownAt by rememberUpdatedState(at)
    val distance = remember(i) { { i - shownAt() } }
    val whole = LocalCarouselWhole.current
    Box(
        Modifier
            .offset { IntOffset((g.centreX - g.slotW / 2).dp.roundToPx(), (g.centreY - g.slotH / 2).dp.roundToPx()) }
            .size(g.slotW.dp, g.slotH.dp)
            .graphicsLayer {
                val r = stackItem(style, i - at(), g, steps())
                translationY = (if (reach != null) stackReachDy(i, at(), count, g, reach) else r.dx).dp.toPx()
                scaleX = r.scale
                scaleY = r.scale
                val a = if (whole(i)) 1f else sideAlpha?.invoke(i - at()) ?: if (style == RowStyle.BACKDROP) backdropFocusAlpha(r.alpha, focus()) else r.alpha
                alpha = if (r.visible) a.coerceIn(0f, 1f) else 0f
                compositingStrategy = itemCompositing(marks)
            }
            .shownItemTaps(i, taps, hasLongPress) { stackItem(style, distance(), geometry, steps()).visible },
        contentAlignment = Alignment.Center,
    ) {
        item(i, selected, distance)
    }
}

/** Between a game-list stack's caption lines (the name and each info row), as the horizontal Carousel's game caption. */
internal val STACK_CAPTION_GAP = 3.dp

/**
 * A vertical stack's caption rows in two groups: the game's facts under the name, the genre and release on one row where
 * the column is [wide], else a row each; then the play under the synopsis ([CaptionSynopsis]), the trophy count with its
 * next goal, and the play time last.
 */
internal fun stackCaptionParts(lines: List<InfoLine>, wide: Boolean): Pair<List<List<InfoLine>>, List<List<InfoLine>>> {
    val (time, rest) = lines.partition { it.kind == InfoKind.TIME }
    val (stats, other) = rest.partition { it.isStat }
    val (counts, facts) = other.partition { it.kind == InfoKind.COUNT }
    val head = counts.map { listOf(it) } + if (wide) listOf(facts) else facts.map { listOf(it) }
    return head.filter { it.isNotEmpty() } to (listOf(stats) + listOf(time)).filter { it.isNotEmpty() }
}

/**
 * A small screen's rows, the same two groups with a row each: the first genre and the year (a card with no game: its
 * reason), then the play time, else why the game is there ([reason]), else the trophy count. [narrow], the column beside
 * a wide card: the genre without the year, the play time without when.
 */
internal fun smallStackCaptionParts(lines: List<InfoLine>, reason: String?, narrow: Boolean): Pair<List<List<InfoLine>>, List<List<InfoLine>>> {
    val short = leftCaptionLine(lines)
    val facts = short.filter { it.kind == InfoKind.GENRE || it.kind == InfoKind.RELEASE }
    val head = (if (narrow) facts.take(1) else facts).ifEmpty { short.filter { it.kind == InfoKind.COUNT } }
    val time = short.firstOrNull { it.kind == InfoKind.TIME }
    val last = time?.let { if (narrow) it.copy(text = it.text.substringBefore(INFO_SEPARATOR)) else it } ?: reason?.let { InfoLine(InfoKind.COUNT, it) } ?: short.firstOrNull { it.kind == InfoKind.ACHIEVEMENTS }
    return listOf(head).filter { it.isNotEmpty() } to listOfNotNull(last?.let { listOf(it) })
}

/** The narrowest caption column, dp, that takes the genre and the release on one row ([stackCaptionParts]), and Home's console and reason. */
private const val STACK_FACTS_ROW_MIN = 240f

/** The narrowest small-screen column, dp, whose rows hold the year and when the game was played ([smallStackCaptionParts]). */
private const val STACK_SMALL_ROW_MIN = 190f

/**
 * A game-list stack's caption (Backdrop-Vertical, Carousel-Vertical): Backdrop's three lines in the column from
 * [StackGeometry.captionX] to [bodyW] less [StackGeometry.captionRight], left-aligned ([alignment] LEFT: the text starts
 * the caption gap after the stack) or right-aligned (RIGHT, the mirror: it ends the gap before the stack, so it hugs the
 * stack rather than the screen edge), the block vertically centred on the selected item ([StackGeometry.centreY]).
 * Three groups [CAPTION_SYNOPSIS_GAP] apart: what the game is (the line over the name, the name [title],
 * [nxSelectionName] SemiBold, up to three balanced lines, and its facts), its synopsis where the body has room, and the
 * play ([stackCaptionParts]: a row without data is left out; a next goal too long takes up to two lines, the block
 * growing round its centre). A narrow column on a small screen ([smallScreen]) keeps to a row each for the console, the
 * name (a long one takes more), the facts and the play, with no synopsis ([smallStackCaptionParts]). [shadow]: Backdrop's text shadow (over a picture).
 */
@Composable
internal fun StackCaption(
    title: String?, info: List<InfoLine>, g: StackGeometry, bodyW: Float, bodyH: Float, shadow: Boolean,
    alignment: VerticalListAlignment = VerticalListAlignment.LEFT,
    badge: String? = null,      // a pill after the name (the game's badge, [com.nxredux.mobile.library.GameEntry.badge])
    upright: Boolean = false,   // a screen held upright: its synopsis runs longer
) {
    if (title == null) return
    val end = alignment == VerticalListAlignment.RIGHT
    val align = if (end) TextAlign.End else TextAlign.Start
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    val textShadow = if (shadow) Shadow(colors.background, blurRadius = 6f) else null
    val nameSize = nxSelectionName()
    val nameStyle = TextStyle(
        fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = nameSize, textAlign = align,
        lineBreak = LineBreak.Heading, shadow = textShadow,
    )
    val infoStyle = TextStyle(fontFamily = font, fontSize = NxTextSizes.selectionFacts(), textAlign = align, shadow = textShadow)
    val width = (bodyW - g.captionRight - g.captionX).coerceAtLeast(0f)
    val wide = width >= STACK_FACTS_ROW_MIN
    val small = !wide && !upright && smallScreen()
    val caption = LocalGameCaption.current
    val synopsis = caption?.takeIf { it.synopsisShown && !small }?.synopsis?.invoke()
    val reason = caption?.reason?.invoke()
    val narrow = small && width < STACK_SMALL_ROW_MIN
    val (details, played) = if (small) smallStackCaptionParts(info, reason, narrow) else stackCaptionParts(info, wide)
    val columnAlign = if (end) Alignment.End else Alignment.Start
    CaptionSynopsis(
        synopsis, infoStyle.copy(color = colors.hint, lineHeight = NxTextSizes.selectionSynopsisLine(infoStyle.fontSize)),
        room = (bodyH - 2 * SYNOPSIS_EDGE).coerceAtLeast(0f).dp, maxLines = if (upright) SYNOPSIS_MAX_LINES else CAPTION_SYNOPSIS_MAX,
        modifier = Modifier.stackCaptionPlace(g).width(width.dp).captionTap(),
        tail = if (played.isEmpty()) null else { {
            Column(horizontalAlignment = columnAlign) {
                // A small screen's one row wraps: a reason ("Added 3 weeks ago") can be longer than the column.
                if (small) CaptionFittedRows(played.map { CaptionInfoRow(it, maxLines = 2) }, infoStyle, 12.dp)
                else CaptionInfoRows(played, infoStyle, 12.dp, avail = width.dp, spare = bodyH.dp)
            }
        } },
    ) {
    Column(
        verticalArrangement = Arrangement.spacedBy(STACK_CAPTION_GAP),
        horizontalAlignment = if (end) Alignment.End else Alignment.Start,
    ) {
        val widthPx = with(LocalDensity.current) { width.dp.roundToPx() }
        val lines = captionLines(caption, title)   // a hidden console line or name leaves no row
        val badged = rememberBadgedTitle(title, badge, nameStyle, 3, widthPx)!!   // [title] is not null here
        // Home's reason beside the console; in a narrow column a row of its own, so a long console never pushes it out.
        val over = listOfNotNull((if (narrow) caption?.overShort?.invoke() else null) ?: caption?.over?.invoke()?.takeIf { lines.over }, reason.takeUnless { small })
        for (line in if (wide) listOf(over.joinToString(INFO_SEPARATOR)).filter { it.isNotEmpty() } else over) CaptionOverLine(line, infoStyle, maxLines = 2)
        if (lines.name) Text(badged.text, color = colors.accent, maxLines = 3, overflow = TextOverflow.Ellipsis, style = nameStyle, inlineContent = badged.inlineContent)
        // The centred block may grow: "Next: <name>" may take its two lines whatever the body's room.
        // A card with no game wraps its line: wide art leaves it a narrow column on any screen.
        if (details.all { row -> row.all { it.kind == InfoKind.COUNT } }) CaptionFittedRows(details.map { CaptionInfoRow(it, maxLines = 3) }, infoStyle, 12.dp)
        else if (details.isNotEmpty()) CaptionInfoRows(details, infoStyle, 12.dp, avail = width.dp, spare = bodyH.dp)
    }
    }
}

/**
 * [head] (a caption's name and details), then, when there is one, [synopsis] in [style], then [tail] (the trophies and
 * play time): the synopsis takes as many whole lines as the block keeps inside [room] (the body less its edges),
 * [maxLines] at most, ended with an ellipsis, and only when [SYNOPSIS_MIN_LINES] fit, so it never shows as a
 * stub. Measured after the head and the tail, so the block grows by the synopsis alone.
 */
@Composable
private fun CaptionSynopsis(
    synopsis: String?, style: TextStyle, room: Dp, maxLines: Int, modifier: Modifier, tail: (@Composable () -> Unit)?, head: @Composable () -> Unit,
) {
    val measurer = rememberTextMeasurer()
    SubcomposeLayout(modifier) { c ->
        val free = c.copy(minHeight = 0)   // the column's width: a right-aligned caption ends on its edge
        val top = subcompose("head", head).map { it.measure(free) }
        val bottom = tail?.let { t -> subcompose("tail", t).map { it.measure(free) } }.orEmpty()
        val headH = top.sumOf { it.height }
        val tailH = bottom.sumOf { it.height }
        val gap = CAPTION_SYNOPSIS_GAP.dp.roundToPx()
        val lineH = style.lineHeight.toPx()
        val tailGap = if (bottom.isEmpty()) 0 else gap
        val lines = if (synopsis == null || lineH <= 0f) 0
            else min(maxLines, floor((room.toPx() - headH - gap - tailGap - tailH) / lineH).toInt())
        val shown = if (lines >= SYNOPSIS_MIN_LINES && c.hasBoundedWidth) {
            // A synopsis shorter than the room takes its own lines, not the room's.
            val used = measurer.measure(synopsis!!, style, constraints = Constraints(maxWidth = c.maxWidth)).lineCount
            subcompose("synopsis") {
                Text(synopsis, style = style, maxLines = minOf(lines, used), overflow = TextOverflow.Ellipsis)
            }.map { it.measure(free) }
        } else emptyList()
        val w = (top + shown + bottom).maxOfOrNull { it.width } ?: 0
        val synH = shown.sumOf { it.height }
        val afterHead = tailGap + if (shown.isEmpty()) 0 else gap + synH
        val h = headH + afterHead + tailH
        layout(if (c.hasBoundedWidth) c.maxWidth else w, h) {
            var y = 0
            top.forEach { it.place(0, y); y += it.height }
            if (shown.isNotEmpty()) { y += gap; shown.forEach { it.place(0, y); y += it.height } }
            y += tailGap
            bottom.forEach { it.place(0, y); y += it.height }
        }
    }
}

/** The fewest lines a synopsis shows in, else none. */
private const val SYNOPSIS_MIN_LINES = 3
/** The most on a screen held upright (sideways [CAPTION_SYNOPSIS_MAX]): a long first paragraph ends with an ellipsis there, whatever the room. */
private const val SYNOPSIS_MAX_LINES = 10
/** What the caption block keeps clear of the body's top and bottom, past the 20 dp fades. */
private const val SYNOPSIS_EDGE = 36f

/** Places the measured caption with its left edge at [StackGeometry.captionX] and its middle on [StackGeometry.centreY]. */
private fun Modifier.stackCaptionPlace(g: StackGeometry): Modifier = layout { measurable, constraints ->
    val p = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
    val w = if (constraints.hasBoundedWidth) constraints.maxWidth else p.width
    val h = if (constraints.hasBoundedHeight) constraints.maxHeight else p.height
    layout(w, h) {
        p.place(g.captionX.dp.roundToPx(), g.centreY.dp.roundToPx() - p.height / 2)
    }
}
