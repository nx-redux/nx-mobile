package com.nxredux.mobile.ui.components

import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import com.nxredux.mobile.ui.LocalSettingsBlock
import com.nxredux.mobile.ui.pad.NxButton
import com.nxredux.mobile.ui.theme.LocalNxColors
import com.nxredux.mobile.ui.theme.LocalNxFont
import com.nxredux.mobile.ui.theme.LocalNxFontWeights
import com.nxredux.mobile.ui.theme.NxColors
import com.nxredux.mobile.ui.theme.NxMotion
import com.nxredux.mobile.ui.theme.NxTextSizes
import com.nxredux.mobile.ui.theme.nxModalSmall
import com.nxredux.mobile.ui.theme.nxModalText
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp

/*
 * The touch rows both settings lists draw: the app's Settings rows (NxSettingsRow.kt) and the in-game menu's options
 * rows (InGameMenuOptions.kt). A bold name with its description under it, an info icon when the text says more than the
 * row shows, and a control by the values ([nxSettingControl]): a switch, a segmented button or "Value ›" opening the
 * picker ([NxSettingPicker]); the info popup ([NxSettingInfoPopup]) shows the full text.
 */

/** A row with a description line [info] and a fuller [detail] text the info popup shows when [info] is a short line of it. */
interface NxDescribedRow {
    val info: String
    val detail: String
}

/** The text the row's info popup shows: its [NxDescribedRow.detail] when that says more than its line, else its info. */
val NxDescribedRow.fullInfo: String get() = detail.takeIf { it.length > info.length } ?: info

/** The info popup says more than the row: a detail text longer than its line (the info icon shows, X opens it). */
val NxDescribedRow.hasMoreInfo: Boolean get() = detail.isNotBlank() && detail.length > info.length

/** How a touch row shows and sets its value ([nxSettingControl]). */
enum class NxSettingControl {
    /** Two values that read as on/off: a switch. */
    SWITCH,
    /** Two to four short values: a segmented button. */
    SEGMENTED,
    /** More or longer values: "Value ›", a tap opens the picker. */
    PICKER,
    /** No list (or a single value): the value only. */
    VALUE,
    /** A colour per value (Appearance's accents): a row of circles under the text, a tap picks one; A, then LEFT / RIGHT step it. */
    SWATCHES,
}

/** On/off word pairs a switch stands for (lower case, the "on" word first); Show / Hide too, as Layouts' rows. */
private val SWITCH_PAIRS = listOf("on" to "off", "show" to "hide", "enabled" to "disabled", "true" to "false", "yes" to "no")

/** A segmented button's most values, the longest label it takes and its labels' total length. */
private const val SEGMENT_MAX = 4
private const val SEGMENT_LABEL_MAX = 10
private const val SEGMENT_TOTAL_MAX = 24

/** The index of [choices]' "on" value when they are an on/off pair ([SWITCH_PAIRS]), else -1. */
fun nxSwitchOnIndex(choices: List<String>): Int {
    if (choices.size != 2) return -1
    val (a, b) = choices.map { it.trim().lowercase() }
    return SWITCH_PAIRS.firstNotNullOfOrNull { (on, off) ->
        when {
            a == on && b == off -> 0
            a == off && b == on -> 1
            else -> null
        }
    } ?: -1
}

/** The control for a row with [choices]: a switch, a segmented button, a picker, or the value alone. */
fun nxSettingControl(choices: List<String>): NxSettingControl = when {
    choices.size < 2 -> NxSettingControl.VALUE
    nxSwitchOnIndex(choices) >= 0 -> NxSettingControl.SWITCH
    choices.size <= SEGMENT_MAX && choices.all { it.length <= SEGMENT_LABEL_MAX } && choices.sumOf { it.length } <= SEGMENT_TOTAL_MAX ->
        NxSettingControl.SEGMENTED
    else -> NxSettingControl.PICKER
}

/** A description's most lines on its row; past them it ends in an ellipsis and the name gets the info icon. */
internal const val SETTING_DESC_LINES = 2

/**
 * The touch rows' heights: a two-line row ([row]: the fades' and keep-in-view's measure), a segmented row's extra line
 * ([segments]). [labelLineDp] and [descLineDp]: the
 * name's and a description line's height.
 */
internal class NxTouchRowSizes(
    val row: Dp, val segments: Dp,
    /** Whether a segmented row's choices fit on its right ([rememberSegmentsFitRight]); else they go under its text. */
    val segmentsRight: (String, List<String>) -> Boolean = { _, _ -> false },
    /** A list gap's measure (an options gap, a spacer): a bare row at least the list's pitch. */
    val bare: Dp = row,
    val labelLineDp: Dp = 0.dp, val descLineDp: Dp = 0.dp,
    /** Whether a segmented row's choices fit on a line of their own ([rememberSegmentsFitLine]). */
    val segmentsFitLine: (List<String>) -> Boolean = { true },
    /**
     * The least a row's line is, whatever it holds: the tallest control's (a picker's value with its tap room, a
     * segmented track), so a row is never taller for its control and every one-line row is one height.
     */
    val controlMin: Dp = 0.dp,
) {
    /**
     * A touch row's height as it lays out: its text (the name's line and its description's [descLines] lines, 0 to
     * [SETTING_DESC_LINES]) or a taller [control] beside it, [TOUCH_ROW_AIR] above and below whatever it has; segments
     * under the text add their line ([segments]). Every row the same air: a bare row is no taller for the list's pitch,
     * a one-line description no taller for a second line it doesn't have.
     */
    fun height(descLines: Int, segmentsBelow: Boolean, control: Dp = 0.dp): Dp =
        maxOf(labelLineDp + descLineDp * descLines.coerceIn(0, SETTING_DESC_LINES), control, if (segmentsBelow) 0.dp else controlMin) + TOUCH_ROW_AIR * 2 +
            if (segmentsBelow) segments else 0.dp
}

/** The room above and below a touch row's text, the same on every row (its 2 dp gap to its neighbours, outside its plate, included). */
internal val TOUCH_ROW_AIR = 7.dp

/** A touch row's gap to its neighbours, outside its plate (part of [TOUCH_ROW_AIR]). */
private val TOUCH_ROW_GAP = 2.dp

/** The touch rows' sizes for list rows [itemHeight] high and [rowWidth] wide. */
@Composable
internal fun nxTouchRowSizes(itemHeight: Dp, rowWidth: Dp): NxTouchRowSizes {
    val label = NxTextSizes.settingName
    // The name, two description lines and [TOUCH_ROW_AIR] above and below them: the fades' and keep-in-view's measure.
    val labelLine = with(LocalDensity.current) { (label * 1.25f).toDp() }
    val descLineDp = with(LocalDensity.current) { NxTextSizes.settingDescriptionLine.toDp() }
    val row = labelLine + descLineDp * SETTING_DESC_LINES + TOUCH_ROW_AIR * 2
    val value = NxTextSizes.settingValue
    // The segments' line under a segmented row's text: the track (2 dp inset, a choice's 5 dp padding, its text) and a gap.
    val segments = with(LocalDensity.current) { value.toDp() + (label * LABEL_LEADING).toDp() } + (2.dp + 5.dp) * 2 + 2.dp + SEGMENTS_GAP
    val bare = with(LocalDensity.current) { (label * 1.25f).toDp() } + TOUCH_ROW_AIR * 2
    // The tallest control: a picker's value ("Value ›", its `›` at 1.2 and 6 dp tap room above and below) or a segmented
    // track (a choice's text, 5 dp padding, the 2 dp inset).
    val controlMin = with(LocalDensity.current) { maxOf((value * 1.2f).toDp() + PickerTapRoom * 2, value.toDp() + (2.dp + 5.dp) * 2) }
    val room = rowWidth - NxOptionsInnerPad * 2 - nxEditArrowRoom(value) * 2
    val fitsRight = rememberSegmentsFitRight(room)
    val fitsLine = rememberSegmentsFitLine(room)
    // One instance while the measures hold: the list recomposes on every selection step, and a row handed a new
    // instance each time could never be skipped.
    return remember(row, itemHeight, segments, fitsRight, bare, labelLine, descLineDp, fitsLine, controlMin) {
        NxTouchRowSizes(
            maxOf(row, itemHeight), segments, fitsRight,
            maxOf(bare, itemHeight), labelLine, descLineDp, fitsLine, controlMin,
        )
    }
}

/** The room the name's 1.25 line box leaves above its text (half its leading), as a share of the name's size. */
private const val LABEL_LEADING = 0.125f

/** The gap between a segmented row's description and its segments. */
private val SEGMENTS_GAP = 6.dp

/** Whether a touch row draws its info icon: only while [selected], and only when its line is [truncated] or [moreInfo]. */
internal fun nxInfoIconShown(selected: Boolean, truncated: Boolean, moreInfo: Boolean): Boolean = selected && (truncated || moreInfo)

private val NX_SOFT_ROW_SHAPE = RoundedCornerShape(14.dp)

private val NX_PLATE_RING = 1.dp

/** Secondary-accent plate with hairline accent border while a row is actively being edited with the controller. */
private fun Modifier.nxEditingPlate(colors: NxColors, editing: Boolean): Modifier =
    if (editing) background(colors.secondaryAccent, NX_SOFT_ROW_SHAPE).border(NX_PLATE_RING, colors.accent, NX_SOFT_ROW_SHAPE)
    else this

/**
 * One touch row, as tall as its text ([NxTouchRowSizes.height]: the name's line, the description's own lines, the same
 * [TOUCH_ROW_AIR] above and below on every row): the [label] (bold) with the info icon while it is [selected] and the [info] line is cut
 * off or [moreInfo] says there is more ([nxInfoIconShown]), the description under it (at most [SETTING_DESC_LINES], the warning colour when [warning]), and the
 * [control] on the right, or [below] under the text (a segmented row's segments that don't fit on the right): at its
 * start, right-aligned in the Settings rows block ([LocalSettingsBlock]). Selected: a soft rounded plate behind it, so the control stays readable; not [enabled]: dimmed. [onInfo] null:
 * the info icon takes no taps. [onLongPress]: a long press anywhere on the row's own area (its name and description);
 * null, none (a long press is a tap). [onTruncated] hears whether the description fits while the row is [selected];
 * [onFits] whether it fits, selected or not. [action]: an unusual A, drawn in the control's place while [selected] with a pad.
 */
@Composable
internal fun NxTouchRow(
    label: String, info: String, moreInfo: Boolean, selected: Boolean, sizes: NxTouchRowSizes,
    onTap: () -> Unit, onInfo: (() -> Unit)?, onTruncated: (String, Boolean) -> Unit,
    enabled: Boolean = true, warning: Boolean = false,
    onLongPress: (() -> Unit)? = null,
    onFits: ((Boolean) -> Unit)? = null,
    action: String? = null,
    below: (@Composable () -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,   // before the name and description (an add row's "+")
    editing: Boolean = false,   // the pad is changing it ([NxSettingRow.editing]): secondary plate + accent border
    dimmed: Boolean = false,    // another row (or sibling pane) has focus: softly dim unselected rows
    control: @Composable () -> Unit,
) {
    val colors = LocalNxColors.current
    val shape = NX_SOFT_ROW_SHAPE
    var truncated by remember(info) { mutableStateOf(false) }
    LaunchedEffect(selected, truncated, info) { if (selected && info.isNotBlank()) onTruncated(info, truncated) }
    LaunchedEffect(truncated, info) { onFits?.invoke(!truncated) }
    val rowAlpha = when {
        !enabled -> NX_DISABLED_ALPHA
        dimmed -> NX_RICH_DIM_ALPHA
        else -> 1f
    }
    Column(
        Modifier.fillMaxWidth().padding(vertical = TOUCH_ROW_GAP)
            // The selected row's bounds, where the help note leaves it lit ([NxSettingInfoPopup]).
            .then(if (selected) Modifier.onGloballyPositioned { NxHelpAnchor.row = NxHelpRow(label, it.boundsInWindow()) } else Modifier)
            .clip(shape)
            .nxEditingPlate(colors, editing)
            .nxTapOrHold(onTap, onLongPress).padding(horizontal = NxOptionsInnerPad, vertical = TOUCH_ROW_AIR - TOUCH_ROW_GAP)
            .alpha(rowAlpha),   // role: a disabled or unselected row
        verticalArrangement = Arrangement.Center,
    ) {
        // At least the tallest control's line ([NxTouchRowSizes.controlMin]): every one-line row one height, whatever its
        // control. Not when the control sits under the text (segments, swatches): the name's line is then just the name's.
        Row(if (below == null) Modifier.heightIn(min = sizes.controlMin) else Modifier, verticalAlignment = Alignment.CenterVertically) {
            if (leading != null) { leading(); Spacer(Modifier.width(ADD_GLYPH_GAP)) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                // The name's line exactly (the info icon, a touch taller, overflows it rather than growing the row when it shows).
                Row(Modifier.height(sizes.labelLineDp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        label, color = if (selected) colors.accent else colors.listText, fontFamily = LocalNxFont.current, fontWeight = FontWeight.SemiBold,
                        fontSize = NxTextSizes.settingName, lineHeight = NxTextSizes.settingName * 1.25f, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        // Its own height: a text a hair taller than the line would be clipped, its descenders cut.
                        modifier = Modifier.weight(1f, fill = false).wrapContentHeight(unbounded = true),
                    )
                    // Cut off, or a fuller text behind it: the popup shows it. Only on the selected row, so a page of long
                    // descriptions isn't a column of icons.
                    if (nxInfoIconShown(selected, truncated, moreInfo)) NxInfoIcon(NxTextSizes.settingDescription, onInfo)
                }
                if (info.isNotBlank()) {
                    Text(
                        info, color = if (warning) colors.warning else colors.hint, fontFamily = LocalNxFontWeights.current, fontWeight = FontWeight.Normal,
                        fontSize = NxTextSizes.settingDescription, lineHeight = NxTextSizes.settingDescriptionLine, maxLines = SETTING_DESC_LINES, overflow = TextOverflow.Ellipsis,
                        onTextLayout = { r -> truncated = r.hasVisualOverflow || (r.lineCount > 0 && r.isLineEllipsized(r.lineCount - 1)) },
                    )
                }
            }
            if (below == null) {
                Spacer(Modifier.width(12.dp))
                // An unusual A ([NxSettingRow.action]) on the focused row while a pad is in use: its glyph and word there.
                if (selected && action != null && LocalFooterMode.current == FooterMode.HINTS) NxEditArrows(editing = false, NxTextSizes.settingValue) { NxRowAction(action, NxTextSizes.settingValue) }
                else control()
            }
        }
        if (below != null) {
            Spacer(Modifier.height(SEGMENTS_GAP))
            // In the Settings rows block, right-aligned under the label (the pane never widens for it); elsewhere at the text's start.
            Box(Modifier.fillMaxWidth(), contentAlignment = if (LocalSettingsBlock.current != null) Alignment.CenterEnd else Alignment.CenterStart) { below() }
            // The name's line leading above its text, matched under the control: the same room above the name and below it.
            Spacer(Modifier.height(with(LocalDensity.current) { (NxTextSizes.settingName * LABEL_LEADING).toDp() }))
        }
    }
}

/** A tap ([onTap], null none) and, when given, a long press ([onLongPress]) on this element. */
internal fun Modifier.nxTapOrHold(onTap: (() -> Unit)?, onLongPress: (() -> Unit)?): Modifier = when {
    onLongPress != null -> combinedClickable(onClick = onTap ?: {}, onLongClick = onLongPress)
    onTap != null -> clickable(onClick = onTap)
    else -> this
}

/**
 * [content] (a row's control) with `<` and `>` in the accent either side while [editing] (the pad is changing it,
 * LEFT / RIGHT step it). Their room ([nxEditArrowRoom]) is kept on every row, so a value never moves as they show.
 */
@Composable
internal fun NxEditArrows(editing: Boolean, size: TextUnit, content: @Composable () -> Unit) {
    val accent = LocalNxColors.current.accent
    val room = nxEditArrowRoom(size)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(room)) { if (editing) NxValueText("<", size, accent) }
        Box(Modifier.weight(1f, fill = false)) { content() }
        Box(Modifier.width(room), contentAlignment = Alignment.CenterEnd) { if (editing) NxValueText(">", size, accent) }
    }
}

/** The room one of [NxEditArrows]' arrows takes beside a control whose text is [size]: the arrow and its gap. */
@Composable
internal fun nxEditArrowRoom(size: TextUnit): Dp = with(LocalDensity.current) { (size * EDIT_ARROW_EM).toDp() } + EDIT_ARROW_GAP

/** An arrow's width, as a share of its text size. */
private const val EDIT_ARROW_EM = 0.6f
/** The least room between an editing control and its arrows ([NxEditArrows]). */
private val EDIT_ARROW_GAP = 5.dp

private val VALUE_CENTRED_LINES = TextStyle(lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both))

/** A touch row's value text: one line, Semibold, vertically centred inside pills and controls. */
@Composable
internal fun NxValueText(text: String, size: TextUnit, color: Color, modifier: Modifier = Modifier) {
    Text(
        text, color = color, fontFamily = LocalNxFont.current, fontWeight = FontWeight.SemiBold,
        fontSize = size, lineHeight = size * 1.2f, style = VALUE_CENTRED_LINES,
        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = modifier,
    )
}

/** A picker row's control: the current value and a `›`; a tap ([onClick], null none) opens the picker, a long press is [onLongPress]. */
@Composable
internal fun NxPickerValue(text: String, size: TextUnit, onLongPress: (() -> Unit)? = null, onClick: (() -> Unit)?) {
    val colors = LocalNxColors.current
    Row(
        Modifier.clip(RoundedCornerShape(8.dp)).nxPressOrHold(onClick, onLongPress).padding(vertical = PickerTapRoom),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NxValueText(text, size, colors.listText, Modifier.widthIn(max = 180.dp))
        Spacer(Modifier.width(6.dp))
        NxValueText("›", size * 1.2f, colors.hint)
    }
}

/**
 * An on/off switch: on, the Secondary accent track with the accent knob right; off, a dim track with the knob left (on
 * a [lit] row, the accent pill, a dark track, as the dim one vanishes on it). [onClick] null: it takes no taps. The touch
 * rows' and the game panel's Cheats rows'. [id]: what the row is, so another row arriving in its place shows its value
 * at once, with no glide.
 */
@Composable
internal fun NxSwitch(on: Boolean, onClick: (() -> Unit)?, lit: Boolean = false, onLongPress: (() -> Unit)? = null, id: Any? = null) {
    val colors = LocalNxColors.current
    // 0 off, 1 on. It starts on its value, and again for another row in its place ([id]): only a flip glides.
    val at = remember(id) { Animatable(if (on) 1f else 0f) }
    LaunchedEffect(at, on) { at.animateTo(if (on) 1f else 0f, NxMotion.quick()) }
    val offTrack = if (lit) colors.background.copy(alpha = 0.35f) else colors.main.copy(alpha = 0.22f)   // role: a switch's off track, lit and unlit
    val onTrack = colors.accent
    val offKnob = colors.main
    val onKnob = colors.onAccent
    val towardsEnd = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1f else 1f
    Box(
        Modifier.size(SwitchWidth, SwitchHeight).clip(CircleShape).nxPressOrHold(onClick, onLongPress)
            // Its own round ends: pressed it is smaller than the clip round it, which would cut a plain rect's ends flat.
            .drawBehind { drawRoundRect(lerp(offTrack, onTrack, at.value), cornerRadius = CornerRadius(size.height / 2f)) }
            .padding(3.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        val knob = SwitchHeight - 6.dp
        Box(
            Modifier.size(knob)
                .graphicsLayer { translationX = (SwitchWidth - 6.dp - knob).toPx() * at.value * towardsEnd }
                .drawBehind { drawCircle(lerp(offKnob, onKnob, at.value)) },
        )
    }
}

/** A picker value's tap room above and below its text. */
private val PickerTapRoom = 6.dp

private val SwitchWidth = 44.dp
private val SwitchHeight = 24.dp

/** Where a segmented button stands ([NxSegments]). */
internal enum class NxSegmentsLook {
    /** A settings row's control: an outlined track as wide as its words, the pick on the accent pill. */
    ROW,
    /**
     * In a modal or a drawer, where the accent is kept for the main action and the ink marks a pick: a raised track
     * ([NxColors.modalCard]) across the width given, its choices equal shares, the pick on an [NxColors.inkFaint] pill.
     */
    MODAL,
}

/**
 * A segmented button: its choices in a track, the [selected] one on a pill that glides to a new choice; a tap picks
 * one ([onPick], null none), a long press is [onLongPress]. [id]: what the row is, so another row arriving in its
 * place shows its value at once, with no glide. [size]: its words'.
 */
@Composable
internal fun NxSegments(
    choices: List<String>, selected: Int, size: TextUnit, onLongPress: (() -> Unit)? = null, id: Any? = null,
    modifier: Modifier = Modifier, look: NxSegmentsLook = NxSegmentsLook.ROW, onPick: ((Int) -> Unit)?,
) {
    val colors = LocalNxColors.current
    val shape = RoundedCornerShape(50)
    val modal = look == NxSegmentsLook.MODAL
    // The segments' places outlive the glide: another row with the same choices is not laid out again.
    val spans = remember { mutableStateMapOf<Int, SegmentSpan>() }
    val glide = remember(id, choices) { SegmentGlide(selected, spans) }
    LaunchedEffect(glide, selected) { glide.moveTo(selected) }
    val pillInk = if (modal) colors.inkFaint else colors.accent
    Row(
        modifier.clip(shape).then(if (modal) Modifier.background(colors.modalCard) else Modifier.nxButtonRing(colors, shape))
            .padding(if (modal) 4.dp else 2.dp)
            // One pill behind the segments, so it can sit between two of them.
            .drawBehind {
                val pill = glide.pill() ?: return@drawBehind
                drawRoundRect(pillInk, Offset(pill.left, 0f), Size(pill.width, this.size.height), CornerRadius(this.size.height / 2f))
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        choices.forEachIndexed { i, label ->
            val lit = i == glide.lit
            Box(
                (if (modal) Modifier.weight(1f).heightIn(min = NxModalControlHeight - 8.dp) else Modifier)
                    .onPlaced { glide.place(i, it.positionInParent().x, it.size.width.toFloat()) }.clip(shape)
                    .nxTapOrHold(onPick?.let { p -> { p(i) } }, onLongPress)
                    .then(if (modal) Modifier.padding(horizontal = 8.dp) else Modifier.padding(horizontal = 10.dp, vertical = 5.dp)),
                contentAlignment = Alignment.Center,
            ) {
                if (modal) Text(
                    label, color = if (lit) colors.listText else colors.hint, fontFamily = LocalNxFontWeights.current,
                    fontWeight = if (lit) FontWeight.SemiBold else FontWeight.Normal, fontSize = size, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                else NxValueText(label, size, if (lit) colors.onAccent else colors.listText)
            }
        }
    }
}

/** A focused row's unusual A ([NxSettingRow.action]): the A glyph and [word], in inkDim, at the value's size. */
@Composable
private fun NxRowAction(word: String, size: TextUnit) {
    val colors = LocalNxColors.current
    val glyph = with(LocalDensity.current) { (size * 1.25f).toDp() }
    Row(verticalAlignment = Alignment.CenterVertically) {
        NxButtonGlyph(NxButton.A, glyph, tint = colors.inkDim)
        Spacer(Modifier.width(4.dp))
        NxValueText(word, size, colors.inkDim)
    }
}

/** A swatch's most diameter, and the gap between two. */
private val SwatchMax = 28.dp
private val SwatchGap = 10.dp

/**
 * A colour row's control ([NxSettingControl.SWATCHES]): one circle per value in [swatches] (0xAARRGGBB; [NX_SWATCH_AUTO]
 * draws [auto] with an "A"), the [selected] one ringed in the ink; as large as fits the width, up to [SwatchMax]. A tap
 * picks one ([onPick], null none), a long press is [onLongPress]. [id]: what the row is, so another row arriving in
 * its place shows its ring at once.
 */
@Composable
internal fun NxSwatches(swatches: List<Int>, selected: Int, auto: Color, onLongPress: (() -> Unit)? = null, id: Any? = null, onPick: ((Int) -> Unit)?) {
    val colors = LocalNxColors.current
    val ink = colors.main
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val n = swatches.size.coerceAtLeast(1)
        val d = minOf(SwatchMax, (maxWidth - SwatchGap * (n - 1)) / n)
        Row(horizontalArrangement = Arrangement.spacedBy(SwatchGap), verticalAlignment = Alignment.CenterVertically) {
            swatches.forEachIndexed { i, argb ->
                val fill = if (argb == NX_SWATCH_AUTO) auto else Color(argb)
                // The ring's strength, 0 to 1. It starts on its value, and again for another row in its place ([id]).
                val ring = remember(id, argb) { Animatable(if (i == selected) 1f else 0f) }
                LaunchedEffect(ring, i == selected) { ring.animateTo(if (i == selected) 1f else 0f, NxMotion.quick()) }
                Box(
                    Modifier.size(d).clip(CircleShape)
                        // Over the disc, as a border draws: 2 dp wide, inside the swatch's edge.
                        .drawWithContent {
                            drawContent()
                            if (ring.value > 0f) {
                                val w = 2.dp.toPx()
                                drawCircle(ink, radius = this.size.minDimension / 2f - w / 2f, style = Stroke(w), alpha = ring.value)
                            }
                        }
                        .nxTapOrHold(onPick?.let { p -> { p(i) } }, onLongPress)
                        .padding(if (i == selected) 4.dp else 0.dp)
                        .clip(CircleShape).background(fill).border(1.dp, colors.inkRing, CircleShape),   // visible edge for dark secondary swatches on black or the row plate
                    contentAlignment = Alignment.Center,
                ) {
                    if (argb == NX_SWATCH_AUTO) Text("A", color = colors.listText, fontFamily = LocalNxFont.current, fontWeight = FontWeight.Bold, fontSize = with(LocalDensity.current) { (d * 0.4f).toSp() })
                }
            }
        }
    }
}

/** A swatch that follows another colour (the Secondary accent's Auto): drawn in the colour given as [NxSwatches]' auto. */
const val NX_SWATCH_AUTO = 0

/** The info icon: a question mark in a circle, sized from the description; a tap ([onClick], null none) shows the full text. */
@Composable
internal fun NxInfoIcon(textSize: TextUnit, onClick: (() -> Unit)?) {
    val colors = LocalNxColors.current
    val disc = with(LocalDensity.current) { (textSize * 1.25f).toDp() }
    // The padding widens the tap target past the small disc.
    Box(
        Modifier.clip(CircleShape).nxPressOrHold(onClick, null).padding(horizontal = 6.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(disc).border(1.5.dp, colors.hint, CircleShape), contentAlignment = Alignment.Center) {
            Text("?", color = colors.hint, fontFamily = LocalNxFont.current, fontWeight = FontWeight.Bold, fontSize = textSize * 0.8f, lineHeight = textSize * 0.8f)
        }
    }
}

/** A picker row's height, and the rows shown before it scrolls. */
private val PickerRow = 44.dp
private const val PICKER_ROWS = 7

/**
 * The value picker: the modal frame ([NxModalFrame]: scrim, panel, card with the row's name) around every choice, the
 * d-pad's [cursor] on the accent pill and the value set ([current]) marked with a dot. A tap picks a value ([onPick]);
 * a tap on the scrim closes it ([onDismiss]). A long list (an offset, a shader parameter) scrolls, the cursor kept in
 * view.
 */
@Composable
fun NxSettingPicker(title: String, choices: List<String>, current: Int, cursor: Int, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    val colors = LocalNxColors.current
    val rowH = PickerRow
    val list = rememberLazyListState(initialFirstVisibleItemIndex = (cursor - 2).coerceAtLeast(0))
    NxKeepSelectedInView(list, cursor, choices.size, margin = 1)
    NxModalFrame(onScrimTap = onDismiss, cardPad = PaddingValues(vertical = 12.dp)) {
        Text(
            title, color = colors.listText, fontFamily = LocalNxFont.current, fontWeight = FontWeight.SemiBold,
            fontSize = nxModalSmall(), maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 8.dp),
        )
        val shown = minOf(choices.size, PICKER_ROWS)
        val density = LocalDensity.current
        NxPillLazyList(
            choices, choices, { cursor }, list, Modifier.fillMaxWidth().height(rowH * shown).nxScrollFade(list),
            pitch = with(density) { rowH.roundToPx() }, visibleRows = maxOf(1, shown),
            pill = colors.accent, pillStart = with(density) { PickerPillSide.roundToPx().toFloat() },
            snap = false,   // a free scroll: the modal's rows are a touch list first
        ) { i, label, _, lit, glide ->
            PickerRowView(label, lit = lit.value, current = i == current, rowH, Modifier.nxPillSize(glide, i)) { onPick(i) }
        }
    }
}

/** The room between the picker's card and its pill, either side. */
private val PickerPillSide = 8.dp

/** One choice: on the pill while [lit] (the pill itself glides behind the rows; [pill] reports its place), the value set ([current]) dotted. */
@Composable
private fun PickerRowView(label: String, lit: Boolean, current: Boolean, height: Dp, pill: Modifier, onClick: () -> Unit) {
    val colors = LocalNxColors.current
    val shape = RoundedCornerShape(50)
    val text = if (lit) colors.onAccent else colors.listText
    Row(
        Modifier.fillMaxWidth().height(height).padding(horizontal = PickerPillSide, vertical = 2.dp).then(pill).clip(shape)
            .clickable(onClick = onClick).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label, color = text, fontFamily = LocalNxFont.current, fontWeight = FontWeight.SemiBold, fontSize = nxModalText(),
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
        )
        // The value set: a filled dot.
        if (current) Box(Modifier.size(8.dp).clip(CircleShape).background(text))
    }
}

/** An add row's "+" ([NxSettingRow.adds]): in the name's ink, a little larger than the name, [ADD_GLYPH_GAP] before it. */
@Composable
internal fun NxAddGlyph(label: TextUnit) {
    Text(
        "+", color = LocalNxColors.current.listText, fontFamily = LocalNxFontWeights.current, fontWeight = FontWeight.Normal,
        fontSize = label * 1.4f, lineHeight = label * 1.4f, maxLines = 1,
    )
}

/** The room between an add row's "+" and its text. */
private val ADD_GLYPH_GAP = 16.dp
