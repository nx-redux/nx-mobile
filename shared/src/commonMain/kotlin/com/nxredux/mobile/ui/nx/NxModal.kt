package com.nxredux.mobile.ui.nx

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.verticalScroll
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
import com.nxredux.mobile.ui.SetupButtons
import kotlinx.coroutines.flow.Flow

/**
 * The top of the NX keyboard ([com.nxredux.mobile.ui.keyboard.NxKeyboardBar]) where it rests, in the window; null while
 * none is up. The keyboard lies over its page, which keeps its size, so a modal lifts clear of it wherever its page put it.
 */
internal val nxKeyboardTop = mutableStateOf<Float?>(null)

/** Inside a modal: it is in that short room, so its content drops its labels for words inside the fields. */
val LocalModalTight = compositionLocalOf { false }

/**
 * The one modal frame: scrim, a dark panel holding a lighter card (a small caption and [content]), and below the card
 * a footer that follows [LocalFooterMode]: tappable key hints when a pad or controller exists, real buttons otherwise
 * (never for a MENU). A tap on the scrim sends B (A for INFO), unless [scrimDismisses] is false (it then only blocks
 * the page below). Every hint or button tap is delivered through [onButton], exactly as a pad press would be.
 * A card taller than the room scrolls, its edges fading while there is more that way ([nxScrollFade]); with [scrollSteps] (the host's d-pad presses for it, -1 up and +1 down)
 * the key hints also lead with a d-pad Scroll hint while it overflows, whose tap steps down (back to the top at the end).
 */
@Composable
fun NxModal(
    caption: String?, kind: ModalKind, onButton: (NxButton) -> Unit,
    confirmLabel: String = "OK", cancelLabel: String = "Cancel", scrimDismisses: Boolean = true,
    maxWidth: Dp = 420.dp,
    scrollSteps: Flow<Int>? = null,
    buttonFocus: Int = -1,
    /** False: no footer under the card (a prompt the NX keyboard types: its Done key, START and B answer it). */
    actions: Boolean = true,
    below: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalNxColors.current
    val stepPx = with(LocalDensity.current) { SCROLL_STEP.toPx() }
    val steps = rememberStepScroll(stepPx, steps = scrollSteps)
    val scroll = steps.state
    val base = modalFooter(kind, LocalFooterMode.current, confirmLabel, cancelLabel)
    val footer = if (scrollSteps != null && base is ModalFooter.Hints && scroll.maxValue > 0) ModalFooter.Hints(listOf(Hint(NxButton.DOWN, "Scroll")) + base.hints) else base
    val dismiss = if (kind == ModalKind.INFO) NxButton.A else NxButton.B
    val padVisible = LocalPadBelow.current
    // The Scroll hint's tap is the modal's own: a host maps every button but B to confirm.
    val onFooter: (NxButton) -> Unit = { b ->
        if (b == NxButton.DOWN) steps.onScrollHint()
        else onButton(b)
    }
    // Landscape (no pad): the screen slot is the whole window, so imePadding lifts the panel exactly above the keyboard.
    // Portrait: the keyboard lands mostly on the pad band, so no IME padding (the card scrolls if it is ever covered).
    // A tap gesture, not clickable: no full-screen ripple, and the scrim is not focusable or clicked by a hardware Enter.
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
    val tight = keyboardTop != null && with(density) { keyboardTop.toDp() } < TIGHT_ROOM
    val enter = rememberOverlayEnter()
    // The room over the NX keyboard is known once this box and the keys have been placed, a frame after they compose:
    // the panel is not drawn in that frame, so it is first seen where it stays. Read in the layer only.
    var placed by remember { mutableStateOf(modalDrawnAtOnce(typed = !actions, keyboardUp = nxKeyboardTop.value != null)) }
    LaunchedEffect(Unit) { if (!placed) { withFrameNanos { }; placed = true } }
    // The gesture starts once: read through a state, it sends the tap to the handler of the composition on screen.
    val scrimTap by rememberUpdatedState { if (scrimDismisses) onButton(dismiss) }
    Box(
        Modifier.fillMaxSize().then(if (!padVisible) Modifier.imePadding() else Modifier).overlayScrim(LocalNxColors.current.scrimModal, enter)
            .onGloballyPositioned { c -> bottom = c.positionInRoot().y + c.size.height; rootHeight = c.findRootCoordinates().size.height.toFloat() }
            .pointerInput(Unit) { detectTapGestures { scrimTap() } }
            .padding(bottom = covered),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            // 24dp from every screen edge: a tall card (long notes in landscape) stops short of the top and bottom too.
            // Above a keyboard the space is short: 8dp there, so a prompt's field and buttons fit without scrolling.
            Modifier.padding(horizontal = MODAL_MARGIN, vertical = if (tight) 4.dp else if (covered > 0.dp) 8.dp else MODAL_MARGIN).widthIn(max = maxWidth).fillMaxWidth().graphicsLayer { alpha = if (placed) 1f else 0f }.overlayPanel(enter).background(LocalNxColors.current.modalPanel, RoundedCornerShape(24.dp))
                .pointerInput(Unit) { detectTapGestures { } }   // taps inside stay inside
                .padding(if (tight) 6.dp else MODAL_PANEL_PAD),
        ) {
            // The card: its text scrolls; the buttons under it on the panel stay pinned, so a landscape keyboard leaving
            // ~125dp still shows them.
            Column(Modifier.weight(1f, fill = false).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(LocalNxColors.current.modalCard).padding(if (tight) 10.dp else MODAL_CARD_PAD)) {
                Column(Modifier.weight(1f, fill = false).fillMaxWidth().nxScrollFade(scroll).verticalScroll(scroll)) {
                    if (caption != null && !tight) {
                        // The title, brighter than anything the card labels under it.
                        Text(caption, color = colors.listText, fontFamily = LocalNxFont.current, fontWeight = FontWeight.SemiBold, fontSize = nxModalText(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(MODAL_CAPTION_GAP))
                    }
                    CompositionLocalProvider(LocalModalTight provides tight) { content() }
                }
            }
            // The actions, on the panel under the card: what the card says or sets up, these do.
            if (!tight && actions) NxModalFooter(footer, onFooter, buttonFocus)
            if (below != null) below()
        }
    }
}

/**
 * Whether a modal's panel is drawn from its first frame: not one the NX keyboard types ([typed]) nor one opened over
 * that keyboard ([keyboardUp]: a problem over a prompt), whose place above the keys is measured in that frame.
 */
internal fun modalDrawnAtOnce(typed: Boolean, keyboardUp: Boolean): Boolean = !typed && !keyboardUp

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
    val style = TextStyle(fontFamily = LocalNxFont.current, fontWeight = FontWeight.SemiBold, fontSize = nxModalText())
    val px = remember(measurer, style) { measurer.measure("Ag", style, maxLines = 1).size.height }
    return with(LocalDensity.current) { px.toDp() }
}

/** The room over a keyboard under which a prompt's box no longer fits as it is: a one-field prompt's own height. */
private val TIGHT_ROOM = 200.dp

/** How far one d-pad press scrolls a modal's card: about three lines of dialog text. */
private val SCROLL_STEP = 72.dp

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
    NxModalActionRow(words.map { it.label }, focus) { onButton(words[it].button) }
}

/** A 36dp pill: primary is the list pill's white on black text; secondary is outlined. */
@Composable
internal fun NxModalButton(action: FooterAction, onClick: () -> Unit) {
    val colors = LocalNxColors.current
    val shape = RoundedCornerShape(50)
    val base = Modifier.height(36.dp).clip(shape).nxPress(onClick)
    val styled = if (action.primary) base.background(colors.main, shape) else base.border(1.dp, colors.inkRing, shape)
    Box(styled.padding(horizontal = 18.dp), contentAlignment = Alignment.Center) {
        Text(action.label, color = if (action.primary) colors.listTextSelected else colors.listText, fontFamily = LocalNxFont.current, fontWeight = FontWeight.SemiBold, fontSize = nxModalButton(), maxLines = 1)
    }
}
