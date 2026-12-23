package com.nxredux.mobile.ui.components

import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import com.nxredux.mobile.ui.theme.NxTextSizes

/**
 * The core of every pill list ([NxList], List Home's [MainListBody], the value picker): a lazy column of [rows], each
 * [pitch] px tall, with the one selection pill gliding behind them ([nxPillGlide]: in [pill], [pillStart] px in; null:
 * no pill, a word list). [identity] names the list for the glide ([rememberNxPillGlide]); [visibleRows]: the whole rows
 * on screen. [shown] false: the selection is elsewhere (Home's strip has it), so no pill and no row selected or lit.
 * [snap]: a touch scroll rests on a row's top ([rememberNxRowSnapFling]).
 *
 * The selection is a lambda and each row gets its selected and lit state as a [State], read where it shows: a selection
 * step recomposes the glide's follower and what reads the rows whose state flipped, never the list. [row] draws one row
 * and reports its pill-content size ([nxPillSize]).
 */
@Composable
internal fun <T> NxPillLazyList(
    rows: List<T>, identity: Any, selection: () -> Int, state: LazyListState, modifier: Modifier, pitch: Int, visibleRows: Int,
    pill: Color?, pillStart: Float = 0f,
    pillRows: Int? = null,   // the row count, where the box can be taller than its rows ([nxPillGlide])
    shown: Boolean = true,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    snap: Boolean = true,
    row: @Composable (i: Int, row: T, selected: State<Boolean>, lit: State<Boolean>, glide: NxPillGlide) -> Unit,
) {
    val glide = rememberNxPillGlide(identity, selection, rows.size, visibleRows)
    val pillModifier = remember(glide, state, pitch, pill, pillStart, pillRows, shown) {
        if (pill == null || !shown) Modifier else Modifier.nxPillGlide(glide, state, pitch, pill, start = pillStart, rows = pillRows)
    }
    // The rows read the selection through this State, each in its own scope: a step recomposes the rows whose selected
    // or lit state changed, not every row on screen.
    val selectionState = rememberUpdatedState(selection)
    val shownState = rememberUpdatedState(shown)
    val drawsPill = pill != null
    LazyColumn(
        modifier.then(pillModifier), state = state, verticalArrangement = verticalArrangement,
        flingBehavior = if (snap) rememberNxRowSnapFling(state) else ScrollableDefaults.flingBehavior(),
    ) {
        itemsIndexed(rows) { i, r ->
            // Unlit (Home's strip has the selection), the row in its place is not the selection: a tap selects it.
            val selected = remember(i) { derivedStateOf { i == selectionState.value() && shownState.value } }
            // On-pill colours follow the gliding pill (none without one).
            val lit = remember(glide, i, drawsPill) { derivedStateOf { drawsPill && i == glide.litIndex && shownState.value } }
            row(i, r, selected, lit, glide)
        }
    }
}

/** Reports a row's pill-content size to [glide] as row [i]'s: the pill is drawn once behind the list, at that size. */
internal fun Modifier.nxPillSize(glide: NxPillGlide, i: Int): Modifier = onSizeChanged { glide.sizes[i] = it }

/**
 * A pill-list row's tap, with no pressed look ([nxPlainTap]): the one tap path ([nxTap]) on row [i], [selected] read
 * at the tap; a long press is [onLongPress]'s.
 */
internal fun Modifier.nxRowTap(
    i: Int, selected: () -> Boolean, tapOpens: (Int) -> Boolean, onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?,
): Modifier = nxPlainTap(onLongPress?.let { lp -> { lp(i) } }) { nxTap(i, selected(), tapOpens(i), onSelect, onOpen) }

/** A row's label and, two spaces after it, its secondary text (a folder, a tag, a count) in [muted] at the secondary size of [size]. */
internal fun nxRowLabel(row: NxRow, muted: Color, size: TextUnit): AnnotatedString = row.secondary?.let { sec ->
    buildAnnotatedString {
        append(row.label); append("  ")
        withStyle(SpanStyle(color = muted, fontSize = NxTextSizes.secondary(size))) { append(sec) }
    }
} ?: AnnotatedString(row.label)
