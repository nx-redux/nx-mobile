package com.nxredux.mobile.ui.nx

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import com.nxredux.mobile.ui.PanelShoulders
import com.nxredux.mobile.ui.panelShoulders

/** The panel's base share of the page's width: 60% of a portrait screen (the list shows beside it), under half a landscape one. */
private const val PANEL_SHARE_PORTRAIT = 0.6f
private const val PANEL_SHARE_LANDSCAPE = 0.45f
/** Room for a tab row's two words, a count and the shoulder glyphs after them. */
private const val PANEL_MIN_DP = 360f
private const val PANEL_MAX_SHARE = 0.8f
private const val SLIDE_IN_MS = 220
/** Leaving is the system's answer to a close: quicker than the arrival. */
private const val SLIDE_OUT_MS = 160

/** Shared inset and typography tokens for right-edge [SlidePanel] drawers (Context Menu, Details, Game Settings, Netplay). */
internal val SLIDE_PANEL_GUTTER = 24.dp
internal val SLIDE_PANEL_EDGE = 20.dp
private val SLIDE_PANEL_TITLE_SIZE = 16.sp

/** True inside a [SlidePanel] (drawn on the lighter [NxColors.modalPanel] surface rather than pure black). */
internal val LocalOnPanel = staticCompositionLocalOf { false }

/** The panel's width on a page [pageDp] wide: its [share] of it, at least 360 dp, but never over 80% of the page (the cap wins). */
internal fun slidePanelWidthDp(pageDp: Float, share: Float): Float =
    minOf(maxOf(pageDp * share, PANEL_MIN_DP), pageDp * PANEL_MAX_SHARE)

/**
 * A panel sliding in from the right over a game list, its full height, while [visible], [slidePanelWidthDp] wide (60%
 * of a portrait screen, 45% of a landscape one): the modals' scrim behind it (a tap on it calls [onDismiss]). Taps
 * inside stay inside. [content] keeps drawing while it slides out, so the caller keeps what it last showed.
 * [fullWidth]: the panel takes the whole width it slides over (a page of pictures that wants the room).
 */
@Composable
fun SlidePanel(
    visible: Boolean, onDismiss: () -> Unit, fullWidth: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val currentVisible by rememberUpdatedState(visible)
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    // The modals' scrim over the list behind; a tap on it closes the panel, as on a modal.
    AnimatedVisibility(
        visible, modifier = Modifier.fillMaxSize(),
        enter = fadeIn(tween(NX_OVERLAY_SCRIM_MS, easing = LinearEasing)), exit = fadeOut(tween(SLIDE_OUT_MS, easing = LinearEasing)),
    ) {
        Box(
            Modifier.fillMaxSize().background(LocalNxColors.current.scrimModal)
                .pointerInput(Unit) { detectTapGestures { if (currentVisible) currentOnDismiss() } },
        )
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // The device's orientation, not this box's shape: a portrait page above the menu pad (or on a near-square
        // screen) is wide and short, yet a portrait one.
        val share = if (LocalPortrait.current) PANEL_SHARE_PORTRAIT else PANEL_SHARE_LANDSCAPE
        val width = if (fullWidth) maxWidth else slidePanelWidthDp(maxWidth.value, share).dp
        val corner = if (fullWidth) 0.dp else 16.dp
        // The panel alone slides, by its own width: it is on screen from the first frame.
        AnimatedVisibility(
            visible, modifier = Modifier.align(Alignment.TopEnd),
            enter = slideInHorizontally(tween(SLIDE_IN_MS, easing = NxMenuEasing)) { it },
            exit = slideOutHorizontally(tween(SLIDE_OUT_MS, easing = NxMenuEasing)) { it },
        ) {
            Column(
                Modifier.width(width).fillMaxHeight()
                    .background(LocalNxColors.current.modalPanel, RoundedCornerShape(topStart = corner, bottomStart = corner))
                    .swallowTaps(),   // taps inside stay inside
            ) {
                CompositionLocalProvider(LocalOnPanel provides true) { content() }
            }
        }
    }
}

/**
 * [SlidePanel] shown while [value] is set, its [content] given the last value so the panel slides out with what it
 * showed after its host has dropped it.
 */
@Composable
fun <T : Any> SlidePanel(
    value: T?, onDismiss: () -> Unit, fullWidth: Boolean = false,
    content: @Composable ColumnScope.(T) -> Unit,
) {
    var last by remember { mutableStateOf(value) }
    if (value != null) last = value
    SlidePanel(value != null, onDismiss, fullWidth) { last?.let { content(it) } }
}

/** The L1 and R1 glyphs a panel's tab row ends with, [size] high in [tint]: a controller's, else the on-screen pad's cap names. */
@Composable
internal fun PanelShoulderGlyphs(shoulders: PanelShoulders, size: Dp, tint: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(SHOULDER_GAP)) {
        if (shoulders == PanelShoulders.CONTROLLER) {
            NxButtonGlyph(NxButton.L1, size, tint = tint)
            NxButtonGlyph(NxButton.R1, size, tint = tint)
        } else {
            NxBadgeGlyph("L", size, tint = tint)
            NxBadgeGlyph("R", size, tint = tint)
        }
    }
}

/** L1/R1 (or skin L/R) shoulder glyphs for right-edge panel tab rows when [room] allows them. */
@Composable
internal fun DrawerShoulderHints(room: Dp) {
    val glyph = HINT_GLYPH_SIZE
    val shoulders = panelShoulders(LocalControllerConnected.current, LocalPadBelow.current)
    if (shoulders != PanelShoulders.NONE && room >= glyph * 2 + SHOULDER_GAP) PanelShoulderGlyphs(shoulders, glyph, LocalNxColors.current.inkDim)
}

/** The gap between a tab row's L1 and R1 glyphs. */
private val SHOULDER_GAP = 6.dp

/**
 * A drawer's word list ([NxList] with no pill): [rows] [SLIDE_PANEL_WORD_ROW] apart, the [selected] word in the
 * accent and the rest in inkDim, under the scroll fade. A tap is the lists' ([onSelect], [onOpen]).
 */
@Composable
internal fun SlidePanelWordList(rows: List<NxRow>, selected: Int, onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalNxColors.current
    NxList(
        rows, selected, onSelect = onSelect, onOpen = onOpen,
        modifier = modifier,
        listState = rememberLazyListState(),
        rowHeightOverride = SLIDE_PANEL_WORD_ROW,
        pillPaddingOverride = 0.dp,
        endPadOverride = 0.dp,
        textSizeOverride = SLIDE_PANEL_WORD_SIZE.pinned(),
        restInk = colors.inkDim,
        wordInk = colors.accent,
        scrollFade = true,
    )
}

/** A drawer word list's row pitch and word size. */
private val SLIDE_PANEL_WORD_ROW = 34.dp
private val SLIDE_PANEL_WORD_SIZE = 20.sp

/** A panel's one line in place of its content (nothing found, still loading): small, grey, centred. */
@Composable
internal fun SlidePanelMessage(text: String) {
    Text(
        text, Modifier.padding(horizontal = 24.dp), color = LocalNxColors.current.hint, fontFamily = LocalNxFont.current,
        fontSize = nxModalSmall(), textAlign = TextAlign.Center,
    )
}

/**
 * Shared header for right-edge [SlidePanel] drawers: [title] (with optional muted [titleNote] and [badge] as a tag pill),
 * optional muted [subtitle] below it, optional [tabs] row, and a 1 dp hairline divider aligned to [gutter].
 */
@Composable
internal fun SlidePanelHeader(
    title: String,
    subtitle: String? = null,
    badge: String? = null,
    titleNote: String? = null,
    gutter: Dp = SLIDE_PANEL_GUTTER,
    tabs: (@Composable () -> Unit)? = null,
) {
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    Column(Modifier.fillMaxWidth().padding(start = gutter, end = gutter, top = SLIDE_PANEL_EDGE, bottom = if (tabs != null) 4.dp else 0.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            val heading = buildAnnotatedString {
                append(title)
                if (!titleNote.isNullOrEmpty()) withStyle(SpanStyle(color = colors.hint)) { append(titleNote) }
            }
            Text(
                heading, Modifier.weight(1f, fill = false), color = colors.listText, fontFamily = font, fontWeight = FontWeight.SemiBold,
                fontSize = SLIDE_PANEL_TITLE_SIZE.pinned(), maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            if (!badge.isNullOrEmpty()) {
                val tagRow = nxTagRowHeight(SLIDE_PANEL_TITLE_SIZE.pinned(), LocalDensity.current)
                Spacer(Modifier.width(nxTagSize(tagRow).gap))
                NxTagPill(badge, rowHeight = tagRow)
            }
        }
        if (!subtitle.isNullOrEmpty()) {
            Spacer(Modifier.height(2.dp))
            Text(
                subtitle, color = colors.hint, fontFamily = font, fontWeight = FontWeight.SemiBold,
                fontSize = NxTextSizes.menuInfo.pinned(), maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
    if (tabs != null) {
        tabs()
    } else {
        Spacer(Modifier.height(10.dp))
    }
    Box(Modifier.fillMaxWidth().padding(horizontal = gutter).height(1.dp).background(colors.inkEdge))
}
