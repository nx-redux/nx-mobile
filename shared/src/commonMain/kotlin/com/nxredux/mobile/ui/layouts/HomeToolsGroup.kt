package com.nxredux.mobile.ui.layouts

import com.nxredux.mobile.ui.MainRow
import com.nxredux.mobile.ui.homeGridEnd
import com.nxredux.mobile.ui.homeStripRow
import com.nxredux.mobile.ui.pad.NxButton
import com.nxredux.mobile.ui.components.NX_TILE_SHAPE
import com.nxredux.mobile.ui.theme.LocalNxColors
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The squares in the pinned tools' group, two a row; more tools than that go behind "+N" in its last one. */
internal const val HOME_GROUP_MAX = 4

/**
 * Grid and Carousel Home's cards over its [rows] rows: a row each, but the pinned tools' rows ([group], empty with none)
 * together one card, the 2×2 group ([HomeToolsGroup]). The selection stays a row, so each tool is selected on its own.
 */
internal data class HomeCards(val rows: Int, val group: IntRange = IntRange.EMPTY) {
    private val folded = (group.last - group.first).coerceAtLeast(0)
    val count: Int = rows - folded
    val tools: Int = if (group.isEmpty()) 0 else folded + 1
    /** The group's card; -1 with no tools. */
    val groupCard: Int = if (group.isEmpty()) -1 else group.first

    /** The card [row] is on. */
    fun cardOf(row: Int): Int = when {
        group.isEmpty() || row < group.first -> row
        row in group -> group.first
        else -> row - folded
    }

    /** [card]'s row; the group's first tool. */
    fun rowOf(card: Int): Int = if (group.isEmpty() || card <= group.first) card else card + folded

    /** [items], Home's rows, a value for each card: the group's from its first tool. */
    fun <T> map(items: List<MainRow>, value: (MainRow) -> T): List<T> = List(count) { value(items[rowOf(it)]) }

    /** The row [button] lands on as it reaches [card]; in the group, [right]: from the right of its middle ([homeGroupEntry]). */
    fun enter(card: Int, button: NxButton, right: Boolean = false): Int =
        if (card == groupCard) group.first + homeGroupEntry(tools, button, right) else rowOf(card)
}

/** The cards of Home's [rows]: on a tablet ([tv]), whose tools are in the dock, the rows before it, one card each. */
internal fun homeCards(rows: List<MainRow>, tv: Boolean): HomeCards {
    if (tv) return HomeCards(homeGridEnd(rows, tv = true))
    val first = rows.indexOfFirst(::homeStripRow)
    return if (first < 0) HomeCards(rows.size) else HomeCards(rows.size, first..rows.indexOfLast(::homeStripRow))
}

/** The square [button] goes to from [slot] in a group of [tools]; null where it leaves the group. DOWN over an empty place goes to the last tool. */
internal fun homeGroupStep(slot: Int, tools: Int, button: NxButton): Int? = when (button) {
    NxButton.LEFT -> (slot - 1).takeIf { slot % 2 == 1 }
    NxButton.RIGHT -> (slot + 1).takeIf { slot % 2 == 0 && it < tools }
    NxButton.UP -> (slot - 2).takeIf { it >= 0 }
    NxButton.DOWN -> (slot + 2).coerceAtMost(tools - 1).takeIf { slot < 2 && tools > 2 }
    else -> null
}

/**
 * The square [button] enters a group of [tools] at: the side it comes from, so LEFT the right-hand one, DOWN a top one
 * and UP a bottom one, on the [right] of the middle or not; a place with no tool gives way to the last tool.
 */
internal fun homeGroupEntry(tools: Int, button: NxButton, right: Boolean): Int {
    val col = if (button == NxButton.LEFT || (right && button != NxButton.RIGHT)) 1 else 0
    return ((if (button == NxButton.UP && tools > 2) 2 else 0) + col).coerceAtMost(tools - 1)
}

/**
 * The pinned tools' group in one card's box ([modifier]'s): Home's [rows] in [group] as two lines of two, [gap]
 * apart, filling it, a square each where the box is square, on the page's black over any Backdrop picture. A place past the last tool stays empty.
 */
@Composable
internal fun HomeToolsGroup(
    rows: List<MainRow>, group: IntRange, selection: () -> Int,
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?, modifier: Modifier,
    gap: Dp = HOME_GAP.dp,
) {
    val ground = LocalNxColors.current.background
    BoxWithConstraints(modifier) {
        val w = (maxWidth - gap) / 2
        val h = (maxHeight - gap) / 2
        group.forEachIndexed { slot, i ->
            val row = rows.getOrNull(i) ?: return@forEachIndexed
            HomeLitSquare(i, selection) { lit ->
                HomeStripSquare(
                    row, lit, w, height = h,
                    modifier = Modifier.offset((w + gap) * (slot % 2), (h + gap) * (slot / 2)).homeTaps(i, selection, onSelect, onOpen, onLongPress)
                        .background(ground, NX_TILE_SHAPE),
                )
            }
        }
    }
}
