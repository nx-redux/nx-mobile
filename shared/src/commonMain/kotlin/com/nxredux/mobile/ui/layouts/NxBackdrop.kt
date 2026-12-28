package com.nxredux.mobile.ui.layouts

import com.nxredux.mobile.scraper.MixCompositor
import com.nxredux.mobile.settings.CarouselArt
import com.nxredux.mobile.ui.components.LocalCarouselWhole
import com.nxredux.mobile.ui.BackdropGame
import com.nxredux.mobile.ui.BoxShown
import com.nxredux.mobile.ui.DIMMED_ART_DECODE_SHARE
import com.nxredux.mobile.ui.GridTile
import com.nxredux.mobile.ui.InfoKind
import com.nxredux.mobile.ui.InfoLine
import com.nxredux.mobile.ui.MENU_TOP_ROW_ALPHA
import com.nxredux.mobile.ui.TALL_WIDE_ART_BIAS
import com.nxredux.mobile.ui.backdropBoxShown
import com.nxredux.mobile.ui.components.CaptionGlide
import com.nxredux.mobile.ui.components.InView
import com.nxredux.mobile.ui.components.ItemTaps
import com.nxredux.mobile.ui.components.PageInset
import com.nxredux.mobile.ui.components.ToolIcon
import com.nxredux.mobile.ui.components.backgroundRequestSize
import com.nxredux.mobile.ui.components.drawFitTinted
import com.nxredux.mobile.ui.components.nxPageInset
import com.nxredux.mobile.ui.components.pageInView
import com.nxredux.mobile.ui.components.rememberAppIcon
import com.nxredux.mobile.ui.games.CutOutAspects
import com.nxredux.mobile.ui.games.backdropFocusAlpha
import com.nxredux.mobile.ui.games.backdropFocusSaturation
import com.nxredux.mobile.ui.games.logoAspect
import com.nxredux.mobile.ui.games.nxLitness
import com.nxredux.mobile.ui.games.nxSaturation
import com.nxredux.mobile.ui.gamesLabel
import com.nxredux.mobile.ui.isStat
import com.nxredux.mobile.ui.ownRow
import com.nxredux.mobile.ui.pad.CAROUSEL_PAD_BRIGHTNESS
import com.nxredux.mobile.ui.pad.CAROUSEL_PAD_DECODE_SHARE
import com.nxredux.mobile.ui.pad.ConsolePad
import com.nxredux.mobile.ui.pad.LocalPortrait
import com.nxredux.mobile.ui.pad.PAD_SATURATION
import com.nxredux.mobile.ui.pad.PadFrame
import com.nxredux.mobile.ui.pad.PrefetchPads
import com.nxredux.mobile.ui.pad.padAlpha
import com.nxredux.mobile.ui.pad.padColorMatrix
import com.nxredux.mobile.ui.pad.padPainter
import com.nxredux.mobile.ui.pad.rowPadBox
import com.nxredux.mobile.ui.screenFrame
import com.nxredux.mobile.ui.smallScreen
import com.nxredux.mobile.ui.theme.LocalNxColors
import com.nxredux.mobile.ui.theme.LocalNxFont
import com.nxredux.mobile.ui.theme.NxTextSizes
import com.nxredux.mobile.ui.theme.nxSelectionBlockFacts
import com.nxredux.mobile.ui.theme.nxSelectionName
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOutCubic
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.SnapshotMutationPolicy
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.annotation.ExperimentalCoilApi
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import coil3.compose.LocalPlatformContext
import coil3.compose.rememberAsyncImagePainter
import coil3.compose.rememberConstraintsSizeResolver
import coil3.compose.useExistingImageAsPlaceholder
import coil3.request.ImageRequest
import coil3.size.Scale
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import org.jetbrains.compose.resources.painterResource


private const val BACKDROP_FADE_MS = 600
private val BackdropFadeEasing = EaseInOutCubic
private const val SHADOW_ALPHA = 0.5f   // the box art's shadow: a black copy
private val SHADOW_DROP = 4.dp          // the copy's offset down
private val SHADOW_BLUR = 8.dp          // the copy's blur (a no-op below Android 12: a hard offset shadow there)
/** How far a box's drop shadow draws past the box: its drop and the blur's tail (about twice its radius). */
internal val BOX_SHADOW_REACH = SHADOW_DROP + SHADOW_BLUR * 2

/** The box art's drop shadow layer: [SHADOW_DROP] down, blurred [SHADOW_BLUR] unbounded (nothing clips it), at [SHADOW_ALPHA]. */
internal fun Modifier.boxDropShadow(): Modifier =
    offset(y = SHADOW_DROP).blur(SHADOW_BLUR, BlurredEdgeTreatment.Unbounded).graphicsLayer { alpha = SHADOW_ALPHA }

/**
 * The factor a Backdrop slot's content (the 60 dp tool icon, the 17 / 24 / 30 sp names) scales by: the slot's width
 * over its full-size width (logo slot 330 landscape, 250 portrait; tool slot 150 in both; collection slot 240; box art
 * slot 170, 130), never grown. The row ([NxBackdrop]) is the landscape size in both orientations, so it passes portrait
 * false; the stacks pass portrait true, except Consoles, which use the row's slot.
 */
internal fun backdropContentScale(g: RowGeometry, slot: BackdropSlot, portrait: Boolean): Float {
    val spec = when (slot) {
        BackdropSlot.TOOL -> TOOL_SLOT_W
        BackdropSlot.COLLECTION -> COLLECTION_SLOT_W
        BackdropSlot.LOGO -> if (portrait) 250f else 330f
        BackdropSlot.BOX -> if (portrait) 130f else 170f
    }
    return min(1f, g.itemW / spec)
}

/** A tool's name lines in a slot: one in the wide logo slot, two in the tool (and collection) slot. */
internal fun backdropToolNameLines(slot: BackdropSlot): Int = if (slot == BackdropSlot.LOGO) 1 else 2

/**
 * Which slot a Backdrop row draws in: a games row (any game) the box art slot; a row of tools (the Apps tab) the tool
 * slot; a row of collections (the Collections tab) the collection slot; Consoles the logo slot.
 */
internal fun backdropSlot(games: Boolean, tiles: List<GridTile>): BackdropSlot = when {
    games -> BackdropSlot.BOX
    tiles.isNotEmpty() && tiles.all { it is GridTile.Tool } -> BackdropSlot.TOOL
    tiles.isNotEmpty() && tiles.all { it is GridTile.Collection } -> BackdropSlot.COLLECTION
    else -> BackdropSlot.LOGO
}

/**
 * A tool name's side padding in [slot], dp: [SLOT_TEXT_PAD], but [TOOL_NAME_PAD] in the 150 dp tool (and collection)
 * slot, so "Achievements" at the full 17 sp ([TOOL_LONGEST_EM]) fits whole.
 */
internal fun backdropToolNamePad(slot: BackdropSlot): Float = if (slot.toolSized) TOOL_NAME_PAD else SLOT_TEXT_PAD

/** The tool slot and the collection slot, which share its height, gap and name padding (the collection's is wider). */
private val BackdropSlot.toolSized: Boolean get() = this == BackdropSlot.TOOL || this == BackdropSlot.COLLECTION

private const val TOOL_NAME_PAD = 8f   // dp

/**
 * The row's height: the games band on a games row; the slot's own on the main menu's rows (Consoles, Collections,
 * Tools), each centred alone, the tool slot possibly taller than the band.
 */
internal fun backdropRowHeight(slot: BackdropSlot, band: RowGeometry, g: RowGeometry): Float =
    if (slot == BackdropSlot.BOX) band.itemH else g.itemH

/** A tool item's height in dp at content scale [k]: the 60 dp icon, the [gap], [lines] of 17 sp name. */
internal fun backdropToolHeight(k: Float, lines: Int, gap: Float): Float = (TOOL_ICON + gap + lines * TOOL_NAME * NAME_LINE) * k

/** A tool's icon-to-name gap in [slot], dp: 12 in the tool (and collection) slot, 6 elsewhere. */
internal fun backdropToolGap(slot: BackdropSlot): Float = if (slot.toolSized) TOOL_SLOT_ICON_GAP else TOOL_GAP

/**
 * A tool's name size in sp in a slot of [g] at content scale [k]: 17 × [k]; in a games
 * row's box art slot and the tool (and collection) slot, also never wider than "Achievements" ([TOOL_LONGEST_EM]) fits between the
 * slot's name padding ([backdropToolNamePad]), so "Retro Achievements" breaks between its words even on a small phone.
 */
internal fun backdropToolNameSp(g: RowGeometry, k: Float, slot: BackdropSlot): Float = when (slot) {
    BackdropSlot.LOGO -> TOOL_NAME * k
    BackdropSlot.BOX, BackdropSlot.TOOL, BackdropSlot.COLLECTION -> min(TOOL_NAME * k, (g.itemW - 2 * backdropToolNamePad(slot)) / TOOL_LONGEST_EM)
}

/** A collection's side padding in its slot, dp, for its name and its "N games" line. */
internal const val BACKDROP_COLLECTION_PAD = 8f
/** A collection's name lines; the second ends in an ellipsis when the name is longer still. */
internal const val BACKDROP_COLLECTION_LINES = 2
private const val COLLECTION_NAME = 30f       // sp, at full size
private const val COLLECTION_NAME_MIN = 17f   // sp, the floor it shrinks to
private const val COLLECTION_FIT_MARGIN = 1f   // dp the longest word keeps inside the width

/** [name]'s longest whitespace-separated word (a collection name is user text), the one that must fit a line. */
internal fun backdropLongestWord(name: String): String = name.split(Regex("\\s+")).maxByOrNull { it.length } ?: ""

/**
 * A collection name's size in sp at content scale [k]: 30 × [k], shrunk until its
 * longest word, [wordWidthDp] wide as measured at that size, fits 1 dp inside [availDp] (the slot less its
 * [BACKDROP_COLLECTION_PAD]s), so no word breaks inside; never below 17 × [k].
 */
internal fun backdropCollectionNameSp(wordWidthDp: Float, availDp: Float, k: Float): Float {
    val full = COLLECTION_NAME * k
    val room = availDp - COLLECTION_FIT_MARGIN   // pixel rounding must not push the word over and break its last letter
    if (wordWidthDp <= room || wordWidthDp <= 0f) return full
    return (full * room / wordWidthDp).coerceAtLeast(COLLECTION_NAME_MIN * k)
}

/** A slot name's side padding, dp ([SlotText]). */
internal const val SLOT_TEXT_PAD = 12f

private const val TOOL_ICON = 60f   // dp
private const val TOOL_GAP = 6f     // dp
private const val TOOL_SLOT_ICON_GAP = 12f   // dp, the tool slot's
private const val TOOL_NAME = 17f   // sp
private const val NAME_LINE = 1.15f // a slot name's line height, of its size

/** The most a Backdrop box art slot grows to: 1.3 × its full-size 170 × 150 (both orientations). */
internal const val BACKDROP_SLOT_MAX = 1.3f
/** The Backdrop box art slot's full-size height, dp ([rowGeometry]'s 170 × 150). */
internal const val BOX_SLOT_H = 150f
/** The dp a grown Backdrop block (row, gap, caption reserve) leaves free above and below it in the body. */
internal const val BACKDROP_SLOT_MARGIN = 16f
/** The dp (× f) between the Backdrop band's bottom edge, its shadow room included, and the caption block's top. */
internal const val BACKDROP_ROW_CAPTION_GAP = 18f

/**
 * The factor the Backdrop games slot (its height-fit [itemH], and its neighbours and gap with it) grows by in a body
 * [bodyH] dp tall: the block ([backdropPlacement]: the slot, its shadow room [GRID_RING_ROOM], the
 * [BACKDROP_ROW_CAPTION_GAP] × f gap, the caption reserve [captionH]) fills the body less [BACKDROP_SLOT_MARGIN] above
 * and below. Never under 1 (the height-fit slot) and never past a slot of [BACKDROP_SLOT_MAX] × the full-size
 * height. The aspect ratio is kept (the caller scales both sides).
 */
internal fun backdropSlotScale(bodyH: Float, captionH: Float, itemH: Float): Float {
    if (itemH <= 0f) return 1f
    val f = itemH / BOX_SLOT_H
    val rest = GRID_RING_ROOM + BACKDROP_ROW_CAPTION_GAP * f + captionH
    val fits = (bodyH - 2 * BACKDROP_SLOT_MARGIN - rest) / itemH
    return fits.coerceAtMost(BACKDROP_SLOT_MAX * BOX_SLOT_H / itemH).coerceAtLeast(1f)
}

/** Where a Backdrop row and its caption sit in the body, dp from the body's top: the band's top, the caption block's top and bottom. */
internal data class BackdropPlacement(val rowTop: Float, val captionTop: Float, val captionBottom: Float)

/**
 * The Backdrop row's vertical placement in a body [bodyH] dp tall: one block, the band ([slotH]) and its
 * shadow room ([GRID_RING_ROOM]), a [BACKDROP_ROW_CAPTION_GAP] × [f] gap, then the caption reserve (the name's one line
 * and two info rows, [captionH] dp), centred between the header and the hint bar (the picture's low opacity,
 * [BACKDROP_OPACITY], keeps the text readable anywhere). A null [captionH] (the main menu's rows: no caption block): the row and its
 * shadow room alone, centred; the caption's top and bottom are the block's end.
 * A body too short keeps the band [GRID_RING_ROOM] under the header.
 */
internal fun backdropPlacement(bodyH: Float, slotH: Float, captionH: Float?, f: Float): BackdropPlacement {
    val gap = if (captionH == null) 0f else BACKDROP_ROW_CAPTION_GAP * f
    val block = slotH + GRID_RING_ROOM + gap + (captionH ?: 0f)
    val rowTop = ((bodyH - block) / 2).coerceAtLeast(GRID_RING_ROOM)
    val captionTop = rowTop + slotH + GRID_RING_ROOM + gap
    return BackdropPlacement(rowTop, captionTop, captionTop + (captionH ?: 0f))
}

/**
 * A Backdrop row laid out ([backdropRowPlace]): [g] the items' geometry (the games band, or a main-menu slot's), [rowH]
 * the row's height, [f] the height-fit factor of the full-size box art slot, [place] where the row and its caption sit in the box.
 */
internal data class BackdropRowPlace(val g: RowGeometry, val rowH: Float, val f: Float, val place: BackdropPlacement)

/**
 * The Backdrop row of [slot] in a box [boxDp] tall, a games caption reserve [captionH] dp under it when [captioned]: the
 * games band fitted to the body and grown into its spare height ([backdropSlotScale]), a main-menu slot fitted
 * ([backdropSlotGeometry]), then the block placed ([backdropPlacement]).
 */
internal fun backdropRowPlace(
    slot: BackdropSlot, captioned: Boolean, boxDp: Float, captionH: Float, portraitW: Float? = null, bodyW: Float? = null,
    room: Pair<Float, Float>? = null,   // a games row's own slot (w, h), [cutOutRoom]
    small: Boolean = false,   // a small screen ([smallScreen]): Consoles' slot at [SMALL_CONSOLE_SCALE]
): BackdropRowPlace {
    val spec = rowGeometry(RowStyle.BACKDROP, false, boxDp, BACKDROP_ROW_CAPTION_GAP + captionH)
    val band = spec.grown(backdropSlotScale(boxDp, captionH, spec.itemH)).let { b -> bodyW?.let { b.boxCapped(it) } ?: b }
        .let { b -> room?.let { (w, h) -> b.copy(itemW = w, itemH = h) } ?: b }
    val g = if (slot == BackdropSlot.BOX) band else backdropSlotGeometry(slot, boxDp, portraitW = portraitW)
        .let { if (small && slot == BackdropSlot.LOGO) it.scaledBy(SMALL_CONSOLE_SCALE) else it }
    val rowH = backdropRowHeight(slot, band, g)
    val f = spec.itemH / BOX_SLOT_H
    return BackdropRowPlace(g, rowH, f, backdropPlacement(boxDp, rowH, captionH.takeIf { captioned }, f))
}

/**
 * A small screen's Consoles slot, of the one its height fits: at full size the console and its controller crowd the
 * title and the tabs, and the next console barely shows.
 */
internal const val SMALL_CONSOLE_SCALE = 0.85f

/** A game list Backdrop's box art (row or stack) is never wider than this share of the body's width. */
internal const val BOX_MAX_SHARE = 0.3f

/**
 * The games band held to [BOX_MAX_SHARE] of a body [bodyW] wide: the slot no wider (so no box art drawn Fit
 * in it is), no taller than a [PLACEHOLDER_ASPECT] case that wide, the gap shrunk with the width. Never grown.
 */
internal fun RowGeometry.boxCapped(bodyW: Float): RowGeometry {
    val most = BOX_MAX_SHARE * bodyW
    if (itemW <= most || itemW <= 0f) return this
    return copy(itemW = most, itemH = min(itemH, most / PLACEHOLDER_ASPECT), gap = gap * most / itemW)
}

/**
 * A games row's gap from its selected slot to its caption, dp, in a box [boxDp] tall over a caption reserve [captionH]:
 * the ring's room and [BACKDROP_ROW_CAPTION_GAP] at the row's scale ([backdropRowPlace]'s f).
 */
internal fun backdropCaptionGap(boxDp: Float, captionH: Float): Float =
    GRID_RING_ROOM + BACKDROP_ROW_CAPTION_GAP * rowGeometry(RowStyle.BACKDROP, false, boxDp, BACKDROP_ROW_CAPTION_GAP + captionH).itemH / BOX_SLOT_H

/**
 * A cut-out row's slot (w, h) for an Art type whose picture is wide, in a box [boxDp] tall and [bodyW] wide with the
 * caption reserve [captionH] (one row: [usualCaptionH]); null keeps the box art slot. A box-shaped slot would draw a wide
 * picture small with empty room between it and the caption, so each takes its own shape at a card's size: a Wheel logo
 * a Landscape card's width, a Mix a Square card's height, so neither is outweighed by its caption.
 */
internal fun cutOutRoom(art: CarouselArt, boxDp: Float, bodyW: Float, captionH: Float, usualCaptionH: Float, maxGrow: Float = Float.MAX_VALUE): Pair<Float, Float>? {
    // No caption (two screens): every Art type, box art too, a room of its own shape grown as a captionless card is
    // ([captionlessCarouselPlace]), so the pictures take the box as the cards do.
    if (captionH <= 0f && usualCaptionH <= 0f) {
        val aspect = when (art) {
            CarouselArt.WHEEL -> WHEEL_TYPICAL_ASPECT
            CarouselArt.MIX -> MIX_TYPICAL_ASPECT
            else -> PLACEHOLDER_ASPECT
        }
        return captionlessCarouselPlace(boxDp, bodyW, aspect, maxGrow).g.let { it.itemW to it.itemH }
    }
    // The row's own gap to its caption is wider than the card's: counted in the reserve, so the block keeps its margins.
    val gapMore = (backdropCaptionGap(boxDp, captionH) - CAPTION_GAP).coerceAtLeast(0f)
    fun card(a: CarouselArt) = gameCarouselPlace(boxDp, bodyW, carouselCardAspect(a), captionH + gapMore, usualCaptionH + gapMore).g
    return when (art) {
        CarouselArt.WHEEL -> card(CarouselArt.LANDSCAPE).itemW.let { w -> w to w / WHEEL_TYPICAL_ASPECT }
        CarouselArt.MIX -> card(CarouselArt.SQUARE).itemH.let { h -> h * MIX_TYPICAL_ASPECT to h }
        else -> null
    }
}

/** [this] row with its slot, its neighbours and its gap grown by [s] (the slot's aspect ratio kept). */
internal fun RowGeometry.grown(s: Float): RowGeometry = copy(itemW = itemW * s, itemH = itemH * s, gap = gap * s)

/**
 * A game list's horizontal cut-out row from its [band]: the Portrait card row's gap, side scale and taper on the same box
 * ([gameCarouselPlace] with its caption reserve [captionH], the one-row [usualCaptionH] and [bodyW]), so switching Art
 * type between the two keeps the spacing and the side items step down alike.
 */
internal fun cutOutRow(band: RowGeometry, boxDp: Float, bodyW: Float, captionH: Float, usualCaptionH: Float, maxGrow: Float = Float.MAX_VALUE): RowGeometry {
    val p = gameCarouselPlace(boxDp, bodyW, carouselCardAspect(CarouselArt.PORTRAIT), captionH, usualCaptionH, maxGrow).g
    return band.copy(gap = p.gap, scale = p.scale, taper = p.taper)
}

/**
 * A cut-out's drawn width in a [slotW] x [slotH] slot, dp: a picture of [aspect] (width over height) fitted whole,
 * a 2D box's case of its own shape included. Null (not loaded yet): the slot's width.
 */
internal fun cutOutDrawnW(slotW: Float, slotH: Float, aspect: Float?): Float =
    if (aspect == null || aspect <= 0f) slotW else min(slotW, slotH * aspect)

/**
 * A cut-out's reach in a game list's vertical stack of slot [g] ([StackReach]): a picture of [aspect] fitted whole,
 * centred in the slot, so the stack steps from what is drawn and the gap seen is the stack's whatever the shape.
 */
internal fun cutOutStackReach(g: StackGeometry, aspect: Float): StackReach {
    val h = if (aspect <= 0f) g.slotH else min(g.slotH, g.slotW / aspect)
    return StackReach(h / 2, h / 2)
}

/** A 3D box render's usual shape before it loads: a front a little narrower than tall, with some of the spine. */
internal const val BOX3D_TYPICAL_ASPECT = 0.8f
/** Portrait art's shape (SteamGridDB's 600 x 900 grids). */
internal const val PORTRAIT_ART_ASPECT = 2f / 3f
/** A wheel's usual shape: a wide logo. */
internal const val WHEEL_TYPICAL_ASPECT = 2.5f
/** A Mix picture's usual shape: the mix canvas's (written without its clear sides, most are a little narrower). */
internal const val MIX_TYPICAL_ASPECT = MixCompositor.W.toFloat() / MixCompositor.H

/**
 * How far a cut-out row [g] lays out its items, in steps, on a body [halfW] × 2 wide: [carouselReach] for its narrowest
 * drawn width in [widths], so even a row of the narrowest pictures runs past both screen edges.
 */
internal fun cutOutReach(g: RowGeometry, widths: FloatArray, halfW: Float): Float =
    carouselReach(g.copy(itemW = widths.minOrNull() ?: g.itemW), halfW)

/** An Art type's usual cut-out shape, which sizes a small screen's selected place ([leftCarouselPlace]). */
internal fun cutOutKindAspect(art: CarouselArt): Float = when (art) {
    CarouselArt.BOX2D -> PLACEHOLDER_ASPECT
    CarouselArt.WHEEL -> WHEEL_TYPICAL_ASPECT
    CarouselArt.MIX -> MIX_TYPICAL_ASPECT
    else -> BOX3D_TYPICAL_ASPECT
}

/**
 * The shape [game]'s cut-out is taken to have before its picture loads: the placeholder is always the case; a 2D box
 * (in a case of its own shape) or a picture fitted whole takes its last measured shape ([known], by its ref), else its
 * kind's usual one.
 */
internal fun cutOutExpectedAspect(game: BackdropGame, known: (String) -> Float?): Float =
    when (val shown = backdropBoxShown(game)) {
        is BoxShown.Cover -> known(shown.url) ?: PLACEHOLDER_ASPECT
        BoxShown.Placeholder -> PLACEHOLDER_ASPECT
        is BoxShown.Art3d -> known(shown.url) ?: if (shown.url == game.portraitUrl) PORTRAIT_ART_ASPECT else BOX3D_TYPICAL_ASPECT
        is BoxShown.Wheel -> known(shown.url) ?: WHEEL_TYPICAL_ASPECT
        is BoxShown.Mix -> known(shown.url) ?: MIX_TYPICAL_ASPECT
    }

/**
 * Each game's drawn width at full size in a cut-out row of slot [g] ([cutOutDrawnW]): [aspects] as loaded, else its
 * expected shape ([cutOutExpectedAspect]), so a row whose pictures were measured before never shifts as they load.
 * The row spaces them by these ([rowItemDxVar]), so the gap seen is the row's gap whatever each picture's shape.
 */
internal fun cutOutWidths(g: RowGeometry, games: List<BackdropGame>, aspects: Map<Int, Float>, known: (String) -> Float? = { null }): FloatArray =
    FloatArray(games.size) { i -> cutOutDrawnW(g.itemW, g.itemH, aspects[i] ?: cutOutExpectedAspect(games[i], known)) }

/**
 * A game caption's info rows (gameInfoLines' segments), the Backdrop's and the Carousel's ([carouselCaptionRows]):
 * first the achievement count with the next goal, or the genre (any other segment
 * joins that first row, or is it) with the release on a row of its own ([InfoLine.ownRow]); then the play time, last,
 * on its own row. A row without data is left out. Each row is joined and drawn by [infoText]; a next goal too long for
 * the caption wraps onto the room under it ([fitCaptionRows]).
 */
internal fun backdropCaptionRows(lines: List<InfoLine>): List<List<InfoLine>> {
    val (time, rest) = lines.partition { it.kind == InfoKind.TIME }
    val (stats, other) = rest.partition { it.isStat }
    val rows = listOf(stats).filter { it.isNotEmpty() }.toMutableList()
    val (own, beside) = other.partition { it.ownRow }
    if (beside.isNotEmpty()) if (rows.isEmpty()) rows += beside else rows[0] = rows[0] + beside
    if (own.isNotEmpty()) rows += own
    if (time.isNotEmpty()) rows += time
    return rows
}

/** The screenshot a Backdrop game list's picture shows: the selected game's [url] while its page is [live]; none (black) on the page sliding out. */
internal fun backdropPictureTarget(live: Boolean, url: String?): String? = if (live) url else null

/** How long a Backdrop picture waits on a new screenshot while the selection may still be moving (one step's settle). */
internal const val BACKDROP_PICTURE_SETTLE_MS = 150L

/**
 * How long [NxBackdropPicture] waits before showing [next] over [shown]: a screenshot replacing a screenshot waits
 * [BACKDROP_PICTURE_SETTLE_MS], so scrolling through a list fades only to where it stops; the first screenshot and
 * going plain (no screenshot, a page sliding out) are immediate.
 */
internal fun backdropPictureDelayMs(shown: String?, next: String?): Long =
    if (shown != null && next != null && shown != next) BACKDROP_PICTURE_SETTLE_MS else 0L

/** A backdrop picture target: its image [url] and whether wide art fills portrait height ([tallWide]). */
internal data class BackdropTarget(val url: String, val tallWide: Boolean = false)

@OptIn(ExperimentalCoilApi::class)
@Composable
private fun BackdropImage(
    url: String,
    wide: Boolean,
    widthPx: Int,
    heightPx: Int,
    modifier: Modifier,
    onLoaded: () -> Unit,
) {
    val context = LocalPlatformContext.current
    val model = remember(url, widthPx, heightPx, context) {
        val size = backgroundRequestSize(widthPx, heightPx, DIMMED_ART_DECODE_SHARE)
        if (size == null) url
        else ImageRequest.Builder(context).data(url).size(size.width, size.height).scale(Scale.FILL)
            .useExistingImageAsPlaceholder(true).build()
    }
    AsyncImage(
        model = model, contentDescription = null, contentScale = ContentScale.Crop,
        modifier = modifier,
        alignment = if (wide) BiasAlignment(TALL_WIDE_ART_BIAS, 0f) else Alignment.Center,
        onState = { if (it is AsyncImagePainter.State.Success) onLoaded() },
    )
}

/**
 * Full-screen ambient backdrop behind paged main menu tabs: crossfades continuously between [current] and [peeking]
 * during a swipe ([dragging], [swipeProgress] in 0..1) without a vertical page seam, and crossfades on instant tab
 * switches or selection changes once each picture finishes decoding.
 */
@Composable
internal fun NxAmbientBackdrop(
    current: BackdropTarget?,
    peeking: BackdropTarget?,
    dragging: Boolean,
    swipeProgress: () -> Float,
    modifier: Modifier = Modifier,
) {
    val ground = LocalNxColors.current.background
    val edges = LocalRowEdges.current
    val hasBackdrop = current != null || peeking != null
    DisposableEffect(edges, hasBackdrop) {
        if (hasBackdrop) edges.backdrops++
        onDispose { if (hasBackdrop) edges.backdrops-- }
    }
    val layers = remember { mutableStateListOf<BackdropTarget>() }
    if (current != null && current !in layers) layers.add(current)
    if (peeking != null && peeking !in layers) layers.add(peeking)
    BoxWithConstraints(modifier.fillMaxSize().background(ground)) {
        val w = constraints.maxWidth
        val h = constraints.maxHeight
        for (layer in layers.toList()) key(layer) {
            val isCurrent = layer == current
            val isPeeking = layer == peeking
            val targetWeight = if (isCurrent) 1f else 0f
            var loaded by remember { mutableStateOf(false) }
            val reveal = remember { Animatable(0f) }
            LaunchedEffect(loaded) {
                if (loaded) reveal.animateTo(1f, tween(BACKDROP_FADE_MS, easing = BackdropFadeEasing))
            }
            val fade = remember { Animatable(if (dragging) 0f else targetWeight) }
            val wasDragging = remember { booleanArrayOf(dragging) }
            val lastDrag = remember { FloatArray(1) }
            val fromDrag = remember { FloatArray(1) { Float.NaN } }
            if (wasDragging[0] && !dragging) {
                fromDrag[0] = lastDrag[0]
                wasDragging[0] = false
            } else if (dragging) {
                fromDrag[0] = Float.NaN
                wasDragging[0] = true
            }
            LaunchedEffect(dragging, targetWeight) {
                if (!dragging) {
                    val start = fromDrag[0]
                    if (!start.isNaN()) {
                        fade.snapTo(start)
                        fromDrag[0] = Float.NaN
                    }
                    if (fade.value != targetWeight) {
                        fade.animateTo(targetWeight, tween(BACKDROP_FADE_MS, easing = BackdropFadeEasing))
                    }
                    if (targetWeight == 0f) layers.remove(layer)
                }
            }
            BackdropImage(
                url = layer.url,
                wide = layer.tallWide,
                widthPx = w,
                heightPx = h,
                modifier = Modifier.fillMaxSize().graphicsLayer {
                    val f = fade.value
                    val r = reveal.value
                    val weight = when {
                        dragging -> {
                            val raw = swipeProgress()
                            val p = raw * raw * (3f - 2f * raw)
                            val dw = when {
                                isCurrent && isPeeking -> 1f
                                isCurrent -> 1f - p
                                isPeeking -> p
                                else -> f * (1f - p)
                            }
                            lastDrag[0] = dw
                            dw
                        }
                        !fromDrag[0].isNaN() -> fromDrag[0]
                        else -> f
                    }
                    alpha = BACKDROP_OPACITY * weight * r
                },
                onLoaded = { loaded = true },
            )
        }
    }
}

/**
 * The Backdrop's full-screen picture: the selected game's screenshot [url] (Crop) at [BACKDROP_OPACITY] on the
 * theme's background, so the text over it reads. It crossfades ([BACKDROP_FADE_MS],
 * [BackdropFadeEasing]) when it changes, and a new screenshot waits for the selection to settle ([backdropPictureDelayMs]). A
 * null [url] (no screenshot, or a page sliding out: [backdropPictureTarget]) is the plain background; a freshly
 * composed picture starts plain and fades its first screenshot in once decoded. [tallWide]: [url] is wide art on a tall screen,
 * filling its height at [TALL_WIDE_ART_BIAS] instead of centred.
 */
@Composable
fun NxBackdropPicture(url: String?, modifier: Modifier = Modifier, tallWide: Boolean = false) {
    val ground = LocalNxColors.current.background
    val edges = LocalRowEdges.current
    // Counted only while its page can be seen: the main menu keeps its other tabs composed, hidden.
    val inView = pageInView()
    DisposableEffect(edges, inView) {
        if (inView) edges.backdrops++
        onDispose { if (inView) edges.backdrops-- }
    }
    // Black first; the url a frame later, so it fades in. Each picture keeps its own placing while it crossfades out.
    var target by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    LaunchedEffect(url, tallWide) {
        delay(backdropPictureDelayMs(target?.first, url))
        target = url?.let { it to tallWide }
    }
    Box(modifier.fillMaxSize().background(ground)) {
        Crossfade(
            targetState = target, animationSpec = tween(BACKDROP_FADE_MS, easing = BackdropFadeEasing),
            modifier = Modifier.fillMaxSize().graphicsLayer { alpha = BACKDROP_OPACITY },
        ) { shown ->
            // A page out of view holds no picture; it is back in place as the page comes.
            if (shown != null) InView {
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val (shownUrl, wide) = shown
                    var loaded by remember(shownUrl) { mutableStateOf(false) }
                    val reveal = remember(shownUrl) { Animatable(0f) }
                    LaunchedEffect(loaded) {
                        if (loaded) reveal.animateTo(1f, tween(BACKDROP_FADE_MS, easing = BackdropFadeEasing))
                    }
                    BackdropImage(
                        url = shownUrl,
                        wide = wide,
                        widthPx = constraints.maxWidth,
                        heightPx = constraints.maxHeight,
                        modifier = Modifier.fillMaxSize().graphicsLayer { alpha = reveal.value },
                        onLoaded = { loaded = true },
                    )
                }
            }
        }
    }
}

/** The Backdrop picture's opacity between the rows: on black, as a dim of 85%. */
internal const val BACKDROP_OPACITY = 0.15f

/**
 * Where the top row's ground ends, window px ([MenuTopRow] reports it): the page's top fade starts on that pixel
 * ([HomeTopFade]). [backdrops]: Backdrop pictures in view now ([NxBackdropPicture]), which lighten the rows ([rowGroundAlpha]).
 */
class RowEdges {
    var topRowFoot by mutableFloatStateOf(Float.NaN)
    var backdrops by mutableIntStateOf(0)
}

/**
 * The top and bottom rows' ground and their fades' row end: black at [MENU_TOP_ROW_ALPHA], or [BACKDROP_ROW_ALPHA] over a
 * Backdrop picture so the picture still shows through the rows; it eases between the two as a Backdrop page comes or goes.
 */
@Composable
internal fun rowGroundAlpha(): Float {
    val target = if (LocalRowEdges.current.backdrops > 0) BACKDROP_ROW_ALPHA else MENU_TOP_ROW_ALPHA
    return animateFloatAsState(target, tween(BACKDROP_FADE_MS, easing = BackdropFadeEasing), label = "rowGround").value
}

/** The rows' ground over a Backdrop picture ([rowGroundAlpha]). */
internal const val BACKDROP_ROW_ALPHA = 0.5f

/** The launcher's [RowEdges], one for its pages. */
val LocalRowEdges = staticCompositionLocalOf { RowEdges() }

/**
 * The Backdrop style: a frameless row with the selection full size in the centre, the others smaller and fading with
 * distance ([rowItem]), gone from four steps out (a games row's run past the screen's edges instead, [cutOutReach]); a
 * games row on a short box is left-anchored instead ([LeftCutOutRow]). It slides ([NxMotion.FOLLOW], [NxMenuEasing]) to keep the selection centred.
 * [games] non-null: a games row of box art cut-outs with a soft drop shadow and a placeholder box for a game without
 * box art. Null: the main menu's plain row of [tiles] on black (white console logos,
 * tool icons with their names, collection names). On a games row (only a games row has a caption block), [captionTitle] (the game's
 * name) and [captionInfo] (its info on two rows, [backdropCaptionRows]) sit under the row, [BACKDROP_ROW_CAPTION_GAP]
 * × f below it ([backdropPlacement]); the box art slot, grown into the body's spare height ([backdropSlotScale]), and
 * the caption's reserve are centred as one block between the header and the hint bar. The main menu's rows have no
 * caption block and are centred alone: the selected console's "N games" hangs 8 dp under its logo as
 * drawn ([underLogoTop]) in the accent, gliding as the logos differ; a console without a logo shows its name in the
 * slot. A collection's count is under its name ([SlotTile]).
 * A tap on a side item selects it, a tap on the centre item opens it, a long press calls [onLongPress]. A horizontal
 * drag moves the row live by its items' positions ([rowSwipeDelta]) and, on release, selects the item nearest where
 * it would come to rest ([rowSwipeTarget]).
 * Only items [rowItem] shows are drawn and take touches. Nothing here clips.
 * The picture behind is [NxBackdropPicture], drawn by the caller. [layoutKey]: the current Screen instance; a new key
 * snaps the row to its selection, as a new list does.
 */
@Composable
fun NxBackdrop(
    games: List<BackdropGame>?,
    tiles: List<GridTile>, selectedIndex: () -> Int,
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?,
    captionTitle: () -> String?, captionInfo: () -> List<InfoLine>,
    captionBadge: () -> String? = { null },   // a pill after the caption's name (the game's badge, [com.nxredux.mobile.library.GameEntry.badge])
    modifier: Modifier = Modifier,
    layoutKey: Any? = null,
    // A game list's: the lines the selection is placed by ([RowCaption]'s layoutInfo); null, those drawn.
    captionLayoutInfo: (() -> List<InfoLine>)? = null,
    // A game list's: the page title's line ([com.nxredux.mobile.ui.gameListHeaderLine]), the caption's last row to stay.
    captionLine: () -> List<InfoLine> = { emptyList() },
    // Home's: an item drawn in its own way (a stat card) in a square slot in place of its box art; null, the box art.
    itemOverride: ((Int) -> (@Composable () -> Unit)?)? = null,
    // Whether the row holds the selection (Home's: not while its bottom row does), for Appearance → Unselected art.
    rowFocused: () -> Boolean = { true },
) {
    val colors = LocalNxColors.current
    val portrait = LocalPortrait.current
    // The side boxes' greying, by Appearance → Unselected art.
    // Derived: Home's lambda reads the selection, and only the flip of the answer should recompose this.
    val focused by remember(rowFocused) { derivedStateOf(rowFocused) }
    val grey = unselectedGreys(LocalUnselectedArt.current, focused)
    val focus = nxLitness(focused)
    BoxWithConstraints(modifier.fillMaxSize()) {
        // Two screens on a narrow box: the selection lifted out above a strip of the others ([RaisedRow]).
        val raisedArt = games?.firstOrNull()?.art
        val raisedAspect = when (raisedArt) {
            CarouselArt.WHEEL -> WHEEL_TYPICAL_ASPECT
            CarouselArt.MIX -> MIX_TYPICAL_ASPECT
            else -> PLACEHOLDER_ASPECT
        }
        if (games != null && raisedRowShown(maxWidth.value, maxHeight.value, raisedAspect)) {
            val art = raisedArt
            val aspect = raisedAspect
            val rg = remember(maxHeight, maxWidth, aspect) { raisedGeometry(maxHeight.value, maxWidth.value, aspect) }
            RaisedRow(games.size, selectedIndex, rg, maxWidth.value, onSelect, onOpen, onLongPress, layoutKey, games, focus = focus) { i, _, distance ->
                val override = itemOverride?.invoke(i)
                if (override != null) {
                    val (cw, ch) = cardInRoom(rg.bigW, rg.bigH, statCardAspect(art))
                    Box(Modifier.align(Alignment.Center).size(cw.dp, ch.dp)) { override() }
                } else Box(Modifier.matchParentSize().nxSaturation(BOX_SHADOW_REACH) { if (grey) backdropFocusSaturation(distance(), focus()) else 1f }) {
                    BoxArt(games[i], logoOnFloor = true) {}
                }
            }
            return@BoxWithConstraints
        }
        if (games != null && carouselLeftAnchored(maxHeight.value, LocalCarouselBoxSlack.current)) {
            LeftCutOutRow(
                games, selectedIndex, onSelect, onOpen, onLongPress, captionTitle, captionInfo, captionLine, captionBadge,
                layoutKey, maxHeight.value, maxWidth.value, constraints.maxWidth, itemOverride, grey, focus,
            )
            return@BoxWithConstraints
        }
        val slot = backdropSlot(games != null, tiles)
        // The games caption's styles and its room: the name's one line and two info rows (kept on every tab), as drawn.
        // The info rows are the Carousel's ([nxSelectionBlockFacts]); the room, and so the row, follows them.
        val font = LocalNxFont.current
        val shadow = Shadow(colors.background, blurRadius = 6f)
        val nameSize = nxSelectionName()
        val nameStyle = TextStyle(
            fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = nameSize, textAlign = TextAlign.Center, shadow = shadow,
        )
        val infoStyle = TextStyle(fontFamily = font, fontSize = nxSelectionBlockFacts(), textAlign = TextAlign.Center, shadow = shadow)
        // A games caption keeps the info rows the game list Carousel keeps on this screen ([gameCaptionRowCount], its
        // Portrait cards'), so both horizontal drawings read the same; the gap before each row is the Carousel's too.
        val (nameOnlyH, infoRowH) = rememberCaptionLineHeights(nameStyle, infoStyle)
        val nameH = nameOnlyH + captionOverRoom(infoRowH)   // the room kept for the caption holds the line over the name
        val captionRows = if (games != null && captionOneRow()) 1 else if (games != null) remember(maxHeight, maxWidth, nameH, infoRowH) {
            gameCaptionRowCount(maxHeight.value, maxWidth.value, carouselCardAspect(CarouselArt.PORTRAIT), nameH, infoRowH)
        } else 2
        // A game list's synopsis where the box keeps room for it (as the Carousel's, its Portrait cards'), in the reserve.
        val synopsisLineH = rememberCaptionLineHeights(nameStyle, infoStyle.copy(lineHeight = NxTextSizes.selectionSynopsisLine(infoStyle.fontSize))).second
        val hasSynopsis = games != null && LocalGameCaption.current?.synopsis != null
        val synopsisLines = remember(maxHeight, maxWidth, nameH, infoRowH, captionRows, synopsisLineH, hasSynopsis) {
            if (!hasSynopsis) 0 else gameSynopsisLines(
                maxHeight.value, maxWidth.value, carouselCardAspect(CarouselArt.PORTRAIT), gameCaptionH(nameH, infoRowH, captionRows),
                gameCaptionH(nameH, infoRowH, 1), synopsisLineH,
            )
        }
        // On two screens no caption ([captionHidden]): no room kept, the art takes the box.
        // A narrow box grows the pictures into the room ([narrowCarouselBox]); a regular one keeps the usual size (the
        // one-row reserve), centred, none drawn.
        // The settings leaving it nothing to draw ([captionEmpty]): as with none, at the usual size.
        val hiddenCaption = games != null && captionHidden()
        val noCaption = hiddenCaption || games != null && captionEmpty()
        // A tablet's (no caption at all, [GameCaption.hidden]) grows a little ([TABLET_CAROUSEL_GROW]).
        val tablet = hiddenCaption && LocalGameCaption.current?.hidden == true
        val grow = hiddenCaption && (tablet || narrowCarouselBox(maxWidth.value, maxHeight.value))
        val maxGrow = if (tablet) TABLET_CAROUSEL_GROW else Float.MAX_VALUE
        val captionH = when {
            grow -> 0f
            noCaption -> gameCaptionH(nameH, infoRowH, 1)
            else -> gameCaptionH(nameH, infoRowH, captionRows) + gameSynopsisH(synopsisLines, synopsisLineH)
        }
        val usualCaptionH = if (grow) 0f else gameCaptionH(nameH, infoRowH, 1)

        // The games slot's band: one size in both orientations, fitted so the box, the gap and the caption reserve fit the
        // body's height, then grown into the body's spare height. The main menu's slots (logo, tool, collection) keep
        // their full size (fitted to the height), each in a row of its height. A games row, the gap and the caption
        // reserve centred as one block; a main menu row alone ([backdropRowPlace]).
        val captioned = games != null   // the main menu's rows carry no caption block
        val (g, rowH, f, place) = backdropRowPlace(
            slot, captioned, maxHeight.value, captionH, portraitW = maxWidth.value, bodyW = maxWidth.value,
            room = games?.firstOrNull()?.art?.let { cutOutRoom(it, maxHeight.value, maxWidth.value, captionH, usualCaptionH, maxGrow) },
            small = smallScreen(),
        )
        val count = games?.size ?: tiles.size
        if (g.itemW <= 1f || g.itemH <= 1f || count == 0) return@BoxWithConstraints
        val top = place.rowTop

        val inset = nxPageInset()   // the caption's text inside it
        val avail = maxWidth - inset.start - inset.end
        val availPx = constraints.maxWidth - with(LocalDensity.current) { inset.start.roundToPx() + inset.end.roundToPx() }
        val spare = (maxHeight.value - place.captionBottom - CAPTION_SPARE_MARGIN).coerceAtLeast(0f)

        // The animated position, in items ([rememberRowPosition]: a new screen or a new list snaps). The selection
        // itself is read only by FollowSelection and the caption ([NxRow]), so a step recomposes those, never the row.
        val pos = rememberRowPosition(selectedIndex, count, layoutKey, games, tiles)

        // A games row's selection with its shadow room, the gap and its caption as placed
        // ([com.nxredux.mobile.ui.captionLayoutInfo]; else as drawn) centred in the box ([rowSelectedTop]), then
        // [CAROUSEL_BLOCK_DROP] lower as the Portrait cards' block, the caption's height gliding with the slide (a new
        // screen snaps); the side boxes sit by it as the Portrait cards do ([carouselSideTop]). The main menu's rows keep
        // their place ([backdropPlacement]).
        val area = maxHeight.value
        val capGap = GRID_RING_ROOM + BACKDROP_ROW_CAPTION_GAP * f
        val drop = if (captioned) CAROUSEL_BLOCK_DROP else 0f
        val nbTop = if (captioned) rowNeighbourTop(area, rowH) + drop else top
        val glide = remember(pos) { CaptionGlide() }
        val selTop = remember(glide, captioned, area, rowH, capGap, top) {
            { if (captioned) rowSelectedTop(area, rowH, capGap, glide.value()) + drop else top }
        }
        // The swipe band: from the highest a selected box goes (its caption's reserve and every spare line) down to the
        // neighbours' bottom, so it covers every drawn box; the main menu's, the row itself.
        val bandTop = if (captioned) min(nbTop, rowSelectedTop(area, rowH, capGap, captionH + spare) + drop) else top
        val bandH = if (captioned) nbTop + rowH - bandTop else rowH

        val hasLongPress = onLongPress != null
        val k = backdropContentScale(g, slot, portrait = false)   // the row is the landscape size in both orientations
        // Main-menu Consoles and Collections: the unselected items fade further (Tools and game lists keep the row's).
        val look = BackdropItemLook(
            g, nbTop, bandTop, bandH, rowH, fadeFurther = games == null && fadesFurther(slot), marks = games == null, k = k,
            toolLines = backdropToolNameLines(slot), toolNameSp = backdropToolNameSp(g, k, slot), toolNamePad = backdropToolNamePad(slot),
            toolSplit = slot == BackdropSlot.TOOL, toolGap = backdropToolGap(slot),
        )
        // Tools and Collections take their content's width, up to the slot's, one gap apart (as on the handheld).
        val widths = rememberSlotWidths(if (games == null) tiles else emptyList(), slot, look)
        // Games: each cut-out spaced by its drawn width (a picture fitted whole is often narrower than the slot), the
        // Portrait card row's gap apart and stepping down as its cards do, so the row reads the same for every Art type.
        val aspects = remember(games) { overriddenSquares(games?.size ?: 0, itemOverride, games?.firstOrNull()?.art) }
        val known = CutOutAspects.cache
        // As State, read where the row draws: a picture that loads moves the row's layers and recomposes nothing, unless
        // it changes the row's reach or mean width below.
        val gameWidths = if (games != null) remember(games, g, aspects) {
            derivedStateOf(SameFloats) { cutOutWidths(g, games, aspects) { known[it] } }
        } else null
        val rowLook = when {
            gameWidths != null -> cutOutRow(g, maxHeight.value, maxWidth.value, captionH, usualCaptionH, maxGrow).let { cut ->
                val halfW = maxWidth.value / 2
                val reach by remember(gameWidths, cut, halfW) { derivedStateOf { cutOutReach(cut, gameWidths.value, halfW) } }
                look.copy(g = cut, widths = remember(gameWidths) { { gameWidths.value } }, stepped = true, reach = reach)
            }
            widths != null -> look.copy(g = g.copy(gap = g.gap * CONTENT_SLOT_GAP_K), widths = remember(widths) { { widths } })
            else -> look
        }
        val onAspect = remember(aspects) { { i: Int, a: Float -> if (aspects[i] != a) aspects[i] = a } }
        // Consoles with their controllers: the pads beside the selection decoded ahead, at the row's pad box.
        if (games == null) {
            val pads = remember(tiles) { tiles.map { (it as? GridTile.Logo)?.pad } }
            val padBox = rowPadBox(g.itemH)
            PrefetchPads(pads, selectedIndex, padBox.w.dp, padBox.h.dp, CAROUSEL_PAD_DECODE_SHARE)
        }
        // A drag steps by the items' mean width (the row's widths differ; the handheld has no touch to follow).
        val meanW = when {
            gameWidths != null -> remember(gameWidths) { derivedStateOf { gameWidths.value.average().toFloat() } }.value
            widths != null -> widths.average().toFloat()
            else -> null
        }
        val swipeG = meanW?.let { rowLook.g.copy(itemW = it) } ?: g

        // No item lit: the selection shows by its size, so a step recomposes the window only, no item.
        // Games run past both screen edges, faded there, as the card row does.
        Box(if (gameWidths != null) Modifier.fillMaxSize().rowEdgeFade(screenFrame()) else Modifier.fillMaxSize()) {
            NxRow(count, selectedIndex, pos, swipeG, bandTop, bandH, onSelect, onOpen, onLongPress, reach = rowLook.reach) { i, _, at, taps ->
                BackdropRowItem(i, games?.getOrNull(i), if (games == null) tiles.getOrNull(i) else null, at, rowLook, selTop, taps, hasLongPress, onAspect, itemOverride?.invoke(i), grey, focus)
            }
        }

        // The achievements with the next goal, then the time, under the name's one line.
        if (captioned && !noCaption) RowCaption(
            captionTitle, captionInfo, glide, nameStyle, 1, infoStyle, inset, avail, availPx, spare, selTop, rowH + capGap, colors.accent,   // the name in the accent
            captionBadge = captionBadge, layoutInfo = captionLayoutInfo,
            roomUnder = { laid -> area - CAPTION_SPARE_MARGIN - rowSelectedTop(area, rowH, capGap, laid) - drop - rowH - capGap },
            captionLine = captionLine, maxRows = captionRows, synopsisLines = synopsisLines,
        )
    }
}

/**
 * The cut-out row's known aspects to start from: an overridden item ([NxBackdrop]'s itemOverride, Home's stat card)
 * takes its [statCardAspect].
 */
private fun overriddenSquares(count: Int, itemOverride: ((Int) -> (@Composable () -> Unit)?)?, art: CarouselArt?) = mutableStateMapOf<Int, Float>().apply {
    if (itemOverride != null) for (i in 0 until count) if (itemOverride(i) != null) put(i, statCardAspect(art))
}

/**
 * A stat card's shape in a cut-out row of [art]: a Landscape card in a Wheel's wide, short slot (a square of its height
 * leaves the words too small to read), else square.
 */
internal fun statCardAspect(art: CarouselArt?): Float = if (art == CarouselArt.WHEEL) carouselCardAspect(CarouselArt.LANDSCAPE) else 1f

/** A row's widths, equal while every width is: a picture loading at the shape it was expected to have changes nothing. */
private val SameFloats = object : SnapshotMutationPolicy<FloatArray> {
    override fun equivalent(a: FloatArray, b: FloatArray): Boolean = a.contentEquals(b)
}

/**
 * What every item of one Backdrop row shares: its geometry and placement, its fade, and its slot's content sizes.
 * Compared by value (the widths by their reader, the same one while the list is), so the row's items skip when the row
 * recomposes to the same look.
 */
internal data class BackdropItemLook(
    val g: RowGeometry, val nbTop: Float, val bandTop: Float, val bandH: Float, val rowH: Float,
    val fadeFurther: Boolean, val marks: Boolean, val k: Float,
    val toolLines: Int, val toolNameSp: Float, val toolNamePad: Float, val toolSplit: Boolean, val toolGap: Float,
    /**
     * Each item's width at full size ([rememberSlotWidths], [cutOutWidths]; placed by [rowItemDxVar]), read where it is
     * drawn or placed: a game list's change as its pictures load. Null, the slot's.
     */
    val widths: (() -> FloatArray)? = null,
    /** A game list's: the side items sit as the Portrait cards do ([carouselSideTop]) instead of centred in the box. */
    val stepped: Boolean = false,
    /** Steps out an item is drawn ([rowItem]); a game list's runs past the screen's edges ([cutOutReach]). */
    val reach: Float = ROW_REACH,
)

@Composable
private fun BoxScope.BackdropRowItem(
    i: Int, game: BackdropGame?, tile: GridTile?, at: () -> Float, look: BackdropItemLook, selTop: () -> Float,
    taps: ItemTaps, hasLongPress: Boolean, onAspect: (Int, Float) -> Unit, override: (@Composable () -> Unit)? = null,
    grey: Boolean = true,   // the side boxes go grey ([unselectedGreys])
    focus: () -> Float = { 1f },
) {
    val g = look.g
    val current by rememberUpdatedState(look)
    val shownAt by rememberUpdatedState(at)
    val whole = LocalCarouselWhole.current
    Box(
        Modifier.align(Alignment.Center).size(g.itemW.dp, g.itemH.dp)
            .graphicsLayer {
                val r = rowItem(RowStyle.BACKDROP, i - at(), g, look.reach)
                val widths = look.widths?.invoke()
                translationX = (if (widths != null) rowItemDxVar(g, i, at(), widths) else r.dx).dp.toPx()
                // The row's slot at its top, the item centred in the slot as in the band (0 off a games row).
                val top = if (look.stepped) carouselSideTop(selTop(), look.rowH, r.scale) else rowItemTop(look.nbTop, selTop(), i - at())
                translationY = (top - look.bandTop - (look.bandH - look.rowH) / 2).dp.toPx()
                scaleX = r.scale
                scaleY = r.scale
                val a = if (whole(i)) 1f else if (look.fadeFurther) mainMenuSideAlpha(i - at()) else backdropFocusAlpha(r.alpha, focus())
                alpha = if (r.visible) a.coerceIn(0f, 1f) else 0f
                compositingStrategy = itemCompositing(look.marks)
            },
        contentAlignment = Alignment.Center,
    ) {
        // An overridden item (Home's stat card) in its shape ([statCardAspect]) fitted to the slot, greyed with the boxes
        // (no ring to keep room for: [LocalHomeRing]; one with its own draws in full: [LocalCarouselWhole]).
        if (override != null) {
            val (cw, ch) = cardInRoom(g.itemW, g.itemH, statCardAspect(game?.art))
            Box(Modifier.size(cw.dp, ch.dp).nxSaturation(0.dp) { if (grey && !whole(i)) backdropFocusSaturation(i - at(), focus()) else 1f }) { override() }
        }
        // A game list's unselected boxes in greyscale, the colour coming back as one slides into the selection.
        else if (game != null) Box(Modifier.matchParentSize().nxSaturation(BOX_SHADOW_REACH) { if (grey) backdropFocusSaturation(i - at(), focus()) else 1f }) { BoxArt(game, logoOnFloor = true) { onAspect(i, it) } }
        else if (tile != null) SlotTile(
            tile, look.k, g.itemW, scale = { rowItem(RowStyle.BACKDROP, i - at(), g).scale }, toolLines = look.toolLines,
            toolNameSp = look.toolNameSp, toolNamePad = look.toolNamePad, toolSplit = look.toolSplit, toolGap = look.toolGap,
            pad = if (look.marks) PadFrame(rowPadBox(g.itemH)) { padAlpha(i - at()) } else null,
            lit = if (look.marks) ({ slotLitness(i - at()) }) else null,   // the main menu's: the centred item in the accent
        )
        BackdropItemTouch(i, look, taps, hasLongPress) { rowItem(RowStyle.BACKDROP, i - shownAt(), current.g, current.reach).visible }
    }
}

/**
 * A row item's touch target: the item's own width (a content-sized item's, so a neighbour's edge never takes its taps).
 * Its own scope: the widths are read here, so a picture loading resizes the targets without recomposing the items.
 */
@Composable
private fun BackdropItemTouch(i: Int, look: BackdropItemLook, taps: ItemTaps, hasLongPress: Boolean, shown: () -> Boolean) {
    Box(Modifier.size((look.widths?.invoke()?.getOrNull(i) ?: look.g.itemW).dp, look.g.itemH.dp).shownItemTaps(i, taps, hasLongPress, shown))
}

/**
 * A game list's cut-out row on a short box ([carouselLeftAnchored]): laid out as the Portrait cards' small-screen row
 * ([leftCarouselPlace] for the Art type's usual shape, [cutOutKindAspect]), each cut-out in a box of its drawn size
 * ([LeftCarouselPlace.cutOutSize]) so the gaps the eye sees are between the pictures' edges; the caption beside the
 * selection, past its drawn edge, or under the row for a wide kind. The sides keep the cut-out row's greyscale and fade.
 */
@Composable
private fun BoxScope.LeftCutOutRow(
    games: List<BackdropGame>, selectedIndex: () -> Int,
    onSelect: (Int) -> Unit, onOpen: (Int) -> Unit, onLongPress: ((Int) -> Unit)?,
    captionTitle: () -> String?, captionInfo: () -> List<InfoLine>, captionLine: () -> List<InfoLine>,
    captionBadge: () -> String?, layoutKey: Any?, area: Float, bodyW: Float, maxWidthPx: Int,
    itemOverride: ((Int) -> (@Composable () -> Unit)?)? = null,
    grey: Boolean = true,   // the side boxes go grey ([unselectedGreys])
    focus: () -> Float = { 1f },
) {
    val colors = LocalNxColors.current
    val font = LocalNxFont.current
    val shadow = Shadow(colors.background, blurRadius = 6f)
    val nameStyle = TextStyle(
        fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = nxSelectionName(), textAlign = TextAlign.Start, shadow = shadow,
    )
    val infoStyle = TextStyle(fontFamily = font, fontSize = NxTextSizes.selectionFacts(), textAlign = TextAlign.Start, shadow = shadow)
    val (nameH, rowH) = rememberCaptionLineHeights(nameStyle, infoStyle)
    val inset = nxPageInset()
    val art = games.firstOrNull()?.art ?: CarouselArt.BOX3D
    val overH = captionOverRoom(rowH)
    val place = remember(area, bodyW, art, inset.start, inset.end, nameH, rowH, overH) {
        if (art == CarouselArt.MIX) {
            leftCarouselPlace(area, bodyW, cutOutKindAspect(art), inset.start.value, nameH, rowH, inset.end.value, sideMin = LEFT_MIX_SIDE_MIN, overH = overH)
        } else leftCarouselPlace(area, bodyW, cutOutKindAspect(art), inset.start.value, nameH, rowH, inset.end.value, LEFT_CUTOUT_SHARE, overH = overH)
    }
    val count = games.size
    if (place.selW <= 1f || place.selH <= 1f || count == 0) return

    val aspects = remember(games) { overriddenSquares(count, itemOverride, games.firstOrNull()?.art) }
    val known = CutOutAspects.cache
    // As State, read where the row draws and by each item for its own size: a picture that loads recomposes its own
    // item when its size changed, and this row only when its reach or mean width did.
    val sizes = remember(games, place, aspects) {
        derivedStateOf {
            val widths = FloatArray(games.size)
            val heights = FloatArray(games.size)
            for (i in games.indices) {
                val (w, h) = place.cutOutSize(aspects[i] ?: cutOutExpectedAspect(games[i]) { known[it] })
                widths[i] = w
                heights[i] = h
            }
            CutOutSizes(widths, heights)
        }
    }
    val widths = remember(sizes) { { sizes.value.widths } }
    val onAspect = remember(aspects) { { i: Int, a: Float -> if (aspects[i] != a) aspects[i] = a } }
    val pos = rememberRowPosition(selectedIndex, count, layoutKey, games)
    val glide = remember(pos) { CaptionGlide() }
    val reach by remember(sizes, place) { derivedStateOf { place.cutOutReach(sizes.value.widths.min()) } }
    val meanW by remember(sizes) { derivedStateOf { sizes.value.widths.average().toFloat() } }
    val swipeG = place.swipeGeometry().copy(itemW = meanW)
    val hasLongPress = onLongPress != null
    val whole = LocalCarouselWhole.current

    Box(Modifier.fillMaxSize().leftRowEdgeFades(place, screenFrame(), { place.cutOutMoreBefore(pos.value, widths()) }) { place.cutOutMoreAfter(pos.value, widths()) }) {
        NxRow(count, selectedIndex, pos, swipeG, place.selTop, place.selH, onSelect, onOpen, onLongPress, reach = reach) { i, _, at, taps ->
            val size by remember(sizes, i) { derivedStateOf { sizes.value.let { it.widths[i] to it.heights[i] } } }
            val (w, h) = size
            val shownAt by rememberUpdatedState(at)
            Box(
                Modifier.align(Alignment.TopStart).size(w.dp, h.dp)
                    .graphicsLayer {
                        // Scaled about its centre: the box moves so the scaled picture's left and bottom land on their places.
                        val d = i - at()
                        val s = place.scale(d)
                        translationX = (place.cutOutLeft(i, at(), widths()) - w * (1f - s) / 2).dp.toPx()
                        translationY = (place.cutOutTop(d, h) - h * (1f - s) / 2 - place.selTop).dp.toPx()
                        scaleX = s
                        scaleY = s
                        alpha = if (!place.cutOutVisible(i, at(), widths())) 0f else if (whole(i)) 1f else backdropFocusAlpha(1f - 0.5f * min(abs(d), 1f), focus())
                    }
                    .shownItemTaps(i, taps, hasLongPress) { place.cutOutVisible(i, shownAt(), widths()) },
            ) {
                Box(Modifier.matchParentSize().nxSaturation(BOX_SHADOW_REACH) { if (grey && !whole(i)) backdropFocusSaturation(i - at(), focus()) else 1f }) {
                    val override = itemOverride?.invoke(i)
                    if (override != null) override() else BoxArt(games[i]) { onAspect(i, it) }
                }
            }
        }
    }
    LeftCutOutCaption(
        place, widths, selectedIndex, captionTitle, captionInfo, captionLine, captionBadge, glide, nameStyle, infoStyle,
        inset, bodyW, maxWidthPx, colors.accent,
    )
}

/** Each game's drawn size at full size in [LeftCutOutRow], equal while every size is. */
private class CutOutSizes(val widths: FloatArray, val heights: FloatArray) {
    override fun equals(other: Any?): Boolean = other is CutOutSizes && widths.contentEquals(other.widths) && heights.contentEquals(other.heights)
    override fun hashCode(): Int = 31 * widths.contentHashCode() + heights.contentHashCode()
}

/**
 * [LeftCutOutRow]'s caption, as the Portrait cards' small-screen one: beside the selection it starts past the selected
 * picture's drawn edge and sits on the side items; under the row it starts at its place.
 */
@Composable
private fun LeftCutOutCaption(
    place: LeftCarouselPlace, widths: () -> FloatArray, selectedIndex: () -> Int,
    captionTitle: () -> String?, captionInfo: () -> List<InfoLine>, captionLine: () -> List<InfoLine>, captionBadge: () -> String?,
    glide: CaptionGlide, nameStyle: TextStyle, infoStyle: TextStyle, inset: PageInset, bodyW: Float, maxWidthPx: Int, accent: Color,
) {
    // Derived: a picture loading beside the selection changes the widths, not where the caption starts.
    val left by remember(place, widths, selectedIndex) {
        derivedStateOf { widths().let { w -> place.cutOutCaptionLeft(w.getOrElse(selectedIndex().coerceIn(0, w.size - 1)) { place.selW }) } }
    }
    val avail = (bodyW - left).dp - inset.end
    val availPx = maxWidthPx - with(LocalDensity.current) { left.dp.roundToPx() + inset.end.roundToPx() }
    val captionAt = remember(place) { { if (place.under) place.captionTop else place.captionBottom } }
    RowCaption(
        captionTitle, captionInfo, glide, nameStyle, place.nameLines, infoStyle, PageInset(left.dp, inset.end), avail, availPx, 0f,
        captionAt, 0f, accent,
        captionBadge = captionBadge,
        captionLine = { leftCaptionLine(captionLine()) }, maxRows = place.captionRows, alignStart = true, bottomAnchored = !place.under,
    )
}

/**
 * A game's box in its slot, by the Art type's chain ([backdropBoxShown]). The 3D box
 * art (or portrait art) cut-out, Fit, frameless, over its drop shadow (a black copy at [SHADOW_ALPHA], [SHADOW_DROP] down, blurred
 * [SHADOW_BLUR], unbounded so nothing clips it); the 2D front whole in a case of its own shape ([BoxCover]); the wheel or Mix
 * picture fitted whole, never cased; else the placeholder box ([BoxPlaceholder]).
 * Art that fails to load drops to the next link, so the row has no hole. While loading the slot stays blank.
 */
@Composable
internal fun BoxArt(game: BackdropGame, logoOnFloor: Boolean = false, onAspect: ((Float) -> Unit)? = null) {
    val colors = LocalNxColors.current
    var failed by remember(game) { mutableStateOf(emptySet<String>()) }
    val shown = backdropBoxShown(game, failed)
    if (onAspect != null && shown == BoxShown.Placeholder) {
        LaunchedEffect(shown) { onAspect(PLACEHOLDER_ASPECT) }
    }
    when (shown) {
        is BoxShown.Art3d -> InView {
            val url = shown.url
            // One load drawn twice: the shadow and the box share its bitmap (two loads at once would each decode it),
            // sized by the box's layout as a single image's would be.
            val context = LocalPlatformContext.current
            val sizer = rememberConstraintsSizeResolver()
            val request = remember(url, context, sizer) { ImageRequest.Builder(context).data(url).size(sizer).build() }
            val painter = rememberAsyncImagePainter(
                model = request, contentScale = ContentScale.Fit,
                onState = {
                    if (it is AsyncImagePainter.State.Error) failed = failed + url
                    it.loadedAspect()?.let { a -> CutOutAspects.record(url, a); onAspect?.invoke(a) }
                },
            )
            Image(
                painter = painter, contentDescription = null, contentScale = ContentScale.Fit,
                colorFilter = ColorFilter.tint(colors.background),
                modifier = Modifier.fillMaxSize().boxDropShadow(),
            )
            Image(painter = painter, contentDescription = game.title, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().then(sizer))
        }
        is BoxShown.Cover -> BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            BoxCover(shown.url, maxWidth.value, maxHeight.value, game.title, onAspect) { failed = failed + shown.url }
        }
        is BoxShown.Fitted -> InView {
            AsyncImage(
                model = shown.url, contentDescription = game.title, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize(),
                // [logoOnFloor]: the horizontal row's logo on its slot's floor, so the caption under it is the row's gap
                // away whatever the logo's shape; elsewhere centred, where the item is placed by its drawn height.
                alignment = if (logoOnFloor && shown is BoxShown.Wheel) Alignment.BottomCenter else Alignment.Center,
                onState = {
                    if (it is AsyncImagePainter.State.Error) failed = failed + shown.url
                    it.loadedAspect()?.let { a -> CutOutAspects.record(shown.url, a); onAspect?.invoke(a) }
                },
            )
        }
        BoxShown.Placeholder -> BoxPlaceholder(game)
    }
}

/** A loaded picture's width over its height; null until it loads. */
private fun AsyncImagePainter.State.loadedAspect(): Float? =
    (this as? AsyncImagePainter.State.Success)?.painter?.intrinsicSize
        ?.takeIf { it.isSpecified && it.width > 0f && it.height > 0f }?.let { it.width / it.height }

/**
 * A flat cover's case in a [slotW] x [slotH] slot, (w, h) dp: the cover's own [aspect] fitted whole, so none of it is
 * cut; a [PLACEHOLDER_ASPECT] case until its shape is known.
 */
internal fun coverCaseSize(slotW: Float, slotH: Float, aspect: Float?): Pair<Float, Float> {
    val a = aspect?.takeIf { it > 0f } ?: return placeholderBoxSize(slotW, slotH)
    val w = min(slotW, slotH * a)
    return w to w / a
}

/**
 * A flat cover (a 2D box, a SteamGridDB grid among them) as a game case ([coverCaseSize] in a [slotW] x [slotH] slot),
 * the whole cover under the border, no spine strip over it. [onAspect]: its shape once loaded (kept in [CutOutAspects],
 * so the next time it is placed by it at once). [onError]: the cover did not load.
 */
@Composable
internal fun BoxCover(url: String, slotW: Float, slotH: Float, title: String?, onAspect: ((Float) -> Unit)? = null, onError: () -> Unit) {
    var aspect by remember(url) { mutableStateOf(CutOutAspects.cache[url]) }
    val (w, h) = coverCaseSize(slotW, slotH, aspect)
    BoxCase(w, h, spine = false) {
        InView {
            AsyncImage(
                model = url, contentDescription = title, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize(),
                onState = {
                    if (it is AsyncImagePainter.State.Error) onError()
                    it.loadedAspect()?.let { a -> CutOutAspects.record(url, a); aspect = a; onAspect?.invoke(a) }
                },
            )
        }
    }
}

/** A placeholder box's width over its height: a portrait game case. */
internal const val PLACEHOLDER_ASPECT = 0.72f

/** A placeholder box's size (w, h) in dp: a [PLACEHOLDER_ASPECT] portrait case the slot's height, or its width if narrower. */
internal fun placeholderBoxSize(slotW: Float, slotH: Float): Pair<Float, Float> {
    val w = min(slotW, slotH * PLACEHOLDER_ASPECT)
    return w to w / PLACEHOLDER_ASPECT
}

/** A placeholder box's title size in sp: 13% of the box's width (about 14 sp in the full-size 150 dp slot), 10 to 20 sp. */
internal fun placeholderTitleSp(boxW: Float): Float = (boxW * 0.13f).coerceIn(10f, 20f)

private const val SPINE_SHARE = 0.06f      // the spine strip's share of the placeholder's width
private const val ABSTRACT_COVER_SHADE = 0.2f   // the black over an abstract cover, so its title reads

/** A Carousel count's size, sp, and the least it is drawn at under a scaled side item. */
private const val COUNT_SP = 14f
internal const val MIN_COUNT_SP = 11f

/**
 * A row or stack item's layer. The main menu's [marks] (a logo and its count, an icon and its name, a collection's name
 * and count: nothing overlaps) dim per draw ([CompositingStrategy.ModulateAlpha]): a dimmed item drawn offscreen is cut
 * to its slot, and a side console's count hangs under its logo, past the slot's bottom. Box art (a plate over its
 * shadow) keeps the group's alpha ([CompositingStrategy.Auto]).
 */
internal fun itemCompositing(marks: Boolean): CompositingStrategy = if (marks) CompositingStrategy.ModulateAlpha else CompositingStrategy.Auto

/** The extra scale a count takes inside an item drawn at [itemScale]: back up to [MIN_COUNT_SP] as drawn, never shrunk. */
internal fun countGrowth(itemScale: Float): Float = if (itemScale <= 0f) 1f else max(1f, MIN_COUNT_SP / COUNT_SP / itemScale)

/** A count's layer grown by [countGrowth] of the item's [scale] (read while drawing), from its top centre so it stays under its logo or name. */
private fun Modifier.countGrowthLayer(scale: () -> Float): Modifier = graphicsLayer {
    val c = countGrowth(scale())
    scaleX = c; scaleY = c; transformOrigin = TransformOrigin(0.5f, 0f)
}

/** A console count's line height at full size, dp: "N games" as [SlotTile] draws it (the font's real metrics). */
@Composable
internal fun countLineDp(): Float {
    val measurer = rememberTextMeasurer()
    val font = LocalNxFont.current
    val density = LocalDensity.current
    return remember(measurer, font, density) {
        val style = TextStyle(fontFamily = font, fontSize = COUNT_SP.sp, textAlign = TextAlign.Center)
        with(density) { measurer.measure(gamesLabel(0), style, softWrap = false, maxLines = 1).size.height.toDp().value }
    }
}
private const val PLACEHOLDER_ICON_SHARE = 0.5f   // an Android game's app icon, of the placeholder's width
private val PLACEHOLDER_CORNER = 3.dp

/**
 * A portrait game case [w] x [h] dp ([placeholderBoxSize]) over the same soft drop shadow as real box art: a dark plate
 * (the background at 85%), [content] on it, then a spine strip in the ink at 8% down its left edge and a 1 dp border in
 * the ink at 14% over everything, so a cover drawn in sits under both. The caller centres it.
 */
@Composable
internal fun BoxCase(w: Float, h: Float, spine: Boolean = true, content: @Composable () -> Unit) {
    val colors = LocalNxColors.current
    val shape = RoundedCornerShape(PLACEHOLDER_CORNER)
    Box(Modifier.size(w.dp, h.dp)) {
        Box(
            Modifier.fillMaxSize().boxDropShadow().background(colors.background, shape),
        )
        Box(Modifier.fillMaxSize().clip(shape).background(colors.background.copy(alpha = 0.85f))) {   // role: the placeholder case's ground, the picture faint through it
            content()
            if (spine) Box(Modifier.fillMaxHeight().width((w * SPINE_SHARE).dp).background(colors.inkEdge))
            Box(Modifier.fillMaxSize().border(1.dp, colors.inkFaint, shape))
        }
    }
}

/**
 * The title [BoxPlaceholder] draws in its case: none over an abstract cover (the placeholder of every game in practice,
 * the caption under the row names it); the game's title only on a bare case with nothing else to show.
 */
internal fun placeholderTitle(game: BackdropGame): String? = game.title.takeIf { game.abstractUrl == null }

/**
 * A game without box art in the Backdrop row: a [BoxCase] centred in the slot showing only the game's title, centred
 * in the case, three lines at most, sized with the box (no console logo). An Android game
 * ([BackdropGame.appId]) without a screenshot or an abstract picture shows its app icon, centred in full colour, above
 * the title. A game with no art at all ([BackdropGame.abstractUrl], an Android game's too) has its generated abstract
 * picture as the case's cover (Crop, under [ABSTRACT_COVER_SHADE] black) and no title ([placeholderTitle]: the caption
 * under the row names it).
 */
@Composable
internal fun BoxPlaceholder(game: BackdropGame) {
    val colors = LocalNxColors.current
    val cover = game.abstractUrl
    val icon = if (game.screenshotUrl == null && cover == null) rememberAppIcon(game.appId) else null
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val (w, h) = placeholderBoxSize(maxWidth.value, maxHeight.value)
        BoxCase(w, h) {
            if (cover != null) {
                InView { AsyncImage(model = cover, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
                Box(Modifier.fillMaxSize().background(colors.background.copy(alpha = ABSTRACT_COVER_SHADE)))   // role: the shade over an abstract cover, so its title reads
            }
            Column(
                Modifier.fillMaxSize().padding(start = (w * (SPINE_SHARE + 0.06f)).dp, end = (w * 0.06f).dp, top = (h * 0.07f).dp, bottom = (h * 0.07f).dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    if (icon != null) Image(
                        icon, contentDescription = null, contentScale = ContentScale.Fit,
                        modifier = Modifier.size((w * PLACEHOLDER_ICON_SHARE).dp).padding(bottom = (h * 0.03f).dp),
                    )
                    val title = placeholderTitle(game)
                    val size = placeholderTitleSp(w).sp
                    if (title != null) Text(
                        title, color = colors.listText, maxLines = if (icon != null) 2 else 3, overflow = TextOverflow.Ellipsis,
                        style = TextStyle(
                            fontFamily = LocalNxFont.current, fontWeight = FontWeight.SemiBold, fontSize = size,
                            lineHeight = size * 1.15f, textAlign = TextAlign.Center, lineBreak = LineBreak.Heading,
                        ),
                    )
                }
            }
        }
    }
}

/**
 * [pad] behind its logo, larger than the slot (nothing here clips: the item draws ModulateAlpha), composed only while
 * it shows at all, so the items around the selection hold no picture; its own scope, so showing or hiding it recomposes
 * nothing else. A pad not decoded yet is drawn as nothing and appears in place.
 */
@Composable
private fun BoxScope.SlotPad(p: ConsolePad, pad: PadFrame) {
    val frame by rememberUpdatedState(pad)
    val shown by remember { derivedStateOf { frame.alpha() > 0f } }   // role: controller-art brightness (shown at all)
    if (!shown) return
    Image(
        padPainter(p, pad.box.w.dp, pad.box.h.dp, CAROUSEL_PAD_DECODE_SHARE), contentDescription = null,
        modifier = Modifier.align(Alignment.Center).offset(y = pad.box.dy.dp).requiredSize(pad.box.w.dp, pad.box.h.dp)
            .graphicsLayer { alpha = frame.alpha() },   // role: controller-art brightness
        contentScale = ContentScale.Fit,
        colorFilter = ColorFilter.colorMatrix(ColorMatrix(padColorMatrix(CAROUSEL_PAD_BRIGHTNESS * p.brightness, PAD_SATURATION))),
    )
}

/**
 * A Consoles item in the logo slot, a collection in the collection slot, or a tool in the tool slot: no plate, no
 * frame. A console without a logo is its name. A console with a logo shows its game count ("N games", 14 sp) 8 dp under
 * the logo as drawn (its own aspect, Fit in the slot), past the slot's bottom when the logo fills it. A collection is its
 * name (30 sp, two lines) with its count 6 dp under it, one centred group. Every item shows its count, in its logo's or
 * name's colour (the ink), dimmed with the item; one not drawn (unknown, or two screens) keeps its room. [scale]: the item's own scale now (read while
 * drawing), so a side item's count is grown back to at least [MIN_COUNT_SP] as drawn ([countGrowth]). A tool's name:
 * [toolLines] lines at [toolNameSp] between [toolNamePad]s; [toolSplit]: its pre-split lines. [pad]: how to draw the
 * tile's controller (only a Carousel passes it; Grid never does). [lit]: how far the item is into the selection (read
 * while drawing, 0 to 1, [slotLitness]): a console's logo (or its name without one), a collection's name, a tool's icon
 * and name ease from the ink to the accent; a count stays in the ink. Null: the ink.
 */
@Composable
internal fun SlotTile(tile: GridTile, k: Float, slotW: Float, scale: () -> Float = { 1f }, toolLines: Int = 1, toolNameSp: Float = TOOL_NAME * k, toolNamePad: Float = SLOT_TEXT_PAD, toolSplit: Boolean = false, toolGap: Float = TOOL_GAP, pad: PadFrame? = null, lit: (() -> Float)? = null) {
    val colors = LocalNxColors.current
    // The item's mark's colour now: the ink, easing to the accent as it slides into the selection.
    val markColor = { if (lit == null) colors.listText else lerp(colors.listText, colors.accent, lit().coerceIn(0f, 1f)) }
    when (tile) {
        is GridTile.Logo -> {
            val res = tile.res
            if (res == null) SlotText(tile.name, 24.sp * k, maxLines = 2, color = markColor)
            else BoxWithConstraints(Modifier.fillMaxSize()) {
                val p = tile.pad
                if (p != null && pad != null) SlotPad(p, pad)
                // Fit in the slot, centred, tinted while drawing ([markColor]), so a step redraws the logo, never recomposes it.
                val logo = painterResource(res)
                Box(Modifier.fillMaxSize().semantics { contentDescription = tile.name }.drawFitTinted(logo, markColor))
                val count = tile.count
                if (count != null) {
                    val top = underLogoTop(0f, maxHeight.value, logoDrawnHeight(maxWidth.value, maxHeight.value, logoAspect(res)), 8f)
                    // Unbounded: a count wider than a narrow slot keeps its line, centred on the logo.
                    Text(
                        tile.countLabel ?: gamesLabel(count),
                        Modifier.align(Alignment.TopCenter).offset { IntOffset(0, top.dp.roundToPx()) }.wrapContentWidth(unbounded = true)
                            .countGrowthLayer(scale),
                        color = colors.listText, maxLines = 1, softWrap = false,
                        style = TextStyle(fontFamily = LocalNxFont.current, fontSize = COUNT_SP.sp, textAlign = TextAlign.Center),
                    )
                }
            }
        }
        is GridTile.Collection -> Column(
            Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val measurer = rememberTextMeasurer()
            val font = LocalNxFont.current
            val density = LocalDensity.current
            val size = remember(tile.name, k, font, slotW, density) { collectionNameSp(tile.name, k, slotW, measurer, font, density) }
            SlotText(tile.name, size.sp, maxLines = BACKDROP_COLLECTION_LINES, pad = BACKDROP_COLLECTION_PAD, color = markColor)
            // The count's line stays without a count (two screens, an unreadable list), so the name never moves.
            Spacer(Modifier.height(6.dp))
            Text(
                tile.count?.let(::gamesLabel).orEmpty(), Modifier.padding(horizontal = BACKDROP_COLLECTION_PAD.dp).countGrowthLayer(scale),
                color = colors.listText, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = TextStyle(fontFamily = LocalNxFont.current, fontSize = COUNT_SP.sp, textAlign = TextAlign.Center),
            )
        }
        is GridTile.Tool -> Column(
            Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ToolIcon(tile.icon, tile.appId, markColor, Modifier.size(TOOL_ICON.dp * k))
            Spacer(Modifier.height(toolGap.dp * k))
            SlotText(tile.lines.joinToString(if (toolSplit) "\n" else " "), toolNameSp.sp, maxLines = toolLines, pad = toolNamePad, color = markColor)   // the tool slot: pre-split, "Retro" / "Achievements"
        }
        // A plain row carries no games; the games row draws them from BackdropGame.
        is GridTile.Game -> SlotText(tile.title, 17.sp * k, maxLines = 3)
    }
}

/** A name in a slot: white (or [color], read while drawing), centred, balanced lines; drawn at [size]. */
@Composable
internal fun SlotText(text: String, size: TextUnit, maxLines: Int, modifier: Modifier = Modifier, pad: Float = SLOT_TEXT_PAD, color: (() -> Color)? = null) {
    if (color == null) Text(
        text, modifier.padding(horizontal = pad.dp), color = LocalNxColors.current.listText,
        maxLines = maxLines, overflow = TextOverflow.Ellipsis, style = slotTextStyle(LocalNxFont.current, size),
    )
    else BasicText(
        text, modifier.padding(horizontal = pad.dp), style = slotTextStyle(LocalNxFont.current, size),
        overflow = TextOverflow.Ellipsis, maxLines = maxLines, color = { color() },
    )
}

/** How far an item [distance] items from the selection is into it: 1 at the centre, 0 a whole item or more away. */
internal fun slotLitness(distance: Float): Float = (1f - abs(distance)).coerceIn(0f, 1f)

/**
 * A collection name's size, sp, in a slot [slotW] dp wide ([backdropCollectionNameSp]): its longest word measured at the
 * full size in the font's real widths, since the name is user text.
 */
private fun collectionNameSp(name: String, k: Float, slotW: Float, measurer: TextMeasurer, font: FontFamily, density: Density): Float {
    val word = backdropLongestWord(name)
    val style = TextStyle(fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = COLLECTION_NAME.sp * k)
    val wordW = if (word.isEmpty()) 0f else with(density) { measurer.measure(word, style, softWrap = false, maxLines = 1).size.width.toDp().value }
    return backdropCollectionNameSp(wordW, slotW - 2 * BACKDROP_COLLECTION_PAD, k)
}

/** [SlotText]'s style at [scaled]. */
private fun slotTextStyle(font: FontFamily, scaled: TextUnit) = TextStyle(
    fontFamily = font, fontWeight = FontWeight.SemiBold, fontSize = scaled, lineHeight = scaled * NAME_LINE,
    textAlign = TextAlign.Center, lineBreak = LineBreak.Heading,
)

/**
 * Each item's width (dp) at full size in a Carousel row of tools or collections (the handheld's slotContentPx), as
 * [SlotTile] draws it: the wider of a tool's icon and its name's widest line, or of a collection's
 * name's widest line and a "999 games" count (reserved, so nothing moves when a count arrives), plus the name's padding
 * each side; at most the slot's width. Null for the other slots (consoles, games): they keep the slot.
 */
@Composable
private fun rememberSlotWidths(tiles: List<GridTile>, slot: BackdropSlot, look: BackdropItemLook): FloatArray? {
    if (slot != BackdropSlot.TOOL && slot != BackdropSlot.COLLECTION || tiles.isEmpty()) return null
    val measurer = rememberTextMeasurer()
    val font = LocalNxFont.current
    val density = LocalDensity.current
    val slotW = look.g.itemW
    return remember(tiles, slot, slotW, look.k, look.toolNameSp, look.toolNamePad, look.toolLines, look.toolSplit, font, density) {
        fun widest(text: String, style: TextStyle, lines: Int, avail: Float): Float {
            val r = measurer.measure(
                text, style, maxLines = lines, overflow = TextOverflow.Ellipsis,
                constraints = Constraints(maxWidth = with(density) { avail.coerceAtLeast(1f).dp.roundToPx() }),
            )
            val px = (0 until r.lineCount).maxOfOrNull { r.getLineRight(it) - r.getLineLeft(it) } ?: 0f
            return with(density) { px.toDp().value }
        }
        FloatArray(tiles.size) { i ->
            when (val tile = tiles[i]) {
                is GridTile.Tool -> {
                    val pad = look.toolNamePad
                    val name = widest(
                        tile.lines.joinToString(if (look.toolSplit) "\n" else " "), slotTextStyle(font, look.toolNameSp.sp),
                        look.toolLines, slotW - 2 * pad,
                    )
                    max(TOOL_ICON * look.k, name) + 2 * pad
                }
                is GridTile.Collection -> {
                    val pad = BACKDROP_COLLECTION_PAD
                    val sp = collectionNameSp(tile.name, look.k, slotW, measurer, font, density)
                    val name = widest(tile.name, slotTextStyle(font, sp.sp), BACKDROP_COLLECTION_LINES, slotW - 2 * pad)
                    val count = widest(gamesLabel(999), TextStyle(fontFamily = font, fontSize = COUNT_SP.sp), 1, slotW - 2 * pad)
                    max(name, count) + 2 * pad
                }
                else -> slotW
            }.coerceAtMost(slotW)
        }
    }
}
