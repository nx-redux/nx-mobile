package com.nxredux.mobile.ui.nx

import androidx.compose.runtime.staticCompositionLocalOf
import kotlin.math.roundToInt
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import com.nxredux.mobile.ui.MENU_TOP_ROW_ALPHA
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.nxredux.mobile.ui.HomeMonthCell
import com.nxredux.mobile.ui.HomeStats
import com.nxredux.mobile.ui.HomeView
import com.nxredux.mobile.ui.homeMonthAchievements
import com.nxredux.mobile.ui.MainRow

/** The hairline every Home tile and square wears over its art: the ink at 14%. */
internal const val HOME_HAIRLINE_ALPHA = 0.14f
private val RING_GAP = 3.dp      // black between a selected tile and its accent ring
private val RING_WIDTH = 2.dp

/**
 * Whether Home's tiles take the selection ring ([homeFrame]): not in Carousel Home, whose centre card is the selection,
 * where every card keeps its grey hairline.
 */
val LocalHomeRing = staticCompositionLocalOf { true }

/**
 * Home's tile frame at corner [radius]: [selected], the selection ring outside the tile (3 dp black, then 2 dp
 * accent, in the gap); else the hairline over the content, none when [bare].
 */
@Composable
internal fun Modifier.homeFrame(selected: Boolean, radius: Dp, ringGround: Color = Color.Black, bare: Boolean = false): Modifier {
    val accent = LocalNxColors.current.accent
    val ink = LocalNxColors.current.listText.copy(alpha = HOME_HAIRLINE_ALPHA)   // role: a Home tile's hairline
    val ringed = selected && LocalHomeRing.current
    return drawWithContent {
        drawContent()
        val r = radius.toPx()
        if (ringed) {
            val gap = RING_GAP.toPx()
            val w = RING_WIDTH.toPx()
            drawRoundRect(ringGround, Offset(-gap / 2, -gap / 2), Size(size.width + gap, size.height + gap), CornerRadius(r + gap / 2), style = Stroke(gap))
            val o = gap + w / 2
            drawRoundRect(accent, Offset(-o, -o), Size(size.width + 2 * o, size.height + 2 * o), CornerRadius(r + o), style = Stroke(w))
        } else if (!bare) {
            val w = 1.dp.toPx()
            drawRoundRect(ink, Offset(w / 2, w / 2), Size(size.width - w, size.height - w), CornerRadius(r - w / 2), style = Stroke(w))
        }
    }
}

/** Taps on Home's row [i]: the first selects, the next opens ([nxTap]); a long press its menu. */
@Composable
internal fun Modifier.homeTaps(i: Int, selection: () -> Int, onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?): Modifier {
    val sel by rememberUpdatedState(selection)
    val select by rememberUpdatedState(onSelect)
    val open by rememberUpdatedState(onOpen)
    val opens by rememberUpdatedState(LocalNxTapOpens.current)
    val long by rememberUpdatedState(onLongPress)
    return pointerInput(i, onLongPress != null) {
        detectTapGestures(
            onTap = { nxTap(i, i == sel(), opens(i), select, open) },
            onLongPress = if (onLongPress != null) { _ -> long?.invoke(i) } else null,
        )
    }
}

/** One square of the tools strip or the dock: a pinned tool's icon or "+N", [size] across. */
@Composable
internal fun HomeStripSquare(row: MainRow, selected: Boolean, size: Dp, radius: Dp, modifier: Modifier = Modifier, ringGround: Color = Color.Black, bare: Boolean = false) {
    val colors = LocalNxColors.current
    // [bare]: no hairline, the icon nearly the square's size, so it reads on its own; the ring still marks the selection.
    val share = if (bare) 0.9f else 0.46f
    when (row) {
        is MainRow.PinnedTool -> Box(modifier.size(size).homeFrame(selected, radius, ringGround = ringGround, bare = bare), contentAlignment = Alignment.Center) {
            val tool = row.row
            val app = rememberAppIcon(tool.appId)
            // An Android app keeps its own colours; a tool's glyph is in the ink.
            if (app != null) Image(app, tool.label, Modifier.size(size * share), contentScale = ContentScale.Fit)
            else ToolIcon(toolIcon(tool.kind), tool.appId, colors.listText, Modifier.size(size * (share - 0.03f)))
        }
        is MainRow.MoreTools -> Box(modifier.size(size).homeFrame(selected, radius, ringGround = ringGround, bare = bare), contentAlignment = Alignment.Center) {
            // role: the strip's "+N" count
            Text("+${row.count}", color = colors.listText.copy(alpha = 0.7f), fontFamily = LocalNxFont.current, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
        }
        else -> Unit
    }
}

/**
 * The pinned tools on the bottom row: [strip]'s rows (row indices into Home's rows) as [homeBarSquare] squares from the
 * page inset ([homeBarX]), centred in the row ([homeStripTop]), in every Home layout. Never greyed.
 */
@Composable
internal fun BoxScope.HomeToolsStrip(
    rows: List<MainRow>, strip: List<Int>, selection: () -> Int, u: HomeUnits,
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?,
) {
    if (strip.isEmpty()) return
    val top = homeStripTop(u, hasTools = true)
    val size = homeBarSquare(u)
    strip.forEachIndexed { k, i ->
        val row = rows.getOrNull(i) ?: return@forEachIndexed
        HomeLitSquare(i, selection) { lit ->
            HomeStripSquare(row, lit, size.dp, HOME_BAR_RADIUS, Modifier.offset(homeBarX(u, k).dp, top.dp).homeTaps(i, selection, onSelect, onOpen, onLongPress), bare = true)
        }
    }
}

/** A bottom-row tool square's corners. */
private val HOME_BAR_RADIUS = 6.dp

/** [content] with whether row [i] is selected, read in this scope only, so a step recomposes the two squares it touches. */
@Composable
internal fun HomeLitSquare(i: Int, selection: () -> Int, content: @Composable (Boolean) -> Unit) = content(selection() == i)

/**
 * The content area's end over [bottom] (the view's end): with [fade], the content fading over its last 20 dp into
 * the bottom row's ground, black at [MENU_TOP_ROW_ALPHA] as the top row's, which then runs to the body's end.
 */
@Composable
internal fun HomeBottomFade(bottom: Float, modifier: Modifier = Modifier, fade: Boolean = true) {
    val row = LocalNxColors.current.background.copy(alpha = rowGroundAlpha())   // role: the top and bottom rows' ground
    Column(modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().height((bottom - if (fade) HOME_FADE else 0f).coerceAtLeast(0f).dp))
        // role: the scroll fade's clear end
        if (fade) Box(Modifier.fillMaxWidth().height(HOME_FADE.dp).drawWithCache { onDrawBehind(ditheredVerticalGradient(smoothFadeStops(row, 0f, row.alpha), 0f, size.height)) })
        Box(Modifier.fillMaxWidth().weight(1f).background(row))
    }
}

/**
 * The bottom row's ground under Home's content area: the grid's 20 dp fade ([fade]: only with more of it below; a List
 * or Minimal fades its own end) and the row's [MENU_TOP_ROW_ALPHA] black. A dropped row leaves only the screen's [HOME_EMPTY_ROW_EDGE].
 */
@Composable
internal fun HomeBottomBand(u: HomeUnits, hasTools: Boolean, fade: Boolean = true) {
    HomeBottomFade(homeViewBottom(u, hasTools), fade = fade)
}

/**
 * The top block's band once the grid scrolls: from [top] (the top row's foot, where its own ground ends; above the
 * body's top where the row is shorter than the body's room) the rows' ground, black at [MENU_TOP_ROW_ALPHA] as the top row's, to [viewTop], then
 * the 20 dp fade from it to clear. Under a top row it starts on the pixel the row's ground reports as its foot, so the
 * two neither leave a seam nor overlap.
 */
@Composable
internal fun HomeTopFade(viewTop: Float, modifier: Modifier = Modifier, top: Float = 0f) {
    val row = LocalNxColors.current.background.copy(alpha = rowGroundAlpha())   // role: the top and bottom rows' ground
    val edges = LocalRowEdges.current
    var bodyTop by remember { mutableFloatStateOf(Float.NaN) }
    Box(modifier.fillMaxWidth().onGloballyPositioned { bodyTop = it.positionInWindow().y }) {
        Column(
            Modifier.fillMaxWidth().offset {
                val foot = edges.topRowFoot - bodyTop
                IntOffset(0, if (top != 0f && foot.isFinite()) foot.roundToInt() else top.dp.roundToPx())
            },
        ) {
            Box(Modifier.fillMaxWidth().height((viewTop - top).coerceAtLeast(0f).dp).background(row))
            // role: the scroll fade's clear end
            Box(Modifier.fillMaxWidth().height(HOME_FADE.dp).drawWithCache { onDrawBehind(ditheredVerticalGradient(smoothFadeStops(row, row.alpha, 0f), 0f, size.height)) })
        }
    }
}

/** A day not played this month: plainly there, a step over a day to come and under the least-played day. */
internal const val MONTH_IDLE = 0.1f

/**
 * This month's day grid: [cells] 7 a row, [cell] across, [gap] apart. Played days in the ink at their level, or in the
 * accent when [lit] (three times as strong, so the accent reads); days to come and idle days barely there, in the ink.
 */
@Composable
internal fun HomeMonthGrid(cells: List<HomeMonthCell>, lit: Boolean, cell: Dp, gap: Dp, modifier: Modifier = Modifier) {
    val ink = LocalNxColors.current.listText
    val accent = LocalNxColors.current.accent
    Canvas(modifier) {
        val c = cell.toPx()
        val g = gap.toPx()
        cells.forEachIndexed { i, m ->
            val color = when {
                m.future -> ink.copy(alpha = m.level)   // role: a day still to come
                m.level <= 0f -> ink.copy(alpha = MONTH_IDLE)   // role: a day with no play
                lit -> accent.copy(alpha = (m.level * 3f).coerceAtMost(1f))   // role: a played day, the card selected
                else -> ink.copy(alpha = m.level)   // role: a played day, by its play time
            }
            drawRoundRect(color, Offset((i % 7) * (c + g), (i / 7) * (c + g)), Size(c, c), CornerRadius(c * 0.2f))
        }
    }
}

/**
 * The TV dock on the tab row: the pinned tools among [rows] from [end] as 56 dp squares from the left, then the This month
 * and Most played chips (absent when Home stats is off) at the right; with no tools the chips start at the left.
 */
@Composable
internal fun BoxScope.HomeDock(
    rows: List<MainRow>, end: Int, view: HomeView, stats: HomeStats, cells: List<HomeMonthCell>, mostArt: String?,
    selection: () -> Int, u: HomeUnits, onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?,
) {
    val tools = (end until rows.size).filter { rows[it] != MainRow.MonthCard && rows[it] != MainRow.MostPlayedCard }
    val monthRow = rows.indexOf(MainRow.MonthCard).takeIf { it >= end }
    val mostRow = rows.indexOf(MainRow.MostPlayedCard).takeIf { it >= end }
    val strip = view.strip
    val mostName = homeTopName(MainRow.MostPlayedCard, stats)
    val top = homeDockTop(u)
    tools.forEachIndexed { k, i ->
        val row = rows.getOrNull(i) ?: return@forEachIndexed
        HomeLitSquare(i, selection) { lit ->
            HomeStripSquare(row, lit, HOME_DOCK_SQUARE.dp, 10.dp, Modifier.offset((u.insetStart + k * (HOME_DOCK_SQUARE + HOME_GAP)).dp, top.dp).homeTaps(i, selection, onSelect, onOpen, onLongPress))
        }
    }
    val chipsX = if (tools.isEmpty()) u.insetStart else u.w - u.insetEnd - 2 * HOME_DOCK_CHIP_W - HOME_GAP
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    if (monthRow != null && strip != null) HomeLitSquare(monthRow, selection) { lit ->
        Row(
            Modifier.offset(chipsX.dp, top.dp).size(HOME_DOCK_CHIP_W.dp, HOME_DOCK_SQUARE.dp).homeFrame(lit, 10.dp)
                .homeTaps(monthRow, selection, onSelect, onOpen, onLongPress).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            HomeMonthGrid(cells, lit, 4.5.dp, 1.5.dp, Modifier.size(41.dp, 35.dp))
            Column {
                Text(strip.played, color = colors.listText, fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 20.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(listOfNotNull("This month", homeMonthAchievements(strip)).joinToString(" · "), color = colors.hint, fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, lineHeight = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
    if (mostRow != null) HomeLitSquare(mostRow, selection) { lit ->
        Row(
            Modifier.offset((chipsX + HOME_DOCK_CHIP_W + HOME_GAP).dp, top.dp).size(HOME_DOCK_CHIP_W.dp, HOME_DOCK_SQUARE.dp).homeFrame(lit, 10.dp)
                .homeTaps(mostRow, selection, onSelect, onOpen, onLongPress),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(Modifier.width(76.dp).fillMaxHeight().clip(RoundedCornerShape(topStart = 10.dp, bottomStart = 10.dp))) {
                InView { AsyncImage(mostArt, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
            }
            Column(Modifier.padding(end = 12.dp)) {
                Text(mostName.orEmpty(), color = colors.listText, fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(listOfNotNull("Most played", strip?.most?.time).joinToString(" · "), color = colors.hint, fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, lineHeight = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
