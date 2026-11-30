package com.nxredux.mobile.ui

import com.nxredux.mobile.ui.nx.nxModalButton
import com.nxredux.mobile.ui.nx.nxModalSmall
import com.nxredux.mobile.ui.nx.nxScrollFade
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import com.nxredux.mobile.ui.nx.AchievementDetail
import com.nxredux.mobile.ui.nx.HINT_GLYPH_SIZE
import com.nxredux.mobile.ui.nx.Hint
import com.nxredux.mobile.ui.nx.LocalNxColors
import com.nxredux.mobile.ui.nx.LocalNxFont
import com.nxredux.mobile.ui.nx.MenuTabRow
import com.nxredux.mobile.ui.nx.NxButton
import com.nxredux.mobile.ui.nx.NxButtonGlyph
import com.nxredux.mobile.ui.nx.NxHintBar
import com.nxredux.mobile.ui.nx.NxRichList
import com.nxredux.mobile.ui.nx.NxTextSizes
import com.nxredux.mobile.ui.nx.nxListLabelSize
import com.nxredux.mobile.ui.nx.nxTextScale
import com.nxredux.mobile.ui.nx.SlidePanel

/** The room above the panel's header and under its list. */
private val PANEL_EDGE = 10.dp

/** The panel's text inset from its sides: the game's name, the tab words and the details line up on it. */
private val PANEL_GUTTER = 16.dp

/** The panel's edge fade where more scrolls in. */
private val PANEL_FADE = 56.dp

/** How far one press scrolls the Details tab: three synopsis lines. */
private val PANEL_SCROLL_STEP = 60.dp

/** The synopsis' size and line height on the Details tab. */
private val SYNOPSIS_SIZE = 14.sp
private val SYNOPSIS_LINE_HEIGHT = 20.sp

/** The gap between the tab row's L1 and R1 glyphs. */
private val SHOULDER_GAP = 6.dp

/**
 * The Details panel ([RaPanel]) sliding in from the right over a game list, its full height (the title row's icons
 * under it too). Its game's name, then its tabs ([panelTabs]): with two, a tab row (L1 / R1, or a tap on a word) over
 * the open one. The Details tab is the game's facts and synopsis, scrolled by UP / DOWN ([scroll]) with a Scroll hint
 * while it runs past the panel; the Achievements tab lists them as the RetroAchievements tool does (a step smaller
 * than a page's list), or one achievement's details, or a message while loading, signed out or without cached data.
 * The pad's other buttons are the list's; on touch the system back and a tap beside the panel stand in. Over the
 * modals' scrim, which closes it on a tap.
 * [onRow]: a tap on an achievement (its details); [onTab]: a tap on a tab's word; [onButton]: the sign-in button and
 * the Scroll hint, as pad presses.
 */
@Composable
fun RaPanelOverlay(
    panel: RaPanel?, onRow: (Int) -> Unit, onButton: (NxButton) -> Unit,
    onTab: (PanelTab) -> Unit = {}, scroll: Flow<PanelScroll> = emptyFlow(),
) {
    // The last panel shown, so it slides out with its content after it closed.
    var last by remember { mutableStateOf(panel) }
    if (panel != null) last = panel
    SlidePanel(panel != null, onDismiss = { onButton(NxButton.X) }) {
        last?.let { p -> RaPanelBody(p, onRow, onButton, onTab, scroll) }
    }
}

@Composable
private fun ColumnScope.RaPanelBody(
    p: RaPanel, onRow: (Int) -> Unit, onButton: (NxButton) -> Unit, onTab: (PanelTab) -> Unit, scroll: Flow<PanelScroll>,
) {
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    val tabs = panelTabs(p)
    val tab = panelShownTab(p)
    val tabRow = tabs.size > 1
    // The header: the game, and its progress where the achievements are the panel's only tab (with a tab row the
    // Achievements tab carries it). B or the system back leave a details view; a tap beside the panel, B or X close it.
    Row(Modifier.fillMaxWidth().padding(start = PANEL_GUTTER, end = PANEL_GUTTER, top = PANEL_EDGE, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        // "Drill Dozer (3 of 56)": a long name wraps, the progress after it in the hint grey.
        val progress = p.progress.takeIf { !tabRow && tab == PanelTab.ACHIEVEMENTS }
        val heading = buildAnnotatedString {
            append(p.title)
            progress?.let { withStyle(SpanStyle(color = colors.hint)) { append("\u00A0(" + it.replace(' ', '\u00A0') + ")") } }   // unbroken, kept with the last word
        }
        Text(heading, Modifier.weight(1f), color = colors.listText, fontFamily = font, fontSize = nxModalButton(), fontWeight = FontWeight.SemiBold)
    }
    if (tabRow) PanelTabRow(p, tabs, tab, onTab) else Spacer(Modifier.height(4.dp))
    // The same room under the list as above the header.
    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(bottom = PANEL_EDGE), contentAlignment = Alignment.Center) {
        // A step under the list a page this tall would show ([NxTextSizes.secondary] of its label size).
        val label = NxTextSizes.secondary(nxListLabelSize()) * nxTextScale()   // Appearance → Text size
        val c = p.content
        val a = (c as? RaPanelContent.Game)?.achievements?.getOrNull(p.row)
        when {
            // A new game starts at the text's top.
            tab == PanelTab.DETAILS -> key(p.path) { DetailsTab(p.details ?: PanelDetails(null, null), onButton, scroll) }
            c !is RaPanelContent.Game || c.achievements.isEmpty() -> ContentMessage(p, onButton)
            p.detail && a != null -> AchievementDetail(a, raBadgeModel(c.badges, a), muted = false, modifier = Modifier.fillMaxSize(), textShare = 0.8f)
            else -> {
                val rows = remember(c.achievements, c.badges) { c.achievements.map { r -> raAchievementRow(r, c.badges) } }
                // The rows fade where more scrolls in (the lists' cue), the selection a row clear of the fades.
                val listState = rememberLazyListState()
                NxRichList(
                    rows, p.row, onSelect = onRow, onOpen = onRow, listState = listState, labelSize = label, edgeMargin = 1,
                    modifier = Modifier.fillMaxSize().nxScrollFade(listState, height = PANEL_FADE, strong = true).padding(start = 8.dp),
                )
            }
        }
    }
}

/**
 * The panel's tab row, in the in-game menu's look ([MenuTabRow]): Details, then Achievements with its progress, and the
 * L1 / R1 glyphs that step them at its right end, dim as the hint bar draws them.
 */
@Composable
private fun PanelTabRow(p: RaPanel, tabs: List<PanelTab>, tab: PanelTab, onTab: (PanelTab) -> Unit) {
    val colors = LocalNxColors.current
    val glyph = HINT_GLYPH_SIZE * nxTextScale()
    MenuTabRow(
        tabs.map { gameInfoLabel(it == PanelTab.ACHIEVEMENTS) }, tabs.indexOf(tab), onTab = { onTab(tabs[it]) },
        gutter = PANEL_GUTTER, notes = tabs.map { if (it == PanelTab.ACHIEVEMENTS) p.progress else null },
        hints = { room ->
            if (room >= glyph * 2 + SHOULDER_GAP) Row(horizontalArrangement = Arrangement.spacedBy(SHOULDER_GAP)) {
                NxButtonGlyph(NxButton.L1, glyph, tint = colors.inkDim)
                NxButtonGlyph(NxButton.R1, glyph, tint = colors.inkDim)
            }
        },
    )
}

/**
 * The Details tab: the game's facts line, then its whole synopsis, in a column of its own that UP / DOWN ([scroll])
 * step through, fading at a cut edge, with the Scroll hint under it while it runs past the panel.
 */
@Composable
private fun DetailsTab(d: PanelDetails, onButton: (NxButton) -> Unit, scroll: Flow<PanelScroll>) {
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    val text = rememberScrollState()
    val step = with(LocalDensity.current) { PANEL_SCROLL_STEP.toPx() }
    val scope = rememberCoroutineScope()
    var press by remember { mutableStateOf<Job?>(null) }
    // Each press cuts the last one's glide short, so a held key never queues. A step past the text's end stops there.
    LaunchedEffect(text, scroll) {
        scroll.collect { to ->
            press?.cancel()
            press = scope.launch { text.animateScrollBy(if (to == PanelScroll.UP) -step else step) }
        }
    }
    val scale = nxTextScale()   // Appearance → Text size
    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).fillMaxWidth().nxScrollFade(text, height = PANEL_FADE, strong = true).verticalScroll(text)
                .padding(start = PANEL_GUTTER, end = PANEL_GUTTER, top = 8.dp, bottom = 8.dp),
        ) {
            d.facts?.let { Text(it, color = colors.hint, fontFamily = font, fontSize = NxTextSizes.gameInfo * scale) }
            d.synopsis?.let {
                Text(
                    it, color = colors.listText, fontFamily = font, fontSize = SYNOPSIS_SIZE * scale, fontWeight = FontWeight.Normal,
                    lineHeight = SYNOPSIS_LINE_HEIGHT * scale, modifier = Modifier.padding(top = if (d.facts != null) 14.dp else 0.dp),
                )
            }
        }
        if (text.maxValue > 0) {
            NxHintBar(
                listOf(Hint(NxButton.DOWN, "Scroll")), scrim = Color.Transparent,
                onHint = { onButton(if (text.canScrollForward) NxButton.DOWN else NxButton.UP) },
            )
        }
    }
}

/** What the Achievements tab says of [p]'s achievements in place of their rows. */
@Composable
private fun ContentMessage(p: RaPanel, onButton: (NxButton) -> Unit) {
    val noAchievements = if (p.path == null) "No game selected." else "This game has no achievements."
    val text = when (val c = p.content) {
        RaPanelContent.Loading -> "Loading…"
        RaPanelContent.SignedOut ->
            return PanelMessage("Sign in to RetroAchievements to see this game's achievements.", action = "Sign in") { onButton(NxButton.A) }
        RaPanelContent.NoData -> noAchievements
        RaPanelContent.Downloading -> "Downloading this game's achievements…"
        is RaPanelContent.Failed -> "Couldn't download this game's achievements: ${c.reason}."
        is RaPanelContent.Unrecognised ->
            "RetroAchievements doesn't recognise this game's file" + (if (c.hash.isEmpty()) "." else " (hash ${c.hash}).") +
                " It may be a different version, a hack or a bad dump."
        RaPanelContent.Unreadable -> "Couldn't read this game's file to identify it."
        is RaPanelContent.Game -> noAchievements
    }
    PanelMessage(text)
}

@Composable
private fun PanelMessage(text: String, action: String? = null, onAction: () -> Unit = {}) {
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    Column(Modifier.padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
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
