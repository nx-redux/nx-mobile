package com.nxredux.mobile.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.LayoutCoordinates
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
import androidx.compose.ui.unit.sp
import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.ui.nx.HINT_GLYPH_SIZE
import com.nxredux.mobile.ui.nx.Hint
import com.nxredux.mobile.ui.nx.LAYOUT_GLYPH_HEIGHT
import com.nxredux.mobile.ui.nx.LAYOUT_GLYPH_WIDTH
import com.nxredux.mobile.ui.nx.LayoutGlyph
import com.nxredux.mobile.ui.nx.LocalHintGlyphs
import com.nxredux.mobile.ui.nx.LocalLauncherChrome
import com.nxredux.mobile.ui.nx.LocalNxColors
import com.nxredux.mobile.ui.nx.LocalNxFont
import com.nxredux.mobile.ui.nx.MENU_TAB_ROW_HEIGHT
import com.nxredux.mobile.ui.nx.NxButton
import com.nxredux.mobile.ui.nx.NxColors
import com.nxredux.mobile.ui.nx.NxHintItem
import com.nxredux.mobile.ui.nx.TOP_ICON_INSET
import com.nxredux.mobile.ui.nx.nxModalButton
import com.nxredux.mobile.ui.nx.nxPageInset
import com.nxredux.mobile.ui.nx.nxScrollFade
import com.nxredux.mobile.ui.nx.nxTextScale

/** The least side of the layout menus: a finger's target. */
private val CELL = 44.dp

/** A glyph cell's corners: the cell's own shape, which the accent fills where the pad is. */
private val CELL_SHAPE = RoundedCornerShape(12.dp)

/** A layout glyph's ink: on the accent where the pad is ([lit]), else full for the layout [inUse] and faint for the rest. */
internal fun layoutGlyphInk(colors: NxColors, lit: Boolean, inUse: Boolean): Color = when {
    lit -> colors.onAccent
    inUse -> colors.main
    else -> colors.inkIdle
}

/** A glyph cell's or art pill's word: dark on the accent ([lit]), the ink for the one [inUse], else the hint grey. */
internal fun layoutWordInk(colors: NxColors, lit: Boolean, inUse: Boolean): Color = when {
    lit -> colors.onAccent
    inUse -> colors.main
    else -> colors.hint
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
 * The main menu tab's Layout icon's dropdown, under the page's icons at its top right ([top]): the [choices]
 * ([MenuTabLayouts.choices]) as glyphs in a grid ([layoutMenuColumns] wide), [current] (the one in use) the bright glyph
 * ([layoutGlyphInk]), [highlighted] (the d-pad's) on the accent and named in the one caption line under the grid. A
 * tap picks a choice ([onPick]); a tap anywhere else closes it ([onDismiss]), as B does.
 */
@Composable
fun GameListLayoutMenu(
    choices: List<GameListLayout>, current: Int, highlighted: Int, onPick: (Int) -> Unit, onDismiss: () -> Unit,
    top: Dp = MENU_TAB_ROW_HEIGHT,   // the icons' row's bottom: the main menu's ([MENU_ICONS_TOP] + [MENU_ICONS_ROW]) sit lower
) {
    if (choices.isEmpty()) return
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    val columns = layoutMenuColumns(choices.size)
    val named = highlighted.coerceIn(choices.indices)
    // A tap gesture, not clickable: no full-screen ripple. Taps inside the panel stay there.
    BoxWithConstraints(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { onDismiss() } }) {
        Column(
            Modifier.align(Alignment.TopEnd)
                .padding(top = top, end = nxPageInset().end - TOP_ICON_INSET)
                // as wide as the grid or the longest caption, never past the screen less a margin each side
                .widthIn(max = (maxWidth - MENU_SIDE_MARGIN * 2).coerceAtLeast(CELL)).width(IntrinsicSize.Max)
                .background(colors.modalPanel, RoundedCornerShape(16.dp))
                .pointerInput(Unit) { detectTapGestures { } }
                .padding(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            choices.indices.chunked(columns).forEach { row ->
                Row { row.forEach { i -> LayoutGlyphCell(choices[i], lit = i == highlighted, inUse = i == current) { onPick(i) } } }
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

/** A choice's glyph on its cell, filled with the accent when [lit]: the main menu tab's dropdown, which names it in a caption. */
@Composable
private fun LayoutGlyphCell(choice: GameListLayout, lit: Boolean, inUse: Boolean, onTap: () -> Unit) {
    val colors = LocalNxColors.current
    Box(
        Modifier.semantics { contentDescription = choice.label; role = Role.Button; selected = inUse }
            .pointerInput(choice) { detectTapGestures { onTap() } }
            .padding(2.dp)
            .background(if (lit) colors.accent else Color.Transparent, CELL_SHAPE)
            .padding(horizontal = 6.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        LayoutGlyph(choice.glyph, layoutGlyphInk(colors, lit, inUse), Modifier.size(LAYOUT_GLYPH_WIDTH, LAYOUT_GLYPH_HEIGHT))
    }
}

/** A choice of the game list's Layout panel: its glyph over its name, the cell filled with the accent when [lit]. */
@Composable
private fun LayoutPanelCell(choice: GameListLayout, lit: Boolean, inUse: Boolean, modifier: Modifier, onTap: () -> Unit) {
    val colors = LocalNxColors.current
    val scale = nxTextScale()
    Column(
        modifier.semantics(mergeDescendants = true) { role = Role.Button; selected = inUse }
            .pointerInput(choice) { detectTapGestures { onTap() } }
            .background(if (lit) colors.accent else Color.Transparent, CELL_SHAPE)
            .padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        LayoutGlyph(choice.glyph, layoutGlyphInk(colors, lit, inUse), Modifier.size(LAYOUT_GLYPH_WIDTH, LAYOUT_GLYPH_HEIGHT))
        Text(
            choice.label, color = layoutWordInk(colors, lit, inUse), fontFamily = LocalNxFont.current, fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp * scale, lineHeight = 16.sp * scale, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
        )
    }
}

/** The game list's Layout panel's width: four style cells side by side. */
private val PANEL_WIDTH = 430.dp

private val PANEL_SHAPE = RoundedCornerShape(16.dp)

/** The space between the panel's blocks: the heading, the style cells, the value rows, the footer. */
private val PANEL_GAP = 12.dp

private val VALUE_ROW_HEIGHT = 36.dp
private val VALUE_ROW_SHAPE = RoundedCornerShape(50)
private val VALUE_MIN_WIDTH = 118.dp
private val ARROW_SIZE = 14.dp

/** A value row's plate: the accent faint where the pad is, else none, so the row sits on the panel's grey. */
internal fun layoutRowPlate(colors: NxColors, focused: Boolean): Color =
    if (focused) colors.accent.copy(alpha = 0.14f) else Color.Transparent   // role: the focused value row's plate, the accent faint on the panel's grey

/** A value row's value: the ink while it is being edited, else the hint grey. */
internal fun layoutValueInk(colors: NxColors, editing: Boolean): Color = if (editing) colors.main else colors.hint

/** A value row's arrows: the ink while it is being edited, else the faint ink. */
internal fun layoutArrowInk(colors: NxColors, editing: Boolean): Color = if (editing) colors.main else colors.inkIdle

/**
 * The game list's Layout panel, under the page's icons at its top right ([top]), on the modal panels' grey: "Layout" over
 * the four style cells (a glyph over its name; the Carousel's glyph in the stored orientation, [GameListLayouts.cell]),
 * then a value row per option of the stored style ([GameListLayouts.sections]), its name left and its value between ◀ and
 * ▶ right. The style in use is bright, the pad's [highlighted] cell on the accent or row on a faint plate, its value and
 * arrows bright while editing. Under them the A and B hints at the right, while Layouts → Button hints shows hints. A tap
 * on a cell applies it ([onPick]), on an arrow steps its row ([onStep]); the panel stays. A tap anywhere else closes it
 * ([onDismiss]). It scrolls when taller than the screen, keeping the highlighted item in view.
 */
@Composable
fun GameListLayoutPanel(
    look: GameListLook, dual: Boolean, highlighted: LayoutPanelItem,
    onPick: (LayoutPanelItem) -> Unit, onStep: (LayoutSection, Int) -> Unit, onA: () -> Unit, onDismiss: () -> Unit, top: Dp,
) {
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    val scale = nxTextScale()
    val scroll = rememberScrollState()
    val sections = GameListLayouts.sections(look.style, dual)
    val content = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val placed = remember { mutableMapOf<LayoutPanelItem, LayoutCoordinates>() }
    val viewport = remember { intArrayOf(0) }
    var measured by remember { mutableIntStateOf(0) }   // bumps when the window lays out differently
    val lit = highlighted.copy(editing = false)
    LaunchedEffect(lit, measured, sections) {
        val coords = placed[lit]?.takeIf { it.isAttached } ?: return@LaunchedEffect
        val bounds = content[0]?.takeIf { it.isAttached }?.localBoundingBoxOf(coords) ?: return@LaunchedEffect
        scroll.scrollTo(scrollToShow(scroll.value, viewport[0], bounds.top.toInt(), bounds.bottom.toInt()))
    }
    fun Modifier.placed(item: LayoutPanelItem) = onGloballyPositioned { placed[item] = it }
    // A tap gesture, not clickable: no full-screen ripple. Taps inside the panel stay there.
    BoxWithConstraints(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { onDismiss() } }) {
        Column(
            Modifier.align(Alignment.TopEnd)
                .padding(top = top, end = nxPageInset().end - TOP_ICON_INSET)
                .width(PANEL_WIDTH.coerceAtMost((maxWidth - MENU_SIDE_MARGIN * 2).coerceAtLeast(CELL)))
                .heightIn(max = (maxHeight - top - MENU_SIDE_MARGIN).coerceAtLeast(CELL))
                .background(colors.modalPanel, PANEL_SHAPE)
                .pointerInput(Unit) { detectTapGestures { } }
                .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(PANEL_GAP),
        ) {
            Column(
                Modifier.weight(1f, fill = false)
                    .onGloballyPositioned { if (viewport[0] != it.size.height) { viewport[0] = it.size.height; measured++ } }
                    .nxScrollFade(scroll).verticalScroll(scroll),
            ) {
                Column(Modifier.onGloballyPositioned { content[0] = it }, verticalArrangement = Arrangement.spacedBy(PANEL_GAP)) {
                    Text(
                        LayoutSection.LAYOUT.label, color = colors.hint, fontFamily = font, fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp * scale, lineHeight = 18.sp * scale, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    val styleInUse = GameListLayouts.inUse(LayoutSection.LAYOUT, look)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GameListLayouts.all.indices.forEach { i ->
                            val item = LayoutPanelItem(LayoutSection.LAYOUT, i)
                            LayoutPanelCell(
                                GameListLayouts.cell(i, look, dual), lit = item == lit, inUse = i == styleInUse,
                                Modifier.weight(1f).placed(item),
                            ) { onPick(item) }
                        }
                    }
                    val rows = sections.filter { it != LayoutSection.LAYOUT }
                    if (rows.isNotEmpty()) Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        rows.forEach { section ->
                            val item = LayoutPanelItem(section)
                            LayoutValueRow(
                                section.label, GameListLayouts.values(section, look.style)[GameListLayouts.inUse(section, look)],
                                focused = item == lit, editing = item == lit && highlighted.editing, Modifier.placed(item),
                            ) { onStep(section, it) }
                        }
                    }
                }
            }
            if (LocalLauncherChrome.current.buttonHints) {
                val glyphs = LocalHintGlyphs.current
                Row(
                    Modifier.fillMaxWidth().padding(top = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.End), verticalAlignment = Alignment.CenterVertically,
                ) {
                    listOf(Hint(NxButton.A, if (highlighted.editing) "Done" else "Edit") to onA, Hint(NxButton.B, "Close") to onDismiss).forEach { (hint, tap) ->
                        NxHintItem(
                            hint, glyphs.glyphFor(hint.button), HINT_GLYPH_SIZE * scale, 12.sp * scale,
                            Modifier.pointerInput(hint) { detectTapGestures { tap() } },
                            glyphTint = colors.main, labelColor = colors.hint, gap = 6.dp, labelLineHeight = 18.sp * scale,
                        )
                    }
                }
            }
        }
    }
}

/**
 * A value row of the Layout panel, as a Settings row: [label] left, [value] right between ◀ and ▶ (a tap on one steps the
 * value, [onStep] −1 or 1), on a faint plate when [focused], the value and arrows bright while [editing].
 */
@Composable
private fun LayoutValueRow(label: String, value: String, focused: Boolean, editing: Boolean, modifier: Modifier, onStep: (Int) -> Unit) {
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    val scale = nxTextScale()
    Row(
        modifier.fillMaxWidth().heightIn(min = VALUE_ROW_HEIGHT)
            .background(layoutRowPlate(colors, focused), VALUE_ROW_SHAPE)
            .padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label, color = colors.main, fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = 16.sp * scale,
            lineHeight = 20.sp * scale, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            LayoutArrow(left = true, layoutArrowInk(colors, editing), "Previous value") { onStep(-1) }
            Text(
                value, color = layoutValueInk(colors, editing), fontFamily = font, fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp * scale, lineHeight = 20.sp * scale, maxLines = 1, textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(min = VALUE_MIN_WIDTH),
            )
            LayoutArrow(left = false, layoutArrowInk(colors, editing), "Next value") { onStep(1) }
        }
    }
}

/** A value row's ◀ or ▶: a 14 dp chevron in [ink], a tap target 4 dp round it. */
@Composable
private fun LayoutArrow(left: Boolean, ink: Color, description: String, onTap: () -> Unit) {
    Canvas(
        Modifier.semantics { contentDescription = description; role = Role.Button }
            .pointerInput(left) { detectTapGestures { onTap() } }
            .padding(4.dp).size(ARROW_SIZE),
    ) {
        val u = size.width / 14f
        val path = Path().apply {
            if (left) { moveTo(9 * u, 2 * u); lineTo(4 * u, 7 * u); lineTo(9 * u, 12 * u) }
            else { moveTo(5 * u, 2 * u); lineTo(10 * u, 7 * u); lineTo(5 * u, 12 * u) }
        }
        drawPath(path, ink, style = Stroke(width = 2 * u))
    }
}
