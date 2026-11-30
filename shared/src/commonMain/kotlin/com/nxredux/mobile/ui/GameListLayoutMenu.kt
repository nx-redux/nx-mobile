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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nxredux.mobile.ui.nx.LayoutGlyph
import com.nxredux.mobile.ui.nx.LocalNxColors
import com.nxredux.mobile.ui.nx.LocalNxFont
import com.nxredux.mobile.ui.nx.MENU_TAB_ROW_HEIGHT
import com.nxredux.mobile.ui.nx.NxButton
import com.nxredux.mobile.ui.nx.TOP_ICON_INSET
import com.nxredux.mobile.ui.nx.nxModalButton
import com.nxredux.mobile.ui.nx.nxPageInset

/** A glyph cell's side: a finger's target. */
private val CELL = 44.dp

/** The glyph inside its cell. */
private val GLYPH = 24.dp

/** The mark under the layout in use. */
private val CURRENT_MARK_W = 16.dp
private val CURRENT_MARK_H = 2.dp

/** The least room the layout menu keeps from each side of the screen. */
private val MENU_SIDE_MARGIN = 16.dp

/** The dropdown's columns for [count] choices: one row up to five, past that three wide (the game lists' nine as 3 × 3). */
internal fun layoutMenuColumns(count: Int): Int = if (count > 5) 3 else count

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
 * The Layout icon's dropdown, under the title row's icons at the page's top right: the [choices]
 * ([GameListLayouts.choices]) as glyphs in a grid ([layoutMenuColumns] wide), [current] (the one in use) marked under its
 * glyph, [highlighted] (the d-pad's) on the accent pill and named in the one caption line under the grid. A tap picks a
 * choice ([onPick]); a tap anywhere else closes it ([onDismiss]), as B does.
 */
@Composable
fun GameListLayoutMenu(choices: List<GameListLayout>, current: Int, highlighted: Int, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    if (choices.isEmpty()) return
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    val columns = layoutMenuColumns(choices.size)
    val named = highlighted.coerceIn(choices.indices)
    // A tap gesture, not clickable: no full-screen ripple. Taps inside the panel stay there.
    BoxWithConstraints(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { onDismiss() } }) {
        Column(
            Modifier.align(Alignment.TopEnd)
                .padding(top = MENU_TAB_ROW_HEIGHT, end = nxPageInset().end - TOP_ICON_INSET)
                // as wide as the grid or the longest caption, never past the screen less a margin each side
                .widthIn(max = (maxWidth - MENU_SIDE_MARGIN * 2).coerceAtLeast(CELL)).width(IntrinsicSize.Max)
                .background(colors.modalPanel, RoundedCornerShape(16.dp))
                .pointerInput(Unit) { detectTapGestures { } }
                .padding(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            choices.indices.chunked(columns).forEach { row ->
                Row {
                    row.forEach { i ->
                        val lit = i == highlighted
                        val ink = if (lit) colors.onAccent else colors.listText
                        Box(
                            Modifier.size(CELL)
                                .semantics { contentDescription = choices[i].label; role = Role.Button; selected = i == current }
                                .pointerInput(i) { detectTapGestures { onPick(i) } }
                                .padding(2.dp)
                                .background(if (lit) colors.accent else Color.Transparent, RoundedCornerShape(50)),
                            contentAlignment = Alignment.Center,
                        ) {
                            LayoutGlyph(choices[i].glyph, ink, GLYPH)
                            if (i == current) {
                                Box(
                                    Modifier.align(Alignment.BottomCenter).padding(bottom = 3.dp)
                                        .size(CURRENT_MARK_W, CURRENT_MARK_H)
                                        .background(if (lit) colors.onAccent else colors.accent, RoundedCornerShape(50)),
                                )
                            }
                        }
                    }
                }
            }
            // Every label laid out, only the named one shown: the panel keeps the longest one's width as the d-pad moves.
            Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), contentAlignment = Alignment.Center) {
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
