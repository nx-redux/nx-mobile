package com.nxredux.mobile.ui.layouts

import com.nxredux.mobile.ui.components.swipeRubber
import com.nxredux.mobile.ui.components.swipeSettleVelocity
import com.nxredux.mobile.settings.GridArt
import com.nxredux.mobile.ui.MENU_TOP_ROW_ALPHA
import com.nxredux.mobile.ui.MainRow
import com.nxredux.mobile.ui.components.HOME_RING_OUT
import com.nxredux.mobile.ui.components.MENU_TAB_ROW_HEIGHT
import com.nxredux.mobile.ui.mainRowLaunchesGame
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** The shortest fade tiles move under, dp, and the scroll from rest it comes in over. */
private const val HOME_FADE_MIN = 36f
private const val HOME_FADE_REACH_OVER = 24f
/** The most a pull past an end moves the grid, dp. */
private const val HOME_PULL_GIVE = 64f

/** The gap between Home Grid's tiles on a small screen; [HOME_GAP] on every other. */
private const val HOME_GAP_SMALL = 10f
/** The least black kept over and under Home Grid's block, so it reads as one group: more on an upright screen. */
private const val HOME_SKY = 25f
private const val HOME_SKY_UPRIGHT = 60f
/** The games across: this many at least, and no tile wider than [HOME_TILE_MAX]. */
private const val HOME_ACROSS_MIN = 3
private const val HOME_TILE_MAX = 160f
/** No column is added once tiles would be narrower than this. */
private const val HOME_TILE_MIN = 64f
/** A small screen's tiles: at most this share of its room, so the next row shows under the first. */
private const val HOME_SMALL_TILE_SHARE = 0.6f
/** Between the name and a small screen's first row, and the depth its rows fade over above the hints. */
private const val HOME_SMALL_SKY = 14f
private const val HOME_SMALL_FADE = 45f
/** The share of the free height over the block: the middle, or on an upright phone a little higher. */
private const val HOME_BLOCK_AT = 0.5f
private const val HOME_BLOCK_AT_UPRIGHT = 0.4f
/** The rows a page shows at least: the big tile's two. */
private const val HOME_PAGE_ROWS = 2
/** Browse all games on a row of its own: a bar, or upright a card its two lines fit in. */
private const val HOME_BROWSE_BAR_H = 56f
private const val HOME_BROWSE_CARD_H = 96f

private fun upright(w: Float, h: Float): Boolean = h > w * 1.2f

/** Home Grid's room for its tiles in [u]'s body, from the details' foot to the bottom row's (a tablet's dock's) top. */
internal fun homeGridFoot(u: HomeUnits): Float = if (u.face == HomeFace.TV) homeTvDetailsFoot(u) else homeDetailsTop(u) + homeDetailsHeight(u)

internal fun homeGridBottom(u: HomeUnits): Float = if (u.face == HomeFace.TV) homeDockTop(u) else homeViewBottom(u)

/**
 * The room the tiles are sized for: with the bottom row's height kept on a framed screen even while its hints are hidden,
 * so Button hints never resizes a tile. A touch-only screen never has the row.
 */
private fun homeSizingRoom(u: HomeUnits): Float {
    val framed = u.row < MENU_TAB_ROW_HEIGHT.value
    return homeGridBottom(if (framed) u.copy(hints = true) else u) - homeGridFoot(u)
}

/**
 * Home Grid's units on [base], a frame's [homeUnits] without its columns: the fewest games across whose tile is no wider
 * than [HOME_TILE_MAX] and whose two rows leave [HOME_SKY] over and under them. A small screen has no room for
 * two rows of squares: one is whole there, the next showing under it ([homeRowsPeek]).
 */
internal fun homeGridUnits(base: HomeUnits): HomeUnits {
    val gap = if (base.smallFacts) HOME_GAP_SMALL else HOME_GAP
    val width = base.w - base.insetStart - base.insetEnd
    val room = homeSizingRoom(base)
    fun tile(across: Int) = (width - (across - 1) * gap) / across
    fun fits(t: Float) = if (base.smallFacts) t <= room * HOME_SMALL_TILE_SHARE else t <= HOME_TILE_MAX && 2 * t + gap <= room - 2 * HOME_SKY
    var across = HOME_ACROSS_MIN
    while (!fits(tile(across)) && tile(across + 1) >= HOME_TILE_MIN) across++
    val cols = across * 2
    val u = base.copy(cols = cols, unit = (width - (cols - 1) * gap) / cols, gap = gap)
    if (base.landscape) {
        var wide = gamesGridUnits(u, GridArt.LANDSCAPE)
        // Its tiles are half as tall as wide: more across until two rows are clear of the name and the hints.
        while (2 * wide.span(2) + gap > room - 2 * (HOME_RING_OUT + 1f) && wide.span(4) > HOME_TILE_MIN) {
            val more = wide.cols + 4
            wide = wide.copy(cols = more, unit = (width - (more - 1) * gap) / more)
        }
        return wide
    }
    return u
}

/** Whether [u] shows one whole row and the next under it, not whole rows alone: a small screen, but not with Landscape art's low tiles. */
private fun homeRowsPeek(u: HomeUnits): Boolean = u.smallFacts && !u.landscape

/** A game's width in units. */
internal fun homeTileUnits(u: HomeUnits): Int = if (u.landscape) 4 else 2

/** The rows the first tile takes: two, but one on a small screen (twice as wide) and with Landscape art (a game's tile). */
internal fun homeHeroRows(u: HomeUnits): Int = if (u.landscape || u.smallFacts) 1 else 2

/** What an item asks of the grid: [units] wide and [rows] tall; [rest]: what is left of its row ([homePack]). */
data class HomeSpan(val units: Int, val rows: Int = 1, val rest: Boolean = false)

/** The spans of Home Grid's [cards] over its [rows]: the first game the big tile, Browse all games the rest of the last row. */
internal fun homeSpans(rows: List<MainRow>, cards: HomeCards, u: HomeUnits): List<HomeSpan> = List(cards.count) { i ->
    val row = rows[cards.rowOf(i)]
    when {
        i == 0 && (mainRowLaunchesGame(row) || row == MainRow.PickAGame) -> HomeSpan(4, homeHeroRows(u))
        row == MainRow.AllGames -> HomeSpan(homeTileUnits(u), rest = true)
        else -> HomeSpan(homeTileUnits(u))
    }
}

/**
 * [spans] in reading order on [cols] columns, round the taller first item. An item that does not fit starts the next row.
 * A [HomeSpan.rest] item beside the first is a plain tile; further down it takes what is left of its row, or with nothing
 * left a whole row.
 */
internal fun homePack(spans: List<HomeSpan>, cols: Int): List<HomeCell> {
    val hero = spans.firstOrNull() ?: return emptyList()
    fun start(row: Int) = if (row in 1 until hero.rows) hero.units else 0
    var row = 0
    var col = 0
    return spans.mapIndexed { i, s ->
        if (col > start(row) && col + s.units > cols) { row++; col = start(row) }
        // The big tile as wide as the grid leaves nothing beside it.
        while (start(row) + s.units > cols && row in 1 until hero.rows) { row++; col = start(row) }
        val units = if (s.rest && row >= hero.rows) cols - col else s.units
        HomeCell(i, col, row, units, s.rows).also {
            col += units
            if (col >= cols) { row++; col = start(row) }
        }
    }
}

/**
 * A grid's rows on [u], [tileH] tall a [pitch] apart from [top], and how they scroll: by whole rows, [page] of them in view
 * between [foot] (the details' foot) and [bottom] (the bottom row's or a dock's top). With [peek] only one is whole, and the
 * grid ends with its last row just over the hints instead.
 */
internal abstract class GridPlan(val u: HomeUnits) {
    val tileH: Float = u.span(2)
    val pitch: Float = tileH + u.gap
    abstract val rows: Int
    abstract val foot: Float
    abstract val bottom: Float
    abstract val peek: Boolean
    abstract val page: Int
    abstract val top: Float
    /** How far the grid scrolls, dp. */
    abstract val scrollEnd: Float
    /** The rows the first tile takes: no scroll rests inside it. */
    protected open val heroRows: Int get() = 1
    /** A tablet's details over the grid, black behind them, and its dock under it. */
    protected abstract val details: Boolean
    protected abstract val dock: Boolean

    /** The foot of the rows in view. */
    val blockEnd: Float get() = top + min(page, rows) * pitch - u.gap
    /** How far over the body the grid is drawn: to the screen's top, under a top row. */
    val lift: Float = homeTopRowRoom(u)
    /** The grid's end: the screen's, or a dock's margin. */
    val end: Float get() = if (dock) bottom - HOME_STRIP_MARGIN else u.h

    open fun height(c: HomeCell): Float = c.rows * pitch - u.gap

    fun y(c: HomeCell): Float = top + c.row * pitch

    /** The nearest row the grid can rest at: never one inside the big tile. */
    protected fun rest(row: Int, down: Boolean): Int = if (row in 1 until heroRows) (if (down) heroRows else 0) else row

    /** The row at the top with the grid scrolled to its end: with [peek] partly under the name. */
    val lastTop: Int get() = ceil(scrollEnd / pitch - ROUNDING).toInt()

    /** The scroll that rests with [row] at the top. */
    fun offset(row: Int): Float = min(row * pitch, scrollEnd)
    /** Where the grid is drawn for a finger's [scroll]: the same, but less and less past an end, never [HOME_PULL_GIVE]. */
    fun shown(scroll: Float): Float = swipeRubber(scroll, 0f, scrollEnd, HOME_PULL_GIVE)

    /** The row at the top once [c] is selected, [from] the one there now: moved only as far as shows all of [c]. */
    fun topRow(c: HomeCell, from: Int): Int {
        val last = c.row + c.rows - 1
        val to = when {
            c.row < from -> rest(c.row, down = false)
            last > from + page - 1 -> rest(last - page + 1, down = true)
            else -> from
        }
        return to.coerceIn(0, lastTop)
    }

    /** The row a drag let go at [scroll] dp rests at: the nearer of the two round it. */
    fun nearestTop(scroll: Float): Int {
        val row = floor(scroll / pitch).toInt()
        val over = rest(row.coerceIn(0, lastTop), down = false)
        val under = rest((row + 1).coerceIn(0, lastTop), down = true)
        return if (abs(offset(under) - scroll) < abs(offset(over) - scroll)) under else over
    }

    /** How strong [bottomFade] is at [scroll]: whole, but with [peek], where it lies over the last row, gone with the last rows. */
    fun bottomShown(scroll: Float): Float =
        if (peek) ((scrollEnd - scroll) / if (scrollEnd > 0f) min(pitch, scrollEnd) else HOME_PULL_GIVE).coerceIn(0f, 1f) else 1f

    /**
     * The black over [c] with the grid scrolled to [scroll]: even over the whole tile and growing as it leaves the page, to
     * [HOME_NEXT_ROW_ALPHA] once it is out. The screen's own fades are only what is left, so none cuts a moving tile in two.
     */
    fun dim(c: HomeCell, scroll: Float): Float {
        val above = top - (y(c) - scroll)
        val below = if (peek) 0f else y(c) - scroll + height(c) - blockEnd
        return HOME_NEXT_ROW_ALPHA * (max(above, below) / (height(c) + u.gap)).coerceIn(0f, 1f)
    }

    /**
     * How far, dp, a fade with [room] of its own reaches into the page at [scroll]: enough for [HOME_FADE_MIN] in all while
     * the grid moves, or tiles would run into an edge under the name or, with rows down to the hints, over those; nothing at rest, where it would shade the first row.
     */
    private fun reach(room: Float, scroll: Float): Float =
        (HOME_FADE_MIN - room).coerceAtLeast(0f) * (cut(scroll) / HOME_FADE_REACH_OVER).coerceAtMost(1f)

    /** How far, dp, [scroll] is from where no row is cut. */
    protected open fun cut(scroll: Float): Float = abs(offset(nearestTop(scroll)) - scroll)

    /** The black over the rows above the page, on top of their [dim]: (dp, alpha) from the screen's top to the first of them. */
    fun topFade(scroll: Float): List<Pair<Float, Float>> = max(foot, top - u.gap).let { it + reach(it - foot, scroll) }.let { end ->
        if (details) listOf(-lift to 1f, foot to 1f, end to 0f)
        else listOf(-lift to 1f, u.edge - lift to overDim(HOME_EDGE_ALPHA), foot to overDim(MENU_TOP_ROW_ALPHA), end to 0f)
    }

    /** The same over the rows below the page, to the screen's foot (over a dock: its margin). */
    fun bottomFade(scroll: Float): List<Pair<Float, Float>> =
        if (peek) listOf(bottom - HOME_SMALL_FADE to 0f, bottom to HOME_EDGE_ALPHA, u.h to 1f)
        else if (dock) listOf(blockEnd + u.gap - reach(end - blockEnd - u.gap, scroll) to 0f, end to 1f, u.h to 1f)
        else listOf((blockEnd + u.gap).let { it - reach((if (it < bottom) u.h else bottom) - it, scroll) } to 0f, bottom to overDim(MENU_TOP_ROW_ALPHA), u.h - u.edge to overDim(HOME_EDGE_ALPHA), u.h to 1f)
}

/** Home Grid laid out on [u]: its [cells]. It never rests with the big tile cut. */
internal class HomeGridPlan(u: HomeUnits, val cells: List<HomeCell>) : GridPlan(u) {
    override val rows: Int = cells.maxOfOrNull { it.row + it.rows } ?: 0
    override val heroRows: Int = cells.firstOrNull()?.rows ?: 1
    override val foot: Float = homeGridFoot(u)
    override val bottom: Float = homeGridBottom(u)
    override val peek: Boolean = homeRowsPeek(u)
    override val details: Boolean get() = u.face == HomeFace.TV
    override val dock: Boolean get() = u.face == HomeFace.TV
    private val high = u.face == HomeFace.HANDHELD && upright(u.w, u.h)
    override val page: Int = if (peek) 1 else run {
        val sky = if (upright(u.w, u.h)) HOME_SKY_UPRIGHT else HOME_SKY
        max(HOME_PAGE_ROWS, floor((homeSizingRoom(u) - 2 * sky + u.gap) / pitch + ROUNDING).toInt())
    }

    /** [c]'s height: Browse all games on a row of its own is a bar. */
    override fun height(c: HomeCell): Float = when {
        c.rows > 1 -> super.height(c)
        c.row > 0 && c.col == 0 && c.units == u.cols -> if (high) HOME_BROWSE_CARD_H else HOME_BROWSE_BAR_H
        else -> tileH
    }

    private val blockH: Float =
        if (rows > page) page * pitch - u.gap else cells.maxOfOrNull { it.row * pitch + height(it) } ?: 0f
    override val top: Float = foot + if (peek) HOME_SMALL_SKY else max(HOME_RING_OUT + 1f, (bottom - foot - blockH) * if (high) HOME_BLOCK_AT_UPRIGHT else HOME_BLOCK_AT)
    override val scrollEnd: Float =
        if (peek) max(0f, (cells.maxOfOrNull { y(it) + height(it) } ?: top) - (bottom - HOME_STRIP_MARGIN))
        else if (rows <= page) 0f else rest(rows - page, down = true) * pitch
}

/**
 * A game list's or a tab's grid on [u]: [rows] of like tiles, as many whole ones in view as fit. They start under the
 * name, [HOME_SKY] at most, and the next row shows in what is left at the foot; [centred] (Apps) sets rows that all fit in
 * the middle. [details]: a tablet's over a game list.
 */
internal class ListGridPlan(u: HomeUnits, override val rows: Int, override val details: Boolean = false, centred: Boolean = false) : GridPlan(u) {
    override val foot: Float = if (details) homeTvGridTop(u) - HOME_RING_OUT - 1f else homeDetailsTop(u) + homeDetailsHeight(u)
    override val bottom: Float = homeViewBottom(u)
    override val dock: Boolean get() = false
    private val fit: Int = floor((bottom + LIST_FOOT_OVER - foot - HOME_RING_OUT - 1f + u.gap) / pitch + ROUNDING).toInt()
    override val page: Int = max(1, fit)
    override val peek: Boolean = fit < 2 && rows > 1
    private val spare: Float = bottom - foot - (min(page, rows) * pitch - u.gap)
    override val top: Float = foot + when {
        peek -> HOME_SMALL_SKY
        centred && rows <= page -> spare / 2
        // Tight rows keep their distance from the name first: the next row shows under the hints anyway.
        else -> (spare / 2).coerceIn(min(HOME_NAME_GAP, spare), HOME_SKY)
    }.coerceAtLeast(HOME_RING_OUT + 1f)
    override val scrollEnd: Float =
        if (peek) max(0f, top + rows * pitch - u.gap - (bottom - HOME_STRIP_MARGIN)) else max(0, rows - page) * pitch

    /** With [peek] the last rest cuts a large tile under the name, as a moving grid does. */
    override fun cut(scroll: Float): Float = if (peek) abs((scroll / pitch).roundToInt() * pitch - scroll) else super.cut(scroll)

    /** The rows drawn at [scroll]: those in view and one more each way. */
    fun rowsShown(scroll: Float): IntRange {
        val first = floor((scroll - top - tileH - lift) / pitch).toInt()
        val last = floor((scroll + end - top) / pitch).toInt() + 1
        return first.coerceAtLeast(0)..last.coerceAtMost(rows - 1)
    }
}

/** The alpha that over a tile out of the page ([GridPlan.dim]) comes to [alpha] in all. */
private fun overDim(alpha: Float): Float = 1f - (1f - alpha) / (1f - HOME_NEXT_ROW_ALPHA)

/**
 * [stops] (dp, alpha) with a smoothstep between each two, so no stop shows as an edge. A very large font can push the rows
 * past their room: a stop is never drawn before the one it follows.
 */
internal fun homeFadeCurve(stops: List<Pair<Float, Float>>): List<Pair<Float, Float>> = stops.runningReduce { a, b -> max(a.first, b.first) to b.second }.zipWithNext().flatMap { (a, b) ->
    (0 until FADE_STEPS).map { i ->
        val t = i.toFloat() / FADE_STEPS
        a.first + (b.first - a.first) * t to a.second + (b.second - a.second) * t * t * (3f - 2f * t)
    }
} + (stops.maxOf { it.first } to stops.last().second)

private const val FADE_STEPS = 8

/**
 * The speed a pull let go at [from] with [velocity] springs back to [rest] with: on its way out the finger's own, on its way
 * back no more than the spring ([HOME_PULL_OMEGA]) can stop at [rest], or on a page that fits it would swing past the other end.
 */
internal fun homePullVelocity(from: Float, rest: Float, velocity: Float): Float =
    if (velocity * (rest - from) > 0f) swipeSettleVelocity(from, rest, velocity, HOME_PULL_OMEGA) else velocity

/** The pull's spring's frequency, rad/s: its stiffness is the square. */
internal const val HOME_PULL_OMEGA = 20f

/** How far a list's last row in view may stand over the hints' row, whose words sit lower: else a hair too little room costs a whole row. */
private const val LIST_FOOT_OVER = 8f
/** Float slack in a room cut to hold exactly a number of rows. */
private const val ROUNDING = 0.01f
/** The black over a row out of the page, and in all at the screen's frame. */
private const val HOME_NEXT_ROW_ALPHA = 0.62f
private const val HOME_EDGE_ALPHA = 0.96f

/** Home Grid's plan for its [rows] on [u]. */
internal fun homeGridPlan(rows: List<MainRow>, u: HomeUnits): HomeGridPlan =
    HomeGridPlan(u, homePack(homeSpans(rows, homeCards(rows, tv = u.face == HomeFace.TV), u), u.cols))

/**
 * How many games a first run suggests on [u], the big one included: what fills two rows (three upright) beside Show
 * others and, off a tablet, whose dock has it, Browse all games.
 */
internal fun homePickCount(u: HomeUnits): Int {
    val lines = if (upright(u.w, u.h)) 3 else 2
    val across = u.cols / homeTileUnits(u)
    val hero = if (u.landscape) 1 else 2 * homeHeroRows(u)
    val cards = if (u.face == HomeFace.TV) 1 else 2
    return (across * lines - hero - cards + 1).coerceAtLeast(1)
}
