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
import com.nxredux.mobile.ui.nx.LocalControllerConnected
import com.nxredux.mobile.ui.nx.LocalNxColors
import com.nxredux.mobile.ui.nx.LocalNxFont
import com.nxredux.mobile.ui.nx.LocalPadBelow
import com.nxredux.mobile.ui.nx.MenuTabRow
import com.nxredux.mobile.ui.nx.NxButton
import com.nxredux.mobile.ui.nx.NxBadgeGlyph
import com.nxredux.mobile.ui.nx.NxButtonGlyph
import com.nxredux.mobile.ui.nx.NxRichList
import com.nxredux.mobile.ui.nx.NxTextSizes
import com.nxredux.mobile.ui.nx.nxListLabelSize
import com.nxredux.mobile.ui.nx.nxTextScale
import com.nxredux.mobile.ui.nx.SlidePanel
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.unit.Constraints
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import coil3.compose.LocalPlatformContext
import coil3.compose.rememberAsyncImagePainter
import coil3.request.ImageRequest
import coil3.size.Size as CoilSize
import com.nxredux.mobile.ui.nx.boxDropShadow

/** The room above the panel's header and under its list. */
private val PANEL_EDGE = 20.dp

/** The panel's text inset from its sides: the game's name, the tab words and the details line up on it. */
private val PANEL_GUTTER = 24.dp

/** How far the achievement rows' pill reaches out of the gutter, each side. */
private val PANEL_ROW_REACH = 8.dp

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
 * the open one. The Details tab is the game's screenshot and box, facts and synopsis, scrolled by UP / DOWN ([scroll]) or a drag;
 * the Achievements tab lists them as the RetroAchievements tool does (at its text
 * sizes), or one achievement's details, or a message while loading, signed out or without cached data.
 * The pad's other buttons are the list's; on touch the system back and a tap beside the panel stand in. Over the
 * modals' scrim, which closes it on a tap.
 * [onRow]: a tap on an achievement (its details); [onTab]: a tap on a tab's word; [onButton]: the sign-in button, as a
 * pad press.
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
        // "Alleyway  0 of 16": a long name wraps, the progress after it in the hint grey, kept with the last word.
        val heading = buildAnnotatedString {
            append(p.title)
            panelHeadingCount(p)?.let { withStyle(SpanStyle(color = colors.hint)) { append(it) } }
        }
        Text(heading, Modifier.weight(1f), color = colors.listText, fontFamily = font, fontSize = nxModalButton(), fontWeight = FontWeight.SemiBold)
    }
    if (tabRow) PanelTabRow(p, tabs, tab, onTab) else Spacer(Modifier.height(4.dp))
    // The same room under the list as above the header.
    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(bottom = PANEL_EDGE), contentAlignment = Alignment.Center) {
        val label = nxListLabelSize() * nxTextScale()   // the tool's own sizes; Appearance → Text size
        val c = p.content
        val a = (c as? RaPanelContent.Game)?.achievements?.getOrNull(p.row)
        when {
            // A new game starts at the text's top.
            tab == PanelTab.DETAILS -> key(p.path) { DetailsTab(p.details ?: PanelDetails(null, null), p.art, scroll) }
            c !is RaPanelContent.Game || c.achievements.isEmpty() -> ContentMessage(p, onButton)
            p.detail && a != null -> AchievementDetail(a, raBadgeModel(c.badges, a), muted = false, modifier = Modifier.fillMaxSize())
            else -> {
                val rows = remember(c.achievements, c.badges) { c.achievements.map { r -> raAchievementRow(r, c.badges) } }
                // The rows fade where more scrolls in (the lists' cue), the selection a row clear of the fades.
                val listState = rememberLazyListState()
                NxRichList(
                    rows, p.row, onSelect = onRow, onOpen = onRow, listState = listState, labelSize = label, edgeMargin = 1,
                    modifier = Modifier.fillMaxSize().nxScrollFade(listState, strong = true).padding(horizontal = PANEL_GUTTER - PANEL_ROW_REACH),
                )
            }
        }
    }
}

/**
 * The panel's tab row, in the in-game menu's look ([MenuTabRow]): Details, then Achievements with its progress, and the
 * keys that step them ([panelShoulders]) at its right end, dim as the hint bar draws them.
 */
@Composable
private fun PanelTabRow(p: RaPanel, tabs: List<PanelTab>, tab: PanelTab, onTab: (PanelTab) -> Unit) {
    val colors = LocalNxColors.current
    val glyph = HINT_GLYPH_SIZE * nxTextScale()
    val shoulders = panelShoulders(LocalControllerConnected.current, LocalPadBelow.current)
    MenuTabRow(
        tabs.map { gameInfoLabel(it == PanelTab.ACHIEVEMENTS) }, tabs.indexOf(tab), onTab = { onTab(tabs[it]) },
        gutter = PANEL_GUTTER, notes = tabs.map { if (it == PanelTab.ACHIEVEMENTS) p.progress else null },
        hints = { room ->
            if (shoulders != PanelShoulders.NONE && room >= glyph * 2 + SHOULDER_GAP) Row(horizontalArrangement = Arrangement.spacedBy(SHOULDER_GAP)) {
                if (shoulders == PanelShoulders.CONTROLLER) {
                    NxButtonGlyph(NxButton.L1, glyph, tint = colors.inkDim)
                    NxButtonGlyph(NxButton.R1, glyph, tint = colors.inkDim)
                } else {
                    NxBadgeGlyph("L", glyph, tint = colors.inkDim)
                    NxBadgeGlyph("R", glyph, tint = colors.inkDim)
                }
            }
        },
    )
}

/**
 * The Details tab: the game's screenshot as a banner with its box or wheel on the corner ([detailsBanner]; without a
 * screenshot, none), then its facts line and its whole synopsis, in a column of its own that UP / DOWN ([scroll]) step
 * through, fading at a cut edge. No Scroll hint: the fade is the cue, and the room goes to the text.
 */
@Composable
private fun DetailsTab(d: PanelDetails, art: DetailsArt?, scroll: Flow<PanelScroll>) {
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
    var failed by remember { mutableStateOf(emptySet<String>()) }
    val banner = detailsBanner(art, failed)
    val scale = nxTextScale()   // Appearance → Text size
    val facts: (@Composable () -> Unit)? = d.facts?.let { { Text(it, color = colors.hint, fontFamily = font, fontSize = NxTextSizes.gameInfo * scale) } }
    val synopsis: (@Composable (Modifier) -> Unit)? = d.synopsis?.let {
        { modifier ->
            Text(
                it, color = colors.listText, fontFamily = font, fontSize = SYNOPSIS_SIZE * scale, fontWeight = FontWeight.Normal,
                lineHeight = SYNOPSIS_LINE_HEIGHT * scale, modifier = modifier,
            )
        }
    }
    Column(
        Modifier.fillMaxSize().nxScrollFade(text, strong = true).verticalScroll(text)
            .padding(start = PANEL_GUTTER, end = PANEL_GUTTER, top = 8.dp, bottom = 8.dp),
    ) {
        if (banner != null) {
            BannerDetails(banner, facts, synopsis) { failed = failed + it }
        } else {
            facts?.invoke()
            synopsis?.invoke(Modifier.padding(top = if (facts != null) 14.dp else 0.dp))
        }
    }
}

/**
 * [banner]'s screenshot across the column, Crop-filled under rounded corners, with its box hanging off the lower-left
 * corner (the facts beside it) or its wheel inside that corner over a dark gradient, then the [facts] and the
 * [synopsis] as [detailsPlacement] lays them out. The banner keeps its size while the screenshot loads; the box and the
 * wheel show only once they and the screenshot have loaded, so the text moves at most once. [onFailed]: a picture that
 * did not load, dropped as if not stored.
 */
@Composable
private fun BannerDetails(
    banner: DetailsBanner, facts: (@Composable () -> Unit)?, synopsis: (@Composable (Modifier) -> Unit)?, onFailed: (String) -> Unit,
) {
    val colors = LocalNxColors.current
    val context = LocalPlatformContext.current
    var shotLoaded by remember(banner.screenshot) { mutableStateOf(false) }
    val overlayUrl = when (val o = banner.overlay) {
        is BannerOverlay.Box -> o.url
        is BannerOverlay.Wheel -> o.url
        BannerOverlay.None -> null
    }
    // The overlay's pixel size as decoded, once loaded: its aspect decides the box's or wheel's size.
    var overlaySize by remember(overlayUrl) { mutableStateOf<Pair<Float, Float>?>(null) }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val w = maxWidth.value
        val bh = bannerHeight(w)
        val room = bannerOverlayRoom(banner.overlay, w, bh)
        val overlay = if (overlayUrl == null || room == null) null else {
            // Decoded to fit its room ([bannerOverlayRoom]), its aspect kept: never larger than drawn, and that aspect
            // sizes the box or wheel before either is placed.
            val px = with(LocalDensity.current) { CoilSize(room.first.dp.roundToPx().coerceAtLeast(1), room.second.dp.roundToPx().coerceAtLeast(1)) }
            val request = remember(overlayUrl, context, px) { ImageRequest.Builder(context).data(overlayUrl).size(px).build() }
            rememberAsyncImagePainter(
                model = request,
                onState = {
                    if (it is AsyncImagePainter.State.Success) {
                        val s = it.painter.intrinsicSize
                        if (s.isSpecified && s.width > 0f && s.height > 0f) overlaySize = s.width to s.height else onFailed(overlayUrl)
                    }
                    if (it is AsyncImagePainter.State.Error) onFailed(overlayUrl)
                },
            )
        }
        val shown = overlaySize?.takeIf { shotLoaded && overlay != null }
        val box = if (banner.overlay is BannerOverlay.Box) shown?.let { (iw, ih) -> bannerBoxSize(w, bh, iw, ih) } else null
        val wheel = if (banner.overlay is BannerOverlay.Wheel) shown?.let { (iw, ih) -> bannerWheelSize(w, bh, iw, ih) } else null
        Layout(
            content = {
                Box(Modifier.layoutId(BANNER_ID).clip(RoundedCornerShape(BANNER_CORNER)).background(colors.pictureGround)) {
                    AsyncImage(
                        model = banner.screenshot, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
                        onState = {
                            if (it is AsyncImagePainter.State.Success) shotLoaded = true
                            if (it is AsyncImagePainter.State.Error) onFailed(banner.screenshot)
                        },
                    )
                    if (wheel != null && overlay != null) {
                        Box(
                            Modifier.fillMaxSize().background(
                                Brush.verticalGradient(
                                    1f / 3f to Color.Transparent,
                                    1f to Color.Black.copy(alpha = 0.8f),   // role: the wheel's backing gradient
                                ),
                            ),
                        )
                        Image(
                            overlay, contentDescription = null, contentScale = ContentScale.Fit,
                            modifier = Modifier.align(Alignment.BottomStart).padding(start = BANNER_INSET.dp, bottom = BANNER_INSET.dp)
                                .size(wheel.first.dp, wheel.second.dp),
                        )
                    }
                }
                if (box != null && overlay != null) Box(Modifier.layoutId(BOX_ID)) {
                    // A 3D box is a cut-out: its shadow is a black copy of its own shape, never a rectangle.
                    Image(
                        overlay, contentDescription = null, contentScale = ContentScale.Fit,
                        colorFilter = ColorFilter.tint(colors.background), modifier = Modifier.fillMaxSize().boxDropShadow(),
                    )
                    Image(overlay, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                }
                facts?.let { Box(Modifier.layoutId(FACTS_ID)) { it() } }
                synopsis?.let { Box(Modifier.layoutId(SYNOPSIS_ID)) { it(Modifier) } }
            },
        ) { measurables, constraints ->
            fun of(id: String) = measurables.firstOrNull { it.layoutId == id }
            val width = constraints.maxWidth
            val bannerP = of(BANNER_ID)!!.measure(Constraints.fixed(width, bh.dp.roundToPx()))
            val boxP = box?.let { (bw, bhh) -> of(BOX_ID)?.measure(Constraints.fixed(bw.dp.roundToPx(), bhh.dp.roundToPx())) }
            val factsX = detailsPlacement(bh, box, null, null).factsX.dp.roundToPx()
            val factsP = of(FACTS_ID)?.measure(Constraints(maxWidth = (width - factsX).coerceAtLeast(0)))
            val synopsisP = of(SYNOPSIS_ID)?.measure(Constraints(maxWidth = width))
            val at = detailsPlacement(bh, box, factsP?.height?.toDp()?.value, synopsisP?.height?.toDp()?.value)
            layout(width, at.bottom.dp.roundToPx()) {
                bannerP.place(0, 0)
                boxP?.place(at.boxX.dp.roundToPx(), at.boxY.dp.roundToPx())
                factsP?.place(factsX, at.factsY.dp.roundToPx())
                synopsisP?.place(0, at.synopsisY.dp.roundToPx())
            }
        }
    }
}

private const val BANNER_ID = "banner"
private const val BOX_ID = "box"
private const val FACTS_ID = "facts"
private const val SYNOPSIS_ID = "synopsis"

/** The banner's corner radius. */
private val BANNER_CORNER = 12.dp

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
