package com.nxredux.mobile.ui.pad

import com.nxredux.mobile.options.PxRect
import com.nxredux.mobile.skin.PlacedGlass
import com.nxredux.mobile.skin.SkinCell
import com.nxredux.mobile.skin.SkinPlacement
import com.nxredux.mobile.skin.SkinSeam
import com.nxredux.mobile.skin.skinTiles
import kotlin.math.roundToInt

/** A rect on whole px, each edge rounded on its own: rects that share an edge still meet. */
data class SkinPx(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
    val isEmpty: Boolean get() = left >= right || top >= bottom
}

fun PxRect.toSkinPx(): SkinPx = SkinPx(x.roundToInt(), y.roundToInt(), (x + width).roundToInt(), (y + height).roundToInt())

/** The picture a [SkinDraw.Image] copies from: a layout's board, or its parts. */
enum class SkinSheet { BOARD, PARTS }

/** Where a [SkinDraw.Word] runs from its x: centred on it, starting at it ([LEFT]) or ending at it ([RIGHT]). */
enum class SkinWordAlign { CENTRE, LEFT, RIGHT }

/** One step of a pad skin's drawing, in window px: what the game's view and the menu's canvas each carry out. */
sealed interface SkinDraw {
    /** [src] of [sheet] copied to [dst] (filtered where the sizes differ), mirrored about [dst]'s middle where [flipX] / [flipY]. */
    data class Image(val sheet: SkinSheet, val src: SkinPx, val dst: SkinPx, val flipX: Boolean = false, val flipY: Boolean = false) : SkinDraw

    /** [draws] in a layer of their own over [bounds], faded from opaque at its top to clear at its bottom. */
    data class FadeDown(val bounds: PxRect, val draws: List<Image>) : SkinDraw

    /** [rect] filled black with corners of [corner], the screens ([SkinDrawPlan.holes], rounded) cut out of it. */
    data class Fill(val rect: PxRect, val corner: Float) : SkinDraw

    /**
     * [text] in MiSans SemiBold, cap height [capH], its caps' middle at [capMid], run from [x] as [align] says, in [ink].
     * [mark]: printed on the cap; else the label beside or under it.
     */
    data class Word(val text: String, val x: Float, val capMid: Float, val capH: Float, val ink: Int, val align: SkinWordAlign, val mark: Boolean) : SkinDraw {
        /** The text size that gives [capH]. */
        val size: Float get() = capH / SKIN_LABEL_CAP
    }
}

/** A stick's knob: [src] of the parts drawn at [rest], moved by its thumb's offset ([SkinPadTouch.knobOffset] of [stick]). */
data class SkinKnob(val src: SkinPx, val rest: PxRect, val stick: String) {
    fun left(dx: Float): Int = (rest.x + dx).roundToInt()
    fun top(dy: Float): Int = (rest.y + dy).roundToInt()
    fun right(dx: Float): Int = (rest.x + dx + rest.width).roundToInt()
    fun bottom(dy: Float): Int = (rest.y + dy + rest.height).roundToInt()

    /** Where it is drawn, [dx], [dy] from its rest. */
    fun at(dx: Float, dy: Float): SkinPx = SkinPx(left(dx), top(dy), right(dx), bottom(dy))
}

/**
 * A placement's drawing, in order: [board] with the screens ([holes]) cut out of it, then [over] whole (the pieces, the
 * marks on the caps, the labels), then the [knobs] over everything, each where its thumb has it. A held cap's shade
 * ([SkinPadTouch.pressedShapes]) goes over that.
 */
data class SkinDrawPlan(val holes: List<PlacedGlass>, val board: List<SkinDraw>, val over: List<SkinDraw>, val knobs: List<SkinKnob>)

/**
 * How [p] is drawn. [board] false: no board (the overlay over a full-screen game). [parts] false: its parts picture
 * could not be read, so nothing from it (the pieces, a frame's black, the art marks, the knobs).
 */
fun skinDrawPlan(p: SkinPlacement, board: Boolean = true, parts: Boolean = true): SkinDrawPlan {
    val under = ArrayList<SkinDraw>()
    if (board) {
        for (c in p.cells) cellDraws(c, p.k, flipY = false, under)
        // not half-folded: the fold board as one slab
        if (p.slab) for (d in SkinSeam.draws(p, SKIN_STRETCH_MAX)) {
            if (!d.fade) cellDraws(d.cell, p.k, flipY = d.mirror, under)
            else under += SkinDraw.FadeDown(d.cell.dst, ArrayList<SkinDraw.Image>().also { cellDraws(d.cell, p.k, flipY = d.mirror, it) })
        }
    }
    val over = ArrayList<SkinDraw>()
    val knobs = ArrayList<SkinKnob>()
    if (parts) for (piece in p.pieces) {
        when {
            piece.knob -> knobs += SkinKnob(piece.src.toSkinPx(), piece.dst, piece.knobOf)
            piece.fill >= 0f -> over += SkinDraw.Fill(piece.dst, piece.fill)
            else -> {
                val src = piece.src.toSkinPx()
                val dst = piece.dst.toSkinPx()
                if (!src.isEmpty && !dst.isEmpty) over += SkinDraw.Image(SkinSheet.PARTS, src, dst)
            }
        }
    }
    // the marks on the caps (their art is blank): a word cap height markH, or art from the parts markH tall
    for (c in p.controls) {
        val s = c.spec
        if (s.markH <= 0f) continue
        if (s.markSw > 0 && s.markSh > 0) {
            if (!parts) continue
            val h = s.markH; val w = h * s.markSw / s.markSh; val cy = c.y + s.markDy
            over += SkinDraw.Image(SkinSheet.PARTS, SkinPx(s.markSx, s.markSy, s.markSx + s.markSw, s.markSy + s.markSh),
                SkinPx((c.x - w / 2f).roundToInt(), (cy - h / 2f).roundToInt(), (c.x + w / 2f).roundToInt(), (cy + h / 2f).roundToInt()))
            continue
        }
        val word = s.mark ?: continue
        over += SkinDraw.Word(word, c.x, c.y + s.markDy, s.markH, markInk(s), SkinWordAlign.CENTRE, mark = true)
    }
    // the labels under the buttons (written, not in the picture): cap height labelH, centred labelDy below; beside the
    // button where labelDx: right-aligned left of it, left-aligned right of it
    for (c in p.controls) {
        val s = c.spec
        val text = s.label ?: continue
        if (s.labelH <= 0f) continue
        val dx = s.labelDx
        val align = if (dx < 0f) SkinWordAlign.RIGHT else if (dx > 0f) SkinWordAlign.LEFT else SkinWordAlign.CENTRE
        over += SkinDraw.Word(text, c.x + dx, c.y + s.labelDy, s.labelH, SKIN_LABEL_GREY, align, mark = false)
    }
    return SkinDrawPlan(p.glasses, under, over, knobs)
}

/** One slice: copied where its part is fixed, laid in mirrored tiles where it repeats ([skinTiles]); [flipY] all upside down. */
private fun cellDraws(c: SkinCell, k: Float, flipY: Boolean, into: MutableList<in SkinDraw.Image>) {
    for (t in skinTiles(c, k, SKIN_STRETCH_MAX)) {
        val src = t.src.toSkinPx()
        val dst = t.dst.toSkinPx()
        if (src.isEmpty || dst.isEmpty) continue
        into += SkinDraw.Image(SkinSheet.BOARD, src, dst, flipX = t.flipX, flipY = t.flipY != flipY)
    }
}
