package com.nxredux.mobile.ui.nx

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
import org.jetbrains.compose.resources.Font
import com.nxredux.mobile.skin.SkinCell
import com.nxredux.mobile.skin.SkinSeam
import com.nxredux.mobile.skin.SkinSeamDraw
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Paint
import com.nxredux.mobile.skin.skinTiles
import androidx.compose.ui.graphics.drawscope.scale
import com.nxredux.mobile.skin.SkinPackManifest
import com.nxredux.mobile.skin.SkinPiece
import com.nxredux.mobile.skin.SkinPlacement
import kotlin.math.ceil
import kotlin.math.min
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
 * buttons' labels, the screens left as holes (what is under them shows through). What [SkinPad] draws, without its shades.
 */
@Composable
fun SkinArt(placement: SkinPlacement, picture: ImageBitmap, parts: ImageBitmap?, modifier: Modifier = Modifier) {
    val semibold = Font(Res.font.misans_semibold, FontWeight.SemiBold)
    val labelFont = remember(semibold) { FontFamily(semibold) }
    val measurer = rememberTextMeasurer()
    val rounded = remember(placement) {   // the screens with their corners: what a frame's black leaves open
        Path().apply { for (g in placement.glasses) addRoundRect(androidx.compose.ui.geometry.RoundRect(g.rect.x, g.rect.y, g.rect.x + g.rect.width, g.rect.y + g.rect.height, CornerRadius(g.corner))) }
    }
    val holes = remember(placement) {
        Path().apply { for (g in placement.glasses) addRect(Rect(g.rect.x, g.rect.y, g.rect.x + g.rect.width, g.rect.y + g.rect.height)) }
    }
    Canvas(modifier) {
        // the screens are holes in the background: what is under them shows through (it runs under them otherwise)
        clipPath(holes, ClipOp.Difference) {
            for (c in placement.cells) drawCell(picture, c, placement.k)
            // not half-folded: the fold board as one slab
            if (placement.slab) for (d in SkinSeam.draws(placement, SKIN_STRETCH_MAX)) drawSeam(picture, d, placement.k)
        }
        // the pieces and labels whole, over the screens as the game draws them: a button moved onto a screen's edge stays
        // on top (the frame's own hole is cut round in its art)
        if (parts != null) for (p in placement.pieces) {
            if (p.fill >= 0f) {   // black inside a frame where no screen is: the screens cut out of it
                clipPath(rounded, ClipOp.Difference) {
                    drawRoundRect(Color.Black, Offset(p.dst.x, p.dst.y), Size(p.dst.width, p.dst.height), CornerRadius(p.fill))   // role: a screen frame's black inside
                }
            } else drawPiece(parts, p)
        }
        // the marks on the caps (their art is blank): a word cap height markH, or art from the parts markH tall
        for (c in placement.controls) {
            if (c.spec.markH <= 0f) continue
            if (c.spec.markSw > 0 && c.spec.markSh > 0) {
                if (parts == null) continue
                val h = c.spec.markH; val w = h * c.spec.markSw / c.spec.markSh; val cy = c.y + c.spec.markDy
                drawImage(parts, IntOffset(c.spec.markSx, c.spec.markSy), IntSize(c.spec.markSw, c.spec.markSh),
                    IntOffset((c.x - w / 2f).roundToInt(), (cy - h / 2f).roundToInt()), IntSize(w.roundToInt(), h.roundToInt()))
                continue
            }
            val word = c.spec.mark ?: continue
            val style = TextStyle(color = Color(markInk(c.spec)), fontFamily = labelFont, fontWeight = FontWeight.SemiBold,
                fontSize = (c.spec.markH / SKIN_LABEL_CAP).toSp())   // role: a word printed on a button
            val m = measurer.measure(word, style)
            val capTop = c.y + c.spec.markDy - c.spec.markH / 2f
            drawText(m, topLeft = Offset(c.x - m.size.width / 2f, capTop + c.spec.markH - m.firstBaseline))
        }
        // the labels under the buttons (written here, not in the picture): cap height labelH, centred labelDy below
        for (c in placement.controls) {
            val text = c.spec.label ?: continue
            if (c.spec.labelH <= 0f) continue
            val style = TextStyle(color = Color(SKIN_LABEL_GREY), fontFamily = labelFont, fontWeight = FontWeight.SemiBold,
                fontSize = (c.spec.labelH / SKIN_LABEL_CAP).toSp())   // role: a printed button label
            val m = measurer.measure(text, style)
            val capTop = c.y + c.spec.labelDy - c.spec.labelH / 2f
            val dx = c.spec.labelDx   // beside the button: right-aligned left of it, left-aligned right of it
            val left = if (dx < 0f) c.x + dx - m.size.width else if (dx > 0f) c.x + dx else c.x - m.size.width / 2f
            drawText(m, topLeft = Offset(left, capTop + c.spec.labelH - m.firstBaseline))
        }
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

/** A piece: its part of [parts] at its spot (the frame scaled, filtered). */
private fun DrawScope.drawPiece(parts: ImageBitmap, p: SkinPiece) {
    val src = p.src.roundedPx()
    val dst = p.dst.roundedPx()
    if (src.isEmpty || dst.isEmpty) return
    drawImage(parts, src.topLeft, src.size, dst.topLeft, dst.size, filterQuality = FilterQuality.High)
}

/** [this] on whole px, each edge rounded on its own: rects that share an edge still meet. */
internal fun PxRect.roundedPx(): IntRect =
    IntRect(x.roundToInt(), y.roundToInt(), (x + width).roundToInt(), (y + height).roundToInt())

/** A [SkinSeam] draw: mirrored, or faded out downwards through its own layer. */
private fun DrawScope.drawSeam(pic: ImageBitmap, d: SkinSeamDraw, k: Float) {
    if (!d.fade) { drawCell(pic, d.cell, k, flipY = d.mirror); return }
    val r = d.cell.dst
    val bounds = Rect(r.x, r.y, r.x + r.width, r.y + r.height)
    drawContext.canvas.saveLayer(bounds, Paint())
    drawCell(pic, d.cell, k, flipY = d.mirror)
    drawRect(Brush.verticalGradient(listOf(Color.Black, Color.Transparent), startY = r.y, endY = r.y + r.height),
        Offset(r.x, r.y), Size(r.width, r.height), blendMode = BlendMode.DstIn)
    drawContext.canvas.restore()
}

/** One slice: copied where its part is fixed, laid in mirrored tiles where it repeats ([skinTiles]); [flipY] all upside down. */
private fun DrawScope.drawCell(pic: ImageBitmap, c: SkinCell, k: Float, flipY: Boolean = false) {
    for (t in skinTiles(c, k, SKIN_STRETCH_MAX)) {
        val src = t.src.roundedPx()
        val dst = t.dst.roundedPx()
        if (src.isEmpty || dst.isEmpty) continue
        val fy = t.flipY != flipY
        if (!t.flipX && !fy) { drawImage(pic, src.topLeft, src.size, dst.topLeft, dst.size); continue }
        val pivot = Offset(dst.left + dst.width / 2f, dst.top + dst.height / 2f)
        scale(if (t.flipX) -1f else 1f, if (fy) -1f else 1f, pivot) {
            this@drawCell.drawImage(pic, src.topLeft, src.size, dst.topLeft, dst.size)
        }
    }
}
