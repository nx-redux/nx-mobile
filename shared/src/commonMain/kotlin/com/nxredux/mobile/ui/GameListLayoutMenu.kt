package com.nxredux.mobile.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nxredux.mobile.ui.nx.LayoutGlyph
import com.nxredux.mobile.ui.nx.LocalNxColors
import com.nxredux.mobile.ui.nx.LocalNxFont
import com.nxredux.mobile.ui.nx.MENU_TAB_ROW_HEIGHT
import com.nxredux.mobile.ui.nx.NxButton
import com.nxredux.mobile.ui.nx.NxColors
import com.nxredux.mobile.ui.nx.TOP_ICON_INSET
import com.nxredux.mobile.ui.nx.nxModalButton
import com.nxredux.mobile.ui.nx.nxPageInset
import com.nxredux.mobile.ui.nx.nxScrollFade

/** A glyph cell's side: a finger's target. */
private val CELL = 44.dp

/** The glyph inside its cell. */
private val GLYPH = 24.dp

/** A layout glyph's ink: on the accent pill where the pad is ([lit]), else bright for the layout [inUse] and dim for the rest. */
internal fun layoutGlyphInk(colors: NxColors, lit: Boolean, inUse: Boolean): Color = when {
    lit -> colors.onAccent
    inUse -> colors.listText
    else -> colors.inkDim
}

/** The least room the layout menu keeps from each side of the screen. */
private val MENU_SIDE_MARGIN = 16.dp

/** The dropdown's columns for [count] choices: one row up to five, past that three wide (the game lists' nine as 3 × 3). */
internal fun layoutMenuColumns(count: Int): Int = if (count > 5) 3 else count

/** The scroll offset that shows the row spanning [top] to [bottom] in a [viewport]-tall window now at [scroll]: unchanged when it is in view, else the least move. */
internal fun scrollToShow(scroll: Int, viewport: Int, top: Int, bottom: Int): Int = when {
    top < scroll -> top
    bottom > scroll + viewport -> (bottom - viewport).coerceAtLeast(0)
    else -> scroll
}

/**
 * The cell the d-pad's [button] moves to from [index] in a grid of [count] choices, [columns] wide: one step in its
 * direction, staying put at an edge (no wrap) or where the row below has no cell under it; other buttons stay put.
 */
internal fun layoutMenuMove(index: Int, count: Int, columns: Int, button: NxButton): Int {
    val col = index % columns
    return when (button) {
        NxButton.LEFT -> if (col > 0) index - 1 else index
        NxButton.RIGHT -> if (col < columns - 1 && index + 1 < count) index + 1 else index
        NxButton.UP -> if (index - columns >= 0) index - columns else index
        NxButton.DOWN -> if (index + columns < count) index + columns else index
        else -> index
    }
}

/**
 * The Layout icon's dropdown, under the page's icons at its top right ([top]): the [choices]
 * ([GameListLayouts.choices]) as glyphs in a grid ([layoutMenuColumns] wide), [current] (the one in use) the bright glyph
 * ([layoutGlyphInk]), [highlighted] (the d-pad's) on the accent pill and named in the one caption line under the grid. With
 * [rows] the choices are rows named by their labels instead (the art types, which have no glyph). A tap picks a
 * choice ([onPick]); a tap anywhere else goes back ([onDismiss]), as B does.
 */
@Composable
fun GameListLayoutMenu(
    choices: List<GameListLayout>, current: Int, highlighted: Int, onPick: (Int) -> Unit, onDismiss: () -> Unit,
    rows: Boolean = false,
    top: Dp = MENU_TAB_ROW_HEIGHT,   // the icons' row's bottom: the main menu's ([MENU_ICONS_TOP] + [MENU_ICONS_ROW]) sit lower
) {
    if (choices.isEmpty()) return
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    val columns = if (rows) 1 else layoutMenuColumns(choices.size)
    val named = highlighted.coerceIn(choices.indices)
    val scroll = rememberScrollState()
    val rowSpans = remember(choices.size) { IntArray(choices.size * 2) }   // each row's top and bottom in the scrolled column
    val viewport = remember { intArrayOf(0) }
    var measured by remember { mutableIntStateOf(0) }   // bumps when a row or the window measures differently, so the scroll follows the first layout too
    // The pad's row stays in view as it moves (the art types' seven rows outgrow a short or large-text screen).
    LaunchedEffect(highlighted, rows, measured) {
        if (rows && named * 2 + 1 < rowSpans.size && rowSpans[named * 2 + 1] > 0) {
            scroll.scrollTo(scrollToShow(scroll.value, viewport[0], rowSpans[named * 2], rowSpans[named * 2 + 1]))
        }
    }
    // A tap gesture, not clickable: no full-screen ripple. Taps inside the panel stay there.
    BoxWithConstraints(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { onDismiss() } }) {
        Column(
            Modifier.align(Alignment.TopEnd)
                .padding(top = top, end = nxPageInset().end - TOP_ICON_INSET)
                // as wide as the grid or the longest caption, never past the screen less a margin each side
                .widthIn(max = (maxWidth - MENU_SIDE_MARGIN * 2).coerceAtLeast(CELL)).width(IntrinsicSize.Max)
                .heightIn(max = (maxHeight - top - MENU_SIDE_MARGIN).coerceAtLeast(CELL))
                .background(colors.modalPanel, RoundedCornerShape(16.dp))
                .pointerInput(Unit) { detectTapGestures { } }
                .padding(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (rows) Column(
                Modifier.onGloballyPositioned { if (viewport[0] != it.size.height) { viewport[0] = it.size.height; measured++ } }.nxScrollFade(scroll).verticalScroll(scroll),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) { choices.indices.forEach { i ->
                val lit = i == highlighted
                Text(
                    choices[i].label, color = layoutGlyphInk(colors, lit, inUse = i == current), fontFamily = font, fontSize = nxModalButton(),
                    fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                        .onGloballyPositioned {
                            val top = it.positionInParent().y.toInt()
                            if (rowSpans[i * 2] != top || rowSpans[i * 2 + 1] != top + it.size.height) {
                                rowSpans[i * 2] = top; rowSpans[i * 2 + 1] = top + it.size.height; measured++
                            }
                        }
                        .semantics { role = Role.Button; selected = i == current }
                        .pointerInput(i) { detectTapGestures { onPick(i) } }
                        .background(if (lit) colors.accent else Color.Transparent, RoundedCornerShape(50))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                )
            } } else choices.indices.chunked(columns).forEach { row ->
                Row {
                    row.forEach { i ->
                        val lit = i == highlighted
                        Box(
                            Modifier.size(CELL)
                                .semantics { contentDescription = choices[i].label; role = Role.Button; selected = i == current }
                                .pointerInput(i) { detectTapGestures { onPick(i) } }
                                .padding(2.dp)
                                .background(if (lit) colors.accent else Color.Transparent, RoundedCornerShape(50)),
                            contentAlignment = Alignment.Center,
                        ) {
                            LayoutGlyph(choices[i].glyph, layoutGlyphInk(colors, lit, inUse = i == current), GLYPH)
                        }
                    }
                }
            }
            // Every label laid out, only the named one shown: the panel keeps the longest one's width as the d-pad moves.
            if (!rows) Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), contentAlignment = Alignment.Center) {
                choices.forEachIndexed { i, layout ->
                    Text(
                        layout.label, color = colors.listText, fontFamily = font, fontSize = nxModalButton(), fontWeight = FontWeight.SemiBold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                        modifier = if (i == named) Modifier else Modifier.alpha(0f).clearAndSetSemantics { },   // role: an unseen label holding the caption's width
                    )
                }
            }
        }
    }
}
