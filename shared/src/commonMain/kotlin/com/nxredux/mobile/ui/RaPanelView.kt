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
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.key
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import com.nxredux.mobile.ui.nx.Hint
import com.nxredux.mobile.ui.nx.NxHintBar
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import com.nxredux.mobile.ui.nx.AchievementDetail
import com.nxredux.mobile.ui.nx.LocalNxColors
import com.nxredux.mobile.ui.nx.LocalNxFont
import com.nxredux.mobile.ui.nx.NxButton
import com.nxredux.mobile.ui.nx.NX_LIST_FOOTER_KEY
import com.nxredux.mobile.ui.nx.NX_LIST_HEADER_KEY
import com.nxredux.mobile.ui.nx.NxRichList
import com.nxredux.mobile.ui.nx.NxTextSizes
import com.nxredux.mobile.ui.nx.nxListLabelSize
import com.nxredux.mobile.ui.nx.nxTextScale
import com.nxredux.mobile.ui.nx.SlidePanel

/** The room above the panel's header and under its list. */
private val PANEL_EDGE = 10.dp

/** The panel's edge fade where more scrolls in. */
private val PANEL_FADE = 56.dp

/** How far one press scrolls the list: about three synopsis lines. */
private val PANEL_SCROLL_STEP = 63.dp

/** The synopsis' line height at its 16 sp, as the top screen's details. */
private val SYNOPSIS_LINE_HEIGHT = 21.sp

/**
 * The game panel ([RaPanel]) sliding in from the right over a game list, its full height (the title row's
 * icons under it too). Its game's name and progress, then in one scrolling column its details and its achievements
 * as the RetroAchievements tool lists them (a step smaller than a page's list), in the order Layouts → Game info
 * gives ([panelSections]), or one achievement's details; a message while loading, signed out, or without cached data,
 * under the details when there are any. No hint bar but a Scroll hint while the pad's next UP or DOWN scrolls the
 * details: the pad's other buttons are the list's; on touch the system back and a tap beside the panel stand in. Over
 * the modals' scrim, which closes it on a tap.
 * [onRow]: a tap on an achievement (its details); [onButton]: the sign-in button and the Scroll hint, as pad presses;
 * [scroll]: the presses that move the column ([PanelScroll]); [onBeyond]: where the details reach past the list.
 */
@Composable
fun RaPanelOverlay(
    panel: RaPanel?, onRow: (Int) -> Unit, onButton: (NxButton) -> Unit,
    scroll: Flow<PanelScroll> = emptyFlow(), onBeyond: (PanelBeyond) -> Unit = {},
) {
    // The last panel shown, so it slides out with its content after it closed.
    var last by remember { mutableStateOf(panel) }
    if (panel != null) last = panel
    SlidePanel(panel != null, onDismiss = { onButton(NxButton.X) }) {
        last?.let { p -> RaPanelBody(p, onRow, onButton, scroll, onBeyond) }
    }
}

@Composable
private fun ColumnScope.RaPanelBody(
    p: RaPanel, onRow: (Int) -> Unit, onButton: (NxButton) -> Unit, scroll: Flow<PanelScroll>, onBeyond: (PanelBeyond) -> Unit,
) {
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
            sections.isEmpty() -> ContentMessage(p, onButton)
            // A new game starts at the list's top.
            else -> key(p.path) { PanelList(p, sections, label, onRow, onButton, scroll, onBeyond) }
        }
    }
}

/**
 * The panel's one lazy list: the achievement rows, and the details as an item before them (where they lead) or after
 * them, never highlighted. UP / DOWN move the highlighted row as the list's; while the details reach past the list on
 * the side pressed, as this list reports them ([onBeyond]), the pad's presses ([scroll]) step the list itself.
 */
@Composable
private fun PanelList(
    p: RaPanel, sections: List<PanelSection>, label: TextUnit,
    onRow: (Int) -> Unit, onButton: (NxButton) -> Unit, scroll: Flow<PanelScroll>, onBeyond: (PanelBeyond) -> Unit,
) {
    val game = p.content as? RaPanelContent.Game
    val rows = remember(game) { game?.achievements?.map { r -> raAchievementRow(r, game.badges) }.orEmpty() }
    val listState = rememberLazyListState()
    val step = with(LocalDensity.current) { PANEL_SCROLL_STEP.toPx() }
    val scope = rememberCoroutineScope()
    var press by remember { mutableStateOf<Job?>(null) }
    // Each press cuts the last one's glide short, so a held key never queues. A step past the list's end stops there.
    LaunchedEffect(listState, scroll) {
        scroll.collect { to ->
            press?.cancel()
            press = scope.launch { listState.animateScrollBy(if (to == PanelScroll.UP) -step else step) }
        }
    }
    val hasRows = PanelSection.ACHIEVEMENTS in sections
    val detailsLead = sections.first() == PanelSection.DETAILS
    val beyond by remember(listState, sections) {
        derivedStateOf {
            if (PanelSection.DETAILS !in sections) return@derivedStateOf PanelBeyond.NONE
            val info = listState.layoutInfo
            val item = info.visibleItemsInfo.firstOrNull { it.key == (if (detailsLead) NX_LIST_HEADER_KEY else NX_LIST_FOOTER_KEY) }
            panelBeyond(detailsLead, item?.offset, item?.size ?: 0, info.viewportStartOffset, info.viewportEndOffset)
        }
    }
    LaunchedEffect(beyond) { onBeyond(beyond) }
    DisposableEffect(Unit) { onDispose { onBeyond(PanelBeyond.NONE) } }
    val details: (@Composable () -> Unit)? = if (PanelSection.DETAILS !in sections) null else ({
        Column(Modifier.fillMaxWidth()) {
            if (!detailsLead) PanelDivider()
            p.details?.let { PanelDetailsBlock(it) }
            if (!hasRows && panelShowsNotice(p)) { PanelDivider(); ContentMessage(p, onButton) }
            if (detailsLead && hasRows) PanelDivider()
        }
    })
    Column(Modifier.fillMaxSize()) {
        // The rows fade where more scrolls in (the lists' cue), the selection a row clear of the fades.
        NxRichList(
            rows, p.row, onSelect = onRow, onOpen = onRow, listState = listState, labelSize = label, edgeMargin = 1,
            header = details.takeIf { detailsLead }, footer = details.takeUnless { detailsLead },
            modifier = Modifier.weight(1f).fillMaxWidth().nxScrollFade(listState, height = PANEL_FADE, strong = true).padding(start = 8.dp),
        )
        // While the pad scrolls the details rather than moving a row, it says so.
        if (panelScrollHint(p, beyond)) {
            NxHintBar(
                listOf(Hint(NxButton.DOWN, "Scroll")), scrim = Color.Transparent,
                onHint = { onButton(if (panelPress(p, NxButton.DOWN, beyond) is PanelPress.Scroll) NxButton.DOWN else NxButton.UP) },
            )
        }
    }
}

/** The game's facts line, then its whole synopsis. */
@Composable
private fun PanelDetailsBlock(d: PanelDetails) {
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    // The list's 8 dp start inset and this make the header's 16 dp.
    Column(Modifier.fillMaxWidth().padding(start = 8.dp, end = 16.dp, top = 8.dp, bottom = 8.dp)) {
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
    Box(Modifier.padding(start = 8.dp, end = 16.dp, top = 8.dp, bottom = 8.dp).fillMaxWidth().height(1.dp).background(LocalNxColors.current.inkFaint))

/** What the panel says of [p]'s achievements in place of their rows. */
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
