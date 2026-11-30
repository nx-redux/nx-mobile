package com.nxredux.mobile.ui

import com.nxredux.mobile.ui.nx.nxModalButton
import com.nxredux.mobile.ui.nx.nxModalSmall
import com.nxredux.mobile.ui.nx.nxScrollFade
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import com.nxredux.mobile.ui.nx.Hint
import com.nxredux.mobile.ui.nx.LocalNxOptionText
import com.nxredux.mobile.ui.nx.NxHintBar
import com.nxredux.mobile.ui.nx.NxListPitch
import com.nxredux.mobile.ui.nx.nxFitRowPx
import com.nxredux.mobile.ui.nx.nxOptionsRowHeight
import com.nxredux.mobile.ui.nx.nxRichRowCountFor
import com.nxredux.mobile.ui.nx.rememberStepScroll
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlin.math.roundToInt
import com.nxredux.mobile.ui.nx.AchievementDetail
import com.nxredux.mobile.ui.nx.LocalNxColors
import com.nxredux.mobile.ui.nx.LocalNxFont
import com.nxredux.mobile.ui.nx.NxButton
import com.nxredux.mobile.ui.nx.NxRichList
import com.nxredux.mobile.ui.nx.NxTextSizes
import com.nxredux.mobile.ui.nx.nxListLabelSize
import com.nxredux.mobile.ui.nx.nxTextScale
import com.nxredux.mobile.ui.nx.SlidePanel

/** The room above the panel's header and under its list. */
private val PANEL_EDGE = 10.dp

/** The panel's edge fade where more scrolls in. */
private val PANEL_FADE = 56.dp

/** How far one press scrolls the details: about three synopsis lines. */
private val PANEL_SCROLL_STEP = 63.dp

/** The synopsis' line height at its 16 sp, as the top screen's details. */
private val SYNOPSIS_LINE_HEIGHT = 21.sp

/**
 * The game panel ([RaPanel]) sliding in from the right over a game list, its full height (the title row's
 * icons under it too). Its game's name and progress, then in one scrolling column its details and its achievements
 * as the RetroAchievements tool lists them (a step smaller than a page's list), in the order Layouts → Game info
 * gives ([panelSections]), or one achievement's details; a message while loading, signed out, or without cached data,
 * under the details when there are any. No hint bar but a Scroll hint where the pad scrolls the details: the pad's
 * other buttons are the list's; on touch the system back and a tap beside the panel stand in. Over the modals' scrim,
 * which closes it on a tap.
 * [onRow]: a tap on an achievement (its details); [onButton]: the sign-in button, as a pad press; [scroll]: the
 * presses that move the column ([PanelScroll]).
 */
@Composable
fun RaPanelOverlay(panel: RaPanel?, onRow: (Int) -> Unit, onButton: (NxButton) -> Unit, scroll: Flow<PanelScroll> = emptyFlow()) {
    // The last panel shown, so it slides out with its content after it closed.
    var last by remember { mutableStateOf(panel) }
    if (panel != null) last = panel
    SlidePanel(panel != null, onDismiss = { onButton(NxButton.X) }) {
        last?.let { p -> RaPanelBody(p, onRow, onButton, scroll) }
    }
}

@Composable
private fun ColumnScope.RaPanelBody(p: RaPanel, onRow: (Int) -> Unit, onButton: (NxButton) -> Unit, scroll: Flow<PanelScroll>) {
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    // The header: the game and its progress, nothing else (B or the system back leave a details view; a tap beside the
    // panel, B or X close it).
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = PANEL_EDGE, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        // The game's name and its progress, "Drill Dozer (3 of 56)": a long name wraps, the progress after it in the hint grey.
        val heading = buildAnnotatedString {
            append(p.title)
            p.progress?.let { withStyle(SpanStyle(color = colors.hint)) { append("\u00A0(" + it.replace(' ', '\u00A0') + ")") } }   // unbroken, kept with the last word
        }
        Text(heading, Modifier.weight(1f), color = colors.listText, fontFamily = font, fontSize = nxModalButton(), fontWeight = FontWeight.SemiBold)
    }
    Spacer(Modifier.height(4.dp))
    // The same room under the list as above the header.
    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(bottom = PANEL_EDGE), contentAlignment = Alignment.Center) {
        // A step under the list a page this tall would show ([NxTextSizes.secondary] of its label size).
        val label = NxTextSizes.secondary(nxListLabelSize()) * nxTextScale()   // Appearance → Text size
        val c = p.content
        val sections = panelSections(p)
        val a = (c as? RaPanelContent.Game)?.achievements?.getOrNull(p.row)
        when {
            p.detail && c is RaPanelContent.Game && a != null ->
                AchievementDetail(a, raBadgeModel(c.badges, a), muted = false, modifier = Modifier.fillMaxSize(), textShare = 0.8f)
            sections.isEmpty() -> ContentMessage(p, underDetails = false, onButton)
            sections == listOf(PanelSection.ACHIEVEMENTS) && c is RaPanelContent.Game -> {
                val rows = remember(c.achievements, c.badges) { c.achievements.map { r -> raAchievementRow(r, c.badges) } }
                // The rows fade where more scrolls in (the lists' cue), the selection a row clear of the fades.
                val listState = rememberLazyListState()
                NxRichList(
                    rows, p.row, onSelect = onRow, onOpen = onRow, listState = listState, labelSize = label, edgeMargin = 1,
                    modifier = Modifier.fillMaxSize().nxScrollFade(listState, height = PANEL_FADE, strong = true).padding(start = 8.dp),
                )
            }
            // A new game starts at the column's top.
            else -> key(p.path) { PanelColumn(p, sections, label, maxHeight, onRow, onButton, scroll) }
        }
    }
}

/**
 * The details and the achievements in one scrolling column: the rows at the height they would tile the panel with,
 * all laid out, so the column scrolls them with the details. UP / DOWN move the highlighted row, which the column keeps
 * in view a row clear of its edges; past the first or last row onto the details, or with no rows at all, the pad's
 * presses ([scroll]) move the column itself.
 */
@Composable
private fun PanelColumn(
    p: RaPanel, sections: List<PanelSection>, label: TextUnit, height: Dp,
    onRow: (Int) -> Unit, onButton: (NxButton) -> Unit, scroll: Flow<PanelScroll>,
) {
    val density = LocalDensity.current
    val steps = rememberStepScroll(with(density) { PANEL_SCROLL_STEP.toPx() })
    val state = steps.state
    LaunchedEffect(steps, scroll) {
        scroll.collect {
            when (it) {
                PanelScroll.UP -> steps.stepBy(-1)
                PanelScroll.DOWN -> steps.stepBy(1)
                PanelScroll.TOP -> steps.goTo(0)
                PanelScroll.END -> steps.goTo(state.maxValue)
            }
        }
    }
    val game = p.content as? RaPanelContent.Game
    val viewport = with(density) { height.roundToPx() }
    val rowPx = nxFitRowPx(viewport, nxRichRowCountFor(height, nxOptionsRowHeight(NxListPitch, LocalNxOptionText.current)))
    var rowsTop by remember { mutableStateOf<Int?>(null) }   // the rows' top in the column, once laid out
    val placed = remember { BooleanArray(1) }
    LaunchedEffect(p.row, rowsTop != null) {
        val top = rowsTop ?: return@LaunchedEffect
        val margin = if (viewport >= rowPx * 3) rowPx else 0
        val to = panelScrollFor(state.value, viewport, top + p.row * rowPx, rowPx, margin)
        val first = !placed[0]
        placed[0] = true
        // Opened on the first row, the column stays at its top (the details first, where they lead).
        if (first) { if (p.row > 0) state.scrollTo(to) } else if (to != state.value) steps.goTo(to)
    }
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).fillMaxWidth().nxScrollFade(state, height = PANEL_FADE, strong = true).verticalScroll(state)) {
            sections.forEachIndexed { i, section ->
                if (i > 0) PanelDivider()
                when (section) {
                    PanelSection.DETAILS -> {
                        p.details?.let { PanelDetailsBlock(it) }
                        if (game == null || game.achievements.isEmpty()) ContentMessage(p, underDetails = true, onButton)
                    }
                    PanelSection.ACHIEVEMENTS -> if (game != null) {
                        val rows = remember(game.achievements, game.badges) { game.achievements.map { r -> raAchievementRow(r, game.badges) } }
                        val rowDp = with(density) { rowPx.toDp() }
                        NxRichList(
                            rows, p.row, onSelect = onRow, onOpen = onRow, labelSize = label, rowPitch = rowDp,
                            modifier = Modifier.fillMaxWidth().height(rowDp * rows.size).onPlaced { rowsTop = it.positionInParent().y.roundToInt() }
                                .padding(start = 8.dp),
                        )
                    }
                }
            }
        }
        // Only the details: the pad scrolls them, and says so.
        if (PanelSection.ACHIEVEMENTS !in sections && state.maxValue > 0) {
            NxHintBar(listOf(Hint(NxButton.DOWN, "Scroll")), onHint = { steps.onScrollHint() }, scrim = Color.Transparent)
        }
    }
}

/**
 * The column's scroll that keeps a row ([rowTop], [rowPx] tall) in a [viewport] px view [margin] px clear of its
 * edges, the least move from [scroll]; [scroll] itself when it already is.
 */
internal fun panelScrollFor(scroll: Int, viewport: Int, rowTop: Int, rowPx: Int, margin: Int): Int {
    val up = rowTop - margin
    val down = rowTop + rowPx + margin - viewport
    return when {
        up < scroll -> up.coerceAtLeast(0)
        down > scroll -> down
        else -> scroll
    }
}

/** The game's facts line, then its whole synopsis. */
@Composable
private fun PanelDetailsBlock(d: PanelDetails) {
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        d.facts?.let { Text(it, color = colors.listText, fontFamily = font, fontSize = 16.sp, lineHeight = SYNOPSIS_LINE_HEIGHT) }
        d.synopsis?.let {
            Text(
                it, color = colors.hint, fontFamily = font, fontSize = 16.sp, lineHeight = SYNOPSIS_LINE_HEIGHT,
                modifier = Modifier.padding(top = if (d.facts != null) 8.dp else 0.dp),
            )
        }
    }
}

@Composable
private fun PanelDivider() =
    Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth().height(1.dp).background(LocalNxColors.current.inkFaint))

/**
 * What the panel says of [p]'s achievements instead of listing them. [underDetails]: below the game's details, where a
 * game without achievements needs no word.
 */
@Composable
private fun ContentMessage(p: RaPanel, underDetails: Boolean, onButton: (NxButton) -> Unit) {
    val noAchievements = if (p.path == null) "No game selected." else "This game has no achievements."
    val text = when (val c = p.content) {
        RaPanelContent.Loading -> "Loading…".takeUnless { underDetails }   // a moment's read: no flash under the details
        RaPanelContent.SignedOut -> {
            if (underDetails) PanelDivider()
            return PanelMessage("Sign in to RetroAchievements to see this game's achievements.", action = "Sign in") { onButton(NxButton.A) }
        }
        RaPanelContent.NoData -> noAchievements.takeUnless { underDetails }
        RaPanelContent.Downloading -> "Downloading this game's achievements…"
        is RaPanelContent.Failed -> "Couldn't download this game's achievements: ${c.reason}."
        is RaPanelContent.Unrecognised ->
            "RetroAchievements doesn't recognise this game's file" + (if (c.hash.isEmpty()) "." else " (hash ${c.hash}).") +
                " It may be a different version, a hack or a bad dump."
        RaPanelContent.Unreadable -> "Couldn't read this game's file to identify it."
        is RaPanelContent.Game -> noAchievements.takeUnless { underDetails }
    } ?: return
    if (underDetails) PanelDivider()
    PanelMessage(text)
}

@Composable
private fun PanelMessage(text: String, action: String? = null, onAction: () -> Unit = {}) {
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text, color = colors.hint, fontFamily = font, fontSize = nxModalSmall(), textAlign = TextAlign.Center)
        if (action != null) {
            Spacer(Modifier.height(14.dp))
            Text(
                action, color = colors.onAccent, fontFamily = font, fontSize = nxModalSmall(), fontWeight = FontWeight.SemiBold,
                modifier = Modifier.background(colors.accent, RoundedCornerShape(50)).pointerInput(Unit) { detectTapGestures { onAction() } }
                    .padding(horizontal = 16.dp, vertical = 7.dp),
            )
        }
    }
}
