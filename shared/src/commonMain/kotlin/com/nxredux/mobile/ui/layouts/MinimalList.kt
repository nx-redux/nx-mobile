package com.nxredux.mobile.ui.layouts

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.nxredux.mobile.ui.NavMotion
import com.nxredux.mobile.ui.components.Hint
import com.nxredux.mobile.ui.components.ItemSlots
import com.nxredux.mobile.ui.components.LocalNxTapOpens
import com.nxredux.mobile.ui.components.NX_SCROLL_FADE
import com.nxredux.mobile.ui.components.NxNameTail
import com.nxredux.mobile.ui.components.NxNameTailRow
import com.nxredux.mobile.ui.components.NxRow
import com.nxredux.mobile.ui.components.NxScreenScaffold
import com.nxredux.mobile.ui.components.NxTagKind
import com.nxredux.mobile.ui.components.NxTagPill
import com.nxredux.mobile.ui.components.NxTapNeverOpens
import com.nxredux.mobile.ui.components.PageInset
import com.nxredux.mobile.ui.components.axisSwipe
import com.nxredux.mobile.ui.components.easeUnlessSettling
import com.nxredux.mobile.ui.components.nxFadeRamp
import com.nxredux.mobile.ui.components.nxPageInset
import com.nxredux.mobile.ui.components.nxTagPlaceholder
import com.nxredux.mobile.ui.components.nxTagRowHeight
import com.nxredux.mobile.ui.components.nxTagSize
import com.nxredux.mobile.ui.components.nxNameTailWidthPx
import com.nxredux.mobile.ui.components.rememberItemTaps
import com.nxredux.mobile.ui.components.rememberShownPosition
import com.nxredux.mobile.ui.components.selectionNow
import com.nxredux.mobile.ui.components.tail
import com.nxredux.mobile.ui.games.ellipsizedToFit
import com.nxredux.mobile.ui.pad.NxButton
import com.nxredux.mobile.ui.theme.LocalNxColors
import com.nxredux.mobile.ui.theme.LocalNxFont
import com.nxredux.mobile.ui.theme.NxMenuEasing
import com.nxredux.mobile.ui.theme.NxMotion
import com.nxredux.mobile.ui.theme.NxTextSizes
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.roundToInt

/*
 * The Minimal layout (Layouts → a tab's or the game lists' layout: Minimal): big names only, no art. The selected name is
 * solid in the accent (the only accent on the page) and a little larger, a third of the way down the band; the others are
 * outlines in the ink, one line each, fading by distance to the band's edges ([minimalOutlineAlpha]), cut by a mask at
 * them ([MINIMAL_EDGE_MASK]): nothing shows under the stats row, the title or the tab row. A short band (the cover screen
 * with the pad) uses a smaller size ([minimalNameSize]). Home adds its stats
 * strip and the tags of its rows ([HomeMinimalScreen]); the tabs and the game lists show the names alone. Between two
 * Minimal pages a folder morphs ([MinimalFlight]): its name flies into the list's title as the list's names rise in, and
 * B drops the title back into its row as the other names fade in.
 */

/** A jump of more than this many names (a wrap from the last to the first) snaps instead of gliding through them all. */
internal const val MINIMAL_SNAP_STEPS = 8

/** An unselected name's outline: the ink ([NxColors.main]), [MINIMAL_STROKE] dp wide, at its row's opacity ([minimalOutlineAlpha]). */
private const val MINIMAL_STROKE = 1f

/** The selected name grows by this much, from its left edge. */
private const val MINIMAL_SELECTED_SCALE = 1.04f

// A name's tag (Home's Continue, New or Try this; a game list's badge) is an [NxTagPill] after its name, its gap from
// the name's end so every name keeps its left edge; a name too long for both is cut short with an ellipsis before the
// tag. Grey beside an outlined name, in the accent beside the selection's solid one. Centred on the name's
// x-height ([MINIMAL_X_HEIGHT]), it does not grow with the selected name, and an unselected name's tag fades with its row.

/**
 * The tag's kind with each of a name's two copies: a row tag's grey with the outlined name, the accent with the
 * [solid] one (the selection), so the tag's colour crosses over as the name's does and needs no fade of its own.
 */
internal fun minimalTagKind(solid: Boolean): NxTagKind = if (solid) NxTagKind.NAME_BADGE else NxTagKind.LABEL

/** The name font's x-height as a share of its size (MiSans), where the tag centres. */
private const val MINIMAL_X_HEIGHT = .52f
private const val MINIMAL_TAG_INLINE = "tag"

/** A swipe's release carries on this long at the finger's speed to pick the name it lands on. */
private const val MINIMAL_THROW_S = .25f

/** A folder's morph: the name's (or the title's) flight, and the new list's names rising in after a moment, one after another. */
internal const val MINIMAL_MORPH_MS = 280
internal val MinimalMorphEasing = CubicBezierEasing(.65f, 0f, .35f, 1f)
private const val MINIMAL_RISE_DELAY_MS = 80
private const val MINIMAL_RISE_STAGGER_MS = 30
private const val MINIMAL_RISE_STAGGERED = 8   // names past this many from the top rise with the last
private const val MINIMAL_RISE_DP = 24f
private const val MINIMAL_RISE_END = (MINIMAL_RISE_DELAY_MS + MINIMAL_RISE_STAGGER_MS * MINIMAL_RISE_STAGGERED + NxMotion.TRAVEL).toFloat()

/**
 * A Minimal name's size ([NxTextSizes.selectionNameLarge]) is the same on every screen: a larger screen shows more
 * names. A short band, one holding fewer than this many rows at that size (the cover screen with the pad), uses the
 * role's short step instead, whatever the orientation ([minimalNameSize]).
 */
private const val MINIMAL_SHORT_ROWS = 8

/** The names' size, dp, in a band [bandHeightDp] tall: the short size below [MINIMAL_SHORT_ROWS] regular pitches. */
internal fun minimalNameSize(bandHeightDp: Float): Float {
    val regular = NxTextSizes.selectionNameLarge(short = false).value
    return NxTextSizes.selectionNameLarge(short = bandHeightDp < MINIMAL_SHORT_ROWS * (regular + 2f)).value
}

/**
 * The outline ladder: an outlined name's opacity at [d] px (centre to centre) from the selected name's line, [reach] px
 * being D toward the band's edge the name is moving to ([minimalLadderReach]: the stats row's bottom above, the tab row's
 * top below, plus half a row). [MINIMAL_OUTLINE_CEILING] next to the line, falling as (1 − t)^[exponent]
 * ([minimalLadderExponent]) to [MINIMAL_OUTLINE_FLOOR] at D and past it: a thin outline on black is lost well before 0,
 * so the last names before an edge keep enough to be read. The band's edge mask ([MINIMAL_EDGE_MASK]) is the stop, so
 * nothing draws under either row.
 */
private const val MINIMAL_OUTLINE_CEILING = .5f   // role: Minimal distance ladder
private const val MINIMAL_OUTLINE_FLOOR = .14f

internal fun minimalOutlineAlpha(d: Float, reach: Float, exponent: Float): Float {
    if (reach <= 0f) return 0f
    val t = (abs(d) / reach).coerceIn(0f, 1f)
    return MINIMAL_OUTLINE_FLOOR + (MINIMAL_OUTLINE_CEILING - MINIMAL_OUTLINE_FLOOR) * (1f - t).pow(exponent)
}

/**
 * The ladder's exponent from the rows between the line and the band's bottom ([rowsBelow], in the pitch in use), one for
 * both halves: the screen's gamma (2.2: even to the eye) on a tall band, gentler on a short one (down to linear), so a
 * short band's last rows still read.
 */
private const val MINIMAL_LADDER_ROWS_PER_STEP = 4f
private const val MINIMAL_LADDER_MIN_EXP = 1f
private const val MINIMAL_LADDER_MAX_EXP = 2.2f

internal fun minimalLadderExponent(rowsBelow: Float): Float =
    (rowsBelow / MINIMAL_LADDER_ROWS_PER_STEP).coerceIn(MINIMAL_LADDER_MIN_EXP, MINIMAL_LADDER_MAX_EXP)

/** The ladder's D: the line's distance to the band's edge ([lineToEdge]) and half a row ([pitch]) past it. */
internal fun minimalLadderReach(lineToEdge: Float, pitch: Float): Float = lineToEdge + pitch / 2f

/** The names' container fades out over the standard scroll fade at the band's top and bottom edges: the ladder's hard stop. */
private val MINIMAL_EDGE_MASK = NX_SCROLL_FADE

/**
 * The names composed around the shown position [pos] of [count]: [above] before it and [below] after it (each name is at
 * least one row tall, so a row count of the screen above and below the selection's place covers what shows), clamped
 * to the list. A list of thousands composes only these.
 */
internal fun minimalWindow(pos: Float, count: Int, above: Int, below: Int): IntRange {
    if (count <= 0) return IntRange.EMPTY
    val at = floor(pos).toInt()
    return (at - above).coerceIn(0, count - 1)..(at + 1 + below).coerceIn(0, count - 1)
}

/** The selected name as last laid out (its coordinates, text style and label), reported by [MinimalNames]: where B's morph lands. */
internal class MinimalSelected {
    var coords: LayoutCoordinates? = null
    var style: TextStyle? = null
    var label: String? = null
}

/** A name or a title as its page last laid it out, its top left [at] in the window drawn at [scale]: where a morph starts. */
internal class MorphText(val text: String, val at: Offset, val width: Float, val scale: Float, val style: TextStyle)

/** [coords]' top left in the window, and the scale it is drawn at there (its layers'). */
internal fun morphPlace(coords: LayoutCoordinates): Pair<Offset, Float> {
    val at = coords.localToWindow(Offset.Zero)
    val w = coords.size.width.toFloat()
    return at to if (w > 0f) (coords.localToWindow(Offset(w, 0f)).x - at.x) / w else 1f
}

/** What the page showing last laid out: its selected Minimal [name], and a game list's [title]. The next page's morph starts there. */
internal class MinimalMorph {
    var name: MorphText? = null
    var title: MorphText? = null
}

/** The page drawn: the shared [morph], whether it is the one showing ([live]: not sliding out) and how it came in ([entry]). */
internal class MinimalPage(val morph: MinimalMorph, val live: State<Boolean>, val entry: NavMotion) {
    private val played = mutableSetOf<String>()

    /**
     * True the first time [part] of the page's entry ([motion]) asks, false after: the morph plays as the page comes in,
     * not again when its list is composed anew on it (a tab switch, a layout change).
     */
    fun arriving(motion: NavMotion, part: String): Boolean = entry == motion && played.add(part)
}

internal val LocalMinimalPage = compositionLocalOf<MinimalPage?> { null }

/** The names' text style at [size] ([minimalNameSize]) and the current font (the selection's, solid in the accent). */
@Composable
private fun minimalNameStyle(size: Float): TextStyle {
    val density = LocalDensity.current
    return TextStyle(
        fontFamily = LocalNxFont.current, fontWeight = FontWeight.Bold, fontSize = (size / density.fontScale).sp,
        letterSpacing = (-0.02).em, lineHeight = ((size + 2f) / density.fontScale).sp, color = LocalNxColors.current.accent, drawStyle = Fill,
    )
}

/**
 * A page body in the Minimal layout: [names] ([NxRow.label], and an [NxRow.tag]: Home's reason, a game list's badge; nothing else shows) over
 * the whole box, the hint bar at the bottom ([NxScreenScaffold]). The band: from [top] down the box (Home's strip room,
 * or the page's icons') to the hint bar's top, or to the box's bottom with [toBoxBottom] (the main menu's box ends on its
 * tab row's top). The selection's line sits a third of the way down it ([minimalAnchor]), the outlines fading to nothing
 * at its edges ([minimalOutlineAlpha]). A drag moves the names with the finger and,
 * released, they settle on the name the throw lands on, selected ([axisSwipe]). A tap selects, a tap on the selected name
 * opens it (every name, so a launch starts from the selection's place; [tapOpens] may open on one tap), a long press calls [onLongPress]. The d-pad
 * lives in AppState (UP / DOWN wrap on a fresh press, as a List). [overlay] draws over the names (Home's strip). [leaving]: a folder is opening (AppState's minimalOpening),
 * the other names fading out; a launch moves and fades nothing (its black covers the page). Come in by a morph ([LocalMinimalPage]), a list's names rise in ([NavMotion.MINIMAL_FORWARD])
 * or the last list's title drops into the selected row as the others fade in ([NavMotion.MINIMAL_BACK]).
 */
@Composable
internal fun MinimalScreen(
    names: List<NxRow>, selection: () -> Int, hints: List<Hint>,
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?, onHint: ((NxButton) -> Unit)?,
    selected: MinimalSelected, modifier: Modifier = Modifier, top: Float = 0f, hideHints: Boolean = false,
    toBoxBottom: Boolean = false, layoutKey: Any? = null, leaving: Boolean = false, tapOpens: (Int) -> Boolean = NxTapNeverOpens,
    onSwipeSelect: ((Int) -> Unit)? = null,   // a swipe's release: moves the highlight only (default: onSelect)
    onPageRows: ((Int) -> Unit)? = null,   // the names one screen shows under the selection (a game list's LEFT / RIGHT page)
    barRoom: Dp? = null,   // the hint bar's row, shown or kept ([NxScreenScaffold]'s barRoom); null: the bar's own height
    nameSize: Float? = null,   // the names' size, dp, instead of the band's ([minimalNameSize]): Home on a tablet
    sizeRoomBelow: Dp = 0.dp,   // room under the box the size still counts as the band's: a tablet's dock never shrinks the names
    lit: () -> Boolean = { true },   // false: the selection stays in place, outlined as the others (a tablet's dock has it)
    lineRoomBelow: Dp = 0.dp,   // room under the box the selection's line still counts as the band's ([minimalAnchor]'s roomBelow)
    fadeAbove: Dp = 0.dp,   // the names show and fade this far over the band's top ([minimalFadeTop]); the line and size keep the band
    onMore: ((above: Boolean, below: Boolean) -> Unit)? = null,   // told whether names lie past the band's top and bottom; given, the names stop sharp at its edges ([namesFade] fades them)
    namesFade: Modifier = Modifier,   // on the names alone: a title flying back from the top row is never cut by it
    overlay: @Composable BoxScope.() -> Unit = {},
) {
    val inset = nxPageInset()   // the names on it, as every page's words
    val page = LocalMinimalPage.current
    // How this page came in, read once: the title dropping back (from the list's), or the names rising in.
    val returning = remember { page?.arriving(NavMotion.MINIMAL_BACK, "back") == true }
    val back = remember { page?.morph?.title.takeIf { returning } }
    val morph = remember { Animatable(if (returning) 0f else 1f) }
    LaunchedEffect(morph) { if (morph.value < 1f) morph.animateTo(1f, tween(MINIMAL_MORPH_MS, easing = MinimalMorphEasing)) }
    val rise = remember { Animatable(if (page?.arriving(NavMotion.MINIMAL_FORWARD, "rise") == true) 0f else MINIMAL_RISE_END) }
    LaunchedEffect(rise) { if (rise.value < MINIMAL_RISE_END) rise.animateTo(MINIMAL_RISE_END, tween(MINIMAL_RISE_END.toInt(), easing = LinearEasing)) }
    val leave = remember { Animatable(1f) }
    LaunchedEffect(leaving) { if (leaving) leave.animateTo(0f, NxMotion.quick()) else leave.snapTo(1f) }
    val motion = remember {
        MinimalMotion(
            others = { leave.value * morph.value },
            // the selected name waits under the title's flight
            selection = { if (back != null && morph.value < 1f) 0f else 1f },
            rise = { k ->
                val t = rise.value - MINIMAL_RISE_DELAY_MS - MINIMAL_RISE_STAGGER_MS * k.coerceIn(0, MINIMAL_RISE_STAGGERED)
                NxMenuEasing.transform((t / NxMotion.TRAVEL).coerceIn(0f, 1f))
            },
            settled = { morph.value >= 1f && rise.value >= MINIMAL_RISE_END },
        )
    }
    // The body between [top] and the hint bar, in this box: the band the names show in (to the box's bottom: [toBoxBottom]).
    val box = remember { arrayOfNulls<LayoutCoordinates>(1) }
    var area by remember { mutableStateOf<Rect?>(null) }
    var boxH by remember { mutableFloatStateOf(0f) }
    val band = area?.let { body -> if (toBoxBottom) body.copy(bottom = boxH) else body }
    val density = LocalDensity.current
    // Read as one switch: the flight's frames then draw without recomposing the page.
    val flying by remember(morph) { derivedStateOf { morph.value < 1f } }
    // The names' size from the anchor band's height (a short band's smaller size), shared by the names and B's morph.
    val sizeBandH = band?.let { b -> b.bottom - b.top + with(density) { sizeRoomBelow.toPx() } } ?: 0f
    val size = nameSize ?: minimalNameSize(with(density) { sizeBandH.toDp().value })
    Box(modifier.fillMaxSize().onGloballyPositioned { box[0] = it; boxH = it.size.height.toFloat() }) {
        band?.let { a ->
            CompositionLocalProvider(LocalNxTapOpens provides tapOpens) {
                Box(Modifier.fillMaxSize().then(namesFade)) {
                    MinimalNames(
                        names, a, boxH, size, selection, onSelect, onOpen, onLongPress, selected, inset, layoutKey, motion, page, onSwipeSelect, onPageRows,
                        with(density) { lineRoomBelow.toPx() }, lit, with(density) { fadeAbove.toPx() }, onMore,
                    )
                }
            }
        }
        // B from a Minimal list: its title flies down into the selected row.
        if (back != null && flying) {
            val label = names.getOrNull(selection().coerceIn(0, (names.size - 1).coerceAtLeast(0)))?.label
            if (label != null) MinimalFlight(back, label, minimalNameStyle(size), { selected.coords?.takeIf { it.isAttached }?.let(::morphPlace) }, { morph.value }, { box[0] })
        }
        Column(Modifier.fillMaxSize()) {
            if (top > 0f) Spacer(Modifier.height(top.dp))
            NxScreenScaffold(
                rows = emptyList(), selectedIndex = 0, hints = hints, onSelect = onSelect, onOpen = onOpen,
                modifier = Modifier.weight(1f), onHint = onHint, hideHints = hideHints, barRoom = barRoom,
                grid = { m ->
                    Box(m.fillMaxSize().onGloballyPositioned { c -> box[0]?.takeIf { it.isAttached }?.let { b -> area = b.localBoundingBoxOf(c, clipBounds = false) } })
                },
            )
        }
        overlay()
    }
}

/** How the names show while a page opens or comes in: the others' and the selection's share of alpha, and name [rise]'s (k from the top) way in. */
private class MinimalMotion(val others: () -> Float, val selection: () -> Float, val rise: (k: Int) -> Float, val settled: () -> Boolean)

/**
 * The names' text at one row width and style, built only for the names that come into view (cached): a list of
 * thousands builds the few on screen. Every name is one line; a name with a tag too long for both is cut short with an
 * ellipsis before the tag ("Metroid - Zero Mi… [Continue]"), so the tag always shows.
 */
private class MinimalTexts(
    private val names: List<NxRow>, private val measurer: TextMeasurer, private val solid: TextStyle, private val rowW: Int,
    private val tailWidths: Map<NxNameTail, Int>,
) {
    private val cuts = arrayOfNulls<String>(names.size)
    private val texts = arrayOfNulls<AnnotatedString>(names.size)

    fun text(i: Int): AnnotatedString = texts[i] ?: minimalText(cut(i), names[i].tail).also { texts[i] = it }

    /** The width of the name before its tag as [text] draws it, px: with its ellipsis when it is cut. */
    fun nameWidth(i: Int): Int = width(cut(i))

    /** The name as drawn before its tag; one with no tag whole, as its own ellipsis cuts it. */
    private fun cut(i: Int): String = cuts[i] ?: cut(names[i]).also { cuts[i] = it }

    private fun width(s: String) = measurer.measure(s, solid, maxLines = 1, softWrap = false).size.width

    private fun cut(row: NxRow): String {
        val tail = row.tail ?: return row.label
        val room = rowW - tailWidths.getValue(tail) - width(" ")
        return if (width(row.label) <= room) row.label else ellipsizedToFit(row.label, row.label.length) { width(it) <= room }
    }
}

private const val MINIMAL_ANCHOR_SHARE = .33f

/** Where the names fade at the top: [abovePx] over the band's [bandTop] (a page with no title: up to its top), never past the box's. */
internal fun minimalFadeTop(bandTop: Float, abovePx: Float): Float = (bandTop - abovePx).coerceAtLeast(0f)

/**
 * The selected name's line (its centre), px down its box: [MINIMAL_ANCHOR_SHARE] of the way from [bandTop] to
 * [bandBottom], never above [halfPitch] below [bandTop] so the selection stays clear of the header on short bands.
 * [roomBelow] under [bandBottom] counts as the band's: a tablet's dock leaves the line where the other tabs' is.
 */
internal fun minimalAnchor(bandTop: Float, bandBottom: Float, halfPitch: Float = 0f, roomBelow: Float = 0f): Float =
    (bandTop + MINIMAL_ANCHOR_SHARE * (bandBottom + roomBelow - bandTop)).coerceAtLeast(bandTop + halfPitch)

/**
 * The names over the whole box ([boxH] tall), the shown position's name centred on the band's ([area]) line
 * ([minimalAnchor]), drawn unclipped but faded to nothing at the band's edges. The position eases to the selection (a
 * far jump snaps: [MINIMAL_SNAP_STEPS]) and follows a finger's drag. Only the names in view are composed
 * ([minimalWindow]), keyed by recycled slots ([ItemSlots]). The selection is read in small scopes only ([MinimalFollow],
 * [MinimalItems]): a step recomposes those and the names whose look changed, not this, its geometry or the other names.
 */
@Composable
private fun MinimalNames(
    names: List<NxRow>, area: Rect, boxH: Float, size: Float, selection: () -> Int, onSelect: (Int) -> Unit, onOpen: (Int) -> Unit,
    onLongPress: ((Int) -> Unit)?, selected: MinimalSelected, inset: PageInset, layoutKey: Any?,
    motion: MinimalMotion, page: MinimalPage?, onSwipeSelect: ((Int) -> Unit)?, onPageRows: ((Int) -> Unit)?,
    lineRoomBelowPx: Float = 0f, lit: () -> Boolean = { true }, fadeAbovePx: Float = 0f, onMore: ((Boolean, Boolean) -> Unit)? = null,
) {
    val count = names.size
    if (count == 0) return
    val colors = LocalNxColors.current
    val density = LocalDensity.current
    val font = LocalNxFont.current
    val pitch = size + 2f
    val pitchPx = with(density) { pitch.dp.toPx() }
    // The selection's line a third of the way down the anchor band, and the top of its row.
    val line = minimalAnchor(area.top, area.bottom, halfPitch = pitchPx / 2, roomBelow = lineRoomBelowPx)
    val anchorPx = line - pitchPx / 2
    // A page: the names from the selection down to the band's bottom.
    if (onPageRows != null) {
        val rows = ((area.bottom - anchorPx) / pitchPx).toInt().coerceAtLeast(1)
        val report by rememberUpdatedState(onPageRows)
        LaunchedEffect(rows) { report(rows) }
    }
    val pos = remember(layoutKey) { Animatable(selectionNow(selection, count).toFloat()) }
    MinimalFollow(pos, selection, count)
    val dragPos = remember(pos) { mutableFloatStateOf(Float.NaN) }
    val at = rememberShownPosition(pos, dragPos)
    // Unlit (Home's strip has the selection), the name in its place is not the selection: a tap selects it.
    val taps = rememberItemTaps({ if (lit()) selection() else -1 }, count, onSelect, onOpen, onLongPress, onSwipeSelect)
    // The selected name slides when it is cut, only once the page has come in and the list is still: a moving list or a
    // morph's flight keeps the plain ellipsis.
    val slides by remember(pos, dragPos, motion, page) {
        derivedStateOf { motion.settled() && !pos.isRunning && dragPos.floatValue.isNaN() && page?.live?.value != false }
    }
    // The solid fill and the tags blend by the shown position ([fill]) over the names it is between ([near]), so nothing
    // switches mid-move.
    val near = remember(count, at) { derivedStateOf { floor(at()).toInt().coerceIn(0, count - 1)..ceil(at()).toInt().coerceIn(0, count - 1) } }
    // Unlit, the solid fill and the grow ease out: the selection outlined in its place as the others.
    // Read where drawn, so the ease redraws the names without recomposing them.
    val litness = animateFloatAsState(if (lit()) 1f else 0f, NxMotion.follow(), label = "minimal-lit")
    val fill = { i: Int -> (1f - abs(i - at())).coerceIn(0f, 1f) * litness.value }
    // The selection solid in the accent (Appearance → Accent); the others outlined in the ink.
    val solid = minimalNameStyle(size)
    val outline = solid.copy(color = colors.main, drawStyle = Stroke(width = with(density) { MINIMAL_STROKE.dp.toPx() }))
    val measurer = rememberTextMeasurer()
    // Each name's one line at the row's width (a little narrower for the selection's grow), an ellipsis at the inset.
    val rowW = ((area.width - with(density) { (inset.start + inset.end).toPx() }) / MINIMAL_SELECTED_SCALE).toInt().coerceAtLeast(1)
    // Each tag's pill as an inline placeholder after the name and a space, the placeholder's start making up the rest
    // of the tag's gap. Its bottom on the baseline: the pill is moved down onto the x-height's middle where it is
    // drawn ([tagDrop]).
    val space = remember(solid) { measurer.measure(" ", solid, maxLines = 1).size.width.toFloat() }
    val tagRow = nxTagRowHeight(solid, density)
    val tagSize = nxTagSize(tagRow)
    val lead = (with(density) { tagSize.gap.toPx() } - space).coerceAtLeast(0f)   // a name whose space is wider keeps the pill's whole room
    val tailWidths = remember(names, solid, font, density, lead, tagSize) {
        names.mapNotNull { it.tail }.distinct().associateWith { t -> (nxNameTailWidthPx(t, solid.fontSize, measurer, font, density, tagSize) + lead).roundToInt() }
    }
    val placeholders = remember(tailWidths, tagSize) {
        tailWidths.mapValues { (_, w) -> nxTagPlaceholder(w, tagSize, density, PlaceholderVerticalAlign.AboveBaseline) }
    }
    // The tag's centre from the placeholder's (half its height over the baseline) down to the x-height's middle.
    val tagDrop = with(density) { (tagSize.height / 2).toPx() } - with(density) { size.dp.toPx() } * MINIMAL_X_HEIGHT / 2
    val texts = remember(names, rowW, solid, tailWidths) { MinimalTexts(names, measurer, solid, rowW, tailWidths) }
    val nameW = with(density) { rowW.toDp() }   // every name drawn at the width it was cut to
    // The names below make room for the selection's grow (it grows down from its top: [MINIMAL_SELECTED_SCALE] of a row,
    // by its fill), so the gap under it matches the others.
    val grown = { i: Int ->
        var g = 0f
        val p = at()
        for (j in floor(p).toInt().coerceIn(0, count - 1)..ceil(p).toInt().coerceIn(0, count - 1)) {
            if (j < i) g += pitchPx * (MINIMAL_SELECTED_SCALE - 1f) * fill(j)
        }
        g
    }
    // A name's top: a row a step from the shown position's (pulled past either end too).
    val y = { i: Int -> anchorPx + (i - at()) * pitchPx + grown(i) }
    // The ladder's D above the line and below it (to the band's edges, and half a row past them), and its exponent from
    // the rows below the line (a short band's gentler fall).
    val fadeTop = minimalFadeTop(area.top, fadeAbovePx)
    val reachUp = minimalLadderReach(line - fadeTop, pitchPx)
    val reachDown = minimalLadderReach(area.bottom - line, pitchPx)
    val exponent = minimalLadderExponent((area.bottom - line) / pitchPx)
    val maskPx = if (onMore != null) 0f else with(density) { MINIMAL_EDGE_MASK.toPx() }
    if (onMore != null) {
        // Names past the band's edges: the first above its top, the last below its bottom.
        val report by rememberUpdatedState(onMore)
        LaunchedEffect(count, area) {
            snapshotFlow { (y(0) < fadeTop - 0.5f) to (y(count - 1) + pitchPx > area.bottom + 0.5f) }.collect { (a, b) -> report(a, b) }
        }
    }
    // The names in view: a screen's rows above the selection's place and below it.
    val above = ceil(anchorPx / pitchPx).toInt() + 1
    val below = ceil((boxH - anchorPx).coerceAtLeast(0f) / pitchPx).toInt() + 1
    val risePx = with(density) { MINIMAL_RISE_DP.dp.toPx() }
    Box(
        Modifier.fillMaxSize()
            .axisSwipe(
                vertical = true, key = pos, value = pos, live = dragPos, perDp = -1f / pitch,
                lo = 0f, hi = (count - 1).toFloat(), give = .5f,
                target = { start, drag, velocity ->
                    val i = (start - (drag + velocity * MINIMAL_THROW_S) / pitch).roundToInt().coerceIn(0, count - 1)
                    i to i.toFloat()
                },
                onSelect = { taps.swipeSelect(it) },
            )
            // The hard stop: the names fade out over [MINIMAL_EDGE_MASK] at the band's top and bottom edges, nothing past them.
            // With no fade of its own (Home's overlay fades) the stop is a plain clip, which needs no buffer.
            .then(
                if (maskPx <= 0f) Modifier.drawWithContent {
                    if (area.bottom > fadeTop) clipRect(top = fadeTop, bottom = area.bottom) { this@drawWithContent.drawContent() }
                } else Modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithCache {
                    val mask = minimalEdgeMask(fadeTop, area.bottom, maskPx, this.size.height)
                    onDrawWithContent {
                        drawContent()
                        drawRect(mask, blendMode = BlendMode.DstIn)
                    }
                },
            ),
    ) {
        MinimalItems(count, selection, at, near, above, below, layoutKey) { i, lit, solidToo, first ->
            val row = names[i]
            val text = texts.text(i)
            Box(
                Modifier
                    .offset { IntOffset(0, y(i).roundToInt()) }
                    .fillMaxWidth().height(pitch.dp).padding(start = inset.start, end = inset.end)
                    .graphicsLayer {
                        // Its outline's place on the ladder from its centre's distance to the line this frame (mid-scroll
                        // too), toward the edge it is moving to; solid as it becomes the shown position ([fill]).
                        val d = y(i) + pitchPx / 2 - line
                        val f = fill(i)
                        val ladder = minimalOutlineAlpha(d, if (d < 0f) reachUp else reachDown, exponent)
                        val r = motion.rise(i - first)
                        alpha = (ladder + (1f - ladder) * f) * r * (if (lit) motion.selection() else motion.others())   // role: Minimal distance ladder
                        translationY = (1f - r) * risePx
                        // The alpha on each draw, not through a layer the row's size, which would cut the letters' tails past the tight line.
                        compositingStrategy = CompositingStrategy.ModulateAlpha
                        val s = 1f + (MINIMAL_SELECTED_SCALE - 1f) * fill(i)
                        scaleX = s; scaleY = s; transformOrigin = TransformOrigin(0f, 0f)
                    }
                    .pointerInput(i) { detectTapGestures(onTap = { taps.tap(i) }, onLongPress = { taps.longPress(i) }) },
                contentAlignment = Alignment.TopStart,
            ) {
                val tail = row.tail
                // The tag, drawn with the outline and with the solid name, so it fades with its row; it keeps its
                // size while the selected name grows (the row's scale undone round its centre). Grey with the outlined
                // name and in the accent with the solid one, so its colour crosses over as the name's does.
                fun badge(kind: NxTagKind, ink: Color, line: Dp? = null) = tail?.let {
                    mapOf(MINIMAL_TAG_INLINE to InlineTextContent(placeholders.getValue(tail)) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterEnd) {
                            NxNameTailRow(tail, solid.fontSize, ink, Modifier.graphicsLayer { val k = 1f / (1f + (MINIMAL_SELECTED_SCALE - 1f) * fill(i)); scaleX = k; scaleY = k; translationY = tagDrop }, line) { tag ->
                                NxTagPill(tag, kind = kind, rowHeight = tagRow)
                            }
                        }
                    })
                }.orEmpty()
                // The outline, fading out as the solid name fades in over it.
                Box(Modifier.graphicsLayer { alpha = 1f - fill(i); compositingStrategy = CompositingStrategy.ModulateAlpha }) {
                    MinimalName(text, outline, nameW, badge(minimalTagKind(solid = false), colors.main, MINIMAL_STROKE.dp), slide = false)
                }
                if (solidToo) {
                    // The selected name as drawn (its own box, at the text's left): where B's morph lands and where a folder's
                    // morph starts.
                    Box(
                        Modifier.graphicsLayer { alpha = fill(i); compositingStrategy = CompositingStrategy.ModulateAlpha }
                            .then(if (lit) Modifier.onGloballyPositioned { c ->
                                selected.coords = c; selected.style = solid; selected.label = row.label
                                if (page?.live?.value == true) morphPlace(c).let { (at, s) -> page.morph.name = MorphText(row.label, at, c.size.width.toFloat(), s, solid) }
                            } else Modifier),
                    ) {
                        // The name alone slides, in the width it was cut to, so its tag stays in view and in place.
                        val slide = lit && slides
                        val solidBadge = badge(minimalTagKind(solid = true), solid.color)
                        if (slide && tail != null) Row {
                            MinimalName(minimalText(row.label, null), solid, with(density) { texts.nameWidth(i).toDp() }, emptyMap(), slide = true)
                            MinimalName(minimalText("", tail), solid, nameW, solidBadge, slide = false)
                        } else MinimalName(if (slide) minimalText(row.label, null) else text, solid, nameW, solidBadge, slide)
                    }
                }
            }
        }
    }
}

/** Eases [pos] to the selection (a far jump snaps). Its own scope: only this recomposes for the glide on a selection step. */
@Composable
private fun MinimalFollow(pos: Animatable<Float, AnimationVector1D>, selection: () -> Int, count: Int) {
    val sel = selection().coerceIn(0, count - 1)
    LaunchedEffect(pos, sel) {
        // A wrap (or any far jump) snaps: gliding through every name between would race past hundreds of them.
        if (abs(sel - pos.targetValue) > MINIMAL_SNAP_STEPS) pos.snapTo(sel.toFloat())
        else pos.easeUnlessSettling(sel.toFloat(), NxMotion.follow())
    }
}

/**
 * The names composed: the window around the shown position ([at]) and the selection (so a step's incoming name is there
 * before it glides in), each [item] told whether it is the selection ([lit]), whether it draws its solid name too (the
 * selection and the names the position is between: [near]) and the top name as the page came in ([first]: the names
 * rise in from it down). The selection, the window and [near] are read here, so a step re-runs this loop and only the
 * names one of those changed for.
 */
@Composable
private fun MinimalItems(
    count: Int, selection: () -> Int, at: () -> Float, near: State<IntRange>, above: Int, below: Int, layoutKey: Any?,
    item: @Composable (i: Int, lit: Boolean, solidToo: Boolean, first: Int) -> Unit,
) {
    val atWindow by remember(count, above, below, at) { derivedStateOf { minimalWindow(at(), count, above, below) } }
    val sel = selection().coerceIn(0, count - 1)
    val selWindow = minimalWindow(sel.toFloat(), count, above, below)
    val window = if (abs(atWindow.first - selWindow.first) > atWindow.last - atWindow.first) atWindow
        else minOf(atWindow.first, selWindow.first)..maxOf(atWindow.last, selWindow.last)
    val slots = remember(layoutKey) { ItemSlots() }.of(window)
    val first = remember { window.first }
    val between = near.value
    for (i in window) key(slots.getValue(i)) { item(i, i == sel, i == sel || i in between, first) }
}

/**
 * The band's mask over a box [height] px tall: clear above [top] and below [bottom], opaque between them [fade] px in
 * from each edge (the fades meet in the middle of a band shorter than two of them).
 */
private fun minimalEdgeMask(top: Float, bottom: Float, fade: Float, height: Float): Brush {
    if (height <= 0f || bottom <= top) return SolidColor(Color.Transparent)
    val f = fade.coerceAtMost((bottom - top) / 2f)
    fun at(y: Float) = (y / height).coerceIn(0f, 1f)
    // No fade (Home's own overlay fades): a hard cut, as zero-width ramps would leave their stops unordered.
    val stops = if (f <= 0f) listOf(at(top) to Color.Black, at(bottom) to Color.Black) else
        nxFadeRamp(edge = at(top), inner = at(top + f)) + nxFadeRamp(edge = at(bottom), inner = at(bottom - f))
    val all = listOf(0f to Color.Transparent, at(top) to Color.Transparent) + stops +
        listOf(at(bottom) to Color.Transparent, 1f to Color.Transparent)
    return Brush.verticalGradient(*all.toTypedArray(), startY = 0f, endY = height)
}

/** A name ([label]) with its [tail]'s inline placeholder after it and a space, when it has one. */
private fun minimalText(label: String, tail: NxNameTail?): AnnotatedString = buildAnnotatedString {
    append(label)
    tail?.let { append(" "); appendInlineContent(MINIMAL_TAG_INLINE, it.words) }
}

/**
 * One name (with its tag's [inline] content) on one line at most [width] wide, an ellipsis where it is cut; with [slide]
 * the line is not cut but slides sideways in a loop, as a List's selected row does.
 */
@Composable
private fun MinimalName(text: AnnotatedString, style: TextStyle, width: Dp, inline: Map<String, InlineTextContent>, slide: Boolean) {
    // Unbounded: its line runs a little taller than the rows' pitch, and a height limit would clip it.
    Text(
        text, style = style, maxLines = 1, softWrap = !slide, overflow = if (slide) TextOverflow.Clip else TextOverflow.Ellipsis, inlineContent = inline,
        modifier = Modifier.widthIn(max = width).wrapContentHeight(Alignment.Top, unbounded = true).let { if (slide) it.basicMarquee() else it },
    )
}

/**
 * A morph's flight over this box ([box]): [from] (a name, or a title) moves to where [to] says [toText] in [toStyle] sits
 * (its window top left and scale; null while not laid out yet, or with nothing to land on: [from] then fades where it is),
 * scaling between the two sizes as one crossfades into the other, at [progress] (0 to 1).
 */
@Composable
internal fun MinimalFlight(
    from: MorphText, toText: String, toStyle: TextStyle, to: () -> Pair<Offset, Float>?, progress: () -> Float, box: () -> LayoutCoordinates?,
) {
    val density = LocalDensity.current
    val fromSp = from.style.fontSize
    val ratio = if (fromSp.isSp && toStyle.fontSize.isSp && fromSp.value > 0f) toStyle.fontSize.value / fromSp.value else .5f
    // Where it is at [g], in this box: its top left and the scale of [from]'s text there.
    fun place(g: Float): Pair<Offset, Float>? {
        val b = box()?.takeIf { it.isAttached } ?: return null
        val src = b.windowToLocal(from.at)
        val dst = to() ?: return src to from.scale
        val d = b.windowToLocal(dst.first)
        return Offset(src.x + (d.x - src.x) * g, src.y + (d.y - src.y) * g) to from.scale + (dst.second * ratio - from.scale) * g
    }
    // The crossfade, through the flight's middle.
    val fade = { g: Float -> ((g - .25f) / .5f).coerceIn(0f, 1f) }
    // Placed as it is drawn (after layout, so the page's coordinates are there on its first frame: no blank frame while
    // the page settles); the alpha alone on a layer, applied per draw so the text drawn past its bounds isn't cut.
    fun Modifier.flying(scale: (Float) -> Float): Modifier = drawWithContent {
        val (at, s) = place(progress()) ?: return@drawWithContent
        translate(at.x, at.y) { scale(scale(s), pivot = Offset.Zero) { this@drawWithContent.drawContent() } }
    }
    Box(Modifier.fillMaxSize()) {
        Text(
            from.text, style = from.style, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = with(density) { from.width.coerceAtLeast(1f).toDp() }).wrapContentHeight(Alignment.Top, unbounded = true)
                .graphicsLayer {
                    val g = progress()
                    alpha = if (to() == null) 1f - g else 1f - fade(g)
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                }
                .flying { it },
        )
        Text(
            toText, style = toStyle, maxLines = 1, softWrap = false,
            modifier = Modifier.graphicsLayer {
                val g = progress()   // read even with nothing to land on yet: only a read brings this block back
                alpha = if (to() == null) 0f else fade(g)
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }.flying { it / ratio },
        )
    }
}
