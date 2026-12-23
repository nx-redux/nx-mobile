package com.nxredux.mobile.ui.pad

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import com.nxredux.mobile.options.PxRect
import com.nxredux.mobile.shared.res.Res
import com.nxredux.mobile.shared.res.misans_semibold
import com.nxredux.mobile.skin.SkinPackManifest
import com.nxredux.mobile.skin.SkinPlacement
import org.jetbrains.compose.resources.Font
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.scale
import kotlin.math.roundToInt

/**
 * A pad skin pack the menu can draw: its [manifest] and its [pictures] by file name (null if unreadable), each decoded
 * once and kept while the pack is: the board drawn now when it is asked for, the others the device can draw
 * ([menuSkinBoards]) through [SkinPictureStore.prefetch], so a rotation or a fold finds its board decoded. The ones
 * never drawn go while the menu is hidden ([SkinPictureStore.release]).
 */
class SkinPackSource(val manifest: SkinPackManifest, val pictures: SkinPictureStore<ImageBitmap>) {
    fun picture(name: String): ImageBitmap? = pictures.picture(name)
}

/** A pack's pictures by name: decoded once each and kept. Main thread only, apart from the decodes [prefetch] queues. */
interface SkinPictureStore<P : Any> {
    /** [name]'s picture, decoded here unless it is loaded or a decode behind is under way (then that one is waited for). */
    fun picture(name: String): P?

    /** Decodes [names] behind the frame, one at a time, those not loaded yet; a name no longer wanted and not started is dropped. */
    fun prefetch(names: Set<String>)

    /** Stops the decodes not started (the menu hidden); [resume] queues the wanted ones again. */
    fun pause()

    fun resume()

    /**
     * Lets go of the pictures decoded ahead that no frame has asked for (the menu hidden behind a game, which needs the
     * memory): [resume] decodes the wanted ones again. One a frame asked for stays: what drew it may still hold it, and
     * decoding it again would make a second copy.
     */
    fun release()
}

/**
 * The one pad skin pack the menu keeps, by id, [build] the first time it is asked for (an unreadable one, null, too):
 * asking for another hands the kept one to [onDrop] and lets it go, so stepping through Appearance → Pad skin holds a
 * single pack, the one shown. Main thread only.
 */
class SkinPackSlot<T : Any>(private val onDrop: (T) -> Unit = {}, private val build: (String) -> T?) {
    private var id: String? = null

    /** The pack kept now, if any. */
    var kept: T? = null
        private set

    operator fun get(id: String): T? {
        if (id != this.id) {
            kept?.let(onDrop)
            kept = build(id)
            this.id = id
        }
        return kept
    }
}

/** The most one pad skin picture may decode to: above the largest board a shipped pack draws, so a pack's oversized picture is refused, not decoded. */
const val SKIN_PICTURE_MAX_BYTES = 32L shl 20

/** Whether a [width] x [height] px picture (ARGB, 4 bytes a px) may be decoded; a size the header could not give never may. */
fun skinPictureFits(width: Int, height: Int, maxBytes: Long = SKIN_PICTURE_MAX_BYTES): Boolean =
    width > 0 && height > 0 && width <= maxBytes / 4 / height

/** The platform's pad skin packs by id ([com.nxredux.mobile.settings.PadTheme.skin]); null where there are none. */
val LocalSkinPacks = staticCompositionLocalOf<(String) -> SkinPackSource?> { { null } }

/**
 * A [SkinPlacement] drawn in [modifier]'s box (the area it was placed for) from its [picture] (and its pieces from
 * [parts], for a layout built from pieces), and its buttons: pad buttons go to [onPadEvent] (the skin's other buttons do
 * nothing here). A touch on no button is not taken. Slices are copied or tiled as rendered, pieces copied (the frame
 * scaled to its size); the only thing painted is a held cap's shade ([SkinPadTouch.pressedShapes]).
 */
@Composable
fun SkinPad(placement: SkinPlacement, picture: ImageBitmap, parts: ImageBitmap?, onPadEvent: (PadEvent) -> Unit, modifier: Modifier = Modifier) {
    val emit by rememberUpdatedState(onPadEvent)
    val haptic = rememberPadHaptic()
    val held = remember { mutableIntStateOf(0) }   // bumped on every press change: the shade redraws (draw only)
    val touch = remember { SkinPadTouch({ emit(it) }, { _, _ -> }, haptic, onChange = { held.intValue++ }) }
    SideEffect { touch.placement = placement }
    DisposableEffect(touch) { onDispose { touch.releaseAll() } }
    Box(
        modifier.pointerInput(touch) {
            awaitEachGesture {
                try {
                    do {
                        val event = awaitPointerEvent()
                        for (c in event.changes) {
                            val id = c.id.value
                            when {
                                c.changedToDown() -> if (touch.press(id, c.position.x, c.position.y)) c.consume()
                                c.pressed -> if (touch.holds(id)) { touch.move(id, c.position.x, c.position.y); c.consume() }
                                touch.holds(id) -> { touch.release(id); c.consume() }
                            }
                        }
                    } while (event.changes.any { it.pressed })
                } finally {
                    touch.releaseAll()
                }
            }
        },
    ) {
        // the skin in its own layer: recorded once per placement and replayed while only the shades over it change
        SkinArt(placement, picture, parts, Modifier.fillMaxSize().graphicsLayer())
        Canvas(Modifier.fillMaxSize()) {
            held.intValue
            for (shape in touch.pressedShapes()) drawPressShape(shape)
        }
    }
}

/**
 * A [SkinPlacement] drawn in [modifier]'s box, nothing to touch: its slices from [picture], its pieces from [parts] and its
 * buttons' labels, the screens left as holes (what is under them shows through). What [SkinPad] draws, without its shades:
 * the game's drawing ([skinDrawPlan]), each stick's knob at rest.
 */
@Composable
fun SkinArt(placement: SkinPlacement, picture: ImageBitmap, parts: ImageBitmap?, modifier: Modifier = Modifier) {
    val semibold = Font(Res.font.misans_semibold, FontWeight.SemiBold)
    val labelFont = remember(semibold) { FontFamily(semibold) }
    val measurer = rememberTextMeasurer()
    val plan = remember(placement, parts != null) { skinDrawPlan(placement, parts = parts != null) }
    val rounded = remember(plan) {   // the screens with their corners: what a frame's black leaves open
        Path().apply { for (g in plan.holes) addRoundRect(androidx.compose.ui.geometry.RoundRect(g.rect.x, g.rect.y, g.rect.x + g.rect.width, g.rect.y + g.rect.height, CornerRadius(g.corner))) }
    }
    val holes = remember(plan) {
        Path().apply { for (g in plan.holes) addRect(Rect(g.rect.x, g.rect.y, g.rect.x + g.rect.width, g.rect.y + g.rect.height)) }
    }
    Canvas(modifier) {
        fun draw(d: SkinDraw) {
            when (d) {
                is SkinDraw.Image -> drawSheet(if (d.sheet == SkinSheet.BOARD) picture else parts, d)
                is SkinDraw.FadeDown -> {
                    val r = d.bounds
                    drawContext.canvas.saveLayer(Rect(r.x, r.y, r.x + r.width, r.y + r.height), Paint())
                    for (i in d.draws) drawSheet(picture, i)
                    drawRect(Brush.verticalGradient(listOf(Color.Black, Color.Transparent), startY = r.y, endY = r.y + r.height),
                        Offset(r.x, r.y), Size(r.width, r.height), blendMode = BlendMode.DstIn)
                    drawContext.canvas.restore()
                }
                // black inside a frame where no screen is: the screens cut out of it
                is SkinDraw.Fill -> clipPath(rounded, ClipOp.Difference) {
                    drawRoundRect(Color.Black, Offset(d.rect.x, d.rect.y), Size(d.rect.width, d.rect.height), CornerRadius(d.corner))   // role: a screen frame's black inside
                }
                is SkinDraw.Word -> {
                    val style = TextStyle(color = Color(d.ink), fontFamily = labelFont, fontWeight = FontWeight.SemiBold,
                        fontSize = d.size.toSp())   // role: a word printed on a button, or its printed label
                    val m = measurer.measure(d.text, style)
                    val capTop = d.capMid - d.capH / 2f
                    val left = when (d.align) {
                        SkinWordAlign.RIGHT -> d.x - m.size.width
                        SkinWordAlign.LEFT -> d.x
                        SkinWordAlign.CENTRE -> d.x - m.size.width / 2f
                    }
                    drawText(m, topLeft = Offset(left, capTop + d.capH - m.firstBaseline))
                }
            }
        }
        // the screens are holes in the background: what is under them shows through (it runs under them otherwise)
        clipPath(holes, ClipOp.Difference) { for (d in plan.board) draw(d) }
        // the pieces and labels whole, over the screens as the game draws them: a button moved onto a screen's edge stays
        // on top (the frame's own hole is cut round in its art)
        for (d in plan.over) draw(d)
        if (parts != null) for (k in plan.knobs) drawSheet(parts, SkinDraw.Image(SkinSheet.PARTS, k.src, k.at(0f, 0f)))
    }
}

/** A held cap's shade: [SKIN_PRESS_SHADE] black over its outline. */
private fun DrawScope.drawPressShape(shape: SkinPressShape) {
    val shade = Color.Black.copy(alpha = SKIN_PRESS_SHADE)   // role: a held skin cap pushed in, darker
    when (shape) {
        is SkinPressShape.Circle -> drawCircle(shade, shape.r, Offset(shape.x, shape.y))
        is SkinPressShape.Box -> drawRoundRect(shade, Offset(shape.left, shape.top), Size(shape.right - shape.left, shape.bottom - shape.top), CornerRadius(shape.corner))
    }
}

/** [d] copied from [sheet] (nothing where it is missing), mirrored about its own middle where it flips; the parts scaled at their best. */
private fun DrawScope.drawSheet(sheet: ImageBitmap?, d: SkinDraw.Image) {
    if (sheet == null || d.src.isEmpty || d.dst.isEmpty) return
    val quality = if (d.sheet == SkinSheet.PARTS) FilterQuality.High else DrawScope.DefaultFilterQuality
    val srcAt = IntOffset(d.src.left, d.src.top); val srcSize = IntSize(d.src.width, d.src.height)
    val dstAt = IntOffset(d.dst.left, d.dst.top); val dstSize = IntSize(d.dst.width, d.dst.height)
    if (!d.flipX && !d.flipY) { drawImage(sheet, srcAt, srcSize, dstAt, dstSize, filterQuality = quality); return }
    val pivot = Offset(d.dst.left + d.dst.width / 2f, d.dst.top + d.dst.height / 2f)
    scale(if (d.flipX) -1f else 1f, if (d.flipY) -1f else 1f, pivot) {
        this@drawSheet.drawImage(sheet, srcAt, srcSize, dstAt, dstSize, filterQuality = quality)
    }
}

/** [this] on whole px, each edge rounded on its own: rects that share an edge still meet. */
internal fun PxRect.roundedPx(): IntRect =
    IntRect(x.roundToInt(), y.roundToInt(), (x + width).roundToInt(), (y + height).roundToInt())
