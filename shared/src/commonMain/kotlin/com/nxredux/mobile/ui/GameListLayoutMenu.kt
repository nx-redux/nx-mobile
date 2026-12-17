package com.nxredux.mobile.ui

import com.nxredux.mobile.settings.VerticalListAlignment
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.LayoutCoordinates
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
import com.nxredux.mobile.ui.nx.LAYOUT_GLYPH_HEIGHT
import com.nxredux.mobile.ui.nx.LAYOUT_GLYPH_WIDTH
import com.nxredux.mobile.ui.nx.LayoutGlyph
import com.nxredux.mobile.ui.nx.LocalNxColors
import com.nxredux.mobile.settings.CarouselArt
import com.nxredux.mobile.settings.GameListArt
import com.nxredux.mobile.settings.GridArt
import com.nxredux.mobile.settings.MenuCategory
import com.nxredux.mobile.settings.MenuOrientation
import com.nxredux.mobile.settings.MenuStyle
import com.nxredux.mobile.ui.nx.LocalNxFont
import com.nxredux.mobile.ui.nx.NxColors
import com.nxredux.mobile.ui.nx.NxMenuEasing
import com.nxredux.mobile.ui.nx.TOP_ICON_INSET
import com.nxredux.mobile.ui.nx.nxPageInset
import com.nxredux.mobile.ui.nx.nxScrollFade
import com.nxredux.mobile.ui.nx.overlayPanel
import com.nxredux.mobile.ui.nx.overlayScrim
import com.nxredux.mobile.ui.nx.rememberOverlayEnter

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

/** The scroll offset that shows the row spanning [top] to [bottom] in a [viewport]-tall window now at [scroll]: unchanged when it is in view, else the least move. */
internal fun scrollToShow(scroll: Int, viewport: Int, top: Int, bottom: Int): Int = when {
    top < scroll -> top
    bottom > scroll + viewport -> (bottom - viewport).coerceAtLeast(0)
    else -> scroll
}

/** A choice of the game list's Layout panel: its glyph over its name, the cell filled with the accent when [lit]. */
@Composable
private fun LayoutPanelCell(choice: GameListLayout, lit: Boolean, inUse: Boolean, modifier: Modifier, onTap: () -> Unit) {
    val colors = LocalNxColors.current
    Column(
        modifier.semantics(mergeDescendants = true) { role = Role.Button; selected = inUse }
            .pointerInput(choice) { detectTapGestures { onTap() } }
            .background(if (lit) colors.accent else Color.Transparent, CELL_SHAPE)
            .padding(start = 3.dp, end = 3.dp, top = 6.dp, bottom = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        LayoutGlyph(choice.glyph, layoutGlyphInk(colors, lit, inUse), Modifier.size(LAYOUT_GLYPH_WIDTH * GLYPH_SCALE, LAYOUT_GLYPH_HEIGHT * GLYPH_SCALE))
        Text(
            choice.label, color = layoutWordInk(colors, lit, inUse), fontFamily = LocalNxFont.current, fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp, lineHeight = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
        )
    }
}

/** The game list's Layout panel's width: four style cells side by side. */
private val PANEL_WIDTH = 300.dp

private val PANEL_SHAPE = RoundedCornerShape(16.dp)

/** The space between the panel's blocks: the heading, the style cells, the value rows, the footer. */
private val PANEL_GAP = 12.dp
/** Between the layout cells and the option rows under them: close, so the options read as the layout's. */
private val CELLS_ROWS_GAP = 6.dp

private val VALUE_ROW_HEIGHT = 28.dp

/** A value row's label and value, sp, a step over the style cells' words; and its line height. */
private const val VALUE_TEXT = 12f
private const val VALUE_LINE = 16f

private val VALUE_ROW_SHAPE = RoundedCornerShape(50)
private val VALUE_MIN_WIDTH = 88.dp
private val ARROW_SIZE = 12.dp

/** The style cells' glyphs at this share of their size, to sit with the rows' text. */
private const val GLYPH_SCALE = 0.8f

/** The panel's fade and growth as it opens: a step under a dialog's, as it is smaller and opens from a tap beside it. */
private const val LAYOUT_PANEL_ENTER_MS = 160

/** The panel's bottom edge as it travels to a layout's own number of rows. */
private const val LAYOUT_PANEL_HEIGHT_MS = 200

/** A value row's plate: the accent faint where the pad is, else none, so the row sits on the panel's grey. */
internal fun layoutRowPlate(colors: NxColors, focused: Boolean): Color =
    if (focused) colors.accent.copy(alpha = 0.14f) else Color.Transparent   // role: the focused value row's plate, the accent faint on the panel's grey

/** A value row's value: the ink while the pad is on the row, else the hint grey. */
internal fun layoutValueInk(colors: NxColors, focused: Boolean): Color = if (focused) colors.main else colors.hint

/** A value row's arrows: the ink while the pad is on the row, else the faint ink. */
internal fun layoutArrowInk(colors: NxColors, focused: Boolean): Color = if (focused) colors.main else colors.inkIdle

/**
 * The game list's Layout panel ([LayoutPanel]): the four styles (the Carousel's glyph in the stored orientation,
 * [GameListLayouts.cell]), then a value row per option of the stored style ([GameListLayouts.sections]).
 */
@Composable
fun GameListLayoutPanel(
    look: GameListLook, dual: Boolean, highlighted: LayoutPanelItem,
    onPick: (LayoutPanelItem) -> Unit, onStep: (LayoutSection, Int) -> Unit, onDismiss: () -> Unit, top: Dp,
) {
    val sections = GameListLayouts.sections(look.style, dual)
    LayoutPanel(
        cells = GameListLayouts.all.indices.map { GameListLayouts.cell(it, look, dual) },
        cellInUse = GameListLayouts.inUse(LayoutSection.LAYOUT, look),
        rows = sections.filter { it != LayoutSection.LAYOUT }.map { it to GameListLayouts.values(it, look)[GameListLayouts.inUse(it, look)] },
        highlighted, onPick, onStep, onDismiss, top,
    )
}

/**
 * A main menu tab's Layout panel ([LayoutPanel]): the four styles (the Carousel's glyph in the tab's orientation where it
 * turns, [MenuTabLayouts.cells]), then the Consoles tab's Carousel Orientation row or List Home's Art type ([listArt],
 * [MenuTabLayouts.sections]).
 */
@Composable
fun MenuTabLayoutPanel(
    category: MenuCategory, style: MenuStyle, orientation: MenuOrientation, highlighted: LayoutPanelItem,
    onPick: (LayoutPanelItem) -> Unit, onStep: (LayoutSection, Int) -> Unit, onDismiss: () -> Unit, top: Dp,
    listArt: GameListArt = GameListArt.DEFAULT,   // List Home's own Art type
    gridArt: GridArt = GridArt.DEFAULT,   // Home Grid's own Art type
    carouselArt: CarouselArt = CarouselArt.DEFAULT,   // Carousel Home's own Art type
    backdrop: Boolean = true,   // Carousel Home's own Backdrop
    alignment: VerticalListAlignment = VerticalListAlignment.DEFAULT,   // Carousel Home's vertical side
    dual: Boolean = false,   // on two screens: no Orientation, the Carousel drawn across
) {
    LayoutPanel(
        cells = MenuTabLayouts.cells(category, if (dual) MenuOrientation.HORIZONTAL else orientation, alignment),
        cellInUse = MenuTabLayouts.styleIndex(style),
        rows = MenuTabLayouts.sections(category, style, dual).filter { it != LayoutSection.LAYOUT }.map {
            it to when {
                it == LayoutSection.BACKDROP -> if (backdrop) "On" else "Off"
                it == LayoutSection.ART -> when (style) { MenuStyle.GRID -> gridArt.label; MenuStyle.CAROUSEL, MenuStyle.BACKDROP -> carouselArt.label; else -> listArt.label }
                else -> MenuTabLayouts.orientationsOf(category)[MenuTabLayouts.orientationIndex(category, orientation, alignment)].label
            }
        },
        highlighted, onPick, onStep, onDismiss, top,
    )
}

/**
 * A Layout panel, under the page's icons at its top right ([top]), on the modal panels' grey: the style [cells] (a glyph
 * over its name), then the value [rows] (a section and its value in use), each its name left and its value between ◀
 * and ▶ right. The style in use ([cellInUse]) is bright, the pad's [highlighted] cell on the accent or row on a faint
 * plate, its value and arrows bright while it is the pad's. A tap on a cell applies it ([onPick]), on an arrow steps its
 * row ([onStep]); the panel stays. A tap anywhere else closes it ([onDismiss]). It scrolls when taller than the screen,
 * keeping the highlighted item in view.
 */
@Composable
private fun LayoutPanel(
    cells: List<GameListLayout>, cellInUse: Int, rows: List<Pair<LayoutSection, String>>, highlighted: LayoutPanelItem,
    onPick: (LayoutPanelItem) -> Unit, onStep: (LayoutSection, Int) -> Unit, onDismiss: () -> Unit, top: Dp,
) {
    val colors = LocalNxColors.current
    val scroll = rememberScrollState()
    val content = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val placed = remember { mutableMapOf<LayoutPanelItem, LayoutCoordinates>() }
    val viewport = remember { intArrayOf(0) }
    var measured by remember { mutableIntStateOf(0) }   // bumps when the window lays out differently
    val lit = highlighted
    LaunchedEffect(lit, measured, rows.size) {
        val coords = placed[lit]?.takeIf { it.isAttached } ?: return@LaunchedEffect
        val bounds = content[0]?.takeIf { it.isAttached }?.localBoundingBoxOf(coords) ?: return@LaunchedEffect
        scroll.scrollTo(scrollToShow(scroll.value, viewport[0], bounds.top.toInt(), bounds.bottom.toInt()))
    }
    fun Modifier.placed(item: LayoutPanelItem) = onGloballyPositioned { placed[item] = it }
    val enter = rememberOverlayEnter(LAYOUT_PANEL_ENTER_MS)
    // A tap gesture, not clickable: no full-screen ripple. Taps inside the panel stay there.
    BoxWithConstraints(Modifier.fillMaxSize().overlayScrim(LocalNxColors.current.scrimModal, enter).pointerInput(Unit) { detectTapGestures { onDismiss() } }) {
        // Under the icons where it fits beside the page's edge; on a screen too narrow for that, centred with even margins.
        val endPad = nxPageInset().end - TOP_ICON_INSET
        val panelWidth = PANEL_WIDTH.coerceAtMost((maxWidth - MENU_SIDE_MARGIN * 2).coerceAtLeast(CELL))
        val underIcons = panelWidth + endPad + MENU_SIDE_MARGIN <= maxWidth
        Column(
            Modifier.align(if (underIcons) Alignment.TopEnd else Alignment.TopCenter)
                .padding(top = top, end = if (underIcons) endPad else 0.dp)
                .width(panelWidth)
                .heightIn(max = (maxHeight - top - MENU_SIDE_MARGIN).coerceAtLeast(CELL))
                .overlayPanel(enter, if (underIcons) TransformOrigin(1f, 0f) else TransformOrigin(0.5f, 0f))   // it grows from the icon that opened it
                .background(colors.modalPanel, PANEL_SHAPE)
                .pointerInput(Unit) { detectTapGestures { } }
                // After the ground and the taps: they take the height as it travels, not the one it is heading for.
                .animateContentSize(tween(LAYOUT_PANEL_HEIGHT_MS, easing = NxMenuEasing), alignment = Alignment.TopStart)   // its rows come and go by layout: the bottom edge travels, the cells stay
                .padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(PANEL_GAP),
        ) {
            Column(
                Modifier.weight(1f, fill = false)
                    .onGloballyPositioned { if (viewport[0] != it.size.height) { viewport[0] = it.size.height; measured++ } }
                    .nxScrollFade(scroll).verticalScroll(scroll),
            ) {
                Column(Modifier.onGloballyPositioned { content[0] = it }, verticalArrangement = Arrangement.spacedBy(CELLS_ROWS_GAP)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        cells.forEachIndexed { i, cell ->
                            val item = LayoutPanelItem(LayoutSection.LAYOUT, i)
                            LayoutPanelCell(cell, lit = item == lit, inUse = i == cellInUse, Modifier.weight(1f).placed(item)) { onPick(item) }
                        }
                    }
                    if (rows.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        rows.forEach { (section, value) ->
                            val item = LayoutPanelItem(section)
                            LayoutValueRow(section.label, value, focused = item == lit, Modifier.placed(item)) { onStep(section, it) }
                        }
                    }
                }
            }
        }
    }
}

/**
 * A value row of the Layout panel, as a Settings row: [label] left, [value] right between ◀ and ▶ (a tap on one steps the
 * value, [onStep] −1 or 1), on a faint plate when [focused], the value and arrows bright while [focused].
 */
@Composable
private fun LayoutValueRow(label: String, value: String, focused: Boolean, modifier: Modifier, onStep: (Int) -> Unit) {
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    val textSize = VALUE_TEXT.sp
    val lineHeight = VALUE_LINE.sp
    Row(
        modifier.fillMaxWidth().heightIn(min = VALUE_ROW_HEIGHT)
            .background(layoutRowPlate(colors, focused), VALUE_ROW_SHAPE)
            .padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label, color = colors.main, fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = textSize,
            lineHeight = lineHeight, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            LayoutArrow(left = true, layoutArrowInk(colors, focused), "Previous value", ARROW_SIZE) { onStep(-1) }
            Text(
                value, color = layoutValueInk(colors, focused), fontFamily = font, fontWeight = FontWeight.SemiBold,
                fontSize = textSize, lineHeight = lineHeight, maxLines = 1, textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(min = VALUE_MIN_WIDTH),
            )
            LayoutArrow(left = false, layoutArrowInk(colors, focused), "Next value", ARROW_SIZE) { onStep(1) }
        }
    }
}

/** A value row's ◀ or ▶: an [arrowSize] chevron in [ink], a tap target 4 dp round it. */
@Composable
private fun LayoutArrow(left: Boolean, ink: Color, description: String, arrowSize: Dp, onTap: () -> Unit) {
    Canvas(
        Modifier.semantics { contentDescription = description; role = Role.Button }
            .pointerInput(left) { detectTapGestures { onTap() } }
            .padding(4.dp).size(arrowSize),
    ) {
        val u = size.width / 14f
        val path = Path().apply {
            if (left) { moveTo(9 * u, 2 * u); lineTo(4 * u, 7 * u); lineTo(9 * u, 12 * u) }
            else { moveTo(5 * u, 2 * u); lineTo(10 * u, 7 * u); lineTo(5 * u, 12 * u) }
        }
        drawPath(path, ink, style = Stroke(width = 2 * u))
    }
}
