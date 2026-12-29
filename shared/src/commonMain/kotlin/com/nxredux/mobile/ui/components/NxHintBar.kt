package com.nxredux.mobile.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.dp
import com.nxredux.mobile.shared.res.Res
import com.nxredux.mobile.shared.res.nav_button_a
import com.nxredux.mobile.shared.res.nav_button_b
import com.nxredux.mobile.shared.res.nav_button_menu
import com.nxredux.mobile.shared.res.nav_button_select
import com.nxredux.mobile.shared.res.nav_button_start
import com.nxredux.mobile.shared.res.nav_button_x
import com.nxredux.mobile.shared.res.nav_button_y
import com.nxredux.mobile.shared.res.nav_dpad_horizontal
import com.nxredux.mobile.shared.res.nav_dpad_vertical
import com.nxredux.mobile.shared.res.nav_ps_circle
import com.nxredux.mobile.shared.res.nav_ps_cross
import com.nxredux.mobile.shared.res.nav_ps_square
import com.nxredux.mobile.shared.res.nav_ps_triangle
import com.nxredux.mobile.shared.res.nav_trigger_l1
import com.nxredux.mobile.shared.res.nav_trigger_l2
import com.nxredux.mobile.shared.res.nav_trigger_r1
import com.nxredux.mobile.shared.res.nav_trigger_r2
import com.nxredux.mobile.ui.pad.NxButton
import com.nxredux.mobile.ui.pad.PadIcon
import com.nxredux.mobile.ui.theme.LocalNxColors
import com.nxredux.mobile.ui.theme.LocalNxFont
import com.nxredux.mobile.ui.theme.NxDefaults
import com.nxredux.mobile.ui.theme.NxTextSizes
import com.nxredux.mobile.ui.theme.pinned
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.draw.alpha

data class Hint(val button: NxButton, val label: String, val touch: HintTouch = HintTouch.None)

/** Hint-bar slot of each button: Options (MENU) always leads, then the pad left to right: d-pad, left shoulders, SELECT / START, face buttons Y X B A, right shoulders. */
private fun NxButton.padPosition(): Int = when (this) {
    NxButton.MENU -> -1 // Options leads every bar wherever MENU sits on the pad, so it is always found in the same spot
    NxButton.UP, NxButton.DOWN, NxButton.LEFT, NxButton.RIGHT, NxButton.L3 -> 0
    NxButton.L2 -> 1; NxButton.L1 -> 2
    NxButton.SELECT -> 3; NxButton.HOME -> 4; NxButton.START -> 5
    NxButton.Y -> 6; NxButton.X -> 7; NxButton.B -> 8; NxButton.A -> 9
    NxButton.C_UP, NxButton.C_DOWN, NxButton.C_LEFT, NxButton.C_RIGHT, NxButton.R3 -> 9
    NxButton.R1 -> 10; NxButton.R2 -> 11
}

/** [hints] with Options (MENU) first, then in the order their buttons sit on the pad, so a hint bar reads like the controller in hand; ties keep their given order. */
fun List<Hint>.inPadOrder(): List<Hint> = sortedBy { it.button.padPosition() }

/** Text label for a button (the on-screen pad's default label, [PadProfile.label]); the hint bar renders the glyph art instead. */
fun NxButton.glyph(): String = when (this) {
    NxButton.A -> "A"; NxButton.B -> "B"; NxButton.X -> "X"; NxButton.Y -> "Y"
    NxButton.L1 -> "L1"; NxButton.R1 -> "R1"; NxButton.L2 -> "L2"; NxButton.R2 -> "R2"
    NxButton.START -> "START"; NxButton.SELECT -> "SELECT"; NxButton.MENU -> "MENU"; NxButton.HOME -> "HOME"
    NxButton.L3 -> "L3"; NxButton.R3 -> "R3"
    NxButton.UP -> "▲"; NxButton.DOWN -> "▼"; NxButton.LEFT -> "◀"; NxButton.RIGHT -> "▶"
    NxButton.C_UP -> "▲"; NxButton.C_DOWN -> "▼"; NxButton.C_LEFT -> "◀"; NxButton.C_RIGHT -> "▶"
}

/** The NX Redux `nav_*` glyph art for this button. */
fun NxButton.navDrawable(): DrawableResource = when (this) {
    NxButton.A -> Res.drawable.nav_button_a
    NxButton.B -> Res.drawable.nav_button_b
    NxButton.X -> Res.drawable.nav_button_x
    NxButton.Y -> Res.drawable.nav_button_y
    NxButton.MENU, NxButton.HOME, NxButton.L3, NxButton.R3 -> Res.drawable.nav_button_menu   // no stick-click art: never hinted
    NxButton.START -> Res.drawable.nav_button_start
    NxButton.SELECT -> Res.drawable.nav_button_select
    NxButton.L1 -> Res.drawable.nav_trigger_l1
    NxButton.L2 -> Res.drawable.nav_trigger_l2
    NxButton.R1 -> Res.drawable.nav_trigger_r1
    NxButton.R2 -> Res.drawable.nav_trigger_r2
    NxButton.UP, NxButton.DOWN, NxButton.C_UP, NxButton.C_DOWN -> Res.drawable.nav_dpad_vertical
    NxButton.LEFT, NxButton.RIGHT, NxButton.C_LEFT, NxButton.C_RIGHT -> Res.drawable.nav_dpad_horizontal
}

/** The hint art for a pad symbol: Kenney's PlayStation prompts (CC0), in the `nav_*` art's white-disc style. */
fun PadIcon.navDrawable(): DrawableResource = when (this) {
    PadIcon.PS_CROSS -> Res.drawable.nav_ps_cross
    PadIcon.PS_CIRCLE -> Res.drawable.nav_ps_circle
    PadIcon.PS_TRIANGLE -> Res.drawable.nav_ps_triangle
    PadIcon.PS_SQUARE -> Res.drawable.nav_ps_square
}

/** Fixed hint element height, screen-independent so the hint bar is the same physical size on any display. */
val HINT_GLYPH_SIZE: Dp = 18.dp

/** The transparent margin round the pad art's disc, as a share of the glyph's box (16 px of the 128 px art; the badge's too). */
internal const val NAV_ART_MARGIN = 16f / 128f

@Composable
fun NxButtonGlyph(button: NxButton, size: Dp, modifier: Modifier = Modifier, tint: Color = LocalNxColors.current.main) {
    if (button == NxButton.SELECT || button == NxButton.START) NxShapeGlyph(button == NxButton.START, size, modifier, tint)
    else NxArtGlyph(button.navDrawable(), button.name, size, modifier, tint)
}

/**
 * SELECT's and START's glyph: the other buttons' disc (the middle 3/4 of a [size] box, as the 128 px art's 96 px disc)
 * with a shape cut in the bar's dark where their art had the word, too small to read at a hint's size: START a play
 * triangle ([start]), SELECT a rounded rectangle.
 */
@Composable
private fun NxShapeGlyph(start: Boolean, size: Dp, modifier: Modifier, tint: Color) {
    val cut = LocalNxColors.current.badgeText
    Canvas(modifier.size(size)) {
        val r = this.size.minDimension * 0.75f / 2
        val c = center
        drawCircle(tint, r, c)
        if (start) {
            // The triangle's centroid on the disc's centre, its point to the right.
            val h = r * 0.95f; val w = h * 0.87f
            drawPath(Path().apply {
                moveTo(c.x - w / 3, c.y - h / 2); lineTo(c.x + w * 2 / 3, c.y); lineTo(c.x - w / 3, c.y + h / 2); close()
            }, cut)
        } else {
            val w = r * 1.1f; val h = r * 0.62f
            drawRoundRect(cut, Offset(c.x - w / 2, c.y - h / 2), Size(w, h), CornerRadius(h * 0.25f))
        }
    }
}

@Composable
private fun NxArtGlyph(art: DrawableResource, description: String, size: Dp, modifier: Modifier = Modifier, tint: Color = LocalNxColors.current.main) {
    Image(
        painter = painterResource(art),
        contentDescription = description,
        modifier = modifier.size(size),
        contentScale = ContentScale.Fit,
        // The art's white disc in the UI ink, its colours (the d-pad's red) scaled alike: a multiply.
        colorFilter = ColorFilter.tint(tint, BlendMode.Modulate),
    )
}

/**
 * A pad label that has no `nav_*` art ("C", "Mode") as a badge matching that art: one character sits on a white disc
 * filling the middle 3/4 of a [size] box (as the 128 px art's 96 px disc does); a longer label ("TA", "Opt 1") on a
 * white pill of the disc's height that widens to fit it, at the same text size. The text is in the dark of the bar behind.
 */
@Composable
fun NxBadgeGlyph(text: String, size: Dp, modifier: Modifier = Modifier, tint: Color = LocalNxColors.current.main) {
    val disc = size * 0.75f
    val fontSize = NxTextSizes.badge(disc).pinned()   // ~60% of the disc, whatever the label's length or the font scale
    val label = @Composable {
        Text(text, color = LocalNxColors.current.badgeText, fontFamily = LocalNxFont.current, fontWeight = FontWeight.Bold,
            fontSize = fontSize, lineHeight = fontSize, maxLines = 1, softWrap = false, textAlign = TextAlign.Center)
    }
    if (text.length <= 1) {
        Box(modifier.size(size), contentAlignment = Alignment.Center) {
            Box(Modifier.size(disc).background(tint, CircleShape), contentAlignment = Alignment.Center) { label() }
        }
    } else {
        // The same margin round the pill as round the disc, so the spacing in the bar matches.
        Box(modifier.height(size).padding(horizontal = (size - disc) / 2), contentAlignment = Alignment.Center) {
            Box(Modifier.height(disc).widthIn(min = disc).background(tint, RoundedCornerShape(50)).padding(horizontal = disc * 0.3f),
                contentAlignment = Alignment.Center) { label() }
        }
    }
}

/** The room between two hints in the bar. */
private val HINT_GAP = 18.dp

/** The hint bar's height: its glyph row and 6 dp above and below ([NxHintBar]'s padding). */
internal val NX_HINT_BAR_ROW_HEIGHT: Dp = HINT_GLYPH_SIZE + 12.dp

/**
 * Hint bars below draw nothing and take no room ([NxHintBar]): the Game Switcher with Layouts → Button hints hidden. A
 * bar that must show (a pop-up's) passes `always`.
 */
val LocalNxHintBarHidden = staticCompositionLocalOf { false }

/**
 * A typed prompt is open on the page below ([com.nxredux.mobile.ui.textEntryOpen] of its screen): its hint bars keep
 * their room but show nothing ([hintBarShowsHints]), as the keyboard slides over them or lies right under them.
 */
val LocalNxPageTyping = compositionLocalOf { false }

/**
 * The hint bars below's side padding: the page's text edge (Settings: its section words',
 * [com.nxredux.mobile.ui.settingsSectionStart]; a List game list: its names'), so the bar lines up with the text above
 * it, its first glyph's disc on that edge. Null: the page inset ([nxPageInset]).
 */
val LocalNxHintBarStart = staticCompositionLocalOf<Dp?> { null }

/** The hint bars below's right padding when it differs from their left ([LocalNxHintBarStart]): a two-pane right pane's. */
val LocalNxHintBarEnd = staticCompositionLocalOf<Dp?> { null }

/**
 * How far the hint bars below reach back past their own start: a two-pane right pane's, the left pane's width
 * ([com.nxredux.mobile.ui.HintsFromScreenStart]), so its hints start on the screen's page inset as a one-pane page's do.
 * Bars embedded in a card or box keep to it (0).
 */
val LocalNxHintBarReach = staticCompositionLocalOf { 0.dp }

/**
 * The hint bars below's least height, their hints centred in it: defaults to the main menu's tab row's
 * ([MENU_TAB_ROW_HEIGHT]), so every screen's hints sit at the same baseline. Null: as tall as a glyph and its padding
 * (used by compact embedded bars like [NxEmptyState] and [NxHelpNote]).
 */
val LocalNxHintBarHeight = staticCompositionLocalOf<Dp?> { MENU_TAB_ROW_HEIGHT }

/** Hint bars below keep their height when empty ([NxHintBar]'s keepHeight): provided by the two-pane screens ([com.nxredux.mobile.ui.SplitPanes], Settings' stage). */
val LocalNxHintBarKeepHeight = staticCompositionLocalOf { false }

/**
 * Whether hint bars below put their hints at their end ([hintBarStartX]): only where something else holds the row's
 * start (the Game Switcher's info, setup's buttons). Every other bar starts at its start edge.
 */
val LocalNxHintBarAlignEnd = staticCompositionLocalOf { false }

/**
 * Whether a hint bar is drawn under [footer] and [hidden] ([LocalNxHintBarHidden]). One not drawn takes no room either,
 * a kept height ([LocalNxHintBarKeepHeight]) included, so no pane keeps a row for it. Touch only ([FooterMode.BUTTONS])
 * there is none: its hints are reached by touch. [always]: a bar that must show (a pop-up's).
 */
internal fun hintBarDrawn(footer: FooterMode, hidden: Boolean, always: Boolean): Boolean =
    footer != FooterMode.BUTTONS && (always || !hidden)

/**
 * Whether a drawn hint bar shows its hints: not while the keyboard types into a prompt over the page ([typing]), where
 * the bar would sit dimmed between the prompt and the keys or show through the keyboard's slide, unless it is a bar that must show ([always]: the keyboard's
 * own). One that does not keeps its room, so the page above it never moves.
 */
internal fun hintBarShowsHints(typing: Boolean, always: Boolean): Boolean = !typing || always

/** The Game Switcher's bar's share of the ground ([NxColors.scrimSwitcher]'s alpha), the menus' top band's edge ([com.nxredux.mobile.ui.games.nxTopBandFade]). */
val NX_SWITCHER_BAR_ALPHA: Float = NxDefaults.colors.scrimSwitcher.alpha

/** The hint bar's room above and below its row ([NxHintBar]); a page's top line keeps the same off the screen's top edge. */
val NX_HINT_BAR_PAD = 6.dp

/**
 * [onHint], when given, makes each hint tappable: tapping it sends that hint's button. Each hint's glyph comes from
 * [LocalHintGlyphs]: the standard art, a pad symbol's art, the on-screen pad's label as a badge, or no glyph (the hint's
 * text alone, still tappable, where the on-screen pad does not draw the button). On a touch-only screen
 * ([LocalFooterMode] BUTTONS: no controller, no on-screen pad) it draws nothing and takes no room. [scrim]: the bar's ground.
 * [keepHeight]: an empty bar keeps a glyph's height (the two-pane Settings, where only the focused pane has hints, so
 * both panes' rows stay level). Under [LocalNxHintBarHidden] it draws nothing unless [always]. Under the
 * typing keyboard it keeps its room but shows nothing ([hintBarShowsHints]).
 */
@Composable
fun NxHintBar(
    hints: List<Hint>, modifier: Modifier = Modifier, onHint: ((NxButton) -> Unit)? = null, scrim: Color = LocalNxColors.current.scrimHints,
    keepHeight: Boolean = LocalNxHintBarKeepHeight.current,
    always: Boolean = false,
) {
    val colors = LocalNxColors.current
    val pageInset = nxPageInset()
    // A touch-only screen has no hint bar: its hints are reached by touch ([Hint.touch], taps, long press, back).
    if (!hintBarDrawn(LocalFooterMode.current, LocalNxHintBarHidden.current, always)) return
    val shows = hintBarShowsHints(LocalNxPageTyping.current, always)
    val tap = onHint.takeIf { shows }
    val glyphs = LocalHintGlyphs.current
    val labelSize = nxHintLabelSize()
    val glyphSize = HINT_GLYPH_SIZE
    // The hints in pad order, each whole or not at all; too many for the bar (a phone's portrait width with five hints),
    // some are left out ([hintsKept]). The bar's height is a glyph's whatever is left out.
    val ordered = hints.inPadOrder()
    val alignEnd = LocalNxHintBarAlignEnd.current
    Layout(
        content = {
            ordered.map { it to glyphs.glyphFor(it.button) }.forEachIndexed { i, (hint, glyph) ->
                val clickable = if (tap != null) Modifier.nxPress { tap(hint.button) } else Modifier
                // When left-aligned, the first glyph is pulled back by the art's transparent margin so its disc sits on the text edge.
                val item = if (!alignEnd && i == 0 && glyph != HintGlyph.TextOnly) Modifier.offset(x = -(glyphSize * NAV_ART_MARGIN)).then(clickable) else clickable
                NxHintItem(hint, glyph, glyphSize, labelSize, item)
            }
        },
        modifier = modifier.reachBack(LocalNxHintBarReach.current).then(if (shows) Modifier else Modifier.alpha(0f)).fillMaxWidth().background(scrim)   // role: a bar under the typing keyboard, its room kept
            .then(LocalNxHintBarHeight.current?.let { Modifier.heightIn(min = it) } ?: Modifier)
            .padding(
                start = LocalNxHintBarStart.current ?: pageInset.start, end = LocalNxHintBarEnd.current ?: LocalNxHintBarStart.current ?: pageInset.end,
                top = NX_HINT_BAR_PAD, bottom = NX_HINT_BAR_PAD,
            ).let { if (keepHeight) it.heightIn(min = glyphSize) else it },
    ) { measurables, c ->
        val gap = HINT_GAP.roundToPx()
        val all = measurables.map { it.measure(Constraints(maxHeight = c.maxHeight)) }
        val kept = hintsKept(hints, ordered.zip(all).associate { (hint, p) -> hint to p.width }, gap, c.maxWidth)
        val shown = ArrayList<Pair<Placeable, Int>>()
        var end = 0
        ordered.forEachIndexed { k, hint ->
            if (hint !in kept) return@forEachIndexed
            val p = all[k]
            val x = if (shown.isEmpty()) 0 else end + gap
            shown += p to x
            end = x + p.width
        }
        val h = maxOf(shown.maxOfOrNull { it.first.height } ?: 0, c.minHeight)
        val startX = hintBarStartX(alignEnd, c.hasBoundedWidth, c.maxWidth, end)
        layout(hintBarWidth(c.hasBoundedWidth, c.maxWidth, end), h) {
            shown.forEach { (p, x) -> p.place(startX + x, (h - p.height) / 2) }
        }
    }
}

/**
 * One hint as a bar draws it: its [glyph] at [glyphSize] (none text-only), then its label in capitals at [labelSize].
 * A panel with hints of its own may tint the glyph ([glyphTint]) and label ([labelColor]) and space them ([gap]).
 */
@Composable
internal fun NxHintItem(
    hint: Hint, glyph: HintGlyph, glyphSize: Dp, labelSize: TextUnit, modifier: Modifier = Modifier,
    glyphTint: Color = LocalNxColors.current.inkDim, labelColor: Color = LocalNxColors.current.inkOpen, gap: Dp = 3.dp,
    labelLineHeight: TextUnit = labelSize,
) {
    // At least a glyph's height, so a text-only hint's tap target is as tall as the others.
    Row(modifier.heightIn(min = glyphSize), verticalAlignment = Alignment.CenterVertically) {
        when (glyph) {
            is HintGlyph.Art -> NxButtonGlyph(glyph.button, size = glyphSize, tint = glyphTint)
            is HintGlyph.Badge -> NxBadgeGlyph(glyph.text, size = glyphSize, tint = glyphTint)
            is HintGlyph.Icon -> NxArtGlyph(glyph.icon.navDrawable(), glyph.icon.label, size = glyphSize, tint = glyphTint)
            HintGlyph.TextOnly -> Unit
        }
        if (glyph != HintGlyph.TextOnly) Spacer(Modifier.width(gap))
        Text(hint.label.uppercase(), color = labelColor, fontFamily = LocalNxFont.current, fontWeight = FontWeight.SemiBold, fontSize = labelSize, lineHeight = labelLineHeight, maxLines = 1, softWrap = false)
    }
}

/**
 * A few [hints] in a row, in the given order (most wanted first): as many as fit [room] with [HINT_GAP] between,
 * always the first. The main menu's, beside its bottom tabs (it has no hint bar). A tap sends its button to [onHint].
 */
@Composable
internal fun NxFittedHints(hints: List<Hint>, room: Dp, onHint: ((NxButton) -> Unit)?, modifier: Modifier = Modifier) {
    if (hints.isEmpty()) return
    val glyphs = LocalHintGlyphs.current
    val glyphSize = HINT_GLYPH_SIZE
    val labelSize = nxHintLabelSize()
    Layout(
        content = {
            hints.forEach { hint ->
                NxHintItem(hint, glyphs.glyphFor(hint.button), glyphSize, labelSize, if (onHint != null) Modifier.nxPress { onHint(hint.button) } else Modifier)
            }
        },
        modifier = modifier,
    ) { measurables, c ->
        val gap = HINT_GAP.roundToPx()
        val roomPx = room.roundToPx()
        val all = measurables.map { it.measure(Constraints(maxHeight = c.maxHeight)) }
        val shown = ArrayList<Pair<Placeable, Int>>()
        var end = 0
        for (p in all) {
            val x = if (shown.isEmpty()) 0 else end + gap
            if (shown.isNotEmpty() && x + p.width > roomPx) break
            shown += p to x
            end = x + p.width
        }
        val h = shown.maxOfOrNull { it.first.height } ?: 0
        layout(end, h) { shown.forEach { (p, x) -> p.place(x, (h - p.height) / 2) } }
    }
}

/**
 * How many of [widths] (px, most wanted first) fit [room] px with [gap] px between them: the first ones up to the one
 * that would run past it, none when even the first does not fit.
 */
internal fun hintsThatFit(widths: List<Int>, gap: Int, room: Int): Int {
    var end = 0
    widths.forEachIndexed { i, w ->
        end += w + if (i > 0) gap else 0
        if (end > room) return i
    }
    return widths.size
}

/** The first [fit] of [hints] (most wanted first), in the bar's pad order. */
internal fun prioritisedHints(hints: List<Hint>, fit: Int): List<Hint> = hints.take(fit.coerceAtLeast(0)).inPadOrder()

/**
 * [hints] (most wanted first) beside the main menu's tab words in [room]: as many as fit whole ([hintsThatFit]), the
 * least wanted left out first, possibly all; those kept drawn in the bar's pad order ([prioritisedHints]), [HINT_GAP]
 * apart. A tap sends its button to [onHint].
 */
@Composable
internal fun NxPriorityHints(hints: List<Hint>, room: Dp, onHint: ((NxButton) -> Unit)?, modifier: Modifier = Modifier) {
    if (hints.isEmpty()) return
    val glyphs = LocalHintGlyphs.current
    val glyphSize = HINT_GLYPH_SIZE
    val labelSize = nxHintLabelSize()
    Layout(
        content = {
            hints.forEach { hint ->
                NxHintItem(hint, glyphs.glyphFor(hint.button), glyphSize, labelSize, if (onHint != null) Modifier.nxPress { onHint(hint.button) } else Modifier)
            }
        },
        modifier = modifier,
    ) { measurables, c ->
        val gap = HINT_GAP.roundToPx()
        val all = measurables.map { it.measure(Constraints(maxHeight = c.maxHeight)) }
        val shown = prioritisedHints(hints, hintsThatFit(all.map { it.width }, gap, room.roundToPx())).map { all[hints.indexOf(it)] }
        val h = shown.maxOfOrNull { it.height } ?: 0
        val w = shown.sumOf { it.width } + gap * (shown.size - 1).coerceAtLeast(0)
        layout(w, h) {
            var x = 0
            shown.forEach { p -> p.place(x, (h - p.height) / 2); x += p.width + gap }
        }
    }
}

/** A hint's label size: [NxTextSizes.hint]; the main menu's tab words share it. */
@Composable
internal fun nxHintLabelSize(): TextUnit = NxTextSizes.hint.pinned()

/**
 * The hints of [hints] a bar [room] wide shows, each [widths] wide and [gap] apart. When not all fit, every list's own go
 * first ([plainHint]), then Scroll, whose cue is the fade at the cut edge too, then the rest from the end, those that act
 * or answer (A, B, START) last of all.
 */
internal fun hintsKept(hints: List<Hint>, widths: Map<Hint, Int>, gap: Int, room: Int): List<Hint> {
    fun fits(l: List<Hint>) = l.sumOf { widths.getValue(it) } + gap * (l.size - 1).coerceAtLeast(0) <= room
    if (fits(hints)) return hints
    val own = hints.filterNot(::plainHint)
    if (fits(own)) return own
    return generateSequence(own - NX_SCROLL_HINT) { l -> l - (l.lastOrNull { it.button !in ANSWERS } ?: l.last()) }.first(::fits)
}

private val ANSWERS = setOf(NxButton.A, NxButton.B, NxButton.START)

/** A hint every list has, the first to go when a bar's hints don't fit ([NxHintBar]): A "Select" and B "Back". */
internal fun plainHint(h: Hint): Boolean =
    h.button == NxButton.A && h.label.equals("Select", true) || h.button == NxButton.B && h.label.equals("Back", true)

/** The bar widened by [reach] past its start, drawn from there; its own room in the layout unchanged. */
private fun Modifier.reachBack(reach: Dp): Modifier = if (reach <= 0.dp) this else layout { m, c ->
    val r = reach.roundToPx()
    val p = m.measure(if (c.hasBoundedWidth) c.copy(minWidth = c.minWidth + r, maxWidth = c.maxWidth + r) else c)
    layout((p.width - r).coerceAtLeast(0), p.height) { p.placeRelative(-r, 0) }
}

/** Where a bar's [hints] (their width) start: at 0, or flush with its end when [alignEnd] and [bounded]. */
internal fun hintBarStartX(alignEnd: Boolean, bounded: Boolean, maxWidth: Int, hints: Int): Int =
    if (alignEnd && bounded) (maxWidth - hints).coerceAtLeast(0) else 0

/**
 * The hint bar's width: the [maxWidth] it is given, or, asked [bounded] false (an intrinsic width: NxEmptyState sizes
 * its bar to the pills), its [hints]' own, so it never reports an infinite size.
 */
internal fun hintBarWidth(bounded: Boolean, maxWidth: Int, hints: Int): Int = if (bounded) maxWidth else hints
