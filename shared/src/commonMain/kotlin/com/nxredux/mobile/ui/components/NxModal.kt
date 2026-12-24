package com.nxredux.mobile.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.Flow
import com.nxredux.mobile.ui.pad.LocalPadBelow
import com.nxredux.mobile.ui.pad.NxButton
import com.nxredux.mobile.ui.theme.LocalNxColors
import com.nxredux.mobile.ui.theme.LocalNxFont
import com.nxredux.mobile.ui.theme.NxTextSizes

/**
 * The top of the NX keyboard ([com.nxredux.mobile.ui.keyboard.NxKeyboardBar]) where it rests, in the window; null while
 * none is up. The keyboard lies over its page, which keeps its size, so a modal lifts clear of it wherever its page put it.
 */
internal val nxKeyboardTop = mutableStateOf<Float?>(null)

/** Inside a modal: it is in that short room, so its content drops its labels for words inside the fields. */
val LocalModalTight = compositionLocalOf { false }

/**
 * The one modal frame: scrim, a dark panel holding a lighter card (a small caption and [content]), and under the card
 * its words as buttons ([NxModalActionRow]; none for a MENU). A tap on the scrim sends B (A for INFO) unless
 * [scrimDismisses] is false (it then only blocks the page below). Every tap is delivered through [onButton], exactly as
 * a pad press would be. A card taller than the room scrolls under [nxScrollFade]; with [scrollSteps] (the host's d-pad
 * presses for it, -1 up and +1 down) and a pad, a Scroll word steps it down (back to the top at the end).
 */
@Composable
fun NxModal(
    caption: String?, kind: ModalKind, onButton: (NxButton) -> Unit,
    confirmLabel: String = "OK", cancelLabel: String = "Cancel", scrimDismisses: Boolean = true,
    maxWidth: Dp = MODAL_MAX_WIDTH,
    scrollSteps: Flow<Int>? = null,
    buttonFocus: Int = -1,
    /** False: no footer under the card (a prompt the NX keyboard types: its Done key, START and B answer it). */
    actions: Boolean = true,
    below: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalNxColors.current
    val steps = rememberStepScroll(steps = scrollSteps)
    val base = modalFooter(kind, LocalFooterMode.current, confirmLabel, cancelLabel)
    val footer = if (base is ModalFooter.Hints) ModalFooter.Hints(base.hints.withScrollHint(scrollSteps != null && steps.canScroll)) else base
    val dismiss = if (kind == ModalKind.INFO) NxButton.A else NxButton.B
    val padVisible = LocalPadBelow.current
    // The Scroll hint's tap is the modal's own: a host maps every button but B to confirm.
    val onFooter: (NxButton) -> Unit = { b ->
        if (b == NxButton.DOWN) steps.onScrollHint()
        else onButton(b)
    }
    // Landscape (no pad): the screen slot is the whole window, so imePadding lifts the panel exactly above the keyboard.
    // Portrait: the keyboard lands mostly on the pad band, so no IME padding (the card scrolls if it is ever covered).
    // The keyboard can cover part of this box (NX's anywhere; Android's over a pad, where there is no IME padding): the
    // panel centres in what is left above it.
    val density = LocalDensity.current
    val imeBottom = WindowInsets.ime.getBottom(density)
    var bottom by remember { mutableFloatStateOf(0f) }
    var rootHeight by remember { mutableFloatStateOf(0f) }
    val keyboardTop = listOfNotNull(nxKeyboardTop.value, if (padVisible && imeBottom > 0 && rootHeight > 0f) rootHeight - imeBottom else null).minOrNull()
    val covered = if (keyboardTop != null) with(density) { (bottom - keyboardTop).coerceAtLeast(0f).toDp() } else 0.dp
    // A short screen under a keyboard: less than a prompt's own height is left, so the box is its fields alone, each
    // named inside itself. The keyboard's Done confirms; B, START or a tap outside answer it too.
    // Android's keyboard with no pad (landscape) counts for a prompt only: its Done answers in the buttons' place.
    val roomTop = keyboardTop ?: (rootHeight - imeBottom).takeIf { kind == ModalKind.PROMPT && imeBottom > 0 && rootHeight > 0f }
    val tight = roomTop != null && with(density) { roomTop.toDp() } < TIGHT_ROOM
    // The room over the NX keyboard is known once this box and the keys have been placed, a frame after they compose:
    // the panel is not drawn in that frame, so it is first seen where it stays. Read in the layer only.
    var placed by remember { mutableStateOf(modalDrawnAtOnce(typed = !actions, keyboardUp = nxKeyboardTop.value != null)) }
    LaunchedEffect(Unit) { if (!placed) { withFrameNanos { }; placed = true } }
    NxModalFrame(
        onScrimTap = { if (scrimDismisses) onButton(dismiss) },
        outer = (if (!padVisible) Modifier.imePadding() else Modifier)
            .onGloballyPositioned { c -> bottom = c.positionInRoot().y + c.size.height; rootHeight = c.findRootCoordinates().size.height.toFloat() },
        inner = Modifier.padding(bottom = covered),
        // 24dp from every screen edge: a tall card (long notes in landscape) stops short of the top and bottom too.
        // Above a keyboard the space is short: 8dp there, so a prompt's field and buttons fit without scrolling.
        margin = PaddingValues(horizontal = MODAL_MARGIN, vertical = if (tight) 4.dp else if (covered > 0.dp || roomTop != null) 8.dp else MODAL_MARGIN),
        maxWidth = maxWidth,
        panel = Modifier.graphicsLayer { alpha = if (placed) 1f else 0f },
        panelPad = if (tight) 6.dp else MODAL_PANEL_PAD,
        cardPad = PaddingValues(if (tight) 10.dp else MODAL_CARD_PAD),
        below = {
            // The actions, on the panel under the card: what the card says or sets up, these do.
            // Short of room, a prompt's buttons show only while the pad is on one.
            if (actions && (!tight || kind == ModalKind.PROMPT && buttonFocus >= 0)) NxModalFooter(footer, onFooter, buttonFocus)
            if (below != null) below()
        },
    ) {
        Column(Modifier.weight(1f, fill = false).fillMaxWidth().nxStepScroll(steps)) {
            if (caption != null && !tight) {
                // The title, brighter than anything the card labels under it.
                Text(caption, color = colors.listText, fontFamily = LocalNxFont.current, fontWeight = FontWeight.SemiBold, fontSize = NxTextSizes.panelTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(MODAL_CAPTION_GAP))
            }
            CompositionLocalProvider(LocalModalTight provides tight) { content() }
        }
    }
}

/**
 * The frame every modal stands in: the scrim, the dark panel (24 dp corners, [maxWidth] wide at most, [margin] from the
 * screen's edges) and in it the lighter [card] (16 dp corners), with [below] under the card on the panel (a modal's
 * buttons). It fades and rises in ([rememberOverlayEnter]); a tap on the scrim is [onScrimTap], a tap on the panel
 * nothing. [outer] and [inner] are the scrim box's, before the scrim is drawn (a keyboard's inset, which the scrim then
 * stops at) and inside it (room kept from an edge); [panel] the panel's own layer.
 */
@Composable
internal fun NxModalFrame(
    onScrimTap: () -> Unit,
    outer: Modifier = Modifier,
    inner: Modifier = Modifier,
    margin: PaddingValues = PaddingValues(MODAL_MARGIN),
    maxWidth: Dp = MODAL_MAX_WIDTH,
    panel: Modifier = Modifier,
    panelPad: Dp = MODAL_PANEL_PAD,
    cardPad: PaddingValues = PaddingValues(MODAL_CARD_PAD),
    below: (@Composable ColumnScope.() -> Unit)? = null,
    card: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalNxColors.current
    val enter = rememberOverlayEnter()
    // The gesture starts once: read through a state, it sends the tap to the handler of the composition on screen.
    val scrimTap by rememberUpdatedState(onScrimTap)
    Box(
        Modifier.fillMaxSize().then(outer).overlayScrim(colors.scrimModal, enter)
            // A tap gesture, not clickable: no full-screen ripple, and the scrim is not focusable or clicked by a
            // hardware Enter.
            .pointerInput(Unit) { detectTapGestures { scrimTap() } }
            .then(inner),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.padding(margin).widthIn(max = maxWidth).fillMaxWidth().then(panel).overlayPanel(enter).background(colors.modalPanel, RoundedCornerShape(24.dp))
                .swallowTaps()   // taps inside stay inside
                .padding(panelPad),
        ) {
            // The card takes what the panel has left: what stands under it stays pinned, so a landscape keyboard
            // leaving ~125dp still shows a modal's buttons.
            Column(Modifier.weight(1f, fill = false).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(colors.modalCard).padding(cardPad), content = card)
            if (below != null) below()
        }
    }
}

/**
 * Whether a modal's panel is drawn from its first frame: not one the NX keyboard types ([typed]) nor one opened over
 * that keyboard ([keyboardUp]: a problem over a prompt), whose place above the keys is measured in that frame.
 */
internal fun modalDrawnAtOnce(typed: Boolean, keyboardUp: Boolean): Boolean = !typed && !keyboardUp

/** A modal's most width. */
private val MODAL_MAX_WIDTH = 420.dp
/** A modal's distance from every screen edge, away from a keyboard. */
private val MODAL_MARGIN = 24.dp
/** The panel's padding round the card. */
private val MODAL_PANEL_PAD = 8.dp
/** The card's padding round its content. */
private val MODAL_CARD_PAD = 16.dp
/** The space under the caption. */
private val MODAL_CAPTION_GAP = 8.dp

/**
 * The height a footerless modal (a MENU) takes round its content, with no keyboard up: its margins, the panel's and
 * the card's padding, the caption's [captionLine] and the space under it.
 */
internal fun nxMenuModalOverhead(captionLine: Dp): Dp =
    (MODAL_MARGIN + MODAL_PANEL_PAD + MODAL_CARD_PAD) * 2 + captionLine + MODAL_CAPTION_GAP

/** The height of [NxModal]'s one-line caption, measured in the style it is drawn in. */
@Composable
internal fun nxModalCaptionLine(): Dp {
    val measurer = rememberTextMeasurer()
    val style = TextStyle(fontFamily = LocalNxFont.current, fontWeight = FontWeight.SemiBold, fontSize = NxTextSizes.panelTitle)
    val px = remember(measurer, style) { measurer.measure("Ag", style, maxLines = 1).size.height }
    return with(LocalDensity.current) { px.toDp() }
}

/** The room over a keyboard under which a prompt's box no longer fits as it is: a one-field prompt's own height. */
private val TIGHT_ROOM = 200.dp

/**
 * The modal's buttons on the panel under its card ([NxModalActionRow]): its words side by side ([footerWords]), the
 * confirm the accent's, the rest outlined; the pad's ring on the one the host's focus is on ([focus], its place among
 * them), none while the focus is the card's content (a prompt's field, the text). A tap sends its key. Nothing for
 * [ModalFooter.None]. The words carry no pad glyphs: a button that answers the box from anywhere (a typed prompt's
 * START and B) is in the keyboard's own hint row.
 */
@Composable
private fun NxModalFooter(footer: ModalFooter, onButton: (NxButton) -> Unit, focus: Int) {
    val words = footerWords(footer)
    if (words.isEmpty()) return
    // Scroll is the spare one: the card's fade shows there is more, and the pad and a drag reach it.
    NxModalActionRow(words.map { it.label }, focus, spare = words.indexOfFirst { it.button == NxButton.DOWN }) { onButton(words[it].button) }
}
